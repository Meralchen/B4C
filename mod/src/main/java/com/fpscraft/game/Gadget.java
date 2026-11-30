package com.fpscraft.game;

/** Throwable gadgets carried by the kits. */
public enum Gadget {
    FRAG("frag_grenade", "Frag Grenade", 45),
    STUN("stun_grenade", "Stun Grenade", 35);

    public final String itemId;
    public final String display;
    public final int fuseTicks;

    Gadget(String itemId, String display, int fuseTicks) {
        this.itemId = itemId;
        this.display = display;
        this.fuseTicks = fuseTicks;
    }
}
