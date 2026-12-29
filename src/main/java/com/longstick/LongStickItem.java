package com.longstick;

import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArrowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.registry.RegistryKey;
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

    // Без подходящих чар ПКМ не делает ничего
    private static boolean has(ItemStack stack, RegistryKey<Enchantment> key) {
        return LongStick.level(stack, key) > 0;
    }

    private static boolean canDash(ItemStack stack) {
        return has(stack, Enchantments.RIPTIDE) || has(stack, Enchantments.LUNGE);
    }

    private static boolean canShoot(ItemStack stack) {
        return has(stack, Enchantments.POWER) || has(stack, Enchantments.PUNCH) || has(stack, Enchantments.FLAME)
                || has(stack, Enchantments.INFINITY) || has(stack, Enchantments.MULTISHOT)
                || has(stack, Enchantments.PIERCING) || has(stack, Enchantments.QUICK_CHARGE);
    }

    private static boolean canThrow(ItemStack stack) {
        return has(stack, Enchantments.LOYALTY) || has(stack, Enchantments.CHANNELING)
                || has(stack, Enchantments.IMPALING);
    }

    private enum Mode { NONE, DASH, SHOOT, THROW }

    /** Shift + ПКМ: бросок. Обычный ПКМ: рывок, потом стрельба, потом бросок. */
    private static Mode mode(ItemStack stack, boolean sneaking) {
        if (sneaking && canThrow(stack)) return Mode.THROW;
        if (canDash(stack)) return Mode.DASH;
        if (canShoot(stack)) return Mode.SHOOT;
        return canThrow(stack) ? Mode.THROW : Mode.NONE;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        if (canDash(stack)) return UseAction.TRIDENT;
        if (canShoot(stack)) return UseAction.BOW;
        return canThrow(stack) ? UseAction.TRIDENT : UseAction.NONE;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        Mode mode = mode(stack, user.isSneaking());
        if (mode == Mode.NONE) return ActionResult.PASS;
        if (mode == Mode.SHOOT && !has(stack, Enchantments.INFINITY) && !user.isInCreativeMode()
                && findArrow(user).isEmpty()) {
            return ActionResult.FAIL;
        }
        user.setCurrentHand(hand);
        return ActionResult.CONSUME;
    }

    private static ItemStack findArrow(PlayerEntity player) {
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack candidate = player.getInventory().getStack(i);
            if (candidate.getItem() instanceof ArrowItem) return candidate;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (!(user instanceof PlayerEntity player)) return false;
        int used = getMaxUseTime(stack, user) - remainingUseTicks;
        int quickCharge = LongStick.level(stack, Enchantments.QUICK_CHARGE);
        switch (mode(stack, player.isSneaking())) {
            case DASH:
                if (used < 10) return false;
                dash(stack, world, player);
                return true;
            case SHOOT:
                float pull = Math.min(1.0f, used / (float) Math.max(1, 20 - 5 * quickCharge));
                if (pull < 0.15f) return false;
                if (world instanceof ServerWorld serverWorld) shoot(stack, serverWorld, player, pull);
                return true;
            case THROW:
                if (used < 10) return false;
                if (world instanceof ServerWorld serverWorld) throwStick(stack, serverWorld, player);
                return true;
            default:
                return false;
        }
    }

    private void dash(ItemStack stack, World world, PlayerEntity player) {
        if (has(stack, Enchantments.RIPTIDE)) {
            float power = Math.min(EnchantmentHelper.getTridentSpinAttackStrength(stack, player), 6.0f);
            Vec3d dash = player.getRotationVector().normalize().multiply(power);
            player.addVelocity(dash.x, dash.y, dash.z);
            player.useRiptide(20, 8.0f, stack);
            if (player.isOnGround()) player.move(MovementType.SELF, new Vec3d(0.0, 1.2, 0.0));
            player.getItemCooldownManager().set(stack, 60);
            world.playSoundFromEntity(null, player, SoundEvents.ITEM_TRIDENT_RIPTIDE_3.value(),
                    SoundCategory.PLAYERS, 1.0f, 1.0f);
        } else {
            int lunge = LongStick.level(stack, Enchantments.LUNGE);
            Vec3d look = player.getRotationVector();
            Vec3d dash = new Vec3d(look.x, 0.0, look.z).normalize().multiply(0.6 + 0.4 * Math.min(lunge, 6));
            player.addVelocity(dash.x, 0.2, dash.z);
            player.getItemCooldownManager().set(stack, 40);
            world.playSoundFromEntity(null, player, SoundEvents.ITEM_TRIDENT_THROW.value(),
                    SoundCategory.PLAYERS, 1.0f, 1.2f);
        }
        stack.damage(1, player, EquipmentSlot.MAINHAND);
    }

    private void shoot(ItemStack stack, ServerWorld world, PlayerEntity player, float pull) {
        boolean free = has(stack, Enchantments.INFINITY) || player.isInCreativeMode();
        ItemStack found = findArrow(player);
        if (found.isEmpty() && !free) return;
        ItemStack ammo = found.isEmpty() ? new ItemStack(Items.ARROW) : found.copyWithCount(1);
        ArrowItem arrowItem = (ArrowItem) ammo.getItem();
        ItemStack weapon = stack.copy();
        int count = Math.min(9, EnchantmentHelper.getProjectileCount(world, stack, player, 1));

        for (int i = 0; i < count; i++) {
            PersistentProjectileEntity arrow = arrowItem.createArrow(world, ammo, player, weapon);
            // дробовик: узкий разброс, вплотную попадают все
            float offset = i == 0 ? 0.0f : ((i + 1) / 2) * 2.5f * (i % 2 == 0 ? 1 : -1);
            arrow.setVelocity(player, player.getPitch(), player.getYaw() + offset, 0.0f, pull * 3.0f, 0.5f);
            if (pull >= 1.0f) arrow.setCritical(true);
            if (i > 0 || free) arrow.pickupType = PersistentProjectileEntity.PickupPermission.CREATIVE_ONLY;
            ProjectileEntity.spawn(arrow, world, ammo);
        }
        if (!free) found.decrement(1);
        world.playSoundFromEntity(null, player, SoundEvents.ENTITY_ARROW_SHOOT,
                SoundCategory.PLAYERS, 1.0f, 1.0f);
        stack.damage(1, player, EquipmentSlot.MAINHAND);
    }

    private void throwStick(ItemStack stack, ServerWorld world, PlayerEntity player) {
        boolean keep = has(stack, Enchantments.INFINITY) || player.isInCreativeMode();
        stack.damage(1, player, EquipmentSlot.MAINHAND);
        if (stack.isEmpty()) return;
        ItemStack thrown = stack.copyWithCount(1);
        int count = Math.min(9, EnchantmentHelper.getProjectileCount(world, stack, player, 1));

        for (int i = 0; i < count; i++) {
            ThrownStickEntity entity = new ThrownStickEntity(LongStick.THROWN, player, world, thrown);
            float offset = i == 0 ? 0.0f : ((i + 1) / 2) * 2.5f * (i % 2 == 0 ? 1 : -1);
            entity.setVelocity(player, player.getPitch(), player.getYaw() + offset, 0.0f, 2.5f, 0.5f);
            entity.setup(i > 0 || keep, LongStick.level(stack, Enchantments.LOYALTY));
            ProjectileEntity.spawn(entity, world, thrown);
        }
        world.playSoundFromEntity(null, player, SoundEvents.ITEM_TRIDENT_THROW.value(),
                SoundCategory.PLAYERS, 1.0f, 1.0f);
        if (keep) {
            player.getItemCooldownManager().set(stack, 20);
        } else {
            stack.decrement(1);
        }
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
