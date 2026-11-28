package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;

/**
 * Народні свята. Рік у селищах — 24 дні; кожне свято має свій день року і свій народ.
 * У свято ніхто не працює, зранку служба, а потім — колядки, писанки, вогнище або гостина.
 */
public enum Festivals {
	RIZDVO("Різдво", Kind.CAROL, 0, true, false, false,
			"Свята вечеря, а ввечері діти й парубки ходять по хатах колядувати. Почастуй колядників — і тебе згадають добрим словом."),
	VELYKDEN("Великдень", Kind.EGGS, 6, true, false, false, "Після служби люди христосуються й дарують одне одному писанки. Приходь на майдан."),
	KUPALA("Івана Купала", Kind.FIRE, 12, true, false, false, "Уночі на майдані палять купальське вогнище, водять хороводи. Хто перестрибне вогонь — тому щастя."),
	OBZHYNKY("Обжинки", Kind.FEAST, 18, true, false, false, "Кінець жнив: на майдані гостина, співи, коровай. Гостей частують."),
	KHIDIRLEZ("Хидирлез", Kind.FIRE, 6, false, true, false, "Свято весни: увечері розкладають вогнище, через нього стрибають на щастя, співають і танцюють."),
	KURBAN("Курбан-байрам", Kind.FEAST, 14, false, true, false, "Велике свято: після намазу — спільна гостина, кожного гостя пригощають."),
	ORAZA("Ораза-байрам", Kind.EGGS, 20, false, true, false, "Кінець посту: ходять у гості, дітям і гостям дарують солодощі."),
	YOL("Йоль", Kind.FEAST, 0, false, false, true, "Середина зими: гостина на майдані, пиво й пісні, дідух біля вогню."),
	MIDSUMMER("Сонцеворот", Kind.FIRE, 12, false, false, true, "Найкоротша ніч: вогнище на майдані, танці до півночі.");

	public enum Kind {
		/** колядки ввечері 17–22 */
		CAROL(17, 22),
		/** подарунки на майдані 10–17 */
		EGGS(10, 17),
		/** вогнище 19–24 */
		FIRE(19, 24),
		/** гостина на майдані 12–19 */
		FEAST(12, 19);

		public final int from, to;

		Kind(int from, int to) {
			this.from = from;
			this.to = to;
		}
	}

	public static final int YEAR = 24;
	/** Світ починається навесні (за два дні — Великдень), а не з Різдва. */
	public static final int START = 4;
	public final String title, text;
	public final Kind kind;
	public final int day;
	private final boolean ukr, tatar, nord;

	Festivals(String title, Kind kind, int day, boolean ukr, boolean tatar, boolean nord, String text) {
		this.title = title;
		this.kind = kind;
		this.day = day;
		this.ukr = ukr;
		this.tatar = tatar;
		this.nord = nord;
		this.text = text;
	}

	boolean of(Culture c) {
		return c == Culture.TATAR ? tatar : c == Culture.NORD ? nord : ukr;
	}

	/** Свято сьогодні (або null). */
	@Nullable
	public static Festivals today(Level l, Culture c) {
		int d = Village.dayOfYear(l);
		for (Festivals f : values())
			if (f.day == d && f.of(c))
				return f;
		return null;
	}

	/** Чи зараз святкові години. */
	@Nullable
	public static Festivals now(Level l, Culture c) {
		Festivals f = today(l, c);
		int h = Village.hour(l);
		return f != null && h >= f.kind.from && h < f.kind.to ? f : null;
	}

	/** Рядок для дошки й записника. */
	public static String next(Level l, Culture c) {
		return next(l, c, true);
	}

	public static String next(Level l, Culture c, boolean full) {
		Festivals t = today(l, c);
		if (t != null)
			return "Сьогодні свято — " + t.title + "!" + (full ? " " + t.text : "");
		int d = Village.dayOfYear(l);
		Festivals best = null;
		int in = YEAR + 1;
		for (Festivals f : values())
			if (f.of(c)) {
				int k = Math.floorMod(f.day - d, YEAR);
				if (k > 0 && k < in) {
					in = k;
					best = f;
				}
			}
		return best == null ? "" : "Найближче свято: " + best.title + " — " + (in == 1 ? "завтра" : "через " + in + " дн.");
	}

