package io.vbtm.spawnersizecap;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Caps the size of spawner-spawned mobs at 100%.
 * <p>
 * Order of events for a spawner mob on NeoForge 1.21.1: {@code FinalizeSpawnEvent} (Apotheosis rolls its elite here
 * at LOW priority and only <em>marks</em> the mob), then {@code EntityJoinLevelEvent} (Improved Mobs applies its
 * difficulty attributes at NORMAL, Apotheosis transforms the marked elite at LOWEST). This mod remembers the spawn
 * type in the finalize event and runs the cap from a server task scheduled during the join event, which executes
 * after every join listener regardless of registration order. The flag lives in the mob's persistent data, so a
 * capped mob is re-checked whenever it is loaded again.
 */
@Mod(SpawnerSizeCap.MOD_ID)
public final class SpawnerSizeCap {
    public static final String MOD_ID = "vbtm_spawnersizecap";
    private static final Logger LOGGER = LoggerFactory.getLogger("vbtm-spawner-size-cap");
    private static final String FLAG = "vbtm_spawner_spawned";
    /** -Dvbtm.sizecap.testAll=true makes every spawn type count as a spawner (test servers only). */
    private static final boolean TEST_ALL = Boolean.getBoolean("vbtm.sizecap.testAll");

    public SpawnerSizeCap(IEventBus modBus) {
        NeoForge.EVENT_BUS.register(this);
        if (TEST_ALL) LOGGER.warn("vbtm.sizecap.testAll is set: ALL spawn types are treated as spawner spawns. Do not run this on a real server.");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFinalizeSpawn(FinalizeSpawnEvent e) {
        MobSpawnType type = e.getSpawnType();
        if (!TEST_ALL && type != MobSpawnType.SPAWNER && type != MobSpawnType.TRIAL_SPAWNER) return;
        Mob mob = e.getEntity();
        mob.getPersistentData().putBoolean(FLAG, true);
        cap(mob, "finalize");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide()) return;
        Entity entity = e.getEntity();
        if (!(entity instanceof Mob mob)) return;
        CompoundTag data = mob.getPersistentData();
        if (!data.getBoolean(FLAG)) return;
        cap(mob, "join");
        MinecraftServer server = e.getLevel().getServer();
        if (server != null) server.execute(() -> { if (mob.isAlive()) cap(mob, "post-join"); });
    }

    private static void cap(Mob mob, String stage) {
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (scale == null || scale.getValue() <= 1.0) return;
        double before = scale.getValue();
        List<String> removed = new ArrayList<>();
        for (AttributeModifier m : new ArrayList<>(scale.getModifiers())) {
            if (m.amount() > 0) { scale.removeModifier(m.id()); removed.add(m.id() + "=" + m.amount() + "(" + m.operation() + ")"); }
        }
        if (scale.getValue() > 1.0) { scale.setBaseValue(Math.min(scale.getBaseValue(), 1.0)); removed.add("base->1.0"); }
        mob.refreshDimensions();
        LOGGER.info("Capped spawner-spawned {} at {} from {}x to {}x [{}]: removed {}", mob.getType().builtInRegistryHolder().key().location(),
                mob.blockPosition(), String.format("%.2f", before), String.format("%.2f", scale.getValue()), stage, removed);
    }
}
