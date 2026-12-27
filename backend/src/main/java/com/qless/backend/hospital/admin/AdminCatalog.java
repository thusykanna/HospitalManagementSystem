package com.qless.backend.hospital.admin;

import com.qless.backend.hospital.DepartmentDto;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.qless.backend.hospital.admin.AdminModels.*;

@Service
@Transactional
class AdminCatalog {
    private final JdbcTemplate jdbc;

    AdminCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<DepartmentDto> departments(UUID hospital) {
        return jdbc.query("SELECT id, name FROM departments WHERE hospital_id = ? ORDER BY name, id",
                (rs, row) -> new DepartmentDto(rs.getObject(1, UUID.class), hospital, rs.getString(2)), hospital);
    }

    DepartmentDto department(UUID hospital, UUID id) {
        return jdbc.query("SELECT name FROM departments WHERE hospital_id = ? AND id = ?",
                (rs, row) -> new DepartmentDto(id, hospital, rs.getString(1)), hospital, id)
                .stream().findFirst().orElseThrow(AdminModels::missing);
    }

    DepartmentDto create(UUID hospital, Department input) {
        UUID id = UUID.randomUUID();
        requireFound(jdbc.update("""
                INSERT INTO departments (id, hospital_id, name)
                SELECT ?, id, ? FROM hospitals WHERE id = ?
                """, id, input.name().strip(), hospital));
        return department(hospital, id);
    }

    DepartmentDto rename(UUID hospital, UUID id, Department input) {
        requireFound(jdbc.update("UPDATE departments SET name = ? WHERE hospital_id = ? AND id = ?",
                input.name().strip(), hospital, id));
        return department(hospital, id);
    }

    void deleteDepartment(UUID hospital, UUID id) {
        requireFound(jdbc.update("DELETE FROM departments WHERE hospital_id = ? AND id = ?", hospital, id));
    }

    List<Assignment> assignments(UUID hospital) {
        return jdbc.query("""
                SELECT department_id, doctor_id FROM doctor_assignments
                WHERE hospital_id = ? ORDER BY department_id, doctor_id
                """, (rs, row) -> new Assignment(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)),
                hospital);
    }

    Assignment assignment(UUID hospital, UUID department, UUID doctor) {
        return jdbc.query("""
                SELECT 1 FROM doctor_assignments WHERE hospital_id = ? AND department_id = ? AND doctor_id = ?
                """, (rs, row) -> new Assignment(department, doctor), hospital, department, doctor)
                .stream().findFirst().orElseThrow(AdminModels::missing);
    }

    Assignment assign(UUID hospital, Assignment input) {
        department(hospital, input.departmentId());
        requireFound(jdbc.update("""
                INSERT INTO doctor_assignments (hospital_id, department_id, doctor_id)
                SELECT ?, ?, id FROM doctors WHERE id = ?
                """, hospital, input.departmentId(), input.doctorId()));
        return input;
    }

    Assignment replace(UUID hospital, UUID department, UUID doctor, Assignment input) {
        department(hospital, input.departmentId());
        requireFound(jdbc.update("""
                UPDATE doctor_assignments SET department_id = ?, doctor_id = ?
                WHERE hospital_id = ? AND department_id = ? AND doctor_id = ?
                AND EXISTS (SELECT 1 FROM doctors WHERE id = ?)
                """, input.departmentId(), input.doctorId(), hospital, department, doctor, input.doctorId()));
        return input;
    }

    void unassign(UUID hospital, UUID department, UUID doctor) {
        requireFound(jdbc.update("""
                DELETE FROM doctor_assignments WHERE hospital_id = ? AND department_id = ? AND doctor_id = ?
                """, hospital, department, doctor));
    }
}
