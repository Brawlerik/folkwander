package net.mcreator.mythologyolenchik.settlement;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * «Вій» (за Гоголем; деталі — ігрова версія). Дяк розповідає історію; Хома в шинку відмовляється, доки не побачить
 * останньої волі панночки зі столу сотника; дві ночі в колі над домовиною; у скрині панночки — подвійне дно з листами
 * «Того, що під землею»; після другої ночі Хома просить оглянути катакомби (дзвони, дзеркала, костниця); третя ніч —
 * бій із Вієм (ViyFight) і три фінали: трагедія, заслона зі службовим ходом, угода.
 */
final class ViyStory {
	static final int TALK = 197, CHOICE = 198;
	static final int TRAGEDY = 1, RESCUE = 2, PACT = 3;
	private static final String SITE = "ViyVillage2", STORY = "ViyStory2";
	private static final String KHOMA = "Khoma", SOTNYK = "Sotnyk", DYAK = "Dyak", PANNOCHKA = "PannochkaGhost";
	static final String PANNOCHKA_TAG = "ViyPannochka";
	static final String WILL = "Остання воля";
	static final int KHOMA_STEP = 0, LETTER = 1, PROOF = 2, NIGHT1 = 3, CHEST = 4, NIGHT2 = 5, CATACOMBS = 6, PREPARE = 7, NIGHT3 = 8, AFTER = 9;
	private static final int[] NIGHT_LENGTH = {0, 62, 80};
	private static final int SHOW_WILL = 1;

	private ViyStory() {
	}

	// ================================================================== вибір села

	static boolean eligible(Settlement village) {
		if (village.city() || village.inn() || village.culture.shrine != Culture.Shrine.BAROQUE
				|| village.mystery == Mystery.UPYR || village.mystery == Mystery.SUSPECT)
			return false;
		return ViyChurch.is(church(village)) && manorIndex(village) >= 0 && village.find(BuildingType.TAVERN) >= 0;
	}

	static @Nullable Building church(Settlement village) { return village.building(village.find(BuildingType.SHRINE)); }

	static int manorIndex(Settlement village) {
		for (int i = 0; i < village.buildings.size(); i++)
			if (ViyManor.is(village.buildings.get(i)))
				return i;
		return -1;
	}

	static @Nullable Building manor(Settlement village) {
		int i = manorIndex(village);
		return i < 0 ? null : village.building(i);
	}

	private static CompoundTag story(Settlement village) { return village.extra.getCompound(STORY); }

	private static boolean selected(Settlement village, SettlementData data) {
		return data.global.contains(SITE) && data.global.getInt(SITE) == village.id && village.extra.contains(STORY);
	}

	static @Nullable Settlement site(SettlementData data) {
		return data.global.contains(SITE) ? data.byId(data.global.getInt(SITE)) : null;
	}

	/** Стан бою третьої ночі (для ViyFight), або null, якщо бою зараз немає. */
	static @Nullable CompoundTag fightState(SettlementData data) {
		Settlement village = site(data);
		if (village == null || !selected(village, data))
			return null;
		CompoundTag state = story(village);
		return state.getBoolean("Called") && state.getInt("Run") == 3 ? state : null;
	}

	/** Стан будь-якої нічної варти, або null. */
	static @Nullable CompoundTag nightState(SettlementData data) {
		Settlement village = site(data);
		if (village == null || !selected(village, data))
			return null;
		CompoundTag state = story(village);
		return state.getBoolean("Called") ? state : null;
	}

	private static boolean create(ServerLevel level, Settlement village, SettlementData data) {
		Building church = church(village);
		if (church == null || !level.isLoaded(ViyChurch.ring(church)) || !ViyCatacombs.build(level, church, village.seed))
			return false;
		GraveBlocks.Coffin.place(level, ViyChurch.coffinHead(church), ViyChurch.inward(church), false);
		CompoundTag state = new CompoundTag();
		state.putLong("NightDay", Long.MIN_VALUE);
		state.putBoolean("Crypt", true);
		village.extra.put(STORY, state);
		data.global.putInt(SITE, village.id);
		data.changed();
		return true;
	}

	// ================================================================== налагодження

	static String prepareDebug(ServerPlayer player, Settlement village, SettlementData data) {
		if (selected(village, data))
			return "Осередок Вія вже існує в " + village.name + ". Почни з дяка в церкві.";
		if (data.global.contains(SITE))
			return "Осередок Вія вже створено в іншому селі цього світу.";
		if (!eligible(village))
			return "Потрібне наддніпрянське село з великою бароковою церквою, сотницьким маєтком і шинком (цвинтарна таємниця — з іншого села). Згенеруй нове село.";
		return create(player.serverLevel(), village, data)
				? "Осередок Вія створено в " + village.name + ". Почни з розмови з дяком біля церкви."
				: "Під церквою поки немає придатної завантаженої ділянки для катакомб.";
	}

	static String debugState(Settlement village) {
		CompoundTag state = story(village);
		int outcome = state.getInt("Outcome");
		if (outcome > 0)
			return "фінал " + (outcome == RESCUE ? "«заслона»" : outcome == PACT ? "«угода»" : "«трагедія»");
		return "ніч " + Math.max(0, state.getInt("Run")) + (state.getBoolean("Called") ? " (триває, " + state.getInt("Seconds") + " с)" : "")
				+ (state.getBoolean("Done1") ? " · 1✔" : "") + (state.getBoolean("Done2") ? " · 2✔" : "")
				+ (state.getBoolean("Bells") ? " · дзвони" : "") + (state.getBoolean("Mirrors") ? " · дзеркала" : "")
				+ (state.getBoolean("Ossuary") ? " · костниця" : "");
	}

	static @Nullable BlockPos debugSpot(Settlement village) {
		Building church = church(village);
		return church == null ? null : church.door();
	}

