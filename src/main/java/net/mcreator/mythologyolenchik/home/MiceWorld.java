package net.mcreator.mythologyolenchik.home;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;

/**
 * Миші в дикій природі: де їм добре — біля ріллі, хлібів, стогів, у високій траві й під колодами — самі собою
 * з'являються нірки (MouseBurrowBlock), уже заселені. Не густо: не ближче 10 блоків одна до одної, поки
 * мишей навколо мало, і не більше двох нових на гравця за день. Лисиці на мишей полюють (мишкують).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public class MiceWorld {
	private static final String KEY = "OlenchikMiceDay", KEY_N = "OlenchikMiceN";

	@SubscribeEvent
	public static void onJoin(EntityJoinLevelEvent event) {
		if (!event.getLevel().isClientSide() && event.getEntity() instanceof Fox fox)
			fox.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(fox, MouseEntity.class, 10, false, false, m -> !fox.isSleeping() && !fox.isBaby()));
	}

	@SubscribeEvent
	public static void onTick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.isSpectator())
			return;
		if ((p.tickCount + p.getId() * 37) % 200 != 0 || !(p.level() instanceof ServerLevel l) || l.dimension() != ServerLevel.OVERWORLD)
			return;
		RandomSource r = l.random;
		CompoundTag pd = p.getPersistentData();
		long day = l.getDayTime() / 24000;
		if (pd.getLong(KEY) != day) {
			pd.putLong(KEY, day);
			pd.putInt(KEY_N, 0);
		}
		if (pd.getInt(KEY_N) >= 3)
			return;
		for (int k = 0; k < 3; k++)
			if (tryBurrow(l, p, r)) {
				pd.putInt(KEY_N, pd.getInt(KEY_N) + 1);
				return;
			}
	}

	/** Одна спроба: випадкова точка за 16–40 блоків від гравця; чи годиться під нірку — і якщо так, рити. */
	private static boolean tryBurrow(ServerLevel l, ServerPlayer p, RandomSource r) {
		double a = r.nextDouble() * Math.PI * 2, d = 16 + r.nextDouble() * 24;
		int x = p.getBlockX() + (int) Math.round(Math.cos(a) * d), z = p.getBlockZ() + (int) Math.round(Math.sin(a) * d);
		if (!l.hasChunkAt(new BlockPos(x, 0, z)))
			return false;
		BlockPos pos = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
		BlockState here = l.getBlockState(pos);
		if (!(here.isAir() || here.is(Blocks.GRASS) || here.is(Blocks.FERN)) || !MouseBurrowBlock.soil(l.getBlockState(pos.below())) || !l.canSeeSky(pos)
				|| l.getBlockState(pos.below()).is(Blocks.FARMLAND))
			return false;
		if (habitat(l, pos) < 4)
			return false;
		if (l.getEntitiesOfClass(MouseEntity.class, new AABB(pos).inflate(48, 16, 48)).size() >= 4)
			return false;
		for (BlockPos q : BlockPos.betweenClosed(pos.offset(-10, -3, -10), pos.offset(10, 3, 10)))
			if (l.getBlockState(q).getBlock() instanceof MouseBurrowBlock)
				return false;
		BlockState st = HomeContent.mouseBurrow.defaultBlockState().setValue(MouseBurrowBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(r))
				.setValue(MouseBurrowBlock.MICE, 1 + r.nextInt(3));
		if (!st.canSurvive(l, pos))
			return false;
		l.setBlock(pos, st, 3);
		long t = l.getDayTime() % 24000;
		if (t > 12500 && t < 23000 || r.nextInt(3) == 0)
			MouseBurrowBlock.spawnFrom(l, pos, st);
		return true;
	}

	/** Чи до вподоби тут мишам: рілля, хліб, сіно, трава, колоди, квіти навколо. */
	static int habitat(ServerLevel l, BlockPos c) {
		int score = 0;
		for (BlockPos q : BlockPos.betweenClosed(c.offset(-5, -2, -5), c.offset(5, 2, 5))) {
			BlockState s = l.getBlockState(q);
			if (s.isAir())
				continue;
			if (s.getBlock() instanceof CropBlock || s.is(Blocks.FARMLAND))
				score += 2;
			else if (s.is(Blocks.HAY_BLOCK) || s.is(DecorBlocks.STIH))
				score += 4;
			else if (s.is(Blocks.TALL_GRASS) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.SWEET_BERRY_BUSH))
				score += 2;
			else if (s.is(Blocks.GRASS) || s.is(Blocks.FERN))
				score += 1; // звичайний луг теж годиться

			else if (s.is(BlockTags.LOGS) && q.getY() <= c.getY())
				score += 1;
			else if (s.is(BlockTags.FLOWERS))
				score += 1;
			if (score >= 12)
				break;
		}
		return score / 2;
	}
}
