package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import net.mcreator.mythologyolenchik.decor.DecorBlock;

/**
 * Сови у світі (ТЗ VII.5): поява поза полем зору біля дерев — у лісах і на узліссях біля сіл, не частіше однієї
 * дорослої на ~64 блоки; часом із совенятами в гнізді. Тут же — «сідало для сов»: жердина, яку люди ставлять
 * біля полів і стодол, щоб сови ловили мишей; сови вважають її найкращим сідалом і прилітають до неї.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class WildOwls {
	private WildOwls() {}

	public static Block PERCH;
	public static Item PERCH_ITEM;

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	static final class Reg {
		@SubscribeEvent
		static void register(RegisterEvent event) {
			ResourceLocation id = new ResourceLocation("mythology_olenchik", "sovyne_sidalo");
			event.register(Registries.BLOCK, h -> h.register(id, PERCH = new DecorBlock(Block.Properties.of().strength(1.2F, 2F).sound(SoundType.WOOD)
					.ignitedByLava().noOcclusion(), 0, 0, new double[][] {{6.5, 0, 6.5, 9.5, 14, 9.5}, {1, 14, 6.5, 15, 16, 9.5}})));
			event.register(Registries.ITEM, h -> h.register(id, PERCH_ITEM = new BlockItem(PERCH, new Item.Properties())));
		}

		@SubscribeEvent
		static void tabs(net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS)
				event.accept(PERCH_ITEM);
		}
	}

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player.level() instanceof ServerLevel level) || ForestContent.wildOwl == null)
			return;
		Player p = event.player;
		if (level.dimension() != Level.OVERWORLD || (p.tickCount + p.getId()) % 600 != 0 || p.isSpectator())
			return;
		boolean post = nearPost(level, p.blockPosition());
		if (!post && level.random.nextInt(3) != 0)
			return;
		if (!level.getEntitiesOfClass(WildOwlEntity.class, p.getBoundingBox().inflate(64, 48, 64), o -> !o.owlet()).isEmpty())
			return;
		var biome = level.getBiome(p.blockPosition());
		if (!post && !(biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(net.minecraftforge.common.Tags.Biomes.IS_PLAINS)))
			return;
		Vec3 look = p.getViewVector(1).multiply(1, 0, 1).normalize();
		for (int attempt = 0; attempt < 6; attempt++) {
			double a = level.random.nextDouble() * Math.PI * 2, r = 22 + level.random.nextInt(18);
			Vec3 off = new Vec3(Math.cos(a), 0, Math.sin(a));
			if (off.dot(look) > .3)
				continue; // не на очах у гравця
			BlockPos nest = WildOwlEntity.findNest(level, p.blockPosition().offset((int) (off.x * r), 0, (int) (off.z * r)), 8);
			if (nest == null || p.blockPosition().distSqr(nest) < 400)
				continue;
			boolean eared = level.random.nextInt(3) == 0;
			WildOwlEntity owl = ForestContent.wildOwl.create(level);
			if (owl == null)
				return;
			owl.moveTo(nest.getX() + .5, nest.getY(), nest.getZ() + .5, level.random.nextFloat() * 360, 0);
			owl.setup(eared, false, nest);
			owl.finalizeSpawn(level, level.getCurrentDifficultyAt(nest), MobSpawnType.NATURAL, null, null);
			level.addFreshEntity(owl);
			if (level.random.nextInt(100) < 35) {
				int n = 1 + level.random.nextInt(2);
				for (int i = 0; i < n; i++) {
					WildOwlEntity chick = ForestContent.wildOwl.create(level);
					if (chick == null)
						break;
					BlockPos at = nest;
					BlockPos side = nest.offset(i == 0 ? 1 : -1, 0, 0);
					if (WildOwlEntity.perchable(level, side.below()) && level.getBlockState(side).isAir())
						at = side;
					chick.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, level.random.nextFloat() * 360, 0);
					chick.setup(eared, true, at);
					level.addFreshEntity(chick);
				}
			}
			return;
		}
	}

	private static boolean nearPost(ServerLevel level, BlockPos at) {
		if (PERCH == null)
			return false;
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-24, -6, -24), at.offset(24, 6, 24)))
			if (level.getBlockState(b).is(PERCH))
				return true;
		return false;
	}
}