	static String resetDebug(ServerPlayer player, SettlementData data) {
		Settlement village = site(data);
		if (village == null)
			return "Квест Вія ще не прив'язано до села.";
		ServerLevel level = player.serverLevel();
		CompoundTag old = story(village);
		Building church = church(village);
		endNight(level, church, old);
		if (church != null) {
			ViyChurch.shutter(level, church, false);
			restoreBell(level, church, old);
			for (int i = 0; i < ViyChurch.PARTITIONS.length; i++)
				ViyChurch.partition(level, church, i, true);
		}
		CompoundTag state = new CompoundTag();
		state.putLong("NightDay", Long.MIN_VALUE);
		for (String k : new String[] {KHOMA, SOTNYK, DYAK})
			if (old.hasUUID(k))
				state.putUUID(k, old.getUUID(k));
		for (String k : new String[] {"Crypt", "Bells", "Mirrors", "Ossuary"})
			if (old.getBoolean(k))
				state.putBoolean(k, true);
		village.extra.put(STORY, state);
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
			Quests.reset(p, Quest.VIY);
		data.changed();
		return "Квест Вія в " + village.name + " скинуто для всіх гравців (розгадані загадки катакомб лишилися розгаданими).";
	}

	// ================================================================== такт

	static void tick(ServerLevel level, Settlement village, SettlementData data, int seconds) {
		if (level.dimension() != Level.OVERWORLD)
			return;
		if (!selected(village, data)) {
			if (data.global.contains(SITE) || seconds % 30 != 0 || !eligible(village)
					|| Math.floorMod(village.seed ^ 0x4313L, 4) != 0 || !create(level, village, data))
				return;
		}
		CompoundTag state = story(village);
		Building church = church(village);
		if (church == null || !level.isLoaded(ViyChurch.ring(church)))
			return;
		if (seconds % 5 == 0) {
			ensureActor(level, village, state, data, KHOMA, village.find(BuildingType.TAVERN), Profession.TEACHER, "Хома Брут", false);
			ensureActor(level, village, state, data, SOTNYK, manorIndex(village), Profession.FARMER, "Сотник Явтух", true);
			ensureActor(level, village, state, data, DYAK, village.find(BuildingType.SHRINE), Profession.TEACHER, "Дяк Пилип", true);
		}
		if (state.getInt("Outcome") > 0) {
			tickAftermath(level, village, church, state, data);
			return;
		}
		tickNight(level, village, church, state, data);
	}

	private static void ensureActor(ServerLevel level, Settlement village, CompoundTag state, SettlementData data,
			String role, int index, Profession job, String name, boolean elder) {
		if (state.hasUUID(role) || index < 0)
			return;
		Building building = village.building(index);
		if (building == null || !level.isPositionEntityTicking(building.door()))
			return;
		SettlerEntity entity = Growth.spawnResident(level, village, index, job, false, false, elder, name, 0, level.random);
		if (entity != null) {
			state.putUUID(role, entity.getUUID());
			data.changed();
		}
	}

	static boolean needed(Settlement village, UUID actor) {
		CompoundTag state = story(village);
		if (state.getInt("Outcome") != 0)
			return false;
		for (String k : new String[] {KHOMA, SOTNYK, DYAK})
			if (state.hasUUID(k) && state.getUUID(k).equals(actor))
				return true;
		return false;
	}

	private static boolean role(CompoundTag state, SettlerEntity actor, String role) {
		return state.hasUUID(role) && state.getUUID(role).equals(actor.getUUID());
	}

	private static @Nullable SettlerEntity actor(ServerLevel level, CompoundTag state, String role) {
		if (!state.hasUUID(role))
			return null;
		return level.getEntity(state.getUUID(role)) instanceof SettlerEntity v && v.isAlive() ? v : null;
	}

	private static boolean inStory(ServerPlayer player) { return Quests.isActive(player, Quest.VIY); }

	private static int step(ServerPlayer player) { return Quests.step(player, Quest.VIY); }

	// ================================================================== розмови

	static void options(ServerPlayer player, SettlerEntity actor, Settlement village, SettlementData data, ListTag options) {
		if (!selected(village, data) || actor.child() || actor.isWanderer())
			return;
		CompoundTag state = story(village);
		if (role(state, actor, DYAK))
			Services.opt(options, state.getInt("Outcome") > 0 ? "Що тепер буде з церквою" : "Про панночку й бурсака Хому", TALK);
		else if (role(state, actor, KHOMA)) {
			Services.opt(options, "Про читання над панночкою", TALK);
			if (inStory(player) && step(player) == PROOF && ViyCatacombs.has(player, WILL))
				Services.opt(options, "Показати лист «" + WILL + "»", CHOICE, SHOW_WILL);
		} else if (role(state, actor, SOTNYK))
			Services.opt(options, "Про доньку", TALK);
	}

	static String talk(ServerPlayer player, SettlerEntity actor, Settlement village, SettlementData data) {
		if (!selected(village, data))
			return "Не знаю, про що йдеться.";
		CompoundTag state = story(village);
		int step = inStory(player) ? step(player) : -1;
		if (role(state, actor, DYAK))
			return dyak(player, village, state, data, step);
		if (role(state, actor, SOTNYK))
			return sotnyk(state, step);
		if (role(state, actor, KHOMA))
			return khoma(player, village, state, data, step);
		return "Поговори з дяком Пилипом біля церкви.";
	}

