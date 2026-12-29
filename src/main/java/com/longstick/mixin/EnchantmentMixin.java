package com.longstick.mixin;

import com.longstick.HeldContext;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Enchantment.class)
public abstract class EnchantmentMixin {
    @Inject(method = "slotMatches", at = @At("HEAD"), cancellable = true)
    private void longstick$anySlotWhileHeld(EquipmentSlot slot, CallbackInfoReturnable<Boolean> cir) {
        if (slot == EquipmentSlot.MAINHAND && HeldContext.ACTIVE.get()) cir.setReturnValue(true);
    }
}
