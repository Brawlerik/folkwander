package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

import javax.annotation.Nullable;
import net.mcreator.mythologyolenchik.quest.QuestPresentation;

import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

/**
 * Оголошення на дошці (оновлюються кожні 3 дні) та особисті прохання жителів.
 * Типи: принести добро, вполювати нечисть, віднести лист в інше селище, нічна варта, замовлення солі (для чумаків),
 * відбудувати пустку.
 */
public final class BoardQuests {
	private BoardQuests() {
	}

	public enum Type {
		DELIVER, HUNT, LETTER, WATCH, SALT, RESTORE, FENCE, COW, HARVEST, CHILD, TOLOKA, NOTICE, HOUSE
	}

	public static final int WATCH_NEED = 240;

	public static final class Quest {
		public int id;
		public Type type = Type.DELIVER;
		public String item = "";
		public int count, reward, rep;
		/** Для листа — id селища-адресата. */
		public int target = -1;
		public String targetName = "";
		@Nullable
		public UUID taker;
		public int progress;
		// Older accepted guard shifts retain their time-based progress.
		public boolean patrol;
		@Nullable public UUID contact;
		public String contactName = "", searchHint = "";
		public int stockChecked;
		public long day;
		/** Де шукати (корову, дитину). */
		public long pos;

		public CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putInt("Id", id);
			t.putString("T", type.name());
			t.putString("I", item);
			t.putInt("C", count);
			t.putInt("R", reward);
			t.putInt("Rep", rep);
			t.putInt("Tg", target);
			t.putString("TN", targetName);
			if (taker != null)
				t.putUUID("By", taker);
			t.putInt("P", progress);
			t.putBoolean("Patrol", patrol);
			if (contact != null)
				t.putUUID("Contact", contact);
			t.putString("ContactName", contactName);
			t.putString("SearchHint", searchHint);
			t.putInt("StockChecked", stockChecked);
			t.putLong("D", day);
			t.putLong("Pos", pos);
			return t;
		}

		public static Quest load(CompoundTag t) {
			Quest q = new Quest();
			q.id = t.getInt("Id");
			try {
				q.type = Type.valueOf(t.getString("T"));
			} catch (IllegalArgumentException e) {
				q.type = Type.DELIVER;
			}
			q.item = t.getString("I");
			q.count = t.getInt("C");
			q.reward = t.getInt("R");
			q.rep = t.getInt("Rep");
			q.target = t.getInt("Tg");
			q.targetName = t.getString("TN");
			q.taker = t.hasUUID("By") ? t.getUUID("By") : null;
			q.progress = t.getInt("P");
			q.patrol = t.getBoolean("Patrol");
			q.contact = t.hasUUID("Contact") ? t.getUUID("Contact") : null;
			q.contactName = t.getString("ContactName");
			q.searchHint = t.getString("SearchHint");
			q.stockChecked = t.getInt("StockChecked");
			q.day = t.getLong("D");
			q.pos = t.getLong("Pos");
			return q;
		}

