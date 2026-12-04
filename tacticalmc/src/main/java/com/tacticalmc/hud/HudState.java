package com.tacticalmc.hud;

import com.tacticalmc.killstreak.Killstreak;
import com.tacticalmc.network.packet.s2c.KillfeedS2CPacket;
import com.tacticalmc.network.packet.s2c.MatchStateS2CPacket;
import com.tacticalmc.network.packet.s2c.ObjectiveStateS2CPacket;

import java.util.ArrayList;
import java.util.List;

/**
 * The live HUD's own state: the kill feed's rows and their ages, the streak
 * banner raised by the local player's kills, the hit marker's short life and how
 * long the round has been live (for the opening round banner).
 *
 * <p>Pure Java so the ages and rules can be checked on a server; the drawing is
 * {@code VideoHud} on the client. Everything is driven from packets — a
 * killfeed row carries the killer's round streak, which is what raises a banner
 * without a second packet — and everything is cleared the moment the match
 * leaves LIVE, so nothing from a finished round survives into the next one.
 */
public final class HudState {
    /** Rows the feed keeps, newest first, as the HUD spec allows. */
    public static final int MAX_FEED = 6;
    /** Ticks a feed row stays, a little over the spec's 10 s. */
    public static final int FEED_LIFETIME_TICKS = 200;
    /** Ticks a streak banner stays up. */
    public static final int BANNER_LIFETIME_TICKS = 60;
    /** Ticks the hit marker stays up. */
    public static final int HIT_LIFETIME_TICKS = 8;
    /** Ticks the opening `TIME: 3:00` banner is shown, from the HUD spec. */
    public static final int ROUND_BANNER_TICKS = 120;

    /**
     * The objective line both HUD layouts print, driven by the server's hostage
     * state instead of a fixed string: who has the hostage, how far the carrier
     * is from extraction, and what the other side has to do about it.
     */
    public static String objectiveLine(MatchStateS2CPacket match, ObjectiveStateS2CPacket objective) {
        String team = match == null ? "" : match.team();
        boolean attackers = "ALPHA".equals(team);
        boolean defenders = "BRAVO".equals(team);
        boolean carried = objective != null && "TAKEN".equals(objective.state());
        boolean rescued = objective != null && "RESCUED".equals(objective.state());
        if (rescued) {
            return "The hostage is out.";
        }
        if (attackers) {
            if (carried) {
                return objective.distance() >= 0
                        ? "Carry the hostage to the extraction (" + objective.distance() + " m)."
                        : "Carry the hostage to the extraction.";
            }
            return "Rescue the hostage. (J to pick up)";
        }
        if (defenders) {
            if (carried) {
                return objective.carrier() == null
                        ? "Stop the carrier."
                        : "Stop " + objective.carrier() + ", the carrier.";
            }
            return "Stop the extraction.";
        }
        return "Spectating.";
    }

    /** One kill feed row. */
    public record FeedLine(String killer, String victim, String weaponId, String killerTeam,
                           String victimTeam, boolean headshot, int streak, int ageTicks) {
    }

    private final List<FeedLine> feed = new ArrayList<>();
    private String phase = "QUEUE";
    private int liveTicks;
    private int roundEndTicks = -1;
    private int localStreak;

    private String bannerText = "";
    private int bannerTier;
    private int bannerAge = -1;

    private int hitAge = -1;
    private boolean hitHeadshot;
    private boolean hitKilled;

    /** Ages everything by one client tick and drops what has expired. */
    public void advance() {
        if (this.hitAge >= 0 && ++this.hitAge > HIT_LIFETIME_TICKS) {
            this.hitAge = -1;
            this.hitHeadshot = false;
            this.hitKilled = false;
        }
        if (this.bannerAge >= 0 && ++this.bannerAge > BANNER_LIFETIME_TICKS) {
            this.bannerAge = -1;
            this.bannerText = "";
            this.bannerTier = 0;
        }
        if ("LIVE".equals(this.phase) && this.liveTicks < Integer.MAX_VALUE) {
            this.liveTicks++;
        }
        if ("ROUND_END".equals(this.phase) && this.roundEndTicks >= 0
                && this.roundEndTicks < RoundEndCard.ROUND_END_TICKS) {
            this.roundEndTicks++;
        }
        if (this.feed.isEmpty()) {
            return;
        }
        List<FeedLine> kept = new ArrayList<>(this.feed.size());
        for (FeedLine line : this.feed) {
            int age = line.ageTicks() + 1;
            if (age <= FEED_LIFETIME_TICKS) {
                kept.add(new FeedLine(line.killer(), line.victim(), line.weaponId(), line.killerTeam(),
                        line.victimTeam(), line.headshot(), line.streak(), age));
            }
        }
        this.feed.clear();
        this.feed.addAll(kept);
    }

