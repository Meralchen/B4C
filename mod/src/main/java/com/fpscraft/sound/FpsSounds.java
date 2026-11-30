package com.fpscraft.sound;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Every procedural sound event used by the mod. Files live in assets/fpscraft/sounds/. */
public final class FpsSounds {
    public static final SoundEvent AK47 = of("ak47");
    public static final SoundEvent M4A1 = of("m4a1");
    public static final SoundEvent VECTOR = of("vector");
    public static final SoundEvent HEAVY_RIFLE = of("heavy_rifle");
    public static final SoundEvent AWP = of("awp");
    public static final SoundEvent SPAS12 = of("spas12");
    public static final SoundEvent GLOCK18 = of("glock18");
    public static final SoundEvent EMPTY = of("empty");
    public static final SoundEvent RELOAD = of("reload");
    public static final SoundEvent HIT = of("hit");
    public static final SoundEvent HEADSHOT = of("headshot");
    public static final SoundEvent FRAG_EXPLODE = of("frag_explode");
    public static final SoundEvent STUN_BURST = of("stun_burst");
    public static final SoundEvent HOSTAGE_FOUND = of("hostage_found");
    public static final SoundEvent HOSTAGE_TAKEN = of("hostage_taken");
    public static final SoundEvent HOSTAGE_RESCUED = of("hostage_rescued");
    public static final SoundEvent MATCH_FOUND = of("match_found");
    public static final SoundEvent ROUND_WON = of("round_won");
    public static final SoundEvent ROUND_LOST = of("round_lost");
    public static final SoundEvent VICTORY = of("victory");
    public static final SoundEvent DEFEAT = of("defeat");
    public static final SoundEvent DRONE = of("drone");
    public static final SoundEvent UI_CLICK = of("ui_click");

    private static SoundEvent of(String name) {
        Identifier id = new Identifier("fpscraft", name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static SoundEvent weapon(com.fpscraft.game.WeaponStats stats) {
        return switch (stats) {
            case AK47 -> AK47;
            case M4A1 -> M4A1;
            case VECTOR -> VECTOR;
            case HEAVY_RIFLE -> HEAVY_RIFLE;
            case AWP -> AWP;
            case SPAS12 -> SPAS12;
            case GLOCK18 -> GLOCK18;
        };
    }

    public static void init() {
        // Class load registers the events.
    }

    private FpsSounds() {
    }
}
