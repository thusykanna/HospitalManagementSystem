package com.qless.backend;

import com.jayway.jsonpath.JsonPath;
import com.qless.backend.auth.JwtService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(BackendApplicationTests.DatabaseConfig.class)
@Transactional
@Sql({"/db/demo/catalog.sql", "/db/demo/session.sql"})
class AdminTests {
    static final String H = "00000000-0000-4000-8000-000000000001";
    static final String D = "00000000-0000-4000-8000-000000000002";
    static final String DEPT = "00000000-0000-4000-8000-000000000011";
    static final String OTHER = "00000000-0000-4000-8000-000000000003";
    static final String ROOT = "/api/admin/hospitals/" + H;
    static final String DEPTS = ROOT + "/departments";
    static final String ASSIGN = ROOT + "/doctor-assignments";
    static final String SESSIONS = ROOT + "/sessions";
    static final String INPUT = """
            {"departmentId":"%s","doctorId":"%s","date":"2040-01-15",
             "startTime":"09:00:00","endTime":"12:00:00",
             "totalCapacity":20,"onlineCapacity":15,"walkInCapacity":5,
             "fee":{"amount":"10.00","currency":"LKR"},"state":"OPEN",
             "checkInOpensAt":"2040-01-15T03:00:00Z","checkInCutoffAt":"2040-01-15T06:00:00Z"}
            """.formatted(DEPT, D);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService tokens;
    UUID user = UUID.randomUUID();
    String bearer;

    @BeforeEach
    void setup() {
        jdbc.update("""
                INSERT INTO users (id,email,password_hash,display_name) VALUES (?,?,'unused','Admin')
                """, user, user + "@example.test");
        jdbc.update("INSERT INTO hospital_memberships(user_id,hospital_id,role) VALUES (?,?,'HOSPITAL_ADMIN')",
                user, UUID.fromString(H));
        bearer = "Bearer " + tokens.issueToken(user).accessToken();
    }

    ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", bearer).contentType("application/json"));
    }

    @Test
    void checksLiveRoleBeforeReadsAndWrites() throws Exception {
        mvc.perform(get(DEPTS)).andExpect(status().isUnauthorized());
        send(get(DEPTS)).andExpect(status().isOk());
        jdbc.update("UPDATE hospital_memberships SET role='RECEPTIONIST' WHERE user_id=?", user);
        for (String path : new String[]{DEPTS, ASSIGN, SESSIONS}) {
            send(get(path)).andExpect(status().isForbidden());
            send(post(path).content("{}")).andExpect(status().isForbidden());
        }
        jdbc.update("UPDATE hospital_memberships SET enabled=false WHERE user_id=?", user);
        send(get(DEPTS)).andExpect(status().isNotFound());
    }

    @Test
    void hidesForeignResources() throws Exception {
        String foreign = "00000000-0000-4000-8000-000000000013";
        send(get(SESSIONS.replace(H, OTHER))).andExpect(status().isNotFound());
        send(delete(DEPTS + "/" + foreign)).andExpect(status().isNotFound());
        send(post(ASSIGN).content(assignment(foreign, D))).andExpect(status().isNotFound());
        send(post(SESSIONS).content(INPUT.replace(DEPT, foreign))).andExpect(status().isNotFound());
        send(post(SESSIONS.replace(H, OTHER) + "/00000000-0000-4000-8000-000000000021/close"))
                .andExpect(status().isNotFound());
    }

    String assignment(String department, String doctor) {
        return """
                {"departmentId":"%s","doctorId":"%s"}
                """.formatted(department, doctor);
    }

    @Test
    void managesDepartmentsAndAssignments() throws Exception {
        String id = JsonPath.read(send(post(DEPTS).content("{\"name\":\"New\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.departmentId");
        String path = DEPTS + "/" + id;
        send(put(path).content("{\"name\":\"Renamed\"}")).andExpect(status().isOk());
        send(get(path)).andExpect(jsonPath("$.name").value("Renamed"));
        send(post(ASSIGN).content(assignment(id, D))).andExpect(status().isCreated());
        String next = "00000000-0000-4000-8000-000000000004";
        send(put(ASSIGN + "/" + id + "/" + D).content(assignment(id, next))).andExpect(status().isOk());
        send(get(ASSIGN)).andExpect(jsonPath("$.length()").value(3));
        String link = ASSIGN + "/" + id + "/" + next;
        send(get(link)).andExpect(status().isOk());
        send(delete(link)).andExpect(status().isNoContent());
        send(delete(path)).andExpect(status().isNoContent());
        send(get(path)).andExpect(status().isNotFound());
    }

    String create() throws Exception {
        String json = send(post(SESSIONS).content(INPUT)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeZone").value("Asia/Colombo"))
                .andReturn().getResponse().getContentAsString();
        return SESSIONS + "/" + JsonPath.read(json, "$.sessionId");
    }

    @Test
    void managesUnusedSessions() throws Exception {
        String path = create();
        send(get(SESSIONS)).andExpect(jsonPath("$.length()").value(2));
        send(put(path).content(INPUT.replace("10.00", "15.00")))
                .andExpect(jsonPath("$.configuration.fee.amount").value("15.00"));
        send(delete(path)).andExpect(status().isNoContent());
        send(get(path)).andExpect(status().isNotFound());
    }

    @Test
    void preservesHistoryAndAllowsRepeatedClosure() throws Exception {
        String path = create();
        jdbc.update("UPDATE doctor_sessions SET online_consumed=2, walk_in_consumed=1, next_number=4");
        send(delete(path)).andExpect(status().isConflict());
        send(put(path).content(INPUT.replace("09:00", "09:30"))).andExpect(status().isConflict());
        for (int i = 0; i < 2; i++) {
            send(post(path + "/close")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.configuration.state").value("CLOSED"))
                    .andExpect(jsonPath("$.onlineConsumed").value(2))
                    .andExpect(jsonPath("$.walkInConsumed").value(1))
                    .andExpect(jsonPath("$.nextNumber").value(4));
        }
        send(put(path).content(INPUT)).andExpect(status().isConflict());
    }

    @Test
    void rejectsCapacityBelowAdmissions() throws Exception {
        String path = create();
        jdbc.update("UPDATE doctor_sessions SET online_consumed=15");
        send(put(path).content(INPUT.replace("Capacity\":15", "Capacity\":14")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFIGURATION_CONFLICT"));
    }

    @Test
    void rejectsOverAllocation() throws Exception {
        send(post(SESSIONS).content(INPUT.replace("Capacity\":20", "Capacity\":19")))
                .andExpect(status().isConflict());
    }

    @Test
    void protectsAssignmentInUse() throws Exception {
        send(delete(ASSIGN + "/" + DEPT + "/" + D)).andExpect(status().isConflict());
    }
}
