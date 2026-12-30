package com.qless.backend.queue.api;

import com.qless.backend.queue.TokenStatus;
import java.util.UUID;

/** Internal values only. Identity comes from the authenticated principal. */
public final class QueueAdmission {
    private QueueAdmission() {}

    public record Request(UUID hospitalId, UUID sessionId, String operationKey) {
        public Request {
            if (hospitalId == null || sessionId == null || operationKey == null || operationKey.isBlank()) {
                throw new IllegalArgumentException("Hospital, session and operation key are required.");
            }
        }

        @Override public String toString() {
            return "QueueRequest[redacted]";
        }
    }

    public record Token(UUID tokenId, UUID sessionId, String code, TokenStatus status) {}
}
