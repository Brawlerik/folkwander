package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Квест знахарки (беклог #35). Люди шепочуться, що знахарка — відьма. Яка вона насправді (відьма, звичайна жінка чи
 * «середня» — знає замовляння, але з молитвою), визначається для кожної знахарки й видно лише з того, що вона робить,
 * коли вдома сама: дивитись треба крізь вікно — увійдеш до хати, і вона одразу береться до звичайних справ.
 * <p>
 * Гравець вертається до того, хто просив, і через «Обговорити завдання» каже: відьма чи ні. «Відьма» — суд на майдані:
 * ведуть, прив'язують до палі, палять. Невинна згорає (і то вже на совісті гравця); відьма виходить із вогню у справжній
 * подобі, обіцяє пригадати — і зникає під грім. Хто сам ударить відьму або пригрозить їй, коли викрив, — б'ється з нею
 * на мітлі. Викрита відьма пропонує гроші чи послугу (квест «Відьмина послуга»).
 */
public final class WitchHunt {
	private WitchHunt() {
	}

	/** Позначка гостя-відьми (MillGuestEntity): справжня подоба після вогню чи в бою. */
	static final String TAG = "OlenchikZnakh";
	static final int NONE = 0, WITCH = 1, PLAIN = 2, MIDDLE = 3;
	static final int F_ALIVE = 0, F_BURNED = 1, F_FLED = 2, F_KILLED = 3;
	static final int ASK = 250, NIGHT = 251, EXPOSE = 252, BRIBE = 253, DEAL = 254, THREAT = 255, DEAL_GIVE = 256, YES = 257, NO = 258;
	static final int EV_ASK = 1, EV_NIGHT = 2, EV_BREW = 4, EV_CHARM = 8, EV_PRAY = 16, EV_DEW_W = 32, EV_DEW_P = 64, EV_SLEEP = 128, EV_SENSE = 256, EV_CAT = 512,
			EV_HERB = 1024, EV_BRIBE = 2048, EV_DEALT = 4096, EV_GIFT = 8192;
	private static final int S_NONE = 0, S_BREW = 1, S_CHARM = 2, S_HERB = 3, S_PRAY = 4, S_DEW = 5;
	private static final int MODE_STAKE = 1, MODE_BOSS = 2;
	private static final float BOSS_HP = 80F;

	/** Коли знахарку востаннє сполохали (у хаті хтось був): до цього часу — лише звичайні справи. */
	private static final Map<UUID, Long> DISTURB = new HashMap<>();
	/** Скільки секунд гравець дивиться на те саме (гравець:справа → {секунди, коли востаннє}). */
	private static final Map<String, long[]> WATCH = new HashMap<>();
	/** Хто кого щойно питав «Обговорити завдання» — тоді з'являються кнопки «відьма / ні». */
	private static final Map<UUID, UUID> ASKED = new HashMap<>();
	/** Хто викрив відьму в розмові (гравець → знахарка). */
	private static final Map<UUID, UUID> EXPOSED = new HashMap<>();
	private static final Map<Integer, Trial> TRIALS = new HashMap<>();
	private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

	// ------------------------------------------------------------------ хто знахарка й яка вона

	@Nullable
	static Resident herbalist(Settlement s) {
		for (Resident x : s.residents)
			if (!x.dead && !x.child && x.profession == Profession.HERBALIST)
				return x;
		return null;
	}

	/** Яка знахарка насправді. Нова знахарка в селі (стара згоріла, втекла) — нова доля. */
	static int nature(Settlement s, @Nullable SettlementData data) {
		Resident r = herbalist(s);
		if (r == null)
			return NONE;
		String who = r.uuid.toString();
		if (!who.equals(s.extra.getString("ZnWho"))) {
			s.extra.putString("ZnWho", who);
			RandomSource rr = RandomSource.create(s.seed ^ r.uuid.getLeastSignificantBits() ^ 0x5A1E7L);
			int k = rr.nextInt(10);
			s.extra.putInt("ZnNat", k < 4 ? WITCH : k < 7 ? PLAIN : MIDDLE);
			s.extra.putString("ZnName", r.name);
			for (String key : new String[] {"ZnDecor", "ZnCatDone", "ZnFate", "ZnTrial"})
				s.extra.remove(key);
			if (data != null)
				data.changed();
		}
		return s.extra.getInt("ZnNat");
	}

	static boolean isHerbalist(SettlerEntity e, Settlement s) {
		if (e.profession() != Profession.HERBALIST || e.isWanderer())
			return false;
		Resident r = herbalist(s);
		return r != null && r.uuid.equals(e.getUUID());
	}

	private static CompoundTag pd(Player p) {
		CompoundTag d = p.getPersistentData();
		if (!d.contains(Player.PERSISTED_NBT_TAG))
			d.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
		CompoundTag per = d.getCompound(Player.PERSISTED_NBT_TAG);
		if (!per.contains("OlZnakh"))
			per.put("OlZnakh", new CompoundTag());
		return per.getCompound("OlZnakh");
	}

	static boolean isGiver(ServerPlayer sp, SettlerEntity e) {
		if (!Quests.isActive(sp, Quest.ZNAKHARKA))
			return false;
		CompoundTag q = pd(sp);
		return q.hasUUID("G") && q.getUUID("G").equals(e.getUUID());
	}

	private static boolean isTarget(ServerPlayer sp, SettlerEntity e) {
		CompoundTag q = pd(sp);
		return q.hasUUID("W") && q.getUUID("W").equals(e.getUUID());
	}

	private static void evidence(ServerPlayer sp, int bit) {
		CompoundTag q = pd(sp);
		q.putInt("Ev", q.getInt("Ev") | bit);
	}

	// ------------------------------------------------------------------ початок квесту

	/** Забобонний житель просить простежити за знахаркою (своєю чи з сусіднього села). null — не цей випадок. */
	@Nullable
	static String offer(ServerPlayer sp, SettlerEntity e, ServerLevel l) {
		if (Quests.isStarted(sp, Quest.ZNAKHARKA) || e.child() || e.isWanderer() || e.profession() == Profession.HERBALIST || !Omens.superstitious(e))
			return null;
		Settlement s = e.settlement();
		if (s == null || s.rep(sp.getUUID()) < 0)
			return null;
		Znakharka.Who w = Znakharka.find(l, s);
		if (w == null || !w.herbalist() || w.person().uuid.equals(e.getUUID()))
			return null;
		Settlement t = w.village();
		SettlementData data = SettlementData.get(l);
		if (nature(t, data) == NONE || t.extra.getInt("ZnFate") != F_ALIVE)
			return null;
		begin(sp, e, s, t, w.person());
		String first = w.person().name.split(" ")[0];
		String where = t == s ? "" : ", та, що в селищі " + t.name + ",";
		return "(озирається й стишує голос) Слухай-но... Знахарка " + first + where + " — кажуть, відьма. У людей корови пусті, а в неї глечики повні."
				+ " Сходи до неї, поговори. А ще краще — простеж, що вона робить, як сама вдома: крізь вікно, увечері, опівночі, удосвіта."
				+ " Тоді прийди до мене й скажеш, що думаєш.";
	}

	private static void begin(ServerPlayer sp, SettlerEntity giver, Settlement gs, Settlement t, Resident w) {
		CompoundTag q = pd(sp);
		for (String k : new String[] {"G", "W"})
			q.remove(k);
		q.putUUID("G", giver.getUUID());
		q.putString("GN", giver.personName());
		q.putInt("GS", gs.id);
		q.putInt("TS", t.id);
		q.putUUID("W", w.uuid);
		q.putString("WN", w.name);
		q.putInt("Ev", 0);
		Quests.start(sp, Quest.ZNAKHARKA);
		Building b = t.building(w.home);
		if (b != null)
			Quests.setHome(sp, Quest.ZNAKHARKA, b.door());
	}

	// ------------------------------------------------------------------ «Обговорити завдання»

	@Nullable
	static String discuss(ServerPlayer sp, SettlerEntity e) {
		if (!Quests.isActive(sp, Quest.ZNAKHARKA))
			return null;
		CompoundTag q = pd(sp);
		boolean giver = isGiver(sp, e);
		String wn = q.getString("WN").split(" ")[0];
		if (Quests.step(sp, Quest.ZNAKHARKA) >= 1)
			return giver ? "Люди вже знають. Іди на майдан — побачиш, що з нею буде." : "Кажуть, знахарку на майдан поведуть... Ой, не до добра це.";
		if (isTarget(sp, e))
			return "(знахарка дивиться довго й пильно) Ти щось хочеш у мене спитати, правда ж? То питай.";
		if (!giver) {
			boolean f = e.female();
			return Omens.superstitious(e)
					? "Знахарка " + wn + "? Я б до неї вночі не " + (f ? "пішла" : "пішов") + "... А ти подивись, чи молиться вона: відьма святих образів боїться."
					: "Знахарка " + wn + "? Та вона ж мені дитину від переполоху врятувала. Люди язиками мелють — а ти дивись сам, своїми очима.";
		}
		ASKED.put(sp.getUUID(), e.getUUID());
		String seen = seen(q.getInt("Ev"));
		return "Ну що, був у " + wn + "? Відьма вона чи ні — кажи, як є."
				+ (seen.isEmpty() ? " §8(Ти ще нічого не бачив: подивись крізь вікно, що вона робить сама — увечері, опівночі, удосвіта.)" : " §8(Що ти знаєш: " + seen + ".)");
	}

	private static String seen(int ev) {
		List<String> o = new ArrayList<>();
		if ((ev & EV_BREW) != 0)
			o.add("уночі варила щось біля печі, і з горщика йшов фіолетовий дим");
		if ((ev & EV_SENSE) != 0)
			o.add("різко обернулась до вікна, наче відчула погляд");
		if ((ev & EV_CHARM) != 0)
			o.add("уночі при свічці шептала над мискою з водою й хрестилася");
		if ((ev & EV_PRAY) != 0)
			o.add("молилася перед образами");
		if ((ev & EV_SLEEP) != 0)
			o.add("опівночі спала");
		if ((ev & EV_HERB) != 0)
			o.add("увечері перебирала трави");
		if ((ev & EV_DEW_W) != 0)
			o.add("удосвіта збирала росу й шептала про чужу межу й молоко");
		if ((ev & EV_DEW_P) != 0)
			o.add("удосвіта збирала росу з любистку");
		if ((ev & EV_CAT) != 0)
			o.add("у хаті в неї чорна кішка");
		if ((ev & EV_BRIBE) != 0)
			o.add("пропонувала тобі гроші, щоб ти мовчав");
		return String.join("; ", o);
	}

