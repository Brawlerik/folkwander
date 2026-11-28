package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.Mob;
import net.minecraft.tags.FluidTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

import javax.annotation.Nullable;
import net.mcreator.mythologyolenchik.quest.QuestPresentation;

import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;

/**
 * Таємниця селища. Про неї пліткують жителі; хто почув плітку — бачить її в записнику і може розгадати.
 * Стадії: 0 — ще не почалась (місце не знайдене), 1 — триває, 2 — проміжна (план видано / сторожі встали), 9 — розгадана.
 */
public enum Mystery {
	NONE("", "", ""),
	MAVKA("Спів над водою", "Кажуть, ночами біля води хтось співає. Дівчата туди не ходять... Бабця казала, мавки люблять квіти — вінок їм до вподоби.",
			"Вночі біля води співає мавка. Прийти туди вночі з вінком із квітів і подарувати їй."),
	UPYR("Той, хто стукає вночі", "Родина чує стукіт у вікно. Голос знайомий, але людину з таким голосом нещодавно поховали.",
			"Розпитай священника й родину, оглянь просілу могилу та пройди брудним слідом. Під могилою — старий склеп. Упиря бере лише осика, а вогонь і свічка відганяють."),
	TREASURE("Невідкритий заповіт", "Після смерті старого торговця лишилася карта. Ніхто ще не знає, що він записав у заповіті.",
			"Розпитай про карту. Знайди скриню, прочитай заповіт і виріши, кому дістанеться спадок."),
	WALLED("За стіною хтось живе", "Сусідка чує стукіт після заходу сонця. Старий муляр каже, що дім просто осідає.",
			"Прийди в пустку вночі. Прислухайся, звідки лунають три удари, пауза й останній удар."),
	WITCH("Хтось доїть корів", "Корови в селі стоять пусті — молока ані краплі. А вночі біля хліва вештається чорна кішка з людськими очима... Кажуть, відьма так обертається. Вдариш таку кішку — відьма й виявиться.",
			"Корів хтось видоює. Уночі біля хліва з'являється чорна кішка-перевертень — треба її вдарити."),
	VODYANYK("Водяник біля млина", "Вночі біля води плюскає, наче колесо крутиться, а хто підійде — того тягне під воду. Діди кажуть: водяник сердиться, бо ніхто його не шанує. Йому хліб у воду кидають.",
			"Уночі біля води лютує водяник. Треба вночі кинути у воду хліб, щоб задобрити його."),
	PERELESNYK("Вогняний гість", "До вдови ночами прилітає вогняний змій — перелесник. Падає в комин, а в хаті сидить її покійний чоловік... Вона сохне на очах, а слухати нікого не хоче.",
			"Кажуть, до вдови ночами хтось приходить — наче її покійний чоловік. Розпитати сусідів і саму вдову, що в неї діється."),
	BLACK_CAT("Кішка, яка не хоче йти", "Чорна кішка повертається на той самий поріг. Господарі зачиняють віконниці, а дитина потай залишає їй їжу.",
			"Розпитай родину і знахарку. Простеж, куди кішка йде з порога."),
	SUSPECT("Людина із цвинтаря", "Хтось носить лампу на цвинтар, поки решта села спить. Паламар бачив лише постать у плащі.",
			"Знайди щоденник паламаря самостійно. Уночі простеж за людиною до могил і вислухай її, перш ніж звинувачувати."),
	KURGAN("Той, хто стереже курган", "За селом під кам'яною бабою похований давній мандрівник. Ночами над насипом горить синій вогонь.",
			"Знайди насип за кам'яними знаками. Оглянь статую. Поминальна свічка дасть дозвіл відкрити поховання.");

	public static final int SOLVED = 9;
	public final String title, rumor, task;

	Mystery(String title, String rumor, String task) {
		this.title = title;
		this.rumor = rumor;
		this.task = task;
	}

	public static Mystery byName(String n) {
		try {
			return n == null || n.isEmpty() ? NONE : valueOf(n);
		} catch (IllegalArgumentException e) {
			return NONE;
		}
	}

	/** Яка таємниця буде в селищі. Кожне селище має свою (якщо для неї є місце). */
	public static Mystery pick(Settlement s, long seed) {
		RandomSource r = RandomSource.create(seed ^ 0x5EC12E7L);
		boolean shrine = s.find(BuildingType.SHRINE) >= 0, pustka = s.find(BuildingType.PUSTKA) >= 0, house = s.find(BuildingType.HOUSE) >= 0;
		for (int i = 0; i < 8; i++) {
			Mystery m = values()[1 + r.nextInt(values().length - 1)];
			if (retired(m) || (m == UPYR || m == SUSPECT) && !shrine || m == WALLED && !pustka || (m == PERELESNYK || m == BLACK_CAT || m == SUSPECT) && !house)
				continue;
			return m;
		}
		return TREASURE;
	}

	/**
	 * Таємниці, яких більше не загадують: мавку зробимо інакше, водяника прибрали, відьму-кішку перенесено в квест знахарки.
	 * Значення лишаються в переліку, щоб старі збереження читались.
	 */
	public static boolean retired(Mystery m) {
		return m == MAVKA || m == VODYANYK || m == WITCH;
	}

	/** Старе селище з прибраною таємницею (ще не розгаданою) дістає нову. */
	static void migrate(Settlement s) {
		if (!retired(s.mystery) || solved(s))
			return;
		s.mystery = pick(s, s.seed ^ 0x2E71AEDL);
		s.mysteryStage = 0;
		s.mysteryPos = null;
		s.extra.remove("Diary");
		s.extra.remove("SusDiaryHouse");
		s.extra.remove("SusDiaryRetry");
		s.extra.remove("GraveAisle");
		s.extra.remove("SusExposed");
		s.extra.remove("Ending");
		s.extra.remove("WallOpened");
		s.extra.remove("WallSealed");
		s.extra.remove("CacheEntrance");
		s.extra.remove("Inquiry");
		s.extra.remove("SusEvidence");
		s.extra.remove("KurganHeight");
		s.extra.remove("KurganTrail");
		s.extra.remove("KurganProtected");
	}

	/** Для перевірки: загадати селищу іншу таємницю з самого початку (гравець одразу про неї знає). */
	static String debugSet(ServerPlayer sp, Settlement s, Mystery m, SettlementData data) {
		UUID ou = SPIRITS.remove(s.id);
		Entity old = ou != null ? sp.serverLevel().getEntity(ou) : null;
		if (old != null)
			old.discard();
		s.mystery = m;
		s.mysteryStage = 0;
		s.mysteryPos = null;
		s.mysteryHero = null;
		s.extra.remove("Diary");
		s.extra.remove("SusDiaryHouse");
		s.extra.remove("SusDiaryRetry");
		s.extra.remove("GraveAisle");
		s.extra.remove("SusExposed");
		s.extra.remove("Ending");
		s.extra.remove("WallOpened");
		s.extra.remove("WallSealed");
		s.extra.remove("CacheEntrance");
		s.extra.remove("Inquiry");
		s.extra.remove("SusEvidence");
		s.extra.remove("KurganHeight");
		s.extra.remove("KurganTrail");
		s.extra.remove("KurganProtected");
		BlackCat.reset(sp.serverLevel(), s);
		Perelesnyk.reset(sp.serverLevel(), s);
		Upyr.reset(sp.serverLevel(), s);
		s.mysteryKnown.add(sp.getUUID());
		locate(sp.serverLevel(), s);
		data.changed();
		VillageNet.syncJournal(sp);
		return debugInfo(s);
	}

	static String debugInfo(Settlement s) {
		String where = s.mysteryPos == null ? "місце ще не знайдене (підійди ближче, щоб завантажились чанки)" : s.mysteryPos.getX() + " " + s.mysteryPos.getY() + " " + s.mysteryPos.getZ();
		return "§d" + s.name + ": «" + (s.mystery == NONE ? "нема" : s.mystery.title) + "» (" + s.mystery.name() + "), стадія " + s.mysteryStage + ", місце: " + where
				+ "\n§7Інші: " + java.util.Arrays.stream(values()).filter(x -> x != NONE && !retired(x)).map(Enum::name).collect(java.util.stream.Collectors.joining(", "));
	}

	public static boolean solved(Settlement s) {
		return s.mystery == NONE || s.mysteryStage >= SOLVED;
	}

	public static boolean night(ServerLevel l) {
		int h = Village.hour(l);
		return h >= 21 || h < 4;
	}

	/** Живі упирі (щоб не плодити по одному щоночі). */
	private static final Map<Integer, UUID> UPYRS = new HashMap<>();
	private static final String UPYR_TAG = "mythology_olenchik_upyr", GUARD_TAG = "mythology_olenchik_guard", SPIRIT_TAG = "mythology_olenchik_spirit";
	/** Кішка-відьма, чорна кішка, водяник — по одному на селище. */
	private static final Map<Integer, UUID> SPIRITS = new HashMap<>();

