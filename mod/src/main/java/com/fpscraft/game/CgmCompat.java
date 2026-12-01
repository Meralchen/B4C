package com.fpscraft.game;

import com.fpscraft.net.FpsNet;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;

/**
 * Bridges CGM's server-side bullets into the match rules.
 *
 * <p>CGM fires real projectiles on the logical server and sets the shooter as the
 * damage source's attacker, so a hit can be attributed without trusting anything
 * the client says. The shot is routed through {@link GameManager#applyHit} with
 * the gamemode's own damage table, which keeps one rule set for players and bots:
 * friendly fire is refused, a dead or spectating shooter cannot score, and every
 * elimination reaches the same kill feed and round logic.</p>
 */
public final class CgmCompat {

    public static void register() {
        if (!CgmLoadout.present()) return;
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(CgmCompat::allowDamage);
    }

    /** @return false to cancel the mod's own damage because the match already handled it */
    private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
        GameManager gm = GameManager.get();
        if (gm == null) return true;
        Entity attacker = source.getAttacker();
        if (attacker == null) return true;
        MatchPlayer target = gm.matchPlayerFor(victim);
        MatchPlayer shooter = gm.matchPlayerFor(attacker);
        if (target == null || shooter == null) return true;
        if (!CgmLoadout.isGun(shooter.heldStack())) return true;
        return !gm.handleGunDamage(target, shooter, shooter.heldStack(), amount);
    }

    private CgmCompat() {
    }
}
