package com.fpscraft.game;

import com.fpscraft.item.FpsItems;
import com.fpscraft.net.FpsNet;
import com.fpscraft.net.HudPayload;
import com.fpscraft.sound.FpsSounds;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.DyeableItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The one authoritative match state machine and round logic. Every timer, score,
 * hit, spawn, hostage action and kill in this class happens on the server.
 */
public final class GameManager {
    public static final int DUR_MATCH_FOUND = 60;   // 3 s
    public static final int DUR_MAP_INTRO = 80;     // 4 s
    public static final int DUR_LOADOUT = 200;      // 10 s
    public static final int DUR_LIVE = 3600;        // 3:00
    public static final int DUR_ROUND_END = 140;    // 7 s
    public static final int DUR_MATCH_END = 120;    // 6 s
    public static final int DUR_CELEBRATION = 460;  // 23 s
    public static final int TEAM_SIZE = 6;

    private static final String[] BOT_NAMES = {
            "McYum", "Sipover", "Remlo", "ChuckNasty", "Froggers", "FroggyDude",
            "Tickle", "SocksApollo", "Nick", "Biggy", "Koda", "Vex"
    };

    private static GameManager INSTANCE;

    private final MinecraftServer server;
    private final ServerWorld world;
    private MatchState state = MatchState.QUEUE;
    private int stateTicks;
    private int round = 1;
    private int alphaScore;
    private int bravoScore;
    private int timerTicks = DUR_LIVE;
    private int hudCooldown;
    private int winnerTeam = -1;
    private String roundReason = "";
    private java.util.UUID hostId;
    private Arena arena;
    private long serverTicks;
    private int botCounter;

    private final Map<UUID, MatchPlayer> roster = new LinkedHashMap<>();
    private final Map<UUID, GameClass> lastClass = new HashMap<>();
    private final Map<UUID, Integer> pingMap = new HashMap<>();
    private final Map<UUID, Long> lastShot = new HashMap<>();
    private final Deque<HudPayload.Feed> feed = new ArrayDeque<>();
    private final HostageManager hostage = new HostageManager();
    private final List<Drone> drones = new ArrayList<>();

    private static class Drone {
        final UUID owner;
        final ArmorStandEntity stand;
        final long endTick;

        Drone(UUID owner, ArmorStandEntity stand, long endTick) {
            this.owner = owner;
            this.stand = stand;
            this.endTick = endTick;
        }
    }

    public GameManager(MinecraftServer server) {
        this.server = server;
        this.world = server.getOverworld();
    }

    public static void init(MinecraftServer server) {
        INSTANCE = new GameManager(server);
    }

    public static void shutdown() {
        if (INSTANCE != null) {
            INSTANCE.stop();
            INSTANCE = null;
        }
    }

    public static GameManager get() {
        return INSTANCE;
    }

    public static void tickServer(MinecraftServer server) {
        if (INSTANCE != null) INSTANCE.tick();
    }

    // ------------------------------------------------------------------ state

    private void tick() {
        serverTicks++;
        stateTicks++;

        switch (state) {
            case QUEUE -> {
                if (stateTicks % 20 == 0 && onlinePlayers().size() >= 12) {
                    startMatch(null, 12);
                }
            }
            case MATCH_FOUND -> {
                if (stateTicks >= DUR_MATCH_FOUND) transition(MatchState.MAP_INTRO);
            }
            case MAP_INTRO -> {
                if (stateTicks >= DUR_MAP_INTRO) transition(MatchState.LOADOUT);
            }
            case LOADOUT -> {
                if (stateTicks >= DUR_LOADOUT) beginLive();
            }
            case LIVE -> tickLive();
            case ROUND_END -> {
                if (stateTicks >= DUR_ROUND_END) afterRoundEnd();
            }
            case MATCH_END -> {
                if (stateTicks >= DUR_MATCH_END) beginCelebration();
            }
            case CELEBRATION -> {
                tickCelebration();
                if (stateTicks >= DUR_CELEBRATION) returnToQueue();
            }
        }

        tickDrones();
        if (--hudCooldown <= 0) {
            syncHud();
            hudCooldown = 2;
        }
    }

    private void transition(MatchState next) {
        state = next;
        stateTicks = 0;
        if (next == MatchState.MAP_INTRO && arena != null) {
            // Bots stand on their pads during the intro so the squad card has a real squad behind it.
            int a = 0;
            int b = 0;
            int spawned = 0;
            for (MatchPlayer mp : roster.values()) {
                if (!mp.bot) continue;
                BlockPos spawn = arena.spawnFor(mp.team, mp.team == Team.ALPHA ? a++ : b++);
                spawnBot(mp, spawn);
                spawned++;
            }
            com.fpscraft.FpsCraft.LOGGER.info("MAP_INTRO: {} bots placed on spawn pads", spawned);
        }
        if (next == MatchState.LOADOUT) {
            for (MatchPlayer mp : roster.values()) {
                if (mp.player != null) {
                    mp.player.getInventory().clear();
                    heal(mp.player);
                }
            }
        }
        syncHud();
    }

    private void tickLive() {
        if (timerTicks > 0) timerTicks--;
        GunServer.tickServer(server);
        hostage.tick(world, this);
        tickBots();
        checkRoundEndStatic();
    }

    // ------------------------------------------------------------------ match lifecycle

