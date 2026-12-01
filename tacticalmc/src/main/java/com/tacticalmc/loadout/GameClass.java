package com.tacticalmc.loadout;

import java.util.List;

/**
 * The five playable kits from {@code docs/01-GAME-SPEC.md}. Each is a primary, a
 * secondary and two gadget stacks, plus four stacks of oak planks (the
 * barricade stack) that {@link LoadoutService} adds to every kit.
 *
 * <p>Weapon numbers are the spec's, not CGM's: the mod's own datapack sets its
 * magazine sizes, and the tactical rules own damage, spread and reserve through
 * their own tables. The item ids behind the labels come from
 * {@code ModConfigs.CgmItems}, which is what makes the kits work against a
 * different CGM build without recompiling.
 */
public enum GameClass {
    ASSAULT("assault", "Assault",
            new KitWeapon("assaultRifle", "AK-47", 30, 90, "basicBullet",
                    List.of(new KitWeapon.Attachment(AttachmentSlot.SCOPE, "shortScope"))),
            new KitWeapon("pistol", "Glock-18", 17, 51, "basicBullet", List.of()),
            List.of(new GadgetStack(Gadget.FRAG, 3), new GadgetStack(Gadget.STUN, 2))),
    RECON("recon", "Recon",
            new KitWeapon("rifle", "M4A1", 30, 90, "advancedBullet",
                    List.of(new KitWeapon.Attachment(AttachmentSlot.SCOPE, "mediumScope"))),
            new KitWeapon("pistol", "Glock-18", 17, 51, "basicBullet", List.of()),
            List.of(new GadgetStack(Gadget.STUN, 2), new GadgetStack(Gadget.FRAG, 3))),
    ASSASSIN("assassin", "Assassin",
            new KitWeapon("machinePistol", "Vector", 25, 100, "basicBullet",
                    List.of(new KitWeapon.Attachment(AttachmentSlot.BARREL, "silencer"))),
            new KitWeapon("pistol", "Glock-18", 17, 51, "basicBullet", List.of()),
            List.of(new GadgetStack(Gadget.STUN, 2), new GadgetStack(Gadget.STUN, 2))),
    SNIPER("sniper", "Sniper",
            new KitWeapon("rifle", "AWP", 5, 25, "advancedBullet",
                    List.of(new KitWeapon.Attachment(AttachmentSlot.SCOPE, "longScope"))),
            new KitWeapon("pistol", "Glock-18", 17, 51, "basicBullet", List.of()),
            List.of(new GadgetStack(Gadget.FRAG, 3), new GadgetStack(Gadget.STUN, 2))),
    HEAVY("heavy", "Heavy",
            new KitWeapon("heavyRifle", "Heavy Rifle", 20, 80, "advancedBullet",
                    List.of(new KitWeapon.Attachment(AttachmentSlot.UNDER_BARREL, "specialisedGrip"))),
            new KitWeapon("shotgun", "SPAS-12", 7, 28, "shell", List.of()),
            List.of(new GadgetStack(Gadget.FRAG, 3), new GadgetStack(Gadget.FRAG, 3)));

    /** Stacks of oak planks every kit carries for barricades. */
    public static final int PLANK_STACKS = 4;
    /** Size of each plank stack. */
    public static final int PLANK_COUNT = 64;

    private final String id;
    private final String display;
    private final KitWeapon primary;
    private final KitWeapon secondary;
    private final List<GadgetStack> gadgets;

    GameClass(String id, String display, KitWeapon primary, KitWeapon secondary, List<GadgetStack> gadgets) {
        this.id = id;
        this.display = display;
        this.primary = primary;
        this.secondary = secondary;
        this.gadgets = List.copyOf(gadgets);
    }

    public String id() {
        return this.id;
    }

    public String display() {
        return this.display;
    }

    public KitWeapon primary() {
        return this.primary;
    }

    public KitWeapon secondary() {
        return this.secondary;
    }

    public List<GadgetStack> gadgets() {
        return this.gadgets;
    }

    /** How many of {@code gadget} the kit carries, across its stacks. */
    public int count(Gadget gadget) {
        int total = 0;
        for (GadgetStack stack : this.gadgets) {
            if (stack.gadget() == gadget) {
                total += stack.count();
            }
        }
        return total;
    }

    /** Case-insensitive lookup; unknown or blank ids fall back to Assault. */
    public static GameClass byId(String id) {
        if (id != null) {
            String value = id.trim();
            for (GameClass gameClass : values()) {
                if (gameClass.id.equalsIgnoreCase(value) || gameClass.name().equalsIgnoreCase(value)) {
                    return gameClass;
                }
            }
        }
        return ASSAULT;
    }

    /** A gadget the kit carries and how many of them. */
    public record GadgetStack(Gadget gadget, int count) {
        public GadgetStack {
            if (gadget == null) {
                throw new IllegalArgumentException("gadget is required");
            }
            count = Math.max(0, count);
        }
    }
}
