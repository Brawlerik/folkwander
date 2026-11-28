package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Розбійники замість ванільних рейдів. Рідко, удень: спершу шляхом прибігає листоноша до старійшини — «розбійники йдуть
 * дорогою!». Чоловіки біжать додому по вила й стають на краю села, де шлях заходить у село; жінки, діти й старі ховаються по
 * хатах. Розбійників небагато (3–5): ідуть тим самим шляхом, стають за околицею, отаман вимагає викуп. Старійшина виходить
 * назустріч: якщо оборонців не менше, ніж розбійників, — «не дамо!», і б'ються; якщо менше — громада платить. Гравець може
 * сам заплатити отаманові (громада вдячна) або вдарити першим. Хто вбив розбійника — громаді друг. Загиблих селян ховають, як
 * завжди. Ніхто не з'являється на очах: і листоноша, і ватага виходять з-за обрію шляхом.
 */
final class Bandits {
	static final String KEY = "Raid", NPC = "Raid";
	static final int IDLE = 0, NEWS = 1, ARM = 2, MARCH = 3, DEMAND = 4, FIGHT = 5, LEAVE = 6;
	static final int MESSENGER = 0, OTAMAN = 1, BANDIT = 2, DEFENDER = 3, ELDER = 4;
	static final int PAY = 135;
	private static final String[] NICK = {"Кривошия", "Чорнобривий", "Безвухий", "Рябий", "Вовкулака", "Гострозуб", "Кривий", "Лихо", "Шибайголова", "Пугач"};

	private Bandits() {
	}

	// ------------------------------------------------------------------ хто є хто

	static boolean involved(SettlerEntity e) {
		return e.getPersistentData().contains(NPC, Tag.TAG_COMPOUND);
	}

	private static CompoundTag tag(SettlerEntity e) {
		return e.getPersistentData().getCompound(NPC);
	}

	static int role(SettlerEntity e) {
		return involved(e) ? tag(e).getInt("Role") : -1;
	}

	static boolean isBandit(SettlerEntity e) {
		int r = role(e);
		return r == OTAMAN || r == BANDIT;
	}

	/** Жителі, якими зараз керує напад (оборонці, старійшина): звичайний розклад їм не до діла. */
	static boolean busy(SettlerEntity e) {
		return involved(e);
	}

	/** Для квесту ратуші «Загроза місту»: покликати ватагу зараз. null — пішла; інакше — чому ні. */
	static String startRaid(ServerLevel l, Settlement s, SettlementData data) {
		CompoundTag r = raid(s);
		if (r.getInt("Phase") != IDLE)
			return null;
		String res = start(l, s, data, r, true);
		return raid(s).getInt("Phase") != IDLE ? null : res;
	}

	static boolean raiding(Settlement s) {
		return raid(s).getInt("Phase") != IDLE;
	}

	private static CompoundTag raid(Settlement s) {
		return s.extra.getCompound(KEY);
	}

	private static void save(Settlement s, CompoundTag r, SettlementData data) {
		s.extra.put(KEY, r);
		data.changed();
	}

	// ------------------------------------------------------------------ шлях до села

	private record Way(int road, List<int[]> pts, int edge, int out) {
		/** Точка шляху на k кроків від краю села назовні (від'ємне — усередину). */
		int[] at(int k) {
			return pts.get(Math.max(0, Math.min(pts.size() - 1, edge + out * k)));
		}

		int idx(int k) {
			return Math.max(0, Math.min(pts.size() - 1, edge + out * k));
		}

		/** Поперечний напрям шляху біля краю (для шеренги). */
		Vec3 across() {
			int[] a = at(-3), b = at(6);
			double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1, Math.hypot(dx, dz));
			return new Vec3(-dz / len, 0, dx / len);
		}

