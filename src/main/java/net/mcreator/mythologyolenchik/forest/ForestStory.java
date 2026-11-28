package net.mcreator.mythologyolenchik.forest;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.tags.BiomeTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.client.model.LisovykModel;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Сюжет лісів: квест «Господар лісів», дозвіл і благословення, розмови з усіма, хто живе в лісі,
 * і великі події головного лісу (II): завмирання, повернуті голови звірів, вигнання, припинення бою,
 * розгніваний Господар, зібрання лісовиків.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForestStory {
	private static final String TAG = "mythology_olenchik_forest";

	private ForestStory() {
	}

	// ================================================================ дані гравця

	static CompoundTag data(Player p) {
		CompoundTag d = p.getPersistentData();
		if (!d.contains(Player.PERSISTED_NBT_TAG))
			d.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
		CompoundTag per = d.getCompound(Player.PERSISTED_NBT_TAG);
		if (!per.contains(TAG))
			per.put(TAG, new CompoundTag());
		return per.getCompound(TAG);
	}

	static long now(Player p) {
		return p.level().getGameTime();
	}

	public static boolean angry(Player p) {
		return data(p).getLong("AngryUntil") > now(p);
	}

	public static boolean banished(Player p) {
		return data(p).getLong("BanUntil") > now(p);
	}

	public static boolean hasToken(Player p) {
		return ForestItems.masterToken != null && p.getInventory().contains(new ItemStack(ForestItems.masterToken));
	}

	public static int questStep(Player p) {
		if (Quests.isDone(p, Quest.FOREST_MASTER))
			return 99;
		return Quests.isActive(p, Quest.FOREST_MASTER) ? Quests.step(p, Quest.FOREST_MASTER) : -1;
	}

	/** Дозвіл пройти крізь браму до серця (III): знак Господаря під час квесту або домовленість після нього. */
	public static boolean permitted(Player p) {
		if (p instanceof ServerPlayer server && ForestDuel.pass(server)) return true;
		if (banished(p) || angry(p))
			return false;
		int s = questStep(p);
		return s == 99 || s >= 3 && hasToken(p);
	}

	/** Благословення Царя лісів (II.38): безпечний прохід. */
	public static boolean blessed(Player p) {
		return data(p).getBoolean("Blessed") && !angry(p) && !banished(p);
	}

	/** Лісове село майстрів знаходить лише той, кого послав сторож. */
	public static boolean villageOpen(Player p) {
		return questStep(p) >= 1 || p.isCreative() || p instanceof ServerPlayer server
				&& (ForestDuel.terms(server) == 2 || ForestDuel.terms(server) == 3);
	}

	public static boolean metMaster(Player p) {
		return data(p).getBoolean("Met");
	}

	/** Цвіт папороті: чари лісу не діють на зір. */
	public static boolean clearSight(Player p) {
		return data(p).getLong("ClearUntil") > now(p);
	}

	// ================================================================ розмови: каркас

	public record Opt(String text, Runnable act) {
	}

	private record Session(int entity, ServerLevel level, long until, List<Opt> opts) {
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	static boolean speakingWith(ServerPlayer player, LisovykEntity actor) {
		Session s = SESSIONS.get(player.getUUID());
		return s != null && s.entity() == actor.getId() && s.level() == player.serverLevel()
				&& s.until() >= now(player) && player.distanceTo(actor) < 5.5;
	}

	public static void show(ServerPlayer p, @Nullable net.minecraft.world.entity.Entity e, String speaker, String text, List<Opt> opts) {
		int id = e == null ? -1 : e.getId();
		SESSIONS.put(p.getUUID(), new Session(id, p.serverLevel(), now(p) + 6000, opts));
		String[] labels = new String[opts.size()];
		for (int i = 0; i < labels.length; i++)
			labels[i] = opts.get(i).text();
		ForestTalk.open(p, id, speaker, text, labels);
	}

	public static Opt bye(String text) {
		return new Opt(text, () -> {
		});
	}

	public static void answer(ServerPlayer p, int entity, int idx) {
		Session s = SESSIONS.remove(p.getUUID());
		if (s == null || s.entity() != entity || s.level() != p.serverLevel() || s.until() < now(p) || idx < 0 || idx >= s.opts().size())
			return;
		if (entity >= 0) {
			Entity en = p.level().getEntity(entity);
			if (en == null || !en.isAlive() || en.distanceTo(p) > 14)
				return;
		}
		s.opts().get(idx).act().run();
	}

	static String dir(Vec3 from, double tx, double tz) {
		double a = Math.atan2(tz - from.z, tx - from.x);
		String[] n = {"на схід", "на південний схід", "на південь", "на південний захід", "на захід", "на північний захід", "на північ", "на північний схід"};
		return n[Math.floorMod((int) Math.round(a / (Math.PI / 4)), 8)];
	}

	static ForestMemory.Mem mem(ServerPlayer p, LisovykEntity e) {
		HiddenForests.Forest f = Deception.forestAt(p.level(), e.blockPosition());
		long key = f != null ? f.key : e.forestKey;
		return ForestMemory.get(p.server).of(p.getUUID(), key);
	}

	static void favor(ServerPlayer p, LisovykEntity e, float d) {
		HiddenForests.Forest f = Deception.forestAt(p.level(), e.blockPosition());
		long key = f != null ? f.key : e.forestKey;
		if (d >= 0)
			ForestMemory.get(p.server).favor(p.getUUID(), key, d);
		else
			ForestMemory.get(p.server).hostility(p.getUUID(), key, -d);
	}

	static void give(Player p, ItemStack st) {
		if (st.isEmpty())
			return;
		if (!p.getInventory().add(st))
			p.drop(st, false);
	}

	static boolean isGiftFood(ItemStack st) {
		return !st.isEmpty() && (st.isEdible() || st.is(Items.HONEY_BOTTLE) || st.is(Items.EGG) || st.is(Items.WHEAT) || st.is(ForestItems.wildHoney));
	}

	static boolean armed(Player p) {
		Item i = p.getMainHandItem().getItem();
		return i instanceof SwordItem || i instanceof AxeItem || i instanceof BowItem || i instanceof CrossbowItem || p.getArmorValue() >= 10;
	}

	static BlockPos exitFor(ServerLevel level, HiddenForests.Forest f, Vec3 from) {
		double a = Math.atan2(from.z - f.cz, from.x - f.cx);
		int[] e = f.at(a, 1.06);
		return Deception.surface(level, e[0], e[1]).above();
	}

	@Nullable
	static BlockPos placePos(ServerLevel level, HiddenForests.Forest f, int type) {
		int[] pl = f.trails().place(type);
		return pl == null ? null : Deception.surface(level, pl[0], pl[1]).above();
	}

	static BlockPos generatedSurface(ServerLevel level, int x, int z) {
		int y = level.getChunkSource().getGenerator().getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
				level, level.getChunkSource().randomState());
		return new BlockPos(x, y - 1, z);
	}

	// ================================================================ розмова: хто говорить

	public static boolean talk(ServerPlayer p, LisovykEntity e, ItemStack hand) {
		e.getNavigation().stop();
		e.getLookControl().setLookAt(p, 60, 60);
		if (ForestResidents.talkMossChild(p, e)) return true;
		if (ForestLocalStories.talk(p, e, hand)) return true;
		switch (e.role()) {
			case LisovykEntity.R_GATHER -> {
				if (!ForestCouncil.member(e)) return false;
				ForestCouncil.talk(p, e);
			}
			case LisovykEntity.R_FORESTER -> forester(p, e);
			case LisovykEntity.R_GUARD -> guard(p, e);
			case LisovykEntity.R_MASTER -> master(p, e);
			case LisovykEntity.R_CRAFTER -> {
				if (!villageOpen(p)) {
					p.displayClientMessage(Component.translatable("forest.mythology_olenchik.crafter.closed"), true);
					return true;
				}
				crafter(p, e, hand);
			}
			case LisovykEntity.R_MOKHOVYK -> mokhovyk(p, e, hand);
			case LisovykEntity.R_TRAVELER -> traveler(p, e);
			case LisovykEntity.R_HOST, LisovykEntity.R_REST, LisovykEntity.R_HELPER -> lisovyk(p, e, hand);
			case LisovykEntity.R_LOST -> lost(p, e);
			case LisovykEntity.R_POACHER -> poacher(p, e);
			case LisovykEntity.R_PUNISHED -> punished(p, e);
			case LisovykEntity.R_CHUMAK -> chumak(p, e);
			case LisovykEntity.R_BLOCK -> {
				if (e.variant != 5) return false;
				checkpoint(p, e, hand);
			}
			case LisovykEntity.R_FOLLOW -> e.say(p, "Іду, іду за тобою. Тільки не губися з очей!");
			default -> {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- лісничий

	private static void forester(ServerPlayer p, LisovykEntity e) {
		int s = questStep(p);
		List<Opt> o = new ArrayList<>();
		String text;
		if (s < 0) {
			text = "Здоров будь, мандрівцю. Я тут лісникую вже сорок літ.|Та останніми роками ліси стали недобрі: стежки водять колами, у хащах хтось регоче, звір дичавіє. Кажуть, десь є Пуща, де живе Господар усіх лісів. Чому ліси озлобилися — знає лише він.";
			o.add(new Opt("Я знайду Господаря лісів", () -> {
				Quests.start(p, Quest.FOREST_MASTER);
				give(p, new ItemStack(ForestItems.forestMap));
				e.say(p, "Візьми мою берестяну карту. Вона жива: показує справжні стежки й блідне на хибних. Поза лісом підкаже, куди йти. Хай ліс тебе береже.");
			}));
		} else if (s == 99) {
			text = "Кажуть, ліси вгамувалися, а лісовики знов пускають грибників. То твоя робота? Дякую тобі, друже лісу.";
		} else {
			text = switch (s) {
				case 0 -> "Пуща Господаря далеко, за звичайними лісами. Іди туди, куди показує карта. А в самій Пущі шукай сторожа — найстарішого з лісовиків, він стоїть на межі внутрішніх володінь.";
				case 1 -> "Село майстрів? Чув я про нього від діда. Кажуть, його не знайде той, кого ліс не послав. Тепер тебе послали — дивись на карту.";
				case 2 -> "Лісовий дар дає лише той лісовик, що вже вважає тебе другом. Неси йому їжу на пеньок, не рубай дерев, рятуй звірів — і він сам заговорить.";
				case 3 -> "Зі знаком Господаря брама відчиниться. Тільки не звертай зі справжньої стежки.";
				default -> "Ти вже бачив серце Пущі? Говори з Господарем, не барись.";
			};
			o.add(new Opt("Я загубив карту", () -> {
				if (!p.getInventory().contains(new ItemStack(ForestItems.forestMap))) {
					give(p, new ItemStack(ForestItems.forestMap));
					e.say(p, "Тримай іншу. Бережи її — береста не росте на кожній березі.");
				} else
					e.say(p, "Та ось же вона, в тебе в торбі!");
			}));
		}
		o.add(new Opt("Розкажи про лісовиків", () -> show(p, e, e.speakerName(),
				"Лісовик — господар лісу. Тіні не відкидає, очі світяться зеленим. Може бути вищим за дуб, а може — нижчим за траву.|Не свисти в лісі й не рубай без потреби. Лиши на пеньку хліб чи мед — і він подобрішає. Заблукав — не біжи: вернись, звідки прийшов, поки стежка ще є.|А як побачиш діда без тіні — не йди туди, куди він показує.",
				List.of(bye("Дякую за науку")))));
		o.add(bye("Бувай"));
		show(p, e, e.speakerName(), text, o);
	}

	// ---------------------------------------------------------------- сторож (II.28, II.29, II.32)

	private static void guard(ServerPlayer p, LisovykEntity e) {
		ForestMemory.Mem m = mem(p, e);
		List<Opt> o = new ArrayList<>();
		int terms = ForestDuel.terms(p);
		if (terms == 2 || terms == 3)
			o.add(bye(terms == 2 ? "Пам’ятаю про безпечний прохід" : "Шануватиму наш мир"));
		if (banished(p)) {
			show(p, e, "Сторож", "Ти підняв руку на варту. Геть із Пущі — і не вертайся, доки ліс не забуде.", List.of(bye("Іду")));
			return;
		}
		if (angry(p)) {
			show(p, e, "Сторож", "Господар гнівається на тебе. Ти зламав слово. Чекай, доки він охолоне, — і принеси йому дар.",
					List.of(new Opt("Хай сам відповість за свій гнів", () -> ForestDuel.ask(p, e, false)), bye("Зрозумів")));
			return;
		}
		if (permitted(p)) {
			o.add(bye("Дякую, діду"));
			String welcome = switch (terms) {
				case 2 -> "Ти виборов право пройти. Своїх вартових я стримаю, а за диких лісовиків не поручусь.";
				case 3 -> "Умови миру знає вся варта. Іди, ми тримаємо слово.";
				default -> hasToken(p) && questStep(p) != 99 ? "Знак Господаря... Іди, брама тебе пропустить." : "Господар чекає на тебе, друже лісу. Іди.";
			};
			show(p, e, "Сторож", welcome, o);
			return;
		}
		boolean again = m.has(ForestMemory.GUARD_WARNED);
		m.flags |= ForestMemory.GUARD_WARNED;
		String text = again ? "Я вже казав: далі дороги нема для непроханих. Чого вернувся?" : "Стій. Далі — внутрішні володіння Господаря. Непрошеним туди дороги нема.|Кажи, чого шукаєш?";
		if (questStep(p) >= 1 && questStep(p) < 3) {
			show(p, e, "Сторож", "Без знаку Господаря не пущу. Знак вирізьблює старий різьбяр із лісового села, що сховане в цій Пущі.",
					List.of(new Opt("Я викликаю Господаря на поєдинок", () -> ForestDuel.ask(p, e, false)), bye("Піду до села")));
			return;
		}
		o.add(new Opt("Хочу знати, чому ліси стали ворожими", () -> {
			m.flags |= ForestMemory.ANSWERED;
			favor(p, e, 6);
			if (questStep(p) < 0) {
				Quests.start(p, Quest.FOREST_MASTER);
				give(p, new ItemStack(ForestItems.forestMap));
			}
			Quests.reach(p, Quest.FOREST_MASTER, 1);
			show(p, e, "Сторож",
					"Добра причина. Давно ніхто не питав про це.|Та без знаку Господаря ти не пройдеш. Знак вирізьблює старий майстер із лісового села, що сховане в цій Пущі, між кільцями стежок. Тепер ліс покаже тобі дорогу до нього.",
					List.of(bye("Дякую, діду")));
		}));
		o.add(new Opt("Прийшов по скарби", () -> {
			favor(p, e, -6);
			e.say(p, "Скарби? Тут лише коріння й кістки жадібних. Вертай.");
		}));
		o.add(new Opt("Полювати на звіра", () -> {
			favor(p, e, -12);
			Deception.play(p.serverLevel(), e.position().add(0, 2, 0), ForestContent.growl, 1.5F, 0.6F);
			e.say(p, "На звіра Господаря? Іди геть, поки вовки не почули.");
		}));
		o.add(new Opt("Я просто заблукав", () -> {
			HiddenForests.Forest f = Deception.forestAt(p.level(), e.blockPosition());
			if (f == null)
				return;
			e.say(p, "Тоді йди за моїм провідником. Він виведе до узлісся.");
			LisovykEntity g = Apparitions.spawnNear(p.serverLevel(), e.position(), 3, LisovykEntity.R_GUIDE, LisovykModel.LOOK_GUARD, p);
			if (g != null)
				g.dest = exitFor(p.serverLevel(), f, p.position());
		}));
		o.add(new Opt("Я викликаю Господаря на поєдинок", () -> ForestDuel.ask(p, e, false)));
		show(p, e, "Сторож", text, o);
	}

	// ---------------------------------------------------------------- Господар (II.34, II.36, II.37, II.38, II.39)

	private static String deeds(ServerPlayer p) {
		int logs = 0, kills = 0, gifts = 0, forests = 0;
		boolean animals = false, peasants = false, favorDone = false, defeated = false, attacked = false;
		for (ForestMemory.Mem m : ForestMemory.get(p.server).all(p.getUUID()).values()) {
			forests++;
			logs += m.logs;
			kills += m.kills;
			gifts += m.gifts;
			animals |= m.has(ForestMemory.HELPED_ANIMAL);
			peasants |= m.has(ForestMemory.SAVED_PEASANT);
			favorDone |= m.has(ForestMemory.DID_FAVOR);
			defeated |= m.has(ForestMemory.DEFEATED_LISOVYK);
			attacked |= m.has(ForestMemory.ATTACKED);
		}
		StringBuilder b = new StringBuilder("Я знаю, хто ти. Мої ліси розповіли мені все. Ти проходив крізь " + forests + " з них.");
		if (logs > 0)
			b.append(" Ти зрубав у моїх лісах ").append(logs).append(logs > 20 ? " дерев — забагато." : " дерев.");
		if (kills > 0)
			b.append(" Убив ").append(kills).append(" звірів.");
		if (gifts > 0)
			b.append(" Лишав дари — ").append(gifts).append(" разів, і лісовики це пам'ятають.");
		if (animals)
			b.append(" Ти нагодував пораненого звіра.");
		if (peasants)
			b.append(" Вивів загубленого з лісу.");
		if (favorDone)
			b.append(" Зробив послугу моєму лісовикові.");
		if (attacked)
			b.append(" Ти підіймав руку на моїх слуг.");
		if (defeated)
			b.append(" Навіть подолав одного — та влада моя від того не слабне.");
		return b.toString();
	}

	private static final String WHY = "Люди рубають ліси без міри й ловлять звіра без потреби. Мої лісовики озлобилися — і чари вийшли за межі пущ. Тому звір дичавіє і в звичайних лісах, тому очі дивляться з-за стовбурів на того, хто рубає.|Я не ворог людям. Але ліс — не комора.";

	private static void master(ServerPlayer p, LisovykEntity e) {
		if (ForestDuel.talk(p, e)) return;
		if (!permitted(p) && !p.isCreative() && !angry(p)) {
			p.displayClientMessage(Component.translatable("forest.mythology_olenchik.master.closed"), true);
			return;
		}
		data(p).putBoolean("Met", true);
		List<Opt> o = new ArrayList<>();
		if (angry(p)) {
			show(p, e, "Господар лісів", "Ти дав слово — і зламав його. Іди. Я не тримаю зла вічно, але зараз ліс тебе не пустить.",
					List.of(new Opt("Викликати на поєдинок", () -> ForestDuel.ask(p, e, false)), new Opt("Піду", () -> banish(p, 12000))));
			return;
		}
		if (data(p).getBoolean("Blessed")) {
			o.add(new Opt("Розкажи про ліси", () -> show(p, e, "Господар лісів", WHY, List.of(bye("Зрозумів")))));
			ForestEvidence.appendToMaster(p, e, o);
			o.add(new Opt("Прошу про дружнє випробування сили", () -> ForestDuel.ask(p, e, true)));
			ForestResidents.appendMasterOptions(p, e, o);
			o.add(new Opt("Мені потрібна допомога", () -> {
				long last = data(p).getLong("LastHelp");
				if (now(p) - last < 24000) {
					e.say(p, "Я вже допоміг тобі сьогодні. Приходь завтра.");
					return;
				}
				data(p).putLong("LastHelp", now(p));
				give(p, new ItemStack(p.getRandom().nextBoolean() ? ForestItems.wildHoney : ForestItems.healingMoss, 2));
				p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 1));
				e.say(p, "Візьми. І хай тобі легко ходиться.");
			}));
			o.add(bye("Бувай, Господарю"));
			show(p, e, "Господар лісів", "Ласкаво просимо, друже лісу. Моя Пуща — твоя стежка.", o);
			return;
		}
		Quests.reach(p, Quest.FOREST_MASTER, 4);
		o.add(new Opt("Чому ліси стали ворожими?", () -> show(p, e, "Господар лісів", WHY, List.of(pact(p, e), bye("Мені треба подумати")))));
		o.add(pact(p, e));
		ForestEvidence.appendToMaster(p, e, o);
		o.add(new Opt("Хочу зустрітися з тобою в бою", () -> ForestDuel.ask(p, e, false)));
		ForestResidents.appendMasterOptions(p, e, o);
		o.add(new Opt("Я прийшов по владу над лісом", () -> {
			Deception.play(p.serverLevel(), e.position().add(0, 3, 0), ForestContent.masterVoice, 2F, 0.8F);
			e.say(p, "Владу? Ти? Іди геть із моєї Пущі. Повернешся, коли порозумнішаєш.");
			anger(p, 24000);
		}));
		show(p, e, "Господар лісів", "Ти прийшов. Знак у тебе, і сторож пропустив тебе — отже, ти не випадковий.|" + deeds(p) + "|Кажи, чого хочеш від мене.", o);
	}

	static void completeTruce(ServerPlayer player) {
		if (questStep(player) >= 0 && questStep(player) < 99) Quests.complete(player, Quest.FOREST_MASTER);
	}

	private static Opt pact(ServerPlayer p, LisovykEntity e) {
		return new Opt("Даю слово: шануватиму ліс", () -> {
			CompoundTag d = data(p);
			d.putBoolean("Blessed", true);
			d.putInt("OathLogs", 0);
			d.putBoolean("Met", true);
			Quests.complete(p, Quest.FOREST_MASTER);
			give(p, new ItemStack(ForestItems.fernFlower));
			if (ForestItems.blessing != null)
				p.addEffect(new MobEffectInstance(ForestItems.blessing, 6000, 0, false, false, true));
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, p.getX(), p.getY() + 1, p.getZ(), 60, 2, 1.5, 2, 0.02);
			level.playSound(null, p.blockPosition(), ForestContent.masterVoice, SoundSource.AMBIENT, 1.6F, 1.15F);
			for (ForestMemory.Mem m : ForestMemory.get(p.server).all(p.getUUID()).values()) {
				m.hostility = Math.min(m.hostility, 10);
				m.favor = Math.max(m.favor, 35);
			}
			show(p, e, "Господар лісів",
					"Слово сказане — ліс його чув. Мої лісовики пропускатимуть тебе, а чари не плутатимуть твоїх стежок.|Візьми цвіт папороті — він цвіте лише раз на віку. А карта твоя тепер завжди знатиме дорогу до мого серця.|Та пам'ятай: зламаєш слово — і ліс зачиниться.",
					List.of(bye("Дякую, Господарю")));
		});
	}

	/** II.39: Господар гнівається — право входу втрачено на час (сюжет не блокується назавжди). */
	static void anger(ServerPlayer p, long ticks) {
		data(p).putLong("AngryUntil", now(p) + ticks);
		p.removeEffect(ForestItems.blessing);
		p.sendSystemMessage(Component.literal("§2Господар лісів розгнівався. §7Дорога до його серця зачинена на якийсь час."));
		HiddenForests.Forest f = Deception.forestAt(p.level(), p.blockPosition());
		if (f != null && f.master)
			banish(p, ticks / 2);
	}

	/** II.30: вигнання наказом — стежки ведуть до узлісся, варта супроводжує. */
	static void banish(ServerPlayer p, long ticks) {
		data(p).putLong("BanUntil", now(p) + ticks);
		ServerLevel level = p.serverLevel();
		HiddenForests.Forest f = Deception.forestAt(level, p.blockPosition());
		if (f == null || !f.master)
			return;
		ForestMemory.get(p.server).of(p.getUUID(), f.key).flags |= ForestMemory.BANISHED;
		p.displayClientMessage(Component.literal("Ліс наказує тобі піти."), true);
		Deception.play(level, p.position().add(0, 2, 0), ForestContent.masterVoice, 2F, 0.85F);
		for (int i = 0; i < 4; i++) {
			LisovykEntity w = Apparitions.spawnUnseen(level, p, 14, 22, LisovykEntity.R_WATCH, LisovykModel.LOOK_GUARD);
			if (w != null)
				w.variant = i;
		}
	}

	// ---------------------------------------------------------------- лісове село (крафтери)

	static final String[] CRAFTERS = {"Левко Різьбяр", "Остап Бондар", "Ганна Гончарка", "Семен Пасічник", "Марина Ткаля", "Уляна Травниця"};

	record Trade(String label, Item price, int priceCount, Item goods, int count) {
	}

	static List<Trade> trades(int variant) {
		return switch (variant) {
			case 1 -> List.of(new Trade("Діжку", Items.EMERALD, 2, Items.BARREL, 1), new Trade("Чотири миски", Items.EMERALD, 1, Items.BOWL, 4));
			case 2 -> List.of(new Trade("Розписний глечик", Items.EMERALD, 3, Items.DECORATED_POT, 1), new Trade("Два вазони", Items.EMERALD, 1, Items.FLOWER_POT, 2));
			case 3 -> List.of(new Trade("Дикий мед", Items.EMERALD, 1, ForestItems.wildHoney, 2), new Trade("Стільники", Items.EMERALD, 1, Items.HONEYCOMB, 3),
					new Trade("Свічку", Items.EMERALD, 1, Items.CANDLE, 2));
			case 4 -> List.of(new Trade("Вовну", Items.EMERALD, 1, Items.WHITE_WOOL, 4), new Trade("Нитки", Items.EMERALD, 1, Items.STRING, 8));
			case 5 -> List.of(new Trade("Цілющий мох", Items.EMERALD, 2, ForestItems.healingMoss, 1), new Trade("Живицю", Items.EMERALD, 1, ForestItems.resin, 2));
			default -> List.of(new Trade("Різьблену ложку (палиці)", Items.EMERALD, 1, Items.STICK, 16));
		};
	}

	private static void crafter(ServerPlayer p, LisovykEntity e, ItemStack hand) {
		List<Opt> o = new ArrayList<>();
		String name = CRAFTERS[Mth.clamp(e.variant, 0, CRAFTERS.length - 1)];
		String text;
		if (e.variant == 0) {
			int s = questStep(p);
			if (s == 1) {
				Quests.reach(p, Quest.FOREST_MASTER, 2);
				text = "Сторож прислав? Бачу по очах. Знак Господаря я вирізьблю — та лише тому, за кого заступиться ліс.|Принеси мені лісовий дар від лісовика будь-якого прихованого лісу. Дає його лісовик лише другові.";
			} else if (s == 2) {
				if (p.getInventory().contains(new ItemStack(ForestItems.forestGift))) {
					text = "Лісовий дар... Мох, жолудь і личина — справжній. Лісовик за тебе.";
					o.add(new Opt("Віддати лісовий дар", () -> {
						int slot = p.getInventory().findSlotMatchingItem(new ItemStack(ForestItems.forestGift));
						if (slot < 0)
							return;
						p.getInventory().removeItem(slot, 1);
						give(p, new ItemStack(ForestItems.masterToken));
						Quests.reach(p, Quest.FOREST_MASTER, 3);
						p.level().playSound(null, e.blockPosition(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 1F, 0.8F);
						show(p, e, name, "Ось твій знак — дубова бляшка з корою й рогами. Покажи його сторожеві, і прадавня брама відчиниться. Бережи — другого такого я не зроблю задарма.",
								List.of(bye("Дякую, майстре")));
					}));
				} else
					text = "Без лісового дару не вирізьблю. Лісовик дає його другові: приноси йому їжу, рятуй звірів, зроби йому послугу.";
			} else if (s >= 3 && s != 99 && !hasToken(p)) {
				text = "Загубив знак? Ех... Вирізьблю інший, але за працю — чотири смарагди.";
				o.add(new Opt("Заплатити 4 смарагди", () -> {
					if (pay(p, Items.EMERALD, 4)) {
						give(p, new ItemStack(ForestItems.masterToken));
						e.say(p, "Тримай. І цього разу бережи.");
					} else
						e.say(p, "Смарагдів не бачу.");
				}));
			} else if (s >= 3)
				text = "Іди до брами, не барись. Господар не любить чекати.";
			else
				text = "Як ти сюди потрапив? Нашого села не знайти без дозволу лісу... Ну, коли вже прийшов — сідай, погрійся.";
		} else
			text = switch (e.variant) {
				case 1 -> "Діжки, цебра, миски — усе з дуба й липи, що ліс сам віддав: повалене, не рубане.";
				case 2 -> "Глина тут добра, біля джерела. Купи глечика — молоко в ньому не кисне.";
				case 3 -> "Бджоли в Пущі злі до чужих, та мед дають. Дикий мед — від усякої хвороби.";
				case 4 -> "Тчу пояси й рушники. Лісовик любить червону нитку — то й ми її шануємо.";
				default -> "Зілля збираю на світанку, поки роса. Цілющий мох затягує рани, а живиця гріє.";
			};
		for (Trade t : trades(e.variant))
			o.add(new Opt("Купити: " + t.label() + " (" + t.priceCount() + " смар.)", () -> {
				if (pay(p, t.price(), t.priceCount())) {
					give(p, new ItemStack(t.goods(), t.count()));
					p.level().playSound(null, e.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.6F, 0.8F);
				} else
					e.say(p, "Без плати не віддам — у нас усе ручне.");
			}));
		ForestResidents.appendCrafterOptions(p, e, o);
		o.add(bye("Бувай"));
		show(p, e, name, ForestResidents.reaction(p) + text, o);
	}

	static boolean pay(Player p, Item item, int count) {
		int have = 0;
		for (ItemStack st : p.getInventory().items)
			if (st.is(item))
				have += st.getCount();
		if (have < count)
			return false;
		int left = count;
		for (ItemStack st : p.getInventory().items)
			if (st.is(item) && left > 0) {
				int k = Math.min(left, st.getCount());
				st.shrink(k);
				left -= k;
			}
		return true;
	}

	// ---------------------------------------------------------------- моховики

	private static void mokhovyk(ServerPlayer p, LisovykEntity e, ItemStack hand) {
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Хто ви такі?", () -> show(p, e, "Моховик",
				"Ми моховики, діти моху. Служимо лісовикові: доглядаємо гриби, будимо коріння навесні, ховаємо стежки від чужих.|Людей не любимо — гучні ви. Та хто тихо ходить, тому ми не шкодимо.", List.of(bye("Зрозумів")))));
		o.add(new Opt("Поміняєшся? (хліб на мох)", () -> {
			if (pay(p, Items.BREAD, 1)) {
				give(p, new ItemStack(ForestItems.healingMoss));
				favor(p, e, 3);
				e.say(p, "Хліб! Ш-ш-ш... Тримай мох, він затягує рани.");
			} else
				e.say(p, "Хліба нема? То й моху нема.");
		}));
		o.add(new Opt("Як не заблукати?", () -> e.say(p, "Дивись на мох на корі — він росте з північного боку. А як стежка зникла — не біжи, стань і послухай: справжня стежка тиха, хибна — шепоче.")));
		ForestResidents.appendMokhovykOptions(p, e, o);
		o.add(bye("Бувай"));
		show(p, e, "Моховик", "Ш-ш-ш... Ти великий і гучний. Не топчи наш мох!", o);
	}

	// ---------------------------------------------------------------- несправжній мандрівник (I.15)

	private static void traveler(ServerPlayer p, LisovykEntity e) {
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Підкажи дорогу, діду", () -> {
			HiddenForests.Forest f = Deception.forestAt(p.level(), e.blockPosition());
			e.say(p, "Он туди, синку, все прямо, повз трьох дубів — і вийдеш. Іди, не оглядайся.");
			e.phase = 6;
			e.timer = 0;
			if (f != null) {
				// показує вглиб, до глухого відгалуження
				double a = Math.atan2(e.getZ() - f.cz, e.getX() - f.cx) + Math.PI * 0.7;
				int[] t = f.at(a, 0.3);
				e.dest = Deception.surface(p.serverLevel(), t[0], t[1]).above();
				e.getLookControl().setLookAt(t[0], e.getEyeY(), t[1]);
			}
		}));
		o.add(new Opt("Чому ти не відкидаєш тіні?", () -> {
			e.setLook(LisovykModel.LOOK_OLD);
			e.setSize(1.45F);
			e.setPoseId(LisovykModel.LAUGH);
			Deception.play(p.serverLevel(), e.position().add(0, 2, 0), ForestContent.laugh, 1.4F, 0.8F);
			favor(p, e, 5);
			e.say(p, "Ха! Глазастий! Ну, йди собі, коли такий розумний. Цього разу не морочитиму.");
			mem(p, e).calmUntil = now(p) + 2400;
			Deception.schedule(p, 50, e::leave);
		}));
		o.add(new Opt("Не вірю тобі", () -> {
			e.say(p, "Не віриш — блукай. Мені що.");
			e.leave();
		}));
		show(p, e, "Старий", "Заблукав, синку? Ох, ці стежки... Я тут усе життя ходжу, кожен пень знаю.", o);
	}

	// ---------------------------------------------------------------- лісовик (I.22, I.37, I.38, I.39)

	private static void lisovyk(ServerPlayer p, LisovykEntity e, ItemStack hand) {
		ForestMemory.Mem m = mem(p, e);
		HiddenForests.Forest f = Deception.forestAt(p.level(), e.blockPosition());
		ServerLevel level = p.serverLevel();
		m.flags |= ForestMemory.MET;
		String text;
		if (e.role() == LisovykEntity.R_REST)
			text = "Тихо ж ти підкрався... Мало хто вміє. Сідай, коли вже прийшов.";
		else if (e.role() == LisovykEntity.R_HELPER)
			text = "Не йди тією стежкою — там вовки й болото. Ти друг лісу, тож скажу: хочеш, покажу коротшу дорогу?";
		else if (m.hostility > 50)
			text = "Знову ти, сокиро? Чого треба в моєму лісі?";
		else if (m.favor > 30)
			text = "А, це ти. Ліс пам'ятає тебе добрим.";
		else
			text = "Хто такий? Чого блукаєш моїми стежками?";
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Виведи мене з лісу", () -> {
			boolean trust = m.favor >= 20 || e.role() == LisovykEntity.R_HELPER || p.getRandom().nextFloat() < 0.45F - m.hostility / 100F;
			if (!trust || f == null) {
				// I.22: може й не повірити
				e.say(p, "Не вірю я тобі. Блукай далі!");
				e.setRole(LisovykEntity.R_SCARE);
				return;
			}
			e.say(p, "Іди за мною. Не відставай.");
			e.setRole(LisovykEntity.R_GUIDE);
			e.dest = exitFor(level, f, p.position());
		}));
		if (isGiftFood(hand))
			o.add(new Opt("Пригостити лісовика", () -> {
				ItemStack h = p.getMainHandItem();
				if (!isGiftFood(h))
					return;
				int k = Math.min(4, h.getCount());
				h.shrink(k);
				favor(p, e, 6 + k * 2);
				m.gifts++;
				m.flags |= ForestMemory.GIFTED;
				m.calmUntil = Math.max(m.calmUntil, now(p) + 2400);
				e.setPoseId(LisovykModel.OFFER);
				Deception.play(level, e.position().add(0, 2, 0), ForestContent.laugh, 0.6F, 1.3F);
				e.say(p, "О, частування! Давно мене не шанували.");
			}));
		if (f != null && !f.master)
			o.add(new Opt("Шукаю Господаря лісів", () -> {
				HiddenForests.Forest mf = HiddenForests.get() == null ? null : HiddenForests.get().master();
				String where = mf == null ? "далеко" : dir(p.position(), mf.cx, mf.cz) + ", кроків за " + (int) Math.round(Math.sqrt(HiddenForests.sq(mf.cx - p.getX()) + HiddenForests.sq(mf.cz - p.getZ())) / 100) * 100;
				e.say(p, "Господаря? Він над усіма лісами. Пуща його — " + where + ". Та без знаку він тебе не пустить. Питай лісничого — у звичайних лісах він хату має.");
			}));
		// I.38: послуга; лісовий дар — другові
		if (m.has(ForestMemory.DID_FAVOR) && !m.has(ForestMemory.GOT_GIFT) || m.favor >= 45 && !m.has(ForestMemory.GOT_GIFT))
			o.add(new Opt("Чи вважаєш мене другом?", () -> {
				m.flags |= ForestMemory.GOT_GIFT;
				give(p, new ItemStack(ForestItems.forestGift));
				if (m.favor >= 60)
					give(p, new ItemStack(p.getRandom().nextBoolean() ? ForestItems.wildHoney : ForestItems.resin, 2));
				e.setPoseId(LisovykModel.OFFER);
				e.say(p, "Вважаю. Візьми мій дар — мох, жолудь і личину. Хто його має, за того ліс заступиться.");
			}));
		else if (!m.has(ForestMemory.TASK_GIVEN) && f != null && !f.master)
			o.add(new Opt("Що зробити, щоб ти мене пропустив?", () -> {
				var task = ForestFavors.start(p, f);
				if (task == null) {
					e.say(p, "Зараз ліс тихий. Зайди до мене згодом.");
					return;
				}
				m.flags |= ForestMemory.TASK_GIVEN;
				String direction = dir(p.position(), task.at().getX(), task.at().getZ());
				String request = switch (task.type()) {
					case ForestFavors.TRAP -> "Сильце спіймало звірка " + direction + " звідси. Розплутай павутину й випусти його.";
					case ForestFavors.CLEANUP -> "Хтось занедбав пень для дарів " + direction + " звідси. Прибери гравій, суху гілку й поламаний знак.";
					default -> "Браконьєри ставлять сильця " + direction + " звідси. Прожени їх, і будемо друзями.";
				};
				e.say(p, request);
			}));
		if (e.role() == LisovykEntity.R_REST && !m.has(ForestMemory.REST_TALK))
			o.add(new Opt("Розкажи про свій ліс", () -> {
				m.flags |= ForestMemory.REST_TALK;
				favor(p, e, 5);
				show(p, e, "Лісовик",
						"Цей ліс старий. Тут колись було село — люди пішли, а липи лишилися. Я стежу, щоб ніхто не рубав їх.|Свищу, щоб заблукали ті, хто йде з сокирою. А хто з хлібом — тому стежка сама під ноги лягає.",
						List.of(bye("Дякую")));
			}));
		if (e.role() == LisovykEntity.R_HELPER && f != null) {
			int[] gl = f.trails().place(HiddenForests.Trails.P_REST_GLADE);
			if (gl != null)
				o.add(new Opt("Покажи коротшу дорогу", () -> {
					e.say(p, "Ходімо. Тут є стежка, якої чужі не бачать.");
					e.setRole(LisovykEntity.R_GUIDE);
					e.dest = Deception.surface(level, gl[0], gl[1]).above();
				}));
		}
		o.add(new Opt("Піду я", () -> {
			e.say(p, m.hostility > 40 ? "Іди, і не вертайся з сокирою." : "Іди здоров.");
			e.leave();
		}));
		show(p, e, "Лісовик", text, o);
	}

	// ---------------------------------------------------------------- загублений селянин (I.35)

	private static void lost(ServerPlayer p, LisovykEntity e) {
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Іди за мною, виведу", () -> {
			e.say(p, "Ой, спасибі тобі! Іду, тільки не біжи!");
			e.setRole(LisovykEntity.R_FOLLOW);
			e.subject = p.getUUID();
		}));
		o.add(new Opt("Що з тобою сталося?", () -> show(p, e, "Селянин",
				"Пішов по гриби, а стежка під ногами — раз, і нема. Ходжу, ходжу — а все до того самого пня виходжу.|Свистів хтось ліворуч, гукав мене на ім'я... Кажуть, як лісовик водить — треба одяг навиворіт вдягти. Та не поміг.|Він не любить, як рубають дерева. А дари на пеньку, кажуть, приймає.",
				List.of(new Opt("Іди за мною", () -> {
					e.setRole(LisovykEntity.R_FOLLOW);
					e.subject = p.getUUID();
				}), bye("Чекай тут")))));
		o.add(new Opt("Виведу, як заплатиш", () -> {
			give(p, new ItemStack(Items.BREAD, 2));
			give(p, new ItemStack(Items.EMERALD, 1));
			e.say(p, "Ось, усе, що маю. Тільки виведи!");
			e.setRole(LisovykEntity.R_FOLLOW);
			e.subject = p.getUUID();
			e.variant = 7; // уже заплатив
		}));
		o.add(bye("Шукай дорогу сам"));
		show(p, e, "Селянин", "Ой, людино добра! Третій день ходжу колами, а ліс не пускає...", o);
	}

	public static void peasantSaved(ServerLevel level, LisovykEntity e, ServerPlayer p) {
		HiddenForests.Forest f = HiddenForests.get() == null || e.anchor == null ? null : HiddenForests.get().at(e.anchor.getX(), e.anchor.getZ());
		if (f != null)
			ForestMemory.get(p.server).of(p.getUUID(), f.key).flags |= ForestMemory.SAVED_PEASANT;
		e.say(p, "Вийшли! Сонечко! Дякую тобі, вік не забуду. Розкажу в селі, що є ще добрі люди.");
		if (e.variant != 7) {
			give(p, new ItemStack(Items.EMERALD, 2));
			give(p, new ItemStack(Items.BREAD, 3));
		}
		Deception.schedule(p, 40, e::leave);
	}

	// ---------------------------------------------------------------- браконьєри (I.38)

	private static void poacher(ServerPlayer p, LisovykEntity e) {
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Забирайтеся з лісу!", () -> {
			boolean scared = armed(p);
			for (LisovykEntity q : p.level().getEntitiesOfClass(LisovykEntity.class, e.getBoundingBox().inflate(16), q -> q.role() == LisovykEntity.R_POACHER)) {
				q.phase = scared ? 8 : 9;
				q.subject = p.getUUID();
			}
			e.say(p, scared ? "Та йдемо вже, йдемо! Не махай тим залізом." : "А ти хто такий, щоб нас гнати? Ану, хлопці!");
		}));
		o.add(new Opt("Що ви тут робите?", () -> e.say(p, "Сильця ставимо на зайців та лисиць. Лісовик? Байки для дітей. Хто його бачив?")));
		o.add(new Opt("Поділіться — і я мовчатиму", () -> {
			give(p, new ItemStack(Items.RABBIT_HIDE, 3));
			give(p, new ItemStack(Items.EMERALD, 1));
			favor(p, e, -10);
			e.say(p, "Розумна людина! Тримай. Тільки нікому.");
		}));
		o.add(bye("Бувайте"));
		show(p, e, "Браконьєр", "Чого витріщився? Іди своєю дорогою.", o);
	}

	// ---------------------------------------------------------------- покараний мисливець (I.41)

	private static void punished(ServerPlayer p, LisovykEntity e) {
		ForestMemory.Mem m = mem(p, e);
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Як ти тут опинився?", () -> e.say(p, e.look() == LisovykModel.LOOK_HUNTER
				? "Підстрелив тільну козу, вночі, біля джерела... І відтоді ходжу по колу, по колу. Ноги самі несуть."
				: "Зрубав старого дуба, що на межі стояв. Лісовик сказав — ходитимеш, поки не зрозумієш. Котру добу вже ходжу...")));
		o.add(new Opt("Попрошу лісовика тебе відпустити", () -> {
			if (m.favor >= 20 || isGiftFood(p.getMainHandItem())) {
				if (m.favor < 20)
					p.getMainHandItem().shrink(1);
				e.phase = 2;
				e.timer = 0;
				Deception.play(p.serverLevel(), e.position().add(0, 2, 0), ForestContent.whistle, 1F, 1.2F);
				p.displayClientMessage(Component.literal("Десь у хащах хтось неохоче свиснув. Коло розімкнулося."), true);
				e.say(p, "Ноги... ноги слухаються! Спасибі тобі. Більше в цей ліс — ні ногою!");
			} else
				p.displayClientMessage(Component.literal("Ліс мовчить. Лісовик не слухає чужинця."), true);
		}));
		o.add(new Opt("Розірвати коло силою", () -> {
			Apparitions.breakRing(p.serverLevel(), e);
			favor(p, e, -15);
			e.phase = 2;
			e.timer = 0;
			Deception.play(p.serverLevel(), e.position().add(0, 2, 0), ForestContent.growl, 1.6F, 0.6F);
			e.say(p, "Вільний! Тікаймо звідси!");
		}));
		o.add(bye("Сам винен"));
		show(p, e, e.speakerName(), "Допоможи! Не можу вийти з цього кола — ноги самі ведуть назад!", o);
	}

	// ---------------------------------------------------------------- чумак (I.40)

	private static void checkpoint(ServerPlayer p, LisovykEntity keeper, ItemStack hand) {
		var caravan = p.serverLevel().getEntitiesOfClass(LisovykEntity.class, keeper.getBoundingBox().inflate(20),
				person -> person.role() == LisovykEntity.R_CHUMAK && java.util.Objects.equals(person.anchor, keeper.anchor));
		if (caravan.isEmpty()) return;
		var chumak = caravan.get(0);
		List<Opt> offers = new ArrayList<>();
		offers.add(new Opt("Дай чумакові самому віддячити", () -> Apparitions.chumakPays(p.serverLevel(), chumak, p)));
		if (hand.isEdible() || hand.is(Items.EMERALD)) {
			offers.add(new Opt("Я заплачу за нього", () -> {
				if (!p.getInventory().contains(hand.copyWithCount(1))) return;
				if (!p.isCreative()) hand.shrink(1);
				keeper.say(p, "Дар приймаю. Хай проїжджає.");
				keeper.leave();
				Apparitions.releaseChumak(p.serverLevel(), chumak, p, true);
			}));
		}
		offers.add(bye("Відійду"));
		show(p, keeper, "Лісовик", "Воли ступили на мою дорогу. Хай чумак віддасть лісу свою частку.", offers);
	}

	private static void chumak(ServerPlayer p, LisovykEntity e) {
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Що сталося?", () -> e.say(p, "Воли стали як укопані — ні туди, ні сюди. Кажуть, лісовик не пускає, поки не відкупишся. А в мене сіль на Січ...")));
		o.add(new Opt("Залиш лісовикові частку вантажу", () -> {
			Apparitions.chumakPays(p.serverLevel(), e, p);
			favor(p, e, 6);
		}));
		o.add(new Opt("Я прожену лісовика", () -> {
			for (LisovykEntity b : p.level().getEntitiesOfClass(LisovykEntity.class, e.getBoundingBox().inflate(24), q -> q.role() == LisovykEntity.R_BLOCK))
				b.setRole(LisovykEntity.R_FIGHT);
			e.say(p, "Ой, гляди, щоб він тебе не прогнав!");
		}));
		o.add(bye("Вертай назад, чумаче"));
		show(p, e, "Чумак", "Гей, добрий чоловіче! Глянь-но — воли стали серед дороги й тремтять.", o);
	}

	// ---------------------------------------------------------------- старе дерево з обличчям (II.17)

	public static void treeTalk(ServerPlayer p, BlockPos pos) {
		HiddenForests.Forest f = Deception.forestAt(p.level(), pos);
		long key = f == null ? 0 : f.key;
		ForestMemory mem = ForestMemory.get(p.server);
		ForestMemory.Mem m = mem.of(p.getUUID(), key);
		p.level().playSound(null, pos, ForestContent.creak, SoundSource.AMBIENT, 1.2F, 0.6F);
		if (m.has(ForestMemory.ANSWERED)) {
			p.displayClientMessage(Component.literal("Кора мовчить. Дерево вже чуло твою відповідь."), true);
			return;
		}
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Шукаю Господаря, щоб дізнатися правду", () -> {
			m.flags |= ForestMemory.ANSWERED;
			mem.favor(p.getUUID(), key, 6);
			p.sendSystemMessage(Component.literal("§2Старе дерево§r: Іди. Але шлях до нього не тут, а через сторожа."));
		}));
		o.add(new Opt("Шукаю скарбів", () -> {
			m.flags |= ForestMemory.ANSWERED;
			mem.hostility(p.getUUID(), key, 6);
			p.sendSystemMessage(Component.literal("§2Старе дерево§r: Жадібних ліс ховає назавжди."));
		}));
		o.add(new Opt("Заблукав", () -> {
			m.flags |= ForestMemory.ANSWERED;
			p.sendSystemMessage(Component.literal("§2Старе дерево§r: Тоді йди туди, де мох на корі. І не слухай, хто кличе."));
		}));
		o.add(bye("Мовчки піти"));
		show(p, null, "Старе дерево", "Хто тривожить мій сон?..|Сто літ ніхто не питав мене ні про що. Кажи: навіщо йдеш углиб?", o);
	}

	// ================================================================ події від лісовиків

	public static String blockLine(LisovykEntity e, Player p) {
		HiddenForests.Forest f = Deception.forestAt(p.level(), e.blockPosition());
		if (f != null && f.master)
			return "Далі не підеш. Вертай, поки ноги несуть.";
		return p.getRandom().nextBoolean() ? "Іди геть із мого лісу!" : "Чого тобі тут треба? Вертай, звідки прийшов!";
	}

	/** I.31: напад на лісовика кличе вовків; у головному лісі інші реагують узгоджено (IV). */
	public static void callPack(ServerLevel level, LisovykEntity e, ServerPlayer p) {
		Deception.play(level, e.position().add(0, 2, 0), ForestContent.whistle, 2F, 0.7F);
		int n = 2 + level.random.nextInt(2);
		for (int i = 0; i < n; i++) {
			double a = level.random.nextDouble() * Math.PI * 2;
			BlockPos b = Deception.surface(level, (int) (e.getX() + Math.cos(a) * 9), (int) (e.getZ() + Math.sin(a) * 9)).above();
			if (!level.getBlockState(b).isAir() || !Deception.unseen(p, b, 999) && p.distanceToSqr(Vec3.atCenterOf(b)) < 400)
				continue;
			Wolf w = EntityType.WOLF.create(level);
			if (w == null)
				continue;
			w.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0, 0);
			w.addTag("mythology_olenchik_forest_guard");
			level.addFreshEntity(w);
			w.setTarget(p);
			w.setRemainingPersistentAngerTime(600);
		}
		HiddenForests.Forest f = Deception.forestAt(level, e.blockPosition());
		if (f != null && f.master) {
			for (LisovykEntity q : level.getEntitiesOfClass(LisovykEntity.class, e.getBoundingBox().inflate(40),
					q -> q != e && q.transientRole() && q.role() != LisovykEntity.R_FIGHT && !q.noPhysics && !q.castsShadow()))
				q.setRole(LisovykEntity.R_FIGHT);
			FIGHTS.put(p.getUUID(), level.getGameTime());
		}
	}

	public static void guideArrived(ServerLevel level, LisovykEntity e, ServerPlayer p) {
		if (e.role() == LisovykEntity.R_FALSE_GUIDE) {
			// II.21: неправдиве запрошення — перевіряв, чи підеш наосліп
			e.say(p, "Ха! А Господаря тут нема. Хто йде за кожним, той до серця не дійде.");
			HiddenForests.Forest f = Deception.forestAt(level, e.blockPosition());
			if (f != null)
				ForestMemory.get(p.server).hostility(p.getUUID(), f.key, 2);
			return;
		}
		HiddenForests.Forest f = Deception.forestAt(level, p.blockPosition());
		if (e.look() == net.mcreator.mythologyolenchik.client.model.LisovykModel.LOOK_MOKHOVYK) {
			e.say(p, "Ось і узлісся, ось і світло. Іди, іди. А мох наш не топчи!");
			if (f != null)
				ForestMemory.get(p.server).favor(p.getUUID(), f.key, 2);
			return;
		}
		if (f == null || f.norm(p.getX(), p.getZ()) > 0.95)
			e.say(p, "Ось і узлісся. Далі сам.");
		else
			e.say(p, "Прийшли.");
	}

	public static boolean onAttacked(ServerLevel level, LisovykEntity e, ServerPlayer p, float amount) {
		if (p.isCreative())
			return true;
		HiddenForests.Forest f = Deception.forestAt(level, e.blockPosition());
		if (f != null) {
			ForestMemory mem = ForestMemory.get(p.server);
			mem.hostility(p.getUUID(), f.key, e.castsShadow() ? 4 : 12);
			mem.of(p.getUUID(), f.key).flags |= ForestMemory.ATTACKED;
		}
		int r = e.role();
		if (r == LisovykEntity.R_GUARD) {
			// II.30: напад на варту
			e.say(p, "На варту руку підняв? Геть!");
			banish(p, 24000);
			return false;
		}
		if (r == LisovykEntity.R_CRAFTER || r == LisovykEntity.R_MOKHOVYK || r == LisovykEntity.R_FORESTER) {
			e.say(p, r == LisovykEntity.R_MOKHOVYK ? "Ш-ш-ш! Злий! Злий!" : "Схаменися! Що ти робиш?!");
			return true;
		}
		if (!e.castsShadow() && r != LisovykEntity.R_FIGHT && r != LisovykEntity.R_SELF && r != LisovykEntity.R_MASTER
				&& !e.noPhysics) {
			e.setRole(LisovykEntity.R_FIGHT);
			e.subject = p.getUUID();
			e.setFlag(LisovykEntity.F_FROZEN, false);
			e.timer = 0;
			e.phase = 0;
		}
		if (r == LisovykEntity.R_POACHER) {
			for (LisovykEntity q : level.getEntitiesOfClass(LisovykEntity.class, e.getBoundingBox().inflate(16), q -> q.role() == LisovykEntity.R_POACHER))
				q.phase = 9;
		}
		return true;
	}

	/** IV: переміг лісовика — у звичайному лісі ворожість тимчасово стихає, а влада Господаря не слабне. */
	public static void onDefeated(ServerLevel level, LisovykEntity e, ServerPlayer p) {
		HiddenForests.Forest f = Deception.forestAt(level, e.blockPosition());
		if (f == null)
			return;
		ForestMemory.Mem m = ForestMemory.get(p.server).of(p.getUUID(), f.key);
		m.flags |= ForestMemory.DEFEATED_LISOVYK;
		if (f.master) {
			p.displayClientMessage(Component.literal("Лісовик зник у хащах. Та Пуща стала ще тихішою — влада Господаря не слабне."), true);
			return;
		}
		m.calmUntil = Math.max(m.calmUntil, level.getGameTime() + 6000);
		p.displayClientMessage(Component.literal("Лісовик утік у хащі. Ліс ненадовго притих — але чари з нього не спали."), true);
	}

	/** II.40: Господар проходить між деревами — усі відступають. */
	public static void masterPasses(ServerLevel level, LisovykEntity master) {
		for (LisovykEntity q : level.getEntitiesOfClass(LisovykEntity.class, master.getBoundingBox().inflate(26), q -> q != master && !q.noPhysics)) {
			q.setFlag(LisovykEntity.F_FROZEN, false);
			q.getNavigation().stop();
			q.setPoseId(LisovykModel.BOW);
			Vec3 side = q.position().subtract(master.position());
			side = new Vec3(side.x, 0, side.z).normalize().scale(3);
			q.getNavigation().moveTo(q.getX() + side.x, q.getY(), q.getZ() + side.z, 0.8);
		}
		for (Animal a : level.getEntitiesOfClass(Animal.class, master.getBoundingBox().inflate(20))) {
			Vec3 away = a.position().add(a.position().subtract(master.position()).normalize().scale(8));
			a.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
		}
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, master.getBoundingBox().inflate(40)))
			if (!data(p).getBoolean("SawWalk")) {
				data(p).putBoolean("SawWalk", true);
				p.displayClientMessage(Component.literal("Між деревами пройшов хтось величезний. Усе живе розступилося."), true);
			}
	}

	// ================================================================ щохвилинне: квест, вигнання, благословення, II-події

	private static final Map<UUID, Long> FIGHTS = new HashMap<>();
	private static final Map<UUID, Integer> LAST_ZONE = new HashMap<>();

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent ev) {
		if (ev.phase != TickEvent.Phase.END || !(ev.player instanceof ServerPlayer p) || p.tickCount % 10 != 3 || p.isSpectator())
			return;
		ServerLevel level = p.serverLevel();
		if (level.dimension() != Level.OVERWORLD)
			return;
		HiddenForests.Forest f = Deception.forestAt(level, p.blockPosition());
		CompoundTag d = data(p);
		long now = level.getGameTime();

		// благословення Царя: знак ласки в будь-якому лісі
		if (blessed(p) && ForestItems.blessing != null && p.tickCount % 100 == 3 && (f != null || level.getBiome(p.blockPosition()).is(BiomeTags.IS_FOREST)))
			p.addEffect(new MobEffectInstance(ForestItems.blessing, 260, 0, true, false, true));

		// послуга лісовикові: браконьєрів прогнано?
		if (d.contains("TaskForest") && p.tickCount % 40 == 3) {
			BlockPos t = BlockPos.of(d.getLong("TaskPos"));
			if (p.blockPosition().closerThan(t, 56) && level.isLoaded(t)) {
				int type = d.getInt("TaskType");
				if (ForestFavors.completed(level, p, t, type)) {
					long key = d.getLong("TaskForest");
					ForestMemory mem = ForestMemory.get(p.server);
					mem.of(p.getUUID(), key).flags |= ForestMemory.DID_FAVOR;
					mem.favor(p.getUUID(), key, type == ForestFavors.POACHERS ? 25 : 20);
					d.remove("TaskType");
					d.remove("TaskForest");
					d.remove("TaskPos");
					Deception.play(level, p.position().add(0, 2, 0), ForestContent.whistle, 0.9F, 1.3F);
					p.sendSystemMessage(Component.literal("§7У хащах вдячно зашелестіло. Лісовик чекає на тебе."));
				}
			}
		}

		// II.31: Господар одним наказом зупиняє бій
		Session stale = SESSIONS.get(p.getUUID());
		if (stale != null && stale.until() < now) SESSIONS.remove(p.getUUID());
		Long fight = FIGHTS.get(p.getUUID());
		if (fight != null && now - fight > 220) {
			FIGHTS.remove(p.getUUID());
			for (int i = 0; i < 4; i++) {
				double a = i * Math.PI / 2;
				Deception.play(level, p.position().add(Math.cos(a) * 12, 2, Math.sin(a) * 12), ForestContent.masterVoice, 1.6F, 0.9F);
			}
			p.displayClientMessage(Component.literal("«Досить!» — прогуло звідусіль. Бій ущух."), true);
			for (LisovykEntity q : level.getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(48), q -> q.role() == LisovykEntity.R_FIGHT)) {
				q.setTarget(null);
				q.leave();
			}
			for (Wolf w : level.getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(40), LisovykEntity::isWolfGuard)) {
				w.setTarget(null);
				w.stopBeingAngry();
			}
		}

		if (f == null) {
			LAST_ZONE.remove(p.getUUID());
			outsideForest(p, level, d);
			return;
		}
		int zone = f.zone(p.getX(), p.getZ());
		Integer last = LAST_ZONE.put(p.getUUID(), zone);
		if (f.master) {
			// II.23 / II.24: на порозі внутрішніх володінь — лісовики завмирають, звірі повертають голови
			if (zone == HiddenForests.DEEP && (last == null || last < HiddenForests.DEEP) && !permitted(p))
				Apparitions.freezeAndStare(level, p);
			// квест: серце досягнуте
			if (questStep(p) == 3 && permitted(p) && Deception.nearPlace(f, HiddenForests.Trails.P_HEART, p, 22)) {
				Quests.reach(p, Quest.FOREST_MASTER, 4);
				Apparitions.gathering(level, p, f);
			}
			// брама відчиняється тому, хто має дозвіл
			if (permitted(p) && p.tickCount % 20 == 3)
				ForestSites.openGate(level, f, p);
		}
	}

	/** Поза прихованими лісами: «очі між стовбурами» після вирубки (II.37 / роадмап). */
	private static void outsideForest(ServerPlayer p, ServerLevel level, CompoundTag d) {
		float logs = d.getFloat("OutLogs");
		if (logs <= 0)
			return;
		if (p.tickCount % 1200 == 3)
			d.putFloat("OutLogs", Math.max(0, logs - 1));
		if (logs < 14 || !level.isNight() || p.tickCount % 200 != 3 || p.getRandom().nextFloat() > 0.35F)
			return;
		if (!level.getBiome(p.blockPosition()).is(BiomeTags.IS_FOREST))
			return;
		Apparitions.eyes(level, p, (int) Math.min(4, logs / 10));
		if (logs >= 24) {
			Vec3 betweenTrees = Deception.around(p, p.getRandom(), 18, 27);
			Deception.play(level, betweenTrees, logs >= 36 ? ForestContent.growl : ForestContent.twig, 1.0F, .84F);
			if (logs >= 36 && questStep(p) < 0 && !d.getBoolean("SawOuterWarning")) {
				d.putBoolean("SawOuterWarning", true);
				p.sendSystemMessage(Component.translatable("forest.mythology_olenchik.forester_hint"));
			}
		}
	}

	/** Рубання поза прихованими лісами — ліси пам'ятають; у прихованих — перевірка слова Господарю. */
	public static void onLog(ServerPlayer p, @Nullable HiddenForests.Forest f) {
		CompoundTag d = data(p);
		if (f == null) {
			if (p.serverLevel().getBiome(p.blockPosition()).is(BiomeTags.IS_FOREST))
				d.putFloat("OutLogs", Math.min(60, d.getFloat("OutLogs") + 1));
			return;
		}
		if (d.getBoolean("Blessed") && !angry(p)) {
			int n = d.getInt("OathLogs") + 1;
			d.putInt("OathLogs", n);
			if (n == 5)
				p.displayClientMessage(Component.literal("Ліс тривожно скрипить. Ти давав слово Господареві..."), true);
			if (n >= 10) {
				d.putInt("OathLogs", 0);
				anger(p, 48000);
			}
		}
	}

	/** I.14: імена людей, з якими гравець говорив, — ліс уміє їх наслідувати. */
	@SubscribeEvent
	public static void meet(PlayerInteractEvent.EntityInteract e) {
		if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof net.mcreator.mythologyolenchik.settlement.SettlerEntity s))
			return;
		String name = s.personName();
		if (name == null || name.isBlank())
			return;
		ListTag l = data(p).getList("Names", Tag.TAG_STRING);
		for (Tag t : l)
			if (t.getAsString().equals(name))
				return;
		l.add(StringTag.valueOf(name));
		while (l.size() > 10)
			l.remove(0);
		data(p).put("Names", l);
	}

	static String knownName(Player p, RandomSource r) {
		ListTag l = data(p).getList("Names", Tag.TAG_STRING);
		if (l.isEmpty()) return null;
		return l.getString(r.nextInt(l.size()));
	}

	static void setTask(ServerPlayer p, long forest, BlockPos at) {
		data(p).putLong("TaskForest", forest);
		data(p).putLong("TaskPos", at.asLong());
	}

	static void clearUntil(ServerPlayer p, long ticks) {
		data(p).putLong("ClearUntil", now(p) + ticks);
	}

	static boolean busyBlocks(ServerLevel level, BlockPos b) {
		return !level.getBlockState(b).isAir() || !level.getBlockState(b.above()).isAir() || level.getBlockState(b.below()).isAir() || level.getBlockState(b.below()).is(Blocks.WATER);
	}
}
