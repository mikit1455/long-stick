package com.longstick;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttackRangeComponent;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

public class LongStick implements ModInitializer {
    public static final String ID = "longstick";
    public static final int MAX_LEVEL = 30;

    public static final RegistryKey<Item> ITEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, Identifier.of(ID, "long_stick"));
    public static final RegistryKey<EntityType<?>> ENTITY_KEY =
            RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ID, "thrown_stick"));

    public static Item ITEM;
    public static EntityType<ThrownStickEntity> THROWN;

    @Override
    public void onInitialize() {
        // Урон 2 (железное копьё: 3), скорость атаки 0.75 (железное копьё: 1.05)
        AttributeModifiersComponent stats = AttributeModifiersComponent.builder()
                .add(EntityAttributes.ATTACK_DAMAGE, new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
                        1.0, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .add(EntityAttributes.ATTACK_SPEED, new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
                        -3.25, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .build();

        ITEM = Registry.register(Registries.ITEM, ITEM_KEY, new LongStickItem(new Item.Settings()
                .registryKey(ITEM_KEY)
                .maxDamage(500)
                .repairable(Items.STICK)
                .enchantable(15)
                .attributeModifiers(stats)
                // дальность копья (4.5 блока), но бить можно и вплотную
                .component(DataComponentTypes.ATTACK_RANGE,
                        new AttackRangeComponent(0.0f, 4.5f, 0.0f, 6.5f, 0.125f, 0.5f))));

        THROWN = Registry.register(Registries.ENTITY_TYPE, ENTITY_KEY, EntityType.Builder
                .<ThrownStickEntity>create(ThrownStickEntity::new, SpawnGroup.MISC)
                .dimensions(0.5f, 0.5f)
                .maxTrackingRange(8)
                .trackingTickInterval(2)
                .build(ENTITY_KEY));

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(ITEM));
    }

    private static boolean isTrident(RegistryEntry<Enchantment> e) {
        return e.matchesKey(Enchantments.RIPTIDE) || e.matchesKey(Enchantments.LOYALTY)
                || e.matchesKey(Enchantments.CHANNELING) || e.matchesKey(Enchantments.IMPALING);
    }

    /** Либо чары трезубца, либо Lunge. */
    public static boolean conflicts(RegistryEntry<Enchantment> a, RegistryEntry<Enchantment> b) {
        return (a.matchesKey(Enchantments.LUNGE) && isTrident(b))
                || (b.matchesKey(Enchantments.LUNGE) && isTrident(a));
    }

    /** Эти чары на палку не накладываются. */
    public static boolean banned(RegistryEntry<Enchantment> e) {
        return e.matchesKey(Enchantments.WIND_BURST) || e.matchesKey(Enchantments.SWEEPING_EDGE);
    }

    public static int level(ItemStack stack, RegistryKey<Enchantment> key) {
        for (var entry : stack.getEnchantments().getEnchantmentEntries()) {
            if (entry.getKey().matchesKey(key)) return entry.getIntValue();
        }
        return 0;
    }

    /** Чем выше уровни и чем их больше, тем дороже. Sharpness 30 = 31, три мелких чара = около 3. */
    public static int surcharge(ItemStack stack) {
        int squares = 0;
        int count = 0;
        for (var entry : stack.getEnchantments().getEnchantmentEntries()) {
            squares += entry.getIntValue() * entry.getIntValue();
            count++;
        }
        return squares / 30 + count;
    }
}
