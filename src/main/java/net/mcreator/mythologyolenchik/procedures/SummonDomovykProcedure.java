package net.mcreator.mythologyolenchik.procedures;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Entity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.item.DomovykNotesItem;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModEntities;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;

/**
 * Обряд виклику: пригощення стоїть на печі (звичайна піч або коптильня), зараз ніч,
 * гравець прочитав "Записи знахарки" і в цьому домі ще немає Домовика.
 */
public class SummonDomovykProcedure {
	public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
		if (!(world instanceof ServerLevel level) || !(entity instanceof Player player))
			return;
		BlockPos pos = BlockPos.containing(x, y, z);
		BlockState below = level.getBlockState(pos.below());

		if (!DomovykNotesItem.knowsRitual(player)) {
			player.displayClientMessage(Component.literal("§7Каша пахне смачно... але ви не знаєте слів замовляння. Можливо, їх хтось колись записав?"), false);
			return;
		}
		if (!(below.is(Blocks.FURNACE) || below.is(Blocks.SMOKER) || below.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.PICH_CHELO)) || !below.getValue(AbstractFurnaceBlock.LIT)) {
			player.displayClientMessage(Component.literal("§7Пригощення для Домовика треба поставити на піч."), false);
			return;
		}
		// прокляту хату господар обходить стороною
		if (net.mcreator.mythologyolenchik.home.HomeMemory.get(level).isCursed(pos)) {
			player.displayClientMessage(Component.literal("§8Каша холоне неторкана. У цій хаті скривдили господаря — сюди ніхто з них не прийде, поки хату не очистять."), false);
			if (!Quests.isActive(player, Quest.BANISHED)) {
				Quests.reset(player, Quest.BANISHED);
				Quests.start(player, Quest.BANISHED);
				Quests.setHome(player, Quest.BANISHED, pos);
			}
			return;
		}
		// каша кличе лише того, хто вже живе в хаті невидимим; нового господаря треба шукати
		if (DomovykEntity.hadDomovyk(player)) {
			player.displayClientMessage(Component.literal("§8Каша холоне неторкана... Ніхто не показується: у цій хаті свого господаря нема. Його треба знайти й запросити."), false);
			if (!Quests.isActive(player, Quest.INVITE) && !Quests.isActive(player, Quest.BANISHED)) {
				Quests.reset(player, Quest.INVITE);
				Quests.start(player, Quest.INVITE);
			}
			return;
		}
		if (level.dimensionType().hasFixedTime() || level.isDay()) {
			player.displayClientMessage(Component.literal("§7Домовики не приходять удень. Дочекайтеся ночі."), false);
			return;
		}
		if (!level.getEntitiesOfClass(DomovykEntity.class, new AABB(pos).inflate(24)).isEmpty()) {
			player.displayClientMessage(Component.literal("§7У цьому домі вже є свій Домовик."), false);
			return;
		}

		DomovykEntity domovyk = MythologyOlenchikModEntities.DOMOVYK.get().create(level);
		if (domovyk == null)
			return;
		Vec3 center = Vec3.atBottomCenterOf(pos).add(0, .25, 0);
		Vec3 perch = center;
		float yaw = 0;
		for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			Vec3 candidate = center.add(side.getStepX() * .38, 0, side.getStepZ() * .38);
			if (level.noCollision(domovyk, domovyk.getBoundingBox().move(candidate.subtract(domovyk.position())))) {
				perch = candidate;
				yaw = side.getOpposite().toYRot();
				break;
			}
		}
		domovyk.moveTo(perch.x, perch.y, perch.z, yaw, 0);
		domovyk.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, null, null);
		domovyk.setHome(pos);
		domovyk.setOwner(player);
		domovyk.setPersistenceRequired();
		domovyk.beginOffering(pos);
		if (!level.addFreshEntity(domovyk))
			return;
		DomovykEntity.markHadDomovyk(player);

		level.sendParticles(ParticleTypes.LARGE_SMOKE, x + 0.5, y + 0.4, z + 0.5, 20, 0.3, 0.3, 0.3, 0.02);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + 0.5, y + 0.2, z + 0.5, 8, 0.25, 0.1, 0.25, 0.01);
		level.playSound(null, pos, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.NEUTRAL, 0.6f, 1.6f);
		player.displayClientMessage(Component.literal("§6Біля печі хтось тихо заворушився..."), false);
		if (domovyk.isHomeOutdoors())
			player.displayClientMessage(Component.literal("§7Домовик невдоволено роззирається: тут і даху немає. Його домом стане лише клаптик біля печі."), false);
		else if (domovyk.isHomeTruncated())
			player.displayClientMessage(Component.literal("§7Хата така велика, що Домовик оселився лише в її частині біля печі."), false);
		else
			player.displayClientMessage(Component.literal("§7Домовик обійшов хату й оселився в ній."), false);
		player.displayClientMessage(Component.literal("§8(Домовик лякається гучних кроків — підкрадайтеся до нього навшпиньки, затиснувши Shift.)"), false);
	}
}