		public boolean ready() {
			return switch (type) {
				case HUNT, HARVEST -> progress >= count;
				case FENCE -> pos != 0 && progress >= 1;
				case WATCH -> patrol ? Integer.bitCount(progress) == 3 : progress >= WATCH_NEED;
				case COW, CHILD -> progress >= 1;
				case HOUSE -> true;
				default -> false;
			};
		}
	}

	// ------------------------------------------------------------------ предмети

	public static Item item(String id) {
		return BuiltInRegistries.ITEM.get(new ResourceLocation(id));
	}

	public static String id(Item i) {
		return BuiltInRegistries.ITEM.getKey(i).toString();
	}

	public static String itemName(String id, int n) {
		return n + " × " + new ItemStack(item(id)).getHoverName().getString();
	}

	public static int count(Inventory inv, Item item) {
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item))
				n += s.getCount();
		}
		return n;
	}

	public static void take(Inventory inv, Item item, int n) {
		for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item)) {
				int k = Math.min(n, s.getCount());
				s.shrink(k);
				n -= k;
			}
		}
	}

	public static void give(ServerPlayer sp, ItemStack st) {
		if (!sp.getInventory().add(st))
			sp.drop(st, false);
	}

	// ------------------------------------------------------------------ генерація

	private record Need(Item item, int count, int reward) {
	}

	private static Need deliver(Culture c, RandomSource r) {
		List<Need> l = new ArrayList<>(List.of(new Need(Items.BREAD, 8, 3), new Need(Items.WHEAT, 32, 3), new Need(Items.COAL, 16, 3), new Need(Items.IRON_INGOT, 6, 5),
				new Need(Items.LEATHER, 8, 4), new Need(Items.WHITE_WOOL, 10, 3), new Need(Items.PUMPKIN, 6, 3), new Need(Items.HONEY_BOTTLE, 3, 4), new Need(Items.TORCH, 32, 2),
				new Need(Items.CANDLE, 4, 3), new Need(Items.EGG, 12, 2), new Need(Items.MILK_BUCKET, 2, 3)));
		switch (c) {
			case HUTSUL -> {
				l.add(new Need(Items.SPRUCE_LOG, 24, 3));
				l.add(new Need(Items.SWEET_BERRIES, 24, 3));
			}
			case POLISSIA -> {
				l.add(new Need(Items.BROWN_MUSHROOM, 12, 3));
				l.add(new Need(Items.OAK_LOG, 24, 3));
			}
			case TATAR -> {
				l.add(new Need(Items.MELON_SLICE, 24, 3));
				l.add(new Need(Items.COOKED_MUTTON, 8, 4));
			}
			case NORD -> {
				l.add(new Need(Items.COD, 16, 3));
				l.add(new Need(Items.RABBIT_HIDE, 8, 4));
			}
			case STEP -> {
				l.add(new Need(Items.HAY_BLOCK, 6, 4));
			}
			default -> {
				l.add(new Need(Items.BEETROOT, 16, 3));
				l.add(new Need(Items.SUNFLOWER, 6, 3));
			}
		}
		return l.get(r.nextInt(l.size()));
	}

	private static String huntId(Culture culture, RandomSource rng) {
		return switch (rng.nextInt(3)) {
			case 0 -> culture == Culture.TATAR ? "minecraft:husk" : "minecraft:zombie";
			case 1 -> culture == Culture.NORD ? "minecraft:stray" : "minecraft:skeleton";
			default -> "minecraft:spider";
		};
	}


	public static String mobName(String id) {
		EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation(id));
		return t.getDescription().getString();
	}

	/** Раз на 3 дні: прибрати старі невзяті оголошення й повісити нові (до 4). */
	static void refresh(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		if (!s.extra.getBoolean("BoardRedesign")) {
			s.extra.putBoolean("BoardRedesign", true);
			s.quests.removeIf(q -> q.taker == null);
			s.questDay = -100;
			data.changed();
		}
		if (s.quests.removeIf(q -> q.type == Type.HOUSE && q.taker == null))
			data.changed();
		if (day - s.questDay < 3 && s.quests.stream().anyMatch(q -> q.type != Type.NOTICE))
			return;
		s.questDay = day;
		s.quests.removeIf(q -> q.taker == null && q.type != Type.RESTORE);
		RandomSource r = RandomSource.create(s.seed ^ day * 31L);
		int want = 3 + (s.prosperity > 50 ? 1 : 0);
		int tries = 0;
		while (s.quests.stream().filter(q -> q.taker == null).count() < want && tries++ < 20) {
			Quest q = make(l, s, r, data, day);
			if (q != null && !Region.offers(s.seed, q.type))
				continue;
			if (q != null && s.quests.stream().noneMatch(o -> o.type == q.type && (q.type == Type.HUNT || o.item.equals(q.item))))
				s.quests.add(q);
		}
		Community.boardQuests(l, s, data, day);
		// відбудувати пустку — коли вона вже не ховає таємниці
		if (s.find(BuildingType.PUSTKA) >= 0 && s.quests.stream().noneMatch(q -> q.type == Type.RESTORE) && (s.mystery != Mystery.WALLED || Mystery.solved(s) && !s.extra.getBoolean("WallSealed"))) {
			Quest q = new Quest();
			q.id = s.nextQuestId++;
			q.type = Type.RESTORE;
			q.item = id(s.culture.palette().planks.getBlock().asItem());
			q.count = 64;
			q.reward = 6;
			q.rep = 15;
			q.day = day;
			s.quests.add(q);
		}
		data.changed();
	}

	@Nullable
	private static Quest make(ServerLevel l, Settlement s, RandomSource r, SettlementData data, long day) {
		Quest q = new Quest();
		q.id = s.nextQuestId++;
		q.day = day;
		int roll = r.nextInt(100);
		if (roll >= 76)
			return Community.makeQuest(l, s, q, r, roll);
		if (roll < 30) {
			Need n = deliver(s.culture, r);
			q.type = Type.DELIVER;
			q.item = id(n.item);
			q.count = n.count;
			q.reward = n.reward;
			q.rep = 5;
		} else if (roll < 50) {
			q.type = Type.HUNT;
			q.item = huntId(s.culture, r);
			q.count = 2;
			q.reward = 5;
			q.rep = 7;
		} else if (roll < 62) {
			java.util.List<Roads.Neighbour> ns = Roads.neighbours(data, s);
			if (ns.isEmpty())
				return null;
			Roads.Neighbour n = ns.get(r.nextInt(Math.min(3, ns.size())));
			q.type = Type.LETTER;
			q.target = n.settlement() != null ? n.settlement().id : -1;
			q.targetName = n.name();
			q.item = n.dir() + ", кроків за " + n.dist() + (n.road() ? ", чумацьким шляхом" : "");
			q.count = 1;
			q.reward = 3 + Math.min(10, n.dist() / 150);
			q.rep = 6;
		} else if (roll < 71) {
			q.type = Type.WATCH;
			q.count = 1;
			q.reward = 5;
			q.rep = 8;
		} else {
			if (s.culture == Culture.TATAR)
				return null;
			q.type = Type.SALT;
			q.item = id(SettlementContent.salt);
			q.count = 16 + r.nextInt(3) * 8;
			q.reward = q.count / 2 + 4;
			q.rep = 8;
		}
		return q;
	}

	// ------------------------------------------------------------------ текст

	public static String title(Quest q) {
		return switch (q.type) {
			case DELIVER -> "Кому насправді потрібні припаси";
			case HUNT -> "Нічний пролом";
			case LETTER -> "Лист, який хтось не хотів отримати";
			case WATCH -> "Ніч, коли варта не спала";
			case SALT -> "Нечесна міра солі";
			case RESTORE -> "Хата, з якої всі втекли";
			case FENCE -> "Де зникає тин";
			case COW -> "Корова не загубилася просто так";
			case HARVEST -> "Жнива й чужий врожай";
			case CHILD -> "Стежка, якої не було вчора";
			case TOLOKA -> "Будівля, про яку сперечалася громада · " + q.targetName;
			case NOTICE -> q.targetName;
			case HOUSE -> "Хата для свого";
		};
	}

	public static String text(Quest q) {
		String body = switch (q.type) {
			case DELIVER -> "У засіках майже порожньо. Збери " + itemName(q.item, q.count) + " для того, хто їх попросив.";
			case HUNT -> "Захисти околиці селища від нечисті (" + mobName(q.item) + "). Знешкоджено: " + Math.min(q.progress, q.count) + "/" + q.count + "."
					+ (q.searchHint.isEmpty() ? "" : " " + q.searchHint);
			case LETTER -> "Передай запечатаний лист у селищі " + q.targetName + (q.item.isEmpty() ? "" : " (" + q.item + ")")
					+ (q.contactName.isEmpty() ? ". Розпитай господаря шинку." : ". Адресат: " + q.contactName + ".");
			case WATCH -> q.patrol ? "Після дев’ятої вечора обійди пости: " + q.targetName + ". Оглянуто: " + Integer.bitCount(q.progress) + "/3."
					: "Постережи селище вночі. Відстояно: " + Math.min(100, q.progress * 100 / WATCH_NEED) + "%.";
			case SALT -> "Частина солі змокла в дорозі. Потрібно " + q.count + " сухих мішечків від чумаків або з кримськотатарського селища."
					+ (q.contact != null && q.stockChecked == 0 ? " Спершу оглянь поставку разом із шинкарем." : "");
			case RESTORE -> "Дах пустки останню зливу не пережив. Збери " + itemName(q.item, q.count) + ", щоб громада полагодила хату для нових мешканців.";
			case FENCE -> q.pos != 0 ? "За худобою лишився пролом. Постав секцію тину біля " + q.targetName + "."
					: "Збери " + itemName(q.item, q.count) + " для пошкодженої огорожі.";
			case COW -> "Корова " + q.targetName + " зірвалася з прив'язі. Приведи її пшеницею або мотузкою."
					+ (q.taker != null && q.progress == 0 ? " " + Community.where(q) : q.progress > 0 ? " Корова вдома!" : "");
			case HARVEST -> "Збери стиглий урожай на " + (q.targetName.isEmpty() ? "городах селища" : "ниві " + q.targetName) + ". Зібрано: "
					+ Math.min(q.progress, q.count) + "/" + q.count + ".";
			case CHILD -> q.targetName + " пішли по ягоди й не повернулися! Знайди дитину."
					+ (q.taker != null && q.progress == 0 ? " " + Community.where(q) : q.progress > 0 ? " Дитина в безпеці!" : "");
			case TOLOKA -> "Кожна справа на дошці відповідає іншій потребі громади. На цей проєкт потрібно " + itemName(q.item, q.count) + ".";
			case NOTICE -> q.item;
			case HOUSE -> "Раніше взята справа громади.";
		};
		return q.type == Type.LETTER || q.contactName.isEmpty() ? body : body + " Замовник: " + q.contactName + ".";
	}

	@Nullable
	public static Quest byId(Settlement s, int id) {
		for (Quest q : s.quests)
			if (q.id == id)
				return q;
		return null;
	}

	// ------------------------------------------------------------------ дії гравця біля дошки

	static void accept(ServerPlayer sp, Settlement s, int id, SettlementData data) {
		Quest q = byId(s, id);
		if (q == null || q.taker != null || q.type == Type.HOUSE)
			return;
		int rep = s.rep(sp.getUUID());
		if (rep <= -20) {
			sp.displayClientMessage(Component.literal("§cЛюди тобі не довіряють. Спершу помирись із громадою."), true);
			return;
		}
		if (q.type == Type.NOTICE) {
			sp.displayClientMessage(Component.literal("§7Це оголошення — просто прочитай і запам'ятай."), true);
			return;
		}
		if (!Community.canAccept(sp, s, q, rep))
			return;
		if (q.type == Type.RESTORE && rep < 15) {
			sp.displayClientMessage(Component.literal("§7Таку справу доручать лише знайомій людині (репутація від 15)."), true);
			return;
		}
		long mine = s.quests.stream().filter(o -> sp.getUUID().equals(o.taker)).count();
		if (mine >= 3) {
			sp.displayClientMessage(Component.literal("§7Ти вже взяв три справи в цьому селищі."), true);
			return;
		}
		if (q.type == Type.HUNT && !prepareHunt(sp.serverLevel(), s, q)) {
			sp.displayClientMessage(Component.literal("Поки що вартові не знайшли безпечного підходу до пролому."), true);
			return;
		}
		q.taker = sp.getUUID();
		q.progress = 0;
		q.stockChecked = 0;
		if (q.type == Type.WATCH) {
			List<Building> posts = patrolPosts(s);
			q.patrol = posts.size() == 3;
			q.targetName = String.join(", ", posts.stream().map(b -> b.type().title).toList());
		}
		Resident contact = contactFor(q.type == Type.LETTER ? data.byId(q.target) : s, q);
		q.contact = contact == null ? null : contact.uuid;
		q.contactName = contact == null ? "" : contact.name;
		if (q.type == Type.LETTER) {
			ItemStack letter = new ItemStack(SettlementContent.letter);
			CompoundTag t = letter.getOrCreateTag();
			t.putInt("From", s.id);
			t.putInt("To", q.target);
			t.putString("ToName", q.targetName);
			t.putInt("Quest", q.id);
			t.putString("Text", "Лист із " + s.kindOf() + " " + s.name + ". Печатку не ламати. Передати "
					+ (q.contactName.isEmpty() ? "господарю шинку в " + q.targetName : "особисто: " + q.contactName) + ".");
			letter.setHoverName(Component.literal("§fЛист до селища " + q.targetName));
			give(sp, letter);
		}
		Community.accepted(sp, s, q);
		if (q.taker == null)
			return;
		QuestPresentation.show(sp, QuestPresentation.ERRAND, title(q),
				q.contactName.isEmpty() ? "Записано в доручення." : q.type == Type.LETTER ? "Адресат: " + q.contactName : "Замовник: " + q.contactName);
		data.changed();
		VillageNet.syncJournal(sp);
	}

	static void abandon(ServerPlayer sp, Settlement s, int id, SettlementData data) {
		Quest q = byId(s, id);
		if (q == null || !sp.getUUID().equals(q.taker))
			return;
		q.taker = null;
		q.progress = 0;
		if (q.type == Type.HUNT && q.pos != 0)
			clearHunt(sp.serverLevel(), s, q);
		if (q.type == Type.COW || q.type == Type.CHILD)
			Community.cancelSearch(sp.serverLevel(), q);
		if (q.type == Type.HOUSE || q.type == Type.LETTER || q.type == Type.COW || q.type == Type.CHILD)
			s.quests.remove(q);
		sp.displayClientMessage(Component.literal("§7Ти відмовився від справи."), true);
		data.changed();
		VillageNet.syncJournal(sp);
	}

	static void turnIn(ServerPlayer sp, Settlement s, int id, SettlementData data) {
		turnIn(sp, s, id, data, false);
	}

	private static void turnIn(ServerPlayer sp, Settlement s, int id, SettlementData data, boolean inPerson) {
		Quest q = byId(s, id);
		if (q == null || !sp.getUUID().equals(q.taker))
			return;
		if (!inPerson && q.type != Type.LETTER && contactAvailable(s, q)) {
			sp.displayClientMessage(Component.literal("Завершити справу можна в розмові з " + q.contactName + "."), true);
			return;
		}
		switch (q.type) {
			case NOTICE -> {
				return;
			}
			case FENCE -> {
				if (q.pos != 0) {
					var pos = net.minecraft.core.BlockPos.of(q.pos);
					if (!q.ready() || !sp.serverLevel().isLoaded(pos)
							|| !sp.serverLevel().getBlockState(pos).is(net.minecraft.tags.BlockTags.FENCES)) {
						sp.displayClientMessage(Component.literal("Тин ще треба полагодити."), true);
						return;
					}
				} else if (!takeMaterials(sp, q))
					return;
			}
			case DELIVER, SALT, RESTORE, TOLOKA -> {
				if (q.type == Type.TOLOKA && !Community.canBuild(s, q)) {
					sp.displayClientMessage(Component.literal("Громада вже має роботу. Матеріали залишаються в тебе."), true);
					return;
				}
				if (q.type == Type.DELIVER && s.find(BuildingType.GRANARY) >= 0) {
					Item supplied = item(q.item);
					if (count(sp.getInventory(), supplied) < q.count || !RuralFarm.storeDelivery(sp.serverLevel(), s, new ItemStack(supplied, q.count))) {
						sp.displayClientMessage(Component.literal("Для здачі потрібна вся поставка і вільне місце в громадській коморі."), true);
						return;
					}
				}
				if (!takeMaterials(sp, q))
					return;
			}
			case HUNT, WATCH, COW, CHILD, HARVEST -> {
				if (!q.ready()) {
					sp.displayClientMessage(Component.literal("§7Справу ще не зроблено."), true);
					return;
				}
			}
			case LETTER -> {
				sp.displayClientMessage(Component.literal("§7Лист треба віднести адресату в селищі " + q.targetName + (q.item.isEmpty() ? "" : " (" + q.item + ")") + "."), true);
				return;
			}
		}
		complete(sp, s, q, data);
	}

	private static boolean takeMaterials(ServerPlayer sp, Quest q) {
		Item it = item(q.item);
		if (count(sp.getInventory(), it) < q.count) {
			sp.displayClientMessage(Component.literal("Ще бракує: потрібно " + itemName(q.item, q.count) + "."), true);
			return false;
		}
		take(sp.getInventory(), it, q.count);
		return true;
	}

	/** Чи цей лист — до цього селища (і до того, що на час листа ще не було відоме, — за назвою). */
	static boolean letterFor(@Nullable CompoundTag t, Settlement here) {
		if (t == null || !t.contains("From"))
			return false;
		int to = t.getInt("To");
		return to >= 0 ? to == here.id : here.name.equals(t.getString("ToName"));
	}

	static boolean contactAvailable(Settlement s, Quest q) {
		Resident r = q.contact == null ? null : s.resident(q.contact);
		return r != null && !r.dead;
	}

	private static @Nullable Resident contactFor(@Nullable Settlement s, Quest q) {
		if (s == null)
			return null;
		int home = q.type == Type.COW ? q.target : -1;
		if (q.type == Type.CHILD)
			home = s.residents.stream().filter(r -> r.uuid.toString().equals(q.item)).mapToInt(r -> r.home).findFirst().orElse(-1);
		Profession preferred = switch (q.type) {
			case LETTER, SALT -> Profession.INNKEEPER;
			case DELIVER, HARVEST -> Profession.FARMER;
			case RESTORE, FENCE, TOLOKA -> Profession.CARPENTER;
			default -> null;
		};
		Resident fallback = null;
		for (Resident r : s.residents) {
			if (r.dead || r.child)
				continue;
			if ((home >= 0 && r.home == home) || (preferred != null && r.profession == preferred))
				return r;
			if (fallback == null || r.elder && !fallback.elder)
				fallback = r;
		}
		return fallback;
	}

	private static boolean isContact(ServerPlayer player, SettlerEntity settler, Quest q) {
		return q.type != Type.LETTER && player.getUUID().equals(q.taker) && settler.getUUID().equals(q.contact);
	}

	private record Letter(ItemStack stack, Settlement from, Quest quest) {
	}

	private static @Nullable Letter carriedLetter(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		for (int slot = 0; slot < sp.getInventory().getContainerSize(); slot++) {
			ItemStack stack = sp.getInventory().getItem(slot);
			if (!stack.is(SettlementContent.letter) || !letterFor(stack.getTag(), s))
				continue;
			CompoundTag tag = stack.getOrCreateTag();
			Settlement origin = data.byId(tag.getInt("From"));
			Quest q = origin == null ? null : byId(origin, tag.getInt("Quest"));
			if (q == null || q.type != Type.LETTER || !sp.getUUID().equals(q.taker))
				continue;
			Resident r = contactAvailable(s, q) ? s.resident(q.contact) : contactFor(s, q);
			if (r != null && r.uuid.equals(e.getUUID()))
				return new Letter(stack, origin, q);
		}
		return null;
	}

	static void options(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data, net.minecraft.nbt.ListTag options, int action) {
		if (carriedLetter(sp, e, s, data) != null)
			Services.opt(options, "Передати запечатаний лист", action, -1);
		for (Quest q : s.quests)
			if (isContact(sp, e, q))
				Services.opt(options, title(q), action, q.id);
	}

	static String discuss(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data, int id) {
		Letter letter = id == -1 ? carriedLetter(sp, e, s, data) : null;
		if (letter != null) {
			letter.stack.shrink(1);
			s.addRep(sp.getUUID(), 3);
			complete(sp, letter.from, letter.quest, data);
			ItemStack reply = new ItemStack(SettlementContent.letter);
			reply.setHoverName(Component.literal("Відповідь із селища " + s.name));
			reply.getOrCreateTag().putString("Text", "Лист отримано. Дякуємо, що доправили його запечатаним. Передайте вітання громаді.");
			give(sp, reply);
			return "Лист цілий, печатка на місці. Ось моя відповідь і плата за дорогу.";
		}
		Quest q = byId(s, id);
		if (q == null || !isContact(sp, e, q))
			return "На тебе тут немає такої справи з дошки.";
		if (q.type == Type.SALT && q.stockChecked == 0) {
			q.stockChecked = 1;
			data.changed();
			VillageNet.syncJournal(sp);
			e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			return "Дивись, на цих мішечках мокра нитка. Таке довго не пролежить. Принеси чистої солі, звіримо міру й розрахуємось.";
		}
		turnIn(sp, s, q.id, data, true);
		return byId(s, q.id) == null ? "Домовились. Дякую, що прийшов до мене." : text(q);
	}

	private static List<Building> patrolPosts(Settlement s) {
		List<Building> posts = new ArrayList<>();
		for (BuildingType type : List.of(BuildingType.SQUARE, BuildingType.BARN, BuildingType.TAVERN,
				BuildingType.SMITHY, BuildingType.SHRINE)) {
			int index = s.find(type);
			if (index >= 0)
				posts.add(s.buildings.get(index));
			if (posts.size() == 3)
				break;
		}
		return posts;
	}

	public static int copperReward(Quest q) {
		return switch (q.type) {
			case HOUSE, NOTICE -> 0;
			case DELIVER -> Math.min(25, Math.max(8, q.reward * 4));
			case HUNT, WATCH -> 18;
			case LETTER -> Math.min(35, 17 + q.reward);
			case SALT -> Math.min(25, 12 + q.count / 3);
			case RESTORE, TOLOKA -> 30;
			case FENCE -> 12;
			case COW -> 20;
			case HARVEST -> 14;
			case CHILD -> 25;
		};
	}

	private static int boardTrust(ServerLevel level, Settlement s, Quest q, UUID player) {
		CompoundTag counters = s.extra.getCompound("ErrandTrust");
		String key = player + ":" + q.type.name();
		CompoundTag count = counters.getCompound(key);
		long day = Village.day(level);
		int done = day - count.getLong("Day") < 3 ? count.getInt("Count") : 0;
		count.putInt("Count", Math.min(3, done + 1));
		count.putLong("Day", day);
		counters.put(key, count);
		s.extra.put("ErrandTrust", counters);
		return done >= 2 ? 0 : Math.min(4, Math.max(2, q.rep / 3));
	}

	private static void complete(ServerPlayer sp, Settlement s, Quest q, SettlementData data) {
		if (!s.quests.remove(q))
			return;
		int payout = copperReward(q);
		Economy.award(sp, payout);
		int before = s.rep(sp.getUUID());
		int after = s.trust(sp.getUUID(), boardTrust(sp.serverLevel(), s, q, sp.getUUID()), title(q));
		s.prosperity = Math.min(100, s.prosperity + (q.type == Type.RESTORE ? 10 : 3));
		if (q.type == Type.RESTORE)
			Growth.restorePustka(sp.serverLevel(), s, data);
		Community.questDone(sp, s, q, data);
		String reward = payout > 0 ? Economy.format(payout) : "";
		String itemReward = switch (q.type) {
			case COW -> "відро молока";
			case HARVEST -> "6 хлібин";
			case CHILD -> "2 пляшечки меду";
			case LETTER -> "лист-відповідь";
			default -> "";
		};
		if (!itemReward.isEmpty())
			reward += (reward.isEmpty() ? "" : " · ") + itemReward;
		String attitude = SettlementData.repTitle(before).equals(SettlementData.repTitle(after)) ? ""
				: "Ставлення: " + SettlementData.repTitle(before) + " → " + SettlementData.repTitle(after) + ".";
		String outcome = q.type == Type.TOLOKA ? "Громада розпочала підготовку до толоки."
				: q.type == Type.RESTORE ? "Громада отримала матеріали для відбудови."
				: q.contactName.isEmpty() ? "Громада прийняла виконану роботу." : q.contactName + " прийняв(-ла) виконану роботу.";
		QuestPresentation.record(sp, s.name, title(q), outcome + (attitude.isEmpty() ? "" : " " + attitude), reward);
		net.mcreator.mythologyolenchik.quest.Adventurer.award(sp, "board/" + q.type.name(), switch (q.type) {
			case DELIVER, FENCE, COW, HARVEST -> 10;
			case LETTER, SALT, CHILD -> 15;
			case HUNT, WATCH, RESTORE -> 20;
			case TOLOKA, HOUSE -> 25;
			case NOTICE -> 0;
		});
		QuestPresentation.show(sp, QuestPresentation.ERRAND, title(q), reward.isEmpty() ? outcome : "Оплата: " + reward);
		if (!attitude.isEmpty())
			sp.displayClientMessage(Component.literal(attitude), true);
		data.changed();
		VillageNet.syncJournal(sp);
	}

	// ------------------------------------------------------------------ прогрес

	static void killed(ServerPlayer sp, Entity victim, SettlementData data) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
		boolean any = false;
		for (Settlement s : data.all())
			for (Quest q : s.quests)
				if (q.type == Type.HUNT && sp.getUUID().equals(q.taker) && q.item.equals(id) && q.progress < q.count
						&& sp.serverLevel().dimension() == net.minecraft.world.level.Level.OVERWORLD
						&& (q.pos == 0 && victim.blockPosition().closerThan(s.center, s.radius + 12)
								|| q.pos != 0 && huntMob(victim, s, q))) {
					q.progress++;
					any = true;
					sp.displayClientMessage(Component.literal("§7" + title(q) + ": " + q.progress + "/" + q.count + (q.ready() ? " §a— повертайся до дошки" : "")), true);
				}
		if (any) {
			data.changed();
			VillageNet.syncJournal(sp);
		}
	}

	private static boolean prepareHunt(ServerLevel level, Settlement s, Quest q) {
		for (int attempt = 0; attempt < 24; attempt++) {
			double angle = attempt * Math.PI / 12;
			int distance = s.radius + 4 + attempt % 3 * 4;
			BlockPos column = s.center.offset((int) Math.round(Math.cos(angle) * distance), 0,
					(int) Math.round(Math.sin(angle) * distance));
			if (!level.isLoaded(column))
				continue;
			BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
			if (!level.getFluidState(surface).isEmpty() || !level.getBlockState(surface.above()).isAir()
					|| !level.getBlockState(surface.below()).isFaceSturdy(level, surface.below(), net.minecraft.core.Direction.UP))
				continue;
			q.pos = surface.asLong();
			q.searchHint = "Сліди ведуть за двори, " + SettlementEvents.direction(surface.getX() - s.center.getX(), surface.getZ() - s.center.getZ())
					+ " від майдану. Обійди околицю вночі.";
			return true;
		}
		return false;
	}

	private static boolean huntMob(Entity entity, Settlement s, Quest q) {
		CompoundTag tag = entity.getPersistentData();
		return tag.contains("BoardHunt") && tag.getInt("BoardHunt") == q.id && tag.getInt("BoardVillage") == s.id;
	}

	private static void clearHunt(ServerLevel level, Settlement s, Quest q) {
		for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(BlockPos.of(q.pos)).inflate(30), e -> huntMob(e, s, q)))
			mob.discard();
	}

	static void tickHunts(ServerLevel level, Settlement s) {
		for (Quest q : s.quests) {
			if (q.type != Type.HUNT || q.taker == null || q.pos == 0 || q.ready())
				continue;
			BlockPos site = BlockPos.of(q.pos);
			if (!level.isPositionEntityTicking(site))
				continue;
			ServerPlayer player = level.getPlayerByUUID(q.taker) instanceof ServerPlayer sp ? sp : null;
			if (!Mystery.night(level) || player == null || !player.blockPosition().closerThan(site, 32)) {
				clearHunt(level, s, q);
				continue;
			}
			int alive = level.getEntitiesOfClass(Mob.class, new AABB(site).inflate(30), e -> e.isAlive() && huntMob(e, s, q)).size();
			if (alive >= q.count - q.progress)
				continue;
			EntityType<?> type = EntityType.byString(q.item).orElse(null);
			if (type == null || !(type.create(level) instanceof Mob mob) || !(mob instanceof Enemy))
				continue;
			BlockPos column = site.offset(level.random.nextInt(7) - 3, 0, level.random.nextInt(7) - 3);
			if (!level.isPositionEntityTicking(column))
				continue;
			BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
			mob.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
			if (!level.noCollision(mob) || !level.getFluidState(at).isEmpty() || !level.getFluidState(at.below()).isEmpty())
				continue;
			mob.getPersistentData().putInt("BoardHunt", q.id);
			mob.getPersistentData().putInt("BoardVillage", s.id);
			mob.setPersistenceRequired();
			mob.restrictTo(site, 15);
			mob.setTarget(player);
			if (level.addFreshEntity(mob))
				level.playSound(null, at, SoundEvents.GRAVEL_STEP, SoundSource.HOSTILE, 1.3F, .65F);
		}
	}

	/** Щосекунди, поки гравець у селищі вночі. */
	static void watch(ServerPlayer sp, Settlement s, SettlementData data) {
		for (Quest q : s.quests)
			if (q.type == Type.WATCH && sp.getUUID().equals(q.taker) && !q.ready()) {
				if (q.patrol) {
					List<Building> posts = patrolPosts(s);
					if (posts.size() != 3) {
						q.patrol = false;
						q.progress = 0;
						data.changed();
						continue;
					}
					for (int i = 0; i < posts.size(); i++) {
						if ((q.progress & 1 << i) != 0 || !sp.blockPosition().closerThan(posts.get(i).door(), 6))
							continue;
						q.progress |= 1 << i;
						String event = switch (i) {
							case 0 -> "За рогом шелест. Кішка пірнула під лавку.";
							case 1 -> "Двері тримаються. Усередині хтось переставляє відра.";
							default -> "Під дверима свіжі сліди. Засув відхилився від удару.";
						};
						sp.serverLevel().playSound(null, posts.get(i).door(), i == 0 ? SoundEvents.CAT_AMBIENT
								: i == 1 ? SoundEvents.BARREL_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.9F);
						sp.displayClientMessage(Component.literal(event + (q.ready() ? " Обхід скінчено." : "")), false);
						data.changed();
						VillageNet.syncJournal(sp);
						break;
					}
					continue;
				}
				q.progress++;
				if (q.progress % 24 == 0 || q.ready())
					sp.displayClientMessage(Component.literal("§7Нічна варта: " + Math.min(100, q.progress * 100 / WATCH_NEED) + "%" + (q.ready() ? " §a— світає, можна йти до дошки" : "")), true);
				data.changed();
			}
	}

	// ================================================================== особисті прохання жителів

	private static final Item[][] PROF_NEEDS = {
			/* FARMER */ {Items.BONE_MEAL, Items.PUMPKIN_SEEDS, Items.IRON_HOE},
			/* SMITH */ {Items.COAL, Items.IRON_INGOT, Items.LAVA_BUCKET},
			/* PRIEST */ {Items.CANDLE, Items.HONEYCOMB, Items.BOOK},
			/* INNKEEPER */ {Items.SUGAR, Items.SWEET_BERRIES, Items.GLASS_BOTTLE},
			/* MILLER */ {Items.WHEAT, Items.HAY_BLOCK, Items.STRING},
			/* WEAVER */ {Items.WHITE_WOOL, Items.RED_DYE, Items.STRING},
			/* POTTER */ {Items.CLAY_BALL, Items.BRICK, Items.BLUE_DYE},
			/* BEEKEEPER */ {Items.DANDELION, Items.POPPY, Items.GLASS_BOTTLE},
			/* HERBALIST */ {Items.BROWN_MUSHROOM, Items.SPIDER_EYE, Items.GLOW_BERRIES},
			/* SHEPHERD */ {Items.WHEAT, Items.LEAD, Items.SHEARS},
			/* CHILD */ {Items.COOKIE, Items.APPLE, Items.HONEY_BOTTLE},
			/* CHUMAK */ {Items.BREAD, Items.LEATHER, Items.COOKED_BEEF},
			/* FISHER */ {Items.STRING, Items.BREAD, Items.OAK_BOAT},
			/* COOPER */ {Items.OAK_LOG, Items.IRON_INGOT, Items.STICK},
			/* SHOEMAKER */ {Items.LEATHER, Items.STRING, Items.RABBIT_HIDE},
			/* TEACHER */ {Items.PAPER, Items.INK_SAC, Items.FEATHER},
			/* KOBZAR */ {Items.BREAD, Items.HONEY_BOTTLE, Items.STRING},
			/* LIRNYK */ {Items.BREAD, Items.HONEY_BOTTLE, Items.STRING},
			/* GYPSY */ {Items.IRON_INGOT, Items.COAL, Items.LEATHER},
			/* HOSTLER */ {Items.HAY_BLOCK, Items.APPLE, Items.LEATHER},
			/* CARPENTER */ {Items.OAK_LOG, Items.IRON_INGOT, Items.STICK},
			/* TAILOR */ {Items.WHITE_WOOL, Items.STRING, Items.RED_DYE},
			/* BASKETMAKER */ {Items.SUGAR_CANE, Items.STICK, Items.BREAD},
			/* BAKER */ {Items.WHEAT, Items.EGG, Items.SUGAR},
			/* BUTCHER */ {Items.SALMON, Items.COAL, Items.IRON_INGOT},
			/* GROCER */ {Items.TORCH, Items.LEATHER, Items.CANDLE},
			/* SCRIBE */ {Items.PAPER, Items.INK_SAC, Items.FEATHER},
			/* STOREKEEPER */ {Items.OAK_PLANKS, Items.IRON_INGOT, Items.CHEST},
			/* BATHKEEPER */ {Items.OAK_LOG, Items.BIRCH_LEAVES, Items.BUCKET},
			/* FISHMONGER */ {Items.COD, Items.SALMON, Items.ICE},
			/* GREENGROCER */ {Items.CARROT, Items.POTATO, Items.BEETROOT},
			/* CLOTHIER */ {Items.WHITE_WOOL, Items.STRING, Items.BLUE_DYE},
			/* ARMORER */ {Items.IRON_INGOT, Items.COAL, Items.LEATHER},
			/* JEWELER */ {Items.GOLD_INGOT, Items.AMETHYST_SHARD, Items.LAPIS_LAZULI},
			/* SADDLER */ {Items.LEATHER, Items.STRING, Items.IRON_INGOT},
			/* JUDGE */ {Items.PAPER, Items.BOOK, Items.CANDLE},
			/* POSTMASTER */ {Items.PAPER, Items.FEATHER, Items.LEATHER},
			/* DOCTOR */ {Items.GLASS_BOTTLE, Items.HONEY_BOTTLE, Items.WHITE_WOOL},
			/* LIBRARIAN */ {Items.BOOK, Items.PAPER, Items.LEATHER},
			/* MERCHANT */ {Items.WHEAT, Items.LEATHER, Items.IRON_INGOT},
			/* GRAVEDIGGER */ {Items.CANDLE, Items.SPRUCE_PLANKS, Items.STONE},
			/* PUPPETEER */ {Items.WHITE_WOOL, Items.STICK, Items.RED_DYE},
			/* GAMESMASTER */ {Items.OAK_PLANKS, Items.BLACK_DYE, Items.WHITE_DYE}};
	private static final int[][] PROF_COUNTS = {{12, 6, 1}, {16, 6, 1}, {4, 4, 2}, {10, 16, 6}, {32, 3, 8}, {8, 4, 12}, {16, 16, 4}, {8, 8, 6}, {8, 4, 8}, {24, 2, 1},
			{4, 3, 1}, {8, 6, 6}, {12, 6, 1}, {12, 6, 16}, {8, 12, 6}, {16, 6, 6}, {4, 2, 6}, {4, 2, 6}, {8, 12, 6}, {6, 12, 8}, {16, 4, 16}, {8, 12, 4}, {24, 16, 3},
			{32, 12, 16}, {8, 16, 4}, {32, 6, 8}, {24, 6, 8}, {24, 6, 2}, {32, 24, 2},
			{16, 16, 8}, {24, 24, 16}, {16, 16, 4}, {8, 16, 6}, {4, 8, 12}, {12, 12, 4}, {24, 3, 8}, {24, 16, 8}, {12, 4, 12}, {6, 24, 8}, {48, 16, 12}, {6, 24, 24}, {8, 16, 4}, {16, 4, 4}};

	/** Придумати жителеві прохання (раз на кілька днів). */
	static void ensureRequest(ServerLevel l, Settlement s, Resident r, @Nullable Building home) {
		long day = Village.day(l);
		if (r.reqKind != 0 || day - r.reqDay < 2)
			return;
		RandomSource rnd = RandomSource.create(r.uuid.getLeastSignificantBits() ^ day);
		r.reqDay = day;
		boolean owner = !r.child && home != null && (home.type() == BuildingType.HOUSE || home.type() == BuildingType.RICH_HOUSE) && s.upgrade(r.home) < 5;
		if (owner && rnd.nextInt(3) == 0) {
			int lvl = s.upgrade(r.home);
			Item[] mats = {Items.FLOWER_POT, s.culture.palette().planks.getBlock().asItem(), Items.LANTERN, Items.HONEYCOMB, Items.WHITE_WOOL};
			int[] cnt = {4, 24, 2, 6, 12};
			r.reqKind = 2;
			r.reqItem = id(mats[lvl % 5]);
			r.reqCount = cnt[lvl % 5];
			r.reqReward = 2;
		} else {
			int p = Math.min(r.profession.ordinal(), PROF_NEEDS.length - 1);
			int k = rnd.nextInt(3);
			r.reqKind = 1;
			r.reqItem = id(PROF_NEEDS[p][k]);
			r.reqCount = PROF_COUNTS[p][k];
			r.reqReward = 2 + rnd.nextInt(4);
		}
		r.reqTaker = null;
	}

	public static String requestText(Resident r) {
		if (r.reqKind == 1)
			return "Чи не принесеш мені " + itemName(r.reqItem, r.reqCount) + "? Оплата · " + Economy.format(requestCopper(r)) + ".";
		if (r.reqKind == 2)
			return "Хочу хату до ладу привести. Принеси " + itemName(r.reqItem, r.reqCount) + " — і подивишся, яка гарна стане!";
		return "";
	}

	private static int requestCopper(Resident r) {
		return r.reqReward <= 0 ? 0 : Math.min(60, Math.max(20, r.reqReward * 9));
	}

	/** Взяти або здати прохання. */
	static void request(ServerPlayer sp, Settlement s, Resident r, SettlementData data) {
		if (r.reqKind == 0)
			return;
		if (r.reqTaker == null) {
			r.reqTaker = sp.getUUID();
			sp.displayClientMessage(Component.literal("§e✎ Прохання: " + r.name + " — " + itemName(r.reqItem, r.reqCount)), false);
			data.changed();
			VillageNet.syncJournal(sp);
			return;
		}
		if (!sp.getUUID().equals(r.reqTaker))
			return;
		Item it = item(r.reqItem);
		if (count(sp.getInventory(), it) < r.reqCount) {
			sp.displayClientMessage(Component.literal("§7Ще бракує: " + itemName(r.reqItem, r.reqCount) + "."), true);
			return;
		}
		take(sp.getInventory(), it, r.reqCount);
		int kind = r.reqKind;
		int payout = requestCopper(r);
		Economy.award(sp, payout);
		String title = kind == 2 ? "Хата до ладу" : "Замовлення майстра";
		int before = s.rep(sp.getUUID());
		int after = s.trust(sp.getUUID(), kind == 2 ? 8 : 5, title + " · " + r.name);
		s.prosperity = Math.min(100, s.prosperity + 2);
		r.reqKind = 0;
		r.reqTaker = null;
		r.reqDay = Village.day(sp.level());
		String reward = payout > 0 ? Economy.format(payout) : "";
		String result = kind == 2 ? "Господарство отримало матеріали для ремонту." : "Майстер отримав замовлені матеріали.";
		if (!SettlementData.repTitle(before).equals(SettlementData.repTitle(after)))
			result += " Ставлення: " + SettlementData.repTitle(before) + " → " + SettlementData.repTitle(after) + ".";
		QuestPresentation.record(sp, s.name + " · " + r.name, title, result, reward);
		net.mcreator.mythologyolenchik.quest.Adventurer.award(sp, kind == 2 ? "personal/P02" : "personal/P01", 15);
		QuestPresentation.show(sp, QuestPresentation.ERRAND, title, reward.isEmpty() ? result : "Оплата: " + reward);
		if (kind == 2)
			Growth.upgradeHouse(sp.serverLevel(), s, r.home, data);
		data.changed();
		VillageNet.syncJournal(sp);
	}
}
