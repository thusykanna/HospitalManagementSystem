package com.qless.backend.queue;

public enum TokenStatus {
    WAITING, CALLED, SERVING, COMPLETED, NO_SHOW;

    public boolean canTransitionTo(TokenStatus next) {
        return switch (this) {
            case WAITING -> next == CALLED;
            case CALLED -> next == SERVING || next == NO_SHOW;
            case SERVING -> next == COMPLETED;
            case COMPLETED, NO_SHOW -> false;
        };
    }
}
