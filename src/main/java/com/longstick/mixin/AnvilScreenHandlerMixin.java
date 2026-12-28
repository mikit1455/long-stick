package com.longstick.mixin;

import com.longstick.LongStick;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.Property;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Наковальня складывает уровни: Knockback 1 + Knockback 4 = 5. */
@Mixin(AnvilScreenHandler.class)
public abstract class AnvilScreenHandlerMixin {
    @Shadow @Final private Property levelCost;
    @Shadow private int repairItemUsage;
    @Shadow private String newItemName;

    @Inject(method = "updateResult", at = @At("HEAD"), cancellable = true)
    private void longstick$addLevels(CallbackInfo ci) {
        AnvilScreenHandler self = (AnvilScreenHandler) (Object) this;
        ItemStack left = self.getSlot(0).getStack();
        ItemStack right = self.getSlot(1).getStack();
        if (!left.isOf(LongStick.ITEM)) return;

        ItemEnchantmentsComponent added;
        if (right.isOf(LongStick.ITEM)) {
            added = right.getEnchantments();
        } else if (right.isOf(Items.ENCHANTED_BOOK)) {
            added = right.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
        } else {
            return;
        }
        if (added.getEnchantmentEntries().isEmpty()) return;

        ItemStack result = left.copy();
        ItemEnchantmentsComponent.Builder builder = new ItemEnchantmentsComponent.Builder(left.getEnchantments());
        for (var entry : added.getEnchantmentEntries()) {
            var enchantment = entry.getKey();
            if (LongStick.banned(enchantment)) continue;
            if (builder.build().getEnchantments().stream()
                    .anyMatch(other -> LongStick.conflicts(enchantment, other))) continue;
            boolean single = enchantment.value().getMaxLevel() == 1 && !enchantment.matchesKey(Enchantments.MULTISHOT);
            int sum = builder.getLevel(enchantment) + entry.getIntValue();
            builder.set(enchantment, Math.min(single ? 1 : LongStick.MAX_LEVEL, sum));
        }
        if (builder.build().equals(left.getEnchantments())) {
            self.getSlot(2).setStack(ItemStack.EMPTY);
            levelCost.set(0);
            ci.cancel();
            return;
        }
        EnchantmentHelper.set(result, builder.build());
        if (newItemName != null && !newItemName.isBlank() && !newItemName.equals(left.getName().getString())) {
            result.set(DataComponentTypes.CUSTOM_NAME, Text.literal(newItemName));
        }

        repairItemUsage = 0;
        // не выше 39, иначе наковальня пишет "слишком дорого"
        levelCost.set(Math.min(39, Math.max(1, LongStick.surcharge(result))));
        self.getSlot(2).setStack(result);
        self.sendContentUpdates();
        ci.cancel();
    }
}