	private static String dyak(ServerPlayer player, Settlement village, CompoundTag state, SettlementData data, int step) {
		int outcome = state.getInt("Outcome");
		if (Quests.isDone(player, Quest.VIY) || outcome > 0 && step < 0)
			return switch (outcome) {
				case RESCUE -> "Заслону підняли, церкву освятили наново. Хома, кажуть, п'є в Києві й божиться, що нічого не бачив.";
				case PACT -> "Дзвін мовчить. Так написано в тій угоді, і так буде, поки не мине строк.";
				default -> "Хому поховали за огорожею. У церкві ніхто більше не править — бур'ян уже до дверей.";
			};
		if (step < 0) {
			if (Quests.start(player, Quest.VIY))
				Quests.setHome(player, Quest.VIY, village.center);
			return "Сідай, послухай. Сотникова дочка повернулася з прогулянки до світу побита й до ранку вмерла. Перед смертю сказала одне: "
					+ "«Хай три ночі читає наді мною бурсак Хома Брут». Люди шепочуть, що вона була відьмою: псарь Микита згорів, бо вона їздила на ньому верхи. "
					+ "Хома тепер сидить у шинку й присягається, що панночки не знав. Та він бреше: щось між ними в полі було. "
					+ "Сотник ладен ворота розібрати, аби виконати її волю. Піди до шинку, умов бурсака. (Переказ — ігрова версія.)";
		}
		return switch (step) {
			case KHOMA_STEP -> "Хома в шинку. Без доказу він не повірить, що його кличуть саме по імені.";
			case LETTER -> "Панночка писала заповіт сама, на горищі в батьковім кабінеті. Пошукай на письмовому столі сотника, на другому поверсі маєтку.";
			case PROOF -> "Покажи лист Хомі. Її рука — не підробиш.";
			case NIGHT1, NIGHT2 -> "Чотири свічки довкола кола, кресало під рукою. Після десятої відкрий домовину. І з кола — ні ногою, хоч би хто кликав.";
			case CHEST -> "Вона вдень світлиці не покидала, все щось писала й ховала у скриню. Подивися, чи не має та скриня подвійного дна.";
			case CATACOMBS -> {
				if (!ViyCatacombs.has(player, ViyCatacombs.PSALTER)) {
					ViyCatacombs.give(player, ViyCatacombs.book(ViyCatacombs.PSALTER, "Дяк Пилип", ViyCatacombs.psalterText(village.seed)));
					yield "Хома хоче, щоб ти спустився під церкву? Візьми мій псалтир — на полях записано, як дзвонять на сполох. Люк за престолом, біля паламарської комори. Я відсуну засув.";
				}
				yield "Дзвони внизу піднімають ґрати. Порядок — у псалтирі.";
			}
			case PREPARE -> "Якщо знайдеш, як опустити заслону, — полагодь ворот. Якщо знайдеш давню угоду — бережи її. Третьої ночі прийде Сам.";
			case NIGHT3 -> "Ховайся від погляду: стовп, ніша, перегородка клиросу. Він сліпий, поки повіки опущені.";
			case AFTER -> {
				if (letters(state, player) < 3)
					yield "Загляни ще раз у скриню панночки. Хто писав їй — має й про кінець щось сказати.";
				yield finish(player, village, state, data);
			}
			default -> "Господи, помилуй.";
		};
	}

	private static String sotnyk(CompoundTag state, int step) {
		if (state.getInt("Outcome") > 0)
			return state.getInt("Outcome") == TRAGEDY ? "Не вберегли ні її, ні бурсака. Іди собі, добрий чоловіче." : "Хай спочиває. Я заплатив, що обіцяв, і більше нічого не хочу знати.";
		if (step < 0)
			return "Дочку мою поховати не дають, поки бурсак не відчитає. Говори з дяком, я про це не можу.";
		return step < NIGHT1 ? "Я не ліз у її кабінет. Шукай, що треба, — двері відчинені." : "Червінців насиплю, скільки забажає бурсак. Тільки виконайте її волю.";
	}

	private static String khoma(ServerPlayer player, Settlement village, CompoundTag state, SettlementData data, int step) {
		if (state.getInt("Outcome") == RESCUE)
			return "Ти мене вивів через ту залізну дірку. Ставлю горілку, скільки влізе. Тільки про церкву не питай.";
		if (step < 0)
			return "Я бурсак, мене до науки посилали, а не до мерців. Іди собі.";
		return switch (step) {
			case KHOMA_STEP -> {
				Quests.reach(player, Quest.VIY, LETTER);
				yield "Я? Читати над сотниковою дочкою? Та я її й не бачив ніколи! Хай покажуть, де вона мене кликала, — тоді й поговоримо. Без папірця не піду.";
			}
			case LETTER -> "Кажу ж: доки не побачу, що вона справді мене кликала, з шинку ні кроку.";
			case PROOF -> ViyCatacombs.has(player, WILL) ? "Що там у тебе? Покажи." : "Ну? Де той лист?";
			case NIGHT1 -> "Свічки, крейда, домовина. Після десятої. Ти будеш поруч, правда?";
			case CHEST -> "Вона ходила колом, а коло її не пустило. Та знаєш... вона кликала мене, мов знала давно. Звідки?";
			case NIGHT2 -> "Друга ніч. Чую, хтось шкрябає під вікнами. Стережи коло.";
			case CATACOMBS -> "Під підлогою стукало всю ніч. Злізь у катакомби, поки я читаю псалми. Дяк дасть свій псалтир.";
			case PREPARE -> "Якщо там є хоч якийсь вихід — заслона чи двері, — скажи мені. Третьої ночі прийде той, кого вона кличе.";
			case NIGHT3 -> "Після десятої. Я вже не піду звідси, хоч би що.";
			default -> state.getInt("Outcome") == PACT ? "Ми живі, а дзвін мовчить. Не знаю, чи добра то ціна." : "Хома читає...";
		};
	}

	static String choose(ServerPlayer player, SettlerEntity speaker, Settlement village, SettlementData data, int arg) {
		if (!selected(village, data))
			return "Не знаю, про що йдеться.";
		CompoundTag state = story(village);
		if (arg == SHOW_WILL && role(state, speaker, KHOMA) && inStory(player) && step(player) == PROOF && ViyCatacombs.has(player, WILL)) {
			Quests.reach(player, Quest.VIY, NIGHT1);
			return "«Хай над моїм тілом читає Хома Брут»... Її рука. Звідки вона знала моє ім'я?! Ну що ж. Назад дороги нема: після десятої я буду в церкві. "
					+ "Ти засвіти чотири свічки довкола кола й відкрий домовину. І стій зі мною в колі до перших півнів.";
		}
		return "Не зараз.";
	}

	// ================================================================== план Хоми