	// ------------------------------------------------------------------ щосекундний тік (коли поруч є гравці)

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		if (solved(s))
			return;
		if (s.mysteryPos == null) {
			locate(l, s);
			data.changed();
			if (s.mysteryPos == null)
				return;
		}
		BlockPos p = s.mysteryPos;
		if ((s.mystery == SUSPECT || s.mystery == UPYR) && !s.extra.getBoolean("GraveAccess") && openGraveyard(l, s)) {
			s.extra.putBoolean("GraveAccess", true);
			data.changed();
		}
		if (s.mystery == SUSPECT && !s.extra.getBoolean("GraveAisle") && s.find(BuildingType.SHRINE) >= 0) {
			Building shrine = s.buildings.get(s.find(BuildingType.SHRINE));
			p = shrine.local(shrine.pw() / 2, 1, shrine.pd() - 4);
			s.mysteryPos = p;
			s.extra.putBoolean("GraveAisle", true);
			data.changed();
		}
		if (!l.isLoaded(p))
			return;
		boolean night = night(l);
		switch (s.mystery) {
			case MAVKA -> {
				if (night && anyKnowing(l, s, p, 32)) {
					l.sendParticles(ParticleTypes.GLOW, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 4, 0.8, 0.5, 0.8, 0.01);
					if (l.random.nextInt(3) == 0)
						l.playSound(null, p, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.AMBIENT, 0.6F, 0.5F + l.random.nextInt(8) * 0.12F);
					if (l.random.nextInt(6) == 0)
						l.sendParticles(ParticleTypes.NOTE, p.getX() + 0.5, p.getY() + 1.8, p.getZ() + 0.5, 1, 0.5, 0.2, 0.5, 1);
				}
			}
			case UPYR -> Upyr.tick(l, s, data);
			case WALLED -> {
				if (night && anyKnowing(l, s, p, 16) && !s.extra.getBoolean("WallOpened")) {
					long beat = l.getGameTime() / 20 % 14;
					if (beat <= 2 || beat == 5)
						l.playSound(null, p, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.AMBIENT, .55F, beat == 5 ? .55F : .75F);
					l.sendParticles(ParticleTypes.SOUL, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.4, 0.4, 0.4, 0.005);
				}
			}
			case BLACK_CAT -> BlackCat.tick(l, s, data);
			case WITCH -> {
				Entity cat = SPIRITS.containsKey(s.id) ? l.getEntity(SPIRITS.get(s.id)) : null;
				boolean time = s.mystery == WITCH ? night : night || Village.hour(l) >= 19;
				if (time && (cat == null || !cat.isAlive()) && anyKnowing(l, s, p, 40)) {
					Cat c = EntityType.CAT.create(l);
					if (c != null) {
						c.setVariant(BuiltInRegistries.CAT_VARIANT.getOrThrow(CatVariant.ALL_BLACK));
						c.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, l.random.nextFloat() * 360, 0);
						c.addTag(SPIRIT_TAG);
						c.getPersistentData().putInt("MOSettlement", s.id);
						c.setPersistenceRequired();
						l.addFreshEntity(c);
						SPIRITS.put(s.id, c.getUUID());
					}
				} else if (!time && cat != null && cat.isAlive()) {
					l.sendParticles(ParticleTypes.SMOKE, cat.getX(), cat.getY() + 0.3, cat.getZ(), 10, 0.2, 0.2, 0.2, 0.02);
					cat.discard();
					SPIRITS.remove(s.id);
				}
				if (cat instanceof Mob m && cat.isAlive()) {
					if (s.mystery == WITCH) {
						if (l.random.nextInt(3) == 0)
							l.sendParticles(ParticleTypes.WITCH, cat.getX(), cat.getY() + 0.5, cat.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
						if (!cat.blockPosition().closerThan(p, 8))
							m.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0);
					} else {
						if (!cat.blockPosition().closerThan(p, 3))
							m.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.8);
						if (l.random.nextInt(10) == 0)
							l.playSound(null, cat.blockPosition(), SoundEvents.CAT_STRAY_AMBIENT, SoundSource.NEUTRAL, 0.8F, 0.7F);
					}
				}
			}
			case VODYANYK -> {
				Entity d = SPIRITS.containsKey(s.id) ? l.getEntity(SPIRITS.get(s.id)) : null;
				if (night && anyKnowing(l, s, p, 32)) {
					if (l.random.nextInt(2) == 0)
						l.playSound(null, p, SoundEvents.BOAT_PADDLE_WATER, SoundSource.AMBIENT, 1.2F, 0.5F);
					l.sendParticles(ParticleTypes.BUBBLE_POP, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 6, 1, 0.1, 1, 0.02);
					if ((d == null || !d.isAlive()) && l.random.nextInt(20) == 0) {
						Drowned dr = EntityType.DROWNED.create(l);
						if (dr != null) {
							dr.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
							dr.setCustomName(Component.literal("§3Водяник"));
							dr.addTag(SPIRIT_TAG);
							dr.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
							dr.setHealth(40);
							l.addFreshEntity(dr);
							SPIRITS.put(s.id, dr.getUUID());
						}
					}
					// хліб, кинутий у воду гравцем
					for (ItemEntity it : l.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(6, 3, 6), x -> x.getItem().is(Items.BREAD) && x.isInWater())) {
						if (!(it.getOwner() instanceof ServerPlayer thrower))
							continue;
						it.discard();
						if (d != null)
							d.discard();
						SPIRITS.remove(s.id);
						l.sendParticles(ParticleTypes.SPLASH, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 60, 1.5, 0.3, 1.5, 0.1);
						drop(l, thrower.blockPosition(), new ItemStack(Items.PRISMARINE_SHARD, 6));
						drop(l, thrower.blockPosition(), new ItemStack(Items.NAUTILUS_SHELL));
						drop(l, thrower.blockPosition(), new ItemStack(Items.EMERALD, 8));
						thrower.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 20 * 600, 0));
						solve(thrower, s, data, "Хліб пішов під воду, вода забулькотіла й затихла. Водяник задоволений — тепер берегтиме воду й рибу.");
						break;
					}
				} else if (!night && d != null) {
					d.discard();
					SPIRITS.remove(s.id);
				}
			}
			case PERELESNYK -> Perelesnyk.tick(l, s, data);
			case SUSPECT -> {
				if (!s.extra.getBoolean("Diary") && l.getGameTime() >= s.extra.getLong("SusDiaryRetry")) {
					s.extra.putLong("SusDiaryRetry", l.getGameTime() + 200);
					hideSuspectDiary(l, s, data);
				}
				Entity sus = s.extra.hasUUID("Sus") ? l.getEntity(s.extra.getUUID("Sus")) : null;
				if (night && sus instanceof SettlerEntity villager && sus.isAlive() && sus.blockPosition().closerThan(p, 6))
					for (ServerPlayer sp : l.players())
						if (s.mysteryKnown.contains(sp.getUUID()) && sp.distanceToSqr(sus) < 144 && sp.hasLineOfSight(sus)) {
							if (recordEvidence(sp, s, data, "SusEvidence", SUSPECT_SEEN, "Ти впізнав " + villager.personName() + " біля могил. Поговори з нічним відвідувачем про цей візит."))
								villager.gesture(SettlerEntity.G_WHISPER);
						}
			}
			case KURGAN -> {
				if (night && anyKnowing(l, s, p, 96)) {
					BlockPos top = p.above(s.extra.getInt("KurganHeight") > 0 ? s.extra.getInt("KurganHeight") : 4);
					l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, top.getX() + 0.5, top.getY() + 2.4, top.getZ() + 0.5, 9, 0.35, 0.75, 0.35, 0.012);
					for (long at : s.extra.getLongArray("KurganTrail")) {
						BlockPos marker = BlockPos.of(at);
						if (l.isLoaded(marker))
							l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, marker.getX() + .5, marker.getY() + 1.15, marker.getZ() + .5, 3, .15, .06, .15, .005);
					}
				}
			}
			case TREASURE -> {
				if (s.mysteryStage == 1)
					for (ServerPlayer sp : l.players())
						if (sp.blockPosition().closerThan(p, 7) && s.mysteryKnown.contains(sp.getUUID())
								&& (s.extra.contains("CacheEntrance") ? sp.getY() < p.getY() + 2 : holding(sp, SettlementContent.oldPlan))) {
							int guards = s.extra.contains("CacheEntrance") ? 2 : 3;
							for (int i = 0; i < guards; i++) {
								Skeleton k = EntityType.SKELETON.create(l);
								if (k == null)
									continue;
								BlockPos at = s.extra.contains("CacheEntrance") ? p.north(1 + i).east(i == 0 ? 1 : -1)
										: l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.offset(l.random.nextInt(7) - 3, 0, l.random.nextInt(7) - 3));
								k.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
								k.setCustomName(Component.literal("§7Сторож скарбу"));
								k.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
								k.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
								k.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 999999, 0, false, false));
								k.addTag(GUARD_TAG);
								k.setTarget(sp);
								if (!l.noCollision(k) || !l.addFreshEntity(k))
									continue;
								l.sendParticles(ParticleTypes.SOUL, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 15, 0.3, 0.5, 0.3, 0.02);
							}
							sp.displayClientMessage(Component.literal(s.extra.contains("CacheEntrance")
									? "§7За перегородкою брязнула сталь. Сторожі прокинулись." : "§7Із землі встають кістяки — сторожі скарбу!"), false);
							s.mysteryStage = 2;
							data.changed();
							break;
						}
			}
			default -> {
			}
		}
	}

	private static boolean holding(ServerPlayer sp, net.minecraft.world.item.Item item) {
		return sp.getMainHandItem().is(item) || sp.getOffhandItem().is(item);
	}

	private static boolean anyKnowing(ServerLevel l, Settlement s, BlockPos p, int dist) {
		for (ServerPlayer sp : l.players())
			if (s.mysteryKnown.contains(sp.getUUID()) && sp.blockPosition().closerThan(p, dist))
				return true;
		return false;
	}

	private static boolean openGraveyard(ServerLevel level, Settlement s) {
		Building shrine = s.building(s.find(BuildingType.SHRINE));
		if (shrine == null || s.culture.shrine == Culture.Shrine.MOSQUE)
			return true;
		BlockPos left = shrine.local(0, 1, shrine.pd() - 2), right = shrine.local(shrine.pw() - 1, 1, shrine.pd() - 2);
		if (!level.isLoaded(left) || !level.isLoaded(right))
			return false;
		var fence = s.culture == Culture.NORD || s.culture == Culture.PODILLIA
				? Blocks.MOSSY_COBBLESTONE_WALL : s.culture.palette().fence.getBlock();
		for (BlockPos entrance : List.of(left, right))
			if (level.getBlockState(entrance).is(fence) && level.getBlockState(entrance.above()).getCollisionShape(level, entrance.above()).isEmpty()) {
				level.removeBlock(entrance, false);
				BlockPos floor = entrance.below();
				if (Builder.natural(level.getBlockState(floor)) && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP))
					level.setBlockAndUpdate(floor, Blocks.GRAVEL.defaultBlockState());
			}
		return true;
	}

	/** Знайти місце таємниці (лише коли довкола завантажений світ). */
	private static void locate(ServerLevel l, Settlement s) {
		RandomSource r = RandomSource.create(s.seed ^ 0x77A11L);
		BlockPos c = s.center;
		if (!l.isLoaded(c))
			return;
		switch (s.mystery) {
			case MAVKA -> {
				BlockPos best = water(l, s, c);
				if (best == null) {
					// води нема — тоді скарб
					s.mystery = TREASURE;
					return;
				}
				s.mysteryPos = best;
			}
			case UPYR -> {
				int i = s.find(BuildingType.SHRINE);
				if (i < 0) {
					s.mystery = TREASURE;
					return;
				}
				BlockPos g = Upyr.build(l, s);
				if (g == null)
					return;
				s.mysteryPos = g;
			}
			case WALLED -> {
				int i = s.find(BuildingType.PUSTKA);
				if (i < 0) {
					s.mystery = TREASURE;
					return;
				}
				Building b = s.buildings.get(i);
				// задня стіна хати, посередині, на рівні грудей
				BlockPos w = b.local(b.hx() + b.w() / 2 + 2, 2, b.hz() + b.d() - 1);
				if (l.getBlockState(w).isAir()) {
					w = b.local(b.hx() + b.w() - 1, 2, b.hz() + b.d() / 2 - 1);
					if (l.getBlockState(w).isAir())
						l.setBlockAndUpdate(w, s.culture.palette().wall);
				}
				s.mysteryPos = w;
			}
			case WITCH -> {
				int i = s.find(BuildingType.BARN);
				if (i < 0)
					i = s.find(BuildingType.HOUSE);
				s.mysteryPos = Village.yard(s.buildings.get(i));
			}
			case BLACK_CAT -> BlackCat.locate(l, s);
			case PERELESNYK -> Perelesnyk.locate(l, s);
			case VODYANYK -> {
				BlockPos best = water(l, s, c);
				if (best == null) {
					s.mystery = TREASURE;
					return;
				}
				s.mysteryPos = best;
			}
			case SUSPECT -> {
				List<SettlementData.Resident> adults = new ArrayList<>();
				for (SettlementData.Resident x : s.residents)
					if (!x.dead && !x.child && x.profession != Profession.PRIEST && x.profession != Profession.TEACHER)
						adults.add(x);
				if (adults.isEmpty()) {
					s.mystery = TREASURE;
					return;
				}
				SettlementData.Resident sus = adults.get(r.nextInt(adults.size()));
				s.extra.putUUID("Sus", sus.uuid);
				s.extra.putString("SusName", sus.name);
				int i = s.find(BuildingType.SHRINE);
				if (i >= 0) {
					Building b = s.buildings.get(i);
					s.mysteryPos = b.local(b.pw() / 2, 1, b.pd() - 4);
				} else
					s.mysteryPos = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.offset(s.radius - 4, 0, 0));
			}
			case KURGAN -> {
				for (int tries = 0; tries < 28 && s.mysteryPos == null; tries++) {
					double a = r.nextDouble() * Math.PI * 2;
					int dist = s.radius + 12 + r.nextInt(14);
					BlockPos q = c.offset((int) (Math.cos(a) * dist), 0, (int) (Math.sin(a) * dist));
					if (!l.isLoaded(q.offset(7, 0, 7)) || !l.isLoaded(q.offset(-7, 0, -7))
							|| !l.isLoaded(q.offset(7, 0, -7)) || !l.isLoaded(q.offset(-7, 0, 7)))
						continue;
					BlockPos g = q.atY(Builder.realGround(l, q.getX(), q.getZ()));
					if (kurganSite(l, g)) {
						kurgan(l, g, c);
						s.mysteryPos = g.above();
						s.extra.putInt("KurganHeight", 4);
						s.extra.putLongArray("KurganTrail", kurganTrail(l, s, g));
					}
				}
			}
			case TREASURE -> {
				for (int attempt = 0; attempt < 16 && s.mysteryPos == null; attempt++) {
					double angle = r.nextDouble() * Math.PI * 2;
					int distance = s.radius + 12 + r.nextInt(14);
					BlockPos q = c.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
					if (!l.isLoaded(q))
						continue;
					BlockPos entrance = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q);
					if (buildTreasureCache(l, s, entrance)) {
						s.mysteryPos = entrance.offset(0, -5, 6);
						s.extra.putLong("CacheEntrance", entrance.asLong());
					}
				}
			}
			default -> {
			}
		}
		if (s.mysteryPos != null && s.mysteryStage == 0)
			s.mysteryStage = 1;
		if (s.mysteryPos != null && s.mystery != SUSPECT && s.mystery != KURGAN && !s.extra.getBoolean("Diary"))
			diary(l, s);
	}

	private static boolean kurganSite(ServerLevel level, BlockPos ground) {
		for (int dx = -6; dx <= 6; dx++)
			for (int dz = -6; dz <= 6; dz++) {
				if (dx * dx + dz * dz > 36)
					continue;
				BlockPos floor = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ground.offset(dx, 0, dz)).below();
				BlockState footing = level.getBlockState(floor);
				if (Math.abs(floor.getY() - ground.getY()) > 2 || Builder.icy(level, floor)
						|| !Builder.natural(footing) || Builder.tree(footing) || !footing.isFaceSturdy(level, floor, Direction.UP))
					return false;
				for (int y = 1; y <= 5; y++) {
					BlockPos at = ground.offset(dx, y, dz);
					BlockState state = level.getBlockState(at);
					if (Builder.tree(state) || !state.getFluidState().isEmpty()
							|| !state.canBeReplaced() && !(y <= 2 && Builder.natural(state)))
						return false;
				}
			}
		return true;
	}

	private static void kurgan(ServerLevel level, BlockPos ground, BlockPos village) {
		for (int dx = -6; dx <= 6; dx++)
			for (int dz = -6; dz <= 6; dz++) {
				double radius = Math.sqrt(dx * dx + dz * dz);
				if (radius > 6)
					continue;
				int height = Math.max(1, (int) Math.ceil(4.5 - radius * .73));
				int floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ground.getX() + dx, ground.getZ() + dz) - ground.getY();
				for (int y = floor; y <= height; y++)
					level.setBlock(ground.offset(dx, y, dz), y == height ? Blocks.GRASS_BLOCK.defaultBlockState()
							: Blocks.DIRT.defaultBlockState(), 2);
			}
		Direction face = Direction.getNearest(village.getX() - ground.getX(), 0, village.getZ() - ground.getZ());
		level.setBlockAndUpdate(ground.above(5), net.mcreator.mythologyolenchik.decor.DecorBlocks.KAMIANA_BABA.defaultBlockState()
				.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, face));
		level.setBlockAndUpdate(ground.above(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face));
		if (level.getBlockEntity(ground.above()) instanceof ChestBlockEntity chest) {
			chest.setItem(4, new ItemStack(Items.AMETHYST_SHARD, 8));
			chest.setItem(12, new ItemStack(Items.GOLD_INGOT, 9));
			chest.setItem(14, new ItemStack(Economy.silver, 6));
			ItemStack note = new ItemStack(SettlementContent.letter);
			note.setHoverName(Component.literal("Лист із кургану"));
			note.getOrCreateTag().putString("Text", "«Дорога привела мене в цей край, і тут мене прихистили. Подорожньому, що згадає мене вогнем, лишаю те, з чим ішов додому.»");
			chest.setItem(13, note);
		}
	}

	private static long[] kurganTrail(ServerLevel level, Settlement s, BlockPos mound) {
		List<Long> markers = new ArrayList<>();
		BlockPos start = s.square();
		double dx = mound.getX() - start.getX(), dz = mound.getZ() - start.getZ(), distance = Math.hypot(dx, dz);
		for (double remaining = distance - Math.max(8, s.radius - 2); remaining >= 8; remaining -= 7) {
			double fraction = 1 - remaining / distance;
			BlockPos sample = start.offset((int) Math.round(dx * fraction), 0, (int) Math.round(dz * fraction));
			if (!level.isLoaded(sample))
				continue;
			BlockPos marker = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sample);
			if (!level.getBlockState(marker).canBeReplaced() || !level.getFluidState(marker).isEmpty()
					|| !Builder.natural(level.getBlockState(marker.below())) || s.buildingAt(marker) >= 0)
				continue;
			level.setBlockAndUpdate(marker, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
			markers.add(marker.asLong());
		}
		return markers.stream().mapToLong(Long::longValue).toArray();
	}

	static boolean hasKurganKeepsake(Settlement s, ItemStack item) {
		return item.is(Items.AMETHYST_SHARD) && item.hasTag() && item.getTag().contains("KurganRelic")
				&& item.getTag().getInt("KurganRelic") == s.id;
	}

	static String kurganTalk(ServerPlayer player, Settlement s, SettlementData data) {
		if (s.mysteryPos == null)
			return moundHint(s);
		if (recordEvidence(player, s, data, "Inquiry", 1, "Мандрівник повернув уламок прикраси із кургану.")) {
			ItemStack keepsake = new ItemStack(Items.AMETHYST_SHARD);
			keepsake.getOrCreateTag().putInt("KurganRelic", s.id);
			keepsake.setHoverName(Component.literal("Уламок прикраси з кургану"));
			BoardQuests.give(player, keepsake);
			return moundHint(s) + " Ось уламок прикраси, який колись забрали з поховання. Можеш повернути його кам’яній бабі або запалити свічку й дослідити насип.";
		}
		return moundHint(s) + " Уламок повертають біля статуї. Для огляду поховання можна запалити поминальну свічку.";
	}

	static boolean offerAtMound(ServerPlayer player, BlockPos pos, ItemStack held, SettlementData data) {
		for (Settlement s : data.all()) {
			if (s.mystery != KURGAN || solved(s) || s.mysteryPos == null || s.mysteryStage >= 2
					|| !pos.equals(s.mysteryPos.above(s.extra.contains("KurganHeight") ? s.extra.getInt("KurganHeight") : 4)))
				continue;
			if (!s.mysteryKnown.contains(player.getUUID())) {
				player.displayClientMessage(Component.literal("Розпитай у селі, кого тут поховали."), true);
				return true;
			}
			if (hasKurganKeepsake(s, held)) {
				if (!player.isCreative())
					held.shrink(1);
				ServerLevel level = player.serverLevel();
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 24, .4, .5, .4, .012);
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .8F, .9F);
				s.extra.putBoolean("KurganProtected", true);
				finish(player, s, data, "Прикраса повернулася до поховання. Вартовий більше не з’являється над насипом.");
				return true;
			}
			if (!held.is(net.minecraft.tags.ItemTags.CANDLES)) {
				player.displayClientMessage(Component.literal("Для поминання потрібна свічка. Торкнися статуї, тримаючи свічку."), true);
				return true;
			}
			ServerLevel level = player.serverLevel();
			if (!player.isCreative())
				held.shrink(1);
			s.mysteryStage = 2;
			data.changed();
			level.playSound(null, pos, SoundEvents.SOUL_ESCAPE, SoundSource.AMBIENT, 1F, 1F);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + .5, pos.getY() + 1.2, pos.getZ() + .5, 28, .5, .4, .5, .02);
			player.displayClientMessage(Component.literal("Синій вогонь прихилився до землі. Розкопай насип під статуєю, щоб відкрити поховання."), false);
			VillageNet.syncJournal(player);
			return true;
		}
		return false;
	}

	static boolean sealedMound(SettlementData data, BlockPos pos) {
		for (Settlement s : data.all())
			if (s.mystery == KURGAN && s.mysteryPos != null
					&& (!solved(s) && s.mysteryStage < 2 || s.extra.getBoolean("KurganProtected"))
					&& (pos.equals(s.mysteryPos) || pos.equals(s.mysteryPos.above(s.extra.contains("KurganHeight") ? s.extra.getInt("KurganHeight") : 4))))
				return true;
		return false;
	}

	/** Щоденник чи записка з підказкою — у скрині однієї з хат. */
	private static void diary(ServerLevel l, Settlement s) {
		String[] pages = switch (s.mystery) {
			case TREASURE -> new String[] {"Скарб закопано за селом ще за козаччини. План дід віддав комусь із наших — розпитай людей."};
			case UPYR -> new String[] {"Упир удень лежить у домовині рум'яний, як живий. Звичайна зброя його не бере — тільки осика. Вогню боїться, а свічки на вікні не переступить.",
					"Буває, що мертвий ходить, бо його не поминають. Простять рідні, відслужать панахиду — і він ляже."};
			case MAVKA -> new String[] {"Мавки виходять уночі до води. Не кривдь їх — подаруй вінок із квітів, і вони віддячать."};
			case WALLED -> new String[] {"Господар пустки, кажуть, замурував у стіну свій скарб і не встиг дістати. Вночі слухай, звідки стукає."};
			case WITCH -> new String[] {"Чорна кішка біля хліва — то не кішка. Удар її — і відьма покажеться в людській подобі."};
			case VODYANYK -> new String[] {"Водяника треба шанувати: вночі киньте у воду хліба — і він подобріє."};
			case PERELESNYK -> new String[] {"Перелесник лиш тоді боїться, коли вдова сама його не хоче. Силою не відженеш — спершу переконай її.",
					"Мак, посвячений у церкві, — на поріг, на вікна, на піч. Змій битиметься до світанку, а мак горітиме. Не давай йому вигоріти.", "А як вдова сама його відпустить — хай дасть йому поминальне, кутю й мед, як усім покійним дають. Пом'янутий не вертається."};
			case BLACK_CAT -> new String[] {"Чорна кішка на порозі — не завжди смерть. Буває, то душа когось із роду, кого забули поминати.",
					"Такій душі несуть кутю, а свічку ставлять поруч. І могилу треба доглянути."};
			default -> null;
		};
		if (pages == null)
			return;
		List<Building> houses = new ArrayList<>();
		for (Building b : s.buildings)
			if (Village.isHouse(b.type()) && !b.reserved() && b.w() > 0)
				houses.add(b);
		RandomSource r = RandomSource.create(s.seed ^ 0xD1A2L);
		for (int tries = 0; tries < 6 && !houses.isEmpty(); tries++) {
			Building b = houses.get(r.nextInt(houses.size()));
			BoundingBox box = b.box();
			if (!l.isLoaded(new BlockPos(box.minX(), box.minY(), box.minZ())) || !l.isLoaded(new BlockPos(box.maxX(), box.minY(), box.maxZ())))
				continue;
			for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), Math.min(box.maxY(), box.minY() + 8), box.maxZ()))
				if (l.getBlockEntity(p) instanceof net.minecraft.world.Container ct) {
					int slot = -1;
					for (int k = 0; k < ct.getContainerSize(); k++)
						if (ct.getItem(k).isEmpty()) {
							slot = k;
							break;
						}
					if (slot < 0)
						continue;
					ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
					CompoundTag t = book.getOrCreateTag();
					t.putString("title", s.mystery == SUSPECT || s.mystery == KURGAN ? "Щоденник" : "Записка");
					t.putString("author", s.mystery == SUSPECT ? "паламар" : "дід " + PeopleNames.first(s.culture, false, r));
					net.minecraft.nbt.ListTag pl = new net.minecraft.nbt.ListTag();
					for (String pg : pages)
						pl.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(pg))));
					t.put("pages", pl);
					t.putBoolean("resolved", true);
					ct.setItem(slot, book);
					s.extra.putBoolean("Diary", true);
					return;
				}
		}
	}

	static void hideSuspectDiary(ServerLevel level, Settlement s, SettlementData data) {
		if (s.extra.getBoolean("Diary") || !s.extra.hasUUID("Sus"))
			return;
		BlockPos landmark = graveLandmark(s);
		int houseIndex = -1, bookSlot = -1;
		double nearest = Double.MAX_VALUE;
		net.minecraft.world.Container storage = null;
		for (int i = 0; i < s.buildings.size(); i++) {
			Building house = s.buildings.get(i);
			if (!Village.isHouse(house.type()) || house.type() == BuildingType.PUSTKA || house.reserved()
					|| house.w() < 5 || house.d() < 5)
				continue;
			double distance = house.door().distSqr(landmark);
			if (distance >= nearest)
				continue;
			// The household chest is in the back room of the regular house and the khata.
			BlockPos chest = house.local(house.hx() + house.w() - 3, 1, house.hz() + house.d() - 2);
			if (!level.isLoaded(chest) || !(level.getBlockEntity(chest) instanceof net.minecraft.world.Container candidate))
				continue;
			for (int slot = 0; slot < candidate.getContainerSize(); slot++) {
				if (candidate.getItem(slot).isEmpty()) {
					houseIndex = i;
					bookSlot = slot;
					nearest = distance;
					storage = candidate;
					break;
				}
			}
		}
		if (storage == null)
			return;

		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		CompoundTag tag = book.getOrCreateTag();
		tag.putInt("SuspectDiary", s.id);
		tag.putString("title", "Щоденник паламаря");
		tag.putString("author", "Паламар");
		var pages = new net.minecraft.nbt.ListTag();
		for (String page : List.of("Опівночі хтось приходить на цвинтар. За святинею є бічний прохід до могил.",
				"Я бачив світло лампи. Сліди схожі на черевики наших майстрів. Та однакові черевики носить пів села.",
				"Дивно: щоночі ця людина зупиняється біля однієї могили. Треба простежити, що вона там робить."))
			pages.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
		tag.put("pages", pages);
		tag.putBoolean("resolved", true);
		storage.setItem(bookSlot, book);
		storage.setChanged();
		s.extra.putBoolean("Diary", true);
		s.extra.putInt("SusDiaryHouse", houseIndex);
		s.extra.remove("SusDiaryRetry");
		data.changed();
	}

	private static BlockPos graveLandmark(Settlement s) {
		Building shrine = s.building(s.find(BuildingType.SHRINE));
		return shrine == null ? s.square() : shrine.door();
	}

	static String suspectDiaryHint(Settlement s) {
		Building house = s.extra.contains("SusDiaryHouse") ? s.building(s.extra.getInt("SusDiaryHouse")) : null;
		if (house == null)
			return "Пошукай щоденник паламаря у скринях у хатах біля святині.";
		BlockPos landmark = graveLandmark(s);
		String direction = SettlementEvents.direction(house.door().getX() - landmark.getX(), house.door().getZ() - landmark.getZ());
		return "Паламар ховав щоденник у скрині в задній кімнаті. Від святині йди " + direction + ".";
	}

	static String moundHint(Settlement s) {
		if (s.mysteryPos == null)
			return "Сліди ще не знайшли. За межами села шукай пагорб із кам'яною бабою.";
		return "Від майдану йди " + SettlementEvents.direction(s.mysteryPos.getX() - s.square().getX(),
				s.mysteryPos.getZ() - s.square().getZ()) + ". За останніми дворами кам'яні знаки ведуть до насипу. Вночі над ними видно синій вогонь.";
	}

	/** Підозрюваний уночі йде на цвинтар. */
	@Nullable
	static BlockPos suspectNight(Settlement s, UUID u, ServerLevel l) {
		if (s.mystery != SUSPECT || solved(s) || s.mysteryPos == null || !s.extra.hasUUID("Sus") || !s.extra.getUUID("Sus").equals(u))
			return null;
		int h = Village.hour(l);
		return (h >= 22 || h < 4) && !s.extra.getBoolean("SusExposed") ? s.mysteryPos : null;
	}

	private static int evidence(ServerPlayer sp, Settlement s, String key) {
		return s.extra.getCompound(key).getInt(sp.getUUID().toString());
	}

	static boolean recordEvidence(ServerPlayer sp, Settlement s, SettlementData data, String key, int bit, String line) {
		int old = evidence(sp, s, key);
		if ((old & bit) != 0)
			return false;
		CompoundTag clues = s.extra.getCompound(key);
		clues.putInt(sp.getUUID().toString(), old | bit);
		s.extra.put(key, clues);
		learn(sp, s, data);
		data.changed();
		QuestPresentation.show(sp, QuestPresentation.CLUE, s.mystery.title, line);
		sp.displayClientMessage(Component.literal("§7✎ " + line), false);
		VillageNet.syncJournal(sp);
		return true;
	}

	static void readEvidence(ServerPlayer player, ItemStack book, SettlementData data) {
		CompoundTag tag = book.getTag();
		if (tag == null || !tag.contains("SuspectDiary") || !book.is(Items.WRITTEN_BOOK))
			return;
		Settlement s = data.byId(tag.getInt("SuspectDiary"));
		if (s != null && s.mystery == SUSPECT && !solved(s))
			recordEvidence(player, s, data, "SusEvidence", SUSPECT_DIARY, "У щоденнику паламаря є опис нічних відвідин.");
	}

	private static int suspectVariant(Settlement s) {
		return Math.floorMod(s.seed, 3);
	}

	private static final int SUSPECT_DIARY = 1, SUSPECT_SEEN = 2, SUSPECT_HEARD = 4;

	private static boolean isSuspect(Settlement s, SettlerEntity e) {
		return s.extra.hasUUID("Sus") && s.extra.getUUID("Sus").equals(e.getUUID());
	}

	static boolean canQuestionSuspect(ServerPlayer sp, SettlerEntity e, Settlement s) {
		return s.mystery == SUSPECT && !solved(s) && isSuspect(s, e)
				&& (evidence(sp, s, "SusEvidence") & SUSPECT_SEEN) != 0;
	}

	@Nullable
	static String suspectTalk(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		if (s.mystery != SUSPECT || solved(s) || !s.mysteryKnown.contains(sp.getUUID()) || !isSuspect(s, e))
			return null;
		if (!canQuestionSuspect(sp, e, s)) {
			if (sp.getMainHandItem().is(SettlementContent.aspenStake)) {
				recordEvidence(sp, s, data, "SusEvidence", 8, "Людина образилася на приватне звинувачення без доказів.");
				e.feel(Emotions.ANGER, 300);
				return "Кілка сховай. Що ти сам бачив, окрім тіні з лампою?";
			}
			return "Так, я маю лампу. У нас усі такі носять. Якщо хочеш розпитати, зустрінь мене там, де мене бачили.";
		}
		recordEvidence(sp, s, data, "SusEvidence", SUSPECT_HEARD, "Ти почув пояснення нічного відвідувача.");
		return switch (suspectVariant(s)) {
			case 0 -> "Я залишаю хліб на могилі близької людини. Цього ще нікому не казав. Можеш лишити це між нами.";
			case 1 -> "Я справді взяв кілька речей із поховання. Вони в мене. Як попросиш, віднесу їх служителеві.";
			default -> "Удень я нічого не пам’ятаю, а зранку руки в землі. Якщо принесеш свячену воду, я спробую вирватися з цієї омани.";
		};
	}

	static boolean canResolveSuspect(ServerPlayer sp, SettlerEntity e, Settlement s) {
		int required = SUSPECT_SEEN | SUSPECT_HEARD;
		return s.mystery == SUSPECT && !solved(s) && (evidence(sp, s, "SusEvidence") & required) == required
				&& (isSuspect(s, e) || e.profession() == Profession.PRIEST && suspectVariant(s) != 2);
	}

	static String suspectEndingOption(SettlerEntity visitor, Settlement s) {
		boolean privateTalk = isSuspect(s, visitor);
		return switch (suspectVariant(s)) {
			case 0 -> privateTalk ? "Зберегти цю розмову в таємниці" : "Попросити служителя вгамувати плітки";
			case 1 -> privateTalk ? "Попросити повернути речі з могили" : "Розповісти служителю про вкрадені речі";
			default -> "Запропонувати свячену воду";
		};
	}

	static String resolveSuspect(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		if (!canResolveSuspect(sp, e, s))
			return "Спочатку вислухай нічного відвідувача й з'ясуй, навіщо він ходить до могил.";
		String ending;
		switch (suspectVariant(s)) {
			case 0 -> ending = isSuspect(s, e)
					? "Історія лишилася між вами. Відвідувач і далі може приходити до могили."
					: "Служитель попросив громаду облишити плітки. Відвідувач і далі може приходити до могили.";
			case 1 -> ending = "Речі з поховання повернули служителеві. Нічні візити припинилися.";
			default -> {
				ItemStack water = sp.getMainHandItem().is(SettlementContent.holyWater) ? sp.getMainHandItem() : sp.getOffhandItem();
				if (!water.is(SettlementContent.holyWater))
					return "Візьми свячену воду в руку. Служитель може освятити пляшку чистої води.";
				if (!sp.isCreative())
					water.shrink(1);
				sp.serverLevel().sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 1, e.getZ(), 16, .35, .5, .35, .04);
				ending = "Відвідувач уперше згадав, як повернувся з цвинтаря. Нічний примус минув.";
			}
		}
		finish(sp, s, data, ending);
		return ending;
	}

	/** Найближча до селища вода за його серединою. */
	@Nullable
	private static BlockPos water(ServerLevel l, Settlement s, BlockPos c) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (int dx = -s.radius - 24; dx <= s.radius + 24; dx += 3)
			for (int dz = -s.radius - 24; dz <= s.radius + 24; dz += 3) {
				BlockPos q = c.offset(dx, 0, dz);
				if (!l.isLoaded(q))
					continue;
				BlockPos top = l.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, q).below();
				if (!l.getFluidState(top).is(FluidTags.WATER))
					continue;
				double d = q.distSqr(c);
				if (d > (s.radius * 0.6) * (s.radius * 0.6) && d < bd) {
					bd = d;
					best = top;
				}
			}
		return best;
	}

	// ------------------------------------------------------------------ дії гравця

	/** Удар по духу. Повертає true, якщо удар треба скасувати (кішка не гине — перекидається або тікає). */
	static boolean spiritHurt(Entity victim, @Nullable ServerPlayer sp, SettlementData data) {
		if (!victim.getTags().contains(SPIRIT_TAG) || !(victim instanceof Cat))
			return false;
		Settlement s = data.byId(victim.getPersistentData().getInt("MOSettlement"));
		if (s == null || sp == null)
			return true;
		ServerLevel l = sp.serverLevel();
		if (s.mystery == WITCH && !solved(s)) {
			l.sendParticles(ParticleTypes.WITCH, victim.getX(), victim.getY() + 0.5, victim.getZ(), 40, 0.4, 0.6, 0.4, 0.1);
			l.playSound(null, victim.blockPosition(), SoundEvents.WITCH_HURT, SoundSource.HOSTILE, 1.5F, 1F);
			victim.discard();
			SPIRITS.remove(s.id);
			sp.displayClientMessage(Component.literal("§5Кішка скрикнула людським голосом і перекинулась на стару жінку! «Не бий, не бий! Більше не буду чужих корів доїти...» — і втекла з села."), false);
			drop(l, sp.blockPosition(), new ItemStack(Items.MILK_BUCKET));
			drop(l, sp.blockPosition(), new ItemStack(Items.EMERALD, 10));
			drop(l, sp.blockPosition(), new ItemStack(Items.EXPERIENCE_BOTTLE, 6));
			solve(sp, s, data, "Відьму викрито. Корови знову дають молоко.");
			return true;
		}
		if (s.mystery == BLACK_CAT)
			sp.displayClientMessage(Component.literal("§8Кішка зашипіла й відскочила. Бити її — лихо кликати."), true);
		return true;
	}

	/** Корови в селищі з відьмою не доються. */
	static boolean milkStolen(ServerPlayer sp, Entity cow, SettlementData data) {
		Settlement s = data.at(cow.blockPosition());
		if (s == null || s.mystery != WITCH || solved(s))
			return false;
		sp.displayClientMessage(Component.literal("§7Вим'я порожнє — хтось уже видоїв корову вночі..."), true);
		learn(sp, s, data);
		return true;
	}

	/** Гравець годує чорну кішку — тепер усе в BlackCat. */
	static boolean feedCat(ServerPlayer sp, Entity cat, ItemStack st, SettlementData data) {
		return BlackCat.feed(sp, cat, st, data);
	}

	@SuppressWarnings("unused")
	private static boolean feedCatOld(ServerPlayer sp, Entity cat, ItemStack st, SettlementData data) {
		if (!cat.getTags().contains(SPIRIT_TAG))
			return false;
		Settlement s = data.byId(cat.getPersistentData().getInt("MOSettlement"));
		if (s == null || s.mystery != BLACK_CAT || solved(s))
			return false;
		if (!(st.is(Items.COD) || st.is(Items.SALMON) || st.is(Items.COOKED_COD) || st.is(Items.COOKED_SALMON) || st.is(SettlementContent.taranya)))
			return false;
		if (!sp.isCreative())
			st.shrink(1);
		ServerLevel l = sp.serverLevel();
		l.sendParticles(ParticleTypes.SOUL, cat.getX(), cat.getY() + 0.5, cat.getZ(), 30, 0.3, 0.6, 0.3, 0.03);
		l.playSound(null, cat.blockPosition(), SoundEvents.CAT_PURREOW, SoundSource.NEUTRAL, 1F, 0.8F);
		cat.discard();
		SPIRITS.remove(s.id);
		sp.displayClientMessage(Component.literal("§7Кішка з'їла рибу, потерлась об ноги — і розтанула, як туман. Тихий голос: «Дякую... Я лиш чекала, щоб хтось мене згадав. Тепер піду спокійно.»"), false);
		drop(l, sp.blockPosition(), new ItemStack(Items.EMERALD, 8));
		drop(l, sp.blockPosition(), new ItemStack(Items.AMETHYST_SHARD, 4));
		sp.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 1200, 0));
		sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 600, 0));
		solve(sp, s, data, "Неприкаяна душа знайшла спокій. Чорна кішка більше не приходить.");
		return true;
	}

	/** Мак або полин у хаті вдови вночі. */
	static boolean poppy(ServerPlayer sp, Settlement s, SettlementData data) {
		if (s.mystery == PERELESNYK && !solved(s) && s.mysteryPos != null && sp.blockPosition().closerThan(s.mysteryPos, 6)) {
			sp.displayClientMessage(Component.literal("§7Простий мак тут не поможе. Його треба посвятити — та й вдова мусить сама того хотіти."), true);
			return true;
		}
		return false;
	}

	@SuppressWarnings("unused")
	private static boolean poppyOld(ServerPlayer sp, Settlement s, SettlementData data) {
		if (s.mystery != PERELESNYK || solved(s) || s.mysteryPos == null || !sp.blockPosition().closerThan(s.mysteryPos, 6))
			return false;
		ServerLevel l = sp.serverLevel();
		if (!night(l)) {
			sp.displayClientMessage(Component.literal("§7Удень перелесника нема. Приходь уночі."), true);
			return true;
		}
		BlockPos p = s.mysteryPos;
		l.sendParticles(ParticleTypes.FLAME, p.getX() + 0.5, p.getY() + 2, p.getZ() + 0.5, 80, 2, 1.5, 2, 0.15);
		l.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 2, p.getZ() + 0.5, 30, 1, 1, 1, 0.05);
		l.playSound(null, p, SoundEvents.BLAZE_DEATH, SoundSource.HOSTILE, 1.5F, 0.6F);
		sp.displayClientMessage(Component.literal("§6Вогняний змій завив, розсипався іскрами й полетів геть. Вдова плаче від радості й дякує тобі."), false);
		drop(l, sp.blockPosition(), new ItemStack(Items.EMERALD, 10));
		drop(l, sp.blockPosition(), new ItemStack(Items.GOLD_INGOT, 3));
		drop(l, sp.blockPosition(), new ItemStack(Items.BLAZE_ROD, 2));
		solve(sp, s, data, "Перелесник більше не прилітає.");
		return true;
	}

	/** Житель розповів про таємницю. */
	static void learn(ServerPlayer sp, Settlement s, SettlementData data) {
		if (s.mystery == NONE || solved(s))
			return;
		if (s.mysteryKnown.add(sp.getUUID())) {
			QuestPresentation.show(sp, QuestPresentation.START, s.mystery.title, s.name + " · записано до хроніки.");
			data.changed();
			VillageNet.syncJournal(sp);
		}
	}

	static final int TREASURE_MAP_PRICE = 25;

	static boolean hasTreasurePlan(ServerPlayer player, Settlement s) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack item = inventory.getItem(i);
			CompoundTag tag = item.getTag();
			if (item.is(SettlementContent.oldPlan) && tag != null && tag.contains("Target") && tag.getInt("Settlement") == s.id)
				return true;
		}
		return false;
	}

	static String buyTreasurePlan(ServerPlayer player, Settlement s, SettlementData data) {
		if (s.mystery != TREASURE || solved(s) || s.mysteryPos == null)
			return "Зараз я не продаю карту.";
		if (hasTreasurePlan(player, s))
			return "Карта вже в тебе. Візьми її в руку, щоб звіритися зі шляхом.";
		var inventory = player.getInventory();
		if (Economy.balance(inventory) < TREASURE_MAP_PRICE)
			return "За карту прошу " + Economy.format(TREASURE_MAP_PRICE) + ". Приходь, як назбираєш.";
		if (!ensureTreasureChest(player.serverLevel(), s))
			return "Повернися згодом. Мені треба ще дещо звірити на карті.";

		ItemStack plan = new ItemStack(SettlementContent.oldPlan);
		mark(plan, s);
		if (!Economy.transact(inventory, -TREASURE_MAP_PRICE, ItemStack.EMPTY, plan))
			return "Бракує місця для карти чи решти.";
		learn(player, s, data);
		data.changed();
		return "Тримай карту. Візьми її в руку, щоб звірятися зі шляхом. Схованку стережуть.";
	}

	private static boolean buildTreasureCache(ServerLevel level, Settlement village, BlockPos entrance) {
		if (entrance.getY() < level.getMinBuildHeight() + 7 || !level.isEmptyBlock(entrance))
			return false;
		for (BlockPos cell : BlockPos.betweenClosed(entrance.offset(-2, -6, -1), entrance.offset(2, -1, 7))) {
			if (!level.isLoaded(cell) || village.buildingAt(cell) >= 0 || level.getBlockEntity(cell) != null)
				return false;
			BlockState state = level.getBlockState(cell);
			if (state.isAir() || !state.getFluidState().isEmpty() || !state.isRedstoneConductor(level, cell) || !Builder.natural(state))
				return false;
		}
		for (BlockPos cell : BlockPos.betweenClosed(entrance.offset(-2, -6, -1), entrance.offset(2, -2, 7))) {
			int x = cell.getX() - entrance.getX(), y = cell.getY() - entrance.getY(), z = cell.getZ() - entrance.getZ();
			boolean shell = Math.abs(x) == 2 || y == -6 || y == -2 || z == -1 || z == 7
					|| z == 3 && (x != 0 || y == -3);
			boolean shaft = x == 0 && z == 0 && y >= -5;
			BlockState state = shell && !shaft ? (y == -6 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState()
					: Blocks.AIR.defaultBlockState();
			level.setBlock(cell, state, 2);
		}
		level.setBlock(entrance.below(), Blocks.AIR.defaultBlockState(), 2);
		BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH);
		for (int y = -5; y < 0; y++)
			level.setBlock(entrance.offset(0, y, 0), ladder, 2);
		level.setBlockAndUpdate(entrance, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
				.setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.SOUTH)
				.setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		BlockPos marker = entrance.north();
		if (level.isEmptyBlock(marker) && level.getBlockState(marker.below()).isFaceSturdy(level, marker.below(), Direction.UP))
			level.setBlockAndUpdate(marker, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
		BlockPos chestPos = entrance.offset(0, -5, 6);
		level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
		if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
			chest.setItem(4, new ItemStack(Items.GOLD_INGOT, 8));
			chest.setItem(12, new ItemStack(Economy.silver, 8));
			chest.setItem(14, new ItemStack(Items.AMETHYST_SHARD, 3));
			chest.setChanged();
		}
		return true;
	}

	private static boolean ensureTreasureChest(ServerLevel level, Settlement s) {
		BlockPos pos = s.mysteryPos;
		if (!level.isLoaded(pos))
			return false;
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity)
			return true;
		if (s.extra.contains("CacheEntrance"))
			return false;
		level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
		if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest))
			return false;
		chest.setLootTable(new ResourceLocation("minecraft", "chests/buried_treasure"), s.seed);
		chest.setItem(13, new ItemStack(Economy.silver, 8 + level.random.nextInt(5)));
		chest.setItem(4, new ItemStack(Items.GOLD_INGOT, 6));
		return true;
	}

	private static void mark(ItemStack plan, Settlement s) {
		CompoundTag t = plan.getOrCreateTag();
		t.putLong("Target", s.mysteryPos.asLong());
		if (s.extra.contains("CacheEntrance"))
			t.putLong("Entrance", s.extra.getLong("CacheEntrance"));
		t.putString("Village", s.name);
		t.putInt("Settlement", s.id);
		plan.setHoverName(Component.literal("§6Старий план скарбу (" + s.name + ")"));
	}

	/**
	 * План без позначки (знайдений чи взятий з творчого режиму): прив'язати до найближчого селища, де ходять чутки про скарб.
	 * Повертає назву селища або null, якщо поблизу скарбу ніхто не шукає.
	 */
	@Nullable
	static String bindPlan(ServerPlayer sp, ItemStack plan, SettlementData data) {
		Settlement best = null;
		double bd = 1200 * 1200;
		for (Settlement s : data.all()) {
			if (s.mystery != TREASURE || solved(s) || s.mysteryPos == null)
				continue;
			double d = s.center.distSqr(sp.blockPosition());
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		if (best == null)
			return null;
		if (!ensureTreasureChest(sp.serverLevel(), best))
			return null;
		if (best.mysteryStage < 1)
			best.mysteryStage = 1;
		mark(plan, best);
		learn(sp, best, data);
		data.changed();
		return best.name;
	}

	/** Гравець відкрив скриню (подія з VillageEvents). */
	static void openedChest(ServerPlayer sp, BlockPos pos, Settlement s, SettlementData data) {
		if (solved(s) || !pos.equals(s.mysteryPos))
			return;
		if (s.mystery == TREASURE && (evidence(sp, s, "Inquiry") & 2) == 0 && !carriesWill(sp, s)) {
			recordEvidence(sp, s, data, "Inquiry", 1, "У скрині є заповіт. Прочитай його перед поділом спадку.");
			ItemStack will = new ItemStack(SettlementContent.letter);
			CompoundTag tag = will.getOrCreateTag();
			tag.putInt("Will", s.id);
			tag.putString("Text", "Мій борг перед сусідами не зникає зі мною. Хто знайде цей лист, нехай поверне борг, а решту віддасть моїй родині.");
			will.setHoverName(Component.literal("Невідкритий заповіт · " + s.name));
			BoardQuests.give(sp, will);
		}
		if (s.mystery == KURGAN && s.mysteryStage >= 2)
			finish(sp, s, data, "У похованні знайдено запис мандрівника та дар, який він залишив подорожнім.", "Відкрито доступ до поховальних знахідок.");
	}

	private static boolean carriesWill(ServerPlayer player, Settlement s) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack item = player.getInventory().getItem(slot);
			CompoundTag tag = item.getTag();
			if (item.is(SettlementContent.letter) && tag != null && tag.contains("Will") && tag.getInt("Will") == s.id)
				return true;
		}
		return false;
	}

	static void readWill(ServerPlayer player, ItemStack item, SettlementData data) {
		CompoundTag tag = item.getTag();
		if (!item.is(SettlementContent.letter) || tag == null || !tag.contains("Will"))
			return;
		Settlement s = data.byId(tag.getInt("Will"));
		if (s != null && s.mystery == TREASURE && !solved(s) && (evidence(player, s, "Inquiry") & 1) != 0)
			recordEvidence(player, s, data, "Inquiry", 2, "Торговець просив повернути борги перед поділом спадку.");
	}

	static void brokeBlock(ServerPlayer sp, BlockPos pos, Settlement s, SettlementData data) {
		if (s.mystery != WALLED || solved(s) || !pos.equals(s.mysteryPos) || s.extra.getBoolean("WallOpened"))
			return;
		s.extra.putBoolean("WallOpened", true);
		ServerLevel level = sp.serverLevel();
		level.playSound(null, pos, SoundEvents.SOUL_ESCAPE, SoundSource.AMBIENT, 1.1F, .8F);
		level.sendParticles(ParticleTypes.SOUL, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 24, .45, .5, .45, .04);
		String clue = switch (Math.floorMod(s.seed, 3)) {
			case 0 -> "У ніші лежить зотлілий одяг і записка господаря. Він просить згадати його ім’я.";
			case 1 -> "У ніші знайшовся лист із записом про старий обвал під хатою.";
			default -> "У ніші є покручена свічка й лист. На папері видно сліди свіжої сажі.";
		};
		recordEvidence(sp, s, data, "Inquiry", 1, clue);
		data.changed();
	}

	static boolean inspectGrave(ServerPlayer sp, BlockPos at, ItemStack held, Settlement s, SettlementData data) {
		if (s.mystery == UPYR)
			return Upyr.use(sp, at, held, s, data);
		if (s.mystery != UPYR || solved(s) || s.mysteryPos == null || !at.closerThan(s.mysteryPos, 3)
				|| !s.mysteryKnown.contains(sp.getUUID()))
			return false;
		if (!held.is(net.minecraft.tags.ItemTags.CANDLES)) {
			recordEvidence(sp, s, data, "Inquiry", 2, "На могилі западина. Мокра земля розсипана назовні.");
			return false;
		}
		if ((evidence(sp, s, "Inquiry") & 3) != 3) {
			sp.displayClientMessage(Component.literal("Розпитай служителя й оглянь могилу, перш ніж запалювати свічку."), true);
			return true;
		}
		if (!sp.isCreative())
			held.shrink(1);
		ServerLevel level = sp.serverLevel();
		if (level.isEmptyBlock(s.mysteryPos) && Blocks.CANDLE.defaultBlockState().canSurvive(level, s.mysteryPos))
			level.setBlockAndUpdate(s.mysteryPos, Blocks.CANDLE.defaultBlockState()
					.setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		for (Zombie z : level.getEntitiesOfClass(Zombie.class, new AABB(s.mysteryPos).inflate(s.radius + 24),
				u -> u.getTags().contains(UPYR_TAG) && u.getPersistentData().getInt("MOSettlement") == s.id))
			z.discard();
		UPYRS.remove(s.id);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.getX() + .5, at.getY() + 1.1, at.getZ() + .5, 18, .4, .3, .4, .02);
		level.playSound(null, at, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, .8F, 1F);
		finish(sp, s, data, "Ти пом’янув покійного біля розритої могили. Вночі він більше не приходив до хати.");
		return true;
	}

	static boolean canCloseInquiry(ServerPlayer player, Settlement s) {
		if (solved(s))
			return false;
		return s.mystery == TREASURE && (evidence(player, s, "Inquiry") & 3) == 3
				|| s.mystery == WALLED && s.extra.getBoolean("WallOpened");
	}

	static String closeInquiry(ServerPlayer sp, Settlement s, SettlementData data, boolean alternate) {
		if (!canCloseInquiry(sp, s))
			return "Поки що бракує свідчень.";
		String ending;
		if (s.mystery == TREASURE) {
			int amount = alternate ? 4 : 8;
			if (BoardQuests.count(sp.getInventory(), Items.GOLD_INGOT) < amount)
				return "Принеси " + amount + " золотих злитків.";
			BoardQuests.take(sp.getInventory(), Items.GOLD_INGOT, amount);
			ending = alternate ? "Половину спадку отримала родина. Сусіди досі чекають на повернення боргу."
					: "Борг торговця сплачено. Родина отримала лист і може взяти решту зі схованки.";
			if (!alternate)
				Economy.award(sp, 60);
		} else {
			ending = alternate ? "Громада запечатала нішу й залишила пустку закритою."
					: "Служитель пом’янув господаря. Тепер громада може відновити пустку.";
			if (alternate) {
				BlockPos wall = s.mysteryPos;
				if (wall == null || !sp.serverLevel().isLoaded(wall) || !sp.serverLevel().getBlockState(wall).canBeReplaced())
					return "Підхід до ніші має бути вільним, щоб муляр міг повернути кладку на місце.";
				sp.serverLevel().setBlockAndUpdate(wall, s.culture.palette().wall);
				s.extra.putBoolean("WallSealed", true);
			}
			s.questDay = -100;
		}
		String reward = s.mystery == TREASURE && !alternate ? Economy.format(60)
				: s.mystery == WALLED && !alternate ? "Відкрито доручення з відбудови пустки." : "";
		finish(sp, s, data, ending, reward);
		return ending;
	}

	/** Гравець вдарив упиря. Повертає true, якщо удар треба скасувати. */
	static boolean alliedGuards(Entity victim, @Nullable Entity source) {
		return source != null && victim.getTags().contains(GUARD_TAG) && source.getTags().contains(GUARD_TAG);
	}

	static boolean upyrHurt(Entity victim, @Nullable ServerPlayer sp) {
		if (!victim.getTags().contains(UPYR_TAG))
			return false;
		if (sp != null && sp.getMainHandItem().is(SettlementContent.aspenStake))
			return false;
		if (sp != null)
			sp.displayClientMessage(Component.literal("§4Зброя відскакує від упиря! Тут потрібен осиковий кілок."), true);
		return true;
	}

	static void upyrDied(Entity victim, @Nullable ServerPlayer sp, SettlementData data) {
		if (!victim.getTags().contains(UPYR_TAG))
			return;
		Settlement s = data.byId(victim.getPersistentData().getInt("MOSettlement"));
		UPYRS.values().remove(victim.getUUID());
		if (s == null || sp == null || solved(s))
			return;
		ServerLevel l = sp.serverLevel();
		l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, victim.getX(), victim.getY() + 1, victim.getZ(), 40, 0.4, 0.6, 0.4, 0.04);
		finish(sp, s, data, "Ти зупинив упиря осикою. Перед світанком він розсипався на попіл.");
	}

	/** Вінок біля мавчиної води вночі. */
	static boolean wreath(ServerPlayer sp, Settlement s, SettlementData data) {
		if (s.mystery != MAVKA || solved(s) || s.mysteryPos == null)
			return false;
		if (!sp.blockPosition().closerThan(s.mysteryPos, 7))
			return false;
		ServerLevel l = sp.serverLevel();
		if (!night(l)) {
			sp.displayClientMessage(Component.literal("§7Вода тиха. Мавки виходять тільки вночі."), true);
			return true;
		}
		BlockPos p = s.mysteryPos;
		l.sendParticles(ParticleTypes.GLOW, p.getX() + 0.5, p.getY() + 1.5, p.getZ() + 0.5, 60, 1, 1, 1, 0.05);
		l.sendParticles(ParticleTypes.CHERRY_LEAVES, p.getX() + 0.5, p.getY() + 2, p.getZ() + 0.5, 40, 1.2, 0.8, 1.2, 0.02);
		l.playSound(null, p, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 1.5F, 1.4F);
		sp.displayClientMessage(Component.literal("§bМавка: «Ой, який вінок... Дякую, добра душе. Візьми мій дарунок і не кривдь цих людей.»"), false);
		drop(l, sp.blockPosition(), new ItemStack(Items.HEART_OF_THE_SEA));
		drop(l, sp.blockPosition(), new ItemStack(Items.EMERALD, 8));
		sp.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20 * 600, 0));
		sp.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 1200, 0));
		solve(sp, s, data, "Спів над водою стих — мавка прийняла дарунок.");
		return true;
	}

	private static void drop(ServerLevel l, BlockPos p, ItemStack st) {
		ItemEntity e = new ItemEntity(l, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, st);
		e.setDefaultPickUpDelay();
		l.addFreshEntity(e);
	}

	static void finish(ServerPlayer sp, Settlement s, SettlementData data, String ending) {
		if (solved(s))
			return;
		int pay = switch (s.mystery) {
			case UPYR -> 85;
			case SUSPECT -> suspectVariant(s) == 0 ? 20 : 70;
			default -> 0;
		};
		Economy.award(sp, pay);
		finish(sp, s, data, ending, pay == 0 ? "" : Economy.format(pay));
	}

	static void finish(ServerPlayer sp, Settlement s, SettlementData data, String ending, String reward) {
		if (solved(s))
			return;
		s.extra.putString("Ending", ending);
		solve(sp, s, data, ending, reward);
	}

	static void solve(ServerPlayer sp, Settlement s, SettlementData data, String text) {
		solve(sp, s, data, text, "");
	}

	private static void solve(ServerPlayer sp, Settlement s, SettlementData data, String text, String reward) {
		if (solved(s))
			return;
		s.mysteryStage = SOLVED;
		s.mysteryHero = sp.getUUID();
		s.mysteryKnown.add(sp.getUUID());
		int before = s.rep(sp.getUUID());
		int after = s.trust(sp.getUUID(), s.mystery == SUSPECT && suspectVariant(s) == 0 ? 0 : 12, s.mystery.title);
		s.prosperity = Math.min(100, s.prosperity + 8);
		String result = text;
		if (!SettlementData.repTitle(before).equals(SettlementData.repTitle(after)))
			result += " Ставлення: " + SettlementData.repTitle(before) + " → " + SettlementData.repTitle(after) + ".";
		QuestPresentation.record(sp, s.name, s.mystery.title, result, reward);
		net.mcreator.mythologyolenchik.quest.Adventurer.award(sp, "mystery/" + s.mystery.name(), switch (s.mystery.name()) {
			case "UPYR" -> 120;
			case "SUSPECT", "KURGAN" -> 110;
			case "TREASURE" -> 95;
			case "WALLED" -> 100;
			case "PERELESNYK" -> 135;
			case "BLACK_CAT" -> 85;
			default -> 90;
		});
		QuestPresentation.show(sp, QuestPresentation.FINISH, s.mystery.title, reward.isEmpty() ? text : "Нагорода: " + reward);
		data.changed();
		sp.displayClientMessage(Component.literal("§d✦ " + s.mystery.title + ". §7" + result), false);
		VillageNet.syncJournal(sp);
	}

	/** Що записати в записник про таємницю. */
	/** Кроки таємниці для записника — у форматі звичайної справи: пройдені й поточний. */
	public static net.minecraft.nbt.ListTag steps(Settlement s, ServerPlayer player) {
		net.minecraft.nbt.ListTag out = new net.minecraft.nbt.ListTag();
		java.util.function.Consumer<String> add = x -> out.add(net.minecraft.nbt.StringTag.valueOf(x));
		if (s.mystery == NONE)
			return out;
		add.accept("Почув чутку " + s.kindIn() + " " + s.name + ": «" + s.mystery.rumor + "»");
		String extra = switch (s.mystery) {
			case KURGAN -> " " + moundHint(s);
			case SUSPECT -> " " + suspectDiaryHint(s) + " До могил веде прохід збоку святині.";
			case TREASURE -> " План показує, куди йти (тримай його в руці й натискай).";
			default -> "";
		};
		add.accept(s.mystery.task + extra);
		if (s.mystery == SUSPECT && !solved(s)) {
			int clues = evidence(player, s, "SusEvidence");
			if ((clues & SUSPECT_DIARY) != 0)
				add.accept("Щоденник прочитано. Лампа й сліди самі по собі нічого не доводять.");
			if ((clues & SUSPECT_SEEN) != 0) {
				var visitor = s.extra.hasUUID("Sus") ? s.resident(s.extra.getUUID("Sus")) : null;
				add.accept("Нічного відвідувача впізнано. " + (visitor == null ? "" : "Його ім’я — " + visitor.name + ". ")
						+ "У розмові обери «Розпитати про нічний візит».");
			}
			if ((clues & SUSPECT_HEARD) != 0)
				add.accept(switch (suspectVariant(s)) {
					case 0 -> "Виріши з відвідувачем, чи зберегти його таємницю, або попроси служителя вгамувати плітки.";
					case 1 -> "Попроси відвідувача повернути речі з могили або розкажи служителеві.";
					default -> "Візьми свячену воду в руку й запропонуй її відвідувачеві.";
				});
		}
		if (s.mystery == TREASURE && !solved(s)) {
			int clues = evidence(player, s, "Inquiry");
			if ((clues & 1) != 0)
				add.accept((clues & 2) == 0 ? "Заповіт знайдено. Прочитай лист." : "Заповіт прочитано. Повернися до того, хто мав карту, і виріши долю спадку.");
		}
		if (s.mystery == WALLED && s.extra.getBoolean("WallOpened") && !solved(s))
			add.accept("Нішу відкрито. Розкажи про знахідку тому, хто направив тебе до пустки.");
		if (s.mystery == BLACK_CAT)
			BlackCat.steps(s, add);
		else if (s.mystery == PERELESNYK)
			Perelesnyk.steps(s, add);
		else if (s.mystery == UPYR)
			Upyr.steps(s, player, add);
		if (s.mysteryStage == 2 && s.mystery == KURGAN)
			add.accept("Свічку запалено. Знайди поховання під кам’яною бабою.");
		if (s.mysteryStage >= SOLVED)
			add.accept(s.extra.contains("Ending") ? s.extra.getString("Ending") : "Розгадано. Село спить спокійно.");
		return out;
	}

	public static String journal(Settlement s) {
		if (s.mystery == NONE)
			return "";
		if (s.mystery == PERELESNYK && Perelesnyk.pe(s).getBoolean("Died"))
			return "Вдова згасла. Перелесник більше не прилітає.";
		if (s.mysteryStage >= SOLVED)
			return "Розгадано. " + (s.extra.contains("Ending") ? s.extra.getString("Ending") : s.mystery.rumor);
		if (s.mystery == BLACK_CAT)
			return BlackCat.journal(s);
		if (s.mystery == PERELESNYK)
			return Perelesnyk.journal(s);
		String extra = switch (s.mystery) {
			case TREASURE -> s.mysteryStage >= 1 ? " План показує, куди йти (тримай його в руці й натискай)." : "";
			case KURGAN -> " " + moundHint(s);
			case SUSPECT -> " " + suspectDiaryHint(s) + " До могил веде прохід збоку святині.";
			default -> "";
		};
		return s.mystery.task + extra;
	}
}
