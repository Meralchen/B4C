package com.fpscraft.game;

/**
 * Every weapon number from the game spec, in one place. Damage is per bullet
 * (per pellet for the shotgun). rpm is rounds per minute before any modulation.
 */
public enum WeaponStats {
    //                 id       display        dmg   rpm  auto  mag res  spread recoil range reload hs   pellets color
    AK47("ak47", "AK-47", 26.0f, 600, true, 30, 90, 1.15f, 2.2f, 90, 2.4f, 2.0f, 1, 0x8C4BD8),
    M4A1("m4a1", "M4A1", 22.0f, 750, true, 30, 90, 0.90f, 1.5f, 85, 2.2f, 2.0f, 1, 0x3F7FE8),
    VECTOR("vector", "Vector", 16.0f, 1100, true, 25, 100, 1.60f, 1.0f, 55, 1.9f, 1.8f, 1, 0xE04FD0),
    HEAVY_RIFLE("heavy_rifle", "Heavy Rifle", 34.0f, 500, true, 20, 80, 1.10f, 3.0f, 100, 2.8f, 2.0f, 1, 0x4A6FD8),
    AWP("awp", "AWP", 110.0f, 45, false, 5, 25, 0.05f, 6.0f, 200, 3.6f, 2.5f, 1, 0x7C8B3A),
    SPAS12("spas12", "SPAS-12", 12.0f, 90, false, 7, 28, 6.00f, 4.5f, 25, 4.0f, 1.5f, 8, 0xB4652E),
    GLOCK18("glock18", "Glock-18", 20.0f, 400, false, 17, 51, 1.50f, 1.6f, 50, 1.6f, 2.0f, 1, 0x2FA6A0);

    public final String id;
    public final String display;
    public final float damage;
    public final int rpm;
    public final boolean automatic;
    public final int magazine;
    public final int reserve;
    public final float spread;
    public final float recoil;
    public final float range;
    public final float reloadSeconds;
    public final float headshotMultiplier;
    public final int pellets;
    public final int accent;

    WeaponStats(String id, String display, float damage, int rpm, boolean automatic, int magazine, int reserve,
                float spread, float recoil, float range, float reloadSeconds, float headshotMultiplier,
                int pellets, int accent) {
        this.id = id;
        this.display = display;
        this.damage = damage;
        this.rpm = rpm;
        this.automatic = automatic;
        this.magazine = magazine;
        this.reserve = reserve;
        this.spread = spread;
        this.recoil = recoil;
        this.range = range;
        this.reloadSeconds = reloadSeconds;
        this.headshotMultiplier = headshotMultiplier;
        this.pellets = pellets;
        this.accent = accent;
    }

    public int reloadTicks() {
        return Math.round(reloadSeconds * 20.0f);
    }

    /** Ticks between two shots at nominal rpm (never less than one tick). */
    public int shotIntervalTicks() {
        return Math.max(1, Math.round(1200.0f / rpm));
    }

    public static WeaponStats byId(String id) {
        for (WeaponStats w : values()) {
            if (w.id.equals(id)) return w;
        }
        return AK47;
    }

    public static WeaponStats byItemId(String itemPath) {
        for (WeaponStats w : values()) {
            if (w.id.equals(itemPath)) return w;
        }
        return null;
    }
}
