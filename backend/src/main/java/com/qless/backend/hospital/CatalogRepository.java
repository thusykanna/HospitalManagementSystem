package com.qless.backend.hospital;

import com.qless.backend.doctor.DoctorDto;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class CatalogRepository {
    private final JdbcTemplate jdbc;

    CatalogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<HospitalDto> hospitals() {
        return jdbc.query("SELECT id, name, time_zone FROM hospitals ORDER BY name, id",
                (rs, row) -> new HospitalDto(rs.getObject("id", UUID.class),
                        rs.getString("name"), rs.getString("time_zone")));
    }

    boolean hospitalExists(UUID hospitalId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM hospitals WHERE id = ?)", Boolean.class, hospitalId));
    }

    List<DepartmentDto> departments(UUID hospitalId) {
        return jdbc.query("""
                SELECT id, name FROM departments WHERE hospital_id = ? ORDER BY name, id
                """, (rs, row) -> new DepartmentDto(rs.getObject("id", UUID.class),
                        hospitalId, rs.getString("name")), hospitalId);
    }

    List<DoctorDto> doctors(UUID hospitalId, UUID departmentId) {
        return jdbc.query("""
                SELECT a.doctor_id, a.department_id, d.display_name
                FROM doctor_assignments a JOIN doctors d ON d.id = a.doctor_id
                WHERE a.hospital_id = ? AND a.department_id = COALESCE(?, a.department_id)
                ORDER BY d.display_name, a.doctor_id, a.department_id
                """, (rs, row) -> new DoctorDto(rs.getObject("doctor_id", UUID.class),
                        hospitalId, rs.getObject("department_id", UUID.class),
                        rs.getString("display_name")), hospitalId, departmentId);
    }
}
