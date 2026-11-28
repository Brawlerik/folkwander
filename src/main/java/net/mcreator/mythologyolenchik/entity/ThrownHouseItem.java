package net.mcreator.mythologyolenchik.entity;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ItemParticleOption;

import net.mcreator.mythologyolenchik.home.HomeContent;

/** Хатнє начиння, яке жбурляє розгніваний Домовик: миски, вазони, хліб, відра... Розбивається об що завгодно. */
public class ThrownHouseItem extends ThrowableItemProjectile {
	public float damage = 3;

	public ThrownHouseItem(EntityType<? extends ThrownHouseItem> type, Level level) {
		super(type, level);
	}

	public ThrownHouseItem(Level level, LivingEntity owner) {
		super(HomeContent.thrownHouseItem, owner, level);
	}

	@Override
	protected Item getDefaultItem() {
		return Items.BOWL;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == 3) {
			ItemStack s = getItem();
			for (int i = 0; i < 8; i++)
				level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, s), getX(), getY(), getZ(), (random.nextDouble() - 0.5) * 0.15, random.nextDouble() * 0.15,
						(random.nextDouble() - 0.5) * 0.15);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		if (result.getEntity() != getOwner())
			result.getEntity().hurt(damageSources().thrown(this, getOwner()), damage);
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!level().isClientSide()) {
			level().broadcastEntityEvent(this, (byte) 3);
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.DECORATED_POT_SHATTER, SoundSource.HOSTILE, 0.7f, 1.2f);
			discard();
		}
	}
}
