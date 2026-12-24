package com.qless.backend.hospital;

import java.util.UUID;

public record HospitalDto(UUID hospitalId, String name, String timeZone) {}
