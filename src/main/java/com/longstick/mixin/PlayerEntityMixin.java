package com.longstick.mixin;

import com.longstick.LongStick;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "getBlockBreakingSpeed", at = @At("RETURN"), cancellable = true)
    private void longstick$handSpeed(BlockState state, CallbackInfoReturnable<Float> cir) {
        ItemStack stack = ((PlayerEntity) (Object) this).getStackInHand(Hand.MAIN_HAND);
        if (!stack.isOf(LongStick.ITEM)) return;
        float speed = cir.getReturnValueF();
        int efficiency = LongStick.level(stack, Enchantments.EFFICIENCY);
        if (efficiency > 0) speed += efficiency * efficiency + 1;
        // "правильный инструмент" ускоряет в 100/30 раз; убираем, чтобы скорость была как рукой
        if (state.isToolRequired()) speed *= 0.3f;
        cir.setReturnValue(speed);
    }

    @ModifyVariable(method = "applyEnchantmentCosts", at = @At("HEAD"), argsOnly = true)
    private int longstick$extraCost(int levels, ItemStack stack) {
        return stack.isOf(LongStick.ITEM) ? levels + LongStick.surcharge(stack) : levels;
    }
}
