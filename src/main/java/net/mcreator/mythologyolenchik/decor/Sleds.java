package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Сани (ТЗ V.8): поставлені — це блок (на нього можна сісти, як і раніше), а ПКМ порожньою рукою — сани «оживають» і
 * ти в них. Керування як у човні: W — розганятись, S — гальмувати, A/D — повертати. По снігу та льоду ковзають
 * швидко й довго котяться самі, по траві — ледве повзуть. Великі сани — на двох (другий сідає ПКМ). Сани можна
 * прив'язати поводом і тягти — зокрема верхи на коні: так і їздять кінними санями. Удар — сани знову стають предметом.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Sleds {
	private Sleds() {}

	public static EntityType<Sled> SLED, BIG_SLED;
	public static Block BIG;
	public static Item BIG_ITEM;

	private static ResourceLocation id(String s) {
		return new ResourceLocation("mythology_olenchik", s);
	}

	@SubscribeEvent
	static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> h.register(id("velyki_sani"), BIG = new DecorBlock(Block.Properties.of().strength(1.5F, 2F).sound(SoundType.WOOD)
				.ignitedByLava().noOcclusion(), DecorBlock.SEAT, 0.4, new double[][] {{0, 0, 0, 16, 7, 16}})));
		event.register(Registries.ITEM, h -> h.register(id("velyki_sani"), BIG_ITEM = new BlockItem(BIG, new Item.Properties())));
		event.register(Registries.ENTITY_TYPE, h -> {
			h.register(id("sled"), SLED = EntityType.Builder.<Sled>of(Sled::new, MobCategory.MISC).sized(1.1F, 0.6F).clientTrackingRange(10).build("sled"));
			h.register(id("big_sled"), BIG_SLED = EntityType.Builder.<Sled>of(Sled::new, MobCategory.MISC).sized(1.5F, 0.7F).clientTrackingRange(10).build("big_sled"));
		});
	}

	@SubscribeEvent
	static void attributes(EntityAttributeCreationEvent event) {
		event.put(SLED, Sled.attributes().build());
		event.put(BIG_SLED, Sled.attributes().build());
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	static final class Tabs {
		@SubscribeEvent
		static void tabs(net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS)
				event.accept(BIG_ITEM);
		}
	}

	/** ПКМ по поставлених санях: блок стає санями-сутністю, і гравець сідає в них. */
	static boolean board(DecorUse.Ctx c, boolean big) {
		if (!c.empty() || c.p().isShiftKeyDown())
			return false;
		if (!c.server())
			return true;
		Sled s = (big ? BIG_SLED : SLED).create(c.level());
		if (s == null)
			return false;
		float yaw = c.st().getValue(DecorBlock.FACING).getOpposite().toYRot();
		c.level().removeBlock(c.pos(), false);
		s.moveTo(c.pos().getX() + 0.5, c.pos().getY(), c.pos().getZ() + 0.5, yaw, 0);
		s.yBodyRot = s.yHeadRot = yaw;
		c.level().addFreshEntity(s);
		c.p().startRiding(s);
		c.level().playSound(null, c.pos(), SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 0.7F, 0.8F);
		return true;
	}

	public static class Sled extends Mob {
		public Sled(EntityType<? extends Sled> type, Level level) {
			super(type, level);
			setMaxUpStep(0.6F);
			setPersistenceRequired();
		}

		static AttributeSupplier.Builder attributes() {
			return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, 0.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
		}

		public boolean big() {
			return getType() == BIG_SLED;
		}

		public BlockState look() {
			return (big() ? BIG : DecorBlocks.SANI).defaultBlockState();
		}

		/** Сніг, лід, утоптаний сніг під полозами. */
		boolean slick() {
			BlockPos p = blockPosition();
			BlockState here = level().getBlockState(p), below = level().getBlockState(p.below());
			return here.is(Blocks.SNOW) || below.is(BlockTags.SNOW) || below.is(BlockTags.ICE) || below.is(Blocks.SNOW_BLOCK) || below.is(Blocks.POWDER_SNOW);
		}

		@Override
		public LivingEntity getControllingPassenger() {
			return getFirstPassenger() instanceof Player p ? p : null;
		}

		@Override
		protected Vec3 getRiddenInput(Player p, Vec3 travel) {
			float f = p.zza;
			return new Vec3(0, 0, f < 0 ? 0 : f); // S — гальмо, а не задній хід
		}

		@Override
		protected void tickRidden(Player p, Vec3 travel) {
			super.tickRidden(p, travel);
			float turn = p.xxa * (big() ? 2.5F : 3.5F);
			setYRot(getYRot() - turn);
			yRotO = getYRot();
			yBodyRot = yHeadRot = getYRot();
			if (p.zza < 0) // гальмують ногами
				setDeltaMovement(getDeltaMovement().multiply(0.8, 1, 0.8));
		}

		@Override
		protected float getRiddenSpeed(Player p) {
			return slick() ? (big() ? 0.045F : 0.05F) : 0.025F;
		}

		@Override
		public void travel(Vec3 v) {
			super.travel(v);
			// по снігу й льоду сани котяться далі (полози майже не гальмують) — навіть самі, без пасажира
			if (onGround() && slick()) {
				Vec3 d = getDeltaMovement();
				double k = level().getBlockState(blockPosition().below()).is(BlockTags.ICE) ? 1.07 : 1.62;
				Vec3 h = new Vec3(d.x * k, 0, d.z * k);
				if (h.lengthSqr() > 1.1)
					h = h.normalize().scale(1.05);
				setDeltaMovement(h.x, d.y, h.z);
				if (h.lengthSqr() > 0.02 && tickCount % 6 == 0)
					playSound(SoundEvents.SNOW_STEP, 0.4F, 1.4F);
			}
		}

		@Override
		protected boolean canAddPassenger(Entity e) {
			return getPassengers().size() < (big() ? 2 : 1);
		}

		@Override
		protected void positionRider(Entity e, Entity.MoveFunction f) {
			int i = getPassengers().indexOf(e);
			double back = big() ? (i == 0 ? 0.15 : -0.6) : 0;
			Vec3 fw = Vec3.directionFromRotation(0, getYRot());
			f.accept(e, getX() + fw.x * back, getY() + (big() ? 0.35 : 0.2) + e.getMyRidingOffset(), getZ() + fw.z * back);
		}

		@Override
		public double getPassengersRidingOffset() {
			return 0.2;
		}

		@Override
		protected InteractionResult mobInteract(Player p, InteractionHand hand) {
			if (p.isShiftKeyDown() || isVehicle() && !canAddPassenger(p))
				return InteractionResult.PASS;
			if (!level().isClientSide)
				p.startRiding(this);
			return InteractionResult.sidedSuccess(level().isClientSide);
		}

		@Override
		public boolean hurt(DamageSource src, float amount) {
			if (level().isClientSide || isRemoved())
				return false;
			if (src.getEntity() instanceof Player p) {
				ejectPassengers();
				if (!p.getAbilities().instabuild)
					spawnAtLocation(new ItemStack(big() ? BIG_ITEM : DecorBlocks.SANI_ITEM));
				playSound(SoundEvents.WOOD_BREAK, 0.8F, 1F);
				discard();
				return true;
			}
			return src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(src, amount);
		}

		@Override
		public boolean causeFallDamage(float d, float m, DamageSource s) {
			return false;
		}

		@Override
		public boolean isPushable() {
			return !isVehicle();
		}

		@Override
		public boolean removeWhenFarAway(double d) {
			return false;
		}

		@Override
		public ItemStack getPickResult() {
			return new ItemStack(big() ? BIG_ITEM : DecorBlocks.SANI_ITEM);
		}

		@Override
		protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) {
			return SoundEvents.WOOD_HIT;
		}

		@Override
		protected net.minecraft.sounds.SoundEvent getDeathSound() {
			return SoundEvents.WOOD_BREAK;
		}

		@Override
		public boolean canBeLeashed(Player p) {
			return !isLeashed();
		}

		@Override
		public void tick() {
			super.tick();
			yBodyRot = yHeadRot = getYRot();
			// кути не «розповзаються» між тілом і головою моба
			setXRot(0);
			if (Mth.abs(getYRot()) > 3600)
				setYRot(Mth.wrapDegrees(getYRot()));
		}
	}
}
