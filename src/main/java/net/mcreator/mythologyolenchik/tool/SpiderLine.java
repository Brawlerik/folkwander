package net.mcreator.mythologyolenchik.tool;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Павутинна вервечка (документ «Прогресія», IV.1; крок 3 — прототип, тимчасовий рецепт до K3).
 * ПКМ — закинути гачок (до 14 блоків за тверду неслизьку поверхню, до 20 — за металеве кільце: ланцюг).
 * Тримати ПКМ — підтягуватися; відпустити — висіти й розгойдуватися; Shift — спускатися (подовжити нитку);
 * Стрибок — відпустити нитку з поштовхом угору. Влучання у вільний предмет на землі — притягує його.
 *
 * Фізику гравця рахує клієнт (рух гравця у Minecraft і так клієнтський), сервер незалежно тримає свій стан
 * нитки, гасить падіння, поки гравець на нитці, і сам вирішує сюжетні гачки (засуви скарбниць).
 */
public final class SpiderLine extends Item {
	public static final double REACH = 14, RING_REACH = 20;
	public static Item ITEM;
	/** Гачки скарбниць: (гравець, позиція кільця/засуву) → true, якщо це щось сюжетне. */
	public static java.util.function.BiPredicate<ServerPlayer, BlockPos> HOOKS = (p, pos) -> false;

	static final String ANCHOR = "MOLine", LEN = "MOLineLen", IDLE = "MOLineIdle";

	public SpiderLine() {
		super(new Item.Properties().durability(256));
	}

	// ------------------------------------------------------------------ реєстрація

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Setup {
		@SubscribeEvent
		public static void register(RegisterEvent event) {
			event.register(Registries.ITEM, h -> h.register(new ResourceLocation("mythology_olenchik", "spider_line"), ITEM = new SpiderLine()));
		}

		@SubscribeEvent
		public static void tabs(BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
				event.accept(ITEM);
		}
	}

	// ------------------------------------------------------------------ вибір цілі (однаковий на клієнті й сервері)

	static boolean ring(BlockState s) {
		return s.is(Blocks.CHAIN) || s.is(Blocks.LIGHTNING_ROD);
	}

