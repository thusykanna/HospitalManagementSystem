package com.qless.backend.hospital;

import com.qless.backend.doctor.DoctorDto;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class CatalogService {
    private final CatalogRepository catalog;

    CatalogService(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    List<HospitalDto> hospitals() {
        return catalog.hospitals();
    }

    List<DepartmentDto> departments(UUID hospitalId) {
        requireHospital(hospitalId);
        return catalog.departments(hospitalId);
    }

    List<DoctorDto> doctors(UUID hospitalId, UUID departmentId) {
        requireHospital(hospitalId);
        return catalog.doctors(hospitalId, departmentId);
    }

    private void requireHospital(UUID hospitalId) {
        if (!catalog.hospitalExists(hospitalId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
