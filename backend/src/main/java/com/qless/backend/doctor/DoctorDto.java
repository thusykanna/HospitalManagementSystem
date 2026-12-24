package com.qless.backend.doctor;

import java.util.UUID;

public record DoctorDto(UUID doctorId, UUID hospitalId, UUID departmentId, String displayName) {}
