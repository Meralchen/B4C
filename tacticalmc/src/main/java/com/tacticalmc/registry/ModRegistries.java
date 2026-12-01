package com.tacticalmc.registry;

import com.tacticalmc.TacticalMod;
import com.tacticalmc.entity.DroneEntity;
import com.tacticalmc.entity.HostageEntity;
import com.tacticalmc.item.DroneControllerItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * Every registry object B4C TaxtixleMC owns. Fields register when the class is
 * initialised; {@link #register()} is called from the main entrypoint to force
 * that initialisation and to attach attribute suppliers and the creative tab.
 */
public final class ModRegistries {
    public static final String MOD_ID = TacticalMod.MOD_ID;

    public static final EntityType<HostageEntity> HOSTAGE = Registry.register(
            Registries.ENTITY_TYPE,
            id("hostage"),
            FabricEntityTypeBuilder.create(SpawnGroup.CREATURE, HostageEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6F, 1.8F))
                    .trackRangeBlocks(96)
                    .trackedUpdateRate(3)
                    .build());

    public static final EntityType<DroneEntity> DRONE = Registry.register(
            Registries.ENTITY_TYPE,
            id("drone"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, DroneEntity::new)
                    .dimensions(EntityDimensions.fixed(0.8F, 0.8F))
                    .trackRangeBlocks(160)
                    .trackedUpdateRate(1)
                    .build());

    public static final Item DRONE_CONTROLLER = Registry.register(
            Registries.ITEM,
            id("drone_controller"),
            new DroneControllerItem(new Item.Settings().maxCount(1)));

    public static final SoundEvent MATCH_FOUND = sound("match_found");
    public static final SoundEvent MATCH_COUNTDOWN = sound("match_countdown");
    public static final SoundEvent ROUND_START = sound("round_start");
    public static final SoundEvent ROUND_END = sound("round_end");
    public static final SoundEvent HOSTAGE_FOUND = sound("hostage_found");
    public static final SoundEvent HOSTAGE_TAKEN = sound("hostage_taken");
    public static final SoundEvent HOSTAGE_LOST = sound("hostage_lost");
    public static final SoundEvent HITMARKER = sound("hitmarker");
    public static final SoundEvent HEADSHOT = sound("headshot");
    public static final SoundEvent KILL = sound("kill");
    public static final SoundEvent FLASHBANG = sound("flashbang");
    public static final SoundEvent DRONE_HUM = sound("drone_hum");
    public static final SoundEvent EXTRACTION = sound("extraction");

    /**
     * Slots for the streamed music the client downloads from GitHub. The audio
     * itself comes from the generated resource pack, which binds each slot to a
     * track, so these ids are always registered and play only when the pack is on.
     */
    public static final List<SoundEvent> MUSIC = List.of(
            sound("music_1"), sound("music_2"), sound("music_3"), sound("music_4"),
            sound("music_5"), sound("music_6"), sound("music_7"), sound("music_8"));

    public static final DefaultParticleType FLASHBANG_PARTICLE = particle("flashbang");
    public static final DefaultParticleType HIT_SPARK = particle("hit_spark");
    public static final DefaultParticleType EXTRACTION_PING = particle("extraction_ping");
    public static final DefaultParticleType DRONE_ROTOR = particle("drone_rotor");

    private ModRegistries() {
    }

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(HOSTAGE, HostageEntity.createHostageAttributes());
        FabricDefaultAttributeRegistry.register(DRONE, DroneEntity.createDroneAttributes());
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT)
                .register(entries -> entries.add(DRONE_CONTROLLER));
    }

    private static SoundEvent sound(String path) {
        Identifier id = id(path);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    private static DefaultParticleType particle(String path) {
        return Registry.register(Registries.PARTICLE_TYPE, id(path), FabricParticleTypes.simple());
    }
}
