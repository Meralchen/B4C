package com.tacticalmc.loadout;

/**
 * The two throwables every kit carries. {@code itemKey} points at the CGM
 * grenade items through {@link CgmBridge}; the mod supplies the throwing
 * behaviour, so there is no local copy of it.
 */
public enum Gadget {
    FRAG("frag", "Frag", "grenade"),
    STUN("stun", "Stun", "stunGrenade");

    private final String id;
    private final String display;
    private final String itemKey;

    Gadget(String id, String display, String itemKey) {
        this.id = id;
        this.display = display;
        this.itemKey = itemKey;
    }

    public String id() {
        return this.id;
    }

    public String display() {
        return this.display;
    }

    /** Key into {@code ModConfigs.CgmItems}. */
    public String itemKey() {
        return this.itemKey;
    }
}
