package com.qless.backend;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(BackendApplicationTests.DatabaseConfig.class)
@Transactional
@Sql({"/db/demo/catalog.sql", "/db/demo/catalog.sql"})
class CatalogTests {
    private static final String ROOT = "/api/public/hospitals";
    private static final String LAKE = ROOT + "/00000000-0000-4000-8000-000000000001";
    private static final String DOCTORS = LAKE + "/doctors";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void anonymousCatalogHasOnlyContractFieldsAndStableOrder() throws Exception {
        mvc.perform(get(ROOT)).andExpect(status().isOk()).andExpect(content().json("""
                [{"hospitalId":"00000000-0000-4000-8000-000000000001","name":"Lakeview Hospital","timeZone":"Asia/Colombo"},
                 {"hospitalId":"00000000-0000-4000-8000-000000000003","name":"Riverside Hospital","timeZone":"Asia/Colombo"}]
                """, JsonCompareMode.STRICT));
        mvc.perform(get(LAKE + "/departments")).andExpect(status().isOk()).andExpect(content().json("""
                [{"departmentId":"00000000-0000-4000-8000-000000000011","hospitalId":"00000000-0000-4000-8000-000000000001","name":"Cardiology"},
                 {"departmentId":"00000000-0000-4000-8000-000000000012","hospitalId":"00000000-0000-4000-8000-000000000001","name":"General Medicine"}]
                """, JsonCompareMode.STRICT));
        mvc.perform(get(DOCTORS)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].displayName").value("Dr. Nila Silva"));
    }

    @Test
    void departmentFilterIsHospitalScopedEvenForAdmin() throws Exception {
        for (String role : new String[]{"PATIENT", "DOCTOR", "HOSPITAL_ADMIN"}) {
            mvc.perform(get(DOCTORS).with(user("viewer").roles(role))
                    .param("departmentId", "00000000-0000-4000-8000-000000000011"))
                    .andExpect(status().isOk()).andExpect(content().json("""
                        [{"doctorId":"00000000-0000-4000-8000-000000000002",
                          "hospitalId":"00000000-0000-4000-8000-000000000001",
                          "departmentId":"00000000-0000-4000-8000-000000000011",
                          "displayName":"Demo Doctor"}]
                        """, JsonCompareMode.STRICT));
            mvc.perform(get(DOCTORS).with(user("viewer").roles(role))
                    .param("departmentId", "00000000-0000-4000-8000-000000000013"))
                    .andExpect(status().isOk()).andExpect(content().json("[]", JsonCompareMode.STRICT));
        }
    }

    @Test
    void invalidRequestsAndWritesAreRejected() throws Exception {
        mvc.perform(get(DOCTORS).param("departmentId", "invalid")).andExpect(status().isBadRequest());
        mvc.perform(get(ROOT + "/00000000-0000-4000-8000-000000000099/departments"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(post(ROOT).with(csrf()).with(user("admin").roles("HOSPITAL_ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void databaseRejectsCrossHospitalAssignment() {
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO doctor_assignments (hospital_id, department_id, doctor_id)
                VALUES ('00000000-0000-4000-8000-000000000001',
                        '00000000-0000-4000-8000-000000000013',
                        '00000000-0000-4000-8000-000000000002')
                """));
    }

    @Test
    void departmentNamesAreUniqueWithinHospitalIgnoringCaseAndSpaces() {
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO departments (id, hospital_id, name)
                VALUES (gen_random_uuid(), '00000000-0000-4000-8000-000000000001', ' cardiology ')
                """));
    }
}
