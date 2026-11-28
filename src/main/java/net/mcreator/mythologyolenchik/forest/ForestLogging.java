package net.mcreator.mythologyolenchik.forest;

import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Вирубка в зачарованому лісі — не тихе «невдоволене шелестіння», а гнів, що наростає сходинками.
 * Кожен удар додає «рану лісу» (спадає з часом, а посаджене деревце її загоює):
 * <ol>
 * <li>листя здригається й обсипається, дерево стогне;</li>
 * <li>з пня сочиться темний сік;</li>
 * <li>скрип котиться від дерева до дерева — ліс передає звістку;</li>
 * <li>з туману дивиться лісовик і промовляє (одне слово, і зникає, щойно його роздивишся);</li>
 * <li>коріння хапає за ноги, біля стовбурів виринають корені-батоги;</li>
 * <li>сокира «тупиться об живе» — тріщить топорище;</li>
 * <li>найближче дерево висмикує коріння і йде на кривдника (ент);</li>
 * <li>ліс гнівається надовго (ворожий стан історії).</li>
 * </ol>
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestLogging {
	private static final String RAGE = "ForestLogRage", RAGE_AT = "ForestLogRageAt", WAVE = "ForestLogWave", WATCH = "ForestLogWatch",
			ROOTS = "ForestLogRoots", ENT = "ForestLogEnt", WRATH = "ForestLogWrath", MOSS = "ForestMossHarm";
	private static final String[] WARN = {
			"Не рубай. Це дерево старше за твого діда.",
			"Ще удар — і ліс тебе запам'ятає.",
			"Живе рубаєш. Чуєш, як воно кричить?",
			"Тут не твоє. Йди, поки стежка ще є.",
			"Сокира тупиться об живе. Схаменися."
	};

	private ForestLogging() {
	}

	static float rage(ServerPlayer p) {
		CompoundTag d = ForestStory.data(p);
		long now = p.serverLevel().getGameTime();
		long at = d.getLong(RAGE_AT);
		float r = d.getFloat(RAGE);
		if (at > 0 && now > at)
			r = Math.max(0, r - (now - at) / 900F); // загоюється: одна «рана» за ~45 секунд
		d.putFloat(RAGE, r);
		d.putLong(RAGE_AT, now);
		return r;
	}

	private static boolean ready(CompoundTag d, String key, long now, long cooldown) {
		if (now < d.getLong(key))
			return false;
		d.putLong(key, now + cooldown);
		return true;
	}

	/** Виклик із Deception.blockBroken: природну колоду зрубано в зачарованому лісі. */
	static void cut(ServerPlayer p, HiddenForests.Forest f, BlockPos pos, BlockState state) {
		if (p.isCreative() || ForestEdits.edited(pos))
			return;
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		CompoundTag d = ForestStory.data(p);
		long now = level.getGameTime();
		float rage = rage(p) + (f.master ? 1.5F : 1F);
		d.putFloat(RAGE, Math.min(30, rage));
		Vec3 c = Vec3.atCenterOf(pos);

		// 1. листя здригається, дерево стогне
		BlockState leaves = leavesAbove(level, pos);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaves), c.x, c.y + 3.5, c.z, 14 + (int) rage * 2, 1.8, 1.2, 1.8, 0.05);
		Deception.play(level, c.add(0, 2, 0), ForestContent.creak, 0.7F + Math.min(rage, 8) * 0.08F, 0.55F + r.nextFloat() * 0.15F);

		// 2. сік сочиться з рани
		if (rage >= 2)
			level.sendParticles(new DustParticleOptions(new Vector3f(0.42F, 0.07F, 0.05F), 1.1F), c.x, pos.getY() + 0.2, c.z, 10, 0.3, 0.15, 0.3, 0.01);

		// 3. скрип котиться від дерева до дерева
		if (rage >= 3 && ready(d, WAVE, now, 1200)) {
			Vec3 dir = Deception.horizontalLook(p).yRot((float) (r.nextGaussian() * 0.8));
			for (int i = 0; i < 5; i++) {
				Vec3 at = p.position().add(dir.scale(28 - i * 5)).add(r.nextGaussian() * 3, 2, r.nextGaussian() * 3);
				Deception.schedule(p, 8 + i * 9, () -> Deception.play(level, at, ForestContent.creak, 1.3F, 0.5F + r.nextFloat() * 0.1F));
			}
			p.displayClientMessage(Component.literal("§7§oДерева скриплять одне за одним — ніби передають звістку."), true);
		}

		// 4. лісовик дивиться з туману й промовляє
		if (rage >= 5 && ready(d, WATCH, now, 2400)) {
			LisovykEntity e = Apparitions.spawnUnseen(level, p, 14, 22, LisovykEntity.R_STARE, Apparitions.lookFor(f));
			if (e != null) {
				String line = WARN[r.nextInt(WARN.length)];
				Deception.schedule(p, 30, () -> {
					if (e.isAlive())
						e.say(p, line);
				});
				Deception.play(level, e.position().add(0, 1.6, 0), ForestContent.hush, 1F, 0.75F);
			}
		}

		// 5. коріння хапає за ноги
		if (rage >= 7 && ready(d, ROOTS, now, 900)) {
			ForestRoots.grip(p, 60 + (int) rage * 4, Math.min(3, 1 + (int) (rage / 6)), null);
			for (int i = 0; i < 2 + (rage >= 10 ? 1 : 0); i++) {
				BlockPos trunk = Apparitions.trunkNear(level, p, 3, 7);
				if (trunk != null && ForestRoots.lashesNear(level, Vec3.atCenterOf(trunk), 4) == 0)
					ForestRoots.lash(level, trunk, 2, 200);
			}
		}

		// 6. сокира тупиться об живе
		if (rage >= 9) {
			ItemStack axe = p.getMainHandItem();
			if (axe.getItem() instanceof AxeItem && axe.isDamageableItem()) {
				axe.hurtAndBreak(2 + r.nextInt(4), p, q -> q.broadcastBreakEvent(EquipmentSlot.MAINHAND));
				level.playSound(null, p.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.5F, 0.6F);
				if (r.nextInt(3) == 0)
					p.displayClientMessage(Component.literal("§7Топорище тріщить, наче сокира вперлася в камінь."), true);
			}
		}

		// 7. дерево встає й іде на кривдника
		if (rage >= 11 && ready(d, ENT, now, f.master ? 2400 : 3600)) {
			if (ForestEnt.avenger(level, p))
				p.displayClientMessage(Component.literal("§4Позаду щось важко висмикнуло коріння із землі."), true);
			else
				d.putLong(ENT, now + 200);
		}

		// 8. ліс гнівається надовго
		if (rage >= 15 && ready(d, WRATH, now, 24000))
			ForestStory.anger(p, 24000);
	}

	private static BlockState leavesAbove(ServerLevel level, BlockPos pos) {
		for (BlockPos b : BlockPos.betweenClosed(pos.offset(-2, 1, -2), pos.offset(2, 7, 2))) {
			BlockState s = level.getBlockState(b);
			if (s.is(BlockTags.LEAVES))
				return s;
		}
		return Blocks.OAK_LEAVES.defaultBlockState();
	}

	static int mossHarm(ServerPlayer p) {
		return ForestStory.data(p).getInt(MOSS);
	}

	/** Хто дере мох у зачарованому лісі — того моховики не виводять. */
	@SubscribeEvent
	public static void moss(BlockEvent.BreakEvent e) {
		if (!(e.getPlayer() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)
				|| !(e.getState().is(Blocks.MOSS_BLOCK) || e.getState().is(Blocks.MOSS_CARPET)))
			return;
		if (Deception.forestAt(level, e.getPos()) == null)
			return;
		CompoundTag d = ForestStory.data(p);
		int n = d.getInt(MOSS) + 1;
		d.putInt(MOSS, n);
		if (n == 3)
			p.displayClientMessage(Component.literal("§7§oДесь унизу, в папороті, хтось сердито запищав."), true);
	}

	/** Посаджене деревце загоює «рану лісу». */
	@SubscribeEvent
	public static void planted(BlockEvent.EntityPlaceEvent e) {
		if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level) || !e.getPlacedBlock().is(BlockTags.SAPLINGS))
			return;
		HiddenForests.Forest f = Deception.forestAt(level, e.getPos());
		if (f == null)
			return;
		float before = rage(p);
		ForestStory.data(p).putFloat(RAGE, Math.max(0, before - 3));
		ForestMemory.get(p.server).favor(p.getUUID(), f.key, 2);
		if (before >= 3) {
			Vec3 at = Vec3.atCenterOf(e.getPos());
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 0.3, at.z, 8, 0.4, 0.3, 0.4, 0);
			Deception.play(level, at.add(0, 1, 0), ForestContent.whistle, 0.6F, 1.25F);
			p.displayClientMessage(Component.literal("§7§oСкрип довкола поволі стихає."), true);
		}
	}
}
