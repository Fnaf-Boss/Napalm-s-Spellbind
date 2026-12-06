package com.npcspellbind;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

import java.util.List;

@EventBusSubscriber(modid = NpcSpellbind.MODID, bus = Bus.MOD)
public class NpcAttributeSetup {

    private static final List<Holder<Attribute>> IRON_ATTRIBUTES = List.of(
            AttributeRegistry.MAX_MANA,
            AttributeRegistry.MANA_REGEN,
            AttributeRegistry.COOLDOWN_REDUCTION,
            AttributeRegistry.SPELL_POWER,
            AttributeRegistry.SPELL_RESIST,
            AttributeRegistry.CAST_TIME_REDUCTION,
            AttributeRegistry.SUMMON_DAMAGE,
            AttributeRegistry.CASTING_MOVESPEED,
            AttributeRegistry.FIRE_MAGIC_RESIST,
            AttributeRegistry.ICE_MAGIC_RESIST,
            AttributeRegistry.LIGHTNING_MAGIC_RESIST,
            AttributeRegistry.HOLY_MAGIC_RESIST,
            AttributeRegistry.ENDER_MAGIC_RESIST,
            AttributeRegistry.BLOOD_MAGIC_RESIST,
            AttributeRegistry.EVOCATION_MAGIC_RESIST,
            AttributeRegistry.NATURE_MAGIC_RESIST,
            AttributeRegistry.ELDRITCH_MAGIC_RESIST,
            AttributeRegistry.FIRE_SPELL_POWER,
            AttributeRegistry.ICE_SPELL_POWER,
            AttributeRegistry.LIGHTNING_SPELL_POWER,
            AttributeRegistry.HOLY_SPELL_POWER,
            AttributeRegistry.ENDER_SPELL_POWER,
            AttributeRegistry.BLOOD_SPELL_POWER,
            AttributeRegistry.EVOCATION_SPELL_POWER,
            AttributeRegistry.NATURE_SPELL_POWER,
            AttributeRegistry.ELDRITCH_SPELL_POWER
    );

    @SubscribeEvent
    public static void addNpcAttributes(EntityAttributeModificationEvent event) {
        for (EntityType<? extends LivingEntity> type : event.getTypes()) {
            if (!EntityType.getKey(type).getNamespace().equals("easy_npc")) {
                continue;
            }

            for (Holder<Attribute> attribute : IRON_ATTRIBUTES) {
                if (!event.has(type, attribute)) {
                    event.add(type, attribute);
                }
            }
        }
    }
}