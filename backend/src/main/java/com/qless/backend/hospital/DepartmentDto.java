package com.qless.backend.hospital;

import java.util.UUID;

public record DepartmentDto(UUID departmentId, UUID hospitalId, String name) {}
