package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * TR03 «Шпиль вітрів» (документ «Прогресія», VIII.2) — перша захищена скарбниця.
 * Руїна кам'яного шпиля в горах: суцільна кладка, виступи по спіралі через кожні 3 блоки (звичайним стрибком не дістати —
 * потрібен Вітровій II «Підскок» або власні блоки гравця). Нагорі — вітрова лопать; Вітровій I «Порив» у лопать
 * крутить її й відмикає залізний люк у підлозі — під ним малий сховок із бочкою. Лут один раз (бочка не наповнюється знову).
 *
 * Захист (XI.2): ламати кладку шпиля, лопать, люк і вибухами — не можна; ставити свої блоки довкола — можна.
 * Стан у записі локації: Solved, Hub, Hatch, Box. Відкритий люк лишається відкритим.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class WindSpire {
	private static final int TOP = 14;
	private static final List<Spin> SPINS = new ArrayList<>();

	private record Spin(ServerLevel level, BlockPos hub, int[] left) {}

	private WindSpire() {
	}

	// ------------------------------------------------------------------ будова

	static void build(Builder b, CompoundTag state) {
		BlockState brick = STONE_BRICKS.defaultBlockState(), moss = MOSSY_STONE_BRICKS.defaultBlockState(), crack = CRACKED_STONE_BRICKS.defaultBlockState();
		// фундамент і тулуб 5×5, суцільний (крім сховку нагорі)
		for (int x = -2; x <= 2; x++)
			for (int z = -2; z <= 2; z++) {
				b.foundation(x, 0, z, COBBLESTONE.defaultBlockState());
				for (int y = 1; y <= TOP; y++)
					b.set(x, y, z, pick(x, y, z, brick, moss, crack));
				b.clearNatural(x, TOP + 1, TOP + 8, z);
			}
		// пояс біля землі ширший, щоб шпиль не виглядав стовпом
		for (int x = -3; x <= 3; x++)
			for (int z = -3; z <= 3; z++)
				if (Math.abs(x) == 3 || Math.abs(z) == 3) {
					b.foundation(x, 0, z, COBBLESTONE.defaultBlockState());
					if ((x + z & 1) == 0 && !(Math.abs(x) == 3 && Math.abs(z) == 3))
						b.set(x, 1, z, Builder.slab(MOSSY_COBBLESTONE_SLAB.defaultBlockState(), false));
				}
		// виступи по спіралі (верх кожного — на 3 вище попереднього)
		ledge(b, 0, 2, 3, 4, 3, moss);       // південь, верх 4
		ledge(b, 3, 4, -2, 1, 6, brick);     // схід, верх 7
		ledge(b, -2, 1, -4, -3, 9, moss);    // північ, верх 10
		ledge(b, -4, -3, -1, 2, 12, crack);  // захід, верх 13
		// зубці по кутах і пролом на місці колишньої стріхи
		for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}})
			b.set(c[0], TOP + 1, c[1], STONE_BRICK_WALL.defaultBlockState());
		b.set(-2, TOP + 2, -2, STONE_BRICK_WALL.defaultBlockState());
		// сховок під підлогою площадки
		b.air(-1, TOP - 2, -1, 1, TOP - 1, 1);
		b.set(0, TOP - 2, -1, BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		WaysideWells.cache(b, 0, TOP - 2, -1, new ItemStack(Items.EMERALD, 6), new ItemStack(Items.GOLD_INGOT, 3), new ItemStack(Items.AMETHYST_SHARD, 5),
				new ItemStack(Items.PHANTOM_MEMBRANE, 2), new ItemStack(Items.FEATHER, 8));
		b.set(-1, TOP - 2, 0, COBWEB.defaultBlockState());
		b.set(1, TOP - 1, -1, COBWEB.defaultBlockState());
		for (int y = TOP - 2; y <= TOP - 1; y++)
			b.set(0, y, 1, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.set(0, TOP, 1, IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.OPEN, false)
				.setValue(TrapDoorBlock.FACING, Direction.NORTH));
		// вітрова лопать: щогла, маточина, чотири крила
		b.set(0, TOP + 1, -2, OAK_FENCE.defaultBlockState());
		b.set(0, TOP + 2, -2, OAK_FENCE.defaultBlockState());
		b.set(0, TOP + 3, -2, Builder.axis(STRIPPED_OAK_LOG.defaultBlockState(), Direction.Axis.Z));
		sails(b.level, b.world(0, TOP + 3, -2), false);
		// приймач повітря — сажа й порожні пази на стіні під лопаттю
		b.set(0, TOP - 3, -3, Builder.facing(STONE_BRICK_STAIRS.defaultBlockState(), Direction.SOUTH));
		state.putLong("Hub", b.world(0, TOP + 3, -2).asLong());
		state.putLong("Hatch", b.world(0, TOP, 1).asLong());
		BlockPos lo = b.world(-5, 0, -5), hi = b.world(5, TOP + 5, 5);
		state.putIntArray("Box", new int[] {Math.min(lo.getX(), hi.getX()), lo.getY(), Math.min(lo.getZ(), hi.getZ()), Math.max(lo.getX(), hi.getX()), hi.getY(),
				Math.max(lo.getZ(), hi.getZ())});
	}

	private static BlockState pick(int x, int y, int z, BlockState brick, BlockState moss, BlockState crack) {
		int h = Math.floorMod(x * 73428767 ^ y * 912931 ^ z * 42317861, 10);
		return h < 2 ? moss : h < 4 ? crack : brick;
	}

	private static void ledge(Builder b, int x1, int x2, int z1, int z2, int y, BlockState s) {
		b.fill(x1, y, z1, x2, y, z2, s);
		// підпора-кронштейн під виступом
		b.set((x1 + x2) / 2, y - 1, (z1 + z2) / 2, Builder.slab(STONE_BRICK_SLAB.defaultBlockState(), true));
	}

	/** Хрест «+» або навскіс «×» білих крил навколо маточини (площина XY, перед північною стіною). */
	private static void sails(net.minecraft.world.level.LevelAccessor level, BlockPos hub, boolean diagonal) {
		BlockState sail = WHITE_WOOL.defaultBlockState(), air = AIR.defaultBlockState();
		int[][] plus = {{-1, 0}, {1, 0}, {0, 1}}, cross = {{-1, 1}, {1, 1}, {-1, -1}, {1, -1}};
		for (int[] o : diagonal ? plus : cross)
			level.setBlock(hub.offset(o[0], o[1], 0), air, 3);
		for (int[] o : diagonal ? cross : plus)
			level.setBlock(hub.offset(o[0], o[1], 0), sail, 3);
	}

	// ------------------------------------------------------------------ порив у лопать

	/** Гачок із Вітровію I: чи цілить порив у лопать якогось шпиля поблизу. */
	public static boolean gust(ServerPlayer p, Vec3 eye, Vec3 look, double reach) {
		ServerLevel level = p.serverLevel();
		if (level.dimension() != Level.OVERWORLD)
			return false;
		CompoundTag site = WaysideSites.nearest(level, p.blockPosition(), WaysideSites.Site.WIND_SPIRE, 24, s -> true);
		if (site == null || !site.contains("Hub"))
			return false;
		BlockPos hub = BlockPos.of(site.getLong("Hub"));
		Vec3 to = Vec3.atCenterOf(hub).subtract(eye);
		if (to.length() > reach + 1.5 || to.normalize().dot(look) < Math.cos(Math.toRadians(38)))
			return false;
		SPINS.add(new Spin(level, hub, new int[] {48}));
		level.playSound(null, hub, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, .8F, .6F);
		if (site.getBoolean("Solved")) {
			p.displayClientMessage(Component.literal("§7Лопать весело закрутилась. Люк уже відімкнено."), true);
			return true;
		}
		site.putBoolean("Solved", true);
		SettlementData.get(level).changed();
		BlockPos hatch = BlockPos.of(site.getLong("Hatch"));
		BlockState st = level.getBlockState(hatch);
		if (st.getBlock() instanceof TrapDoorBlock)
			level.setBlock(hatch, st.setValue(TrapDoorBlock.OPEN, true), 3);
		level.playSound(null, hatch, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1F, .8F);
		level.playSound(null, hatch, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, .8F, .7F);
		level.sendParticles(ParticleTypes.CLOUD, hatch.getX() + .5, hatch.getY() + 1, hatch.getZ() + .5, 10, .3, .2, .3, .02);
		p.displayClientMessage(Component.literal("§bЛопать крутнулась — у підлозі клацнув засув залізного люка."), true);
		return true;
	}

	@SubscribeEvent
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || SPINS.isEmpty())
			return;
		SPINS.removeIf(spin -> {
			int t = --spin.left()[0];
			if (spin.level().getServer() != event.getServer() || !spin.level().isLoaded(spin.hub()))
				return true;
			int period = t > 30 ? 2 : t > 12 ? 3 : 5;
			if (t % period == 0)
				sails(spin.level(), spin.hub(), t / period % 2 == 1 && t > 0);
			if (t % 6 == 0)
				spin.level().playSound(null, spin.hub(), SoundEvents.WOOL_STEP, SoundSource.BLOCKS, .4F, 1.4F);
			if (t <= 0)
				sails(spin.level(), spin.hub(), false);
			return t <= 0;
		});
	}

	// ------------------------------------------------------------------ підказка

	@SubscribeEvent
	public static void hint(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 40 != 0
				|| p.level().dimension() != Level.OVERWORLD)
			return;
		CompoundTag site = WaysideSites.nearest(p.serverLevel(), p.blockPosition(), WaysideSites.Site.WIND_SPIRE, 12, s -> !s.getBoolean("Solved"));
		if (site == null)
			return;
		long now = p.level().getGameTime(), last = p.getPersistentData().getLong("MOSpireHint");
		if (now - last < 1200)
			return;
		p.getPersistentData().putLong("MOSpireHint", now);
		p.displayClientMessage(Component.literal("§7Шпиль вітрів: виступи — надто високо для звичайного стрибка. На вершині стоїть нерухома вітрова лопать."), true);
	}

	// ------------------------------------------------------------------ захист

	private static boolean guarded(Block block) {
		return block == STONE_BRICKS || block == MOSSY_STONE_BRICKS || block == CRACKED_STONE_BRICKS || block == STONE_BRICK_SLAB
				|| block == STONE_BRICK_STAIRS || block == STONE_BRICK_WALL || block == COBBLESTONE || block == MOSSY_COBBLESTONE_SLAB
				|| block == IRON_TRAPDOOR || block == OAK_FENCE || block == STRIPPED_OAK_LOG || block == WHITE_WOOL || block == LADDER
				|| Treasures.guarded(block);
	}

	static CompoundTag guarding(ServerLevel level, BlockPos pos) {
		for (CompoundTag site : WaysideSites.family(level, WaysideSites.Family.TREASURE))
			if (inBox(site, pos) && !site.getBoolean("Open"))
				return site;
		return null;
	}

	private static boolean inBox(CompoundTag site, BlockPos pos) {
		int[] box = site.getIntArray("Box");
		return box.length == 6 && pos.getX() >= box[0] && pos.getY() >= box[1] && pos.getZ() >= box[2] && pos.getX() <= box[3] && pos.getY() <= box[4]
				&& pos.getZ() <= box[5];
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void broken(BlockEvent.BreakEvent event) {
		if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || event.getPlayer().isCreative()
				|| !guarded(event.getState().getBlock()) || guarding(level, event.getPos()) == null)
			return;
		event.setCanceled(true);
		event.getPlayer().displayClientMessage(Component.literal("§7Стара кладка шпиля не піддається — камінь наче сплавлений вітром."), true);
	}

	@SubscribeEvent
	public static void explode(ExplosionEvent.Detonate event) {
		if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD)
			return;
		event.getAffectedBlocks().removeIf(pos -> guarded(level.getBlockState(pos).getBlock()) && guarding(level, pos) != null);
	}
}
