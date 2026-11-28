package net.mcreator.mythologyolenchik.hut;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Дикі вужі (ТЗ VII.2): удень біля прісної води — на березі, в очереті, на каменях — виповзають зі схованок.
 * З'являються лише поза поглядом гравця й не ближче 14 блоків; на ділянці — не більше двох. Увечері й у дощ
 * ховаються назад (HutSnakeEntity: зникають, коли ніхто не бачить), тож «зимують» у схованках.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class WildSnakes {
	private WildSnakes() {}

	@SubscribeEvent
	static void tick(TickEvent.PlayerTickEvent e) {
		if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.isSpectator())
			return;
		if ((p.tickCount + p.getId() * 37) % 400 != 0)
			return;
		ServerLevel l = p.serverLevel();
		if (l.dimension() != Level.OVERWORLD || l.isRaining())
			return;
		long t = l.getDayTime() % 24000;
		if (t > 11000 || p.getRandom().nextInt(3) != 0)
			return;
		if (l.getEntitiesOfClass(HutSnakeEntity.class, new AABB(p.blockPosition()).inflate(64), HutSnakeEntity::wild).size() >= 2)
			return;
		Vec3 look = p.getViewVector(1F).multiply(1, 0, 1).normalize();
		for (int i = 0; i < 20; i++) {
			double a = p.getRandom().nextDouble() * Math.PI * 2, r = 14 + p.getRandom().nextDouble() * 18;
			int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
			Vec3 dir = new Vec3(x - p.getX(), 0, z - p.getZ()).normalize();
			if (dir.dot(look) > .2 || !l.hasChunk(x >> 4, z >> 4))
				continue; // не на очах
			int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos at = new BlockPos(x, y, z);
			var under = l.getBlockState(at.below());
			if (!l.getFluidState(at.below()).isEmpty() || !under.isSolid() || !l.getBlockState(at).isAir() && !l.getBlockState(at).canBeReplaced())
				continue;
			if (!under.is(BlockTags.DIRT) && !under.is(BlockTags.BASE_STONE_OVERWORLD) && !under.is(BlockTags.SAND) && !under.is(net.minecraft.world.level.block.Blocks.MUD))
				continue;
			var biome = l.getBiome(at);
			boolean wet = biome.is(BiomeTags.IS_RIVER) || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP) || water(l, at);
			if (!wet || biome.is(BiomeTags.IS_OCEAN) || biome.value().coldEnoughToSnow(at))
				continue;
			HutSnakeEntity s = HutContent.snake.create(l);
			if (s == null)
				return;
			s.makeWild();
			s.moveTo(x + .5, y, z + .5, p.getRandom().nextFloat() * 360, 0);
			l.addFreshEntity(s);
			return;
		}
	}

	/** Прісна вода в кількох кроках (не море). */
	private static boolean water(ServerLevel l, BlockPos at) {
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-5, -2, -5), at.offset(5, 1, 5)))
			if (l.getFluidState(q).is(FluidTags.WATER))
				return true;
		return false;
	}
}