	// ------------------------------------------------------------------ тік селища

	private static final Map<UUID, Long> JUMPED = new HashMap<>();

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		Festivals f = today(l, s.culture);
		if (f != null && s.festivalDay != day) {
			s.festivalDay = day;
			s.festivalGuests.clear();
			data.changed();
			Growth.announce(l, s, "§6У селищі " + s.name + " сьогодні свято — " + f.title + "! §7" + f.text);
		}
		Festivals now = now(l, s.culture);
		if (now == null) {
			clear(l, s, data);
			return;
		}
		if (s.festivalBlocks.isEmpty() && s.festivalDay == day && !s.festivalGuests.contains(PLACED))
			decorate(l, s, data, now);
		BlockPos sq = s.square();
		// атмосфера
		switch (now.kind) {
			case FIRE -> {
				for (BlockPos p : s.festivalBlocks) {
					l.sendParticles(ParticleTypes.FLAME, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 4, 0.25, 0.3, 0.25, 0.01);
					if (l.random.nextInt(3) == 0)
						l.sendParticles(ParticleTypes.LAVA, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 1, 0.1, 0.1, 0.1, 0);
				}
			}
			case CAROL -> l.sendParticles(ParticleTypes.SNOWFLAKE, sq.getX() + 0.5, sq.getY() + 6, sq.getZ() + 0.5, 12, 8, 2, 8, 0.01);
			default -> {
				if (l.random.nextInt(3) == 0)
					l.sendParticles(ParticleTypes.NOTE, sq.getX() + 0.5, sq.getY() + 2.5, sq.getZ() + 0.5, 2, 3, 0.5, 3, 1);
			}
		}
		if (l.random.nextInt(4) == 0)
			l.playSound(null, sq, now.kind == Kind.CAROL ? SoundEvents.NOTE_BLOCK_CHIME.value() : SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.AMBIENT, 1.2F,
					0.6F + l.random.nextInt(12) * 0.08F);
		// гості свята
		for (ServerPlayer sp : l.players()) {
			if (!sp.blockPosition().closerThan(sq, 10))
				continue;
			if (s.festivalGuests.add(sp.getUUID())) {
				int rep = s.addRep(sp.getUUID(), 4);
				data.changed();
				sp.displayClientMessage(Component.literal("§aТи святкуєш " + now.title + " разом із селом. §7(" + SettlementData.repTitle(rep) + ")"), false);
				gift(sp, s, now);
			}
			if (now.kind == Kind.FIRE && !s.festivalBlocks.isEmpty())
				jump(sp, s, data, s.festivalBlocks.get(0), day);
		}
	}

	/** Маркер у гостях: святкові прикраси сьогодні вже ставили (щоб не ставити вдруге, як хтось їх розібрав). */
	private static final UUID PLACED = new UUID(0x5EA51L, 0x5EA51L);

	private static void gift(ServerPlayer sp, Settlement s, Festivals f) {
		ItemStack st = switch (f.kind) {
			case EGGS -> {
				if (s.culture == Culture.TATAR) {
					ItemStack x = new ItemStack(Items.COOKIE, 4);
					x.setHoverName(Component.literal("§dСолодощі (курабьє)"));
					yield x;
				}
				ItemStack x = new ItemStack(Items.EGG, 3);
				x.setHoverName(Component.literal("§dПисанка"));
				ListTag lore = new ListTag();
				lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal("§7Розписана воском і барвниками"))));
				x.getOrCreateTagElement("display").put("Lore", lore);
				yield x;
			}
			case FEAST -> {
				ItemStack x = new ItemStack(s.culture == Culture.TATAR ? Items.COOKED_MUTTON : Items.BREAD, 3);
				x.setHoverName(Component.literal(s.culture == Culture.TATAR ? "§6Святкова баранина" : s.culture == Culture.NORD ? "§6Святковий хліб" : "§6Коровай"));
				yield x;
			}
			default -> ItemStack.EMPTY;
		};
		if (st.isEmpty())
			return;
		sp.displayClientMessage(Component.literal("§6Тебе пригостили: " + st.getHoverName().getString() + "."), false);
		if (!sp.getInventory().add(st))
			sp.drop(st, false);
	}

	private static void jump(ServerPlayer sp, Settlement s, SettlementData data, BlockPos fire, long day) {
		double dx = sp.getX() - (fire.getX() + 0.5), dz = sp.getZ() - (fire.getZ() + 0.5);
		if (dx * dx + dz * dz > 1.0 || sp.getY() < fire.getY() + 0.6 || sp.onGround())
			return;
		Long last = JUMPED.get(sp.getUUID());
		if (last != null && last == day)
			return;
		JUMPED.put(sp.getUUID(), day);
		int rep = s.addRep(sp.getUUID(), 3);
		data.changed();
		sp.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 60 * 20, 0));
		sp.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 10, 0));
		sp.serverLevel().playSound(null, fire, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.2F);
		sp.displayClientMessage(Component.literal("§6Ти перестрибнув через вогонь! Люди плескають у долоні — на щастя. §7(" + SettlementData.repTitle(rep) + ")"), false);
	}

	/** Колядники: пригостити дитину, що колядує, будь-якою їжею. */
	static boolean treatCaroler(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		Festivals f = now(sp.level(), s.culture);
		ItemStack st = sp.getMainHandItem();
		if (f == null || f.kind != Kind.CAROL || e.activity() != SettlerEntity.SING || !st.isEdible())
			return false;
		long day = Village.day(sp.level());
		if (e.getPersistentData().getLong("MOCarolDay") == day + 1) {
			sp.displayClientMessage(Component.literal("§7" + e.personName() + " уже почастували, дякує."), true);
			return true;
		}
		e.getPersistentData().putLong("MOCarolDay", day + 1);
		if (!sp.isCreative())
			st.shrink(1);
		int rep = s.addRep(sp.getUUID(), 3);
		data.changed();
		e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		sp.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getEyeY() + 0.3, e.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
		String song = s.culture == Culture.NORD ? "«Добрий Йоль цій хаті!»" : "«Щедрий вечір, добрий вечір, добрим людям на здоров'я!»";
		sp.displayClientMessage(Component.literal("§e" + e.personName() + ": " + song + " §7(" + SettlementData.repTitle(rep) + ")"), false);
		return true;
	}

	// ------------------------------------------------------------------ прикраси

	private static void decorate(ServerLevel l, Settlement s, SettlementData data, Festivals f) {
		s.festivalGuests.add(PLACED);
		data.changed();
		BlockState main = switch (f.kind) {
			case FIRE -> Blocks.CAMPFIRE.defaultBlockState();
			case CAROL, FEAST -> Blocks.HAY_BLOCK.defaultBlockState();
			default -> null;
		};
		if (main == null)
			return;
		int[][] offs = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {0, 2}, {2, 0}, {0, -2}, {-2, 0}, {2, 2}, {-2, -2}};
		BlockPos sq = s.square();
		int placed = 0, want = f.kind == Kind.FEAST ? 3 : 1;
		for (int[] o : offs) {
			if (placed >= want)
				break;
			BlockPos g = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sq.offset(o[0], 0, o[1]));
			if (Math.abs(g.getY() - sq.getY()) > 2 || !l.getBlockState(g).isAir() || !l.getBlockState(g.below()).isFaceSturdy(l, g.below(), Direction.UP)
					|| s.buildingAt(g) >= 0)
				continue;
			l.setBlockAndUpdate(g, main);
			s.festivalBlocks.add(g);
			placed++;
		}
	}

	private static void clear(ServerLevel l, Settlement s, SettlementData data) {
		if (s.festivalBlocks.isEmpty())
			return;
		for (BlockPos p : s.festivalBlocks) {
			if (!l.isLoaded(p))
				return;
			BlockState st = l.getBlockState(p);
			if (st.is(Blocks.CAMPFIRE) || st.is(Blocks.HAY_BLOCK))
				l.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
		}
		s.festivalBlocks.clear();
		data.changed();
	}
}
