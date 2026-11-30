package com.fpscraft.game;

import java.util.List;

/**
 * The five playable classes. A class is a primary, a secondary and two gadget
 * stacks; every kit also carries four stacks of 64 oak planks (the barricade
 * stack from the video hotbar).
 */
public enum GameClass {
    ASSAULT("assault", "Assault", WeaponStats.AK47, WeaponStats.GLOCK18,
            List.of(new GadgetStack(Gadget.FRAG, 3), new GadgetStack(Gadget.STUN, 2))),
    RECON("recon", "Recon", WeaponStats.M4A1, WeaponStats.GLOCK18,
            List.of(new GadgetStack(Gadget.STUN, 2), new GadgetStack(Gadget.FRAG, 3))),
    ASSASSIN("assassin", "Assassin", WeaponStats.VECTOR, WeaponStats.GLOCK18,
            List.of(new GadgetStack(Gadget.STUN, 2), new GadgetStack(Gadget.STUN, 2))),
    SNIPER("sniper", "Sniper", WeaponStats.AWP, WeaponStats.GLOCK18,
            List.of(new GadgetStack(Gadget.FRAG, 3), new GadgetStack(Gadget.STUN, 2))),
    HEAVY("heavy", "Heavy", WeaponStats.HEAVY_RIFLE, WeaponStats.SPAS12,
            List.of(new GadgetStack(Gadget.FRAG, 3), new GadgetStack(Gadget.FRAG, 3)));

    public final String id;
    public final String display;
    public final WeaponStats primary;
    public final WeaponStats secondary;
    public final List<GadgetStack> gadgets;

    GameClass(String id, String display, WeaponStats primary, WeaponStats secondary, List<GadgetStack> gadgets) {
        this.id = id;
        this.display = display;
        this.primary = primary;
        this.secondary = secondary;
        this.gadgets = gadgets;
    }

    public static GameClass byId(String id) {
        for (GameClass c : values()) {
            if (c.id.equals(id)) return c;
        }
        return ASSAULT;
    }

    public record GadgetStack(Gadget gadget, int count) {
    }
}