		Vec3 outward() {
			Vec3 c = across();
			return new Vec3(c.z, 0, -c.x);
		}
	}

	@Nullable
	private static Way way(SettlementData data, Settlement s, int roadIndex) {
		for (Roads.Connection c : Roads.connections(data)) {
			if (roadIndex >= 0 && c.index() != roadIndex || c.from() != s && c.to() != s)
				continue;
			List<int[]> pts = c.points();
			int[] a = pts.get(0), b = pts.get(pts.size() - 1);
			boolean start = Math.hypot(a[0] - s.center.getX(), a[1] - s.center.getZ()) < Math.hypot(b[0] - s.center.getX(), b[1] - s.center.getZ());
			int out = start ? 1 : -1;
			for (int i = start ? 0 : pts.size() - 1; i >= 0 && i < pts.size(); i += out) {
				int[] p = pts.get(i);
				if (Math.hypot(p[0] - s.center.getX(), p[1] - s.center.getZ()) > s.radius + 4) {
					if (Math.abs(i - (start ? 0 : pts.size() - 1)) + 100 < pts.size())
						return new Way(c.index(), pts, i, out);
					break;
				}
			}
		}
		return null;
	}

	private static BlockPos ground(ServerLevel l, double x, double z) {
		return l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x, 0, z));
	}

	private static BlockPos ground(ServerLevel l, int[] p) {
		return ground(l, p[0] + 0.5, p[1] + 0.5);
	}

	// ------------------------------------------------------------------ подія

	/** Раз на секунду для селища, поруч із яким гравець. */
	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		CompoundTag r = raid(s);
		int phase = r.getInt("Phase");
		long now = l.getGameTime(), day = Village.day(l);
		int h = Village.hour(l);
		if (phase == IDLE) {
			if (r.getLong("Next") == 0) {
				r.putLong("Next", day + 4 + l.random.nextInt(6));
				save(s, r, data);
				return;
			}
			if (day < r.getLong("Next") || h < 8 || h > 14 || l.getDifficulty() == Difficulty.PEACEFUL || s.inn() || l.random.nextInt(500) != 0)
				return;
			start(l, s, data, r, false);
			return;
		}
		Way w = way(data, s, r.getInt("Road"));
		if (w == null || now - r.getLong("Begin") > 30000 || now < r.getLong("Begin")) {
			finish(l, s, data, r, 0);
			return;
		}
		List<SettlerEntity> bandits = members(l, r, "B"), defenders = members(l, r, "D");
		bandits.removeIf(b -> tag(b).getBoolean("Flee"));
		defenders.removeIf(d -> tag(d).getBoolean("Flee"));
		if (phase >= ARM && phase <= FIGHT)
			hide(l, s);
		switch (phase) {
			case NEWS -> {
				SettlerEntity m = one(l, r, "M");
				if (m == null || tag(m).getBoolean("Arrived") || now - r.getLong("T") > 2400)
					arm(l, s, data, r, w);
			}
			case ARM -> {
				if (now - r.getLong("T") >= 500 && spawnBandits(l, s, data, r, w)) {
					r.putInt("Phase", MARCH);
					r.putLong("T", now);
					save(s, r, data);
				}
			}
			case MARCH -> {
				SettlerEntity o = one(l, r, "O");
				int[] parley = w.at(6);
				if (o == null || o.distanceToSqr(parley[0] + 0.5, o.getY(), parley[1] + 0.5) < 12 || now - r.getLong("T") > 3600) {
					r.putInt("Phase", DEMAND);
					r.putLong("T", now);
					save(s, r, data);
					Growth.announce(l, s, "§c" + (o != null ? o.getName().getString() : "Отаман") + " кричить з-за околиці: «Гей, громадо! Давай викуп — " + r.getInt("Ransom")
							+ " смарагдів, — і підемо з миром! А ні — пеняйте на себе!»");
				}
				if (struck(bandits))
					fight(l, s, data, r);
			}
			case DEMAND -> {
				if (struck(bandits)) {
					fight(l, s, data, r);
					return;
				}
				if (now - r.getLong("T") > 1400) {
					SettlerEntity elder = one(l, r, "E");
					if (defenders.size() >= bandits.size()) {
						if (elder != null)
							elder.say("Не буде вам нічого! Хлопці — гони їх із нашої землі!");
						Growth.announce(l, s, "§6Старійшина відмовив розбійникам. Чоловіки з вилами йдуть на ватагу!");
						fight(l, s, data, r);
					} else {
						if (elder != null)
							elder.say("Беріть... та йдіть собі. Сили в нас нема з вами битися.");
						Growth.announce(l, s, "§7Громада " + s.kindOf() + " " + s.name + " віддала розбійникам викуп. Ватага йде геть, сміючись.");
						leave(l, s, data, r);
					}
				}
			}
			case FIGHT -> {
				if (bandits.isEmpty()) {
					victory(l, s, data, r);
				} else if (defenders.isEmpty() && now - r.getLong("T") > 200) {
					Growth.announce(l, s, "§cРозбійники розігнали оборонців і пограбували " + s.kind() + " " + s.name + "! Ватага йде геть з награбованим.");
					leave(l, s, data, r);
				}
			}
			case LEAVE -> {
				if (members(l, r, "B").isEmpty() || now - r.getLong("T") > 4800)
					finish(l, s, data, r, 0);
			}
			default -> {
			}
		}
	}

	private static boolean struck(List<SettlerEntity> bandits) {
		for (SettlerEntity b : bandits)
			if (b.getLastHurtByMob() != null && b.tickCount - b.getLastHurtByMobTimestamp() < 200)
				return true;
		return false;
	}

	/** Почати: листоноша вибігає з-за обрію шляхом. */
	static String start(ServerLevel l, Settlement s, SettlementData data, CompoundTag r, boolean forced) {
		Way w = way(data, s, -1);
		if (w == null)
			return "§7До селища не веде жоден готовий шлях — розбійникам нема звідки прийти.";
		SettlerEntity m = null;
		for (int k : new int[] {60, 75, 90, 50}) {
			m = spawn(l, s, w, k, MESSENGER, 0, r);
			if (m != null)
				break;
		}
		if (m == null)
			return "§7Не вдалося випустити листоношу (шлях за 50–90 кроків від села не завантажений або там гравець).";
		long now = l.getGameTime();
		r.putInt("Phase", NEWS);
		r.putLong("Begin", now);
		r.putLong("T", now);
		r.putInt("Road", w.road());
		r.putUUID("M", m.getUUID());
		int men = candidates(l, s).size();
		int n = Math.max(3, Math.min(5, 2 + men / 3));
		r.putInt("N", n);
		r.putInt("Ransom", 8 + n * 3);
		r.put("B", new ListTag());
		r.put("D", new ListTag());
		r.put("Helpers", new ListTag());
		tag(m).putLong("Begin", now);
		save(s, r, data);
		return "§aЛистоноша мчить верхи шляхом до " + s.kindOf() + " " + s.name + ": за ним — " + n + " розбійників.";
	}

	@Nullable
	private static SettlerEntity spawn(ServerLevel l, Settlement s, Way w, int k, int role, int idx, CompoundTag r) {
		int[] p = w.at(k);
		BlockPos feet = ground(l, p);
		if (!l.isPositionEntityTicking(feet) || l.getNearestPlayer(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, 40, false) != null
				|| !l.getFluidState(feet.below()).isEmpty())
			return null;
		Vec3 side = w.across().scale(role == MESSENGER ? 0 : (idx % 2 == 0 ? 1 : -1) * (idx + 1) / 2 * 1.2);
		SettlerEntity e = SettlementContent.settler.create(l);
		if (e == null)
			return null;
		Culture c = role == MESSENGER ? s.culture : l.random.nextBoolean() ? s.culture : Culture.STEP;
		String name;
		if (role == MESSENGER)
			name = "Листоноша " + PeopleNames.first(c, false, l.random);
		else if (role == OTAMAN)
			name = "Отаман " + NICK[l.random.nextInt(NICK.length)];
		else
			name = "Харциз " + PeopleNames.first(c, false, l.random);
		e.setupTraveler(s, c, role == MESSENGER ? Profession.FARMER : Profession.CHUMAK, false, name, role == MESSENGER ? 1 : new int[] {1, 2, 4}[l.random.nextInt(3)]);
		CompoundTag j = new CompoundTag();
		j.putInt("S", s.id);
		j.putInt("Role", role);
		j.putInt("I", idx);
		j.putInt("Idx", w.idx(k));
		j.putLong("Begin", r.getLong("Begin"));
		e.getPersistentData().put(NPC, j);
		if (role == OTAMAN)
			e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		else if (role == BANDIT)
			e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(l.random.nextBoolean() ? Items.IRON_AXE : Items.STONE_AXE));
		if (role != MESSENGER) {
			e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(role == OTAMAN ? 30 : 22);
			e.setHealth(e.getMaxHealth());
		}
		e.moveTo(feet.getX() + 0.5 + side.x, feet.getY(), feet.getZ() + 0.5 + side.z, l.random.nextFloat() * 360, 0);
		if (!l.noCollision(e))
			return null;
		TravelerHorseEntity horse = null;
		if (role == MESSENGER) {
			// листоноша — верхи: кінь баский, як поштові в конюха на станції
			horse = SettlementContent.travelerHorse.create(l);
			if (horse == null)
				return null;
			horse.moveTo(e.getX(), e.getY(), e.getZ(), e.getYRot(), 0);
			horse.setTamed(true);
			horse.setAge(0);
			horse.setOwnerUUID(e.getUUID());
			horse.equipSaddle(null);
			horse.setVariant(net.minecraft.world.entity.animal.horse.Variant.values()[l.random.nextInt(net.minecraft.world.entity.animal.horse.Variant.values().length)]);
			horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.31 + l.random.nextDouble() * 0.03);
			if (!l.noCollision(horse) || !l.getBlockState(feet.above(2)).getCollisionShape(l, feet.above(2)).isEmpty() || !l.addFreshEntity(horse))
				return null;
			j.putUUID("Horse", horse.getUUID());
		}
		if (!l.addFreshEntity(e)) {
			if (horse != null)
				horse.discard();
			return null;
		}
		if (horse != null)
			e.startRiding(horse, true);
		return e;
	}

	/** Кінь листоноші (живий). */
	@Nullable
	private static TravelerHorseEntity horse(ServerLevel l, CompoundTag j) {
		return j.hasUUID("Horse") && l.getEntity(j.getUUID("Horse")) instanceof TravelerHorseEntity h && h.isAlive() ? h : null;
	}

	/** Листоноша зникає за обрієм — і його кінь з ним (як нікого нема поруч). */
	private static void vanish(ServerLevel l, SettlerEntity e, CompoundTag j) {
		TravelerHorseEntity h = horse(l, j);
		if (h != null && l.getNearestPlayer(h, 48) == null) {
			e.stopRiding();
			h.discard();
		}
		e.discard();
	}

	/** Дорослі чоловіки селища (не старі, не хворі, не піп) — кожен має вдома вила. */
	private static List<SettlerEntity> candidates(ServerLevel l, Settlement s) {
		return l.getEntitiesOfClass(SettlerEntity.class, new AABB(s.center).inflate(s.radius + 24, 40, s.radius + 24),
				e -> e.settlementId() == s.id && !e.isWanderer() && !e.child() && !e.female() && !e.elder() && !e.ill() && !e.corpse() && e.isAlive()
						&& e.profession() != Profession.PRIEST && !involved(e));
	}

	@Nullable
	private static SettlerEntity elderOf(ServerLevel l, Settlement s) {
		int eb = s.find(BuildingType.ELDER);
		List<SettlerEntity> all = l.getEntitiesOfClass(SettlerEntity.class, new AABB(s.center).inflate(s.radius + 24, 40, s.radius + 24),
				e -> e.settlementId() == s.id && !e.isWanderer() && !e.child() && !e.corpse() && e.isAlive() && !involved(e));
		for (SettlerEntity e : all)
			if (eb >= 0 && e.homeIndex() == eb && !e.female())
				return e;
		for (SettlerEntity e : all)
			if (e.elder() && !e.female())
				return e;
		return null;
	}

	/** Листоноша прибіг — дзвонять на сполох; чоловіки по вила. */
	private static void arm(ServerLevel l, Settlement s, SettlementData data, CompoundTag r, Way w) {
		long now = l.getGameTime();
		r.putInt("Phase", ARM);
		r.putLong("T", now);
		ListTag d = new ListTag();
		List<SettlerEntity> men = candidates(l, s);
		men.sort((a, b) -> Double.compare(a.distanceToSqr(s.center.getX(), s.center.getY(), s.center.getZ()), b.distanceToSqr(s.center.getX(), s.center.getY(),
				s.center.getZ())));
		int i = 0;
		for (SettlerEntity m : men) {
			if (i >= 9)
				break;
			CompoundTag j = new CompoundTag();
			j.putInt("S", s.id);
			j.putInt("Role", DEFENDER);
			j.putInt("I", i++);
			j.putLong("Begin", r.getLong("Begin"));
			m.getPersistentData().put(NPC, j);
			m.leaveSpot();
			d.add(StringTag.valueOf(m.getUUID().toString()));
		}
		r.put("D", d);
		SettlerEntity elder = elderOf(l, s);
		if (elder != null) {
			CompoundTag j = new CompoundTag();
			j.putInt("S", s.id);
			j.putInt("Role", ELDER);
			j.putLong("Begin", r.getLong("Begin"));
			elder.getPersistentData().put(NPC, j);
			elder.leaveSpot();
			r.putUUID("E", elder.getUUID());
		}
		save(s, r, data);
		BlockPos bell = s.square();
		l.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, 0.8F);
		Growth.announce(l, s, "§cЛистоноша прибіг до старійшини: «Розбійники йдуть дорогою!» Дзвонять на сполох — чоловіки біжать по вила, жінки й діти ховаються по хатах. ("
				+ d.size() + " оборонців)");
	}

	private static boolean spawnBandits(ServerLevel l, Settlement s, SettlementData data, CompoundTag r, Way w) {
		int n = r.getInt("N");
		ListTag b = r.getList("B", Tag.TAG_STRING);
		for (int k : new int[] {65, 80, 55}) {
			List<SettlerEntity> made = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				SettlerEntity e = spawn(l, s, w, k + i, i == 0 ? OTAMAN : BANDIT, i, r);
				if (e == null)
					break;
				made.add(e);
			}
			if (made.size() == n) {
				for (SettlerEntity e : made)
					b.add(StringTag.valueOf(e.getUUID().toString()));
				r.put("B", b);
				r.putUUID("O", made.get(0).getUUID());
				save(s, r, data);
				return true;
			}
			for (SettlerEntity e : made)
				e.discard();
		}
		return false;
	}

	private static void fight(ServerLevel l, Settlement s, SettlementData data, CompoundTag r) {
		r.putInt("Phase", FIGHT);
		r.putLong("T", l.getGameTime());
		save(s, r, data);
		SettlerEntity o = one(l, r, "O");
		if (o != null)
			o.say("А, так?! Ріж їх, хлопці!");
	}

	private static void leave(ServerLevel l, Settlement s, SettlementData data, CompoundTag r) {
		r.putInt("Phase", LEAVE);
		r.putLong("T", l.getGameTime());
		save(s, r, data);
		release(l, r);
	}

	private static void victory(ServerLevel l, Settlement s, SettlementData data, CompoundTag r) {
		Growth.announce(l, s, "§a" + s.Kind() + " " + s.name + " відбилося від розбійників! Слава оборонцям!");
		for (SettlerEntity d : members(l, r, "D")) {
			d.feel(Emotions.JOY, 600);
			d.say(new String[] {"Отак їм! Будуть знати, як до нас лізти!", "Тікають, аж закурилось!", "Ну й гуляли ж вила по їхніх спинах!"}[l.random.nextInt(3)]);
		}
		for (Tag t : r.getList("Helpers", Tag.TAG_STRING)) {
			ServerPlayer sp = l.getServer().getPlayerList().getPlayer(UUID.fromString(t.getAsString()));
			if (sp != null) {
				s.addRep(sp.getUUID(), 10);
				sp.displayClientMessage(Component.literal("§6Громада " + s.kindOf() + " " + s.name + " дякує тобі за оборону! (+10 до шани)"), false);
			}
		}
		finish(l, s, data, r, 0);
	}

	/** Кінець: оборонці кладуть вила й ідуть по хатах; хто з розбійників живий — іде геть; наступний напад — не скоро. */
	private static void finish(ServerLevel l, Settlement s, SettlementData data, CompoundTag r, int unused) {
		release(l, r);
		for (SettlerEntity b : members(l, r, "B"))
			tag(b).putBoolean("Flee", true);
		SettlerEntity m = one(l, r, "M");
		if (m != null)
			tag(m).putBoolean("Flee", true);
		CompoundTag fresh = new CompoundTag();
		fresh.putLong("Next", Village.day(l) + 7 + l.random.nextInt(7));
		s.extra.put(KEY, fresh);
		data.changed();
	}

	private static void release(ServerLevel l, CompoundTag r) {
		List<SettlerEntity> folk = members(l, r, "D");
		SettlerEntity e = one(l, r, "E");
		if (e != null)
			folk.add(e);
		for (SettlerEntity d : folk) {
			d.getPersistentData().remove(NPC);
			d.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			if (d.getPose() == net.minecraft.world.entity.Pose.STANDING)
				d.travelActivity(SettlerEntity.IDLE);
			d.replanTravel();
		}
	}

	/** Хто не б'ється — ховається по хатах, поки небезпечно. */
	private static void hide(ServerLevel l, Settlement s) {
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new AABB(s.center).inflate(s.radius + 16, 30, s.radius + 16),
				e -> e.settlementId() == s.id && !e.isWanderer() && !involved(e) && !e.corpse()))
			e.scare(60);
	}

	private static List<SettlerEntity> members(ServerLevel l, CompoundTag r, String key) {
		List<SettlerEntity> out = new ArrayList<>();
		for (Tag t : r.getList(key, Tag.TAG_STRING))
			if (l.getEntity(UUID.fromString(t.getAsString())) instanceof SettlerEntity e && e.isAlive() && !e.corpse())
				out.add(e);
		return out;
	}

	@Nullable
	private static SettlerEntity one(ServerLevel l, CompoundTag r, String key) {
		return r.hasUUID(key) && l.getEntity(r.getUUID(key)) instanceof SettlerEntity e && e.isAlive() && !e.corpse() ? e : null;
	}

	// ------------------------------------------------------------------ люди

	/** Раз на пів секунди для кожного учасника. */
	static void tickNpc(SettlerEntity e) {
		if (!involved(e) || e.tickCount % 10 != 5 || !(e.level() instanceof ServerLevel l))
			return;
		CompoundTag j = tag(e);
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(j.getInt("S"));
		CompoundTag r = s == null ? new CompoundTag() : raid(s);
		int role = j.getInt("Role");
		boolean stale = s == null || r.getInt("Phase") == IDLE || r.getLong("Begin") != j.getLong("Begin");
		if (role == DEFENDER || role == ELDER) {
			if (stale) {
				e.getPersistentData().remove(NPC);
				e.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				e.replanTravel();
				return;
			}
		} else if (stale)
			j.putBoolean("Flee", true);
		if (e.travelPaused() && !j.getBoolean("Flee") && r.getInt("Phase") != FIGHT) {
			e.getNavigation().stop();
			return;
		}
		Way w = s == null ? null : way(data, s, r.contains("Road") ? r.getInt("Road") : -1);
		if (j.getBoolean("Flee")) {
			away(l, e, j, w);
			return;
		}
		if (w == null)
			return;
		int phase = r.getInt("Phase");
		switch (role) {
			case MESSENGER -> messenger(l, e, j, s, w);
			case OTAMAN, BANDIT -> bandit(l, e, j, s, r, w, phase);
			case DEFENDER -> defender(l, e, j, s, r, w, phase);
			case ELDER -> elder(l, e, j, s, r, w, phase);
			default -> {
			}
		}
	}

	private static void go(SettlerEntity e, double x, double y, double z, double speed) {
		net.minecraft.world.entity.Mob mover = e.getVehicle() instanceof TravelerHorseEntity h ? h : e;
		if (mover != e)
			speed = Math.min(1.0, speed); // кінь листоноші й так баский (0,31–0,34)
		var nav = mover.getNavigation();
		if (nav.isDone() || nav.getTargetPos() == null || nav.getTargetPos().distToCenterSqr(x, y, z) > 2.5 || e.tickCount % 40 == 5)
			nav.moveTo(x, y, z, speed);
	}

	private static boolean near(SettlerEntity e, double x, double z, double d) {
		double dx = e.getX() - x, dz = e.getZ() - z;
		return dx * dx + dz * dz < d * d;
	}

	/** Шляхом: від поточної точки до мети target (індекс точки), на кілька кроків наперед. */
	private static void alongRoad(SettlerEntity e, CompoundTag j, Way w, int target, double speed) {
		int idx = j.getInt("Idx"), dir = Integer.signum(target - idx);
		if (dir == 0) {
			int[] p = w.pts().get(target);
			go(e, p[0] + 0.5, e.getY(), p[1] + 0.5, speed);
			return;
		}
		idx = JourneyPath.advance(w.pts(), idx, dir, e.getX(), e.getY(), e.getZ());
		if (!JourneyPath.valid(idx, w.pts().size()))
			idx = target;
		j.putInt("Idx", idx);
		int ahead = dir > 0 ? Math.min(target, idx + 5) : Math.max(target, idx - 5);
		int[] p = w.pts().get(Math.max(0, Math.min(w.pts().size() - 1, ahead)));
		go(e, p[0] + 0.5, e.getY(), p[1] + 0.5, speed);
	}

	/** Геть із села шляхом; за обрієм — зникнути. */
	private static void away(ServerLevel l, SettlerEntity e, CompoundTag j, @Nullable Way w) {
		boolean seen = l.getNearestPlayer(e, 40) != null;
		if (l.getNearestPlayer(e, 128) == null || w == null && !seen) {
			vanish(l, e, j);
			return;
		}
		if (w == null)
			return;
		int far = w.idx(95);
		if (Math.abs(j.getInt("Idx") - w.edge()) > 70 && !seen) {
			vanish(l, e, j);
			return;
		}
		if (e.activity() != SettlerEntity.IDLE)
			e.travelActivity(SettlerEntity.IDLE);
		// листоноша спершу сідає на свого коня (стоїть прив'язаний біля хати старійшини)
		TravelerHorseEntity h = horse(l, j);
		if (h != null && e.getVehicle() == null) {
			if (e.distanceToSqr(h) > 5) {
				go(e, h.getX(), h.getY(), h.getZ(), 0.95);
				return;
			}
			if (h.getPassengers().isEmpty()) {
				h.clearRestriction();
				e.startRiding(h, true);
			}
		}
		alongRoad(e, j, w, far, e.getHealth() < 8 ? 1.15 : 0.95);
	}

	private static void messenger(ServerLevel l, SettlerEntity e, CompoundTag j, Settlement s, Way w) {
		if (j.getBoolean("Arrived")) {
			BlockPos sq = s.square();
			if (!near(e, sq.getX() + 0.5, sq.getZ() + 0.5, 4))
				go(e, sq.getX() + 0.5, sq.getY(), sq.getZ() + 0.5, 0.7);
			else if (e.activity() != SettlerEntity.TALK)
				e.travelActivity(SettlerEntity.TALK);
			return;
		}
		// бігом шляхом до краю села, далі — до хати старійшини
		if (Math.abs(j.getInt("Idx") - w.edge()) > 3) {
			alongRoad(e, j, w, w.edge(), 1.2);
			if (l.random.nextInt(12) == 0)
				e.say("Розбійники! Розбійники йдуть дорогою!");
			return;
		}
		BlockPos goal = s.square();
		int eb = s.find(BuildingType.ELDER);
		Building b = eb >= 0 ? s.building(eb) : null;
		if (b != null)
			goal = b.door();
		if (near(e, goal.getX() + 0.5, goal.getZ() + 0.5, e.getVehicle() != null ? 5 : 3.5)) {
			j.putBoolean("Arrived", true);
			// зіскочив із коня; кінь лишається прив'язаний тут же
			if (e.getVehicle() instanceof TravelerHorseEntity h) {
				e.stopRiding();
				h.getNavigation().stop();
				h.restrictTo(h.blockPosition(), 2);
			}
			e.say("Біда, старійшино! Розбійники йдуть дорогою — я їх бачив, ледве втік!");
			return;
		}
		go(e, goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.2);
	}

	private static void bandit(ServerLevel l, SettlerEntity e, CompoundTag j, Settlement s, CompoundTag r, Way w, int phase) {
		if (e.getHealth() < 7) {
			j.putBoolean("Flee", true);
			e.say("Ой, рятуйте! Тікаймо, братці!");
			return;
		}
		int i = j.getInt("I");
		if (phase == MARCH || phase == DEMAND) {
			// стати за околицею: отаман попереду, ватага півколом за ним
			int[] p = w.at(6 + (i == 0 ? 0 : 2));
			Vec3 side = w.across().scale(i == 0 ? 0 : (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 1.6);
			double x = p[0] + 0.5 + side.x, z = p[1] + 0.5 + side.z;
			if (Math.abs(j.getInt("Idx") - w.idx(8)) > 3 && !near(e, x, z, 6))
				alongRoad(e, j, w, w.idx(7), 0.7);
			else if (!near(e, x, z, 1.1))
				go(e, x, e.getY(), z, 0.6);
			else {
				e.getNavigation().stop();
				int[] in = w.at(-6);
				e.getLookControl().setLookAt(in[0] + 0.5, e.getEyeY(), in[1] + 0.5);
				if (phase == DEMAND && i == 0 && l.random.nextInt(14) == 0)
					e.say(new String[] {"Ну що, громадо, думайте швидше! " + Services.price(r.getInt("Ransom")) + "!", "Не дасте по-доброму — візьмемо самі!",
							"Старий, не тягни, бо пожалкуєш!"}[l.random.nextInt(3)]);
			}
			return;
		}
		if (phase == FIGHT) {
			LivingEntity t = enemy(l, e, r, true);
			if (t == null) {
				// нема з ким битися — у село, по добро
				BlockPos sq = s.square();
				go(e, sq.getX() + 0.5, sq.getY(), sq.getZ() + 0.5, 0.8);
				return;
			}
			strike(e, t, e.getMainHandItem().is(Items.IRON_SWORD) ? 6 : 5);
			return;
		}
		if (phase == LEAVE)
			j.putBoolean("Flee", true);
	}

	private static void defender(ServerLevel l, SettlerEntity e, CompoundTag j, Settlement s, CompoundTag r, Way w, int phase) {
		if (e.getHealth() < 7 && phase == FIGHT) {
			// поранений — додому
			j.putBoolean("Flee", true);
		}
		if (j.getBoolean("Flee")) {
			Building hb = s.building(e.homeIndex());
			if (hb != null) {
				BlockPos in = Village.inside(hb, s.culture);
				go(e, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 1.0);
			}
			return;
		}
		// спершу додому — по вила
		if (!j.getBoolean("Armed")) {
			Building hb = s.building(e.homeIndex());
			BlockPos in = hb == null ? null : Village.inside(hb, s.culture);
			if (in == null || near(e, in.getX() + 0.5, in.getZ() + 0.5, 2.2) || l.getGameTime() - r.getLong("T") > 900 && phase != ARM) {
				j.putBoolean("Armed", true);
				e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SettlementContent.pitchfork));
				l.playSound(null, e.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.NEUTRAL, 0.6F, 1.1F);
			} else {
				go(e, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 1.05);
				if (e.activity() != SettlerEntity.IDLE)
					e.travelActivity(SettlerEntity.IDLE);
				return;
			}
		}
		if (phase == FIGHT) {
			LivingEntity t = enemy(l, e, r, false);
			if (t != null) {
				strike(e, t, 5);
				if (l.random.nextInt(30) == 0)
					e.say(new String[] {"А ну геть із нашого села!", "На вила його!", "Тримайся, куме!"}[l.random.nextInt(3)]);
				return;
			}
		}
		// шеренга на краю села, де шлях заходить у село
		int i = j.getInt("I");
		int[] p = w.at(-1);
		Vec3 side = w.across().scale((i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 1.4);
		double x = p[0] + 0.5 + side.x, z = p[1] + 0.5 + side.z;
		if (!near(e, x, z, 1.1)) {
			go(e, x, e.getY(), z, 0.95);
			if (e.activity() != SettlerEntity.IDLE)
				e.travelActivity(SettlerEntity.IDLE);
			return;
		}
		e.getNavigation().stop();
		int[] o = w.at(8);
		e.getLookControl().setLookAt(o[0] + 0.5, e.getEyeY(), o[1] + 0.5);
	}

	private static void elder(ServerLevel l, SettlerEntity e, CompoundTag j, Settlement s, CompoundTag r, Way w, int phase) {
		if (phase == FIGHT) {
			// старий не б'ється — іде до хати
			Building hb = s.building(e.homeIndex());
			if (hb != null) {
				BlockPos in = Village.inside(hb, s.culture);
				go(e, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 0.8);
			}
			return;
		}
		int[] p = w.at(phase == DEMAND ? 3 : -2);
		double x = p[0] + 0.5, z = p[1] + 0.5;
		if (!near(e, x, z, 1.2)) {
			go(e, x, e.getY(), z, 0.7);
			if (e.activity() != SettlerEntity.IDLE)
				e.travelActivity(SettlerEntity.IDLE);
			return;
		}
		e.getNavigation().stop();
		int[] o = w.at(8);
		e.getLookControl().setLookAt(o[0] + 0.5, e.getEyeY(), o[1] + 0.5);
		if (phase == DEMAND && !j.getBoolean("Spoke")) {
			j.putBoolean("Spoke", true);
			e.say("Чого прийшли, люди недобрі? Нема в нас для вас скарбів — самі ледве зиму перебули.");
		}
		if (e.activity() != SettlerEntity.TALK)
			e.travelActivity(SettlerEntity.TALK);
	}

	/** Найближчий супротивник: для розбійника — оборонець чи гравець, що вдарив; для оборонця — розбійник. */
	@Nullable
	private static LivingEntity enemy(ServerLevel l, SettlerEntity e, CompoundTag r, boolean bandit) {
		LivingEntity best = null;
		double bd = 24 * 24;
		for (SettlerEntity o : members(l, r, bandit ? "D" : "B")) {
			if (tag(o).getBoolean("Flee"))
				continue;
			double d = o.distanceToSqr(e);
			if (d < bd) {
				bd = d;
				best = o;
			}
		}
		if (bandit && e.getLastHurtByMob() instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(e) < Math.min(bd, 16 * 16))
			best = p;
		return best;
	}

	/** Підійти й ударити (не частіше разу на секунду). */
	private static void strike(SettlerEntity e, LivingEntity t, float damage) {
		if (e.activity() != SettlerEntity.IDLE)
			e.travelActivity(SettlerEntity.IDLE);
		e.getLookControl().setLookAt(t, 30, 30);
		if (e.distanceToSqr(t) > 2.6 * 2.6) {
			e.getNavigation().moveTo(t, 1.0);
			return;
		}
		e.getNavigation().stop();
		CompoundTag j = tag(e);
		if (e.tickCount - j.getInt("Hit") < 20)
			return;
		j.putInt("Hit", e.tickCount);
		e.swing(InteractionHand.MAIN_HAND);
		if (t.hurt(e.damageSources().mobAttack(e), damage)) {
			double dx = e.getX() - t.getX(), dz = e.getZ() - t.getZ();
			t.knockback(0.35, dx, dz);
		}
	}

	// ------------------------------------------------------------------ гравець

	/** Розбійника вбито гравцем: громаді — друг, з тіла — трохи награбованого. */
	static void killed(ServerPlayer sp, SettlerEntity b, SettlementData data) {
		Settlement s = data.byId(tag(b).getInt("S"));
		b.spawnAtLocation(new ItemStack(Items.EMERALD, 1 + sp.getRandom().nextInt(tag(b).getInt("Role") == OTAMAN ? 5 : 3)));
		if (s == null)
			return;
		s.addRep(sp.getUUID(), 5);
		CompoundTag r = raid(s);
		ListTag h = r.getList("Helpers", Tag.TAG_STRING);
		String id = sp.getUUID().toString();
		boolean has = false;
		for (Tag t : h)
			has |= t.getAsString().equals(id);
		if (!has)
			h.add(StringTag.valueOf(id));
		r.put("Helpers", h);
		save(s, r, data);
		sp.displayClientMessage(Component.literal("§6Ти побив розбійника! Громада " + s.kindOf() + " " + s.name + " цього не забуде."), false);
	}

	static String greeting(SettlerEntity e) {
		return switch (role(e)) {
			case MESSENGER -> "Ой, біда! Розбійники йдуть дорогою — ледве ноги виніс!";
			case OTAMAN -> "Чого тобі? Хочеш — плати за громаду викуп, і розійдемось по-доброму. А ні — не лізь під руку.";
			case BANDIT -> "Іди-но, поки цілий. Отаман говорить — не я.";
			case ELDER -> "Ох, не до розмов зараз — лихо під селом.";
			default -> "Розбійники під селом! Тримаю вила міцніше — не пустимо!";
		};
	}

	static void options(ServerPlayer sp, SettlerEntity e, ListTag opts) {
		if (role(e) != OTAMAN)
			return;
		Settlement s = SettlementData.get(sp.serverLevel()).byId(tag(e).getInt("S"));
		if (s != null && raid(s).getInt("Phase") >= MARCH && raid(s).getInt("Phase") <= DEMAND)
			Services.opt(opts, "Дати викуп за громаду — " + Services.price(raid(s).getInt("Ransom")), PAY);
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		if (a != PAY || role(e) != OTAMAN)
			return;
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(tag(e).getInt("S"));
		if (s == null)
			return;
		CompoundTag r = raid(s);
		if (r.getInt("Phase") < MARCH || r.getInt("Phase") > DEMAND) {
			Dialogue.open(sp, e, "Пізно торгуватися.");
			return;
		}
		if (!Services.pay(sp, r.getInt("Ransom"))) {
			Dialogue.open(sp, e, "Ха! З порожньою кишенею — та в купці? " + Services.price(r.getInt("Ransom")) + ", щонайменше.");
			return;
		}
		Dialogue.open(sp, e, "Оце розмова! Бувай, громадо, — ще зайдемо... колись. Гайда, хлопці!");
		s.addRep(sp.getUUID(), 12);
		sp.displayClientMessage(Component.literal("§6Ти заплатив за громаду викуп. " + s.Kind() + " " + s.name + " тобі вдячне. (+12 до шани)"), false);
		Growth.announce(l, s, "§6" + sp.getName().getString() + " заплатив розбійникам викуп за все селище. Ватага йде геть.");
		leave(l, s, data, r);
	}

	// ------------------------------------------------------------------ перевірка

	static String debug(ServerPlayer sp, boolean now) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(sp.blockPosition(), 64);
		if (s == null)
			return "§7Стань у селищі чи біля нього.";
		CompoundTag r = raid(s);
		if (now) {
			if (r.getInt("Phase") != IDLE)
				return "§7На " + s.kind() + " " + s.name + " уже йдуть розбійники.";
			return start(l, s, data, r, true);
		}
		String[] ph = {"тихо", "біжить листоноша", "збираються з вилами", "ватага йде шляхом", "отаман вимагає викуп", "бій", "ватага відходить"};
		int p = r.getInt("Phase");
		return "§6" + s.Kind() + " " + s.name + ": " + ph[Math.min(ph.length - 1, p)] + (p == IDLE ? ", наступний напад — не раніше дня " + r.getLong("Next") + " (зараз "
				+ Village.day(l) + ")" : ", розбійників " + members(l, r, "B").size() + ", оборонців " + members(l, r, "D").size()) + ". §7/olenchik rozbiynyky zaraz — почати.";
	}
}
