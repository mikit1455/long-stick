package com.longstick;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class ThrownStickEntity extends ThrownItemEntity {
    private boolean copy;          // копия исчезает и ничего не отдаёт (Infinity, Multishot)
    private boolean returns;
    private boolean returning;
    private int loyalty = 1;
    private float damageScale = 1.0f;
    private int flightTicks;
    private final Set<Integer> hit = new HashSet<>();

    public ThrownStickEntity(EntityType<? extends ThrownStickEntity> type, World world) {
        super(type, world);
    }

    public ThrownStickEntity(EntityType<? extends ThrownStickEntity> type, LivingEntity owner, World world, ItemStack stack) {
        super(type, owner, world, stack);
    }

    public void setup(boolean copy, boolean returns, int loyalty, float damageScale) {
        this.copy = copy;
        this.returns = returns;
        this.loyalty = loyalty;
        this.damageScale = damageScale;
    }

    @Override
    protected Item getDefaultItem() {
        return LongStick.ITEM;
    }

    @Override
    public void tick() {
        if (!returning) {
            super.tick();
            if (returns && ++flightTicks > 40) returning = true;
            return;
        }
        if (!(getEntityWorld() instanceof ServerWorld world)) return;
        Entity owner = getOwner();
        if (!(owner instanceof PlayerEntity player) || !player.isAlive() || player.getEntityWorld() != world) {
            drop(world);
            return;
        }
        Vec3d to = player.getEyePos().subtract(getX(), getY(), getZ());
        double speed = 0.6 + 0.2 * Math.min(loyalty, 10);
        if (to.length() <= speed + 0.5) {
            if (!copy && !player.giveItemStack(getStack().copy())) drop(world);
            else discard();
            return;
        }
        Vec3d step = to.normalize().multiply(speed);
        setVelocity(step);
        setPosition(getX() + step.x, getY() + step.y, getZ() + step.z);
    }

    private void drop(ServerWorld world) {
        if (!copy) dropStack(world, getStack().copy());
        discard();
    }

    @Override
    protected boolean canHit(Entity entity) {
        return !returning && !hit.contains(entity.getId()) && super.canHit(entity);
    }

    @Override
    protected void onEntityHit(EntityHitResult result) {
        if (!(getEntityWorld() instanceof ServerWorld world)) return;
        Entity target = result.getEntity();
        ItemStack stack = getStack();
        hit.add(target.getId());

        DamageSource source = getDamageSources().trident(this, getOwner() == null ? this : getOwner());
        int power = LongStick.level(stack, Enchantments.POWER);
        float base = 6.0f + (power > 0 ? 0.5f * (power + 1) : 0.0f);
        float damage = EnchantmentHelper.getDamage(world, stack, target, source, base) * damageScale;

        target.timeUntilRegen = 0; // чтобы все снаряды Multishot засчитались
        if (target.damage(world, source, damage)) {
            EnchantmentHelper.onTargetDamaged(world, target, source, stack);
            int fire = LongStick.level(stack, Enchantments.FLAME) + LongStick.level(stack, Enchantments.FIRE_ASPECT);
            if (fire > 0) target.setOnFireFor(4.0f * fire);
            int punch = LongStick.level(stack, Enchantments.PUNCH) + LongStick.level(stack, Enchantments.KNOCKBACK);
            if (punch > 0 && target instanceof LivingEntity living) {
                Vec3d v = getVelocity();
                living.takeKnockback(0.5 * punch, -v.x, -v.z);
            }
            if (LongStick.level(stack, Enchantments.CHANNELING) > 0 && world.isSkyVisible(target.getBlockPos())) {
                LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.TRIGGERED);
                if (bolt != null) {
                    bolt.refreshPositionAfterTeleport(target.getX(), target.getY(), target.getZ());
                    world.spawnEntity(bolt);
                }
            }
        }

        if (hit.size() > LongStick.level(stack, Enchantments.PIERCING)) stop(world);
    }

    @Override
    protected void onBlockHit(BlockHitResult result) {
        super.onBlockHit(result);
        if (getEntityWorld() instanceof ServerWorld world) stop(world);
    }

    private void stop(ServerWorld world) {
        if (returns) {
            returning = true;
        } else {
            drop(world);
        }
    }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putBoolean("Copy", copy);
        view.putBoolean("Returns", returns);
        view.putInt("Loyalty", loyalty);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        copy = view.getBoolean("Copy", false);
        returns = view.getBoolean("Returns", false);
        loyalty = view.getInt("Loyalty", 1);
    }
}