	/** Не чіпляється за крихке й слизьке: листя, скло, лід, вовну, слиз, мед, рідини. */
	static boolean grippable(Level level, BlockPos pos, BlockState s) {
		if (ring(s))
			return true;
		if (s.isAir() || !s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES) || s.is(BlockTags.ICE) || s.is(BlockTags.WOOL)
				|| s.is(Blocks.SLIME_BLOCK) || s.is(Blocks.HONEY_BLOCK) || s.is(Blocks.GLASS) || s.is(Blocks.GLASS_PANE)
				|| s.getSoundType().equals(net.minecraft.world.level.block.SoundType.GLASS) || s.getBlock().getFriction() > .7F)
			return false;
		return s.getDestroySpeed(level, pos) >= .5F && !s.getCollisionShape(level, pos).isEmpty();
	}

	/** Точка зачеплення або null. Для кільця — центр кільця і більша досяжність. */
	@Nullable
	static Vec3 aim(Level level, Player p) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(RING_REACH)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
		if (hit.getType() != HitResult.Type.BLOCK)
			return null;
		BlockPos pos = hit.getBlockPos();
		BlockState s = level.getBlockState(pos);
		if (ring(s))
			return Vec3.atCenterOf(pos);
		if (hit.getLocation().distanceTo(eye) > REACH || !grippable(level, pos, s))
			return null;
		return hit.getLocation();
	}

	// ------------------------------------------------------------------ використання

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
		ItemStack stack = p.getItemInHand(hand);
		if (level.isClientSide) {
			if (!SpiderLineState.active())
				SpiderLineState.throwLine(level, p);
			p.startUsingItem(hand);
			return InteractionResultHolder.consume(stack);
		}
		ServerPlayer sp = (ServerPlayer) p;
		if (!sp.getPersistentData().contains(ANCHOR)) {
			if (pullItem(sp))
				return InteractionResultHolder.consume(stack);
			Vec3 at = aim(level, p);
			if (at == null) {
				level.playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, .5F, .7F);
				p.displayClientMessage(Component.literal("§7Гачок не зачепився."), true);
				return InteractionResultHolder.consume(stack);
			}
			BlockPos pos = BlockPos.containing(at.subtract(p.getLookAngle().scale(.01)));
			if (level.getBlockState(pos).isAir())
				pos = BlockPos.containing(at.add(p.getLookAngle().scale(.05)));
			attach(sp, at, pos);
			stack.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(hand));
			HOOKS.test(sp, pos);
		}
		p.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	static void attach(ServerPlayer p, Vec3 at, BlockPos pos) {
		var t = p.getPersistentData();
		t.putLong(ANCHOR, pos.asLong());
		t.putDouble(LEN, at.distanceTo(p.position().add(0, 1, 0)));
		t.putInt(IDLE, 0);
		p.level().playSound(null, BlockPos.containing(at), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, .7F, 1.4F);
		p.level().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, .6F, 1F);
	}

	/** Влучання у вільний предмет на землі — притягнути до гравця (не мобів, не NPC). */
	private static boolean pullItem(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		ItemEntity best = null;
		double bestD = REACH;
		for (ItemEntity it : p.level().getEntitiesOfClass(ItemEntity.class, new AABB(eye, eye.add(look.scale(REACH))).inflate(1.5))) {
			Vec3 to = it.position().add(0, .2, 0).subtract(eye);
			double d = to.length();
			if (d < bestD && to.normalize().dot(look) > .985 && p.hasLineOfSight(it)) {
				best = it;
				bestD = d;
			}
		}
		if (best == null)
			return false;
		Vec3 pull = eye.subtract(best.position()).normalize().scale(Math.min(1.4, .35 + bestD * .09));
		best.setDeltaMovement(pull.x, pull.y + .25, pull.z);
		best.hurtMarked = true;
		p.level().playSound(null, best.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, .8F, 1.2F);
		return true;
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.literal("Павутинна вервечка");
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 72000;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity e, ItemStack stack, int left) {
		if (level.isClientSide && e instanceof Player p && p.isLocalPlayer())
			SpiderLineState.reel();
	}

	@Override
	public void appendHoverText(ItemStack st, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
		tip.add(Component.literal("§7ПКМ — закинути гачок (до 14 блоків, за кільце — до 20)"));
		tip.add(Component.literal("§7Тримати ПКМ — підтягуватися, Shift — спускатися"));
		tip.add(Component.literal("§7Стрибок — відпустити нитку"));
		tip.add(Component.literal("§8Влучити в предмет на землі — притягнути його"));
	}

	// ------------------------------------------------------------------ сервер: стан нитки

	@Mod.EventBusSubscriber(modid = "mythology_olenchik")
	public static final class Server {
		@SubscribeEvent
		public static void tick(TickEvent.PlayerTickEvent event) {
			if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p))
				return;
			var t = p.getPersistentData();
			if (!t.contains(ANCHOR))
				return;
			BlockPos pos = BlockPos.of(t.getLong(ANCHOR));
			boolean holding = p.getMainHandItem().is(ITEM) || p.getOffhandItem().is(ITEM);
			ServerLevel level = p.serverLevel();
			int idle = p.onGround() && !p.isUsingItem() ? t.getInt(IDLE) + 1 : 0;
			t.putInt(IDLE, idle);
			if (!holding || idle > 40 || !level.isLoaded(pos) || level.getBlockState(pos).isAir() || p.isPassenger() || !p.isAlive()
					|| Vec3.atCenterOf(pos).distanceTo(p.position()) > RING_REACH + 12) {
				release(p);
				return;
			}
			double len = t.getDouble(LEN);
			if (p.isShiftKeyDown())
				t.putDouble(LEN, len = Math.min(RING_REACH + 8, len + .2));
			if (Vec3.atCenterOf(pos).distanceTo(p.position().add(0, 1, 0)) > len + 3.5) {
				release(p); // клієнт відпустив стрибком і відлетів
				return;
			}
			p.fallDistance = 0;
		}
	}

	/** Клієнт сам відпускає нитку (стрибок), сервер — коли відпущено ПКМ на землі, нема предмета чи опори. */
	public static void release(ServerPlayer p) {
		var t = p.getPersistentData();
		t.remove(ANCHOR);
		t.remove(LEN);
		t.remove(IDLE);
	}

	// ------------------------------------------------------------------ мережа: клієнт відпустив нитку

	public static void register(net.minecraftforge.network.simple.SimpleChannel channel) {
		channel.messageBuilder(Release.class, 23, net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
				.encoder((m, buf) -> {}).decoder(buf -> new Release()).consumerMainThread(Release::handle).add();
	}

	public record Release() {
		static void handle(Release m, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
			ServerPlayer p = ctx.get().getSender();
			if (p != null)
				release(p);
			ctx.get().setPacketHandled(true);
		}
	}
}
