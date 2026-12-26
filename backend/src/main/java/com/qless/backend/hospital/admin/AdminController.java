package com.qless.backend.hospital.admin;

import com.qless.backend.auth.HospitalAccessService;
import com.qless.backend.auth.Role;
import com.qless.backend.hospital.DepartmentDto;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import static com.qless.backend.hospital.admin.AdminModels.*;

@RestController
@RequestMapping("/api/admin/hospitals/{hospitalId}")
public class AdminController {
    private final HospitalAccessService access;
    private final AdminCatalog catalog;
    private final AdminSessions sessions;

    AdminController(HospitalAccessService access, AdminCatalog catalog, AdminSessions sessions) {
        this.access = access;
        this.catalog = catalog;
        this.sessions = sessions;
    }

    // Spring runs this before binding the request body for every handler below.
    @ModelAttribute
    void authorize(@AuthenticationPrincipal Jwt principal, @PathVariable UUID hospitalId) {
        access.requireRole(principal, hospitalId, Role.HOSPITAL_ADMIN);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflict() {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The change conflicts with the hospital configuration or existing reservations.");
        problem.setProperty("code", "CONFIGURATION_CONFLICT");
        return problem;
    }

    @GetMapping("/departments")
    List<DepartmentDto> departments(@PathVariable UUID hospitalId) {
        return catalog.departments(hospitalId);
    }

    @GetMapping("/departments/{id}")
    DepartmentDto department(@PathVariable UUID hospitalId, @PathVariable UUID id) {
        return catalog.department(hospitalId, id);
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    DepartmentDto createDepartment(@PathVariable UUID hospitalId, @Valid @RequestBody Department input) {
        return catalog.create(hospitalId, input);
    }

    @PutMapping("/departments/{id}")
    DepartmentDto rename(@PathVariable UUID hospitalId, @PathVariable UUID id,
                         @Valid @RequestBody Department input) {
        return catalog.rename(hospitalId, id, input);
    }

    @DeleteMapping("/departments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteDepartment(@PathVariable UUID hospitalId, @PathVariable UUID id) {
        catalog.deleteDepartment(hospitalId, id);
    }

    @GetMapping("/doctor-assignments")
    List<Assignment> assignments(@PathVariable UUID hospitalId) {
        return catalog.assignments(hospitalId);
    }

    @GetMapping("/doctor-assignments/{departmentId}/{doctorId}")
    Assignment assignment(@PathVariable UUID hospitalId, @PathVariable UUID departmentId,
                          @PathVariable UUID doctorId) {
        return catalog.assignment(hospitalId, departmentId, doctorId);
    }

    @PostMapping("/doctor-assignments")
    @ResponseStatus(HttpStatus.CREATED)
    Assignment assign(@PathVariable UUID hospitalId, @Valid @RequestBody Assignment input) {
        return catalog.assign(hospitalId, input);
    }

    @PutMapping("/doctor-assignments/{departmentId}/{doctorId}")
    Assignment replace(@PathVariable UUID hospitalId, @PathVariable UUID departmentId,
                       @PathVariable UUID doctorId, @Valid @RequestBody Assignment input) {
        return catalog.replace(hospitalId, departmentId, doctorId, input);
    }

    @DeleteMapping("/doctor-assignments/{departmentId}/{doctorId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unassign(@PathVariable UUID hospitalId, @PathVariable UUID departmentId,
                  @PathVariable UUID doctorId) {
        catalog.unassign(hospitalId, departmentId, doctorId);
    }

    @GetMapping("/sessions")
    List<SessionView> sessions(@PathVariable UUID hospitalId) {
        return sessions.list(hospitalId);
    }

    @GetMapping("/sessions/{id}")
    SessionView session(@PathVariable UUID hospitalId, @PathVariable UUID id) {
        return sessions.get(hospitalId, id);
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    SessionView createSession(@PathVariable UUID hospitalId, @Valid @RequestBody SessionInput input) {
        return sessions.create(hospitalId, input);
    }

    @PutMapping("/sessions/{id}")
    SessionView updateSession(@PathVariable UUID hospitalId, @PathVariable UUID id,
                              @Valid @RequestBody SessionInput input) {
        return sessions.update(hospitalId, id, input);
    }

    @PostMapping("/sessions/{id}/close")
    SessionView close(@PathVariable UUID hospitalId, @PathVariable UUID id) {
        return sessions.close(hospitalId, id);
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteSession(@PathVariable UUID hospitalId, @PathVariable UUID id) {
        sessions.delete(hospitalId, id);
    }
}
