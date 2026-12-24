package com.qless.backend.hospital;

import com.qless.backend.doctor.DoctorDto;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/hospitals")
public class PublicCatalogController {
    private final CatalogService service;

    PublicCatalogController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    public List<HospitalDto> hospitals() {
        return service.hospitals();
    }

    @GetMapping("/{hospitalId}/departments")
    public List<DepartmentDto> departments(@PathVariable UUID hospitalId) {
        return service.departments(hospitalId);
    }

    @GetMapping("/{hospitalId}/doctors")
    public List<DoctorDto> doctors(@PathVariable UUID hospitalId,
            @RequestParam(required = false) UUID departmentId) {
        return service.doctors(hospitalId, departmentId);
    }
}
