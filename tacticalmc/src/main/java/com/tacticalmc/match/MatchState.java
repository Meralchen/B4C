package com.tacticalmc.match;

/**
 * The authoritative phase clock and score of one match: which phase is running,
 * how many ticks it has left, the round number and the per-side round wins.
 *
 * <p>Everything that changes the match calls this class; the round controller
 * (Task 15) ticks it once per server tick and broadcasts the result, and the
 * HUD reads a copy. Free of Minecraft classes so the timing and scoring rules
 * can be checked headlessly.
 *
 * <p>Win conditions other than the clock (eliminations, the hostage rescue) end
 * the round through {@link #endRound(Team, String)}; the clock running out on
 * {@link MatchPhase#LIVE} is handled here and awards the round to the defenders
 * with {@code TIME EXPIRED}, exactly like the spec's table, unless the defenders
 * fielded nobody at all - then the side that was actually playing takes it.
 */
public final class MatchState {
    /** Best of three: the first side to this many round wins takes the match. */
    public static final int ROUNDS_TO_WIN = 2;
    /** Ticks per second, for the HUD's {@code m:ss}. */
    public static final int TICKS_PER_SECOND = 20;
    /** Reason recorded when the round clock runs out. */
    public static final String REASON_TIME_EXPIRED = "TIME EXPIRED";

    /**
     * A round may only go live with a seat on both sides: a dealt ticket that
     * never arrived would otherwise hand the seated side a clock it can only win.
     */
    public static boolean bothSidesSeated(int attackers, int defenders) {
        return attackers > 0 && defenders > 0;
    }

    /** Notified after every phase change, on the thread that ticked the state. */
    public interface Listener {
        void onPhaseChanged(MatchPhase from, MatchPhase to, MatchState state);
    }

    private MatchPhase phase = MatchPhase.QUEUE;
    private int ticksRemaining;
    private int round;
    private int attackerScore;
    private int defenderScore;
    private String matchId = "";
    private String mapId = "";
    private Team roundWinner;
    private String roundReason = "";
    private int aliveAttackers;
    private int aliveDefenders;
    private boolean roundScored;
    private Listener listener;
    private Runnable celebrationGate;

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Runs the celebration before MATCH_END becomes CELEBRATION. */
    public void onCelebration(Runnable gate) {
        this.celebrationGate = gate;
    }

    /** The real transition the celebration run must perform. */
    public boolean enterCelebration() {
        if (this.phase != MatchPhase.MATCH_END) {
            return false;
        }
        enter(MatchPhase.CELEBRATION);
        return true;
    }

    /** Back to an idle, scoreless queue. Does not notify the listener. */
    public void reset() {
        this.phase = MatchPhase.QUEUE;
        this.ticksRemaining = 0;
        this.round = 0;
        this.attackerScore = 0;
        this.defenderScore = 0;
        this.matchId = "";
        this.mapId = "";
        this.roundWinner = null;
        this.roundReason = "";
        this.aliveAttackers = 0;
        this.aliveDefenders = 0;
        this.roundScored = false;
    }

    /** Leaves the queue for a found match on {@code mapId}, starting round 1. */
    public void start(String matchId, String mapId) {
        reset();
        this.matchId = matchId == null ? "" : matchId;
        this.mapId = mapId == null ? "" : mapId;
        this.round = 1;
        enter(MatchPhase.MATCH_FOUND);
    }

    /**
     * Advances the clock by one server tick.
     *
     * @return true when this tick changed the phase
     */
    public boolean tick() {
        if (!this.phase.timed()) {
            return false;
        }
        if (this.ticksRemaining > 0) {
            this.ticksRemaining--;
        }
        if (this.ticksRemaining > 0) {
            return false;
        }
        return advancePhase();
    }

    /** Counts the players who may actually play, not spectators. */
    public interface SideGate {
        boolean bothSidesSeated();
    }

    private SideGate liveGate = () -> true;

    /**
     * A round may only go live with someone on each side. The check belongs to
     * the match, which knows who is seated, so the state asks before it leaves
     * LOADOUT instead of stepping into LIVE and being sent back.
     */
    public void liveGate(SideGate gate) {
        this.liveGate = gate == null ? () -> true : gate;
    }

