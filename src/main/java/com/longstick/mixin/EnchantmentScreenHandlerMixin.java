package com.longstick.mixin;

import java.util.ArrayList;
import java.util.List;

import com.longstick.LongStick;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.EnchantmentScreenHandler;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentScreenHandler.class)
public abstract class EnchantmentScreenHandlerMixin {
    @Shadow @Final private Inventory inventory;
    @Shadow @Final private ScreenHandlerContext context;
    @Shadow @Final private Random random;
    @Shadow @Final private Property seed;
    @Shadow @Final public int[] enchantmentPower;

    @Inject(method = "generateEnchantments", at = @At("HEAD"), cancellable = true)
    private void longstick$anyEnchantment(DynamicRegistryManager registries, ItemStack stack, int slot, int level,
                                          CallbackInfoReturnable<List<EnchantmentLevelEntry>> cir) {
        if (!stack.isOf(LongStick.ITEM)) return;
        random.setSeed(seed.get() + slot);

        List<RegistryEntry<Enchantment>> pool = new ArrayList<>();
        registries.getOrThrow(RegistryKeys.ENCHANTMENT).streamEntries()
                .filter(e -> !LongStick.banned(e))
                .forEach(pool::add);

        List<EnchantmentLevelEntry> picked = new ArrayList<>();
        int wanted = slot == 2 && random.nextBoolean() ? 2 : 1;
        while (picked.size() < wanted && !pool.isEmpty()) {
            RegistryEntry<Enchantment> entry = pool.remove(random.nextInt(pool.size()));
            int current = stack.getEnchantments().getLevel(entry);
            boolean single = entry.value().getMaxLevel() == 1 && !entry.matchesKey(Enchantments.MULTISHOT);
            int cap = single ? 1 : LongStick.MAX_LEVEL;
            if (current >= cap) continue;
            boolean blocked = stack.getEnchantments().getEnchantments().stream()
                    .anyMatch(other -> LongStick.conflicts(entry, other))
                    || picked.stream().anyMatch(other -> LongStick.conflicts(entry, other.enchantment()));
            if (blocked) continue;
            // новый уровень прибавляется к старому
            picked.add(new EnchantmentLevelEntry(entry, Math.min(cap, current + 1 + random.nextInt(slot + 1))));
        }
        cir.setReturnValue(picked);
    }

    @Inject(method = "onContentChanged", at = @At("TAIL"))
    private void longstick$raiseCost(Inventory changed, CallbackInfo ci) {
        ItemStack stack = inventory.getStack(0);
        if (changed != inventory || !stack.isOf(LongStick.ITEM)) return;
        if (context.get((world, pos) -> true).isEmpty()) return; // только сервер
        for (int i = 0; i < 3; i++) {
            if (enchantmentPower[i] > 0) enchantmentPower[i] += LongStick.surcharge(stack);
        }
        ((EnchantmentScreenHandler) (Object) this).sendContentUpdates();
    }
}
