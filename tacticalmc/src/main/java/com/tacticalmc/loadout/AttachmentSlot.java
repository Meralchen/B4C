package com.tacticalmc.loadout;

/**
 * The four attachment slots CGM understands. The NBT keys are CGM's own
 * ({@code Scope}, {@code Barrel}, {@code Stock}, {@code Under_Barrel}), read
 * straight from the mod's {@code IAttachment.Type.getTagKey()}, so a gun built
 * here is the same stack the attachment screen would leave behind.
 */
public enum AttachmentSlot {
    SCOPE("Scope"),
    BARREL("Barrel"),
    STOCK("Stock"),
    UNDER_BARREL("Under_Barrel");

    private final String nbtKey;

    AttachmentSlot(String nbtKey) {
        this.nbtKey = nbtKey;
    }

    /** Compound key inside the stack's {@code Attachments} compound. */
    public String nbtKey() {
        return this.nbtKey;
    }
}
