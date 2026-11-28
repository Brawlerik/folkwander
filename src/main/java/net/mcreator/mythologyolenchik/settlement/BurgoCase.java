package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.List;

import net.mcreator.mythologyolenchik.quest.Adventurer;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * M. «Бургомістр і нечистий договір» — чотири акти (Квестова біблія). Гравець іде до міста через чутки; бургомістра обирає міська
 * рада. Акт 1: суперечливі свідчення, два документи, тінь у вікні. Акт 2: архів (три частини протоколу), зізнання писаря, суперник.
 * Акт 3: засідка, чорт-збирач, відверта розмова й копія договору. Акт 4: правник → лісове підземелля й чотири відьми. Квест
 * лишається відкритим у стані «Отримати доступ до Пекла». Докази зберігаються в журналі (біти), не лише в папірцях. Ігрова версія.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class BurgoCase {
	static final String KEY = "MOBurgo";
	// біти журналу доказів
	static final int T_INN = 1, T_TRADER = 2, T_GUARD = 4, D_PORTRAIT = 8, D_ORDER = 16, A_SEAL = 32, A_DIGIT = 64, A_BOOK = 128, SCRIBE = 256, RIVAL = 512,
			HEARD = 1024, ORDER = 2048, COPY = 4096;

	private BurgoCase() {
	}

	static void wire() {
		Story.TALKERS.put("burgo", BurgoCase::talk);
		Story.WATCHERS.add(BurgoCase::watch);
		Story.SERVICES.add(new Story.Service() {
			@Override
			public void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, ListTag opts) {
				if (e.child() || s == null)
					return;
				int st = st(sp);
				if (st < 0 && !s.city() && Adventurer.level(sp) >= 3)
					Services.opt(opts, "Що чути про велике місто?", 313);
				if (st == 0 && s.city() && s.id == data(sp).getInt("City")) {
					if (e.profession() == Profession.INNKEEPER && (ev(sp) & T_INN) == 0)
						Services.opt(opts, "Розпитати про бургомістра", 314);
					if ((e.profession() == Profession.GROCER || e.profession() == Profession.GREENGROCER || e.profession() == Profession.MERCHANT) && (ev(sp) & T_TRADER) == 0)
						Services.opt(opts, "Розпитати про вибори", 315);
				}
			}

			@Override
			public boolean action(ServerPlayer sp, SettlerEntity e, int a) {
				if (a == 313) {
					SettlementData.Settlement c = nearestCity(sp);
					if (c == null) {
						Dialogue.open(sp, e, "Місто? Та звідси до міста й не дійти... Ходять чутки, та де воно — не скажу.");
						return true;
					}
					begin(sp, c);
					Dialogue.open(sp, e, "Ой, про місто таке плетуть! Одні кажуть — бургомістр після виборів забагатів. Інші — що він ночами не спить, а в ратуші самі собою "
							+ "гортаються сторінки. Кум мій їздив на торг — каже, всі там мовчать, наче води в рот набрали. " + c.name + ", " + Math.round(Story.hdist(sp, c.center)) + " кроків.");
					return true;
				}
				if (a == 314) {
					evidence(sp, T_INN, "корчмар: бургомістр після виборів забагатів і щоночі світить у кабінеті");
					Dialogue.open(sp, e, "Тсс... Бургомістр наш після виборів наче й багатший став — новий кунтуш, нова карета. А щоночі в кабінеті світло. "
							+ "Кажуть, вибори були нечисті — та хто ж скаже вголос? Я нічого не казав.");
					return true;
				}
				if (a == 315) {
					evidence(sp, T_TRADER, "торговка: перемогу оголосили суперникові, а правити лишився бургомістр — «бо так вирішили нагорі»");
					Dialogue.open(sp, e, "Вибори? Та переміг же пан Гарбар — так і в протоколі оголосили! А через тиждень — раз, і знову Ничипір у кріслі. "
							+ "Хтось каже — суд, хтось — гроші. А я кажу: щось нечисте. Корчмар, правда, переконує, що навпаки: Гарбар усе купив.");
					return true;
				}
				return false;
			}
		});
	}

	static CompoundTag data(ServerPlayer p) {
		return Story.data(p, KEY);
	}

	static int ev(ServerPlayer p) {
		return data(p).getInt("Ev");
	}

	static int st(ServerPlayer p) {
		return Quests.isActive(p, Quest.BURGOMASTER) ? Quests.step(p, Quest.BURGOMASTER) : Quests.isDone(p, Quest.BURGOMASTER) ? 99 : -1;
	}

	static void evidence(ServerPlayer p, int bit, String text) {
		CompoundTag d = data(p);
		if ((d.getInt("Ev") & bit) != 0)
			return;
		d.putInt("Ev", d.getInt("Ev") | bit);
		Story.note(p, "Журнал доказів: " + text + ".");
		int ev = d.getInt("Ev");
		if (st(p) == 0 && (ev & 7) == 7) {
			Story.step(p, Quest.BURGOMASTER, 1, city(p) == null ? null : city(p).square());
			Story.note(p, "Свідчення суперечать одне одному. У ратуші має бути документальне: портрет переможця й накази в архівній шафі. Порівняй.");
		}
		if (st(p) == 1 && (ev & (D_PORTRAIT | D_ORDER)) == (D_PORTRAIT | D_ORDER)) {
			Story.step(p, Quest.BURGOMASTER, 2, null);
			Story.note(p, "Перша суперечність: на стіні — портрет Ничипора «обраного радою», а в шафі — наказ того ж місяця за підписом Гарбара. "
					+ "Хто ж правив насправді? Уночі зі сторожової вежі видно вікно кабінету — подивись, хто там не спить.");
		}
		if (st(p) == 3 && (ev & (A_SEAL | A_DIGIT | A_BOOK)) == (A_SEAL | A_DIGIT | A_BOOK)) {
			Story.step(p, Quest.BURGOMASTER, 4, null);
			Story.note(p, "Протокол відновлено: печатка на підсумковому аркуші чужа, цифру голосів виправлено, а в книзі колишнього писаря — справжній підрахунок. "
					+ "Ничипора обрала більшість. Тепер — до писаря, що склав фальшивий протокол.");
		}
	}

	static SettlementData.Settlement city(ServerPlayer p) {
		CompoundTag d = data(p);
		if (!d.contains("City"))
			return null;
		return StoryTales.byId(p.serverLevel(), d.getInt("City"));
	}

	static SettlementData.Settlement nearestCity(ServerPlayer p) {
		SettlementData.Settlement best = null;
		double bd = 1e18;
		for (SettlementData.Settlement s : SettlementData.get(p.serverLevel()).all())
			if (s.city()) {
				double d = s.center.distSqr(p.blockPosition());
				if (d < bd) {
					bd = d;
					best = s;
				}
			}
		return best;
	}

	static BlockPos ground(ServerLevel level, BlockPos q) {
		return new BlockPos(q.getX(), Builder.realGround(level, q.getX(), q.getZ()) + 1, q.getZ());
	}

	/** Перша зустріч із містом: актори й два документи в ратуші (на майдані). */
	static void begin(ServerPlayer p, SettlementData.Settlement c) {
		CompoundTag d = data(p);
		d.putInt("City", c.id);
		Story.step(p, Quest.BURGOMASTER, 0, c.square());
		ServerLevel level = p.serverLevel();
		SettlementData data = SettlementData.get(level);
		String k = "Burgo" + c.id;
		if (data.global.getBoolean(k))
			return;
		data.global.putBoolean(k, true);
		BlockPos sq = c.square();
		Story.actor(level, "burgo_mayor", "Бургомістр Ничипір", Profession.JUDGE, false, true, ground(level, sq.offset(3, 0, 0)));
		Story.actor(level, "burgo_rival", "Пан Шимон Гарбар", Profession.MERCHANT, false, false, ground(level, sq.offset(-7, 0, 4)));
		Story.actor(level, "burgo_scribe", "Писар Тодось", Profession.SCRIBE, false, false, ground(level, sq.offset(4, 0, -4)));
		Story.actor(level, "burgo_maid", "Служниця Орися", Profession.SWEEPER, true, false, ground(level, sq.offset(2, 0, 3)));
		Story.actor(level, "burgo_oldscribe", "Колишній писар Мирон", Profession.LIBRARIAN, false, true, ground(level, sq.offset(-10, 0, -8)));
		Story.actor(level, "burgo_lawyer", "Старий правник Онисим", Profession.JUDGE, false, true, ground(level, sq.offset(9, 0, 8)));
		BlockPos gate = ground(level, c.center.offset(c.radius - 4, 0, 0));
		Story.actor(level, "burgo_guard", "Вартовий брами Тиміш", Profession.ARMORER, false, false, gate);
		// документи ратуші: портрет на стіні (табличка на стовпі) і архівна шафа з наказами
		BlockPos portrait = ground(level, sq.offset(5, 0, 2));
		level.setBlock(portrait, STRIPPED_DARK_OAK_LOG.defaultBlockState(), 3);
		level.setBlock(portrait.above(), STRIPPED_DARK_OAK_LOG.defaultBlockState(), 3);
		level.setBlock(portrait.above().west(), DARK_OAK_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, Direction.WEST), 3);
		if (level.getBlockEntity(portrait.above().west()) instanceof SignBlockEntity sb) {
			sb.setText(sb.getFrontText().setMessage(0, net.minecraft.network.chat.Component.literal("ПОРТРЕТ")).setMessage(1, net.minecraft.network.chat.Component.literal("бургомістр Ничипір"))
					.setMessage(2, net.minecraft.network.chat.Component.literal("обраний радою")), true);
		}
		BlockPos shelf = ground(level, sq.offset(5, 0, -2));
		level.setBlock(shelf, CHISELED_BOOKSHELF.defaultBlockState(), 3);
		data.global.putLong(k + "Portrait", portrait.above().west().asLong());
		data.global.putLong(k + "Shelf", shelf.asLong());
		data.changed();
	}

	@SubscribeEvent
	public static void use(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p))
			return;
		SettlementData.Settlement c = city(p);
		int st = st(p);
		if (c == null || st < 0)
			return;
		CompoundTag g = SettlementData.get(p.serverLevel()).global;
		String k = "Burgo" + c.id;
		BlockPos at = event.getPos();
		if (g.contains(k + "Portrait") && at.closerThan(BlockPos.of(g.getLong(k + "Portrait")), 1.5)) {
			event.setCanceled(true);
			Story.hint(p, "Портрет: «Бургомістр Ничипір, обраний міською радою». Фарба ще свіжа.");
			if (st >= 1)
				evidence(p, D_PORTRAIT, "портрет: Ничипір «обраний радою»");
			return;
		}
		if (g.contains(k + "Shelf") && at.equals(BlockPos.of(g.getLong(k + "Shelf")))) {
			event.setCanceled(true);
			Story.hint(p, "Шафа з наказами. Наказ про ціни на сіль, того ж місяця, що й вибори: підпис — «бургомістр Шимон Гарбар».");
			if (st >= 1)
				evidence(p, D_ORDER, "архівна шафа: наказ того ж місяця підписав «бургомістр» Гарбар");
			return;
		}
		CompoundTag v = Story.anchored(p.serverLevel(), HellCampaign.VAULT) ? Story.state(p.serverLevel(), HellCampaign.VAULT) : null;
		if (v != null && v.contains("Lectern") && at.equals(BlockPos.of(v.getLong("Lectern"))) && st == 3) {
			event.setCanceled(true);
			Story.hint(p, "Книга голосувань ради: «за Ничипора — 9», і дев'ятку грубо переправлено на 4. Чорнило інше.");
			evidence(p, A_DIGIT, "у книзі голосувань архіву число «9» переправлено на «4»");
		}
	}

	/** Сейф архіву віддає аркуш із чужою печаткою (Treasures кладе токен у скриню; тут — запис у журнал при отриманні). */
	private static void watch(ServerPlayer p) {
		if (!Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		int st = st(p);
		CompoundTag d = data(p);
		// запасний старт: гравець сам прийшов у місто
		if (st < 0 && p.tickCount % 200 == 13 && Adventurer.level(p) >= 3) {
			SettlementData.Settlement s = HellCampaign.cityAt(p);
			if (s != null) {
				begin(p, s);
				Story.note(p, "На майдані шепочуться: бургомістр після виборів не спить ночами, а в ратуші самі собою гортаються сторінки. Розпитай корчмаря, торговку, вартового брами.");
			}
			return;
		}
		if (st == 3 && Story.has(p, "seal_sheet"))
			evidence(p, A_SEAL, "у сейфі архіву — підсумковий аркуш, скріплений не міською печаткою");
		SettlementData.Settlement c = city(p);
		if (c == null)
			return;
		long t = level.getDayTime() % 24000;
		boolean night = t >= 14000 && t <= 22500;
		// акт 1: тінь у вікні кабінету
		if (st == 2 && night && Story.hdist(p, c.square()) < 40 && p.tickCount % 10 == 0) {
			SettlerEntity mayor = actor(level, c, "burgo_mayor");
			if (mayor != null) {
				// тінь відстає й рухається сама
				double lag = Math.sin(p.tickCount / 13.0) * 1.2;
				level.sendParticles(ParticleTypes.SQUID_INK, mayor.getX() + lag, mayor.getY() + 1.2, mayor.getZ() - .8 + Math.cos(p.tickCount / 7.0) * .5, 6, .15, .5, .15, 0);
				if (StoryTales.seen(p, mayor.position().add(0, 1.5, 0)) && p.distanceTo(mayor) > 6) {
					d.putInt("Shadow", d.getInt("Shadow") + 1);
					if (d.getInt("Shadow") > 6) {
						Story.step(p, Quest.BURGOMASTER, 3, null);
						Story.note(p, "У вікні кабінету — бургомістр над паперами. А тінь за його спиною... ворушиться не так, як він: він сидить, а вона встає. "
								+ "Можна попросити аудієнції — або тихенько розпитати служницю Орисю.");
					}
				}
			}
		}
		// акт 3: опівнічний гість
		if (st == 7 && night && t >= 17500 && Story.hdist(p, c.square()) < 30 && !d.getBoolean("Chort")) {
			d.putBoolean("Chort", true);
			SettlerEntity mayor = actor(level, c, "burgo_mayor");
			BlockPos at = mayor != null ? mayor.blockPosition().west(2) : c.square().west(3);
			SettlerEntity chort = Story.actor(level, "burgo_chort", "Чорт-збирач", Profession.MERCHANT, false, false, at);
			if (chort != null) {
				level.sendParticles(ParticleTypes.SMOKE, chort.getX(), chort.getY() + 1, chort.getZ(), 30, .4, .8, .4, .02);
				chort.say("Пане бургомістре... доручення на цей тиждень.");
			}
			level.playSound(null, at, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 1.4F, .6F);
			Story.hint(p, "Опівночі двері відчинилися самі. Причаїся (присядь) і слухай — не підходь близько.");
			d.putInt("Listen", 0);
		}
		if (st == 7 && d.getBoolean("Chort") && (ev(p) & HEARD) == 0) {
			SettlerEntity chort = actor(level, c, "burgo_chort");
			if (chort != null && p.isCrouching() && p.distanceTo(chort) < 12 && p.distanceTo(chort) > 3) {
				d.putInt("Listen", d.getInt("Listen") + 1);
				if (d.getInt("Listen") > 80)
					evidence(p, HEARD, "підслухано: «Спалити старі протоколи до Покрови, віддати ключ від скарбниці, а писаря — щоб мовчав навіки»");
			}
		}
	}

	static SettlerEntity actor(ServerLevel level, SettlementData.Settlement c, String role) {
		for (SettlerEntity x : level.getEntitiesOfClass(SettlerEntity.class, new AABB(c.center).inflate(c.radius + 40), y -> Story.owns(y) && Story.role(y).equals(role)))
			return x;
		return null;
	}

	@SubscribeEvent
	public static void attacked(LivingHurtEvent event) {
		if (!(event.getEntity() instanceof SettlerEntity e) || !Story.owns(e) || !Story.role(e).equals("burgo_chort") || !(event.getSource().getEntity() instanceof ServerPlayer p))
			return;
		event.setCanceled(true);
		chortFlees(p, e, "Чорт вереснув, обернувся димом і вискочив у вікно — на підлозі лишився папірець.");
	}

	private static void chortFlees(ServerPlayer p, SettlerEntity e, String text) {
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 40, .4, .9, .4, .03);
		level.playSound(null, e.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1F, .5F);
		e.discard();
		if (!Story.has(p, "chort_order"))
			Story.give(p, Story.token("chort_order", Items.PAPER, "Розпорядження чорта-збирача", "«Спалити старі протоколи до Покрови. Ключ від скарбниці — під поріг». Печатка з копитом."));
		evidence(p, ORDER, "розпорядження чорта-збирача з печаткою-копитом");
		Story.note(p, text);
		Story.step(p, Quest.BURGOMASTER, 8, null);
		Story.note(p, "Тепер бургомістр не відвернеться. Поговори з ним відверто.");
	}

	// ================================================================ розмови

	private static void talk(SettlerEntity e, ServerPlayer p, String role) {
		int st = st(p);
		int ev = ev(p);
		ServerLevel level = p.serverLevel();
		switch (role) {
			case "burgo_guard" -> {
				if (st == 0) {
					Story.say(p, e, "Стою тут від виборів. У день голосування пан Гарбар до міста й не в'їжджав — я б бачив, через мою браму всі. "
							+ "А корчмар каже, що він за всім стояв... Не знаю. Знаю тільки, що я його карети того дня не бачив.",
							List.of(Story.opt("Запам'ятаю", () -> evidence(p, T_GUARD, "вартовий брами: у день виборів Гарбар до міста не в'їжджав"))));
					return;
				}
				Story.say(p, e, "Брама на замку після смерку. Наказ бургомістра.", List.of(Story.bye()));
			}
			case "burgo_maid" -> {
				if (st == 3 && !Story.has(p, "archive_key") && (ev & A_SEAL) == 0) {
					Story.say(p, e, "Пан не спить, я чую, як він з кимось говорить уночі — а в кабінеті ж нікого. Старі протоколи? Їх відвезли в сейф під старою ратушею, "
							+ "за містом. Ось ключ — пан його загубив, а я знайшла. Тільки ж не кажіть, що від мене.", List.of(Story.opt("Дякую, Орисю", () -> {
								Story.give(p, Story.token("archive_key", Items.TRIPWIRE_HOOK, "Ключ від старого архіву", "Мідний, позеленілий. Відмикає сейф під старою ратушею."));
								SettlementData.Settlement c = city(p);
								BlockPos at = Story.anchor(level, HellCampaign.VAULT, c == null ? p.blockPosition() : c.center, c == null ? 60 : c.radius + 30,
										c == null ? 160 : c.radius + 110, b -> !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_RIVER));
								Quests.setHome(p, Quest.BURGOMASTER, at);
								Story.note(p, "Руїна старої ратуші — " + Math.round(Story.hdist(p, at)) + " кроків. Відновлюй протокол: аркуш у сейфі, книга голосувань у підвалі, "
										+ "і книга колишнього писаря Мирона в місті.");
							})));
					return;
				}
				if (st == 6) {
					Story.say(p, e, "Засідка? У ратуші? Господи... Добре. Опівночі я лишу двері незамкненими, а ви сховайтеся за полицями. Тільки світла не гасіть — він тоді відразу чує.",
							List.of(Story.opt("Домовились", () -> {
								Story.step(p, Quest.BURGOMASTER, 7, city(p) == null ? null : city(p).square());
								Story.note(p, "Опівночі (після 17:30 за грою) будь біля кабінету бургомістра. Причаїся (присядь) і слухай.");
							})));
					return;
				}
				Story.say(p, e, "Підмітаю, пане. Нічого не бачила.", List.of(Story.bye()));
			}
			case "burgo_oldscribe" -> {
				if (st == 3 && (ev & A_BOOK) == 0) {
					Story.say(p, e, "Мене прогнали за тиждень до виборів — бо я рахую чесно. Та свою книгу я лишив собі: от вона, справжній підрахунок ради. "
							+ "Дев'ятеро за Ничипора, четверо — за Гарбара. І підпис нового писаря — порівняй із протоколом.", List.of(Story.opt("Можна переписати?", () -> {
								Story.give(p, Story.token("oldscribe_book", Items.WRITABLE_BOOK, "Книга колишнього писаря", "Справжній підрахунок: 9 за Ничипора, 4 за Гарбара."));
								evidence(p, A_BOOK, "книга колишнього писаря Мирона: 9 голосів за Ничипора, 4 — за Гарбара");
							})));
					return;
				}
				Story.say(p, e, "Чесний рахунок — і на тому світі рахунок.", List.of(Story.bye()));
			}
			case "burgo_scribe" -> {
				if (st == 4) {
					Story.say(p, e, "Протокол? Я писав, як рахували. Йдіть собі, пане, у мене справи.", List.of(Story.opt("Показати аркуш із чужою печаткою", () -> confess(p, e, "Печатка...")),
							Story.opt("Порівняти підпис із книгою Мирона", () -> confess(p, e, "Ну... рука моя, не відмовлюся.")),
							Story.opt("Виправлене число в книзі голосувань", () -> confess(p, e, "Дев'ятку я переправив, так.")), Story.bye()));
					return;
				}
				Story.say(p, e, st > 4 && st < 99 ? "Я все сказав. Мені тепер жити з тим." : "Писар міста слухає.", List.of(Story.bye()));
			}
			case "burgo_rival" -> {
				if (st == 5) {
					Story.say(p, e, "Підкуп? Я? Пане, все робилося заради міста — Ничипір старий і нерішучий. А якщо хочете мовчати — ось вам за труди, і розійдемося.",
							List.of(Story.opt("Викрити його при людях", () -> exposeRival(p, e)), Story.opt("Гроші не візьму. А правду скажу всім.", () -> exposeRival(p, e))));
					return;
				}
				Story.say(p, e, st > 5 && st < 99 ? "Задоволені? Мене вигнали з ради. А ваш Ничипір однаково не спить ночами." : "Пан Гарбар не приймає.", List.of(Story.bye()));
			}
			case "burgo_chort" -> {
				if (st != 7) {
					Story.say(p, e, "Гуляй, гуляй, поки ніч молода.", List.of(Story.bye()));
					return;
				}
				Story.say(p, e, "О, свідок! Який люб'язний. Бургомістр підписав усе сам, власною рукою — ніхто його не силував. А ти... хочеш, і тобі щось поверну? "
						+ "Гроші, славу, кохану — тільки розпишися ось тут.", List.of(Story.opt("Ніколи. Що ти від нього вимагаєш?", () -> Story.say(p, e,
								"Дрібниці. Спалити старі протоколи, віддати ключ від скарбниці... писаря, щоб мовчав. Не твоє діло. Бувай, свідку.",
								List.of(Story.opt("Стривай! Лиши папір.", () -> chortFlees(p, e, "Чорт засміявся, кинув на стіл розпорядження й розтанув у диму."))))),
						Story.opt("Не підпишу — і він більше не виконає", () -> chortFlees(p, e, "Чорт засичав: «Побачимо!» — і щез, лишивши розпорядження на столі."))));
			}
			case "burgo_mayor" -> mayor(p, e, st);
			case "burgo_lawyer" -> {
				if (st == 9) {
					Story.say(p, e, "Пекельна угода... Земний суд її не розірве: підпис власноручний, а оригінал зберігають там. У старих книгах сказано: у лісі є підземелля з брамою "
							+ "до Пекла, та її замкнено давнім ключем. Де ключ — не знає ніхто з живих. Хіба що відьми з ходячих хат — вони знають більше, ніж кажуть.",
							List.of(Story.opt("Шукатиму відьом", () -> {
								Story.step(p, Quest.BURGOMASTER, 10, null);
								Adventurer.award(p, "M", 185);
								Story.step(p, Quest.FOUR_SISTERS, 0, null);
								Story.note(p, "Справа бургомістра відкладена: «Отримати доступ до Пекла». Бургомістр живий і чекає. Шукай будь-яку відьму з ходячої хати (або Ягу).");
							})));
					return;
				}
				Story.say(p, e, "Закон — то закон. Але не всякий закон — від людей.", List.of(Story.bye()));
			}
			default -> Story.say(p, e, "...", List.of(Story.bye()));
		}
	}

	private static void confess(ServerPlayer p, SettlerEntity e, String first) {
		Story.say(p, e, first + " Гарбар заплатив мені — сорок злотих. Я написав другий протокол і переправив цифру. Я думав — яка різниця, хто там у кріслі... А потім Ничипір "
				+ "повернувся. Не через суд. Хтось приходив до нього вночі.", List.of(Story.opt("Ти свідчитимеш?", () -> {
					evidence(p, SCRIBE, "писар Тодось зізнався: Гарбар заплатив за другий протокол");
					Story.step(p, Quest.BURGOMASTER, 5, null);
					Story.note(p, "Писар свідчитиме. Лишився сам Гарбар — суперник, що купив вибори.");
				})));
	}

	private static void exposeRival(ServerPlayer p, SettlerEntity e) {
		e.say("Брехня! Я... все заради міста!");
		SettlementData.Settlement c = city(p);
		if (c != null)
			for (SettlerEntity x : p.serverLevel().getEntitiesOfClass(SettlerEntity.class, new AABB(e.blockPosition()).inflate(20), y -> !y.child() && y != e))
				if (x.getRandom().nextInt(3) == 0)
					x.say(x.getRandom().nextBoolean() ? "То вибори купили?!" : "Геть Гарбара з ради!");
		evidence(p, RIVAL, "Гарбара публічно викрито: вибори купив він");
		Story.step(p, Quest.BURGOMASTER, 6, null);
		Story.note(p, "Гарбара викрито. І відкрилось головне: Ничипір справді мав перемогти чесно. Та він не пішов до суду — з відчаю попросив чорта повернути владу, "
				+ "і той повернув: погрозами, підкупом і страхом. Викриття хабарників цієї угоди не скасує. Треба побачити, хто приходить уночі — домовся зі служницею.");
	}

	private static void mayor(ServerPlayer p, SettlerEntity e, int st) {
		if (st == 3) {
			Story.say(p, e, "Аудієнція? У мене нема часу. Справи міста. Ідіть... ідіть, кажу!", List.of(Story.bye()));
			return;
		}
		if (st == 8) {
			Story.say(p, e, "Ти бачив його... Так. Я мав перемогти чесно, а мене обікрали. Я не пішов до суду — я злякався, що суд теж куплено. І тоді прийшов він: "
					+ "«Поверну посаду за одну умову». Ось моя копія. Останній пункт — під пекельною печаткою, і я сам не знаю, що віддав. Оригінал лежить у Пеклі. "
					+ "Тут, на землі, його не розірвати.", List.of(Story.opt("Я знайду, як дістатися до оригіналу", () -> {
						Story.give(p, Story.token("contract_copy", Items.PAPER, "Копія договору з пекельною печаткою", "Останній пункт закрито печаткою, що пече пальці."));
						evidence(p, COPY, "копія договору бургомістра: останній пункт під пекельною печаткою, оригінал — у Пеклі");
						Story.step(p, Quest.BURGOMASTER, 9, null);
						Story.note(p, "Бургомістр: «Колись мені казав старий правник Онисим, що пекельні папери не горять і не тонуть... Спитай його.»");
					})));
			return;
		}
		if (st == 10) {
			boolean gate = Quests.isDone(p, Quest.HELL_ROAD);
			Story.say(p, e, gate ? "Брама відчинена? Господи... Я чекатиму, скільки треба. Тінь сьогодні майже не відстає."
					: Quests.isDone(p, Quest.KEY_TOWER) ? "Ключ у тебе? Я бачу по очах. Тінь моя вже ходить сама по ратуші — поспіши, прошу."
							: "Тінь знову відстає від мене. Учора вона сама відчинила шухляду. Поспіши.", List.of(Story.bye()));
			return;
		}
		Story.say(p, e, "Справи міста, справи... У мене нема часу на розмови.", List.of(Story.bye()));
	}

	/** Сюжетний факт «договір встановлено» — для духа-ключника (докази в журналі, а не лише в інвентарі). */
	static boolean contractKnown(ServerPlayer p) {
		return (ev(p) & COPY) != 0 || Story.has(p, "contract_copy") || st(p) >= 9;
	}

	static boolean electionsKnown(ServerPlayer p) {
		return (ev(p) & (SCRIBE | A_BOOK)) != 0;
	}

	static void unused(ItemStack s) {
	}
}