	static @Nullable SettlerEntity.Plan plan(ServerLevel level, Settlement village, SettlerEntity actor) {
		if (!village.extra.contains(STORY))
			return null;
		CompoundTag state = story(village);
		if (!role(state, actor, KHOMA) || !state.getBoolean("Called") || !night(level))
			return null;
		Building church = church(village);
		if (church == null)
			return null;
		BlockPos ring = ViyChurch.ring(church);
		if (state.getBoolean("Sealed"))
			return new SettlerEntity.Plan(ViyChurch.at(church, 12, 1, 23), SettlerEntity.FEAR, 1.15F, Items.BOOK, false, false);
		if (state.getBoolean("Lured"))
			return new SettlerEntity.Plan(ViyChurch.entrance(church), SettlerEntity.IDLE, .55F, Items.BOOK, false, false);
		int action = actor.blockPosition().closerThan(ring, 2.5) ? SettlerEntity.PRAY : SettlerEntity.IDLE;
		return new SettlerEntity.Plan(ring, action, .9F, Items.BOOK, false, false);
	}

	// ================================================================== блоки

	/** Домовина: її відкриття починає ніч. */
	public static boolean coffin(ServerPlayer player, BlockPos head, boolean open) {
		SettlementData data = SettlementData.get(player.serverLevel());
		Settlement village = site(data);
		if (village == null || !selected(village, data))
			return false;
		Building church = church(village);
		if (church == null || !head.equals(ViyChurch.coffinHead(church)))
			return false;
		CompoundTag state = story(village);
		if (state.getInt("Outcome") > 0) {
			hint(player, "Домовину забили цвяхами. Хай спочиває.");
			return true;
		}
		if (state.getBoolean("Called")) {
			hint(player, "Не чіпай її, поки читають!");
			return true;
		}
		int step = inStory(player) ? step(player) : -1;
		int night = step == NIGHT1 ? 1 : step == NIGHT2 ? 2 : step == NIGHT3 || step == PREPARE ? 3 : 0;
		if (night == 3 && !state.getBoolean("Bells")) {
			hint(player, "Спершу оглянь катакомби, як просив Хома.");
			return true;
		}
		if (night == 0) {
			hint(player, step < 0 ? "Домовина сотникової дочки. Поговори з дяком." : step < NIGHT1 ? "Без читця її не відкривають." : "Ще не час.");
			return true;
		}
		startNight(player, village, church, state, data, night);
		return true;
	}

	static boolean use(ServerPlayer player, BlockPos at, SettlementData data) {
		Settlement village = site(data);
		if (village == null || !selected(village, data))
			return false;
		Building church = church(village);
		if (church == null)
			return false;
		CompoundTag state = story(village);
		ServerLevel level = player.serverLevel();
		int step = inStory(player) ? step(player) : -1;
		// службові двері під час бою
		BlockPos service = ViyChurch.serviceDoor(church);
		if (at.equals(service) || at.equals(service.above())) {
			if (state.getBoolean("Sealed") && !state.getBoolean("DoorOpen")) {
				state.putBoolean("DoorOpen", true);
				ViyFight.door(level, service, true);
				SettlerEntity khoma = actor(level, state, KHOMA);
				if (khoma != null) {
					khoma.say("Іду! Іду за тобою!");
					khoma.replanNow();
				}
				data.changed();
			} else if (!state.getBoolean("DoorOpen"))
				hint(player, "Паламарські двері замкнено зсередини на залізний засув.");
			return true;
		}
		// люк у катакомби
		if (at.equals(ViyChurch.hatch(church)) && level.getBlockState(at).getBlock() instanceof TrapDoorBlock
				&& !(state.getBoolean("Done2") && (step >= CATACOMBS || Quests.isDone(player, Quest.VIY)))) {
			hint(player, "Люк замкнено на засув. Дяк каже: «Не лізь туди без потреби».");
			return true;
		}
		if (state.getBoolean("Crypt") && ViyCatacombs.use(player, church, at, state, village.seed, data))
			return true;
		Building manor = manor(village);
		if (manor != null) {
			if (at.equals(ViyManor.desk(manor)))
				return desk(player, step);
			if (at.equals(ViyManor.chest(manor)) && player.isShiftKeyDown())
				return secret(player, state, step, data);
		}
		return false;
	}