    /** Tracks the phase; leaving LIVE forgets the round's feed, banner and hit. */
    public void matchPhase(String phase) {
        String next = phase == null ? "QUEUE" : phase;
        if (next.equals(this.phase)) {
            return;
        }
        this.phase = next;
        this.liveTicks = 0;
        this.roundEndTicks = "ROUND_END".equals(next) ? 0 : -1;
        if (!"LIVE".equals(next)) {
            this.feed.clear();
            this.bannerText = "";
            this.bannerTier = 0;
            this.bannerAge = -1;
            this.hitAge = -1;
            this.hitHeadshot = false;
            this.hitKilled = false;
            this.localStreak = 0;
        }
    }

    /** Adds a kill to the feed, and raises a banner when it is the local player's streak. */
    public void addKill(KillfeedS2CPacket packet, String localPlayerName) {
        if (packet == null) {
            return;
        }
        FeedLine line = new FeedLine(
                blankTo(packet.killerName(), "WORLD"),
                blankTo(packet.victimName(), "—"),
                packet.weaponId() == null ? "" : packet.weaponId(),
                packet.killerTeam() == null ? "" : packet.killerTeam(),
                packet.victimTeam() == null ? "" : packet.victimTeam(),
                packet.headshot(),
                Math.max(0, packet.streak()),
                0);
        this.feed.add(0, line);
        while (this.feed.size() > MAX_FEED) {
            this.feed.remove(this.feed.size() - 1);
        }
        if (localPlayerName == null || !localPlayerName.equals(packet.killerName())) {
            return;
        }
        this.localStreak = Math.max(0, packet.streak());
        for (Killstreak streak : Killstreak.values()) {
            if (streak.kills() == this.localStreak) {
                this.bannerText = streak.banner().toUpperCase();
                this.bannerTier = streak.kills();
                this.bannerAge = 0;
                return;
            }
        }
    }

    /** Shows the hit marker; {@code killed} is the red kill variant. */
    public void addHit(boolean headshot, boolean killed) {
        this.hitAge = 0;
        this.hitHeadshot = headshot;
        this.hitKilled = killed;
    }

    /** Newest first. */
    public List<FeedLine> feed() {
        return List.copyOf(this.feed);
    }

    public boolean bannerVisible() {
        return this.bannerAge >= 0 && !this.bannerText.isEmpty();
    }

    public String bannerText() {
        return this.bannerText;
    }

    /** The streak tier that raised the banner (2, 3 or 5), for its colour. */
    public int bannerTier() {
        return this.bannerTier;
    }

    public int bannerAge() {
        return this.bannerAge;
    }

    public boolean hitActive() {
        return this.hitAge >= 0;
    }

    public boolean hitHeadshot() {
        return this.hitHeadshot;
    }

    public boolean hitKilled() {
        return this.hitKilled;
    }

    public int hitAge() {
        return this.hitAge;
    }

    public String phase() {
        return this.phase;
    }

    /** Ticks since the round went live. */
    public int liveTicks() {
        return this.liveTicks;
    }

    /** Ticks since ROUND_END began, or -1 outside the round-end window. */
    public int roundEndTicks() {
        return this.roundEndTicks;
    }

    /** True for the first two seconds of a live round, the `TIME: 3:00` banner. */
    public boolean roundBannerVisible() {
        return "LIVE".equals(this.phase) && this.liveTicks < ROUND_BANNER_TICKS;
    }

    /** The local player's kills this round, as last reported by a feed row. */
    public int localStreak() {
        return this.localStreak;
    }

    /** {@code M:SS}, clamped at zero. */
    public static String clockText(int seconds) {
        int safe = Math.max(0, seconds);
        int minutes = safe / 60;
        int rest = safe % 60;
        return minutes + ":" + (rest < 10 ? "0" : "") + rest;
    }

    /** {@code "0"} to {@code "30"}; negative reads as zero. */
    public static String magazineText(int magazine) {
        return Integer.toString(Math.max(0, magazine));
    }

    /** {@code "/90"}, or an empty string when the reserve is unknown. */
    public static String reserveText(int reserve) {
        return reserve < 0 ? "" : "/" + reserve;
    }

    public void reset() {
        this.feed.clear();
        this.phase = "QUEUE";
        this.liveTicks = 0;
        this.roundEndTicks = -1;
        this.localStreak = 0;
        this.bannerText = "";
        this.bannerTier = 0;
        this.bannerAge = -1;
        this.hitAge = -1;
        this.hitHeadshot = false;
        this.hitKilled = false;
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
