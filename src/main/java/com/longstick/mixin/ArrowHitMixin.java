package com.longstick.mixin;

import com.longstick.LongStick;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Все стрелы Multishot из палки наносят урон, а не только первая. */
@Mixin(PersistentProjectileEntity.class)
public abstract class ArrowHitMixin {
    @Inject(method = "onEntityHit", at = @At("HEAD"))
    private void longstick$allPelletsCount(EntityHitResult result, CallbackInfo ci) {
        ItemStack weapon = ((PersistentProjectileEntity) (Object) this).getWeaponStack();
        if (weapon != null && weapon.isOf(LongStick.ITEM)) result.getEntity().timeUntilRegen = 0;
    }
}
