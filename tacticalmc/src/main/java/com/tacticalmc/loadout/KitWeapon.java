package com.tacticalmc.loadout;

import java.util.ArrayList;
import java.util.List;

/**
 * One kit weapon: which CGM item to resolve, the label the HUD shows, its
 * magazine and reserve, which ammo item it loads, and the attachments that were
 * "installed" into it. Item ids live in {@code ModConfigs.CgmItems} and are
 * looked up by key in {@link CgmBridge}, so nothing points at a
 * {@code com.mrcrayfish.guns} class.
 *
 * <p>A constructed gun is a base item plus attachments: the sniper is a
 * {@code rifle} with a long scope, not a separate item.
 */
public record KitWeapon(String itemKey, String label, int magazine, int reserve, String ammoKey,
                        List<Attachment> attachments) {

    /** One attachment and the slot it occupies. */
    public record Attachment(AttachmentSlot slot, String itemKey) {
        public Attachment {
            if (slot == null) {
                throw new IllegalArgumentException("attachment slot is required");
            }
            if (itemKey == null || itemKey.isBlank()) {
                throw new IllegalArgumentException("attachment item key is required");
            }
        }
    }

    public KitWeapon {
        if (itemKey == null || itemKey.isBlank()) {
            throw new IllegalArgumentException("weapon item key is required");
        }
        if (ammoKey == null || ammoKey.isBlank()) {
            throw new IllegalArgumentException("weapon ammo key is required");
        }
        label = label == null || label.isBlank() ? itemKey : label.trim();
        magazine = Math.max(1, magazine);
        reserve = Math.max(0, reserve);
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }

    /** Rounds the player carries for this weapon, magazine included. */
    public int totalAmmo() {
        return this.magazine + this.reserve;
    }

    /** A copy with one more attachment, for the loadout screen's previews. */
    public KitWeapon with(AttachmentSlot slot, String attachmentKey) {
        List<Attachment> merged = new ArrayList<>();
        for (Attachment attachment : this.attachments) {
            if (attachment.slot() != slot) {
                merged.add(attachment);
            }
        }
        merged.add(new Attachment(slot, attachmentKey));
        return new KitWeapon(this.itemKey, this.label, this.magazine, this.reserve, this.ammoKey, merged);
    }

    /** The attachment in {@code slot}, or null when the weapon has none. */
    public Attachment attachment(AttachmentSlot slot) {
        for (Attachment attachment : this.attachments) {
            if (attachment.slot() == slot) {
                return attachment;
            }
        }
        return null;
    }
}
