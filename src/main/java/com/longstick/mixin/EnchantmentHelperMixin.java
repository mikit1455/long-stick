package com.longstick.mixin;

import com.longstick.HeldContext;
import com.longstick.LongStick;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

/** Пока палка в руке, чары брони на ней работают. */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    private static final String EACH = "forEachEnchantment(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EquipmentSlot;Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/enchantment/EnchantmentHelper$ContextAwareConsumer;)V";
    private static final String ATTRIBUTES = "applyAttributeModifiers(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V";

    private static boolean longstick$held(ItemStack stack, EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND && stack.isOf(LongStick.ITEM);
    }

    @Inject(method = EACH, at = @At("HEAD"))
    private static void longstick$eachStart(ItemStack stack, EquipmentSlot slot, LivingEntity entity,
                                            @Coerce Object consumer, CallbackInfo ci) {
        if (longstick$held(stack, slot)) HeldContext.ACTIVE.set(true);
    }

    @Inject(method = EACH, at = @At("RETURN"))
    private static void longstick$eachEnd(ItemStack stack, EquipmentSlot slot, LivingEntity entity,
                                          @Coerce Object consumer, CallbackInfo ci) {
        HeldContext.ACTIVE.set(false);
    }

    @Inject(method = ATTRIBUTES, at = @At("HEAD"))
    private static void longstick$attrStart(ItemStack stack, EquipmentSlot slot, BiConsumer<?, ?> consumer, CallbackInfo ci) {
        if (longstick$held(stack, slot)) HeldContext.ACTIVE.set(true);
    }

    @Inject(method = ATTRIBUTES, at = @At("RETURN"))
    private static void longstick$attrEnd(ItemStack stack, EquipmentSlot slot, BiConsumer<?, ?> consumer, CallbackInfo ci) {
        HeldContext.ACTIVE.set(false);
    }
}