	private static boolean desk(ServerPlayer player, int step) {
		if (step != LETTER && !(step == PROOF && !ViyCatacombs.has(player, WILL)))
			return false;
		ViyCatacombs.give(player, ViyCatacombs.book(WILL, "Панночка",
				"Батькові моєму, сотникові. Як помру, хай три ночі читає над моїм тілом бурсак Хома Брут, київської бурси філософ. Нікого іншого не кличте.",
				"Хай над моїм тілом читає Хома Брут. Він знає, за що."));
		player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, .9F);
		hint(player, "Серед рахунків — аркуш її рукою, зім'ятий і розгладжений наново.");
		Quests.reach(player, Quest.VIY, PROOF);
		return true;
	}

	private static int letters(CompoundTag state, ServerPlayer player) {
		return state.getCompound("Letters").getInt(player.getUUID().toString());
	}

	/** Shift+ПКМ по скрині панночки: подвійне дно. Після кожної ночі — новий лист. */
	private static boolean secret(ServerPlayer player, CompoundTag state, int step, SettlementData data) {
		if (step < CHEST)
			return false;
		int have = letters(state, player);
		int may = step >= AFTER ? 3 : step >= CATACOMBS ? 2 : 1;
		ServerLevel level = player.serverLevel();
		level.playSound(null, player.blockPosition(), SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, .7F, 1.4F);
		if (have >= may) {
			hint(player, "Подвійне дно скрині порожнє. Може, пізніше там щось з'явиться.");
			return true;
		}
		String[][] texts = {
				{"Панночці, в руки.", "Ти просила спокою — матимеш. Але мені потрібен бурсак: той, що бився з тобою в полі й не впав. Назви його ім'я перед смертю, "
						+ "і хай читає три ночі. Свічки нічого не значать. Коло — теж.", "— Той, що під землею"},
				{"Панночці, в домовину.", "Ти добре зробила, що звеліла батькові написати останню волю. Тепер дзвони й дзеркала мовчать, а колесо заслони без ланцюга. "
						+ "Третьої ночі я прийду сам. Хай мої слуги піднімуть мені повіки.", "— Той, що під землею"},
				{"Тому, хто читав ці листи.", state.getInt("Outcome") == PACT ? "Угоду поновлено. Рік тиші — і я не підійму очей. Ти знав ціну."
						: state.getInt("Outcome") == RESCUE ? "Залізо стало між нами, і ти вивів його потайними дверима. Та церква стоїть, а під нею — я. Колись побачимось."
						: "Він подивився. Тепер ця церква моя. Дякую за свічки.", "— Той, що під землею"}};
		String[] t = texts[have];
		ViyCatacombs.give(player, ViyCatacombs.book("Лист без підпису " + (have + 1) + "/3", "Невідомий", t[0] + "\n\n" + t[1] + "\n\n" + t[2]));
		CompoundTag l = state.getCompound("Letters");
		l.putInt(player.getUUID().toString(), have + 1);
		state.put("Letters", l);
		data.changed();
		hint(player, "Під скринею — подвійне дно. Там складений аркуш, пахне сирою землею.");
		if (step == CHEST)
			Quests.reach(player, Quest.VIY, NIGHT2);
		return true;
	}

	static void mirrorTurned(ServerPlayer player, BlockPos pos) {
		SettlementData data = SettlementData.get(player.serverLevel());
		Settlement village = site(data);
		if (village == null || !selected(village, data))
			return;
		Building church = church(village);
		CompoundTag state = story(village);
		if (church != null && state.getBoolean("Crypt"))
			ViyCatacombs.mirrorTurned(player, church, state, data);
	}

	static void bellsRung(ServerPlayer player) {
		if (inStory(player) && step(player) == CATACOMBS)
			Quests.reach(player, Quest.VIY, PREPARE);
	}

	/** Ворот заслони. false — нехай блок скаже своє. */
	static boolean winch(ServerPlayer player, BlockPos pos, BlockState st, InteractionHand hand) {
		SettlementData data = SettlementData.get(player.serverLevel());
		Settlement village = site(data);
		if (village == null || !selected(village, data))
			return false;
		Building church = church(village);
		if (church == null || !pos.equals(ViyChurch.mechanism(church)))
			return false;
		CompoundTag state = story(village);
		ServerLevel level = player.serverLevel();
		if (!ViyBlocks.repaired(st)) {
			ItemStack held = player.getItemInHand(hand);
			boolean knows = state.getBoolean("Mirrors") || ViyCatacombs.has(player, ViyCatacombs.PLAN);
			if (!knows)
				return false;
			if (!held.is(Items.CHAIN)) {
				hint(player, "За кресленням тут бракує ланцюга. Принеси залізний ланцюг і навий на барабан.");
				return true;
			}
			if (!player.isCreative())
				held.shrink(1);
			level.setBlockAndUpdate(pos, st.setValue(ViyBlocks.Winch.REPAIRED, true));
			level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.2F, .7F);
			hint(player, "Ланцюг навито. Тепер заслону можна скинути одним рухом — коли Він підніме повіки.");
			data.changed();
			return true;
		}
		CompoundTag fight = fightState(data);
		if (fight == null)
			return false;
		if (!ViyFight.lidsRaised(fight.getInt("Seconds"))) {
			hint(player, "Чекай, поки слуги піднімуть повіки — тоді заслона спіймає погляд.");
			return true;
		}
		return ViyFight.winch(player, church, fight, data);
	}

	// ================================================================== ночі

	private static boolean night(ServerLevel level) {
		int hour = Village.hour(level);
		return hour >= 22 || hour < 5;
	}

	private static boolean candles(ServerLevel level, Building church) {
		for (int i = 0; i < ViyChurch.CANDLES.length; i++) {
			BlockState c = level.getBlockState(ViyChurch.candle(church, i));
			if (!(c.getBlock() instanceof AbstractCandleBlock) || !c.getValue(AbstractCandleBlock.LIT))
				return false;
		}
		return true;
	}

	private static void startNight(ServerPlayer player, Settlement village, Building church, CompoundTag state, SettlementData data, int number) {
		ServerLevel level = player.serverLevel();
		if (!night(level)) {
			hint(player, "Читання починається після десятої вечора.");
			return;
		}
		if (state.contains("LastFinishedDay") && state.getLong("LastFinishedDay") >= Village.day(level)) {
			hint(player, "Цієї ночі вже читали. Наступна ніч — завтра.");
			return;
		}
		if (!candles(level, church)) {
			hint(player, "Спершу запали всі чотири свічки довкола кола.");
			return;
		}
		SettlerEntity khoma = actor(level, state, KHOMA);
		if (khoma == null) {
			hint(player, "Хома не прийшов. Пошукай його в шинку чи на вулиці.");
			return;
		}
		ViyFight.clear(level, state);
		state.putInt("Run", number);
		state.putBoolean("Called", true);
		state.putInt("Seconds", 0);
		state.putInt("Away", 0);
		state.putLong("NightDay", Village.day(level));
		khoma.replanNow();
		if (number == 3)
			Quests.reach(player, Quest.VIY, NIGHT3);
		data.changed();
		hint(player, "Віко підняте лише на палець — зсередини тягне холодом. Хома вже йде. Стань у коло.");
	}

	private static List<ServerPlayer> witnesses(ServerLevel level, BlockPos ring, int run) {
		int s = run == 1 ? NIGHT1 : run == 2 ? NIGHT2 : NIGHT3;
		double r = run == 3 ? 24 : 3.6;
		return level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && inStory(p) && step(p) == s
				&& p.position().distanceTo(Vec3.atBottomCenterOf(ring)) < r).toList();
	}

	private static void tickNight(ServerLevel level, Settlement village, Building church, CompoundTag state, SettlementData data) {
		if (!state.getBoolean("Called"))
			return;
		int run = Math.max(1, state.getInt("Run"));
		BlockPos ring = ViyChurch.ring(church);
		SettlerEntity khoma = actor(level, state, KHOMA);
		int prior = state.getInt("Seconds");
		if (!night(level)) {
			// світанок без розв'язки
			if (run == 3 && prior >= ViyFight.ENTRANCE) {
				state.putInt("Resolved", TRAGEDY);
				end(level, village, church, state, data, TRAGEDY);
			} else
				fail(level, church, state, data, "Ніч минула, а читання так і не закінчилося. Спробуй наступної ночі.");
			return;
		}
		if (khoma == null)
			return;
		if (prior == 0 && !khoma.blockPosition().closerThan(ring, 2.6)) {
			if (level.getGameTime() % 200 == 0)
				khoma.replanNow();
			return;
		}
		List<ServerPlayer> witnesses = witnesses(level, ring, run);
		if (run < 3) {
			int away = witnesses.isEmpty() ? state.getInt("Away") + 1 : 0;
			state.putInt("Away", away);
			if (away == 1)
				khoma.say("Ти де?! Стань у коло!");
			if (away >= 8) {
				fail(level, church, state, data, "Хома лишився сам у колі й утік із церкви. Наступної ночі спробуй знову — і не виходь із кола.");
				khoma.say("Не можу сам! Не можу!");
				return;
			}
		} else if (prior == 0 && witnesses.isEmpty())
			return;
		int t = prior + 1;
		state.putInt("Seconds", t);
		data.changed();
		chalk(level, ring, !state.getBoolean("Broken"));
		if (run == 3) {
			if (t <= ViyFight.ENTRANCE - 2)
				pannochka(level, village, church, state, t, run);
			else if (t == ViyFight.ENTRANCE - 1) {
				discardPannochka(level, state);
				for (ServerPlayer p : witnesses)
					p.sendSystemMessage(Component.literal("§5Панночка впала в домовину й закричала: «Приведіть Вія! Ідіть по Вія!»"));
			}
			int outcome = ViyFight.tick(level, village, church, state, khoma, witnesses, t);
			if (outcome > 0)
				end(level, village, church, state, data, outcome);
			return;
		}
		vigil(level, village, church, state, data, khoma, witnesses, run, t);
	}

	private static void vigil(ServerLevel level, Settlement village, Building church, CompoundTag state, SettlementData data,
			SettlerEntity khoma, List<ServerPlayer> witnesses, int run, int t) {
		BlockPos ring = ViyChurch.ring(church);
		int last = NIGHT_LENGTH[run];
		if (t == 1)
			khoma.say(run == 1 ? "Ну, з Богом. Коло не переступай, що б не почулося." : "Друга ніч. Сьогодні вона буде злішою.");
		if (t == 6) {
			GraveBlocks.Coffin.setOpen(level, ViyChurch.coffinHead(church), true);
			level.playSound(null, ViyChurch.coffinHead(church), SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 1F, .5F);
			khoma.say("Віко... саме піднялося.");
		}
		if (t >= 7 && t < last - 2)
			pannochka(level, village, church, state, t, run);
		boolean dark = !candles(level, church);
		if ((t == 20 || t == 41 || run == 2 && t == 57) && !dark)
			blow(level, church, khoma, t % 4);
		if (t == 28 || run == 2 && t == 50) {
			level.playSound(null, church.door(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.AMBIENT, .9F, .6F);
			khoma.say("Стукають... То вона. Не відчиняй!");
		}
		if (t == 33 || t == 47 || run == 2 && t == 64) {
			List<Resident> alive = village.residents.stream().filter(r -> !r.dead && !r.child && r.name != null && !r.name.isEmpty()).toList();
			String who = alive.isEmpty() ? "дяка" : alive.get(level.random.nextInt(alive.size())).name;
			level.playSound(null, church.door(), GraveContent.viyCall, SoundSource.HOSTILE, .6F, 1.3F);
			for (ServerPlayer p : witnesses)
				p.sendSystemMessage(Component.literal("§7З-за дверей, знайомим голосом (" + who + "): «Виходь, усе скінчилося! Півні вже співали!»"));
		}
		// у темряві вона підходить ближче й холодить тих, хто в колі
		if (dark && t % 2 == 0)
			for (ServerPlayer p : witnesses) {
				p.hurt(level.damageSources().magic(), 1);
				p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0));
			}
		if (dark && t % 6 == 0)
			khoma.say("Свічка! Запали свічку, бо вона йде просто на мене!");
		if (run == 2)
			intruder(level, church, state, khoma, witnesses, t, last);
		if (t >= last) {
			level.playSound(null, ring, SoundEvents.CHICKEN_AMBIENT, SoundSource.AMBIENT, 1.4F, 1.1F);
			endNight(level, church, state);
			state.putBoolean(run == 1 ? "Done1" : "Done2", true);
			state.putLong("LastFinishedDay", Village.day(level));
			khoma.say(run == 1 ? "Півні! Перші півні! Вона лягла назад..." : "Знову вистояли. Але під підлогою хтось стукав усю ніч. Злізь туди, прошу тебе.");
			khoma.replanNow();
			for (ServerPlayer p : level.players())
				if (inStory(p) && step(p) == (run == 1 ? NIGHT1 : NIGHT2))
					Quests.reach(p, Quest.VIY, run == 1 ? CHEST : CATACOMBS);
			data.changed();
		}
	}

	/** Друга ніч: слуга лізе з вікна до кола; його можна розбити. */
	private static void intruder(ServerLevel level, Building church, CompoundTag state, SettlerEntity khoma, List<ServerPlayer> witnesses, int t, int last) {
		if (t < 18 || t >= last - 3) {
			if (state.hasUUID("Intruder") && level.getEntity(state.getUUID("Intruder")) != null)
				level.getEntity(state.getUUID("Intruder")).discard();
			state.remove("Intruder");
			return;
		}
		if (state.contains("DeadIntruder") && t - state.getInt("DeadIntruder") < 12)
			return;
		Vec3 ring = Vec3.atBottomCenterOf(ViyChurch.ring(church));
		var known = state.hasUUID("Intruder") ? level.getEntity(state.getUUID("Intruder")) : null;
		Vec3 at = known != null ? known.position() : Vec3.atBottomCenterOf(ViyChurch.at(church, 1, 1, 12 + (t / 20 % 2 == 0 ? -1 : 3)));
		if (known == null) {
			state.remove("DeadIntruder");
			CompoundTag hp = state.getCompound("HP");
			hp.putInt("Intruder", 3);
			state.put("HP", hp);
			level.playSound(null, BlockPos.containing(at), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, .6F, .6F);
			for (ServerPlayer p : witnesses)
				p.displayClientMessage(Component.literal("§cЩось вилізло з-за стовпа й повзе до кола. Бий його!"), true);
		}
		Vec3 target = ring.add(at.subtract(ring).normalize().scale(2.1));
		Vec3 d = target.subtract(at);
		int act = ViyActorEntity.WALK;
		Vec3 next = d.length() < .9 ? target : at.add(d.scale(.9 / d.length()));
		if (at.distanceTo(target) < .5) {
			act = ViyActorEntity.SLAM;
			if (t % 3 == 0)
				for (ServerPlayer p : witnesses) {
					p.hurt(level.damageSources().magic(), 2);
					p.knockback(.3, at.x - p.getX(), at.z - p.getZ());
				}
			if (t % 6 == 0)
				khoma.say("Він дряпає крейду! Відгони його!");
		}
		ViyFight.figure(level, state, "Intruder", ViyActorEntity.SERVANT, ViyActorEntity.SCRAPER, act, next, ViyFight.yaw(ring.subtract(next)));
	}

	private static void blow(ServerLevel level, Building church, SettlerEntity khoma, int i) {
		BlockPos at = ViyChurch.candle(church, i);
		BlockState flame = level.getBlockState(at);
		if (flame.getBlock() instanceof AbstractCandleBlock && flame.getValue(AbstractCandleBlock.LIT)) {
			level.setBlockAndUpdate(at, flame.setValue(AbstractCandleBlock.LIT, false));
			level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .8F, .8F);
			khoma.say("Вона дмухнула на свічку!");
		}
	}

	private static void fail(ServerLevel level, Building church, CompoundTag state, SettlementData data, String text) {
		for (ServerPlayer p : level.players())
			if (p.position().distanceTo(Vec3.atCenterOf(ViyChurch.ring(church))) < 40)
				p.displayClientMessage(Component.literal("§6" + text), false);
		endNight(level, church, state);
		data.changed();
	}

	/** Прибрати все нічне: фігури, панночку, відкриту домовину. */
	private static void endNight(ServerLevel level, @Nullable Building church, CompoundTag state) {
		ViyFight.clear(level, state);
		discardPannochka(level, state);
		state.putBoolean("Called", false);
		state.putInt("Seconds", 0);
		state.remove("Away");
		if (church != null && level.isLoaded(ViyChurch.coffinHead(church)))
			GraveBlocks.Coffin.setOpen(level, ViyChurch.coffinHead(church), false);
		if (church != null && level.isLoaded(church.door()))
			ViyFight.door(level, church.door(), false);
	}

	private static void end(ServerLevel level, Settlement village, Building church, CompoundTag state, SettlementData data, int outcome) {
		List<ServerPlayer> near = level.players().stream().filter(p -> p.position().distanceTo(Vec3.atCenterOf(ViyChurch.ring(church))) < 40).toList();
		level.playSound(null, ViyChurch.ring(church), SoundEvents.CHICKEN_AMBIENT, SoundSource.AMBIENT, 1.6F, .9F);
		SettlerEntity khoma = actor(level, state, KHOMA);
		switch (outcome) {
			case RESCUE -> {
				for (ServerPlayer p : near)
					p.sendSystemMessage(Component.literal("§bХома вискочив службовим ходом у ніч. Позаду заскреготало залізо — і заспівали треті півні."));
			}
			case PACT -> {
				state.putLong("SilenceUntil", Village.day(level) + 24);
				BlockPos bell = ViyChurch.bell(church);
				if (level.getBlockState(bell).is(Blocks.BELL)) {
					state.put("Bell", NbtUtils.writeBlockState(level.getBlockState(bell)));
					level.removeBlock(bell, false);
				}
				for (ServerPlayer p : near)
					p.sendSystemMessage(Component.literal("§5Слуги розсипалися землею. Дзвін на дзвіниці зірвався й зник у темряві: церква мовчатиме."));
			}
			default -> {
				for (ServerPlayer p : near)
					p.sendSystemMessage(Component.literal("§4«Ось він!» — і всі кинулися на філософа. Хома впав мертвий. Треті півні заспівали над порожнім колом."));
				if (khoma != null)
					level.sendParticles(ParticleTypes.SOUL, khoma.getX(), khoma.getY() + 1, khoma.getZ(), 30, .3, .6, .3, .02);
				if (state.hasUUID(KHOMA)) {
					Resident r = village.resident(state.getUUID(KHOMA));
					if (r != null && !r.dead)
						Fate.death(level, village, data, r, Village.day(level));
				}
			}
		}
		state.putInt("Outcome", outcome);
		state.putLong("EndDay", Village.day(level));
		endNight(level, church, state);
		if (outcome != RESCUE)
			ViyChurch.shutter(level, church, false);
		for (ServerPlayer p : level.players())
			if (inStory(p) && step(p) >= PREPARE && step(p) <= NIGHT3) {
				Quests.reach(p, Quest.VIY, NIGHT3);
				Quests.reach(p, Quest.VIY, AFTER);
			}
		if (khoma != null)
			khoma.replanNow();
		data.changed();
	}

	private static String finish(ServerPlayer player, Settlement village, CompoundTag state, SettlementData data) {
		int ending = state.getInt("Outcome");
		String result = switch (ending) {
			case RESCUE -> "Залізна заслона спинила погляд, і Хома вийшов службовим ходом живим.";
			case PACT -> "Давню угоду поновлено: Хома живий, а церква мовчатиме, доки не мине строк.";
			default -> "Вій подивився, і Хома Брут не дожив до третіх півнів.";
		};
		int amount = ending == RESCUE ? 260 : ending == PACT ? 120 : 30;
		Economy.award(player, amount);
		if (ending == RESCUE)
			village.trust(player.getUUID(), 12, "Врятовано Хому Брута");
		Quests.complete(player, Quest.VIY, village.name, result, Economy.format(amount) + (ending == RESCUE ? " · довіра села" : ""));
		data.changed();
		return switch (ending) {
			case RESCUE -> "Живий! Сотник заплатив і за читання, і за мовчання. А я заплачу тобі. Тільки під церкву більше не лізь.";
			case PACT -> "Угода... Що ж. Рік тиші — краще, ніж ще одна домовина. Ось тобі від громади.";
			default -> "Не вберегли бурсака. Візьми, що сотник лишив за працю, і помолися за Хому.";
		};
	}

	static boolean silenced(ServerLevel level, Settlement village) {
		CompoundTag state = story(village);
		return state.getLong("SilenceUntil") > Village.day(level);
	}

	private static void restoreBell(ServerLevel level, Building church, CompoundTag state) {
		if (!state.contains("Bell"))
			return;
		BlockPos at = ViyChurch.bell(church);
		if (level.isLoaded(at) && level.isEmptyBlock(at)) {
			level.setBlockAndUpdate(at, NbtUtils.readBlockState(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK), state.getCompound("Bell")));
			state.remove("Bell");
		}
	}

	private static void tickAftermath(ServerLevel level, Settlement village, Building church, CompoundTag state, SettlementData data) {
		if (state.getInt("Outcome") == PACT && state.contains("Bell") && !silenced(level, village)) {
			restoreBell(level, church, state);
			data.changed();
		}
		if (state.getInt("Outcome") == RESCUE && !state.getBoolean("ShutterUp") && Village.day(level) > state.getLong("EndDay")
				&& !night(level) && ViyChurch.shutter(level, church, false)) {
			state.putBoolean("ShutterUp", true);
			data.changed();
		}
	}

	// ================================================================== панночка (привид-поселенка)

	private static void pannochka(ServerLevel level, Settlement village, Building church, CompoundTag state, int t, int run) {
		Vec3 ring = Vec3.atBottomCenterOf(ViyChurch.ring(church));
		Vec3 coffin = Vec3.atBottomCenterOf(ViyChurch.coffinHead(church));
		double radius = candles(level, church) ? 2.9 : 1.9;
		double a = (t - 7) * (run == 1 ? .26 : .34);
		Vec3 orbit = ring.add(Math.cos(a) * radius, .25 + Math.sin(t * .9) * .15, Math.sin(a) * radius);
		Vec3 target = t < 10 && run < 3 ? coffin.add(0, (t - 6) * .4, 0) : orbit;
		SettlerEntity ghost = state.hasUUID(PANNOCHKA) && level.getEntity(state.getUUID(PANNOCHKA)) instanceof SettlerEntity g && g.isAlive() ? g : null;
		if (ghost == null) {
			ghost = SettlementContent.settler.create(level);
			if (ghost == null)
				return;
			ghost.setupGhost(village, village.culture, Profession.FARMER, true, false, false, (int) Math.floorMod(village.seed, 8L), "Панночка");
			ghost.moveTo(coffin.x, coffin.y + .2, coffin.z, 0, 0);
			CompoundTag tag = new CompoundTag();
			tag.putInt("S", village.id);
			ghost.getPersistentData().put(PANNOCHKA_TAG, tag);
			if (!level.addFreshEntity(ghost))
				return;
			state.putUUID(PANNOCHKA, ghost.getUUID());
			level.sendParticles(ParticleTypes.SOUL, coffin.x, coffin.y + 1, coffin.z, 14, .3, .5, .3, .02);
			level.playSound(null, BlockPos.containing(coffin), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 1.4F, .6F);
		}
		CompoundTag tag = ghost.getPersistentData().getCompound(PANNOCHKA_TAG);
		tag.putDouble("X", target.x);
		tag.putDouble("Y", target.y);
		tag.putDouble("Z", target.z);
		tag.putDouble("LX", ring.x);
		tag.putDouble("LZ", ring.z);
		tag.putLong("Until", level.getGameTime() + 60);
		ghost.getPersistentData().put(PANNOCHKA_TAG, tag);
	}

	private static void discardPannochka(ServerLevel level, CompoundTag state) {
		if (state.hasUUID(PANNOCHKA)) {
			var e = level.getEntity(state.getUUID(PANNOCHKA));
			if (e != null) {
				level.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 10, .3, .5, .3, .02);
				e.discard();
			}
			state.remove(PANNOCHKA);
		}
	}

	static boolean isPannochka(SettlerEntity e) {
		return e.getPersistentData().contains(PANNOCHKA_TAG);
	}

	/** Кожен тік: пливе до цілі, яку раз на секунду ставить історія; без поновлення — зникає. */
	static void tickPannochka(SettlerEntity e) {
		CompoundTag tag = e.getPersistentData().getCompound(PANNOCHKA_TAG);
		if (!tag.contains("Until") || e.level().getGameTime() > tag.getLong("Until")) {
			e.discard();
			return;
		}
		e.keepGhost();
		Vec3 target = new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
		Vec3 at = e.position(), next = at.lerp(target, .09);
		e.setDeltaMovement(Vec3.ZERO);
		e.setPos(next.x, next.y, next.z);
		Vec3 look = new Vec3(tag.getDouble("LX") - next.x, 0, tag.getDouble("LZ") - next.z);
		if (look.lengthSqr() > .01) {
			float yaw = ViyFight.yaw(look);
			e.setYRot(yaw);
			e.setYHeadRot(yaw);
			e.yBodyRot = yaw;
		}
		if (e.tickCount % 10 == 0 && e.level() instanceof ServerLevel sl)
			sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, e.getX(), e.getY() + .2, e.getZ(), 1, .2, .05, .2, 0);
	}

	static InteractionResult interactPannochka(SettlerEntity e, Player player) {
		player.displayClientMessage(Component.literal("§7Мертві руки тягнуться до тебе крізь крейду. Не дивись їй в очі."), true);
		player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
		return InteractionResult.SUCCESS;
	}

	// ================================================================== дрібниці

	private static void chalk(ServerLevel level, BlockPos center, boolean whole) {
		for (int i = 0; i < 16; i++) {
			if (!whole && i >= 10 && i <= 13)
				continue;
			double a = i * Math.PI / 8;
			level.sendParticles(ParticleTypes.WHITE_ASH, center.getX() + .5 + Math.cos(a) * 2.2, center.getY() + .08,
					center.getZ() + .5 + Math.sin(a) * 2.2, 2, .1, .02, .1, 0);
		}
	}

	private static void hint(ServerPlayer player, String text) { player.displayClientMessage(Component.literal(text), true); }
}
