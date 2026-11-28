package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestItems;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * S. «Сом, якого ніхто не вірив». Розслідування на березі (три свідки, уламок весла, слід у мулі — відрізнити вигадки байкаря від
 * справжнього місця), карта вирів, човном на глибоку затоку → вир і силует під човном → сом заковтує човен разом із гравцем (без смерті).
 * Нутро — невелике підземелля з трьох частин: мокра камера з уламками й течією, кишеня із загубленим човном (рибалка Гнат), горло з
 * великим гаком. Повітряні кишені, уступи, мотузка; проходи відкриваються, коли сом робить ковтальний рух. Гак: послабити натяг,
 * зафіксувати клапан, витягти гак, на хвилі стрибнути на піднесений уламок → виплюнуло в тиху затоку. Комедійний епілог із байкарем.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class CatfishTale {
	static final WaysideSites.Site POOL = WaysideSites.Site.CATFISH_POOL;
	static final int GY = -40; // підлога нутра

	private CatfishTale() {
	}

	static void wire() {
		Story.BUILDERS.put(POOL.id, CatfishTale::pool);
		Story.TALKERS.put("catfish", CatfishTale::talk);
		Story.STEPPED.put(POOL.id, (l, s, step, p) -> {
			if (step == 0) {
				Story.hint(p, "Мотузка натяглася — уламок щогли ліг містком через калюжу.");
				for (long q : s.getLongArray("Bridge"))
					l.setBlock(BlockPos.of(q), SPRUCE_PLANKS.defaultBlockState(), 3);
			}
			if (step == 1) {
				Story.step(p, Quest.CATFISH, 4, null);
				Story.note(p, "Весло вивільнилося — ним Гнат підважив складку, і відкрився хід до горла. Там, у червоній стіні, — величезний іржавий гак.");
			}
			if (step == 2)
				Story.hint(p, "Волосінь ослабла — клапан біля гака розслабився. Швидко зафіксуй його, поки сом не ковтнув знову!");
			if (step == 3)
				Story.hint(p, "Клапан зафіксовано. Тепер — витягни гак лебідкою.");
		});
		Story.SOLVED.put(POOL.id, CatfishTale::hookOut);
		Story.WATCHERS.add(CatfishTale::watch);
		Story.SERVICES.add(new Story.Service() {
			@Override
			public void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, ListTag opts) {
				if (e.profession() == Profession.FISHER && !Quests.isStarted(sp, Quest.CATFISH))
					Services.opt(opts, "Розпитати про велетенського сома", 331);
			}

			@Override
			public boolean action(ServerPlayer sp, SettlerEntity e, int a) {
				if (a != 331)
					return false;
				BlockPos at = Story.anchor(sp.serverLevel(), POOL, sp.blockPosition(), 150, 600, b -> b.is(BiomeTags.IS_RIVER));
				Story.step(sp, Quest.CATFISH, 0, at);
				Dialogue.open(sp, e, "Сом? Ха! Старий Охрім щовесни бачить сома, що ковтнув човна з веслами, кошиком і обідом. Ми сміємося, кажемо — наступного разу корчму ковтне. "
						+ "Та тиждень тому справді пропав Гнат із човном. Його молодший напарник, човняр Петро, сидить на березі, " + Math.round(Story.hdist(sp, at))
						+ " кроків звідси. Просить перевірити останній Гнатів маршрут.");
				return true;
			}
		});
	}

	static CompoundTag data(ServerPlayer p) {
		return Story.data(p, "MOCatfish");
	}

	static boolean pocketAlive(ServerPlayer p) {
		return Quests.isActive(p, Quest.CATFISH) && Quests.step(p, Quest.CATFISH) >= 2 && Quests.step(p, Quest.CATFISH) <= 4;
	}

	// ================================================================ локація: плесо, берег із табором, затока; нутро сома під дном

	private static void pool(Builder b, CompoundTag state) {
		// широке плесо з глибокою затокою на сході
		for (int x = -18; x <= 18; x++)
			for (int z = -10; z <= 10; z++) {
				double e = x * x / 324.0 + z * z / 100.0;
				if (e > 1.35)
					continue;
				b.clearNatural(x, 1, 9, z);
				if (e <= 1) {
					int depth = 3 + (int) ((1 - e) * 7) + (x > 6 ? 2 : 0);
					for (int y = -depth; y <= 0; y++)
						b.set(x, y, z, WATER.defaultBlockState());
					b.set(x, -depth - 1, z, (x + z & 3) == 0 ? GRAVEL.defaultBlockState() : MUD.defaultBlockState());
				} else
					b.foundation(x, 0, z, (x + z) % 3 == 0 ? SAND.defaultBlockState() : MUD.defaultBlockState());
			}
		// очерет — поламаний, наче крізь нього пройшло щось велике
		for (int i = 0; i < 18; i++) {
			int x = -14 + i * 2 % 28, z = i % 2 == 0 ? 9 : -9;
			b.set(x, 1, z, i % 3 == 0 ? DEAD_BUSH.defaultBlockState() : SUGAR_CANE.defaultBlockState());
		}
		// табір на західному березі: вогнище, колода, сітки
		b.foundation(-17, 0, 0, MUD.defaultBlockState());
		for (int x = -21; x <= -17; x++)
			for (int z = -4; z <= 4; z++) {
				b.foundation(x, 0, z, (x + z) % 2 == 0 ? COARSE_DIRT.defaultBlockState() : PACKED_MUD.defaultBlockState());
				b.clearNatural(x, 1, 6, z);
			}
		b.set(-19, 1, 0, CAMPFIRE.defaultBlockState());
		b.set(-19, 1, 2, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.set(-18, 1, 2, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.set(-21, 1, -2, COBWEB.defaultBlockState());
		b.set(-21, 2, -2, SPRUCE_FENCE.defaultBlockState());
		b.set(-21, 1, -3, BARREL.defaultBlockState());
		Story.actor(b, "catfish_boatman", "Човняр Петро", Profession.FISHER, false, false, -18, 1, -1);
		Story.actor(b, "catfish_teller", "Дід Охрім", Profession.FISHER, false, true, -20, 1, 1);
		Story.actor(b, "catfish_witness1", "Перевізниця Марта", Profession.FISHER, true, false, -17, 1, 4);
		Story.actor(b, "catfish_witness2", "Пастушок Юрко", Profession.CHILD, false, false, -16, 1, -5);
		Story.actor(b, "catfish_witness3", "Мірошник Тарас", Profession.MILLER, false, false, -20, 1, -4);
		state.putLong("Shore", b.world(-18, 1, 0).asLong());
		// уламок весла в очереті і слід у мулі біля затоки
		b.set(10, 1, 10, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		b.set(11, 1, 10, Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
		state.putLong("Oar", b.world(10, 1, 10).asLong());
		BlockState track = ForestItems.giantTracks != null ? ForestItems.giantTracks.defaultBlockState() : MUD.defaultBlockState();
		for (int x = 13; x <= 16; x++)
			for (int z = 8; z <= 9; z++)
				b.set(x, 0, z, PACKED_MUD.defaultBlockState());
		b.set(14, 1, 8, track);
		state.putLong("Track", b.world(14, 1, 8).asLong());
		// глибока затока (місце появи) — на сході
		state.putLong("Deep", b.world(11, -6, 0).asLong());
		state.putLong("Bay", b.world(11, 0, 0).asLong());
		// тиха затока, куди виплюне
		state.putLong("SafeBay", b.world(-12, 1, -7).asLong());
		// схованка рибальських речей на дні (відкриється після квесту)
		Treasures.chestAt(b, -8, -7, 3, Direction.NORTH, new ItemStack(Items.NAUTILUS_SHELL), new ItemStack(Items.FISHING_ROD), new ItemStack(Items.LEAD, 2));
		state.putLong("Stash", b.world(-8, -7, 3).asLong());
		gut(b, state);
		state.putBoolean("Free", true);
		state.putString("Quest", "catfish:2");
		state.putString("Hint", "Тихе глибоке плесо. Вода темна, очерет поламаний. На березі — рибальський табір.");
		Treasures.boxAt(b, state, -22, GY - 4, -11, 19, 9, 11);
	}

	/** Живе нутро: три частини в «складках» рожево-бурих стін, з повітрям і уступами. */
	private static void gut(Builder b, CompoundTag state) {
		BlockState wall = PINK_TERRACOTTA.defaultBlockState(), wall2 = BROWN_TERRACOTTA.defaultBlockState(), slime = SLIME_BLOCK.defaultBlockState(),
				flesh = RED_TERRACOTTA.defaultBlockState();
		int y0 = GY;
		// оболонка: довгий тунель з трьома камерами вздовж x від -16 до 16
		for (int x = -17; x <= 17; x++)
			for (int z = -8; z <= 8; z++)
				for (int y = y0 - 2; y <= y0 + 8; y++) {
					double r = (z * z) / 64.0 + ((y - y0 - 3) * (y - y0 - 3)) / 25.0;
					boolean shell = Math.abs(x) == 17 || r >= .95;
					b.set(x, y, z, shell ? ((x * 3 + y * 5 + z) % 6 == 0 ? wall2 : wall) : AIR.defaultBlockState());
				}
		// перегородки між камерами — «сфінктери», що розкриваються при ковтанні
		long[] gate1 = new long[12], gate2 = new long[12];
		int k = 0;
		for (int z = -8; z <= 8; z++)
			for (int y = y0 - 1; y <= y0 + 7; y++) {
				b.set(-6, y, z, flesh);
				b.set(6, y, z, flesh);
			}
		for (int z = -1; z <= 1; z++)
			for (int y = y0 + 1; y <= y0 + 4; y++) {
				if (k < 12) {
					gate1[k] = b.world(-6, y, z).asLong();
					gate2[k] = b.world(6, y, z).asLong();
				}
				k++;
			}
		state.putLongArray("Throat1", gate1);
		state.putLongArray("Throat2", gate2);
		// ===== частина 1 (x -16..-7): мокра камера з уламками; калюжі, течія, уступи
		for (int x = -16; x <= -7; x++)
			for (int z = -6; z <= 6; z++) {
				b.set(x, y0, z, (x + z) % 4 == 0 ? slime : wall);
				if (z >= -2 && z <= 2 && x <= -9 && x >= -14)
					b.set(x, y0, z, WATER.defaultBlockState());
			}
		// течія: рівчак з водою, що несе до перегородки
		for (int x = -15; x <= -8; x++)
			b.set(x, y0, -4, x == -15 ? WATER.defaultBlockState() : AIR.defaultBlockState());
		for (int x = -15; x <= -8; x++)
			b.set(x, y0 - 1, -4, wall);
		// уламки: дошки й бочки, уступи
		int[][] wreck = {{-15, 5}, {-12, 4}, {-10, -6}, {-8, 5}};
		for (int[] w : wreck) {
			b.set(w[0], y0 + 1, w[1], SPRUCE_PLANKS.defaultBlockState());
			b.set(w[0] + 1, y0 + 1, w[1], Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
		}
		b.set(-13, y0 + 1, -5, BARREL.defaultBlockState());
		b.set(-16, y0 + 2, 0, SPRUCE_TRAPDOOR.defaultBlockState());
		// мотузка (щоглова) — підтягнути, щоб уламок ліг містком через калюжу
		b.set(-11, y0 + 5, 3, CHAIN.defaultBlockState());
		b.set(-11, y0 + 4, 3, CHAIN.defaultBlockState());
		b.set(-11, y0 + 3, 3, SPRUCE_FENCE.defaultBlockState());
		Treasures.recvAt(b, state, -11, y0 + 3, 3, 0, "line|winch|use");
		long[] bridge = new long[6];
		for (int i = 0; i < 6; i++)
			bridge[i] = b.world(-14 + i, y0, 0).asLong();
		state.putLongArray("Bridge", bridge);
		state.putLong("GutEntry", b.world(-15, y0 + 1, 3).asLong());
		// ===== частина 2 (x -5..5): кишеня із загубленим човном; Гнат сидить на уламку
		for (int x = -5; x <= 5; x++)
			for (int z = -6; z <= 6; z++)
				b.set(x, y0, z, Math.abs(z) > 3 ? WATER.defaultBlockState() : wall);
		for (int x = -3; x <= 2; x++)
			b.set(x, y0 + 1, 0, x == -3 || x == 2 ? Builder.slab(SPRUCE_SLAB.defaultBlockState(), false) : SPRUCE_PLANKS.defaultBlockState());
		b.set(-2, y0 + 2, 1, SPRUCE_FENCE.defaultBlockState());
		b.set(0, y0 + 1, -2, BARREL.defaultBlockState());
		b.set(1, y0 + 1, 2, Builder.slab(OAK_SLAB.defaultBlockState(), false));
		Story.actor(b, "catfish_fisher", "Рибалка Гнат", Profession.FISHER, false, true, 0, y0 + 2, 0);
		// затиснуте весло в складці
		b.set(4, y0 + 1, -3, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(4, y0 + 2, -3, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		Treasures.recvAt(b, state, 4, y0 + 1, -3, 1, "use|axe|line");
		state.putString("Quest1", "catfish:3");
		state.putString("QuestMsg1", "Весло затиснуло намертво. Удвох із Гнатом — поговори з ним.");
		// ===== частина 3 (x 7..16): горло з гаком
		for (int x = 7; x <= 16; x++)
			for (int z = -6; z <= 6; z++)
				b.set(x, y0, z, (x * z) % 5 == 0 ? slime : flesh);
		// гак у стіні: волосінь натягнута до лебідки
		b.set(15, y0 + 4, 0, IRON_BARS.defaultBlockState());
		b.set(16, y0 + 4, 0, IRON_BLOCK.defaultBlockState());
		b.set(15, y0 + 3, 0, TRIPWIRE_HOOK.defaultBlockState().setValue(net.minecraft.world.level.block.TripWireHookBlock.FACING, Direction.WEST));
		for (int x = 9; x <= 14; x++)
			b.set(x, y0 + 4, 0, TRIPWIRE.defaultBlockState());
		// лебідка (ослабити натяг), клапан (зафіксувати), гак (витягти)
		b.set(8, y0 + 1, 2, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Z));
		b.set(8, y0 + 2, 2, LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		Story.sign(b, 8, y0 + 2, 3, Direction.SOUTH, "лебідка:", "ослабити", "натяг");
		Treasures.recvAt(b, state, 8, y0 + 2, 2, 2, "winch|line|use");
		b.set(12, y0 + 1, -4, flesh);
		b.set(12, y0 + 2, -4, LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		Story.sign(b, 12, y0 + 2, -5, Direction.SOUTH, "клапан", "(плавець)");
		Treasures.recvAt(b, state, 12, y0 + 2, -4, 3, "use|bind|strap");
		Treasures.recvAt(b, state, 15, y0 + 3, 0, 4, "winch|line|use|strap");
		state.putInt("Window", 300);
		state.putInt("WindowFrom", 3);
		state.putString("Fail", "Сом ковтнув — волосінь знову натяглася, клапан зісковзнув. Почни з лебідки.");
		// піднесений уламок для стрибка на хвилі
		b.set(10, y0 + 1, -2, SPRUCE_PLANKS.defaultBlockState());
		b.set(10, y0 + 2, -2, SPRUCE_PLANKS.defaultBlockState());
		state.putLong("Raft", b.world(10, y0 + 3, -2).asLong());
		state.putLong("Water0", b.world(7, y0 + 1, -6).asLong());
		state.putLong("Water1", b.world(16, y0 + 1, 6).asLong());
		state.putInt("Need", 5);
	}

	// ================================================================ розмови

	private static void talk(SettlerEntity e, ServerPlayer p, String role) {
		ServerLevel level = p.serverLevel();
		int st = Quests.isActive(p, Quest.CATFISH) ? Quests.step(p, Quest.CATFISH) : Quests.isDone(p, Quest.CATFISH) ? 99 : -1;
		CompoundTag d = data(p);
		switch (role) {
			case "catfish_boatman" -> {
				if (st == 0) {
					int c = Integer.bitCount(d.getInt("Clues"));
					if (c >= 4 && !d.getBoolean("Map")) {
						Story.say(p, e, "Значить, не байки... Вир, слід, весло — усе біля східної затоки, де глибоко. Ось карта вирів, Гнат сам малював. "
								+ "Човна дам — якщо свій маєш, бери свій. Тільки обережно: як вода закрутиться — греби до берега.", List.of(Story.opt("Візьму карту й човна", () -> {
									d.putBoolean("Map", true);
									ItemStack map = new ItemStack(Items.PAPER);
									map.setHoverName(Component.literal("Карта річкових вирів"));
									Story.give(p, map);
									Story.give(p, new ItemStack(Items.SPRUCE_BOAT));
									CompoundTag s = Story.state(level, POOL);
									Story.step(p, Quest.CATFISH, 1, s == null ? null : BlockPos.of(s.getLong("Bay")));
									Story.note(p, "Карта вирів: найглибше місце — у східній затоці. Пливи туди човном.");
								})));
						return;
					}
					Story.say(p, e, "Гнат вийшов удосвіта і не вернувся. Розпитай людей, огляни берег. Дід Охрім, звісно, набреше — та й правда десь між його брехнями. ("
							+ c + "/4)", List.of(Story.bye()));
					return;
				}
				if (st == 1) {
					Story.say(p, e, "Човна загубив? Бери ще одного — у нас їх на березі, як гною.", List.of(Story.opt("Дай ще човна", () -> Story.give(p, new ItemStack(Items.SPRUCE_BOAT))),
							Story.bye()));
					return;
				}
				Story.say(p, e, st == 99 ? "Гнат вернувся! Тепер його не переслухаєш." : st >= 5 ? "Живий! Обоє живі! А де ж човен?.. Хай йому." : "Пливи до затоки.", List.of(Story.bye()));
			}
			case "catfish_teller" -> {
				if (st == 5) {
					Story.say(p, e, "Проковтнув, кажеш? І виплюнув? Ет, то ще невеликий був. От торік я бачив сома — той цілу корчму ковтнув, разом із шинкарем і бочкою! "
							+ "А шинкар потім зсередини пиво продавав.", List.of(Story.opt("Ну-ну, діду...", () -> {
								CompoundTag s = Story.state(level, POOL);
								ItemStack rod = new ItemStack(Items.FISHING_ROD);
								rod.enchant(Enchantments.FISHING_LUCK, 2);
								rod.enchant(Enchantments.FISHING_SPEED, 1);
								rod.setHoverName(Component.literal("Гнатова вудка"));
								Story.give(p, rod);
								Story.give(p, new ItemStack(Items.COD, 6));
								d.putBoolean("Friend", true);
								Story.note(p, "Гнатів секрет наживки: хліб із медом і трохи глини — щоб пахло берегом. Рибалки тепер тебе шанують. "
										+ "А на дні плеса є схованка, яку Гнат тепер не боїться показати.");
								if (s != null)
									s.putBoolean("StashOpen", true);
								Story.finish(p, Quest.CATFISH, "S", 175, "Сома звільнено від гака; Гната повернуто; сом тепер мирний велетень плеса.");
							})));
					return;
				}
				if (st == 0) {
					Story.say(p, e, "Сом? Аякже! Біля млина, на мілині, ковтнув човна з веслами, кошик, обід, а тоді ще й мірошникового цапа! Отакенний, як хата!",
							List.of(Story.opt("Біля млина, кажете?..", () -> clue(p, 1, "байка діда Охріма: «біля млина, на мілині» — там же мілко, сом би не пройшов"))));
					return;
				}
				Story.say(p, e, st == 99 ? "Сома бачив учора — кивнув мені вусом! Слово честі. А розміром — як церква." : "Я тобі ще не розповідав, як сом ковтнув весілля?", List.of(Story.bye()));
			}
			case "catfish_witness1" -> {
				Story.say(p, e, "Я перевожу людей щодня. Того ранку бачила Гнатів човен біля східної затоки, де глибоко. А потім вода там закрутилася, як у млиновому колесі.",
						List.of(Story.opt("Східна затока. Запам'ятаю", () -> clue(p, 2, "перевізниця: човен бачили біля східної затоки, вода закрутилася"))));
			}
			case "catfish_witness2" -> {
				Story.say(p, e, "Я корів пас! Бачив спину — ось така, як дорога, чорна. І вуса! Він на сході пірнув, де очерет поламаний.",
						List.of(Story.opt("Дякую, Юрку", () -> clue(p, 4, "пастушок: чорна спина й вуса на сході, де поламаний очерет"))));
			}
			case "catfish_witness3" -> {
				Story.say(p, e, "Біля мого млина? Та там по коліно! Охрім завжди все переплутає. Я того ранку нічого не бачив, лише чув — плюснуло так, що аж колесо стало.",
						List.of(Story.bye()));
			}
			case "catfish_fisher" -> {
				if (st == 2) {
					Story.say(p, e, "О! Гості! Сідай, сідай. Я тут... ну, спостерігаю. Наукова, так би мовити, робота. Ще тиждень — і я б сам виплив. Може, два. "
							+ "Він, бачиш, не злий: у горлі в нього гак засів, ось і ковтає все підряд, бідака. Але спершу — весло. Моє весло он у складці затиснуло. Без весла нікуди.",
							List.of(Story.opt("Тягнімо весло разом", () -> {
								Story.step(p, Quest.CATFISH, 3, null);
								Story.hint(p, "Гнат упирається в складку. Тягни весло (ПКМ).");
							})));
					return;
				}
				if (st == 3 || st == 4) {
					Story.say(p, e, st == 3 ? "Тягни, тягни! Я тримаю... морально." : "Гак у горлі. Спершу лебідкою послаб волосінь, тоді клапан застопори, і вже тоді тягни. "
							+ "Як ковтне — все наново. Я б сам, але в мене... спина.", List.of(Story.bye()));
					return;
				}
				Story.say(p, e, st == 99 ? "Я його тепер «Сомко» звушу. Ні, звучу. Ну, ти зрозумів." : "Ніколи не був у сома всередині. Ну, тепер був.", List.of(Story.bye()));
			}
			default -> Story.say(p, e, "...", List.of(Story.bye()));
		}
	}

	static void clue(ServerPlayer p, int bit, String what) {
		if (!Quests.isActive(p, Quest.CATFISH) || Quests.step(p, Quest.CATFISH) != 0)
			return;
		CompoundTag d = data(p);
		if ((d.getInt("Clues") & bit) != 0)
			return;
		d.putInt("Clues", d.getInt("Clues") | bit);
		int n = Integer.bitCount(d.getInt("Clues"));
		Story.note(p, "Записник: " + what + " (" + n + "/4).");
		if (n >= 4)
			Story.note(p, "Досить фактів: не біля млина, а в глибокій східній затоці. Повернися до човняра Петра.");
	}

	@SubscribeEvent
	public static void inspect(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag s = Story.anchored(level, POOL) ? Story.state(level, POOL) : null;
		if (s == null)
			return;
		BlockPos at = event.getPos();
		if (at.equals(BlockPos.of(s.getLong("Oar")))) {
			clue(p, 8, "уламок весла з Гнатовим тавром — розщеплений, наче його перекусили");
			event.setCanceled(true);
		} else if (at.distSqr(BlockPos.of(s.getLong("Track"))) <= 4) {
			clue(p, 16, "у мулі — слід, ширший за віз: щось велике виповзало на мілину й сповзало у глибоку затоку");
			event.setCanceled(true);
		} else if (at.equals(BlockPos.of(s.getLong("Stash"))) && !s.getBoolean("StashOpen") && !p.isCreative()) {
			Story.hint(p, "Скриня примерзла до мулу — без Гнатового слова не відкрити.");
			event.setCanceled(true);
		}
	}

	// ================================================================ сом: силует, вир, погоня, ковтання; після квесту — мирний велетень

	static ElderGuardian fish(ServerLevel level, CompoundTag s) {
		if (s.hasUUID("Fish") && level.getEntity(s.getUUID("Fish")) instanceof ElderGuardian f)
			return f;
		return null;
	}

	static ElderGuardian spawnFish(ServerLevel level, CompoundTag s, Vec3 at) {
		ElderGuardian f = fish(level, s);
		if (f != null)
			return f;
		f = StoryTales.spawnTale(level, EntityType.ELDER_GUARDIAN, "catfish", "Сом", at);
		if (f == null)
			return null;
		f.setNoAi(true);
		f.setInvulnerable(true);
		f.setSilent(true);
		s.putUUID("Fish", f.getUUID());
		SettlementData.get(level).changed();
		return f;
	}

	/** Сом — не хижак: не насилає втоми, не б'ється. */
	@SubscribeEvent
	public static void calm(MobEffectEvent.Applicable event) {
		if (event.getEffectInstance().getEffect() == MobEffects.DIG_SLOWDOWN && event.getEntity() instanceof ServerPlayer p
				&& !p.serverLevel().getEntitiesOfClass(ElderGuardian.class, p.getBoundingBox().inflate(64), g -> StoryTales.isTale(g, "catfish")).isEmpty())
			event.setResult(Event.Result.DENY);
	}

	@SubscribeEvent
	public static void noHurt(LivingHurtEvent event) {
		if (StoryTales.isTale(event.getEntity(), "catfish"))
			event.setCanceled(true);
	}

	private static void watch(ServerPlayer p) {
		if (!Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag s = Story.anchored(level, POOL) ? Story.state(level, POOL) : null;
		if (s == null)
			return;
		int st = Quests.isActive(p, Quest.CATFISH) ? Quests.step(p, Quest.CATFISH) : Quests.isDone(p, Quest.CATFISH) ? 99 : -1;
		BlockPos bay = BlockPos.of(s.getLong("Bay")), deep = BlockPos.of(s.getLong("Deep"));
		CompoundTag d = data(p);
		if (st == 1)
			chase(p, level, s, d, bay, deep);
		if ("gut".equals(StoryTales.pocket(p)))
			inside(p, level, s, st);
		// мирний велетень: зрідка виринає вдень, коли поруч хтось є
		if (st == 99 && p.tickCount % 20 == 0 && Story.hdist(p, bay) < 40 && !level.isNight()) {
			ElderGuardian f = fish(level, s);
			if (f == null && level.random.nextInt(60) == 0)
				f = spawnFish(level, s, Vec3.atCenterOf(deep));
			if (f != null) {
				int age = f.tickCount;
				double up = Math.sin(age / 80.0);
				f.setPos(deep.getX() + .5 + Math.cos(age / 120.0) * 5, deep.getY() + 2.5 + up * 3, deep.getZ() + .5 + Math.sin(age / 120.0) * 4);
				if (up > .95 && age % 40 == 0)
					level.sendParticles(ParticleTypes.SPLASH, f.getX(), bay.getY() + 1, f.getZ(), 60, 2, .3, 2, .1);
				if (age > 1000)
					f.discard();
			}
		}
	}

	/** Акт 2: вир і силует під човном, коротка погоня; результат — сом заковтує човен разом із гравцем. */
	private static void chase(ServerPlayer p, ServerLevel level, CompoundTag s, CompoundTag d, BlockPos bay, BlockPos deep) {
		boolean boat = p.getVehicle() instanceof Boat;
		ElderGuardian f = fish(level, s);
		int t = d.getInt("Chase");
		if (!boat || Story.hdist(p, bay) > 18) {
			if (t > 0 && f != null) {
				f.discard();
				Story.hint(p, "Вода заспокоїлася. Сом пішов углиб... Повернись до затоки човном.");
			}
			d.putInt("Chase", 0);
			return;
		}
		d.putInt("Chase", ++t);
		if (t == 1) {
			Story.hint(p, "Вода під човном починає вирувати...");
			level.playSound(null, p.blockPosition(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.AMBIENT, 1.5F, .6F);
		}
		// вир
		for (int i = 0; i < 6; i++) {
			double a = (t * .4 + i) % (Math.PI * 2), r = 2 + i * .7;
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, bay.getX() + .5 + Math.cos(a) * r, bay.getY() + .8, bay.getZ() + .5 + Math.sin(a) * r, 2, .1, .1, .1, .02);
		}
		if (t == 40) {
			f = spawnFish(level, s, Vec3.atCenterOf(deep).add(-6, 0, 0));
			Story.hint(p, "Під човном пройшов величезний темний силует. Довший за човен утроє.");
		}
		if (f != null) {
			// силует кружляє, далі піднімається просто до човна — від нього не втечеш, хоч і можна гребти
			Vec3 target = p.position().add(0, -3.2 + Math.min(2.6, (t - 40) / 50.0), 0);
			Vec3 step = target.subtract(f.position());
			double speed = t < 120 ? .15 : .45;
			if (step.length() > speed)
				step = step.normalize().scale(speed);
			f.setPos(f.getX() + step.x, f.getY() + step.y, f.getZ() + step.z);
			f.setYRot((float) Math.toDegrees(Math.atan2(-step.x, step.z)));
			if (t == 120) {
				Story.hint(p, "Він виринає! Греби!");
				level.playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 1.5F, .4F);
			}
			if (t > 130 && f.distanceTo(p) < 4.5 || t > 260) {
				level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 1, p.getZ(), 200, 2.5, .8, 2.5, .3);
				level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 2F, .5F);
				Entity v = p.getVehicle();
				p.stopRiding();
				if (v != null)
					v.discard();
				f.discard();
				s.remove("Fish");
				d.putInt("Chase", 0);
				Story.step(p, Quest.CATFISH, 2, null);
				StoryTales.enter(p, "gut", BlockPos.of(s.getLong("GutEntry")), BlockPos.of(s.getLong("SafeBay")));
				Story.note(p, "Пащека зімкнулася над човном — темрява, плюскіт, запах намулу. Ти живий. Ти в черевах сома. Десь попереду — чийсь голос...");
				SettlementData.get(level).changed();
			}
		}
	}

	/** Нутро: ковтальні рухи відкривають проходи; повороти тіла хитають; хвиля після гака. */
	private static void inside(ServerPlayer p, ServerLevel level, CompoundTag s, int st) {
		long now = level.getGameTime();
		long phase = now % 360;
		// ковтальний рух: перегородки розкриваються на кілька секунд
		if (p.tickCount % 10 == 0) {
			boolean open = phase < 110;
			boolean second = Quests.step(p, Quest.CATFISH) >= 4;
			throat(level, s, "Throat1", open || (s.getInt("Got") & 1) != 0);
			throat(level, s, "Throat2", second && open);
		}
		if (phase == 0) {
			level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.HOSTILE, 2F, .3F);
			Story.hint(p, "Сом ковтнув — складки розійшлися. Проходь, поки відкрито!");
		}
		// поворот тіла: нахил і течія
		if (phase == 200) {
			level.playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_FLOP, SoundSource.HOSTILE, 1.5F, .4F);
			p.setDeltaMovement(p.getDeltaMovement().add(level.random.nextBoolean() ? .4 : -.4, .1, 0));
			p.hurtMarked = true;
		}
		// повітря: не задихаєшся від сюжету
		if (p.getAirSupply() < p.getMaxAirSupply() && p.tickCount % 20 == 0)
			p.setAirSupply(Math.min(p.getMaxAirSupply(), p.getAirSupply() + 60));
		// Гнат іде слідом
		if (st >= 3 && p.tickCount % 20 == 0)
			for (SettlerEntity g : level.getEntitiesOfClass(SettlerEntity.class, p.getBoundingBox().inflate(30), x -> Story.owns(x) && Story.role(x).equals("catfish_fisher")))
				if (g.distanceTo(p) > 4) {
					Story.setHome(g, p.blockPosition());
					g.getNavigation().moveTo(p, 1);
				}
		// хвиля після гака: стрибнути на піднесений уламок
		if (s.getBoolean("Wave")) {
			BlockPos raft = BlockPos.of(s.getLong("Raft"));
			long wt = now - s.getLong("WaveAt");
			if (wt % 20 == 0)
				level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 40, 3, .2, 3, .2);
			if (p.blockPosition().distSqr(raft) <= 2 && p.onGround()) {
				s.remove("Wave");
				spit(p, level, s);
			} else if (wt > 0 && wt % 300 == 0) {
				p.setDeltaMovement(-.8, .4, 0);
				p.hurtMarked = true;
				Story.hint(p, "Хвиля збила тебе! Наступна — за хвилину. Стрибай на піднесений уламок, коли вода підніме тебе.");
			}
			if (wt % 300 < 80)
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.LEVITATION, 10, 0, false, false));
		}
	}

	private static void throat(ServerLevel level, CompoundTag s, String key, boolean open) {
		for (long q : s.getLongArray(key)) {
			BlockPos b = BlockPos.of(q);
			if (!level.isLoaded(b))
				continue;
			BlockState now = level.getBlockState(b);
			if (open && now.is(RED_TERRACOTTA))
				level.setBlock(b, AIR.defaultBlockState(), 3);
			else if (!open && now.isAir() && level.getEntitiesOfClass(Entity.class, new AABB(b)).isEmpty())
				level.setBlock(b, RED_TERRACOTTA.defaultBlockState(), 3);
		}
	}

	/** Гак витягнуто — сом здригається, піднімається хвиля. */
	private static void hookOut(ServerLevel level, CompoundTag s, ServerPlayer p) {
		level.playSound(null, p.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 2F, .6F);
		level.playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 2F, .8F);
		Story.give(p, new ItemStack(Items.TRIPWIRE_HOOK));
		s.putBoolean("Wave", true);
		s.putLong("WaveAt", level.getGameTime());
		BlockPos a = BlockPos.of(s.getLong("Water0")), z = BlockPos.of(s.getLong("Water1"));
		for (BlockPos q : BlockPos.betweenClosed(a, z))
			if (level.getBlockState(q).isAir() && (q.getX() + q.getZ()) % 3 == 0)
				level.setBlock(q, WATER.defaultBlockState(), 3);
		Story.note(p, "Гак вийшов! Сом здригнувся всім тілом — і з горла піднялася хвиля. Стрибай на піднесений уламок, коли вода тебе підкине!");
	}

	/** Виверження: сом виринає й випльовує гравця, рибалку й частину човна в тиху затоку. */
	private static void spit(ServerPlayer p, ServerLevel level, CompoundTag s) {
		BlockPos safe = BlockPos.of(s.getLong("SafeBay"));
		BlockPos shore = BlockPos.of(s.getLong("Shore"));
		for (SettlerEntity g : level.getEntitiesOfClass(SettlerEntity.class, p.getBoundingBox().inflate(40), x -> Story.owns(x) && Story.role(x).equals("catfish_fisher")))
			g.discard();
		StoryTales.leave(p, safe);
		p.setDeltaMovement(0, .9, 0);
		p.hurtMarked = true;
		level.sendParticles(ParticleTypes.SPLASH, safe.getX() + .5, safe.getY() + 1, safe.getZ() + .5, 300, 3, 1, 3, .4);
		level.playSound(null, safe, SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 2F, .4F);
		ElderGuardian f = spawnFish(level, s, Vec3.atCenterOf(safe).add(4, -2, 0));
		StoryTales.later(level, 100, () -> {
			if (f != null)
				f.discard();
			s.remove("Fish");
		});
		SettlerEntity g = Story.actor(level, "catfish_fisher", "Рибалка Гнат", Profession.FISHER, false, true, shore.offset(1, 0, 2));
		if (g != null)
			g.say("Тьху! Ну, дякую, що підвіз, рибко!");
		net.minecraft.world.item.Item[] wreck = {Items.SPRUCE_PLANKS, Items.STICK, Items.SPRUCE_SLAB, Items.BOWL, Items.SALMON};
		for (int i = 0; i < wreck.length; i++) {
			ItemEntity it = new ItemEntity(level, safe.getX() + .5 + i - 2, safe.getY() + 1, safe.getZ() + 1.5, new ItemStack(wreck[i], 1 + i % 3));
			level.addFreshEntity(it);
		}
		Story.step(p, Quest.CATFISH, 5, shore);
		Story.note(p, "Сом виринув і виплюнув тебе, Гната й півчовна в тиху затоку. Тоді повів вусом — без гака, спокійно — і пішов углиб. Розкажи все дідові Охріму.");
		SettlementData.get(level).changed();
	}
}
