package com.qless.backend.booking.api;

import java.time.Instant;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Caller holds the queue lock. Token creation and admission must commit together. */
public interface WalkInAdmissionPort {
    /** Same key and payload replay the original admission. A changed payload conflicts. */
    @Transactional(propagation = Propagation.MANDATORY)
    WalkInAdmissionResult admit(Command command);

    record Command(AdmissionActor actor, UUID hospitalId, UUID sessionId, String operationKey) {}

    record WalkInAdmissionResult(UUID admissionId, UUID hospitalId, UUID doctorId, UUID sessionId,
                                 Instant admittedAt, boolean alreadyAdmitted) {
        public String source() { return "WALK_IN"; }
    }
}