	// ------------------------------------------------------------------ кнопки розмови

	static boolean owns(int a) {
		return a >= ASK && a <= NO;
	}

	static void options(ServerPlayer sp, SettlerEntity e, ListTag opts) {
		boolean zn = Quests.isActive(sp, Quest.ZNAKHARKA), deal = Quests.isActive(sp, Quest.WITCH_DEAL);
		if (!zn && !deal)
			return;
		CompoundTag q = pd(sp);
		if (isTarget(sp, e)) {
			if (zn && Quests.step(sp, Quest.ZNAKHARKA) == 0) {
				Services.opt(opts, "Кажуть люди, що ти відьма...", ASK);
				Services.opt(opts, "А що ти робиш ночами?", NIGHT);
				int ev = q.getInt("Ev");
				if ((ev & (EV_BREW | EV_SENSE)) != 0 && (ev & EV_DEALT) == 0) {
					if (e.getUUID().equals(EXPOSED.get(sp.getUUID()))) {
						Services.opt(opts, "Скільки даси, щоб я мовчав?", BRIBE);
						Services.opt(opts, "Чим ти можеш мені помогти?", DEAL);
						Services.opt(opts, "Я тебе видам людям!", THREAT);
					} else
						Services.opt(opts, "Я бачив, що ти робиш уночі.", EXPOSE);
				}
			}
			if (deal)
				Services.opt(opts, "Ось молоко, свічка й кістка", DEAL_GIVE);
		}
		if (zn && Quests.step(sp, Quest.ZNAKHARKA) == 0 && isGiver(sp, e) && e.getUUID().equals(ASKED.get(sp.getUUID()))) {
			Services.opt(opts, "Вона відьма", YES);
			Services.opt(opts, "Ні, вона не відьма", NO);
		}
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(e.settlementId());
		if (s == null)
			return;
		if (a == YES || a == NO) {
			if (isGiver(sp, e))
				verdict(sp, e, a == YES, data);
			return;
		}
		if (!isTarget(sp, e) || !isHerbalist(e, s))
			return;
		int n = nature(s, data);
		switch (a) {
			case ASK -> {
				evidence(sp, EV_ASK);
				String t = switch (n) {
					case WITCH -> "(сміється лагідно-лагідно) Ой, людоньки скажуть! Та я ж мухи не скривджу, серденько. Ти от на мене подивись — хіба ж такі відьми бувають?";
					case MIDDLE -> "Відьма? Ні. Замовляння знаю — бабця навчила: від уроків, від переполоху, від бешихи. Але то молитва з травою, а не чари. Нечистому я не служу.";
					default -> "(аж сльози на очах) Я людей лікую, Богу молюся... А вони — відьма. Дякую хоч, що спитав, а не з вилами прийшов.";
				};
				if (n == WITCH && (pd(sp).getInt("Ev") & EV_GIFT) == 0) {
					evidence(sp, EV_GIFT);
					give(sp, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING));
					t += " На ось тобі зілля — задарма, від щирого серця.";
				}
				Dialogue.open(sp, e, t);
			}
			case NIGHT -> {
				evidence(sp, EV_NIGHT);
				Dialogue.open(sp, e, switch (n) {
					case WITCH -> "Сплю, серденько, як усі добрі люди. Що ж іще вночі робити? А вдосвіта, буває, росу збираю — для трав.";
					case MIDDLE -> "Як хтось прибіжить із переполохом — то й уночі встану: віск виливаю, воду замовляю. Опівночі воно найсильніше.";
					default -> "Сплю. Стара я вже, щоб ночами вештатись. А вдосвіта росу збираю — роса з любистку найцілющіша.";
				});
			}
			case EXPOSE -> {
				EXPOSED.put(sp.getUUID(), e.getUUID());
				l.sendParticles(ParticleTypes.WITCH, e.getX(), e.getEyeY(), e.getZ(), 8, 0.2, 0.1, 0.2, 0.01);
				l.playSound(null, e.blockPosition(), SoundEvents.WITCH_AMBIENT, SoundSource.NEUTRAL, 0.5F, 0.8F);
				Dialogue.open(sp, e, "(усмішка сповзає з лиця, очі блиснули зеленим) Бачив, кажеш... Ну то й що? Не поспішай із людьми радитись."
						+ " Я можу озолотити — або стати в пригоді. А можеш і піти собі, наче нічого й не було.");
			}
			case BRIBE -> {
				evidence(sp, EV_BRIBE | EV_DEALT);
				give(sp, new ItemStack(Items.EMERALD, 12));
				Dialogue.open(sp, e, "(відлічує смарагди з вузлика) На, рахуй. І пам'ятай: гроші мої — язик твій.");
			}
			case DEAL -> {
				evidence(sp, EV_DEALT);
				Quests.start(sp, Quest.WITCH_DEAL);
				Dialogue.open(sp, e, "Принеси мені відро молока з чужої корови, свічку — й кістку. Нікому ні слова. А я тобі віддячу так, що й не снилось.");
			}
			case THREAT -> {
				Dialogue.open(sp, e, "(регоче) Видаси? Ну то спершу зловити мене треба!");
				e.stopTalking();
				sp.closeContainer();
				reveal(l, s, data, e, MODE_BOSS, sp);
			}
			case DEAL_GIVE -> {
				if (!Quests.isActive(sp, Quest.WITCH_DEAL))
					return;
				List<String> miss = new ArrayList<>();
				if (BoardQuests.count(sp.getInventory(), Items.MILK_BUCKET) < 1)
					miss.add("молока");
				if (BoardQuests.count(sp.getInventory(), Items.CANDLE) < 1)
					miss.add("свічки");
				if (BoardQuests.count(sp.getInventory(), Items.BONE) < 1)
					miss.add("кістки");
				if (!miss.isEmpty()) {
					Dialogue.open(sp, e, "Чогось бракує: " + String.join(", ", miss) + ". Не барися — і не показуй нікому.");
					return;
				}
				BoardQuests.take(sp.getInventory(), Items.MILK_BUCKET, 1);
				BoardQuests.take(sp.getInventory(), Items.CANDLE, 1);
				BoardQuests.take(sp.getInventory(), Items.BONE, 1);
				give(sp, new ItemStack(Items.BUCKET));
				give(sp, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.LONG_STRENGTH));
				give(sp, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.LONG_NIGHT_VISION));
				give(sp, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.LONG_INVISIBILITY));
				give(sp, new ItemStack(Items.EMERALD, 8));
				Quests.complete(sp, Quest.WITCH_DEAL);
				l.sendParticles(ParticleTypes.WITCH, e.getX(), e.getY() + 1.2, e.getZ(), 14, 0.3, 0.4, 0.3, 0.02);
				Dialogue.open(sp, e, "(нюхає молоко й усміхається) Чуже — найсолодше... Тримай: сила, нічне око й невидимість. І не кажи, де взяв.");
			}
			default -> {
			}
		}
	}

	private static void give(ServerPlayer sp, ItemStack st) {
		if (!sp.getInventory().add(st))
			sp.drop(st, false);
	}

	private static void verdict(ServerPlayer sp, SettlerEntity giver, boolean yes, SettlementData data) {
		CompoundTag q = pd(sp);
		ASKED.remove(sp.getUUID());
		Settlement t = data.byId(q.getInt("TS"));
		Resident w = t == null ? null : herbalist(t);
		if (t == null || w == null || !q.hasUUID("W") || !w.uuid.equals(q.getUUID("W"))) {
			Quests.complete(sp, Quest.ZNAKHARKA);
			Dialogue.open(sp, giver, "Та її вже й нема... Бог їй суддя.");
			return;
		}
		Settlement gs = data.byId(q.getInt("GS"));
		if (yes) {
			Quests.reach(sp, Quest.ZNAKHARKA, 1);
			t.extra.putInt("ZnTrial", 1);
			t.extra.putUUID("ZnBy", sp.getUUID());
			t.extra.putUUID("ZnAcc", giver.getUUID());
			data.changed();
			Dialogue.open(sp, giver, giver.female() ? "Я так і знала! Скличу людей — іди на майдан, побачиш." : "Я так і знав! Скличу людей — іди на майдан, побачиш.");
		} else {
			if (gs != null)
				gs.addRep(sp.getUUID(), 5);
			data.changed();
			Quests.complete(sp, Quest.ZNAKHARKA);
			Dialogue.open(sp, giver, "Ну... як кажеш. Тобі видніше — ти ж ходив. Гріх на душу брати не будемо.");
		}
	}

	// ------------------------------------------------------------------ план дня

	@Nullable
	static SettlerEntity.Plan adjust(SettlerEntity e, @Nullable SettlerEntity.Plan p) {
		if (!(e.level() instanceof ServerLevel l) || e.ghost() || e.corpse() || e.settlementId() < 0)
			return p;
		Settlement s = e.settlement();
		if (s == null)
			return p;
		Trial t = TRIALS.get(s.id);
		if (t != null) {
			SettlerEntity.Plan tp = trialPlan(l, s, t, e, p);
			return tp != null ? tp : p;
		}
		if (e.child() || !isHerbalist(e, s) || e.ill() || disturbed(l, e))
			return p;
		int k = secretKind(l, nature(s, null));
		if (k == S_NONE)
			return p;
		Building b = s.building(e.homeIndex());
		if (b == null || !Village.isHouse(b.type()))
			return p;
		BlockPos in = Village.inside(b, s.culture);
		int h = Village.hour(l);
		return switch (k) {
			case S_BREW -> new SettlerEntity.Plan(in, SettlerEntity.COOK, 0.7F, h >= 23 || h <= 1 ? Items.BONE : Items.FERMENTED_SPIDER_EYE, false, false);
			case S_CHARM -> new SettlerEntity.Plan(in, SettlerEntity.COOK, 0.7F, Items.BOWL, false, false);
			case S_HERB -> new SettlerEntity.Plan(in, SettlerEntity.WORK, 0.7F, HomeContent.herbBundle, false, false);
			case S_PRAY -> new SettlerEntity.Plan(in, SettlerEntity.PRAY, 0.7F, Items.AIR, false, false);
			case S_DEW -> new SettlerEntity.Plan(dewSpot(b, s), SettlerEntity.WASH, 0.6F, Items.GLASS_BOTTLE, false, false);
			default -> p;
		};
	}

	/** Що знахарка робить у цю годину, як нікого нема. */
	private static int secretKind(ServerLevel l, int n) {
		int h = Village.hour(l);
		return switch (n) {
			case WITCH -> h >= 21 || h <= 1 ? S_BREW : h == 4 ? S_DEW : S_NONE;
			case MIDDLE -> h == 22 || h == 23 ? S_CHARM : h == 0 ? S_PRAY : S_NONE;
			case PLAIN -> h == 20 ? S_HERB : h == 21 ? S_PRAY : h == 4 ? S_DEW : S_NONE;
			default -> S_NONE;
		};
	}

	private static BlockPos dewSpot(Building b, Settlement s) {
		int z0 = b.hz() + b.d() + 2, z1 = b.pd() - 2;
		if (b.garden() && z1 > z0)
			return b.local(Math.max(1, b.pw() / 2 - 2), 1, Math.min(z1, z0 + 1));
		return Village.porch(b, s.culture);
	}

	private static boolean disturbed(ServerLevel l, SettlerEntity e) {
		Long u = DISTURB.get(e.getUUID());
		return u != null && u > l.getGameTime();
	}

	private static int[] rect(Building b) {
		BlockPos c1 = b.local(b.hx(), 1, b.hz()), c2 = b.local(b.hx() + b.w() - 1, 1, b.hz() + b.d() - 1);
		return new int[] {Math.min(c1.getX(), c2.getX()), Math.max(c1.getX(), c2.getX()), Math.min(c1.getZ(), c2.getZ()), Math.max(c1.getZ(), c2.getZ()), c1.getY()};
	}

	private static boolean inRect(int[] r, BlockPos p) {
		return p.getX() >= r[0] && p.getX() <= r[1] && p.getZ() >= r[2] && p.getZ() <= r[3] && p.getY() >= r[4] - 1 && p.getY() <= r[4] + 4;
	}

	/** Знахарка торгує вдома: у своїй хаті чи біля порога, удень. */
	static boolean atHome(SettlerEntity e) {
		if (!(e.level() instanceof ServerLevel l) || e.profession() != Profession.HERBALIST || e.isWanderer())
			return false;
		Settlement s = e.settlement();
		Building b = s == null ? null : s.building(e.homeIndex());
		int h = Village.hour(l);
		return b != null && h >= 7 && h < 20 && (inRect(rect(b), e.blockPosition()) || e.blockPosition().closerThan(b.door(), 4));
	}

	/** Додатковий крам за вдачею: відьма щедро купує молоко й продає «зілля від суперниці», середня — громичні свічки. */
	static void trades(SettlerEntity e, MerchantOffers o) {
		if (!(e.level() instanceof ServerLevel) || e.profession() != Profession.HERBALIST || e.isWanderer())
			return;
		Settlement s = e.settlement();
		if (s == null || !isHerbalist(e, s))
			return;
		switch (nature(s, null)) {
			case WITCH -> {
				o.add(new MerchantOffer(new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.EMERALD, 3), 4, 2, 0.05F));
				ItemStack p = PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), Potions.WEAKNESS);
				p.setHoverName(Component.literal("Зілля «від суперниці»"));
				o.add(new MerchantOffer(new ItemStack(Items.EMERALD, 4), p, 3, 3, 0.05F));
			}
			case MIDDLE -> {
				ItemStack c = new ItemStack(Items.CANDLE, 2);
				c.setHoverName(Component.literal("Громична свічка"));
				o.add(new MerchantOffer(new ItemStack(Items.EMERALD, 2), c, 6, 2, 0.05F));
				ItemStack w = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
				w.setHoverName(Component.literal("Замовлена вода"));
				o.add(new MerchantOffer(new ItemStack(Items.EMERALD, 1), w, 6, 1, 0.05F));
			}
			default -> {
			}
		}
	}

	// ------------------------------------------------------------------ щосекунди

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		if (sec % 10 == 4)
			cleanup(l, s, data);
		if (sec % 120 == 7)
			prune(l.getGameTime());
		Trial t = TRIALS.get(s.id);
		if (t != null) {
			stepTrial(l, s, data, t);
			return;
		}
		if (s.extra.getInt("ZnTrial") == 1 && sec % 5 == 1)
			tryStart(l, s, data, false);
		Resident r = herbalist(s);
		if (r == null)
			return;
		int n = nature(s, data);
		if (!(l.getEntity(r.uuid) instanceof SettlerEntity e) || !e.isAlive() || e.corpse())
			return;
		home(l, s, data, e, n, sec);
	}

	private static void home(ServerLevel l, Settlement s, SettlementData data, SettlerEntity e, int n, int sec) {
		Building b = s.building(e.homeIndex());
		if (b == null || !Village.isHouse(b.type()))
			return;
		long now = l.getGameTime();
		int[] r = rect(b);
		if (sec % 10 == 3) {
			decor(l, s, data, b, r, n);
			cat(l, s, data, b, n);
		}
		int k = secretKind(l, n);
		boolean secret = k != S_NONE && !disturbed(l, e) && !e.ill();
		boolean intruder = false;
		for (ServerPlayer sp : l.players())
			if (!sp.isSpectator() && (inRect(r, sp.blockPosition()) || sp.distanceToSqr(e) < 9))
				intruder = true;
		if (intruder) {
			if (secret) {
				e.replanNow();
				e.say(pick(l.random, "Ой! Хто тут?.. Налякав, аж серце закалатало.", "Хто там? А... то ти. Заходь, коли вже прийшов.", "Ох, і тихо ж ти ходиш..."));
			}
			DISTURB.put(e.getUUID(), now + 900);
			return;
		}
		observeCat(l, s, e);
		if (!secret) {
			// опівночі спить — теж свідчення
			int h = Village.hour(l);
			if ((h >= 23 || h <= 1) && (e.isSleeping() || e.getPose() == net.minecraft.world.entity.Pose.SLEEPING))
				for (ServerPlayer sp : l.players())
					if (sees(l, sp, e, 24))
						watched(l, sp, e, s, "sleep", "§7Опівночі знахарка спить, мов убита.", EV_SLEEP);
			return;
		}
		BlockPos at = k == S_DEW ? dewSpot(b, s) : Village.inside(b, s.culture);
		if (e.distanceToSqr(at.getX() + 0.5, at.getY(), at.getZ() + 0.5) > 6.5)
			return;
		Vec3 hand = e.position().add(e.getLookAngle().scale(0.45)).add(0, 1.0, 0);
		switch (k) {
			case S_BREW -> {
				l.sendParticles(ParticleTypes.WITCH, hand.x, hand.y, hand.z, 5, 0.18, 0.25, 0.18, 0.02);
				if (l.random.nextInt(3) == 0)
					l.sendParticles(ParticleTypes.ENTITY_EFFECT, hand.x, hand.y + 0.3, hand.z, 0, 0.35, 0.1, 0.45, 1);
				if (l.random.nextInt(4) == 0)
					e.say(pick(l.random, "...з трьох криниць вода, з трьох могил земля...", "...хто мене побачить — тому світу не бачить...",
							"...молоко з чужих корів — до мого глечика...", "...кістка до кістки, жила до жили...", "...вилітай, моя мара, через комин..."));
				if (l.random.nextInt(12) == 0)
					l.playSound(null, e.blockPosition(), SoundEvents.WITCH_AMBIENT, SoundSource.NEUTRAL, 0.3F, 1.1F);
				if (l.random.nextInt(5) == 0)
					l.playSound(null, e.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 0.25F, 0.7F);
			}
			case S_CHARM -> {
				l.sendParticles(ParticleTypes.ENCHANT, hand.x, hand.y + 0.4, hand.z, 10, 0.35, 0.3, 0.35, 0.6);
				if (l.random.nextInt(4) == 0)
					e.say(pick(l.random, "...вода-водиця, ти течеш з-під каменя, змий з раба Божого переполох...", "...святий Юрію, прийди на поміч...",
							"...іду я, раба Божа, на чисте поле, на синє море...", "...не я шепчу — Мати Божа шепче..."));
				if (l.random.nextInt(6) == 0)
					e.gesture(SettlerEntity.G_CROSS);
			}
			case S_HERB -> {
				if (l.random.nextInt(6) == 0)
					e.say(pick(l.random, "...звіробій — від ста хвороб, ромашка — від гарячки...", "...м'ята — до сну, полин — від нечисті...",
							"...оцю на горище, оцю — в пучок..."));
			}
			case S_PRAY -> {
				if (l.random.nextInt(5) == 0)
					e.say(pick(l.random, "Отче наш, іже єси на небесі...", "Господи, прости, як що не так...", "Пресвята Богородице, помилуй..."));
				if (l.random.nextInt(5) == 0)
					e.gesture(SettlerEntity.G_CROSS);
			}
			case S_DEW -> {
				l.sendParticles(ParticleTypes.FALLING_WATER, e.getX(), e.getY() + 0.4, e.getZ(), 3, 0.3, 0.1, 0.3, 0);
				if (l.random.nextInt(4) == 0)
					e.say(n == WITCH ? pick(l.random, "...роса з чужої межі — молоко в мій глечик...", "...як роса сходить, так і молоко з чужих дійок...")
							: pick(l.random, "...роса з любистку — від уроків, від пристріту...", "...росиця-водиця, на м'яту, на чебрець..."));
			}
			default -> {
			}
		}
		for (ServerPlayer sp : l.players()) {
			if (!sees(l, sp, e, 24))
				continue;
			switch (k) {
				case S_BREW -> {
					int c = watched(l, sp, e, s, "brew", "§7Крізь шибку: знахарка схилилась над горщиком біля печі, шепоче — і з горщика здіймається фіолетовий дим...", EV_BREW);
					if (c >= 5 && l.random.nextInt(3) == 0) {
						// відчула погляд: обертається просто до вікна — і вдає, що лягає спати
						e.lookAtFor(sp, 80);
						e.replanNow();
						DISTURB.put(e.getUUID(), now + 600);
						sp.displayClientMessage(Component.literal("§7Знахарка різко обернулась до вікна — просто на тебе... Наче відчула погляд."), true);
						if (Quests.isActive(sp, Quest.ZNAKHARKA) && isTarget(sp, e))
							evidence(sp, EV_SENSE);
						return;
					}
				}
				case S_CHARM -> watched(l, sp, e, s, "charm", "§7Крізь шибку: при свічці знахарка шепоче над мискою з водою... і хреститься.", EV_CHARM);
				case S_HERB -> watched(l, sp, e, s, "herb", "§7Крізь шибку: знахарка перебирає пучки трав і щось бурмоче собі під ніс.", EV_HERB);
				case S_PRAY -> watched(l, sp, e, s, "pray", "§7Крізь шибку: знахарка молиться перед образами.", EV_PRAY);
				case S_DEW -> watched(l, sp, e, s, "dew", n == WITCH ? "§7Удосвіта знахарка ходить городом із пляшечкою — збирає росу й шепоче: «...з чужої межі — у мій глечик...»"
						: "§7Удосвіта знахарка збирає росу з любистку в пляшечку й тихенько наспівує.", n == WITCH ? EV_DEW_W : EV_DEW_P);
				default -> {
				}
			}
		}
	}

	/** Гравець дивиться ще секунду. На третій — бачить, що робиться (і запам'ятовує, якщо стежить). Повертає секунди. */
	private static int watched(ServerLevel l, ServerPlayer sp, SettlerEntity e, Settlement s, String what, String text, int bit) {
		long now = l.getGameTime();
		String key = sp.getUUID() + ":" + what;
		long[] w = WATCH.computeIfAbsent(key, x -> new long[] {0, now});
		if (now - w[1] > 60)
			w[0] = 0;
		w[0]++;
		w[1] = now;
		if (w[0] == 3) {
			sp.displayClientMessage(Component.literal(text), true);
			if (Quests.isActive(sp, Quest.ZNAKHARKA) && isTarget(sp, e))
				evidence(sp, bit);
		}
		return (int) w[0];
	}

	/** Бачить і дивиться на неї: зблизька чи крізь шибку, ззовні хати. */
	private static boolean sees(ServerLevel l, ServerPlayer sp, LivingEntity e, double r) {
		if (sp.isSpectator() || sp.distanceToSqr(e) > r * r)
			return false;
		Vec3 look = sp.getViewVector(1F), d = e.getEyePosition().subtract(sp.getEyePosition());
		if (d.lengthSqr() < 1e-4 || look.dot(d.normalize()) < 0.93)
			return false;
		return visible(l, sp, e.getEyePosition()) || visible(l, sp, e.position().add(0, e.getBbHeight() * 0.5, 0));
	}

	private static boolean visible(ServerLevel l, ServerPlayer sp, Vec3 target) {
		BlockHitResult h = l.clip(new ClipContext(sp.getEyePosition(), target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
		if (h.getType() == HitResult.Type.MISS)
			return true;
		if (!glass(l.getBlockState(h.getBlockPos())))
			return false;
		// за шибкою — чи далі вільно
		Vec3 past = h.getLocation().add(target.subtract(h.getLocation()).normalize().scale(0.6));
		return l.clip(new ClipContext(past, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getType() == HitResult.Type.MISS;
	}

	private static boolean glass(BlockState st) {
		return st.getBlock() instanceof AbstractGlassBlock || st.getBlock() instanceof IronBarsBlock && !st.is(Blocks.IRON_BARS);
	}

	// ------------------------------------------------------------------ обстановка: свічки, кішка

	private static void decor(ServerLevel l, Settlement s, SettlementData data, Building b, int[] r, int n) {
		if (s.extra.getBoolean("ZnDecor") || l.getNearestPlayer(b.door().getX() + 0.5, b.door().getY(), b.door().getZ() + 0.5, 24, false) != null)
			return;
		BlockState st = switch (n) {
			case WITCH -> Blocks.BLACK_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true);
			case MIDDLE -> Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true);
			default -> Blocks.POTTED_FERN.defaultBlockState();
		};
		BlockPos in = Village.inside(b, s.culture);
		// на меблях (стіл, скриня, лава) біля стіни — щоб не заважало ходити
		BlockPos best = null;
		for (int x = r[0] + 1; x < r[1] && best == null; x++)
			for (int z = r[2] + 1; z < r[3] && best == null; z++) {
				BlockPos c = new BlockPos(x, r[4] + 1, z), below = c.below();
				if (!l.isLoaded(c) || !l.getBlockState(c).isAir() || !l.getBlockState(c.above()).isAir() || below.closerThan(in, 1.5))
					continue;
				BlockState bs = l.getBlockState(below);
				if (bs.isAir() || !bs.isFaceSturdy(l, below, Direction.UP) || bs.is(Blocks.FURNACE) || bs.getBlock() instanceof CampfireBlock)
					continue;
				boolean wall = false;
				for (Direction d : Direction.Plane.HORIZONTAL)
					if (!l.getBlockState(c.relative(d)).isAir())
						wall = true;
				if (wall)
					best = c;
			}
		if (best == null)
			return;
		l.setBlock(best, st, 3);
		s.extra.putBoolean("ZnDecor", true);
		data.changed();
	}

	private static void cat(ServerLevel l, Settlement s, SettlementData data, Building b, int n) {
		if (s.extra.getBoolean("ZnCatDone"))
			return;
		int bits = Long.hashCode(s.seed);
		boolean black = n == WITCH || n == MIDDLE && (bits & 1) == 0;
		boolean want = black || n == PLAIN && (bits & 2) == 0;
		if (!want) {
			s.extra.putBoolean("ZnCatDone", true);
			return;
		}
		BlockPos in = Village.inside(b, s.culture);
		if (l.getNearestPlayer(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 24, false) != null || !l.isLoaded(in))
			return;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos p = in.relative(d);
			if (!l.getBlockState(p).isAir() || l.getBlockState(p.below()).isAir())
				continue;
			Cat c = EntityType.CAT.create(l);
			if (c == null)
				return;
			c.setVariant(BuiltInRegistries.CAT_VARIANT.getOrThrow(black ? CatVariant.ALL_BLACK : CatVariant.RED));
			c.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, l.random.nextFloat() * 360, 0);
			if (!l.noCollision(c))
				continue;
			c.setTame(true);
			c.setOrderedToSit(true);
			c.setInSittingPose(true);
			c.setPersistenceRequired();
			c.getPersistentData().putBoolean("OlenchikZnCat", black);
			l.addFreshEntity(c);
			s.extra.putUUID("ZnCat", c.getUUID());
			s.extra.putBoolean("ZnCatDone", true);
			data.changed();
			return;
		}
	}

	private static void observeCat(ServerLevel l, Settlement s, SettlerEntity herb) {
		if (!s.extra.hasUUID("ZnCat") || !(l.getEntity(s.extra.getUUID("ZnCat")) instanceof Cat c) || !c.getPersistentData().getBoolean("OlenchikZnCat"))
			return;
		for (ServerPlayer sp : l.players())
			if (sees(l, sp, c, 14))
				watched(l, sp, herb, s, "cat", "§7У знахарчиній хаті — чорна кішка. Дивиться на тебе, не кліпаючи.", EV_CAT);
	}

	// ------------------------------------------------------------------ плітки

	static void gossip(SettlerEntity e, Settlement s, List<String> lines, RandomSource r) {
		if (e.child())
			return;
		String nm = s.extra.getString("ZnName").split(" ")[0];
		switch (s.extra.getInt("ZnFate")) {
			case F_BURNED -> {
				lines.add("Спалили ми знахарку " + nm + "... а вона не відьма була. Бог нам того не простить.");
				return;
			}
			case F_FLED -> {
				lines.add("Знахарка наша відьмою виявилась! Вийшла з вогню цілісінька — і давай грім кликати. Свят-свят...");
				return;
			}
			case F_KILLED -> {
				lines.add("Кажуть, відьму-знахарку в бою подолали. Слава Богу, тепер корови доїтимуться.");
				return;
			}
			default -> {
			}
		}
		if (isHerbalist(e, s) || herbalist(s) == null)
			return;
		int n = nature(s, null);
		if (Omens.superstitious(e))
			lines.add(pick(r, "Ой, не ходи до знахарки вночі. Кажуть, вона з нечистим знається...", "Бачили, як знахарка вдосвіта росу збирає... Відьми так молоко крадуть!"));
		switch (n) {
			case WITCH -> lines.add(pick(r, "Чи помітив хто, що знахарка " + nm + " в церкві ніколи не хреститься? Чудно мені те.",
					"У сусідки корова пусті дійки — а вчора знахарка повз її хлів проходила..."));
			case MIDDLE -> lines.add(pick(r, "Знахарка мені переполох воском виливала — як рукою зняло. Та яка ж вона відьма?",
					"Знахарка замовляння знає, що правда, то правда. Але ж усе з молитвою!"));
			default -> lines.add(pick(r, "Знахарка " + nm + " щонеділі свічку в церкві ставить. Брешуть люди.",
					"Знахарка вдосвіта росу збирає — люди й шепчуться. А роса з трав — найцілющіша."));
		}
	}

	// ------------------------------------------------------------------ удар по знахарці

	/** Гравець ударив знахарку. Відьма скидає людську подобу й б'ється (true — удар не пройшов по людині). */
	static boolean struck(SettlerEntity e, ServerPlayer sp) {
		if (!(e.level() instanceof ServerLevel l) || e.corpse() || e.ghost())
			return false;
		Settlement s = e.settlement();
		if (s == null || !isHerbalist(e, s))
			return false;
		SettlementData data = SettlementData.get(l);
		if (nature(s, data) != WITCH)
			return false;
		Trial t = TRIALS.get(s.id);
		if (t != null)
			TRIALS.remove(s.id);
		reveal(l, s, data, e, MODE_BOSS, sp);
		return true;
	}

	// ------------------------------------------------------------------ справжня подоба

	private static void reveal(ServerLevel l, Settlement s, SettlementData data, SettlerEntity e, int mode, @Nullable ServerPlayer by) {
		MillGuestEntity g = new MillGuestEntity(SettlementContent.millGuest, l);
		g.setKind(MillGuestEntity.WITCH);
		g.moveTo(e.getX(), e.getY(), e.getZ(), e.getYRot(), 0);
		g.setYBodyRot(e.getYRot());
		g.setYHeadRot(e.getYRot());
		CompoundTag t = g.getPersistentData();
		t.putBoolean(TAG, true);
		t.putInt("ZnSet", s.id);
		t.putInt("ZnMode", mode);
		t.putString("ZnName", e.personName());
		t.putLong("ZnAt", l.getGameTime());
		if (by != null)
			t.putUUID("ZnBy", by.getUUID());
		g.setPersistenceRequired();
		g.setAct(MillGuestEntity.LAUGH);
		if (mode == MODE_BOSS) {
			var hp = g.getAttribute(Attributes.MAX_HEALTH);
			if (hp != null)
				hp.setBaseValue(BOSS_HP);
			g.setHealth(BOSS_HP);
		}
		l.addFreshEntity(g);
		l.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 30, 0.35, 0.6, 0.35, 0.03);
		l.sendParticles(ParticleTypes.WITCH, e.getX(), e.getY() + 1, e.getZ(), 40, 0.4, 0.7, 0.4, 0.05);
		l.playSound(null, e.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1.4F, 0.8F);
		l.playSound(null, e.blockPosition(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.HOSTILE, 0.8F, 0.7F);
		Resident r = s.resident(e.getUUID());
		if (r != null) {
			r.dead = true;
			r.buried = true;
			r.diedDay = -1;
		}
		data.changed();
		for (SettlerEntity o : l.getEntitiesOfClass(SettlerEntity.class, e.getBoundingBox().inflate(24), x -> x != e && !x.ghost() && !x.corpse())) {
			o.scare(mode == MODE_BOSS ? 1200 : 600);
			if (l.random.nextInt(3) == 0)
				o.say(pick(l.random, "Свят-свят-свят!", "Відьма! Правду казали — відьма!", "Рятуйте, люди!", "Господи, помилуй!"));
		}
		e.discard();
	}

	private static void storm(ServerLevel l, Vec3 at) {
		l.setWeatherParameters(0, 6000 + l.random.nextInt(3000), true, true);
		LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
		if (b != null) {
			b.setVisualOnly(true);
			b.moveTo(at.x, at.y, at.z);
			l.addFreshEntity(b);
		}
	}

	private static void shout(ServerLevel l, Vec3 at, String text) {
		for (ServerPlayer sp : l.players())
			if (sp.distanceToSqr(at) < 48 * 48)
				sp.displayClientMessage(Component.literal(text), false);
	}

	/** Тік гостя-відьми з MillGuestEntity. */
	static void guestTick(MillGuestEntity g, ServerLevel l) {
		CompoundTag t = g.getPersistentData();
		long age = l.getGameTime() - t.getLong("ZnAt");
		String name = t.getString("ZnName");
		if (t.getInt("ZnMode") == MODE_STAKE) {
			if (age % 6 == 0)
				l.sendParticles(ParticleTypes.WITCH, g.getX(), g.getY() + 1.2, g.getZ(), 3, 0.3, 0.5, 0.3, 0.02);
			if (age == 30)
				shout(l, g.position(), "§5Відьма " + name + "§f: «Ха-ха-ха! Мене вогонь не бере!.. Я це ще пригадаю! Усім вам пригадаю!»");
			if (age == 34)
				l.playSound(null, g.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1.5F, 0.7F);
			if (age >= 90) {
				storm(l, g.position().add(3, 0, 2));
				g.poof();
			}
			return;
		}
		bossTick(g, l, t, age, name);
	}

	// ------------------------------------------------------------------ бій з відьмою

	private static final int B_INTRO = 0, B_CIRCLE = 1, B_SWOOP = 2, B_HEX = 3;

	private static void bossTick(MillGuestEntity g, ServerLevel l, CompoundTag t, long age, String name) {
		ServerBossEvent bar = BARS.computeIfAbsent(g.getUUID(), u -> {
			ServerBossEvent b = new ServerBossEvent(Component.literal("Відьма " + name), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
			b.setDarkenScreen(true);
			return b;
		});
		bar.setProgress(Mth.clamp(g.getHealth() / g.getMaxHealth(), 0F, 1F));
		for (ServerPlayer sp : l.players()) {
			boolean near = sp.distanceToSqr(g) < 56 * 56;
			if (near && !bar.getPlayers().contains(sp))
				bar.addPlayer(sp);
			else if (!near && bar.getPlayers().contains(sp))
				bar.removePlayer(sp);
		}
		ServerPlayer tgt = null;
		double best = 48 * 48;
		for (ServerPlayer sp : l.players())
			if (!sp.isSpectator() && sp.isAlive() && sp.distanceToSqr(g) < best) {
				best = sp.distanceToSqr(g);
				tgt = sp;
			}
		int ph = t.getInt("ZbPh");
		int bt = t.getInt("ZbT") + 1;
		t.putInt("ZbT", bt);
		if (ph == B_INTRO) {
			// стоїть і регоче — тоді хапає мітлу й злітає
			if (bt == 2)
				shout(l, g.position(), "§5Відьма " + name + "§f: «Ну, начувайся!..»");
			if (bt == 32) {
				g.setKind(MillGuestEntity.BROOM);
				l.sendParticles(ParticleTypes.LARGE_SMOKE, g.getX(), g.getY() + 0.8, g.getZ(), 16, 0.4, 0.4, 0.4, 0.02);
				l.playSound(null, g.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1F, 0.8F);
				g.glideSpeed(0.22F);
				g.route(List.of(g.position().add(0, 4, 0)), MillGuestEntity.FLY, null, true);
			}
			if (bt > 50 && g.arrived())
				phase(t, B_CIRCLE);
			return;
		}
		if (tgt == null) {
			int lost = t.getInt("ZbLost") + 1;
			t.putInt("ZbLost", lost);
			if (lost > 200)
				flee(g, l, name);
			return;
		}
		t.putInt("ZbLost", 0);
		if (!t.getBoolean("ZbStorm") && g.getHealth() < g.getMaxHealth() / 2) {
			t.putBoolean("ZbStorm", true);
			shout(l, g.position(), "§5Відьма " + name + "§f: «Громе, прийди! Блискавко, бий!»");
			storm(l, g.position());
		}
		switch (ph) {
			case B_CIRCLE -> {
				if (bt % 20 == 1) {
					float a = t.getFloat("ZbA") + 0.95F;
					t.putFloat("ZbA", a);
					List<Vec3> pts = new ArrayList<>();
					for (int i = 1; i <= 3; i++)
						pts.add(air(l, tgt.position().add(Math.cos(a + i * 0.32) * 7.5, 0, Math.sin(a + i * 0.32) * 7.5), tgt.getY() + 4.2));
					g.glideSpeed(0.32F);
					g.route(pts, MillGuestEntity.FLY, null, true);
				}
				if (bt % 34 == 17 && g.hasLineOfSight(tgt)) {
					Potion[] pots = {Potions.HARMING, Potions.POISON, Potions.SLOWNESS, Potions.WEAKNESS, Potions.HARMING};
					throwAt(g, tgt, pots[l.random.nextInt(pots.length)]);
				}
				if (t.getBoolean("ZbStorm") && bt % 90 == 45) {
					Vec3 p = tgt.position().add(l.random.nextInt(7) - 3, 0, l.random.nextInt(7) - 3);
					storm(l, p);
					if (tgt.distanceToSqr(p) < 6.5)
						tgt.hurt(l.damageSources().lightningBolt(), 4F);
				}
				if (bt > 130)
					phase(t, t.getInt("ZbNext") % 2 == 0 ? B_SWOOP : B_HEX);
			}
			case B_SWOOP -> {
				if (bt == 1) {
					Vec3 me = g.position(), at = tgt.position().add(0, 0.9, 0);
					Vec3 dir = at.subtract(me).multiply(1, 0, 1);
					dir = dir.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : dir.normalize();
					g.glideSpeed(0.62F);
					g.route(List.of(at, air(l, at.add(dir.scale(7)), at.y + 4)), MillGuestEntity.FLY, null, true);
					l.playSound(null, g.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 1.2F, 1.3F);
					t.putBoolean("ZbHit", false);
				}
				if (!t.getBoolean("ZbHit") && g.distanceToSqr(tgt) < 2.6) {
					t.putBoolean("ZbHit", true);
					tgt.hurt(l.damageSources().mobAttack(g), 6F);
					Vec3 k = tgt.position().subtract(g.position()).multiply(1, 0, 1);
					if (k.lengthSqr() > 1e-3)
						tgt.knockback(1.1, -k.x, -k.z);
				}
				if (g.arrived() || bt > 70)
					next(t, B_CIRCLE);
			}
			case B_HEX -> {
				if (bt == 1) {
					Vec3 off = tgt.position().subtract(g.position()).multiply(1, 0, 1);
					off = off.lengthSqr() < 1e-3 ? new Vec3(4, 0, 0) : off.normalize().scale(-4.5);
					Vec3 p = tgt.position().add(off);
					int gy = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
					g.glideSpeed(0.4F);
					g.route(List.of(new Vec3(p.x, gy + 1.4, p.z)), MillGuestEntity.LAUGH, tgt.position(), true);
					t.putFloat("ZbDmg", 0);
				}
				if (g.arrived()) {
					if (t.getInt("ZbCast") == 0) {
						t.putInt("ZbCast", bt);
						l.playSound(null, g.blockPosition(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1F, 0.8F);
						shout(l, g.position(), "§5Відьма§f: «...чур-чура, на тебе мара...»");
					}
					float a = bt * 0.35F;
					l.sendParticles(ParticleTypes.WITCH, g.getX() + Math.cos(a) * 1.2, g.getY() + 1.1, g.getZ() + Math.sin(a) * 1.2, 2, 0.05, 0.1, 0.05, 0);
					if (t.getFloat("ZbDmg") >= 5F) {
						l.playSound(null, g.blockPosition(), SoundEvents.WITCH_HURT, SoundSource.HOSTILE, 1.3F, 1.4F);
						tgt.displayClientMessage(Component.literal("§5Відьма скрикнула — чари урвались!"), true);
						t.putInt("ZbCast", 0);
						next(t, B_CIRCLE);
						return;
					}
					if (bt - t.getInt("ZbCast") >= 60) {
						if (tgt.distanceToSqr(g) < 18 * 18 && g.hasLineOfSight(tgt)) {
							tgt.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
							tgt.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0));
							l.playSound(null, tgt.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 0.6F, 1.4F);
						}
						for (int i = 0; i < 3; i++) {
							Bat b = EntityType.BAT.create(l);
							if (b != null) {
								b.moveTo(g.getX() + l.random.nextGaussian() * 0.6, g.getY() + 1.2, g.getZ() + l.random.nextGaussian() * 0.6, 0, 0);
								l.addFreshEntity(b);
							}
						}
						t.putInt("ZbCast", 0);
						next(t, B_CIRCLE);
					}
				} else if (bt > 80) {
					t.putInt("ZbCast", 0);
					next(t, B_CIRCLE);
				}
			}
			default -> phase(t, B_CIRCLE);
		}
	}

	private static void phase(CompoundTag t, int ph) {
		t.putInt("ZbPh", ph);
		t.putInt("ZbT", 0);
	}

	private static void next(CompoundTag t, int ph) {
		t.putInt("ZbNext", t.getInt("ZbNext") + 1);
		phase(t, ph);
	}

	/** Точка в повітрі: не нижче за висоту y і на два з половиною блоки над дахами. */
	private static Vec3 air(ServerLevel l, Vec3 p, double y) {
		int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(p.x), Mth.floor(p.z));
		return new Vec3(p.x, Math.max(y, top + 2.5), p.z);
	}

	private static void throwAt(MillGuestEntity g, LivingEntity t, Potion pot) {
		Vec3 tv = t.getDeltaMovement();
		double dx = t.getX() + tv.x - g.getX(), dy = t.getEyeY() - 1.1 - g.getY(), dz = t.getZ() + tv.z - g.getZ();
		double d = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
		g.setYRot(yaw);
		g.setYHeadRot(yaw);
		ThrownPotion tp = new ThrownPotion(g.level(), g);
		tp.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), pot));
		tp.setXRot(tp.getXRot() + 20F);
		tp.shoot(dx, dy + d * 0.2, dz, 0.75F, 6F);
		g.level().addFreshEntity(tp);
		g.level().playSound(null, g.blockPosition(), SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1F, 0.8F + g.getRandom().nextFloat() * 0.4F);
	}

	private static void flee(MillGuestEntity g, ServerLevel l, String name) {
		shout(l, g.position(), "§5Відьма " + name + "§f: «Втекла я від тебе! Але ще пригадаю...»");
		storm(l, g.position());
		fate(l, g.getPersistentData().getInt("ZnSet"), F_FLED, null);
		dropBar(g);
		g.poof();
	}

	private static void dropBar(Entity g) {
		ServerBossEvent b = BARS.remove(g.getUUID());
		if (b != null)
			b.removeAllPlayers();
	}

	/** Чи бере відьму удар (у вступі — ні; у чаклуванні рахуємо, щоб урвати чари). */
	static boolean bossHurt(MillGuestEntity g, DamageSource src, float amount) {
		CompoundTag t = g.getPersistentData();
		if (t.getInt("ZnMode") != MODE_BOSS || t.getInt("ZbPh") == B_INTRO)
			return false;
		if (t.getInt("ZbPh") == B_HEX)
			t.putFloat("ZbDmg", t.getFloat("ZbDmg") + amount);
		if (g.level() instanceof ServerLevel l)
			l.sendParticles(ParticleTypes.WITCH, g.getX(), g.getY() + 1, g.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
		return true;
	}

	static boolean isBoss(MillGuestEntity g) {
		return g.getPersistentData().getBoolean(TAG) && g.getPersistentData().getInt("ZnMode") == MODE_BOSS;
	}

	/** Відьму здолано: падає з мітли, чорний дим, крик; лишаються смарагди й зілля. */
	static void bossDied(MillGuestEntity g, DamageSource src) {
		if (!(g.level() instanceof ServerLevel l))
			return;
		g.land();
		dropBar(g);
		CompoundTag t = g.getPersistentData();
		shout(l, g.position(), "§5Відьма " + t.getString("ZnName") + "§f: «А-а-а... Прокляті!..»");
		l.sendParticles(ParticleTypes.LARGE_SMOKE, g.getX(), g.getY() + 1, g.getZ(), 40, 0.5, 0.8, 0.5, 0.04);
		l.playSound(null, g.blockPosition(), SoundEvents.WITCH_DEATH, SoundSource.HOSTILE, 1.5F, 0.8F);
		drop(l, g.position(), new ItemStack(Items.EMERALD, 8 + l.random.nextInt(5)));
		drop(l, g.position(), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRONG_HEALING));
		drop(l, g.position(), new ItemStack(Items.PHANTOM_MEMBRANE, 2));
		ServerPlayer hero = src.getEntity() instanceof ServerPlayer sp ? sp : null;
		fate(l, t.getInt("ZnSet"), F_KILLED, hero);
	}

	private static void drop(ServerLevel l, Vec3 at, ItemStack st) {
		ItemEntity ie = new ItemEntity(l, at.x, at.y + 0.5, at.z, st);
		ie.setDefaultPickUpDelay();
		l.addFreshEntity(ie);
	}

	// ------------------------------------------------------------------ чим скінчилось

	private static void fate(ServerLevel l, int sid, int fate, @Nullable ServerPlayer hero) {
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(sid);
		if (s == null)
			return;
		s.extra.putInt("ZnFate", fate);
		s.extra.remove("ZnTrial");
		UUID by = s.extra.hasUUID("ZnBy") ? s.extra.getUUID("ZnBy") : null;
		if (fate == F_BURNED && by != null)
			s.addRep(by, -25);
		if (fate == F_FLED && by != null)
			s.addRep(by, 10);
		if (fate == F_KILLED && hero != null)
			s.addRep(hero.getUUID(), 20);
		data.changed();
		for (ServerPlayer sp : l.players()) {
			CompoundTag q = pd(sp);
			if (Quests.isActive(sp, Quest.WITCH_DEAL) && q.getInt("TS") == sid) {
				Quests.complete(sp, Quest.WITCH_DEAL);
				sp.displayClientMessage(Component.literal("§7[Відьмина послуга] Віддавати нікому — відьми вже нема."), false);
			}
			if (!Quests.isActive(sp, Quest.ZNAKHARKA) || q.getInt("TS") != sid)
				continue;
			String msg = switch (fate) {
				case F_BURNED -> "§7Вона згоріла — значить, не відьма. Невинна душа тепер на твоїй совісті.";
				case F_FLED -> "§7Вона справді була відьмою. Вогонь її не взяв — і тепер вона десь там, у грозі.";
				default -> "§7Відьму здолано. Люди віддячать.";
			};
			sp.displayClientMessage(Component.literal("§6[" + Quest.ZNAKHARKA.title + "] " + msg), false);
			if (fate == F_FLED && sp.getUUID().equals(by) || fate == F_KILLED && sp == hero)
				give(sp, new ItemStack(Items.EMERALD, 8));
			Quests.complete(sp, Quest.ZNAKHARKA);
		}
	}

	// ------------------------------------------------------------------ суд на майдані

	private static final class Trial {
		UUID herb;
		int nature;
		int phase;
		long phaseAt, start;
		BlockPos herbAt, post, stand;
		Direction dir;
		final List<BlockPos> blocks = new ArrayList<>();
		final List<BlockState> states = new ArrayList<>();
		int built, lit;
		final List<BlockPos> ring = new ArrayList<>();
		final Map<UUID, Integer> slot = new HashMap<>();
		final List<UUID> catchers = new ArrayList<>();
		UUID builder, igniter, accuser;
		boolean bribed;
	}

	/** Почати суд: є знахарка, люди не сплять, на майдані знайшлося місце для палі, поруч гравець. */
	static String tryStart(ServerLevel l, Settlement s, SettlementData data, boolean force) {
		if (TRIALS.containsKey(s.id))
			return "Суд уже йде.";
		int h = Village.hour(l);
		if (!force && (h < 7 || h >= 20))
			return "Уночі суду не буде.";
		Resident r = herbalist(s);
		if (r == null || !(l.getEntity(r.uuid) instanceof SettlerEntity herb) || !herb.isAlive() || herb.corpse())
			return "Знахарки поблизу нема.";
		boolean player = false;
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(s.square(), 56))
				player = true;
		if (!player && !force)
			return "Ніхто не дивиться.";
		Trial t = new Trial();
		if (!site(l, s, t))
			return "На майдані нема місця для палі.";
		t.herb = herb.getUUID();
		t.nature = nature(s, data);
		t.start = t.phaseAt = l.getGameTime();
		t.herbAt = herb.blockPosition();
		UUID by = s.extra.hasUUID("ZnBy") ? s.extra.getUUID("ZnBy") : null;
		t.bribed = by != null && l.getPlayerByUUID(by) instanceof ServerPlayer bp && (pd(bp).getInt("Ev") & EV_BRIBE) != 0;
		List<SettlerEntity> people = new ArrayList<>();
		for (SettlerEntity e : VillageEvents.settlers(l, s))
			if (e != herb && !e.child() && !e.isWanderer() && !e.isPassenger() && !e.isSleeping() && e.getPose() != net.minecraft.world.entity.Pose.SLEEPING)
				people.add(e);
		people.sort((a, b) -> Double.compare(a.distanceToSqr(herb), b.distanceToSqr(herb)));
		for (SettlerEntity e : people)
			if (!e.female() && t.catchers.size() < 2)
				t.catchers.add(e.getUUID());
		for (SettlerEntity e : people)
			if (t.catchers.size() < 2 && !t.catchers.contains(e.getUUID()))
				t.catchers.add(e.getUUID());
		if (t.catchers.isEmpty())
			return "Нема кому вести.";
		UUID acc = s.extra.hasUUID("ZnAcc") ? s.extra.getUUID("ZnAcc") : null;
		for (SettlerEntity e : people) {
			if (t.catchers.contains(e.getUUID()))
				continue;
			if (t.builder == null && !e.female())
				t.builder = e.getUUID();
			if (acc != null && acc.equals(e.getUUID()))
				t.accuser = e.getUUID();
		}
		if (t.accuser == null)
			for (SettlerEntity e : people)
				if (!t.catchers.contains(e.getUUID()) && !e.getUUID().equals(t.builder) && (e.elder() || Omens.superstitious(e))) {
					t.accuser = e.getUUID();
					break;
				}
		if (t.builder == null)
			t.builder = t.catchers.get(0);
		if (t.accuser == null)
			t.accuser = t.builder;
		t.igniter = t.accuser.equals(t.catchers.get(0)) ? t.builder : t.accuser;
		herb.setInvulnerable(true);
		TRIALS.put(s.id, t);
		s.extra.put("ZnStake", posList(t.blocks));
		data.changed();
		for (SettlerEntity e : people)
			e.replanNow();
		herb.replanNow();
		shout(l, Vec3.atCenterOf(s.square()), "§6У селищі " + s.name + " гомін: люди йдуть по знахарку!");
		return "Суд почався.";
	}

	private static ListTag posList(List<BlockPos> ps) {
		ListTag o = new ListTag();
		for (BlockPos p : ps) {
			CompoundTag c = new CompoundTag();
			c.putLong("P", p.asLong());
			o.add(c);
		}
		return o;
	}

	/** Місце для палі на майдані: паля, перед нею — де стоятиме, по боках — хмиз (багаття), спереду — люди. */
	private static boolean site(ServerLevel l, Settlement s, Trial t) {
		BlockPos c = s.square();
		List<int[]> offs = new ArrayList<>();
		for (int dx = -7; dx <= 7; dx++)
			for (int dz = -7; dz <= 7; dz++)
				if (dx * dx + dz * dz >= 4 && dx * dx + dz * dz <= 49)
					offs.add(new int[] {dx, dz});
		offs.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
		for (int[] o : offs) {
			BlockPos p0 = c.offset(o[0], 0, o[1]);
			if (!l.isLoaded(p0))
				continue;
			BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p0);
			if (Math.abs(p.getY() - c.getY()) > 2)
				continue;
			int bi = s.buildingAt(p);
			if (bi >= 0 && s.building(bi).type() != BuildingType.SQUARE)
				continue;
			// обличчям до середини майдану
			Direction dir = Direction.getNearest(c.getX() - p.getX(), 0, c.getZ() - p.getZ());
			if (dir.getAxis().isVertical())
				dir = Direction.NORTH;
			BlockPos q = p.relative(dir);
			Direction cw = dir.getClockWise();
			BlockPos[] fires = {q.relative(cw), q.relative(cw.getOpposite()), p.relative(cw), p.relative(cw.getOpposite())};
			List<BlockPos> need = new ArrayList<>(List.of(p, p.above(), p.above(2), q, q.above()));
			for (BlockPos f : fires)
				need.add(f);
			boolean ok = true;
			for (BlockPos n : need)
				if (!free(l, n) || n.getY() == p.getY() && !l.getBlockState(n.below()).isFaceSturdy(l, n.below(), Direction.UP))
					ok = false;
			if (!ok)
				continue;
			// попереду має бути вільно — люди стануть півколом
			for (int k = 1; k <= 4 && ok; k++)
				if (!free(l, q.relative(dir, k)) || !free(l, q.relative(dir, k).above()))
					ok = false;
			if (!ok)
				continue;
			t.post = p;
			t.stand = q;
			t.dir = dir;
			BlockState log = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
			BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false);
			for (int i = 0; i < 3; i++) {
				t.blocks.add(p.above(i));
				t.states.add(log);
			}
			for (BlockPos f : fires) {
				t.blocks.add(f);
				t.states.add(fire);
			}
			double base = Math.atan2(dir.getStepZ(), dir.getStepX());
			for (int i = 0; i < 16; i++) {
				double a = base + (i / 15.0 - 0.5) * Math.PI * 1.1;
				double rad = 4.5 + (i % 2) * 1.6;
				BlockPos rp = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
						new BlockPos(Mth.floor(q.getX() + 0.5 + Math.cos(a) * rad), q.getY(), Mth.floor(q.getZ() + 0.5 + Math.sin(a) * rad)));
				int rb = s.buildingAt(rp);
				if (Math.abs(rp.getY() - q.getY()) <= 2 && free(l, rp) && free(l, rp.above()) && (rb < 0 || s.building(rb).type() == BuildingType.SQUARE))
					t.ring.add(rp);
			}
			if (t.ring.size() < 4)
				t.ring.add(q.relative(dir, 4));
			return true;
		}
		return false;
	}

	private static boolean free(ServerLevel l, BlockPos p) {
		BlockState st = l.getBlockState(p);
		return (st.isAir() || st.canBeReplaced()) && l.getFluidState(p).isEmpty();
	}

	@Nullable
	private static SettlerEntity.Plan trialPlan(ServerLevel l, Settlement s, Trial t, SettlerEntity e, @Nullable SettlerEntity.Plan p) {
		UUID u = e.getUUID();
		SettlerEntity herb = l.getEntity(t.herb) instanceof SettlerEntity h ? h : null;
		if (u.equals(t.herb)) {
			return switch (t.phase) {
				case 0 -> new SettlerEntity.Plan(t.herbAt, SettlerEntity.FEAR, 0.5F, Items.AIR, false, false);
				case 1 -> new SettlerEntity.Plan(t.stand, SettlerEntity.FEAR, 0.5F, Items.AIR, false, false);
				default -> new SettlerEntity.Plan(t.stand, t.nature == PLAIN && t.phase >= 3 && t.phase <= 4 ? SettlerEntity.PRAY : SettlerEntity.FEAR, 0.5F, Items.AIR, false, false);
			};
		}
		if (e.child() || e.isWanderer() || e.settlementId() != s.id || p != null && p.sleep() || t.phase >= 7)
			return null;
		int ci = t.catchers.indexOf(u);
		Direction side = t.dir.getClockWise();
		if (ci >= 0 && t.phase <= 2) {
			if (t.phase == 0)
				return new SettlerEntity.Plan(herb != null ? herb.blockPosition() : t.herbAt, SettlerEntity.IDLE, 1.05F, Items.AIR, false, false);
			if (t.phase == 1 && herb != null)
				return new SettlerEntity.Plan(herb.blockPosition().relative(ci == 0 ? side : side.getOpposite()), SettlerEntity.IDLE, 0.6F, Items.AIR, false, false);
			return new SettlerEntity.Plan(t.stand.relative(t.dir).relative(ci == 0 ? side : side.getOpposite()), SettlerEntity.GIVE, 0.6F, Items.LEAD, false, false);
		}
		if (u.equals(t.builder) && t.phase <= 1 && t.built < t.blocks.size())
			return new SettlerEntity.Plan(t.post.relative(t.dir.getOpposite()), SettlerEntity.BUILD, 0.95F, Items.STRIPPED_DARK_OAK_LOG, false, false);
		if (u.equals(t.igniter) && t.phase == 4)
			return new SettlerEntity.Plan(t.stand.relative(t.dir, 2), SettlerEntity.GIVE, 0.7F, Items.TORCH, false, false);
		Integer k = t.slot.get(u);
		if (k == null) {
			k = t.slot.size() % t.ring.size();
			t.slot.put(u, k);
		}
		int act = t.phase == 6 ? SettlerEntity.PRAY : t.phase == 5 ? SettlerEntity.FEAR : SettlerEntity.TALK;
		return new SettlerEntity.Plan(t.ring.get(k), act, 0.95F, Items.AIR, false, false);
	}

	private static void setPhase(ServerLevel l, Settlement s, Trial t, int ph) {
		t.phase = ph;
		t.phaseAt = l.getGameTime();
		for (SettlerEntity e : VillageEvents.settlers(l, s))
			e.replanNow();
	}

	@Nullable
	private static SettlerEntity ent(ServerLevel l, @Nullable UUID u) {
		return u != null && l.getEntity(u) instanceof SettlerEntity e && e.isAlive() && !e.corpse() ? e : null;
	}

	private static void stepTrial(ServerLevel l, Settlement s, SettlementData data, Trial t) {
		long now = l.getGameTime();
		int el = (int) ((now - t.phaseAt) / 20);
		SettlerEntity herb = ent(l, t.herb);
		if (herb == null && t.phase < 5) {
			abort(l, s, data, t);
			return;
		}
		Vec3 sc = Vec3.atBottomCenterOf(t.stand);
		if (herb != null && el % 2 == 0)
			for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new AABB(t.stand).inflate(24, 6, 24), x -> x != herb && !x.ghost() && !x.corpse()))
				e.lookAtFor(herb, 50);
		if (t.phase >= 2 && t.phase <= 6 && herb != null) {
			float yaw = t.dir.toYRot();
			herb.setYRot(yaw);
			herb.setYBodyRot(yaw);
			herb.setYHeadRot(yaw);
		}
		switch (t.phase) {
			case 0 -> {
				build(l, t, now);
				if (el == 2)
					herb.say(switch (t.nature) {
						case WITCH -> "Ой, а що це ви, сусідоньки, з вилами? Чи свято яке?";
						case MIDDLE -> "Люди добрі, що вам треба? Я ж вам дітей від переполоху виливала...";
						default -> "Що вам треба? Господи, що ж це діється?..";
					});
				if (el % 4 == 1)
					crowd(l, s, t, "Відьма! Ловіть відьму!", "Тягніть її на майдан!", "Через неї корови пусті!", "Хапайте, поки не обернулась!");
				boolean caught = false;
				for (UUID cu : t.catchers) {
					SettlerEntity c = ent(l, cu);
					if (c != null && c.distanceToSqr(herb) < 5)
						caught = true;
				}
				if (el >= 3 && caught || el > 60) {
					herb.say(pick(l.random, "Пустіть! Пустіть мене!", "Та що ж ви робите, людоньки!"));
					l.playSound(null, herb.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.NEUTRAL, 1F, 0.8F);
					setPhase(l, s, t, 1);
				}
			}
			case 1 -> {
				build(l, t, now);
				if (el % 5 == 2)
					herb.say(switch (t.nature) {
						case WITCH -> pick(l.random, "Пожалієте! Ой, пожалієте!", "Пустіть, кажу вам!");
						case MIDDLE -> pick(l.random, "Я ж тільки шептала від переполоху... Хіба то гріх?", "Згадайте, хто вам дітей лікував!");
						default -> pick(l.random, "Бог мені свідок — я не відьма!", "Люди добрі, схаменіться!");
					});
				if (herb.distanceToSqr(sc) < 2.2 && t.built >= t.blocks.size())
					setPhase(l, s, t, 2);
				else if (el > 150)
					abort(l, s, data, t);
			}
			case 2 -> {
				if (el == 0 || el == 2)
					l.playSound(null, t.stand, SoundEvents.LEASH_KNOT_PLACE, SoundSource.NEUTRAL, 1F, 0.8F + el * 0.1F);
				if (el == 1)
					herb.say("Пустіть... руки болять...");
				if (el >= 4)
					setPhase(l, s, t, 3);
			}
			case 3 -> {
				SettlerEntity acc = ent(l, t.accuser);
				switch (el) {
					case 0 -> {
						if (acc != null)
							acc.speak("Люди! Ця жінка — відьма: корів видоює, дітей зурочує, дощі відганяє!");
					}
					case 5 -> herb.speak(switch (t.nature) {
						case WITCH -> t.bribed ? "(регоче) Ну й палiть! А той, хто мої гроші взяв, — нехай теж подивиться!" : "(регоче) Палiть, палiть... Побачите, що буде!";
						case MIDDLE -> "Я замовляння знаю, то правда. Але з молитвою, з Божим словом! Не чарівниця я...";
						default -> "Бог мені свідок! Отче наш, іже єси на небесі... Не відьма я!";
					});
					case 10 -> crowd(l, s, t, "Палити її!", "А може, й не відьма?.. Ой, не знаю...", "Відьма, відьма! Усі знають!");
					case 14 -> {
						if (acc != null)
							acc.speak("Палiть!");
					}
					default -> {
					}
				}
				if (el >= 16)
					setPhase(l, s, t, 4);
			}
			case 4 -> {
				SettlerEntity ig = ent(l, t.igniter);
				boolean near = ig == null || ig.distanceToSqr(Vec3.atCenterOf(t.stand.relative(t.dir, 2))) < 7;
				if (near || el > 25) {
					for (int i = 3 + t.lit; i < t.blocks.size(); i++) {
						BlockPos f = t.blocks.get(i);
						BlockState st = l.getBlockState(f);
						if (st.getBlock() instanceof CampfireBlock)
							l.setBlock(f, st.setValue(CampfireBlock.LIT, true), 3);
						l.playSound(null, f, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 0.9F);
						l.playSound(null, f, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 0.8F);
						if (ig != null)
							ig.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
						t.lit++;
						break;
					}
					if (3 + t.lit >= t.blocks.size())
						setPhase(l, s, t, 5);
				}
			}
			case 5 -> {
				for (int i = 3; i < t.blocks.size(); i++) {
					BlockPos f = t.blocks.get(i);
					l.sendParticles(ParticleTypes.FLAME, f.getX() + 0.5, f.getY() + 0.6, f.getZ() + 0.5, 6, 0.25, 0.3, 0.25, 0.02);
				}
				l.sendParticles(ParticleTypes.LARGE_SMOKE, sc.x, sc.y + 1.5, sc.z, 6, 0.4, 0.6, 0.4, 0.02);
				if (t.nature == WITCH) {
					if (el == 1)
						herb.speak("Ха-ха-ха!..");
					if (el >= 4) {
						reveal(l, s, data, herb, MODE_STAKE, null);
						setPhase(l, s, t, 7);
					}
				} else {
					herb.setRemainingFireTicks(200);
					if (el == 1)
						herb.speak(t.nature == MIDDLE ? "Матінко Божа, рятуй!.." : "Господи, прости їм, бо не відають, що творять!..");
					if (el == 5)
						herb.speak("Ма-а-мо!..");
					if (el >= 8) {
						herb.setInvulnerable(false);
						herb.hurt(l.damageSources().onFire(), 1000F);
						herb.clearFire();
						setPhase(l, s, t, 6);
					}
				}
			}
			case 6 -> {
				SettlerEntity acc = ent(l, t.accuser);
				if (el == 2)
					crowd(l, s, t, "Згоріла... Згоріла! Значить — не відьма була...", "Ой, людоньки, що ж ми наробили...");
				if (el == 5 && acc != null)
					acc.speak("Господи... Невинну душу загубили...");
				if (el == 8)
					crowd(l, s, t, "Царство їй небесне...", "Прости нам, Господи...");
				if (el >= 14) {
					extinguish(l, t);
					finish(l, s, data, F_BURNED);
				}
			}
			case 7 -> {
				if (el == 3)
					crowd(l, s, t, "Свят-свят-свят!", "Правду казали — відьма!", "Рятуйтеся, люди!");
				if (el >= 8) {
					extinguish(l, t);
					finish(l, s, data, F_FLED);
				}
			}
			default -> {
			}
		}
	}

	/** Будівничий ставить палю й хмиз — по блоку на дві секунди, коли стоїть поруч. Ніхто не дивиться довго — доставляє решту. */
	private static void build(ServerLevel l, Trial t, long now) {
		if (t.built >= t.blocks.size())
			return;
		SettlerEntity b = ent(l, t.builder);
		boolean near = b != null && b.distanceToSqr(Vec3.atCenterOf(t.post)) < 9;
		boolean late = now - t.start > 20 * 80 && l.getNearestPlayer(t.post.getX() + 0.5, t.post.getY(), t.post.getZ() + 0.5, 20, false) == null;
		if (near && (now / 20) % 2 == 0 || late) {
			BlockPos p = t.blocks.get(t.built);
			l.setBlock(p, t.states.get(t.built), 3);
			l.playSound(null, p, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1F, 0.9F);
			if (b != null)
				b.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			t.built++;
		}
	}

	private static void crowd(ServerLevel l, Settlement s, Trial t, String... lines) {
		List<SettlerEntity> near = l.getEntitiesOfClass(SettlerEntity.class, new AABB(t.stand).inflate(18, 6, 18),
				x -> x.settlementId() == s.id && !x.getUUID().equals(t.herb) && !x.child() && !x.ghost() && !x.corpse());
		for (int i = 0; i < Math.min(2, near.size()); i++)
			near.get(l.random.nextInt(near.size())).say(lines[l.random.nextInt(lines.length)]);
	}

	private static void extinguish(ServerLevel l, Trial t) {
		for (int i = 3; i < t.blocks.size(); i++) {
			BlockPos f = t.blocks.get(i);
			BlockState st = l.getBlockState(f);
			if (st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT)) {
				l.setBlock(f, st.setValue(CampfireBlock.LIT, false), 3);
				l.playSound(null, f, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1F);
			}
		}
	}

	private static void finish(ServerLevel l, Settlement s, SettlementData data, int fate) {
		TRIALS.remove(s.id);
		fate(l, s.id, fate, null);
		for (SettlerEntity e : VillageEvents.settlers(l, s)) {
			if (fate == F_FLED)
				e.scare(500);
			e.replanNow();
		}
	}

	private static void abort(ServerLevel l, Settlement s, SettlementData data, Trial t) {
		TRIALS.remove(s.id);
		SettlerEntity herb = ent(l, t.herb);
		if (herb != null)
			herb.setInvulnerable(false);
		extinguish(l, t);
		for (SettlerEntity e : VillageEvents.settlers(l, s))
			e.replanNow();
		data.changed();
	}

	/** Палю й хмиз прибирають, коли ніхто не дивиться. */
	private static void cleanup(ServerLevel l, Settlement s, SettlementData data) {
		if (!s.extra.contains("ZnStake") || TRIALS.containsKey(s.id))
			return;
		ListTag ls = s.extra.getList("ZnStake", 10);
		if (ls.isEmpty()) {
			s.extra.remove("ZnStake");
			return;
		}
		BlockPos first = BlockPos.of(ls.getCompound(0).getLong("P"));
		if (!l.isLoaded(first) || l.getNearestPlayer(first.getX() + 0.5, first.getY(), first.getZ() + 0.5, 32, false) != null)
			return;
		for (int i = 0; i < ls.size(); i++) {
			BlockPos p = BlockPos.of(ls.getCompound(i).getLong("P"));
			BlockState st = l.getBlockState(p);
			if (st.is(Blocks.STRIPPED_DARK_OAK_LOG) || st.getBlock() instanceof CampfireBlock)
				l.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
		}
		s.extra.remove("ZnStake");
		data.changed();
	}

	// ------------------------------------------------------------------ для перевірки

	static String debug(ServerPlayer sp, @Nullable Settlement s, String what) {
		if (s == null)
			return "Нема села поблизу.";
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Resident r = herbalist(s);
		if (r == null)
			return "У селищі " + s.name + " нема знахарки.";
		int n = nature(s, data);
		switch (what) {
			case "vidma", "zvychaina", "serednia" -> {
				s.extra.putInt("ZnNat", what.equals("vidma") ? WITCH : what.equals("zvychaina") ? PLAIN : MIDDLE);
				s.extra.remove("ZnFate");
				s.extra.remove("ZnTrial");
				s.extra.remove("ZnDecor");
				s.extra.remove("ZnCatDone");
				data.changed();
				SettlerEntity giver = null;
				for (SettlerEntity e : VillageEvents.settlers(l, s))
					if (!e.child() && !e.getUUID().equals(r.uuid) && (giver == null || e.distanceToSqr(sp) < giver.distanceToSqr(sp)))
						giver = e;
				if (giver != null) {
					Quests.reset(sp, Quest.ZNAKHARKA);
					Quests.reset(sp, Quest.WITCH_DEAL);
					begin(sp, giver, s, s, r);
				}
				return "Знахарка " + r.name + " тепер: " + what + (giver != null ? "; квест від " + giver.personName() : "");
			}
			case "sud" -> {
				s.extra.putInt("ZnTrial", 1);
				s.extra.putUUID("ZnBy", sp.getUUID());
				return tryStart(l, s, data, true);
			}
			case "bij" -> {
				if (!(l.getEntity(r.uuid) instanceof SettlerEntity e))
					return "Знахарка не завантажена.";
				reveal(l, s, data, e, MODE_BOSS, sp);
				return "Бій!";
			}
			default -> {
				return "Знахарка " + r.name + ": " + (n == WITCH ? "відьма" : n == MIDDLE ? "середня" : "звичайна") + ", доля " + s.extra.getInt("ZnFate")
						+ (TRIALS.containsKey(s.id) ? ", суд — фаза " + TRIALS.get(s.id).phase : "");
			}
		}
	}

	private static String pick(RandomSource r, String... v) {
		return v[r.nextInt(v.length)];
	}

	private static void prune(long now) {
		for (Iterator<long[]> it = WATCH.values().iterator(); it.hasNext();)
			if (now - it.next()[1] > 2400)
				it.remove();
	}
}
