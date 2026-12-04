package com.tacticalmc.match;

/** The one removal gate for a bot body, shared by fillBots and the podium. */
public final class BotLifecycle {
    public interface Handle {
        boolean alive();

        void discard();
    }

    private BotLifecycle() {
    }

    /** Discards a live body once; a dead or already-discarded body is ignored. */
    public static boolean discard(Handle handle) {
        if (handle == null || !handle.alive()) {
            return false;
        }
        handle.discard();
        return true;
    }
}
