package com.longstick;

import net.minecraft.block.BlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class LongStickItem extends Item {
    public LongStickItem(Settings settings) {
        super(settings);
    }

    // Добывает всё, но со скоростью руки (эффективность добавляется в миксине)
    @Override
    public float getMiningSpeed(ItemStack stack, BlockState state) {
        return 1.0f;
    }

    @Override
    public boolean isCorrectForDrops(ItemStack stack, BlockState state) {
        return true;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.TRIDENT;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        user.setCurrentHand(hand);
        return ActionResult.CONSUME;
    }

    @Override
    public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (!(user instanceof PlayerEntity player)) return false;
        int quickCharge = LongStick.level(stack, Enchantments.QUICK_CHARGE);
        int needed = Math.max(1, 10 - 3 * quickCharge);
        if (getMaxUseTime(stack, user) - remainingUseTicks < needed) return false;

        // Riptide: рывок без воды. Shift + ПКМ всё равно бросает.
        if (LongStick.level(stack, Enchantments.RIPTIDE) > 0 && !player.isSneaking()) {
            float power = Math.min(EnchantmentHelper.getTridentSpinAttackStrength(stack, player), 6.0f);
            Vec3d dash = player.getRotationVector().normalize().multiply(power);
            player.addVelocity(dash.x, dash.y, dash.z);
            player.useRiptide(20, 8.0f, stack);
            if (player.isOnGround()) player.move(MovementType.SELF, new Vec3d(0.0, 1.2, 0.0));
            player.getItemCooldownManager().set(stack, 60);
            world.playSoundFromEntity(null, player, SoundEvents.ITEM_TRIDENT_RIPTIDE_3.value(),
                    SoundCategory.PLAYERS, 1.0f, 1.0f);
            return true;
        }

        // Lunge: рывок вперёд по земле. Shift + ПКМ всё равно бросает.
        int lunge = LongStick.level(stack, Enchantments.LUNGE);
        if (lunge > 0 && !player.isSneaking()) {
            Vec3d look = player.getRotationVector();
            Vec3d dash = new Vec3d(look.x, 0.0, look.z).normalize().multiply(0.6 + 0.4 * Math.min(lunge, 6));
            player.addVelocity(dash.x, 0.2, dash.z);
            player.getItemCooldownManager().set(stack, 40);
            world.playSoundFromEntity(null, player, SoundEvents.ITEM_TRIDENT_THROW.value(),
                    SoundCategory.PLAYERS, 1.0f, 1.2f);
            stack.damage(1, player, EquipmentSlot.MAINHAND);
            return true;
        }

        if (world instanceof ServerWorld serverWorld) {
            boolean infinity = LongStick.level(stack, Enchantments.INFINITY) > 0;
            boolean keep = infinity || player.isInCreativeMode();
            int loyalty = LongStick.level(stack, Enchantments.LOYALTY);
            boolean sneakThrow = player.isSneaking();
            boolean returns = sneakThrow || loyalty > 0;
            float damageScale = sneakThrow && loyalty == 0 ? 0.7f : 1.0f;
            int count = Math.min(9, EnchantmentHelper.getProjectileCount(serverWorld, stack, player, 1));
            stack.damage(1, player, EquipmentSlot.MAINHAND);
            if (stack.isEmpty()) return true;
            ItemStack thrown = stack.copyWithCount(1);

            for (int i = 0; i < count; i++) {
                ThrownStickEntity entity = new ThrownStickEntity(LongStick.THROWN, player, world, thrown.copy());
                // дробовик: узкий разброс, вплотную попадают все
                float offset = i == 0 ? 0.0f : ((i + 1) / 2) * 2.5f * (i % 2 == 0 ? 1 : -1);
                entity.setVelocity(player, player.getPitch(), player.getYaw() + offset, 0.0f, 2.2f, 0.5f);
                entity.setup(i > 0 || keep, returns, Math.max(1, loyalty), damageScale);
                serverWorld.spawnEntity(entity);
            }
            world.playSoundFromEntity(null, player, SoundEvents.ITEM_TRIDENT_THROW.value(),
                    SoundCategory.PLAYERS, 1.0f, 1.0f);
            if (!keep) stack.decrement(1);
        }
        return true;
    }

    @Override
    public void postDamageEntity(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // сбрасываем падение только после Wind Burst и Density
        if (attacker.fallDistance > 1.5) attacker.fallDistance = 0;
        stack.damage(1, attacker, EquipmentSlot.MAINHAND);
    }

    @Override
    public boolean postMine(ItemStack stack, World world, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!world.isClient() && state.getHardness(world, pos) > 0) stack.damage(1, miner, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public void postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!(attacker.getEntityWorld() instanceof ServerWorld world)) return;
        DamageSource source = attacker instanceof PlayerEntity p
                ? attacker.getDamageSources().playerAttack(p)
                : attacker.getDamageSources().mobAttack(attacker);

        // Density: удар с падения
        if (attacker.fallDistance > 1.5) {
            float perBlock = EnchantmentHelper.getSmashDamagePerFallenBlock(world, stack, target, source, 0.0f);
            if (perBlock > 0) {
                target.timeUntilRegen = 0;
                target.damage(world, source, (float) (perBlock * attacker.fallDistance));
            }
        }

        // Multishot: широкий взмах по всем перед тобой
        int multishot = LongStick.level(stack, Enchantments.MULTISHOT);
        if (multishot <= 0) return;
        double radius = 2.0 + 0.5 * Math.min(multishot, 6);
        Vec3d look = attacker.getRotationVector();
        for (LivingEntity other : world.getEntitiesByClass(LivingEntity.class,
                attacker.getBoundingBox().expand(radius), e -> e != attacker && e != target && e.isAlive())) {
            if (attacker.isTeammate(other) || attacker.distanceTo(other) > radius) continue;
            Vec3d to = new Vec3d(other.getX() - attacker.getX(), 0, other.getZ() - attacker.getZ()).normalize();
            if (to.dotProduct(new Vec3d(look.x, 0, look.z).normalize()) < 0.3) continue;
            float damage = EnchantmentHelper.getDamage(world, stack, other, source, 2.0f);
            if (other.damage(world, source, damage)) {
                other.takeKnockback(0.4 + 0.2 * LongStick.level(stack, Enchantments.KNOCKBACK),
                        attacker.getX() - other.getX(), attacker.getZ() - other.getZ());
            }
        }
    }
}