    public void startMatch(ServerPlayerEntity host, int seats) {
        hostId = host == null ? null : host.getUuid();
        List<ServerPlayerEntity> queued = new ArrayList<>();
        for (ServerPlayerEntity p : onlinePlayers()) {
            if (!roster.containsKey(p.getUuid())) queued.add(p);
        }
        if (queued.isEmpty()) return;
        if (arena == null) {
            ServerPlayerEntity anchor = host != null ? host : queued.get(0);
            arena = ArenaBuilder.build(world, anchor.getBlockPos().add(12, 0, 0));
        }
        roster.clear();
        feed.clear();
        pingMap.clear();
        lastShot.clear();
        hostage.remove();
        hostage.resetState();
        GrenadeManager.clear();
        drones.clear();
        alphaScore = 0;
        bravoScore = 0;
        round = 1;
        winnerTeam = -1;
        roundReason = "";
        botCounter = 0;

        int seat = 0;
        for (ServerPlayerEntity p : queued) {
            if (seat >= seats) break;
            Team team = seat < TEAM_SIZE ? Team.ALPHA : Team.BRAVO;
            MatchPlayer mp = new MatchPlayer(p.getUuid(), p.getGameProfile().getName(), team, false);
            mp.player = p;
            mp.gameClass = lastClass.getOrDefault(p.getUuid(), GameClass.ASSAULT);
            roster.put(mp.id, mp);
            seat++;
        }
        while (seat < seats) {
            Team team = seat < TEAM_SIZE ? Team.ALPHA : Team.BRAVO;
            String name = BOT_NAMES[botCounter % BOT_NAMES.length];
            if (botCounter >= BOT_NAMES.length) name = name + "2";
            botCounter++;
            MatchPlayer mp = new MatchPlayer(UUID.nameUUIDFromBytes(("fpscraft:bot:" + name + ":" + seat).getBytes()),
                    name, team, true);
            mp.gameClass = GameClass.values()[seat % GameClass.values().length];
            roster.put(mp.id, mp);
            seat++;
        }

        for (MatchPlayer mp : roster.values()) {
            if (mp.player != null) {
                mp.player.getInventory().clear();
                heal(mp.player);
                mp.player.changeGameMode(GameMode.ADVENTURE);
            }
            BlockPos spawn = arena.spawnFor(mp.team, mp.team == Team.ALPHA ? alphaIndexOf(mp) : bravoIndexOf(mp));
            teleport(mp, spawn);
        }

        world.setWeather(12000, 0, false, false);
        world.setTimeOfDay(1000);
        transition(MatchState.MATCH_FOUND);
        broadcast("Match found: " + alphaTeamSize() + "v" + bravoTeamSize() + " on " + arena.name);
        for (MatchPlayer mp : roster.values()) {
            if (mp.player != null) {
                mp.player.getServerWorld().playSound(null, mp.player.getX(), mp.player.getY(), mp.player.getZ(),
                        FpsSounds.MATCH_FOUND, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
        }
    }

    private void beginLive() {
        state = MatchState.LIVE;
        stateTicks = 0;
        timerTicks = DUR_LIVE;
        roundReason = "";
        GrenadeManager.clear();
        hostage.spawn(world, arena);
        int a = 0;
        int b = 0;
        for (MatchPlayer mp : roster.values()) {
            mp.alive = true;
            mp.streak = 0;
            mp.droneReady = false;
            mp.droneUsed = false;
            BlockPos spawn = arena.spawnFor(mp.team, mp.team == Team.ALPHA ? a++ : b++);
            teleport(mp, spawn);
            if (mp.player != null) {
                giveKit(mp);
                heal(mp.player);
                mp.player.changeGameMode(GameMode.ADVENTURE);
                mp.player.setGlowing(false);
            }
            if (mp.bot) {
                spawnBot(mp, spawn);
            }
        }
        broadcast("Round " + round + " - TIME: 3:00");
        syncHud();
    }

    private void afterRoundEnd() {
        if (alphaScore >= 2 || bravoScore >= 2) {
            transition(MatchState.MATCH_END);
            for (MatchPlayer mp : roster.values()) {
                if (mp.player != null) {
                    mp.player.getServerWorld().playSound(null, mp.player.getX(), mp.player.getY(),
                            mp.player.getZ(), won(mp) ? FpsSounds.VICTORY : FpsSounds.DEFEAT,
                            SoundCategory.PLAYERS, 1.0f, 1.0f);
                }
            }
        } else {
            round++;
            transition(MatchState.LOADOUT);
        }
    }

    private void beginCelebration() {
        state = MatchState.CELEBRATION;
        stateTicks = 0;
        Team winner = Team.byOrdinal(Math.max(0, winnerTeam));
        int wi = 0;
        for (MatchPlayer mp : roster.values()) {
            if (mp.team == winner) {
                BlockPos slot = arena.podiumSlot(wi++);
                teleport(mp, slot);
                if (mp.player != null) {
                    mp.player.getInventory().clear();
                    mp.player.changeGameMode(GameMode.ADVENTURE);
                    mp.player.setHealth(20.0f);
                }
            } else {
                BlockPos spec = arena.center.add(-8 + wi * 2, 3, 6);
                teleport(mp, spec);
                if (mp.player != null) {
                    mp.player.changeGameMode(GameMode.SPECTATOR);
                }
                wi++;
            }
            if (mp.botEntity != null) mp.botEntity.setVelocity(0, 0.35, 0);
        }
        for (MatchPlayer mp : roster.values()) {
            if (mp.player != null) {
                mp.player.getServerWorld().playSound(null, mp.player.getX(), mp.player.getY(), mp.player.getZ(),
                        won(mp) ? FpsSounds.VICTORY : FpsSounds.DEFEAT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
        }
    }

    private void tickCelebration() {
        if (stateTicks % 12 != 0) return;
        boolean up = (stateTicks / 12) % 2 == 0;
        Team winner = Team.byOrdinal(Math.max(0, winnerTeam));
        for (MatchPlayer mp : roster.values()) {
            if (mp.team != winner) continue;
            if (mp.player != null) {
                mp.player.setSneaking(up);
                mp.player.setVelocity(0, up ? 0.42 : 0.0, 0);
                mp.player.velocityModified = true;
            }
            if (mp.botEntity != null) {
                mp.botEntity.setVelocity(0, up ? 0.4 : 0.0, 0);
            }
        }
    }

    public void returnToQueue() {
        state = MatchState.QUEUE;
        stateTicks = 0;
        winnerTeam = -1;
        roundReason = "";
        for (MatchPlayer mp : roster.values()) {
            if (mp.botEntity != null && !mp.botEntity.isRemoved()) mp.botEntity.discard();
            if (mp.player != null) {
                mp.player.getInventory().clear();
                mp.player.changeGameMode(GameMode.ADVENTURE);
                heal(mp.player);
                mp.player.setGlowing(false);
                BlockPos spawn = world.getSpawnPos();
                mp.player.teleport(world, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0f, 0f);
            }
        }
        roster.clear();
        feed.clear();
        lastShot.clear();
        hostage.remove();
        hostage.resetState();
        GrenadeManager.clear();
        for (Drone d : drones) d.stand.discard();
        drones.clear();
        syncHud();
    }

    public void stop() {
        for (MatchPlayer mp : roster.values()) {
            if (mp.botEntity != null && !mp.botEntity.isRemoved()) mp.botEntity.discard();
            if (mp.player != null) {
                mp.player.changeGameMode(GameMode.ADVENTURE);
                mp.player.setGlowing(false);
            }
        }
        roster.clear();
        feed.clear();
        hostage.remove();
        GrenadeManager.clear();
        for (Drone d : drones) d.stand.discard();
        drones.clear();
        state = MatchState.QUEUE;
        stateTicks = 0;
        winnerTeam = -1;
        syncHud();
    }

    // ------------------------------------------------------------------ players

    public void onJoin(ServerPlayerEntity player) {
        heal(player);
        player.getInventory().clear();
        if (state == MatchState.LIVE || state == MatchState.ROUND_END || state == MatchState.MATCH_END
                || state == MatchState.CELEBRATION) {
            player.changeGameMode(GameMode.SPECTATOR);
            if (arena != null) {
                BlockPos sp = arena.spectatorPoint();
                player.teleport(world, sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, 0f, 25f);
            }
            player.sendMessage(Text.literal("A round is in progress - spectating. You will queue for the next match."), false);
        } else {
            player.changeGameMode(GameMode.ADVENTURE);
            BlockPos spawn = world.getSpawnPos();
            int offset = onlinePlayers().size() * 2;
            player.teleport(world, spawn.getX() + 0.5 + offset, spawn.getY(), spawn.getZ() + 0.5, 0f, 0f);
        }
        syncHud();
    }

    public void onLeave(ServerPlayerEntity player) {
        MatchPlayer mp = roster.remove(player.getUuid());
        if (mp != null) {
            mp.connected = false;
            mp.alive = false;
            if (mp.botEntity != null) mp.botEntity.discard();
            checkRoundEndStatic();
        }
        pingMap.remove(player.getUuid());
    }

    public boolean canAct(ServerPlayerEntity player) {
        if (state != MatchState.LIVE) return false;
        MatchPlayer mp = roster.get(player.getUuid());
        return mp != null && mp.alive && !player.isSpectator();
    }

    public boolean canPickupHostage(ServerPlayerEntity player) {
        MatchPlayer mp = roster.get(player.getUuid());
        return state == MatchState.LIVE && mp != null && mp.alive && mp.team == Team.ALPHA;
    }

    public Team teamOf(ServerPlayerEntity player) {
        MatchPlayer mp = roster.get(player.getUuid());
        return mp == null ? null : mp.team;
    }

    public MatchPlayer findByUuid(UUID id) {
        return roster.get(id);
    }

    public MatchPlayer matchPlayerFor(Entity entity) {
        if (entity instanceof ServerPlayerEntity p) return roster.get(p.getUuid());
        for (MatchPlayer mp : roster.values()) {
            if (mp.botEntity != null && mp.botEntity == entity) return mp;
        }
        return null;
    }

    public Iterable<MatchPlayer> allMatchPlayers() {
        return roster.values();
    }

    public Arena arena() {
        return arena;
    }

    public MatchState state() {
        return state;
    }

    public long lastShotTick(UUID id) {
        return lastShot.getOrDefault(id, 0L);
    }

    public void markShot(UUID id, int tick) {
        lastShot.put(id, (long) tick);
    }

    public void setPing(ServerPlayerEntity player, int ms) {
        int clamped = Math.max(0, Math.min(999, ms));
        pingMap.put(player.getUuid(), clamped);
        MatchPlayer mp = roster.get(player.getUuid());
        if (mp != null) mp.ping = clamped;
    }

    // ------------------------------------------------------------------ combat

    public void applyHit(MatchPlayer target, float damage, MatchPlayer shooter, String weapon, boolean headshot) {
        if (target == null || !target.alive || state != MatchState.LIVE) return;
        if (shooter != null && shooter.team == target.team) return; // friendly fire rejected
        if (target.player != null) {
            damagePlayer(target.player, damage, shooter, weapon, headshot);
        } else {
            damageBot(target, damage, shooter, weapon, headshot);
        }
    }

    public void damagePlayer(ServerPlayerEntity target, float damage, MatchPlayer attacker, String weapon,
                             boolean headshot) {
        MatchPlayer victim = roster.get(target.getUuid());
        if (victim == null || !victim.alive || state != MatchState.LIVE) return;
        if (attacker != null && attacker.team == victim.team) return;
        if (target.isSpectator() || target.isCreative()) return;

        target.timeUntilRegen = 0;
        float health = target.getHealth();
        if (health - damage <= 0.0f) {
            // Keep the victim alive for this tick so no vanilla death screen can appear,
            // then run the elimination path immediately.
            target.setHealth(damage + 1.0f);
            target.damage(world.getDamageSources().magic(), damage);
            eliminate(victim, attacker, weapon, headshot);
        } else {
            target.damage(world.getDamageSources().magic(), damage);
        }
    }

    public void damageBot(MatchPlayer bot, float damage, MatchPlayer attacker, String weapon, boolean headshot) {
        if (bot.botEntity == null || !bot.alive) return;
        if (attacker != null && attacker.team == bot.team) return;
        bot.botEntity.setHealth(bot.botEntity.getHealth() - damage);
        bot.botEntity.hurtTime = 6;
        if (bot.botEntity.getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(net.minecraft.particle.ParticleTypes.DAMAGE_INDICATOR,
                    bot.botEntity.getX(), bot.botEntity.getY() + 1.0, bot.botEntity.getZ(), 3, 0.1, 0.1, 0.1, 0.05);
        }
        if (bot.botEntity.getHealth() <= 0.0f) {
            eliminate(bot, attacker, weapon, headshot);
        }
    }

    public void eliminate(MatchPlayer victim, MatchPlayer killer, String weapon, boolean headshot) {
        if (victim == null || !victim.alive) return;
        victim.alive = false;
        victim.deaths++;

        boolean validKill = killer != null && killer != victim && killer.team != victim.team;
        if (validKill) {
            killer.kills++;
            killer.score += 100;
            killer.streak++;
            if (killer.streak == 3 && !killer.droneReady) {
                killer.droneReady = true;
                killer.score += 50;
                if (killer.player != null) {
                    FpsNet.sendNotify(killer.player, "Drone unlocked.", 0xFF57C878, 100);
                    killer.player.playSound(FpsSounds.DRONE, SoundCategory.PLAYERS, 1.0f, 1.0f);
                }
            }
        }
        pushFeed(new HudPayload.Feed(validKill ? killer.name : "World", victim.name, weapon, headshot,
                validKill ? killer.team.ordinal() : -1));

        if (victim.player != null) {
            ServerPlayerEntity p = victim.player;
            if (validKill) {
                FpsNet.sendKillcam(p, killer.entityId(), killer.name, 80);
            }
            p.setHealth(20.0f);
            p.getInventory().clear();
            p.changeGameMode(GameMode.SPECTATOR);
            BlockPos sp = arena != null ? arena.spectatorPoint() : world.getSpawnPos();
            p.teleport(world, sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, p.getYaw(), 30f);
            p.setGlowing(false);
        }
        if (victim.botEntity != null) {
            victim.botEntity.discard();
        }
        if (hostage.carrier() != null && hostage.carrier().equals(victim.id)) {
            hostage.onCarrierDeath(world, new Vec3d(victim.x(), victim.y(), victim.z()));
            if (victim.player != null) victim.player.setGlowing(false);
        }
        checkRoundEndStatic();
        syncHud();
    }

    public void explosionDamage(ServerWorld world, Vec3d center, UUID ownerId, Team ownerTeam, float radius,
                                float maxDamage) {
        MatchPlayer owner = ownerId == null ? null : roster.get(ownerId);
        for (MatchPlayer mp : new ArrayList<>(roster.values())) {
            if (!mp.alive || mp.team == ownerTeam) continue;
            double d = Math.sqrt(Math.pow(mp.x() - center.x, 2) + Math.pow(mp.y() + 1 - center.y, 2)
                    + Math.pow(mp.z() - center.z, 2));
            if (d > radius) continue;
            float dmg = maxDamage * (1.0f - (float) (d / radius));
            if (dmg < 1.0f) continue;
            applyHit(mp, dmg, owner, "frag", false);
        }
    }

    public void stunBurst(Vec3d center, Team ownerTeam) {
        for (MatchPlayer mp : roster.values()) {
            if (!mp.alive || mp.player == null) continue;
            double d = Math.sqrt(Math.pow(mp.x() - center.x, 2) + Math.pow(mp.y() + 1 - center.y, 2)
                    + Math.pow(mp.z() - center.z, 2));
            if (d > 8.0) continue;
            mp.player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 70, 0, false, false, true));
            mp.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 100, 0, false, false, true));
            mp.player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 50, 0, false, false, true));
        }
    }

    public void deployDrone(ServerPlayerEntity player) {
        MatchPlayer mp = roster.get(player.getUuid());
        if (mp == null || !canAct(player) || !mp.droneReady || mp.droneUsed) return;
        ArmorStandEntity stand = EntityType.ARMOR_STAND.create(world);
        if (stand == null) return;
        Vec3d look = player.getRotationVec(1.0f);
        Vec3d pos = player.getEyePos().add(look.multiply(4.0));
        stand.refreshPositionAndAngles(pos.x, pos.y - 1.6, pos.z, player.getYaw(), player.getPitch());
        stand.setInvisible(true);
        stand.setInvulnerable(true);
        stand.setNoGravity(true);
        stand.setSilent(true);
        world.spawnEntity(stand);
        mp.droneUsed = true;
        mp.droneReady = false;
        drones.add(new Drone(player.getUuid(), stand, serverTicks + 160));
        FpsNet.sendDrone(player, stand.getId(), 160, true);
        player.playSound(FpsSounds.DRONE, SoundCategory.PLAYERS, 1.0f, 1.0f);
        FpsNet.sendNotify(player, "Drone deployed.", 0xFF57C878, 60);
    }

    private void tickDrones() {
        if (drones.isEmpty()) return;
        drones.removeIf(d -> {
            if (serverTicks >= d.endTick) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(d.owner);
                if (p != null) FpsNet.sendDrone(p, d.stand.getId(), 0, false);
                d.stand.discard();
                return true;
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ round logic

    public void checkRoundEndStatic() {
        if (state != MatchState.LIVE) return;
        int alpha = aliveCount(Team.ALPHA);
        int bravo = aliveCount(Team.BRAVO);
        if (hostage.isRescued()) {
            endRound(Team.ALPHA, "HOSTAGE RESCUED");
        } else if (alpha == 0 && bravo == 0) {
            endRound(Team.BRAVO, "TEAM ELIMINATED");
        } else if (bravo == 0) {
            endRound(Team.ALPHA, "TEAM ELIMINATED");
        } else if (alpha == 0) {
            endRound(Team.BRAVO, "TEAM ELIMINATED");
        } else if (timerTicks <= 0) {
            endRound(Team.BRAVO, "TIME EXPIRED");
        }
    }

    private void endRound(Team winner, String reason) {
        if (state != MatchState.LIVE) return;
        winnerTeam = winner.ordinal();
        roundReason = reason;
        if (winner == Team.ALPHA) alphaScore++;
        else bravoScore++;
        state = MatchState.ROUND_END;
        stateTicks = 0;
        GrenadeManager.clear();
        for (MatchPlayer mp : roster.values()) {
            if (mp.player != null) {
                mp.player.setSneaking(false);
                mp.player.setVelocity(0, 0, 0);
                mp.player.velocityModified = true;
                mp.player.playSound(won(mp) ? FpsSounds.ROUND_WON : FpsSounds.ROUND_LOST, SoundCategory.PLAYERS,
                        1.0f, 1.0f);
                mp.player.changeGameMode(GameMode.ADVENTURE);
            }
        }
        broadcast((winner == Team.ALPHA ? "ALPHA" : "BRAVO") + " wins the round - " + reason);
        syncHud();
    }

    private boolean won(MatchPlayer mp) {
        return winnerTeam >= 0 && mp.team.ordinal() == winnerTeam;
    }

    public int aliveCount(Team team) {
        int n = 0;
        for (MatchPlayer mp : roster.values()) {
            if (mp.team == team && mp.alive) n++;
        }
        return n;
    }

    private int alphaTeamSize() {
        int n = 0;
        for (MatchPlayer mp : roster.values()) if (mp.team == Team.ALPHA) n++;
        return n;
    }

    private int bravoTeamSize() {
        int n = 0;
        for (MatchPlayer mp : roster.values()) if (mp.team == Team.BRAVO) n++;
        return n;
    }

    private int alphaIndexOf(MatchPlayer target) {
        int i = 0;
        for (MatchPlayer mp : roster.values()) {
            if (mp.team != Team.ALPHA) continue;
            if (mp == target) return i;
            i++;
        }
        return 0;
    }

    private int bravoIndexOf(MatchPlayer target) {
        int i = 0;
        for (MatchPlayer mp : roster.values()) {
            if (mp.team != Team.BRAVO) continue;
            if (mp == target) return i;
            i++;
        }
        return 0;
    }

    // ------------------------------------------------------------------ kits

    private void giveKit(MatchPlayer mp) {
        ServerPlayerEntity p = mp.player;
        if (p == null) return;
        p.getInventory().clear();
        p.getInventory().selectedSlot = 0;

        // When MrCrayfish's Gun Mod is installed the kit is built from its guns,
        // with attachments already mounted (a Rifle + Long Scope is the sniper).
        CgmLoadout.Gun primary = CgmLoadout.primary(mp.gameClass);
        CgmLoadout.Gun secondary = CgmLoadout.secondary(mp.gameClass);
        boolean cgm = CgmLoadout.available(primary) && CgmLoadout.available(secondary);
        if (cgm) {
            p.getInventory().insertStack(CgmLoadout.stack(primary, server.getResourceManager()));
            p.getInventory().insertStack(CgmLoadout.stack(secondary, server.getResourceManager()));
        } else {
            p.getInventory().insertStack(new ItemStack(FpsItems.gun(mp.gameClass.primary)));
            p.getInventory().insertStack(new ItemStack(FpsItems.gun(mp.gameClass.secondary)));
        }
        for (GameClass.GadgetStack gs : mp.gameClass.gadgets) {
            p.getInventory().insertStack(new ItemStack(FpsItems.grenade(gs.gadget()), gs.count()));
        }
        if (cgm) {
            // Reserve rounds, the way the video's hotbar carries spare ammunition.
            p.getInventory().insertStack(CgmLoadout.ammo(primary, 64));
            p.getInventory().insertStack(CgmLoadout.ammo(primary, 64));
            p.getInventory().insertStack(CgmLoadout.ammo(secondary, 32));
        }
    }

    /**
     * A CGM bullet that reached a match entity. Called from {@link CgmCompat} on
     * the server thread; the mod's own damage is cancelled so this is the only hit.
     */
    public boolean handleGunDamage(MatchPlayer target, MatchPlayer shooter, ItemStack held, float amount) {
        if (state != MatchState.LIVE || target == null || !target.alive) return true;
        if (shooter == null || !shooter.alive) return true;
        if (shooter.team == target.team) {
            if (shooter.player != null) {
                FpsNet.sendNotify(shooter.player, "Friendly fire blocked", 0xFFFF6B6B, 30);
            }
            return true;
        }
        // CGM's own bullet damage is passed through, so the mod's datapack damage
        // values stay authoritative while the match keeps the kill and the feed.
        applyHit(target, amount, shooter, CgmLoadout.label(held), false);
        return true;
    }

    private void spawnBot(MatchPlayer mp, BlockPos pos) {
        if (mp.botEntity != null && !mp.botEntity.isRemoved()) mp.botEntity.discard();
        ZombieEntity zombie = EntityType.ZOMBIE.create(world);
        if (zombie == null) return;
        zombie.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                mp.team == Team.ALPHA ? 180f : 0f, 0f);
        zombie.setAiDisabled(true);
        zombie.setSilent(true);
        zombie.setPersistent();
        zombie.setBaby(false);
        zombie.setCustomName(Text.literal(mp.name));
        zombie.setCustomNameVisible(true);
        zombie.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 1000000, 0, false, false, false));
        zombie.setHealth(20.0f);
        ItemStack helmet = new ItemStack(Items.LEATHER_HELMET);
        ItemStack chest = new ItemStack(Items.LEATHER_CHESTPLATE);
        if (helmet.getItem() instanceof DyeableItem dye) dye.setColor(helmet, mp.team.color);
        if (chest.getItem() instanceof DyeableItem dye) dye.setColor(chest, mp.team.color);
        zombie.equipStack(EquipmentSlot.HEAD, helmet);
        zombie.equipStack(EquipmentSlot.CHEST, chest);
        zombie.setEquipmentDropChance(EquipmentSlot.HEAD, 0f);
        zombie.setEquipmentDropChance(EquipmentSlot.CHEST, 0f);
        world.spawnEntity(zombie);
        mp.botEntity = zombie;
    }

    private void tickBots() {
        for (MatchPlayer bot : roster.values()) {
            if (!bot.bot || !bot.alive || bot.botEntity == null || bot.botEntity.isRemoved()) continue;
            MatchPlayer target = nearestEnemy(bot);
            if (target != null) {
                lookAt(bot, target.x(), target.y() + 1.4, target.z());
                double dist = Math.sqrt(Math.pow(bot.x() - target.x(), 2) + Math.pow(bot.z() - target.z(), 2));
                if (dist > 6 && dist < 40) step(bot, target.x(), target.z(), 0.16);
                if (serverTicks % 9 == 0 && dist < 40 && hasLineOfSight(bot, target) && world.random.nextFloat() < 0.55f) {
                    botShoot(bot, target);
                }
            } else {
                BlockPos goal = bot.team == Team.ALPHA
                        ? (hostage.isTaken() ? arena.extraction : arena.hostage)
                        : arena.hostage;
                step(bot, goal.getX() + 0.5, goal.getZ() + 0.5, 0.10);
                lookAt(bot, goal.getX() + 0.5, goal.getY() + 1.0, goal.getZ() + 0.5);
                if (bot.team == Team.ALPHA && !hostage.isTaken()) {
                    tryBotHostage(bot);
                }
            }
        }
    }

    private void tryBotHostage(MatchPlayer bot) {
        // Bots can pick up the hostage, so a solo bot match can finish on the objective.
        if (hostage.isTaken() || hostage.isRescued()) return;
        if (dist2(bot.x(), bot.z(), arena.hostage.getX() + 0.5, arena.hostage.getZ() + 0.5) < 6.0) {
            if (hostage.pickupByBot(world, bot)) {
                broadcast("Hostage taken.");
            }
        }
    }

    private void botShoot(MatchPlayer bot, MatchPlayer target) {
        if (!hasLineOfSight(bot, target)) return;
        float dmg = bot.gameClass.primary.damage * 0.75f;
        if (world.random.nextFloat() < 0.16f) dmg *= 2.0f; // a bot headshot
        applyHit(target, dmg, bot, bot.gameClass.primary.id, false);
        world.playSound(null, bot.x(), bot.y(), bot.z(), FpsSounds.weapon(bot.gameClass.primary),
                SoundCategory.NEUTRAL, 0.9f, 1.0f);
        Vec3d from = new Vec3d(bot.x(), bot.y() + 1.5, bot.z());
        Vec3d to = new Vec3d(target.x(), target.y() + 1.2, target.z());
        Vec3d dir = to.subtract(from).normalize();
        for (double d = 3.0; d < Math.min(40, from.distanceTo(to)); d += 4.0) {
            world.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD, from.x + dir.x * d,
                    from.y + dir.y * d, from.z + dir.z * d, 1, 0, 0, 0, 0);
        }
    }

    private boolean hasLineOfSight(MatchPlayer bot, MatchPlayer target) {
        Vec3d from = new Vec3d(bot.x(), bot.y() + 1.5, bot.z());
        Vec3d to = new Vec3d(target.x(), target.y() + 1.2, target.z());
        var hit = world.raycast(new net.minecraft.world.RaycastContext(from, to,
                net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, bot.botEntity));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS;
    }

    private MatchPlayer nearestEnemy(MatchPlayer bot) {
        MatchPlayer best = null;
        double bestD = 45.0 * 45.0;
        for (MatchPlayer mp : roster.values()) {
            if (mp.team == bot.team || !mp.alive) continue;
            double d = Math.pow(bot.x() - mp.x(), 2) + Math.pow(bot.y() - mp.y(), 2) + Math.pow(bot.z() - mp.z(), 2);
            if (d < bestD) {
                bestD = d;
                best = mp;
            }
        }
        return best;
    }

    private void step(MatchPlayer bot, double tx, double tz, double speed) {
        ZombieEntity z = bot.botEntity;
        if (z == null) return;
        double dx = tx - z.getX();
        double dz = tz - z.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.8) return;
        double nx = z.getX() + dx / len * speed;
        double nz = z.getZ() + dz / len * speed;
        z.refreshPositionAndAngles(nx, arena.floorY, nz, z.getYaw(), z.getPitch());
    }

    private void lookAt(MatchPlayer bot, double x, double y, double z) {
        ZombieEntity e = bot.botEntity;
        if (e == null) return;
        double dx = x - e.getX();
        double dy = y - (e.getY() + 1.6);
        double dz = z - e.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));
        e.setYaw(yaw);
        e.setHeadYaw(yaw);
        e.setBodyYaw(yaw);
        e.setPitch(pitch);
    }

    private static double dist2(double x1, double z1, double x2, double z2) {
        return Math.sqrt(Math.pow(x1 - x2, 2) + Math.pow(z1 - z2, 2));
    }

    // ------------------------------------------------------------------ helpers

    private void teleport(MatchPlayer mp, BlockPos pos) {
        if (mp.player != null) {
            mp.player.teleport(world, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                    mp.team == Team.ALPHA ? 180f : 0f, 0f);
        }
        if (mp.botEntity != null) {
            mp.botEntity.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                    mp.team == Team.ALPHA ? 180f : 0f, 0f);
        }
    }

    private void heal(ServerPlayerEntity p) {
        p.setHealth(20.0f);
        p.getHungerManager().setFoodLevel(20);
        p.getHungerManager().setSaturationLevel(20.0f);
        p.clearStatusEffects();
        p.setFireTicks(0);
        p.fallDistance = 0f;
    }

    private List<ServerPlayerEntity> onlinePlayers() {
        return server.getPlayerManager().getPlayerList();
    }

    public void broadcast(String message) {
        for (ServerPlayerEntity p : onlinePlayers()) {
            p.sendMessage(Text.literal(message), false);
            FpsNet.sendNotify(p, message, 0xFFF4F4F4, 60);
        }
    }

    private void pushFeed(HudPayload.Feed entry) {
        feed.addFirst(entry);
        while (feed.size() > 6) feed.removeLast();
    }

    private String carrierName() {
        UUID id = hostage.carrier();
        if (id == null) return "";
        MatchPlayer mp = roster.get(id);
        return mp == null ? "" : mp.name;
    }

    private String objectiveText(MatchPlayer me) {
        if (me == null) return "! Waiting for a match.";
        if (me.team == Team.ALPHA) {
            return hostage.isTaken() ? "! Extract the hostage." : "! Rescue the hostage.";
        }
        return hostage.isTaken() ? "! Stop the extraction." : "! Stop the rescue.";
    }

    private void syncHud() {
        List<HudPayload.Feed> feedList = new ArrayList<>(feed);
        for (ServerPlayerEntity p : onlinePlayers()) {
            MatchPlayer me = roster.get(p.getUuid());
            int myTeam = me == null ? -1 : me.team.ordinal();
            boolean iWon = winnerTeam >= 0 && winnerTeam == myTeam;
            List<HudPayload.Row> myAlpha = new ArrayList<>();
            List<HudPayload.Row> myBravo = new ArrayList<>();
            for (MatchPlayer mp : roster.values()) {
                HudPayload.Row r = mp.row(mp.player == p);
                if (mp.team == Team.ALPHA) myAlpha.add(r);
                else myBravo.add(r);
            }
            myAlpha.sort(Comparator.comparingInt(HudPayload.Row::score).reversed());
            myBravo.sort(Comparator.comparingInt(HudPayload.Row::score).reversed());

            String title = "";
            String subtitle = "";
            switch (state) {
                case MATCH_FOUND -> {
                    title = "MATCH FOUND";
                    subtitle = "";
                }
                case MAP_INTRO -> {
                    title = arena == null ? "CHALET" : arena.name;
                    subtitle = arena == null ? "HOSTAGE RESCUE" : arena.mode;
                }
                case LOADOUT -> {
                    title = "LOADOUT";
                    subtitle = "Choose your class";
                }
                case ROUND_END -> {
                    title = iWon ? "ROUND WON" : "ROUND LOST";
                    subtitle = roundReason;
                }
                case MATCH_END -> {
                    title = iWon ? "VICTORY" : "DEFEAT";
                    subtitle = alphaScore + " - " + bravoScore;
                }
                case CELEBRATION -> {
                    title = "VICTORY";
                    subtitle = "CELEBRATION";
                }
                default -> {
                }
            }
            List<HudPayload.Waypoint> waypoints = new ArrayList<>();
            if (arena != null && (state == MatchState.LIVE || state == MatchState.ROUND_END)) {
                waypoints.add(new HudPayload.Waypoint("Hostage", arena.hostage.getX() + 0.5,
                        arena.hostage.getY() + 1.0, arena.hostage.getZ() + 0.5, 0));
                if (myTeam == Team.ALPHA.ordinal()) {
                    waypoints.add(new HudPayload.Waypoint("Extraction", arena.extraction.getX() + 0.5,
                            arena.extraction.getY() + 1.0, arena.extraction.getZ() + 0.5, 1));
                }
            }
            HudPayload payload = new HudPayload(
                    state.ordinal(), stateTicks, round, Math.max(0, (timerTicks + 19) / 20),
                    alphaScore, bravoScore, aliveCount(Team.ALPHA), aliveCount(Team.BRAVO),
                    myTeam, me == null ? GameClass.ASSAULT.id : me.gameClass.id, iWon, winnerTeam,
                    arena == null ? "CHALET" : arena.name,
                    arena == null ? "HOSTAGE RESCUE" : arena.mode,
                    objectiveText(me), title, subtitle, stateTicks,
                    hostage.isTaken(), carrierName(),
                    me != null && me.droneReady && !me.droneUsed,
                    myAlpha, myBravo, feedList, waypoints,
                    focus().getX(), focus().getY(), focus().getZ());
            FpsNet.sendHud(p, payload);
        }
    }

    /** Camera focus for the intro/celebration orbit: the podium or the arena centre. */
    private net.minecraft.util.math.Vec3d focus() {
        if (arena == null) return net.minecraft.util.math.Vec3d.ZERO;
        if (state == MatchState.QUEUE) return net.minecraft.util.math.Vec3d.ZERO;
        BlockPos f = state == MatchState.CELEBRATION ? arena.podium : arena.center;
        return new net.minecraft.util.math.Vec3d(f.getX() + 0.5, f.getY() + 1.0, f.getZ() + 0.5);
    }

    public void setLastClass(ServerPlayerEntity player, String classId) {
        GameClass cls = GameClass.byId(classId);
        lastClass.put(player.getUuid(), cls);
        MatchPlayer mp = roster.get(player.getUuid());
        if (mp != null && (state == MatchState.LOADOUT || state == MatchState.QUEUE)) {
            mp.gameClass = cls;
        }
        FpsNet.sendNotify(player, "Class: " + cls.display, 0xFF3FA9E8, 60);
    }

    public GameClass classOf(ServerPlayerEntity player) {
        MatchPlayer mp = roster.get(player.getUuid());
        if (mp != null) return mp.gameClass;
        return lastClass.getOrDefault(player.getUuid(), GameClass.ASSAULT);
    }

    public Arena rebuildArena(ServerPlayerEntity player) {
        arena = ArenaBuilder.build(world, player.getBlockPos().add(12, 0, 0));
        return arena;
    }

    public void loadArena(Arena loaded) {
        this.arena = loaded;
    }

    /** The player who started the match may use the round test hook. */
    public boolean isHost(ServerPlayerEntity player) {
        return player != null && hostId != null && hostId.equals(player.getUuid());
    }

    /** Testing hook: /fps endround forces a winner so a capture run is deterministic. */
    public void forceRoundEnd(Team winner) {
        if (state == MatchState.LIVE) endRound(winner, "TEAM ELIMINATED");
    }

    public boolean isHostage(Entity entity) {
        return hostage.isHostageEntity(entity);
    }

    public boolean tryHostageUse(ServerPlayerEntity player) {
        if (state != MatchState.LIVE) return false;
        return hostage.onUse(player);
    }

    /**
     * Any other lethal damage (fall, explosion, drowning) becomes a match
     * elimination instead of a vanilla death. Called from the mixin before
     * vanilla processes the death, so the death screen never appears.
     */
    public boolean handleVanillaDeath(ServerPlayerEntity player, net.minecraft.entity.damage.DamageSource source) {
        MatchPlayer victim = roster.get(player.getUuid());
        if (victim == null || state != MatchState.LIVE) return false;
        MatchPlayer killer = null;
        if (source.getAttacker() instanceof ServerPlayerEntity attacker) {
            killer = roster.get(attacker.getUuid());
        }
        if (victim.alive) {
            eliminate(victim, killer, "world", false);
        }
        player.setHealth(20.0f);
        return true;
    }

    public int roundNumber() {
        return round;
    }

    public int playerCount() {
        return roster.size();
    }

    public int phaseTicks() {
        return stateTicks;
    }
}
