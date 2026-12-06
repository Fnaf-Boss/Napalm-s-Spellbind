package com.npcspellbind.client;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.spells.CastingMobAimingData;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = "npc_spellbind", value = Dist.CLIENT)
public class NpcBeamRenderer {

    private static final class Beam {
        private final double targetX;
        private final double targetY;
        private final double targetZ;
        private final long expiresAt;
        private long lastFallbackTick = Long.MIN_VALUE;

        private Beam(double targetX, double targetY, double targetZ, long expiresAt) {
            this.targetX = targetX;
            this.targetY = targetY;
            this.targetZ = targetZ;
            this.expiresAt = expiresAt;
        }
    }

    private static final Map<Integer, Beam> BEAMS = new ConcurrentHashMap<>();

    private static final Field AIM_POSITION = findAimField("aimPosition");
    private static final Field LAST_AIM_POSITION = findAimField("lastAimPosition");

    private static Field findAimField(String name) {
        try {
            Field field = CastingMobAimingData.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static void setBeam(int entityId, double targetX, double targetY, double targetZ,
                               int durationTicks) {
        long expiresAt = gameTime() + Math.max(durationTicks, 10) + 20L;
        BEAMS.put(entityId, new Beam(targetX, targetY, targetZ, expiresAt));
    }

    public static void clearBeam(int entityId) {
        BEAMS.remove(entityId);
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity living = event.getEntity();
        Beam beam = BEAMS.get(living.getId());

        if (beam == null) {
            return;
        }

        long now = living.level().getGameTime();
        if (now > beam.expiresAt) {
            BEAMS.remove(living.getId(), beam);
            return;
        }

        try {
            updateAimData(living, beam);
            io.redspace.ironsspellbooks.render.SpellRenderingHelper.renderRayOfSiphoning(
                    living,
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPartialTick()
            );
        } catch (Exception ignored) {
            spawnFallback(living, beam, now);
        }
    }

    private static void updateAimData(LivingEntity living, Beam beam) {
        MagicData magicData = MagicData.getPlayerMagicData(living);
        if (magicData == null) {
            return;
        }

        Object additionalData = magicData.getAdditionalCastData();
        CastingMobAimingData aimData;
        if (additionalData instanceof CastingMobAimingData existing) {
            aimData = existing;
        } else {
            aimData = new CastingMobAimingData();
            magicData.setAdditionalCastData(aimData);
        }

        Vec3 target = new Vec3(beam.targetX, beam.targetY, beam.targetZ);
        try {
            if (AIM_POSITION != null) {
                AIM_POSITION.set(aimData, target);
            }
            if (LAST_AIM_POSITION != null) {
                LAST_AIM_POSITION.set(aimData, target);
            }
        } catch (IllegalAccessException ignored) {
            // The beam renderer can still try using the spell's current aim data.
        }
    }

    private static void spawnFallback(LivingEntity living, Beam beam, long gameTime) {
        if (beam.lastFallbackTick != Long.MIN_VALUE
                && gameTime >= beam.lastFallbackTick
                && gameTime - beam.lastFallbackTick < 4) {
            return;
        }

        beam.lastFallbackTick = gameTime;
        Vec3 start = living.getEyePosition();

        for (int i = 0; i <= 4; i++) {
            double progress = i / 4.0D;
            double x = start.x + (beam.targetX - start.x) * progress;
            double y = start.y + (beam.targetY - start.y) * progress;
            double z = start.z + (beam.targetZ - start.z) * progress;

            living.level().addParticle(ParticleTypes.END_ROD, x, y, z, 0.0D, 0.0D, 0.0D);
        }
    }

    private static long gameTime() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? 0L : minecraft.level.getGameTime();
    }
}