    /** Ends the running phase immediately and moves on. */
    public boolean advancePhase() {
        MatchPhase from = this.phase;
        MatchPhase next;
        switch (from) {
            case QUEUE -> {
                return false;
            }
            case MATCH_FOUND -> next = MatchPhase.MAP_INTRO;
            case MAP_INTRO -> next = MatchPhase.LOADOUT;
            case LOADOUT -> {
                if (!this.liveGate.bothSidesSeated()) {
                    // Stay in the briefing; the match owner decides whether to
                    // wait longer or close the match.
                    return false;
                }
                next = MatchPhase.LIVE;
            }
            case LIVE -> {
                // Defenders hold the round on the clock, as the spec says - but
                // only if they were there to hold it. A queue that timed out
                // with one side empty must not hand a lone player a loss they
                // could never avoid, so the side that actually fielded players
                // takes the round. (A side that fielded players and then lost
                // them all ended the round by elimination long before this.)
                Team winner = this.aliveAttackers > 0 && this.aliveDefenders == 0
                        ? Team.ALPHA
                        : Team.BRAVO;
                this.roundWinner = winner;
                this.roundReason = REASON_TIME_EXPIRED;
                awardRound(winner);
                next = MatchPhase.ROUND_END;
            }
            case ROUND_END -> next = matchWinner() != null ? MatchPhase.MATCH_END : MatchPhase.LOADOUT;
            case MATCH_END -> {
                if (this.celebrationGate != null) {
                    this.celebrationGate.run();
                } else {
                    enter(MatchPhase.CELEBRATION);
                }
                return true;
            }
            case CELEBRATION -> next = MatchPhase.QUEUE;
            default -> {
                return false;
            }
        }
        if (from == MatchPhase.ROUND_END && next == MatchPhase.LOADOUT) {
            this.round++;
        }
        enter(next);
        return true;
    }

    /**
     * Ends a live round with a winner (elimination, rescue, ...). Ignored outside
     * {@link MatchPhase#LIVE}, so a duplicate call cannot double-score.
     *
     * @return true when the round was ended by this call
     */
    public boolean endRound(Team winner, String reason) {
        if (this.phase != MatchPhase.LIVE) {
            return false;
        }
        Team decided = winner == null ? Team.BRAVO : winner;
        this.roundWinner = decided;
        this.roundReason = reason == null ? "" : reason;
        awardRound(decided);
        enter(MatchPhase.ROUND_END);
        return true;
    }

    public void setAlive(Team team, int alive) {
        int value = Math.max(0, alive);
        if (team == Team.ALPHA) {
            this.aliveAttackers = value;
        } else {
            this.aliveDefenders = value;
        }
    }

    public int alive(Team team) {
        return team == Team.ALPHA ? this.aliveAttackers : this.aliveDefenders;
    }

    public MatchPhase phase() {
        return this.phase;
    }

    public int ticksRemaining() {
        return this.ticksRemaining;
    }

    /** Whole seconds left, rounded up so the last second reads {@code 0:01}. */
    public int secondsRemaining() {
        return (this.ticksRemaining + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
    }

    public int round() {
        return this.round;
    }

    public int attackerScore() {
        return this.attackerScore;
    }

    public int defenderScore() {
        return this.defenderScore;
    }

    public String matchId() {
        return this.matchId;
    }

    public String mapId() {
        return this.mapId;
    }

    /** Winner of the round that just ended, or null while one is running. */
    public Team roundWinner() {
        return this.roundWinner;
    }

    public String roundReason() {
        return this.roundReason;
    }

    /** Side that already has two round wins, or null. */
    public Team matchWinner() {
        if (this.attackerScore >= ROUNDS_TO_WIN) {
            return Team.ALPHA;
        }
        if (this.defenderScore >= ROUNDS_TO_WIN) {
            return Team.BRAVO;
        }
        return null;
    }

    public boolean live() {
        return this.phase == MatchPhase.LIVE;
    }

    /** Snapshot for packets and the HUD. */
    public MatchSnapshot snapshot() {
        return new MatchSnapshot(
                this.matchId,
                this.phase,
                this.mapId,
                this.round,
                this.attackerScore,
                this.defenderScore,
                this.secondsRemaining(),
                this.aliveAttackers,
                this.aliveDefenders,
                this.roundWinner,
                this.roundReason);
    }

    /** Immutable copy of the state, safe to hand to the network layer. */
    public record MatchSnapshot(
            String matchId,
            MatchPhase phase,
            String mapId,
            int round,
            int attackerScore,
            int defenderScore,
            int timerSeconds,
            int aliveAttackers,
            int aliveDefenders,
            Team roundWinner,
            String roundReason) {
    }

    private void awardRound(Team winner) {
        if (this.roundScored) {
            return;
        }
        this.roundScored = true;
        if (winner == Team.ALPHA) {
            this.attackerScore++;
        } else {
            this.defenderScore++;
        }
    }

    private void enter(MatchPhase next) {
        MatchPhase from = this.phase;
        this.phase = next;
        this.ticksRemaining = next.ticks();
        if (next == MatchPhase.LOADOUT || next == MatchPhase.MATCH_FOUND) {
            this.roundWinner = null;
            this.roundReason = "";
            this.roundScored = false;
        }
        if (this.listener != null) {
            this.listener.onPhaseChanged(from, next, this);
        }
    }
}
