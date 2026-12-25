package com.qless.backend.session;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublicSessionController {
    private final SessionRepository sessions;

    public PublicSessionController(SessionRepository sessions) {
        this.sessions = sessions;
    }

    @GetMapping("/api/public/hospitals/{hospitalId}/doctors/{doctorId}/sessions")
    public List<SessionAvailabilityDto> availability(
            @PathVariable UUID hospitalId, @PathVariable UUID doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return sessions.findOpen(hospitalId, doctorId, date);
    }
}
