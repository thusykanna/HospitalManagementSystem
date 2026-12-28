package com.qless.backend.queue;

import static com.qless.backend.queue.TokenStatus.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TokenStatusTests {
    @ParameterizedTest
    @EnumSource(TokenStatus.class)
    void onlyPermittedTransitionsAreAccepted(TokenStatus current) {
        Set<TokenStatus> allowed = switch (current) {
            case WAITING -> Set.of(CALLED);
            case CALLED -> Set.of(SERVING, NO_SHOW);
            case SERVING -> Set.of(COMPLETED);
            case COMPLETED, NO_SHOW -> Set.of();
        };
        for (TokenStatus next : values()) {
            assertEquals(allowed.contains(next), current.canTransitionTo(next), current + " -> " + next);
        }
        assertFalse(current.canTransitionTo(null));
    }
}
