package net.mcreator.mythologyolenchik.hut;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.talk.Talk;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.forest.LisovykEntity;
import net.mcreator.mythologyolenchik.forest.ForestStory.Opt;
import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.ForestBird;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;

import javax.annotation.Nullable;

import java.util.WeakHashMap;
import java.util.UUID;
import java.util.Set;
import java.util.Map;
import java.util.List;
import java.util.Collections;
import java.util.ArrayList;

/**
 * Життя хатинки на курячих ніжках, поки вона стоїть будівлею (стан DORMANT), — поверх наявних станів хати-моба
 * (WAKING = RISING, ACTIVE = WANDER, COMBAT = ANGRY/BOSS, TRANSPORTING = RELOCATE, RETURNING = повернення додому,
 * SETTLING = SITTING). Окремий стан EVENT — пригода, що зараз триває (поле «Run» у пам'яті серця).
 *
 * <p>Усе зберігається в серці хати (HutHeartBlockEntity.life) і їде разом із хатою, коли вона переходить чи переїжджає:
 * характер хати (7), вдача господині (6), що вміє ця хата (чудасії, звірі, пригоди — вибрано при генерації),
 * пам'ять про кожного гостя (довіра відьми й хати, ворожість, борг, історія), сон, зачинені двері, пригоди.
 *
 * <p>Правила безпеки: гравця ніколи не замикають — зсередини двері відчиняються завжди, відчинені двері зупиняють
 * будь-яку подорож; нічого не забирають з інвентаря чи скринь (лише те, що гравець сам віддав у розмові); хата
 * не переїжджає на очах в інших гравців без анімації; подорож, перервана перезапуском, скасовується без руху.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HutLife {
	private HutLife() {
	}

	// ------------------------------------------------------------------ довідники
	public static final String[] CHARS = {"слухняна", "вередлива", "цікава", "полохлива", "хитра", "доброзичлива", "забіякувата"};
	public static final int OBEDIENT = 0, CAPRICIOUS = 1, CURIOUS = 2, TIMID = 3, SLY = 4, KIND = 5, BRAWLER = 6;
	public static final String[] PROFS = {"гостинна", "буркотлива", "хитра", "небезпечна", "знахарка", "самітниця"};
	public static final int HOSPITABLE = 0, GRUMPY = 1, CUNNING = 2, DANGEROUS = 3, HEALER = 4, HERMIT = 5;
	/** Як хата й господиня впізнають гостя. */
	public static final int STRANGER = 0, PEACEFUL = 1, KNOWN = 2, FRIEND = 3, OFF_WITCH = 4, OFF_HUT = 5;
	public static final String[] RECS = {"чужинець", "мирний гість", "знайомий", "друг відьми", "кривдник відьми", "кривдник хати"};
	static final int F_TRUE = 1, F_OFF_WITCH = 2, F_OFF_HUT = 4, F_STAYED = 8, F_WARNED = 16, F_YAGA = 32, F_CONF = 64;
	static final int EV_JOURNEY = 1, EV_RESCUE = 2, EV_BROOM = 4, EV_BAKE = 8;
	static final int PET_CAT = 1, PET_FROGS = 2, PET_OWL = 4;

	/** Де в хаті що стоїть (шукаємо раз на хвилину; не зберігається). */
	static final class Spots {
		long at;
		final List<BlockPos> shutters = new ArrayList<>(), doors = new ArrayList<>(), candles = new ArrayList<>(), cauldrons = new ArrayList<>(),
				stoves = new ArrayList<>(), barrels = new ArrayList<>(), floor = new ArrayList<>();
		@Nullable
		BlockPos chimney;
	}

	private static final Map<HutHeartBlockEntity, Spots> SPOTS = new WeakHashMap<>();
	private static final Set<HutHeartBlockEntity> RESUMED = Collections.newSetFromMap(new WeakHashMap<>());

	// ------------------------------------------------------------------ основний тік серця
	/** true — хата щойно встала / переїхала (серця вже нема, тік треба припинити). */
	public static boolean tick(ServerLevel sl, BlockPos pos, HutHeartBlockEntity be) {
		long now = sl.getGameTime();
		CompoundTag L = be.life;
		if (RESUMED.add(be) && L.contains("Run") && "journey".equals(L.getCompound("Run").getString("id"))) {
			// подорож, перервана перезапуском чи вивантаженням: нічого ще не рушило — тихо скасовуємо
			L.remove("Run");
			be.setChanged();
		}
		if (L.contains("Run") && (now + pos.asLong()) % 5 == 0 && eventTick(sl, be))
			return true;
		if ((now + pos.asLong()) % 20 != 3)
			return false;
		generate(sl, be);
		Player near = sl.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 48, e -> !e.isSpectator());
		if (near == null)
			return false;
		if (!L.getBoolean("Furn"))
			furnish(sl, be);
		Spots s = spots(sl, be);
		HutWitchEntity w = witch(sl, be);
		if (be.kind() == HutKind.BOSS) {
			if (!be.perched)
				bossTick(sl, be, w);
			return false;
		}
		if (be.perched)
			return false;
		scheduled(sl, be, s, w);
		meet(sl, be, w);
		pets(sl, be, w);
		weather(sl, be, s);
		witchMood(sl, be, s, w);
		if (sleepTick(sl, be, s, w))
			return true;
		threats(sl, be, s, w);
		if (HutTales.tick(sl, be, s, w))
			return true;
		if (!L.contains("Run")) {
			if (watchers(sl, be, s, w))
				return true;
			oddity(sl, be, s, w);
			maybeStart(sl, be, s, w);
		}
		return false;
	}

	/** Триває пригода — хата не блукає й не переїжджає сама. */
	public static boolean busy(HutHeartBlockEntity be) {
		return be.life.contains("Run") || be.life.contains("Go") || be.life.contains("Gone");
	}

	public static int character(HutHeartBlockEntity be) {
		return be.life.getInt("Char");
	}

	public static int profile(HutHeartBlockEntity be) {
		return be.life.getInt("Prof");
	}

	// ------------------------------------------------------------------ генерація
	/** Раз на життя хати: характер, вдача господині, що ця хата вміє. Залежить лише від місця й зерна світу. */
	static void generate(ServerLevel sl, HutHeartBlockEntity be) {
		CompoundTag L = be.life;
		if (L.contains("Char"))
			return;
		RandomSource r = RandomSource.create(be.getBlockPos().asLong() * 31 ^ sl.getSeed());
		boolean boss = be.kind() == HutKind.BOSS;
		int ch = boss ? BRAWLER : r.nextInt(CHARS.length), pr = boss ? DANGEROUS : r.nextInt(PROFS.length);
		L.putInt("Char", ch);
		L.putInt("Prof", pr);
		int odd = 0;
		for (int i = 0; i < 20; i++)
			if (r.nextInt(3) != 0)
				odd |= 1 << i;
		L.putInt("Odd", odd | 1 | 1 << 2 | 1 << 6); // мітла, свічки й курка під підлогою — у кожної
		int pets = 0;
		if (boss || pr == HERMIT || pr == HEALER || r.nextInt(3) != 0)
			pets |= PET_CAT;
		if (boss || pr == DANGEROUS || pr == HEALER && r.nextBoolean())
			pets |= PET_FROGS;
		if (boss || r.nextBoolean())
			pets |= PET_OWL;
		L.putInt("Pets", pets);
		int ev = EV_RESCUE;
		if (!boss) { // болотяна — єдина й особлива: жодних випадкових викрадень
			if (ch == CURIOUS || ch == SLY || ch == CAPRICIOUS || pr == CUNNING || pr == DANGEROUS || r.nextInt(3) == 0)
				ev |= EV_JOURNEY;
			if (r.nextBoolean())
				ev |= EV_BROOM;
			if (pr == HOSPITABLE || pr == HEALER || r.nextInt(3) == 0)
				ev |= EV_BAKE;
		}
		L.putInt("Evs", ev);
		be.setChanged();
	}

	/** Українське начиння: кілька речей з декору мода на вільні місця біля стін і запас у діжці — за вдачею господині. */
	static void furnish(ServerLevel sl, HutHeartBlockEntity be) {
		CompoundTag L = be.life;
		L.putBoolean("Furn", true);
		be.setChanged();
		int pr = profile(be);
		BlockState makitra = net.mcreator.mythologyolenchik.decor.Retired.makitra(), pot = net.mcreator.mythologyolenchik.decor.Retired.pot(), jug = net.mcreator.mythologyolenchik.decor.Retired.jug();
		BlockState stupa = DecorBlocks.STUPA_DEREVIANA.defaultBlockState(), sushylka = DecorBlocks.SUSHYLKA.defaultBlockState();
		BlockState[][] sets = {
				{makitra, pot, jug}, // гостинна: тісто, горщики, глечик (гончарні)
				{stupa, jug}, // буркотлива
				{pot, sushylka}, // хитра
				{stupa, sushylka}, // небезпечна
				{sushylka, jug, makitra}, // знахарка: сушені трави
				{DecorBlocks.PRYADKA.defaultBlockState(), jug}}; // самітниця: прядка
		BlockState[] set = be.kind() == HutKind.BOSS ? new BlockState[] {stupa, sushylka} : sets[Mth.clamp(pr, 0, 5)];
		List<BlockPos> cells = freeCells(sl, be);
		RandomSource r = RandomSource.create(be.getBlockPos().asLong());
		Collections.shuffle(cells, new java.util.Random(r.nextLong()));
		BlockPos heart = be.getBlockPos();
		int put = 0;
		for (BlockPos c : cells) {
			if (put >= set.length)
				break;
			BlockState st = set[put];
			if (st == null)
				break;
			if (st.hasProperty(HorizontalDirectionalBlock.FACING)) {
				Vec3 d = Vec3.atCenterOf(heart).subtract(Vec3.atCenterOf(c));
				st = st.setValue(HorizontalDirectionalBlock.FACING, Direction.getNearest(d.x, 0, d.z));
			}
			sl.setBlock(c, st, Block.UPDATE_CLIENTS);
			put++;
		}
		// запас у діжці
		Spots s = spots(sl, be);
		for (BlockPos b : s.barrels)
			if (sl.getBlockEntity(b) instanceof BarrelBlockEntity barrel && barrel.isEmpty()) {
				List<ItemStack> loot = switch (pr) {
					case HOSPITABLE -> List.of(new ItemStack(Items.WHEAT, 6), new ItemStack(Items.EGG, 3), new ItemStack(DecorBlocks.BOROSHNO, 2), new ItemStack(Items.HONEY_BOTTLE));
					case GRUMPY -> List.of(new ItemStack(Items.BONE, 4), new ItemStack(Items.STRING, 3), new ItemStack(Items.CANDLE, 2));
					case CUNNING -> List.of(new ItemStack(Items.GOLD_NUGGET, 3), new ItemStack(Items.REDSTONE, 2), new ItemStack(Items.FERMENTED_SPIDER_EYE));
					case DANGEROUS -> List.of(new ItemStack(Items.BONE, 6), new ItemStack(Items.SPIDER_EYE, 3), new ItemStack(Items.GLASS_BOTTLE, 2));
					case HEALER -> List.of(new ItemStack(HomeContent.herbBundle, 2), new ItemStack(Items.GLASS_BOTTLE, 3), new ItemStack(MythologyOlenchikModItems.FOREST_MUSHROOM.get(), 3));
					default -> List.of(new ItemStack(Items.WHITE_WOOL, 3), new ItemStack(Items.STRING, 4), new ItemStack(Items.CANDLE));
				};
				for (int i = 0; i < loot.size(); i++)
					barrel.setItem(i * 3 + r.nextInt(3), loot.get(i));
				barrel.setChanged();
				break;
			}
		SPOTS.remove(be);
	}

	/** Вільні клітинки підлоги вздовж стін усередині (не на проході до дверей, не біля серця). */
	private static List<BlockPos> freeCells(ServerLevel sl, HutHeartBlockEntity be) {
		HutKind k = be.kind();
		Direction f = facing(be);
		int doorZ = HutShapes.DOOR[k.ordinal()][2];
		List<BlockPos> out = new ArrayList<>();
		for (int x = k.minX() + 2; x <= k.maxX() - 2; x++)
			for (int z = k.minZ() + 1; z <= doorZ - 1; z++) {
				if (Math.abs(x) <= 0 || Math.abs(x) <= 1 && z >= doorZ - 2)
					continue;
				BlockPos p = HutEntity.worldPos(be.getBlockPos(), f, x, 1, z);
				if (!sl.getBlockState(p).isAir() || !sl.getBlockState(p.above()).isAir() || !sl.getBlockState(p.below()).isFaceSturdy(sl, p.below(), Direction.UP))
					continue;
				boolean wall = false;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockState n = sl.getBlockState(p.relative(d));
					if (n.isCollisionShapeFullBlock(sl, p.relative(d)))
						wall = true;
					if (n.getBlock() instanceof DoorBlock)
						wall = false;
				}
				if (wall && sl.getEntitiesOfClass(Entity.class, new AABB(p)).isEmpty())
					out.add(p);
			}
		return out;
	}

	// ------------------------------------------------------------------ що де стоїть
	static Direction facing(HutHeartBlockEntity be) {
		return be.getBlockState().getValue(HutHeartBlock.FACING);
	}

	static Spots spots(ServerLevel sl, HutHeartBlockEntity be) {
		Spots s = SPOTS.get(be);
		long now = sl.getGameTime();
		if (s != null && now - s.at < 1200)
			return s;
		s = new Spots();
		s.at = now;
		BlockPos h = be.getBlockPos();
		HutKind k = be.kind();
		Direction f = facing(be);
		for (int y = 0; y < k.sizeY() + 3; y++)
			for (int z = k.minZ(); z <= k.maxZ(); z++)
				for (int x = k.minX(); x <= k.maxX(); x++) {
					BlockPos p = HutEntity.worldPos(h, f, x, y, z);
					BlockState st = sl.getBlockState(p);
					Block b = st.getBlock();
					if (b instanceof TrapDoorBlock)
						s.shutters.add(p.immutable());
					else if (b instanceof DoorBlock && st.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER)
						s.doors.add(p.immutable());
					else if (b instanceof CandleBlock)
						s.candles.add(p.immutable());
					else if (b instanceof AbstractCauldronBlock)
						s.cauldrons.add(p.immutable());
					else if (b instanceof AbstractFurnaceBlock)
						s.stoves.add(p.immutable());
					else if (b instanceof BarrelBlock)
						s.barrels.add(p.immutable());
					else if (b instanceof CampfireBlock)
						s.chimney = p.immutable();
					else if (y == 1 && st.isAir() && sl.getBlockState(p.above()).isAir() && x > k.minX() + 1 && x < k.maxX() - 1 && z > k.minZ()
							&& z < HutShapes.DOOR[k.ordinal()][2] && !sl.getBlockState(p.below()).isAir())
						s.floor.add(p.immutable());
				}
		SPOTS.put(be, s);
		return s;
	}

	@Nullable
	static HutWitchEntity witch(ServerLevel sl, HutHeartBlockEntity be) {
		BlockPos h = be.getBlockPos();
		for (HutWitchEntity w : sl.getEntitiesOfClass(HutWitchEntity.class, hutBox(be).inflate(3), e -> e.isAlive() && !e.isPassenger()))
			if (h.equals(w.home()))
				return w;
		return null;
	}

	static AABB hutBox(HutHeartBlockEntity be) {
		HutKind k = be.kind();
		Direction f = facing(be);
		BlockPos a = HutEntity.worldPos(be.getBlockPos(), f, k.minX(), 0, k.minZ()), b = HutEntity.worldPos(be.getBlockPos(), f, k.maxX(), k.sizeY() - 1, k.maxZ());
		return new AABB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1);
	}

	static Vec3 center(HutHeartBlockEntity be) {
		return Vec3.atBottomCenterOf(be.getBlockPos());
	}

	static boolean inside(ServerLevel sl, HutHeartBlockEntity be, Entity e) {
		return HutEntity.inHut(sl, be.getBlockPos(), e.blockPosition());
	}

	static List<ServerPlayer> playersInside(ServerLevel sl, HutHeartBlockEntity be) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : sl.players())
			if (!p.isSpectator() && p.isAlive() && p.distanceToSqr(center(be)) < 400 && inside(sl, be, p))
				out.add(p);
		return out;
	}

	@Nullable
	public static HutHeartBlockEntity heartFor(ServerLevel level, BlockPos pos) {
		for (HutHeartBlockEntity be : new ArrayList<>(HutHeartBlockEntity.LOADED))
			if (!be.isRemoved() && be.getLevel() == level && HutEntity.inHut(level, be.getBlockPos(), pos))
				return be;
		return null;
	}

	// ------------------------------------------------------------------ пам'ять про гостей
	static CompoundTag mem(HutHeartBlockEntity be, UUID id) {
		CompoundTag all = be.life.getCompound("Mem");
		if (!be.life.contains("Mem"))
			be.life.put("Mem", all);
		String k = id.toString();
		if (!all.contains(k)) {
			if (all.size() >= 64) // давно забуті гості
				all.remove(all.getAllKeys().iterator().next());
			all.put(k, new CompoundTag());
		}
		be.setChanged();
		return all.getCompound(k);
	}

	static int rec(CompoundTag m) {
		int f = m.getInt("f");
		if ((f & F_OFF_HUT) != 0 && m.getInt("hos") >= 2)
			return OFF_HUT;
		if ((f & F_OFF_WITCH) != 0)
			return OFF_WITCH;
		if (m.getInt("wt") >= 8)
			return FRIEND;
		if (m.getInt("n") >= 3)
			return KNOWN;
		if (m.getInt("n") >= 1 || m.getInt("wt") > 0)
			return PEACEFUL;
		return STRANGER;
	}

	public static int recognise(HutHeartBlockEntity be, Player p) {
		return rec(mem(be, p.getUUID()));
	}

	static void add(CompoundTag m, String key, int d) {
		m.putInt(key, Mth.clamp(m.getInt(key) + d, -20, 30));
	}

	static void flag(CompoundTag m, int f) {
		m.putInt("f", m.getInt("f") | f);
	}

	static long day(ServerLevel sl) {
		return sl.getDayTime() / 24000L;
	}

	/** Гість підійшов: рахуємо візити (раз на день), з часом ворожість вщухає, нагадуємо про борг. */
	static void meet(ServerLevel sl, HutHeartBlockEntity be, @Nullable HutWitchEntity w) {
		long d = day(sl);
		for (ServerPlayer p : sl.players()) {
			if (p.isSpectator() || p.distanceToSqr(center(be)) > 100)
				continue;
			CompoundTag m = mem(be, p.getUUID());
			if (m.getLong("seen") != d + 1) {
				m.putLong("seen", d + 1);
				add(m, "n", 1);
			}
			if (m.getInt("hos") > 0 && d - m.getLong("hd") >= 3) { // мир потроху повертається
				m.putLong("hd", d);
				add(m, "hos", -1);
				if (m.getInt("hos") <= 0)
					m.putInt("f", m.getInt("f") & ~F_OFF_HUT);
			}
			if (m.getInt("debt") > 0 && w != null && d - m.getLong("dd") > 3 && m.getLong("dRem") != d) {
				m.putLong("dRem", d);
				voice(sl, w, 16, d - m.getLong("dd") > 7 ? "Гей! Борг віддай! Хата вже рипить на тебе, як на злодія." : "А про борг ти не забув? Бо я — ні.");
				if (d - m.getLong("dd") > 7)
					add(m, "ht", -1);
			}
		}
	}

	// ------------------------------------------------------------------ двері, віконниці, свічки
	static void doors(ServerLevel sl, Spots s, boolean open, @Nullable Entity by) {
		for (BlockPos d : s.doors) {
			BlockState st = sl.getBlockState(d);
			if (st.getBlock() instanceof DoorBlock door && door.isOpen(st) != open)
				door.setOpen(by, sl, st, d, open);
		}
	}

	static boolean anyDoorOpen(ServerLevel sl, Spots s) {
		for (BlockPos d : s.doors) {
			BlockState st = sl.getBlockState(d);
			if (st.getBlock() instanceof DoorBlock door && door.isOpen(st))
				return true;
		}
		return false;
	}

	static void slam(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		if (anyDoorOpen(sl, s)) {
			doors(sl, s, false, null);
			sl.playSound(null, be.getBlockPos(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.7F, 0.9F);
		}
	}

	/** Віконниці (у шаблоні вони відкриті — притулені до стіни). */
	static void shutters(ServerLevel sl, Spots s, boolean open) {
		boolean changed = false;
		for (BlockPos p : s.shutters) {
			BlockState st = sl.getBlockState(p);
			if (st.getBlock() instanceof TrapDoorBlock && st.getValue(TrapDoorBlock.OPEN) != open) {
				sl.setBlock(p, st.setValue(TrapDoorBlock.OPEN, open), Block.UPDATE_CLIENTS);
				changed = true;
			}
		}
		if (changed && !s.shutters.isEmpty())
			sl.playSound(null, s.shutters.get(0), open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
	}

	static void toggle(ServerLevel sl, BlockPos p) {
		BlockState st = sl.getBlockState(p);
		if (!(st.getBlock() instanceof TrapDoorBlock))
			return;
		boolean open = !st.getValue(TrapDoorBlock.OPEN);
		sl.setBlock(p, st.setValue(TrapDoorBlock.OPEN, open), Block.UPDATE_CLIENTS);
		sl.playSound(null, p, open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 1.0F);
	}

	static void candles(ServerLevel sl, Spots s, boolean lit) {
		for (BlockPos p : s.candles) {
			BlockState st = sl.getBlockState(p);
			if (st.getBlock() instanceof CandleBlock && st.getValue(BlockStateProperties.LIT) != lit && !st.getValue(BlockStateProperties.WATERLOGGED)) {
				sl.setBlock(p, st.setValue(BlockStateProperties.LIT, lit), Block.UPDATE_ALL);
				sl.playSound(null, p, lit ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.2F);
				if (lit)
					sl.sendParticles(ParticleTypes.FLAME, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 4, 0.1, 0.05, 0.1, 0.01);
			}
		}
	}

	@Nullable
	static BlockPos nearest(List<BlockPos> list, Vec3 to) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos p : list) {
			double d = Vec3.atCenterOf(p).distanceToSqr(to);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return best;
	}

	@Nullable
	static <T> T any(List<T> list, RandomSource r) {
		return list.isEmpty() ? null : list.get(r.nextInt(list.size()));
	}

	// ------------------------------------------------------------------ голоси
	static void ambient(ServerLevel sl, Vec3 at, double r, String text) {
		for (ServerPlayer p : sl.players())
			if (p.distanceToSqr(at) < r * r)
				p.displayClientMessage(Component.literal("§7" + text), true);
	}

	static void voice(ServerLevel sl, HutWitchEntity w, double r, String text) {
		String name = w.getName().getString();
		for (ServerPlayer p : sl.players())
			if (p.distanceToSqr(w) < r * r)
				p.sendSystemMessage(Component.literal("§5" + name + "§7: «" + text + "»"));
		sl.playSound(null, w.getX(), w.getY(), w.getZ(), w.isWitchForm() ? SoundEvents.WITCH_AMBIENT : SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.8F,
				w.isWitchForm() ? 0.8F : 1.3F - w.variant() * 0.08F);
	}

	static String pick(RandomSource r, String... lines) {
		return lines[r.nextInt(lines.length)];
	}

	static void sound(ServerLevel sl, BlockPos at, SoundEvent e, float vol, float pitch) {
		sl.playSound(null, at, e, SoundSource.BLOCKS, vol, pitch);
	}

	static void dust(ServerLevel sl, HutHeartBlockEntity be, int n) {
		BlockPos h = be.getBlockPos();
		BlockState g = sl.getBlockState(h.below());
		if (g.isAir())
			g = Blocks.DIRT.defaultBlockState();
		double r = Math.max(be.kind().maxX(), be.kind().maxZ());
		sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, g), h.getX() + 0.5, h.getY() + 0.1, h.getZ() + 0.5, n, r * 0.6, 0.05, r * 0.6, 0.05);
	}

	static void chimney(ServerLevel sl, Spots s, ParticleOptions type, int n) {
		if (s.chimney != null)
			sl.sendParticles(type, s.chimney.getX() + 0.5, s.chimney.getY() + 0.9, s.chimney.getZ() + 0.5, n, 0.1, 0.25, 0.1, 0.01);
	}

	/** Хата підстрибує, аж гостя відкидає від ґанку (без шкоди). */
	static void hopScare(ServerLevel sl, HutHeartBlockEntity be, Player p) {
		Vec3 d = p.position().subtract(center(be)).multiply(1, 0, 1);
		d = d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize();
		p.push(d.x * 0.9, 0.4, d.z * 0.9);
		p.hurtMarked = true;
		sound(sl, be.getBlockPos(), SoundEvents.ANVIL_LAND, 0.5F, 0.6F);
		sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 1.6F, 0.5F);
		dust(sl, be, 50);
	}

	/** Хата переступає з ноги на ногу — скільки в неї тих ніг, стільки й тупотіння. */
	static void legsShift(ServerLevel sl, HutHeartBlockEntity be) {
		HutKind k = be.kind();
		int[][] legs = k == HutKind.SMALL ? new int[][] {{0, 0}} : k == HutKind.MEDIUM ? new int[][] {{-2, 0}, {2, 0}} : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}};
		BlockState g = sl.getBlockState(be.getBlockPos().below());
		if (g.isAir())
			g = Blocks.DIRT.defaultBlockState();
		for (int[] l : legs) {
			BlockPos p = HutEntity.worldPos(be.getBlockPos(), facing(be), l[0], 0, l[1]);
			sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, g), p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, 12, 0.3, 0.05, 0.3, 0.05);
			sound(sl, p, k == HutKind.SMALL ? SoundEvents.CHICKEN_STEP : SoundEvents.WOOD_STEP, 1.2F, 0.5F);
		}
	}

	// ------------------------------------------------------------------ відкладені дрібниці (повернути віконницю, сварка)
	static void scheduled(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		long now = sl.getGameTime();
		if (L.contains("PeekBack") && now >= L.getLong("PeekBackT")) {
			toggle(sl, BlockPos.of(L.getLong("PeekBack")));
			L.remove("PeekBack");
		}
		if (L.contains("DoorBackT") && now >= L.getLong("DoorBackT")) {
			L.remove("DoorBackT");
			doors(sl, s, false, null);
		}
		if (L.contains("QuarT") && now >= L.getLong("QuarT")) {
			int st = L.getInt("QuarS");
			if (st == 0) { // хата не згодна з господинею: грюк дверима
				slam(sl, be, s);
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.5F, 0.4F);
				ambient(sl, center(be), 16, "Хата грюкнула дверима перед самим носом!");
				L.putInt("QuarS", 1);
				L.putLong("QuarT", now + 40);
			} else {
				if (w != null)
					voice(sl, w, 16, pick(sl.random, "Ану не дурій, стара курко! Я гостя кличу!", "Ти що це, двері мені ламатимеш? Відчиняй, кажу!",
							"Ох і вередлива ж ти в мене... Пусти гостя, бо без зерна лишу!"));
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 1.0F, 0.6F); // покарана — ображено квокче
				dust(sl, be, 20);
				doors(sl, s, true, null);
				L.remove("QuarT");
				L.remove("QuarS");
			}
		}
	}

	// ------------------------------------------------------------------ погода
	static void weather(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		CompoundTag L = be.life;
		BlockPos top = be.getBlockPos().above(be.kind().sizeY() + 1);
		boolean rain = sl.isRainingAt(top);
		boolean was = L.getBoolean("Rain");
		Vec3 c = center(be);
		if (rain && !was) {
			L.putBoolean("Rain", true);
			shutters(sl, s, false);
			ambient(sl, c, 20, "Хатка хутенько зачиняє віконниці від дощу.");
		} else if (!rain && was) {
			L.putBoolean("Rain", false);
			sl.playSound(null, top, SoundEvents.WOLF_SHAKE, SoundSource.BLOCKS, 2.0F, 0.45F);
			double r = Math.max(be.kind().maxX(), be.kind().maxZ()) + 0.5;
			sl.sendParticles(ParticleTypes.SPLASH, c.x, c.y + be.kind().sizeY() * 0.6, c.z, 160, r, be.kind().sizeY() * 0.3, r, 0.3);
			if (be.life.getLong("Shut") < sl.getGameTime())
				shutters(sl, s, true);
			ambient(sl, c, 20, "Хатка обтрушується від дощу, мов мокра курка.");
		}
		boolean cold = sl.getBiome(be.getBlockPos()).value().coldEnoughToSnow(be.getBlockPos());
		if (rain || cold || sl.isNight())
			chimney(sl, s, ParticleTypes.CAMPFIRE_COSY_SMOKE, rain ? 3 : 1); // піч топлять дужче
		if (rain && sl.isThundering() && sl.random.nextInt(4) == 0) {
			legsShift(sl, be);
			if (sl.random.nextInt(3) == 0)
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.4F, 0.3F);
		}
	}

	// ------------------------------------------------------------------ господиня й хата
	static void witchMood(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		boolean angry = w != null && w.isWitchForm() && !w.isMistress();
		if (angry && !L.getBoolean("WAngry")) {
			L.putBoolean("WAngry", true);
			shutters(sl, s, false);
			slam(sl, be, s);
			chimney(sl, s, ParticleTypes.LARGE_SMOKE, 12);
		} else if (!angry && L.getBoolean("WAngry")) {
			L.putBoolean("WAngry", false);
			sound(sl, be.getBlockPos(), SoundEvents.HORSE_BREATHE, 1.5F, 0.45F); // хата полегшено зітхає
			if (!L.getBoolean("Rain"))
				shutters(sl, s, true);
			ambient(sl, center(be), 16, "Хата полегшено зітхнула: господиня охолола.");
		}
	}

	/** Чи тримає хата двері перед цим гостем (зсередини — ніколи). */
	public static boolean holdsDoor(ServerLevel sl, HutHeartBlockEntity be, Player p) {
		if (p.isCreative() || inside(sl, be, p) || be.perched)
			return false;
		CompoundTag m = mem(be, p.getUUID());
		int r = rec(m);
		long now = sl.getGameTime();
		if (now - m.getLong("inv") < 2400)
			return false; // щойно запросили
		if (r == FRIEND)
			return false;
		HutWitchEntity w = witch(sl, be);
		if (w != null && w.isWitchForm() && !w.isMistress())
			return true;
		if (be.life.getLong("Shut") > now || r >= OFF_WITCH)
			return true;
		return profile(be) == HERMIT && sl.isNight() && r < KNOWN && !be.life.getBoolean("Sleep");
	}

	// ------------------------------------------------------------------ сон
	static boolean sleepTick(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		long now = sl.getGameTime();
		int ch = character(be);
		Player np = sl.getNearestPlayer(center(be).x, center(be).y, center(be).z, 48, e -> !e.isSpectator());
		double near = np == null ? 99 : Math.sqrt(np.distanceToSqr(center(be)));
		boolean night = sl.isNight();
		if (!L.getBoolean("Sleep")) {
			boolean nap = (ch == CAPRICIOUS || ch == KIND || ch == OBEDIENT) && !night && near > 10 && sl.random.nextInt(500) == 0;
			if (nap || night && near > 6 && now > L.getLong("Grump") && sl.random.nextInt(8) == 0) {
				L.putBoolean("Sleep", true);
				L.putLong("NapEnd", nap ? now + 2400 : 0);
			}
			return false;
		}
		long napEnd = L.getLong("NapEnd");
		if (napEnd == 0 && !night || napEnd > 0 && now > napEnd) {
			L.putBoolean("Sleep", false);
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.2F, 0.6F); // позіхає
			legsShift(sl, be);
			return false;
		}
		// різке пробудження: хтось підбіг чи підійшов упритул
		for (Player p : sl.getEntitiesOfClass(Player.class, new AABB(be.getBlockPos()).inflate(9), e -> !e.isSpectator() && !e.isCreative())) {
			double d = Math.sqrt(p.distanceToSqr(center(be)));
			boolean close = d < Math.max(be.kind().maxX(), be.kind().maxZ()) + 1.2 && !p.isCrouching();
			if (close || p.isSprinting() && d < 7)
				return startle(sl, be, s, p);
		}
		long ph = (now / 20) % 5;
		BlockPos top = be.getBlockPos().above(be.kind().sizeY() - 2);
		if (ph == 0) { // хропе
			sl.playSound(null, top, SoundEvents.FOX_SLEEP, SoundSource.BLOCKS, 1.6F, 0.4F + sl.random.nextFloat() * 0.1F);
			chimney(sl, s, ParticleTypes.CAMPFIRE_COSY_SMOKE, 3);
		} else if (ph == 2) { // дрижить на видиху
			dust(sl, be, 8);
			if (sl.random.nextInt(3) == 0)
				sound(sl, be.getBlockPos(), SoundEvents.WOOD_STEP, 0.6F, 0.5F); // рипить
		} else if (ph == 4 && sl.random.nextInt(3) == 0) {
			BlockPos sh = any(s.shutters, sl.random); // віконниця ходить, мов повіка
			if (sh != null) {
				toggle(sl, sh);
				L.putLong("PeekBack", sh.asLong());
				L.putLong("PeekBackT", now + 30);
			}
		}
		return false;
	}

	static boolean startle(ServerLevel sl, HutHeartBlockEntity be, Spots s, Player p) {
		CompoundTag L = be.life;
		long now = sl.getGameTime();
		L.putBoolean("Sleep", false);
		L.putLong("Grump", now + 1200);
		sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 2.0F, 0.45F);
		shutters(sl, s, true);
		dust(sl, be, 60);
		legsShift(sl, be);
		ambient(sl, center(be), 20, "Хата підскочила спросоння й сердито закудкудакала!");
		int ch = character(be);
		if (ch == BRAWLER || ch == CAPRICIOUS)
			hopScare(sl, be, p);
		if (ch == TIMID && sl.random.nextBoolean() && playersInside(sl, be).isEmpty() && !busy(be)) {
			HutEntity.wake(sl, be.getBlockPos(), HutEntity.RELOCATE, null); // полохлива тікає світ за очі
			return true;
		}
		return false;
	}

	/** Чи може хата вночі піти блукати (наявна нічна поведінка) — тепер з огляду на характер, сон і пам'ять. */
	public static boolean mayRoam(ServerLevel sl, HutHeartBlockEntity be, Player near, double dist) {
		if (busy(be))
			return false;
		int ch = character(be), r = recognise(be, near);
		if (be.life.getBoolean("Sleep") && dist > 8)
			return false; // спить — не чує
		if ((ch == KIND || ch == OBEDIENT) && r >= PEACEFUL && r < OFF_WITCH)
			return false; // своїх не лякає
		if (ch == TIMID) {
			if (playersInside(sl, be).isEmpty())
				HutEntity.wake(sl, be.getBlockPos(), HutEntity.RELOCATE, null); // полохлива не нападає — тікає
			return false;
		}
		return ch == BRAWLER || sl.random.nextInt(r >= KNOWN && r < OFF_WITCH ? 3 : 1) == 0;
	}

	// ------------------------------------------------------------------ підглядання й відвертання
	static boolean watchers(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		if (L.getBoolean("Sleep"))
			return false;
		long now = sl.getGameTime();
		Vec3 c = center(be);
		Player p = sl.getNearestPlayer(c.x, c.y, c.z, 18, e -> !e.isSpectator());
		if (p == null || inside(sl, be, p))
			return false;
		double d = Math.sqrt(p.distanceToSqr(c));
		int ch = character(be), pr = profile(be), r = recognise(be, p);
		// відвертається від небажаного гостя
		boolean unwanted = r == STRANGER || r >= OFF_WITCH;
		if (!sl.isNight() && d > 6 && d < 14 && unwanted && (ch == TIMID || ch == CAPRICIOUS || pr == HERMIT) && now > L.getLong("AwayCd") && sl.random.nextInt(4) == 0) {
			L.putLong("AwayCd", now + 6000);
			L.putLong("Shut", now + 3000);
			slam(sl, be, s);
			shutters(sl, s, false);
			if (w != null && !Talk.held(w))
				voice(sl, w, 24, switch (pr) {
					case HOSPITABLE -> "Ой, не зважай, вона в мене соромлива!";
					case GRUMPY -> "От і правильно, хатко. Нема чого тут витріщатися!";
					case CUNNING -> "Хе-хе, а ти обійди, обійди кругом!";
					case DANGEROUS -> "Не дивися на мою хату, бо зурочиш!";
					case HEALER -> "Не лякай її, вона сьогодні нездужає.";
					default -> "Іди своєю дорогою, нема тут нікого!";
				});
			if ((ch == TIMID || ch == CAPRICIOUS) && sl.random.nextBoolean() && playersInside(sl, be).isEmpty() && (w == null || !Talk.held(w))) {
				HutEntity hut = HutEntity.wake(sl, be.getBlockPos(), HutEntity.TURN, p);
				if (hut != null) {
					hut.turnAwayFrom(p);
					ambient(sl, c, 24, "Хата підвелась на ногах, переступила й повернулась до тебе спиною.");
					return true;
				}
			}
			ambient(sl, c, 24, "Хата грюкнула віконницями й затихла, мов нікого нема вдома.");
			return false;
		}
		// підглядає: віконниця прочиняється, за шибкою тінь
		int chance = ch == CURIOUS ? 4 : ch == SLY || ch == CAPRICIOUS ? 8 : 20;
		if (d > 4 && now > L.getLong("PeekT") && sl.random.nextInt(chance) == 0) {
			L.putLong("PeekT", now + 200 + sl.random.nextInt(400));
			BlockPos sh = nearest(s.shutters, p.position());
			if (sh != null && !L.contains("PeekBack")) {
				toggle(sl, sh);
				L.putLong("PeekBack", sh.asLong());
				L.putLong("PeekBackT", now + 30 + sl.random.nextInt(30));
				Vec3 in = Vec3.atCenterOf(sh).add(c.subtract(Vec3.atCenterOf(sh)).multiply(1, 0, 1).normalize().scale(1.0));
				sl.sendParticles(ParticleTypes.SQUID_INK, in.x, in.y, in.z, 2, 0.1, 0.2, 0.1, 0.0);
			}
			if (w != null && !Talk.held(w) && w.getTradingPlayer() == null) {
				w.getLookControl().setLookAt(p, 30, 30);
				BlockPos win = sh == null ? null : BlockPos.containing(Vec3.atCenterOf(sh).add(c.subtract(Vec3.atCenterOf(sh)).multiply(1, 0, 1).normalize().scale(1.6)));
				if (win != null)
					w.getNavigation().moveTo(win.getX() + 0.5, be.getBlockPos().getY() + 1, win.getZ() + 0.5, 0.6);
			}
			if (sl.random.nextInt(3) == 0 && p instanceof ServerPlayer sp)
				sp.displayClientMessage(Component.literal("§7За віконцем ворухнулась тінь — хтось підглядає."), true);
		}
		return false;
	}

	// ------------------------------------------------------------------ стукіт у двері
	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void leftClick(PlayerInteractEvent.LeftClickBlock e) {
		if (!(e.getLevel() instanceof ServerLevel sl) || !(e.getEntity() instanceof ServerPlayer p) || e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START)
			return;
		BlockState st = sl.getBlockState(e.getPos());
		if (!(st.getBlock() instanceof DoorBlock) || p.isCreative() && p.isShiftKeyDown())
			return;
		HutHeartBlockEntity be = heartFor(sl, e.getPos());
		if (be == null || be.perched || inside(sl, be, p))
			return;
		e.setCanceled(true); // по дверях хати не б'ють — у них стукають
		knock(sl, be, p, e.getPos());
	}

	/** Гравець ламає двері (довго б'є) — це вже не стукіт. Перші рази хата терпить, далі — встає. */
	public static boolean doorBash(ServerLevel sl, HutHeartBlockEntity be, Player p) {
		CompoundTag m = mem(be, p.getUUID());
		long now = sl.getGameTime();
		int n = now - m.getLong("bashT") < 2400 ? m.getInt("bash") + 1 : 1;
		m.putInt("bash", n);
		m.putLong("bashT", now);
		if (n >= 3)
			return false;
		HutWitchEntity w = witch(sl, be);
		if (w != null)
			voice(sl, w, 16, n == 1 ? "Не виламуй мені двері! Постукай, як людина!" : "Ще раз — і хата тобі покаже!");
		else
			ambient(sl, center(be), 16, "Хата загрозливо рипнула всіма дошками.");
		sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 1.5F, 0.4F);
		dust(sl, be, 20);
		return true;
	}

	static void knock(ServerLevel sl, HutHeartBlockEntity be, ServerPlayer p, BlockPos door) {
		CompoundTag L = be.life;
		long now = sl.getGameTime();
		if (now - L.getLong("KnockT") < 6)
			return;
		int n = now - L.getLong("KnockT") < 80 ? L.getInt("KnockN") + 1 : 1;
		L.putLong("KnockT", now);
		L.putInt("KnockN", n);
		be.setChanged();
		sl.playSound(null, door, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, 0.18F + Math.min(n, 6) * 0.04F, 1.7F);
		if (n != 1 && n != 3 && n != 6)
			return;
		HutWitchEntity w = witch(sl, be);
		CompoundTag m = mem(be, p.getUUID());
		int r = rec(m), ch = character(be), pr = profile(be);
		Spots s = spots(sl, be);
		RandomSource rnd = sl.random;
		if (be.kind() == HutKind.BOSS) {
			if (w != null)
				voice(sl, w, 20, n == 1 ? "Хто там у мої двері товчеться? Заходь, як не боїшся... хе-хе." : "Стукай, стукай. Болото все чує.");
			else
				p.displayClientMessage(Component.literal("§7Тиша. Лише болото булькає під ногами."), true);
			return;
		}
		if (L.getBoolean("Sleep")) {
			if (n < 6) {
				p.displayClientMessage(Component.literal(n == 1 ? "§7З-за дверей чути важке сопіння. Хата спить." : "§7Хата хропе далі, аж віконниці ходять."), true);
				sound(sl, be.getBlockPos().above(3), SoundEvents.FOX_SLEEP, 1.4F, 0.45F);
				return;
			}
			// достукався — розбудив
			L.putBoolean("Sleep", false);
			L.putLong("Grump", now + 2400);
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 2.0F, 0.45F);
			dust(sl, be, 40);
			shutters(sl, s, true);
			p.displayClientMessage(Component.literal("§7Хата прокинулась і сердито рипить: розбудили!"), true);
			add(m, "ht", -1);
			if (ch == BRAWLER || ch == CAPRICIOUS)
				hopScare(sl, be, p);
			if (w != null)
				voice(sl, w, 16, "Ну хто там гупає?! Розбудив і мене, і хату!");
			return;
		}
		if (w == null) {
			p.displayClientMessage(Component.literal(n == 1 ? "§7Ніхто не озивається. Схоже, нікого нема вдома." : "§7Тиша. Лише десь під підлогою тихенько кудкудакнуло."), true);
			if (n >= 3)
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 0.6F, 0.5F);
			return;
		}
		if (w.isWitchForm() && !w.isMistress()) {
			voice(sl, w, 16, "Геть від моїх дверей!");
			slam(sl, be, s);
			return;
		}
		if (r >= OFF_WITCH) {
			if (n == 1)
				voice(sl, w, 16, pick(rnd, "Знаю я тебе. Не відчиню!", "А, це ти... Іди, звідки прийшов."));
			else {
				slam(sl, be, s);
				if (ch == BRAWLER || n == 6)
					hopScare(sl, be, p);
				if (n == 6)
					voice(sl, w, 16, "Хатко, проводь гостя!");
			}
			return;
		}
		if (n == 6) {
			voice(sl, w, 16, pick(rnd, "Та чую я, чую! Не виламуй мені двері!", "Ото вже настирливе... Ну заходь, коли так."));
			L.putLong("Grump", now + 1200);
			if (ch == BRAWLER) {
				hopScare(sl, be, p);
				return;
			}
		}
		boolean invite = switch (pr) {
			case HOSPITABLE, HEALER, CUNNING -> true;
			case GRUMPY, DANGEROUS -> r >= KNOWN || n >= 3;
			default -> r >= FRIEND || r >= KNOWN && n >= 3;
		};
		if (pr == HERMIT && sl.isNight() && r < FRIEND)
			invite = false;
		if (now < L.getLong("Grump"))
			invite = invite && (r >= KNOWN || n >= 6);
		if (n == 1 && (!invite || r == STRANGER && pr != HOSPITABLE && pr != CUNNING)) {
			voice(sl, w, 16, switch (pr) { // «хто там?»
				case HOSPITABLE -> "Хто там? Заходь, не заперто!";
				case GRUMPY -> "Хто там гупає?!";
				case CUNNING -> "А хто ж то до бабці стукає? Хе-хе...";
				case DANGEROUS -> "...Хто там?";
				case HEALER -> "Хто там? Хворий чи здоровий?";
				default -> "Нікого нема вдома!";
			});
			if (ch == CURIOUS) {
				BlockPos sh = nearest(s.shutters, p.position());
				if (sh != null && !L.contains("PeekBack")) {
					toggle(sl, sh);
					L.putLong("PeekBack", sh.asLong());
					L.putLong("PeekBackT", now + 40);
				}
			}
			return;
		}
		if (!invite) {
			voice(sl, w, 16, switch (pr) { // бурмоче за дверима
				case HOSPITABLE -> "Ой, зачекай, руки в тісті...";
				case GRUMPY -> "Ходять тут, гупають... Ні хвилини спокою.";
				case CUNNING -> "Ще трохи постукай, а я подумаю...";
				case DANGEROUS -> "Стукай, стукай...";
				case HEALER -> "Зараз, зараз, зілля докипить...";
				default -> "Кажу ж — нікого нема!";
			});
			if (ch == TIMID)
				shutters(sl, s, false);
			return;
		}
		// запрошує
		m.putLong("inv", now);
		L.putLong("Shut", 0);
		if (pr == DANGEROUS || pr == CUNNING && rnd.nextBoolean()) {
			doors(sl, s, true, null);
			p.displayClientMessage(Component.literal("§7Двері самі собою тихенько прочинились..."), true);
		} else {
			voice(sl, w, 16, switch (pr) {
				case HOSPITABLE -> r >= KNOWN ? "Заходь, заходь, голубчику, я вже й виглядала!" : "Заходь, дитино, двері не замкнені!";
				case GRUMPY -> "Ну заходь уже, раз прийшов.";
				case CUNNING -> "Заходь, соколику, заходь...";
				case HEALER -> "Заходь, подивлюся, що з тобою.";
				case DANGEROUS -> "Заходь.";
				default -> "Ну... заходь, раз ти свій.";
			});
			doors(sl, s, true, null);
		}
		if (ch == CAPRICIOUS && rnd.nextBoolean() || ch == TIMID && r == STRANGER) { // хата не згодна з господинею
			L.putLong("QuarT", now + 25);
			L.putInt("QuarS", 0);
		}
	}

	// ------------------------------------------------------------------ правила хати: двері, чуже добро
	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void rightClick(PlayerInteractEvent.RightClickBlock e) {
		if (!(e.getLevel() instanceof ServerLevel sl) || !(e.getEntity() instanceof ServerPlayer p))
			return;
		if (HutTales.click(e, sl, p))
			return;
		BlockState st = sl.getBlockState(e.getPos());
		Block b = st.getBlock();
		boolean door = b instanceof DoorBlock, container = b instanceof BarrelBlock || b instanceof AbstractFurnaceBlock || b instanceof ChestBlock || b instanceof BrewingStandBlock
				|| b == DecorBlocks.SKRYNIA;
		if (!door && !container)
			return;
		HutHeartBlockEntity be = heartFor(sl, e.getPos());
		if (be == null)
			return;
		if (door) {
			if (holdsDoor(sl, be, p) && !(st.getBlock() instanceof DoorBlock d && d.isOpen(st))) {
				e.setCanceled(true);
				e.setCancellationResult(InteractionResult.FAIL);
				p.displayClientMessage(Component.literal("§7Двері не піддаються — наче хтось тримає їх зсередини. Може, постукати?"), true);
				sound(sl, e.getPos(), SoundEvents.WOODEN_DOOR_CLOSE, 0.6F, 0.5F);
			}
			return;
		}
		HutWitchEntity w = witch(sl, be);
		if (w == null || w.isWitchForm() || p.isCreative() || w.distanceTo(p) > 10 || !w.hasLineOfSight(p))
			return;
		CompoundTag m = mem(be, p.getUUID());
		if (rec(m) == FRIEND)
			return;
		long d = day(sl);
		int k = m.getLong("snD") == d ? m.getInt("snoop") + 1 : 1;
		m.putLong("snD", d);
		m.putInt("snoop", k);
		w.getLookControl().setLookAt(p, 30, 30);
		if (k == 1) {
			voice(sl, w, 12, "Е-е, гостю! У чужій хаті по скринях не нишпорять!");
			add(m, "wt", -1);
		} else if (k == 2) {
			e.setCanceled(true);
			voice(sl, w, 12, "Я ж казала — не руш!");
			add(m, "wt", -2);
		} else {
			e.setCanceled(true);
			if (HutTales.lock(sl, be, p, w))
				return;
			voice(sl, w, 12, "Ану геть від мого добра! Хатко, а покажи гостеві, де поріг!");
			Vec3 away = p.position().subtract(Vec3.atCenterOf(e.getPos())).multiply(1, 0, 1);
			if (away.lengthSqr() > 0.01) {
				away = away.normalize();
				p.push(away.x * 0.6, 0.25, away.z * 0.6);
				p.hurtMarked = true;
			}
			add(m, "wt", -2);
			add(m, "hos", 1);
		}
	}

	public static void offendHut(ServerLevel sl, HutHeartBlockEntity be, Player p) {
		CompoundTag m = mem(be, p.getUUID());
		flag(m, F_OFF_HUT);
		add(m, "hos", 2);
		add(m, "ht", -3);
		m.putLong("hd", day(sl));
		ambient(sl, center(be), 20, "Хата обурено скрикнула: «Ко-ко-КО!»");
	}

	public static void offendWitch(ServerLevel sl, @Nullable BlockPos home, Player p) {
		if (home == null || !(sl.getBlockEntity(home) instanceof HutHeartBlockEntity be))
			return;
		CompoundTag m = mem(be, p.getUUID());
		flag(m, F_OFF_WITCH | F_TRUE);
		add(m, "hos", 3);
		add(m, "wt", -5);
		m.putLong("hd", day(sl));
	}

	/** Хата сіла після прогулянки чи бою. */
	public static void settled(ServerLevel sl, BlockPos heart, int mode, @Nullable UUID who) {
		if (!(sl.getBlockEntity(heart) instanceof HutHeartBlockEntity be))
			return;
		SPOTS.remove(be);
		be.life.putBoolean("Sleep", false);
		if (mode == HutEntity.ANGRY && who != null) {
			CompoundTag m = mem(be, who);
			add(m, "hos", 1);
			be.life.putLong("Shut", sl.getGameTime() + 2400); // дметься — двері тримає
			Player p = sl.getPlayerByUUID(who);
			HutWitchEntity w = witch(sl, be);
			if (p instanceof ServerPlayer sp && sp.distanceToSqr(Vec3.atCenterOf(heart)) < 64 * 64)
				sp.sendSystemMessage(Component.literal(w != null ? "§5" + w.getName().getString() + "§7: «Отак тобі! Наступного разу хата ще не так провчить!»"
						: "§7Хата всілась, надулась і відвернула віконниці."));
		}
		be.setChanged();
		HutTales.settled(sl, heart, mode);
	}

	// ------------------------------------------------------------------ хата на ногах: вигуки з вікна, кроки болотяної
	public static void walking(ServerLevel sl, HutEntity hut) {
		int mode = hut.mode();
		if ((mode == HutEntity.ANGRY || mode == HutEntity.BOSS) && hut.getState() == HutEntity.ACTIVE && hut.tickCount % 160 == 0) {
			for (HutWitchEntity w : hut.riders()) {
				int pr = DANGEROUS;
				for (HutEntity.Piece pc : hut.pieces())
					if (pc.state().getBlock() instanceof HutHeartBlock && pc.tag() != null)
						pr = pc.tag().getCompound("Life").getInt("Prof");
				String line = switch (pr) {
					case HOSPITABLE -> pick(sl.random, "Ой, хатко, тільки не до смерті!", "Не бий його дуже, він же ще дурненький!");
					case GRUMPY -> pick(sl.random, "Так йому, хатко! Топчи!", "Будеш знати, як по чужих хатах лазити!");
					case CUNNING -> pick(sl.random, "Хе-хе, а тепер побігай!", "Ліворуч, хатко, він ліворуч побіг!");
					case HEALER -> pick(sl.random, "Ой, полатаю я тебе потім... якщо живий будеш!", "Хатко, легше, легше!");
					case HERMIT -> pick(sl.random, "Казала ж — не ходи сюди!", "Геть! Геть із мого лісу!");
					default -> pick(sl.random, "Ловись, ловись, рибко!", "З тебе гарна юшка вийде!", "Тікай, тікай — далеко не втечеш!");
				};
				for (ServerPlayer p : sl.players())
					if (p.distanceToSqr(hut) < 32 * 32)
						p.sendSystemMessage(Component.literal("§5" + w.getName().getString() + " §7(з вікна): «" + line + "»"));
				w.laugh();
				break;
			}
		}
		if (hut.kind() == HutKind.BOSS && hut.getDeltaMovement().horizontalDistanceSqr() > 1.0E-3) { // довгі важкі кроки
			sl.playSound(null, hut.getX(), hut.getY(), hut.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 2.2F, 0.4F);
			BlockState g = sl.getBlockState(hut.blockPosition().below());
			if (!g.isAir())
				sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, g), hut.getX(), hut.getY() + 0.1, hut.getZ(), 30, 1.5, 0.05, 1.5, 0.1);
		}
	}

	/** Болотяна встала — довколишні хатки ховаються: присідають, зачиняють віконниці. */
	public static void bossWoke(ServerLevel sl, BlockPos boss) {
		for (HutHeartBlockEntity be : new ArrayList<>(HutHeartBlockEntity.LOADED)) {
			if (be.isRemoved() || be.getLevel() != sl || be.kind() == HutKind.BOSS || be.perched || be.getBlockPos().distSqr(boss) > 192 * 192)
				continue;
			Spots s = spots(sl, be);
			shutters(sl, s, false);
			slam(sl, be, s);
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 1.5F, 0.6F);
			dust(sl, be, 30);
			be.life.putLong("Shut", sl.getGameTime() + 6000);
			be.life.putBoolean("Sleep", false);
			be.setChanged();
			ambient(sl, center(be), 24, "Хатка злякано присіла й позачиняла віконниці: десь устала болотяна.");
		}
	}

	// ------------------------------------------------------------------ болотяна: попередження, сліди, силует, Яга дивиться
	static void bossTick(ServerLevel sl, HutHeartBlockEntity be, @Nullable HutWitchEntity w) {
		Vec3 c = center(be);
		for (ServerPlayer p : sl.players()) {
			if (p.isSpectator())
				continue;
			double d = Math.sqrt(p.distanceToSqr(c));
			if (d > 96)
				continue;
			CompoundTag m = mem(be, p.getUUID());
			int f = m.getInt("f");
			if ((f & F_WARNED) == 0 && d < 64) {
				flag(m, F_WARNED);
				p.sendSystemMessage(Component.literal("§2Земля тут чвакає й ледь чутно здригається. Десь поруч ходить щось дуже важке..."));
				p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 1.0F, 0.5F);
			}
			if (w != null && d < 40)
				w.getLookControl().setLookAt(p, 10, 10);
			if ((f & F_YAGA) == 0 && w != null && d < 28 && w.hasLineOfSight(p)) {
				flag(m, F_YAGA);
				p.sendSystemMessage(Component.literal("§7З віконця болотяної хати на тебе дивиться стара з кістяною ногою. Довго. Не кліпаючи."));
			}
			if (d > 18 && d < 64 && sl.random.nextInt(6) == 0)
				footprints(sl, be, p);
			if (sl.isNight() && d > 40 && sl.random.nextInt(25) == 0)
				silhouette(sl, be, p);
		}
	}

	/** Здоровенні курячі сліди з болота до хати — довгим кроком. */
	static void footprints(ServerLevel sl, HutHeartBlockEntity be, ServerPlayer p) {
		Vec3 c = center(be);
		Vec3 dir = p.position().subtract(c).multiply(1, 0, 1).normalize().yRot((sl.random.nextFloat() - 0.5F) * 1.2F);
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		for (int i = 0; i < 7; i++) {
			Vec3 at = c.add(dir.scale(7 + i * 3.6)).add(side.scale(i % 2 == 0 ? 1.3 : -1.3));
			int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
			BlockState g = sl.getBlockState(new BlockPos(Mth.floor(at.x), y - 1, Mth.floor(at.z)));
			if (g.isAir())
				continue;
			BlockParticleOption o = new BlockParticleOption(ParticleTypes.BLOCK, g);
			for (float a : new float[] {-0.5F, 0F, 0.5F}) { // три пальці вперед, один назад
				Vec3 toe = at.add(dir.yRot(a).scale(-0.9));
				sl.sendParticles(p, o, true, toe.x, y + 0.05, toe.z, 4, 0.08, 0.0, 0.08, 0.0);
			}
			Vec3 heel = at.add(dir.scale(0.5));
			sl.sendParticles(p, o, true, heel.x, y + 0.05, heel.z, 3, 0.05, 0.0, 0.05, 0.0);
		}
	}

	/** Вночі здалеку: темний силует хати на довжелезних ногах — лише на мить. */
	static void silhouette(ServerLevel sl, HutHeartBlockEntity be, ServerPlayer p) {
		Vec3 c = center(be);
		Direction f = facing(be);
		Vec3 side = Vec3.atLowerCornerOf(f.getClockWise().getNormal());
		for (int leg = -1; leg <= 1; leg += 2)
			for (double y = 0; y < 10; y += 0.5)
				sl.sendParticles(p, ParticleTypes.SQUID_INK, true, c.x + side.x * leg * (2 + y * 0.05), c.y + y, c.z + side.z * leg * (2 + y * 0.05), 1, 0, 0, 0, 0);
		for (double a = -4; a <= 4; a += 0.5)
			for (double y = 10; y <= 15; y += 0.5)
				if (Math.abs(a) > 3.6 || y < 10.4 || y > 14.6 || Math.abs(a) < 0.3 && y > 14)
					sl.sendParticles(p, ParticleTypes.SQUID_INK, true, c.x + side.x * a, c.y + y, c.z + side.z * a, 1, 0, 0, 0, 0);
	}

	// ------------------------------------------------------------------ звірі
	static void pets(ServerLevel sl, HutHeartBlockEntity be, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		int pets = L.getInt("Pets");
		BlockPos h = be.getBlockPos();
		Spots s = spots(sl, be);
		if (!L.getBoolean("PetsDone")) {
			L.putBoolean("PetsDone", true);
			if ((pets & PET_CAT) != 0) {
				Cat cat = EntityType.CAT.create(sl);
				BlockPos at = any(s.floor, sl.random);
				if (cat != null && at != null) {
					cat.setVariant(BuiltInRegistries.CAT_VARIANT.getOrThrow(CatVariant.ALL_BLACK));
					cat.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, sl.random.nextFloat() * 360, 0);
					cat.setPersistenceRequired();
					cat.addTag("mythology_olenchik_hut_cat");
					sl.addFreshEntity(cat);
					L.putUUID("Cat", cat.getUUID());
				}
			}
			if ((pets & PET_FROGS) != 0)
				for (int i = 0; i < 2; i++) {
					Frog fr = EntityType.FROG.create(sl);
					if (fr == null)
						continue;
					int lx = (i == 0 ? -1 : 1) * (be.kind().maxX() + 2);
					BlockPos at = HutEntity.worldPos(h, facing(be), lx, 0, sl.random.nextInt(3) - 1);
					at = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
					fr.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, sl.random.nextFloat() * 360, 0);
					fr.setPersistenceRequired();
					sl.addFreshEntity(fr);
				}
			be.setChanged();
		}
		// кіт тримається хати: якщо хата переїхала — сам приходить на нове місце (пішки)
		if (L.hasUUID("Cat") && sl.getEntity(L.getUUID("Cat")) instanceof Cat cat && cat.isAlive() && !cat.isTame()) {
			if (cat.distanceToSqr(Vec3.atCenterOf(h)) > 12 * 12 && cat.getNavigation().isDone())
				cat.getNavigation().moveTo(h.getX() + 0.5, h.getY() + 1, h.getZ() + 0.5, 1.0);
			Player off = sl.getNearestPlayer(cat, 6);
			if (off != null && recognise(be, off) >= OFF_WITCH && sl.random.nextInt(4) == 0) {
				cat.getLookControl().setLookAt(off);
				sl.playSound(null, cat.getX(), cat.getY(), cat.getZ(), SoundEvents.CAT_HISS, SoundSource.NEUTRAL, 1.0F, 1.0F);
			}
		}
		// сова на гребені даху вночі
		if ((pets & PET_OWL) != 0 && sl.isNight() && sl.random.nextInt(30) == 0) {
			BlockPos roof = h.above(be.kind().sizeY());
			if (sl.getBlockState(roof).isAir() && sl.getEntitiesOfClass(ForestBird.class, new AABB(roof).inflate(12)).isEmpty() && ForestContent.bird != null) {
				ForestBird owl = ForestContent.bird.create(sl);
				if (owl != null) {
					CompoundTag t = new CompoundTag();
					owl.saveWithoutId(t);
					t.putBoolean("Owl", true);
					owl.load(t);
					owl.moveTo(roof.getX() + 0.5, roof.getY(), roof.getZ() + 0.5, facing(be).toYRot(), 0);
					sl.addFreshEntity(owl);
				}
			}
		}
	}

	// ------------------------------------------------------------------ загрози й сусіди (пріоритет загроз)
	static void threats(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		long now = sl.getGameTime();
		Vec3 c = center(be);
		BlockPos door = s.doors.isEmpty() ? be.getBlockPos() : s.doors.get(0);
		AABB box = new AABB(be.getBlockPos()).inflate(12, 6, 12);
		Monster pick = null;
		int best = 0;
		for (Monster m : sl.getEntitiesOfClass(Monster.class, box, m -> m.isAlive() && !(m instanceof Witch))) {
			LivingEntity t = m.getTarget();
			int pri = t instanceof HutWitchEntity ? 3 : t instanceof Player pl && recognise(be, pl) >= PEACEFUL && recognise(be, pl) < OFF_WITCH ? 2
					: m.distanceToSqr(Vec3.atCenterOf(door)) < 36 ? 1 : 0;
			if (pri > best) {
				best = pri;
				pick = m;
			}
		}
		int ch = character(be), pr = profile(be);
		if (pick != null) {
			if (ch == TIMID) {
				if (L.getLong("Shut") < now) {
					slam(sl, be, s);
					shutters(sl, s, false);
					L.putLong("Shut", now + 600);
					ambient(sl, c, 20, "Хата злякано позачиняла все, що мала.");
				}
			} else if (now >= L.getLong("KickT")) {
				boolean defend = ch == BRAWLER || best == 3 || best >= 2 && (ch == OBEDIENT || ch == KIND || ch == SLY);
				if (defend && pick.distanceToSqr(c) < 9 * 9) { // хата б'є ногою
					Vec3 dir = pick.position().subtract(c).multiply(1, 0, 1);
					dir = dir.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : dir.normalize();
					pick.hurt(sl.damageSources().magic(), 5);
					pick.knockback(1.4, -dir.x, -dir.z);
					sl.playSound(null, pick.getX(), pick.getY(), pick.getZ(), SoundEvents.CHICKEN_HURT, SoundSource.BLOCKS, 1.0F, 0.5F);
					sl.playSound(null, pick.getX(), pick.getY(), pick.getZ(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 0.8F);
					legsShift(sl, be);
					L.putLong("KickT", now + 40);
				} else if (w != null && !w.isWitchForm() && best >= 2 && (pr == DANGEROUS || pr == HEALER || pr == CUNNING) && w.hasLineOfSight(pick)) {
					pick.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1));
					pick.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
					sl.sendParticles(ParticleTypes.WITCH, pick.getX(), pick.getY() + 1, pick.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
					voice(sl, w, 16, pick(sl.random, "Киш, нечиста сило!", "А йди-но ти звідси, поки ноги несуть!"));
					L.putLong("KickT", now + 80);
				}
			}
			return;
		}
		// люди з села / чумаки — хата ховається або цікавиться
		if (now > L.getLong("NeighT")) {
			AbstractVillager v = sl.getEntitiesOfClass(AbstractVillager.class, box, e -> e.isAlive()).stream().findFirst().orElse(null);
			if (v != null) {
				L.putLong("NeighT", now + 2400);
				if (ch == TIMID || pr == HERMIT) {
					shutters(sl, s, false);
					ambient(sl, c, 20, "Хата затулилась віконницями від людських очей.");
				} else if (ch == CURIOUS) {
					BlockPos sh = nearest(s.shutters, v.position());
					if (sh != null && !L.contains("PeekBack")) {
						toggle(sl, sh);
						L.putLong("PeekBack", sh.asLong());
						L.putLong("PeekBackT", now + 60);
					}
				}
			}
			Witch other = sl.getEntitiesOfClass(Witch.class, box.inflate(4), e -> e.isAlive()).stream().findFirst().orElse(null);
			if (other != null && w != null) { // інша відьма — подруга
				L.putLong("NeighT", now + 2400);
				voice(sl, w, 16, pick(sl.random, "О, кума прилетіла! Заходь, посудачимо.", "Здорова була, сестро. Що там у вашому лісі чути?"));
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.0F, 1.2F);
			}
			LisovykEntity lis = sl.getEntitiesOfClass(LisovykEntity.class, box.inflate(4), e -> e.isAlive()).stream().findFirst().orElse(null);
			if (lis != null) { // лісовий господар — хата шанобливо присідає
				L.putLong("NeighT", now + 6000);
				dust(sl, be, 30);
				sound(sl, be.getBlockPos(), SoundEvents.WOOD_STEP, 1.2F, 0.5F);
				ambient(sl, c, 20, "Хата шанобливо присіла перед лісовиком.");
			}
		}
	}

	// ------------------------------------------------------------------ розпорядок відьми (з її тіку, раз на секунду)
	public static void witchTick(ServerLevel sl, HutWitchEntity w) {
		BlockPos home = w.home();
		if (home == null || !(sl.getBlockEntity(home) instanceof HutHeartBlockEntity be) || be.perched && !w.isMistress())
			return;
		if (HutTales.witchHook(sl, w))
			return;
		Player near = sl.getNearestPlayer(w, 32);
		if (near == null)
			return;
		spyglass(sl, be, w);
		if (w.isWitchForm() || w.getTradingPlayer() != null || Talk.held(w))
			return;
		CompoundTag L = be.life;
		Spots s = spots(sl, be);
		long t = sl.getDayTime() % 24000, now = sl.getGameTime(), d = day(sl);
		int pr = profile(be);
		if (t < 2500) { // ранок: гасить свічки, мете, годує хату
			if (t > 200)
				candles(sl, s, false);
			if (w.getNavigation().isInProgress() || sl.random.nextInt(3) == 0) {
				sl.sendParticles(ParticleTypes.WHITE_ASH, w.getX(), w.getY() + 0.1, w.getZ(), 4, 0.4, 0.05, 0.4, 0.01);
				if (sl.random.nextInt(3) == 0)
					sl.playSound(null, w.getX(), w.getY(), w.getZ(), SoundEvents.WOOL_STEP, SoundSource.NEUTRAL, 0.4F, 1.5F);
			}
			if (L.getLong("Fed") != d + 1 && t > 400 && !s.doors.isEmpty()) { // турбота: годує хату зерном біля ґанку
				L.putLong("Fed", d + 1);
				BlockPos door = s.doors.get(0);
				Vec3 out = Vec3.atCenterOf(door).add(Vec3.atLowerCornerOf(facing(be).getNormal()).scale(1.5));
				sl.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.WHEAT_SEEDS)), out.x, out.y, out.z, 30, 0.8, 0.2, 0.8, 0.1);
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.5F, 1.1F);
				voice(sl, w, 14, pick(sl.random, "Ціп-ціп-ціп, моя хатонько! Ось тобі зернятко.", "Їж, стара, їж. Цілу ніч на ногах стояла."));
			}
		} else if (t < 10000) { // день: казан, піч, трави
			int job = (int) ((now / 1200) % 3);
			BlockPos at = job == 0 ? any(s.cauldrons, sl.random) : job == 1 ? any(s.stoves, sl.random) : any(s.barrels, sl.random);
			if (at != null)
				work(sl, w, at, job);
		} else if (t < 13000) { // вечір: свічки, вечеря, розмова з хатою
			candles(sl, s, true);
			BlockPos at = any(s.stoves, sl.random);
			if (at != null && (now / 600) % 2 == 0)
				work(sl, w, at, 1);
			else if (sl.random.nextInt(90) == 0)
				hutChat(sl, be, w);
		} else { // ніч: спить; небезпечна й хитра опівночі чаклують над казаном
			boolean witching = (pr == DANGEROUS || pr == CUNNING) && t > 17000 && t < 19000;
			if (!witching) {
				w.rest = 40;
				w.getNavigation().stop();
				if (t > 18000)
					candles(sl, s, false);
				return;
			}
			candles(sl, s, true);
			BlockPos cauldron = any(s.cauldrons, sl.random);
			if (cauldron != null) {
				work(sl, w, cauldron, 0);
				sl.sendParticles(ParticleTypes.WITCH, cauldron.getX() + 0.5, cauldron.getY() + 1.0, cauldron.getZ() + 0.5, 4, 0.2, 0.3, 0.2, 0.02);
				sl.sendParticles(ParticleTypes.ENCHANT, cauldron.getX() + 0.5, cauldron.getY() + 1.4, cauldron.getZ() + 0.5, 6, 0.3, 0.4, 0.3, 0.3);
			}
			// випадкове підглядання: хтось дивиться крізь вікно — і на мить бачить справжню подобу
			for (ServerPlayer p : sl.players()) {
				if (p.distanceToSqr(w) > 16 * 16 || !w.hasLineOfSight(p) || sl.random.nextInt(12) != 0)
					continue;
				Vec3 to = w.getEyePosition().subtract(p.getEyePosition()).normalize();
				if (p.getViewVector(1).dot(to) < 0.95)
					continue;
				w.flashTrueForm(50);
				flag(mem(be, p.getUUID()), F_TRUE);
				p.displayClientMessage(Component.literal("§7Ти міг би заприсягтися: на мить бабуся над казаном стала зовсім іншою..."), true);
				break;
			}
		}
	}

	/** Робота біля печі / казана / діжки: підійти, глянути, і щоб було видно й чутно. */
	static void work(ServerLevel sl, HutWitchEntity w, BlockPos at, int job) {
		Vec3 c = Vec3.atCenterOf(at);
		if (w.distanceToSqr(c) > 3.2) {
			if (w.getNavigation().isDone())
				w.getNavigation().moveTo(c.x, at.getY(), c.z, 0.5);
			return;
		}
		w.getNavigation().stop();
		w.rest = 30;
		w.getLookControl().setLookAt(c.x, c.y, c.z);
		switch (job) {
			case 0 -> { // помішує в казані
				sl.sendParticles(ParticleTypes.BUBBLE_POP, c.x, at.getY() + 0.95, c.z, 5, 0.2, 0.02, 0.2, 0.01);
				if (sl.random.nextInt(2) == 0)
					sl.playSound(null, at, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.4F, 0.8F);
			}
			case 1 -> { // порається біля печі
				BlockState st = sl.getBlockState(at);
				Direction f = st.hasProperty(AbstractFurnaceBlock.FACING) ? st.getValue(AbstractFurnaceBlock.FACING) : Direction.NORTH;
				Vec3 fr = c.add(Vec3.atLowerCornerOf(f.getNormal()).scale(0.55));
				sl.sendParticles(ParticleTypes.FLAME, fr.x, at.getY() + 0.3, fr.z, 2, 0.15, 0.1, 0.15, 0.0);
				sl.sendParticles(ParticleTypes.SMOKE, fr.x, at.getY() + 0.5, fr.z, 2, 0.15, 0.1, 0.15, 0.0);
				if (sl.random.nextInt(2) == 0)
					sl.playSound(null, at, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.8F, 1.0F);
			}
			default -> { // перебирає трави
				sl.sendParticles(ParticleTypes.COMPOSTER, c.x, at.getY() + 1.0, c.z, 4, 0.3, 0.1, 0.3, 0.0);
				if (sl.random.nextInt(3) == 0)
					sl.playSound(null, at, SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 0.6F, 1.2F);
			}
		}
	}

	/** Господиня розмовляє з хатою — а хата відповідає по-своєму. */
	static void hutChat(ServerLevel sl, HutHeartBlockEntity be, HutWitchEntity w) {
		int ch = character(be);
		voice(sl, w, 12, pick(sl.random, "Ну що, стара, не мерзнуть ноги?", "Ти мені не рипи, бо продам циганам на курятник!", "Хто ж у нас найкраща хатка в лісі? Ти, ти...",
				"Завтра підемо до річки, ноги помиємо.", "Знову ти пір'я по всій хаті розкидала?"));
		switch (ch) {
			case CAPRICIOUS -> {
				sound(sl, be.getBlockPos(), SoundEvents.WOODEN_DOOR_CLOSE, 1.0F, 0.6F);
				ambient(sl, center(be), 12, "Хата вередливо грюкнула віконцем.");
			}
			case KIND, OBEDIENT -> sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.2F, 1.2F);
			case BRAWLER -> legsShift(sl, be);
			default -> sound(sl, be.getBlockPos(), SoundEvents.WOOD_STEP, 1.0F, 0.5F);
		}
	}

	/** «Дзеркальце» — підзорна труба: крізь скельце видно правду про бабусю. */
	static void spyglass(ServerLevel sl, HutHeartBlockEntity be, HutWitchEntity w) {
		if (w.isWitchForm())
			return;
		for (ServerPlayer p : sl.players()) {
			if (!p.isScoping() || p.distanceToSqr(w) > 48 * 48 || !w.hasLineOfSight(p))
				continue;
			Vec3 to = w.getEyePosition().subtract(p.getEyePosition()).normalize();
			if (p.getViewVector(1).dot(to) < 0.995)
				continue;
			CompoundTag m = mem(be, p.getUUID());
			long now = sl.getGameTime();
			if (now - m.getLong("spy") < 1200)
				continue;
			m.putLong("spy", now);
			flag(m, F_TRUE);
			sl.sendParticles(p, ParticleTypes.WITCH, true, w.getX(), w.getY() + 1.4, w.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
			p.displayClientMessage(Component.literal("§5У скельці видно правду: очі в бабусі жевріють, мов жарини, а тінь у неї — з кістяною ногою."), true);
		}
	}

	// ------------------------------------------------------------------ чудасії
	static void oddity(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		long now = sl.getGameTime();
		if (L.getBoolean("Sleep") || now < L.getLong("OddT"))
			return;
		Vec3 c = center(be);
		Player p = sl.getNearestPlayer(c.x, c.y, c.z, 16, e -> !e.isSpectator());
		if (p == null)
			return;
		L.putLong("OddT", now + 500 + sl.random.nextInt(1100));
		int mask = L.getInt("Odd");
		List<Integer> can = new ArrayList<>();
		for (int i = 0; i < 20; i++)
			if ((mask & 1 << i) != 0)
				can.add(i);
		if (can.isEmpty())
			return;
		boolean in = inside(sl, be, p), night = sl.isNight();
		RandomSource r = sl.random;
		int k = can.get(r.nextInt(can.size()));
		BlockPos h = be.getBlockPos();
		switch (k) {
			case 0 -> { // мітла сама мете хату
				BlockPos f = any(s.floor, r);
				if (f != null) {
					floating(sl, Vec3.atBottomCenterOf(f).add(0, 0.6, 0), new ItemStack(HomeContent.broom), new Vec3((r.nextDouble() - 0.5) * 0.12, 0, (r.nextDouble() - 0.5) * 0.12), 70);
					sl.playSound(null, f, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.6F, 1.6F);
					if (in)
						tell(p, "Мітла сама собою пройшлася хатою — і завмерла в кутку.");
				}
			}
			case 1 -> { // ополоник сам помішує в казані
				BlockPos cl = any(s.cauldrons, r);
				if (cl != null) {
					floating(sl, Vec3.atCenterOf(cl).add(0, 0.7, 0), new ItemStack(Items.STICK), new Vec3(0.03, 0, 0.0), 60);
					sl.sendParticles(ParticleTypes.BUBBLE_POP, cl.getX() + 0.5, cl.getY() + 0.95, cl.getZ() + 0.5, 12, 0.25, 0.02, 0.25, 0.02);
					sl.playSound(null, cl, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.7F, 0.7F);
					if (in)
						tell(p, "У казані щось само собою помішує — і нікого поруч.");
				}
			}
			case 2 -> { // свічки самі спалахують, коли гість заходить
				if (in) {
					candles(sl, s, true);
					tell(p, "Свічки самі собою спалахнули, наче на тебе чекали.");
				}
			}
			case 3 -> { // голоси з печі
				BlockPos st = any(s.stoves, r);
				if (st != null) {
					sl.playSound(null, st, SoundEvents.VILLAGER_AMBIENT, SoundSource.BLOCKS, 0.5F, 0.5F);
					sl.sendParticles(ParticleTypes.SMOKE, st.getX() + 0.5, st.getY() + 0.8, st.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
					if (p.distanceToSqr(Vec3.atCenterOf(st)) < 49)
						tell(p, "Із печі хтось невдоволено бурмоче...");
				}
			}
			case 4 -> { // посуд підстрибує
				BlockPos f = any(s.floor, r);
				if (f != null) {
					floating(sl, Vec3.atBottomCenterOf(f).add(0, 0.2, 0), new ItemStack(Items.BOWL), new Vec3(0, 0.25, 0), 25).setNoGravity(false);
					sl.playSound(null, f, SoundEvents.DECORATED_POT_HIT, SoundSource.BLOCKS, 0.8F, 1.3F);
					if (in)
						tell(p, "Миска на полиці сама собою підстрибнула й задзвеніла.");
				}
			}
			case 5 -> { // двері самі відчиняються — і зачиняються
				if (!anyDoorOpen(sl, s) && !holdsDoor(sl, be, p)) {
					doors(sl, s, true, null);
					L.putLong("DoorBackT", now + 40);
				}
			}
			case 6 -> sound(sl, h, SoundEvents.CHICKEN_AMBIENT, 0.8F, 0.45F); // кудкудакання з-під підлоги
			case 7 -> { // перо з курячої ноги
				if (L.getInt("Feathers") < 6) {
					L.putInt("Feathers", L.getInt("Feathers") + 1);
					ItemEntity it = new ItemEntity(sl, c.x + (r.nextDouble() - 0.5) * 3, c.y + 0.4, c.z + (r.nextDouble() - 0.5) * 3, new ItemStack(Items.FEATHER));
					sl.addFreshEntity(it);
				}
			}
			case 8 -> { // довкола хати все росте швидше
				for (int i = 0; i < 6; i++) {
					BlockPos g = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.offset(r.nextInt(17) - 8, 0, r.nextInt(17) - 8));
					for (BlockPos b : new BlockPos[] {g, g.below()})
						if (!HutEntity.inHut(sl, h, b) && BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), sl, b)) {
							sl.levelEvent(1505, b, 0);
							break;
						}
				}
			}
			case 9 -> { // казан сам наповнюється
				for (BlockPos cl : s.cauldrons)
					if (sl.getBlockState(cl).is(Blocks.CAULDRON)) {
						sl.setBlock(cl, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3), Block.UPDATE_ALL);
						sl.playSound(null, cl, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7F, 1.0F);
						if (in)
							tell(p, "Порожній казан сам собою наповнився чистою водою.");
						break;
					}
			}
			case 10 -> { // дим із комина складається в кільця
				if (s.chimney != null)
					for (int i = 0; i < 16; i++) {
						double a = i * Math.PI / 8;
						sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, s.chimney.getX() + 0.5 + Math.cos(a) * 0.8, s.chimney.getY() + 2.2, s.chimney.getZ() + 0.5 + Math.sin(a) * 0.8, 1, 0, 0, 0, 0.005);
					}
			}
			case 11 -> { // хата зітхає
				sound(sl, h, SoundEvents.HORSE_BREATHE, 1.4F, 0.4F);
				dust(sl, be, 10);
			}
			case 12 -> { // очі у вікні вночі
				BlockPos sh = night ? nearest(s.shutters, p.position()) : null;
				if (sh != null) {
					Vec3 in2 = Vec3.atCenterOf(sh).add(c.subtract(Vec3.atCenterOf(sh)).multiply(1, 0, 1).normalize().scale(0.9));
					Vec3 side = new Vec3(-(c.z - in2.z), 0, c.x - in2.x).normalize().scale(0.15);
					sl.sendParticles(ParticleTypes.GLOW, in2.x + side.x, in2.y + 0.2, in2.z + side.z, 1, 0, 0, 0, 0);
					sl.sendParticles(ParticleTypes.GLOW, in2.x - side.x, in2.y + 0.2, in2.z - side.z, 1, 0, 0, 0, 0);
				}
			}
			case 13 -> { // тінь пропливає за шибкою
				for (BlockPos sh : s.shutters)
					if (r.nextInt(3) == 0) {
						Vec3 in2 = Vec3.atCenterOf(sh).add(c.subtract(Vec3.atCenterOf(sh)).multiply(1, 0, 1).normalize().scale(0.9));
						sl.sendParticles(ParticleTypes.SQUID_INK, in2.x, in2.y, in2.z, 2, 0.1, 0.2, 0.1, 0.0);
					}
			}
			case 14 -> { // хата чухає ногу
				legsShift(sl, be);
				sound(sl, h, SoundEvents.CHICKEN_STEP, 1.2F, 0.6F);
			}
			case 15 -> { // у діжці хтось стукає зсередини
				BlockPos b = any(s.barrels, r);
				if (b != null) {
					sl.playSound(null, b, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.6F, 0.7F);
					sl.playSound(null, b, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.6F, 0.6F);
					if (in)
						tell(p, "У діжці щось двічі глухо стукнуло зсередини.");
				}
			}
			case 16 -> { // уранці довкола — свіжі курячі сліди
				if (sl.getDayTime() % 24000 < 3000)
					for (int i = 0; i < 10; i++) {
						double a = i * Math.PI / 5 + r.nextDouble() * 0.3, rr = Math.max(be.kind().maxX(), be.kind().maxZ()) + 2.5;
						BlockPos g = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr));
						BlockState gs = sl.getBlockState(g.below());
						if (!gs.isAir())
							sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, gs), g.getX() + 0.5, g.getY() + 0.05, g.getZ() + 0.5, 6, 0.25, 0, 0.25, 0);
					}
			}
			case 17 -> { // хата наспівує
				for (int i = 0; i < 3; i++)
					sl.playSound(null, h, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 0.6F, 0.6F + i * 0.2F + r.nextFloat() * 0.1F);
				chimney(sl, s, ParticleTypes.NOTE, 3);
			}
			case 18 -> { // запах
				chimney(sl, s, ParticleTypes.CAMPFIRE_COSY_SMOKE, 6);
				if (p.distanceToSqr(c) < 144)
					tell(p, pick(r, "З хати тягне борщем і чебрецем.", "Пахне свіжим хлібом і чимось гірким, як полин.", "Із комина тягне сушеною м'ятою."));
			}
			default -> { // лава рипить, наче хтось сів
				BlockPos f = any(s.floor, r);
				if (f != null) {
					sl.playSound(null, f, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 1.0F, 0.6F);
					if (in)
						tell(p, "Лава рипнула, наче хтось невидимий на неї сів.");
				}
			}
		}
	}

	static void tell(Player p, String text) {
		p.displayClientMessage(Component.literal("§7" + text), true);
	}

	/** Річ, що сама літає хатою: не підняти, зникає за мить (чари, а не здобич). */
	static ItemEntity floating(ServerLevel sl, Vec3 at, ItemStack st, Vec3 v, int life) {
		ItemEntity it = new ItemEntity(sl, at.x, at.y, at.z, st, v.x, v.y, v.z);
		it.setNeverPickUp();
		it.setNoGravity(true);
		it.lifespan = life;
		it.addTag("mythology_olenchik_hut_magic");
		sl.addFreshEntity(it);
		return it;
	}

	// ------------------------------------------------------------------ пригоди: загальний механізм
	/** Хто й коли може почати пригоду (одна на хату, з перервами). */
	static void maybeStart(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		long now = sl.getGameTime();
		List<ServerPlayer> in = playersInside(sl, be);
		if (in.isEmpty())
			L.remove("InT");
		else if (!L.contains("InT"))
			L.putLong("InT", now);
		if (now < L.getLong("EvCd") || sl.getDifficulty() == Difficulty.PEACEFUL && false)
			return;
		int evs = L.getInt("Evs"), ch = character(be), pr = profile(be);
		boolean night = sl.isNight();
		long t = sl.getDayTime() % 24000;
		Vec3 c = center(be);
		// утеча разом із гостем: нечисть обступила хату
		if ((evs & EV_JOURNEY) != 0 && !in.isEmpty() && w != null && night) {
			int foes = sl.getEntitiesOfClass(Monster.class, new AABB(be.getBlockPos()).inflate(16), m -> m.isAlive() && m.getTarget() instanceof Player pl && in.contains(pl)).size();
			if (foes >= 3) {
				start(sl, be, "journey", in.get(0), "flee");
				return;
			}
		}
		// викрадення: гість засидівся вночі в хитрої чи небезпечної — хата встає й несе його кудись
		if ((evs & EV_JOURNEY) != 0 && night && in.size() == 1 && w != null && !w.isWitchForm() && (pr == CUNNING || pr == DANGEROUS || ch == SLY || ch == CURIOUS)
				&& now - L.getLong("InT") > 600 && now - L.getLong("AbdT") > 72000 && recognise(be, in.get(0)) < FRIEND && sl.random.nextInt(50) == 0) {
			L.putLong("AbdT", now);
			start(sl, be, "journey", in.get(0), "abduct");
			return;
		}
		// порятунок: пораненого гостя вночі обступила нечисть
		if ((evs & EV_RESCUE) != 0 && night && (pr != HERMIT && pr != DANGEROUS || ch == KIND || ch == OBEDIENT)) {
			for (ServerPlayer p : sl.players()) {
				if (p.isSpectator() || p.isCreative() || p.distanceToSqr(c) > 24 * 24 || inside(sl, be, p) || p.getHealth() > 8 || recognise(be, p) >= OFF_WITCH)
					continue;
				boolean hunted = !sl.getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(10), m -> m.getTarget() == p).isEmpty();
				if (hunted) {
					start(sl, be, "rescue", p, "");
					return;
				}
			}
		}
		Player np = sl.getNearestPlayer(c.x, c.y, c.z, 16, e -> !e.isSpectator());
		if ((evs & EV_BROOM) != 0 && !night && w != null && np != null && sl.random.nextInt(300) == 0) {
			start(sl, be, "broom", np instanceof ServerPlayer sp ? sp : null, "");
			return;
		}
		if ((evs & EV_BAKE) != 0 && t > 10500 && t < 12500 && w != null && !s.stoves.isEmpty() && np != null && sl.random.nextInt(80) == 0)
			start(sl, be, "bake", np instanceof ServerPlayer sp ? sp : null, "");
	}

	static void start(ServerLevel sl, HutHeartBlockEntity be, String id, @Nullable ServerPlayer who, String why) {
		CompoundTag ev = new CompoundTag();
		ev.putString("id", id);
		ev.putString("why", why);
		ev.putInt("t", 0);
		if (who != null)
			ev.putUUID("who", who.getUUID());
		be.life.put("Run", ev);
		be.life.putLong("EvCd", sl.getGameTime() + 6000);
		be.setChanged();
	}

	/** Крок пригоди (раз на 5 тіків). true — хата переїхала, тік серця треба припинити. */
	static boolean eventTick(ServerLevel sl, HutHeartBlockEntity be) {
		CompoundTag L = be.life;
		CompoundTag ev = L.getCompound("Run");
		int t = ev.getInt("t") + 5;
		ev.putInt("t", t);
		ServerPlayer who = ev.hasUUID("who") && sl.getPlayerByUUID(ev.getUUID("who")) instanceof ServerPlayer sp ? sp : null;
		Spots s = spots(sl, be);
		HutWitchEntity w = witch(sl, be);
		String id = ev.getString("id");
		int[] result = {0}; // 0 — триває, 1 — скінчилась, 2 — хата переїхала
		int max;
		switch (id) {
			case "journey" -> {
				max = 1200;
				result[0] = journey(sl, be, ev, t, s, w);
			}
			case "rescue" -> {
				max = 800;
				result[0] = rescue(sl, be, t, who, s, w) ? 1 : 0;
			}
			case "broom" -> {
				max = 6000;
				result[0] = broom(sl, be, ev, t, s, w) ? 1 : 0;
			}
			case "bake" -> {
				max = 600;
				result[0] = bake(sl, be, t, s, w) ? 1 : 0;
			}
			default -> {
				max = HutTales.max(id);
				result[0] = HutTales.step(sl, be, ev, t, s, w);
			}
		}
		if (result[0] == 2)
			return true;
		if (result[0] == 1 || t > max) { // кінець або аварійне завершення за часом
			if (!be.isRemoved()) {
				L.remove("Run");
				L.putLong("EvCd", sl.getGameTime() + 12000);
				be.setChanged();
			}
		}
		return false;
	}

	// ---- подорож із гостем усередині: стабільний інтер'єр + ілюзія ходи, наприкінці — безпечний переїзд одним махом
	static int journey(ServerLevel sl, HutHeartBlockEntity be, CompoundTag ev, int t, Spots s, @Nullable HutWitchEntity w) {
		List<ServerPlayer> in = playersInside(sl, be);
		String why = ev.getString("why");
		if (in.isEmpty()) { // гість вийшов, помер чи вийшов з гри — хата нікуди не йде
			ambient(sl, center(be), 24, "Хата, лишившись без гостя, невдоволено сіла на місце.");
			return 1;
		}
		if (t == 5) {
			doors(sl, s, false, null);
			shutters(sl, s, false);
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 2.0F, 0.35F);
			sound(sl, be.getBlockPos(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8F, 0.5F);
			String line = switch (why) {
				case "flee" -> "Тримайся за лаву — тікаємо від цієї наволочі!";
				case "stay" -> null;
				default -> "Хе-хе! А покатаймося, гостю! Двері — он там, як злякаєшся.";
			};
			if (w != null && line != null)
				voice(sl, w, 12, line);
			for (ServerPlayer p : in) {
				if ("stay".equals(why))
					p.sendSystemMessage(Component.literal("§7Крізь сон ти відчуваєш, як хата підводиться на ноги й кудись іде..."));
				p.sendSystemMessage(Component.literal("§8(Двері можна відчинити будь-коли — тоді хата зупиниться.)"));
			}
			return 0;
		}
		if (t > 15 && anyDoorOpen(sl, s)) { // гарантована втеча
			sound(sl, be.getBlockPos(), SoundEvents.ANVIL_LAND, 0.6F, 0.5F);
			for (ServerPlayer p : in)
				tell(p, "Двері розчахнулись — хата невдоволено присіла й нікуди не пішла.");
			if (w != null && "abduct".equals(why))
				voice(sl, w, 12, "Ет, злякався! Ну й сиди собі вдома.");
			return 1;
		}
		Vec3 back = Vec3.atLowerCornerOf(facing(be).getNormal()).scale(-1);
		if (t % 15 == 0)
			for (ServerPlayer p : in) { // важкі кроки, підлога гойдається
				sl.playSound(null, p.blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 0.9F, (t / 15) % 2 == 0 ? 0.5F : 0.6F);
				if (p.onGround()) {
					p.push((sl.random.nextDouble() - 0.5) * 0.12, 0.06, (sl.random.nextDouble() - 0.5) * 0.12);
					p.hurtMarked = true;
				}
			}
		if (t % 40 == 0) { // рипить дерево, дзеленчить посуд, з-під стелі сиплеться порох
			sound(sl, be.getBlockPos().above(2), SoundEvents.WOOD_STEP, 1.2F, 0.5F);
			if (sl.random.nextBoolean())
				sound(sl, be.getBlockPos().above(1), SoundEvents.DECORATED_POT_HIT, 0.7F, 1.4F);
			Vec3 c = center(be);
			sl.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + be.kind().sizeY() * 0.5, c.z, 20, 2, 0.3, 2, 0.01);
		}
		if (t % 10 == 0) // за вікнами пропливає ліс
			for (BlockPos sh : s.shutters)
				for (int i = 0; i < 2; i++)
					sl.sendParticles(ParticleTypes.CLOUD, sh.getX() + 0.5 + (sl.random.nextDouble() - 0.5), sh.getY() + 0.5, sh.getZ() + 0.5 + (sl.random.nextDouble() - 0.5), 0,
							back.x, 0.02, back.z, 0.35);
		if (t % 120 == 0 && w != null && sl.random.nextBoolean())
			voice(sl, w, 12, pick(sl.random, "Ой, гуп! Ну й вибоїна.", "Ще трошки, ще за ярок...", "Не бійся, вона ще жодного гостя не загубила. Майже."));
		if (t < 600)
			return 0;
		return arrive(sl, be, in, why, w) ? 2 : 1;
	}

	/** Прибуття: шукаємо місце, переносимо хату й усіх, хто в ній, одним тіком. Не знайшли — сідаємо на старому. */
	static boolean arrive(ServerLevel sl, HutHeartBlockEntity be, List<ServerPlayer> in, String why, @Nullable HutWitchEntity w) {
		BlockPos from = be.getBlockPos();
		BlockPos dest = destination(sl, be, in);
		if (dest == null) {
			sound(sl, from, SoundEvents.ANVIL_LAND, 0.8F, 0.5F);
			dust(sl, be, 60);
			for (ServerPlayer p : in)
				p.sendSystemMessage(Component.literal("§7Хата довго тупцювала лісом... і сіла там само, де й була. Видно, не знайшла кращого місця."));
			if ("stay".equals(why))
				morning(sl, in);
			return false;
		}
		AABB box = hutBox(be).inflate(0.5, 0.5, 0.5);
		List<Entity> riders = sl.getEntitiesOfClass(Entity.class, box, e -> e.isAlive() && !(e instanceof HutEntity) && !e.isPassenger() && !e.isVehicle());
		List<Vec3> offs = new ArrayList<>();
		for (Entity e : riders)
			offs.add(e.position().subtract(from.getX(), from.getY(), from.getZ()));
		be.life.remove("Run");
		be.life.putLong("EvCd", sl.getGameTime() + 24000);
		be.setChanged();
		if (!HutEntity.transplant(sl, from, dest))
			return false;
		for (int i = 0; i < riders.size(); i++) {
			Entity e = riders.get(i);
			Vec3 np = offs.get(i).add(dest.getX(), dest.getY(), dest.getZ());
			if (e instanceof ServerPlayer sp)
				sp.teleportTo(sl, np.x, np.y + 0.02, np.z, sp.getYRot(), sp.getXRot());
			else
				e.moveTo(np.x, np.y + 0.02, np.z, e.getYRot(), e.getXRot());
			e.setDeltaMovement(Vec3.ZERO);
			e.fallDistance = 0;
			if (e instanceof HutWitchEntity hw)
				hw.setHome(dest);
		}
		sl.playSound(null, dest, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.2F, 0.45F);
		sl.playSound(null, dest, SoundEvents.CHICKEN_AMBIENT, SoundSource.BLOCKS, 2.0F, 0.4F);
		for (ServerPlayer p : in)
			p.sendSystemMessage(Component.literal("§7Хата гупнула об землю й присіла. Двері рипнули — приїхали. Де це ти тепер?"));
		if (w != null && w.isAlive())
			voice(sl, w, 12, switch (why) {
				case "flee" -> "Ну от, утекли. Тут нас ніхто не знайде.";
				case "stay" -> "Доброго ранку! Ми тут трохи прогулялися, поки ти спав.";
				default -> "Ну що, сподобалось? Хе-хе! Двері відчинені — йди, куди хочеш.";
			});
		if ("stay".equals(why))
			morning(sl, in);
		return true;
	}

	/** Куди хата може сісти: 70–160 блоків, рівне сухе місце, не біля сіл і шляхів, без чужих будов і без інших гравців поблизу. */
	@Nullable
	static BlockPos destination(ServerLevel sl, HutHeartBlockEntity be, List<ServerPlayer> in) {
		BlockPos from = be.getBlockPos();
		for (ServerPlayer p : sl.players()) // хата не зникає на очах в інших гравців
			if (!in.contains(p) && !p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(from)) < 96 * 96)
				return null;
		HutKind k = be.kind();
		int r = Math.max(k.maxX(), k.maxZ()) + 1;
		for (int i = 0; i < 24; i++) {
			double a = sl.random.nextDouble() * Math.PI * 2, d = 70 + sl.random.nextDouble() * 90;
			int x = Mth.floor(from.getX() + Math.cos(a) * d), z = Mth.floor(from.getZ() + Math.sin(a) * d);
			sl.getChunk(x >> 4, z >> 4);
			int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos p = new BlockPos(x, y, z);
			if (!sl.getFluidState(p.below()).isEmpty() || !sl.getFluidState(p).isEmpty() || net.mcreator.mythologyolenchik.settlement.Roads.civilised(sl, p, 56))
				continue;
			boolean ok = true;
			for (int[] c : new int[][] {{-r, -r}, {r, -r}, {-r, r}, {r, r}}) {
				sl.getChunk(x + c[0] >> 4, z + c[1] >> 4);
				if (Math.abs(sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + c[0], z + c[1]) - y) > 1)
					ok = false;
			}
			if (!ok)
				continue;
			for (BlockPos b : BlockPos.betweenClosed(p.offset(-r, 0, -r), p.offset(r, k.sizeY(), r))) { // не на чужі скрині й будови
				BlockState st = sl.getBlockState(b);
				if (sl.getBlockEntity(b) != null || st.getDestroySpeed(sl, b) < 0 || st.is(net.minecraft.tags.BlockTags.PLANKS) && !st.is(net.minecraft.tags.BlockTags.LOGS)) {
					ok = false;
					break;
				}
			}
			for (ServerPlayer o : sl.players())
				if (!in.contains(o) && o.distanceToSqr(Vec3.atCenterOf(p)) < 96 * 96)
					ok = false;
			if (ok && sl.getEntitiesOfClass(HutEntity.class, new AABB(p).inflate(24)).isEmpty())
				return p;
		}
		return null;
	}

	/** Ночівля: якщо гравець на світі один — настає ранок, як після ліжка; відпочив — сили й здоров'я. */
	static void morning(ServerLevel sl, List<ServerPlayer> who) {
		if (sl.isNight() && sl.players().size() == 1)
			sl.setDayTime((sl.getDayTime() / 24000L + 1) * 24000L);
		for (ServerPlayer p : who) {
			p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 0));
			p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 10, 0));
		}
	}

	// ---- порятунок
	static boolean rescue(ServerLevel sl, HutHeartBlockEntity be, int t, @Nullable ServerPlayer who, Spots s, @Nullable HutWitchEntity w) {
		if (who == null || !who.isAlive())
			return true;
		if (t == 5) {
			doors(sl, s, true, null);
			mem(be, who.getUUID()).putLong("inv", sl.getGameTime());
			if (w != null)
				voice(sl, w, 32, "Сюди, дитино! Швидше до хати!");
			else
				tell(who, "Двері хатинки самі розчахнулись — наче кличуть.");
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 2.0F, 0.6F);
		}
		if (t % 20 == 0)
			for (Monster m : sl.getEntitiesOfClass(Monster.class, who.getBoundingBox().inflate(10), m -> m.getTarget() == who && m.distanceToSqr(center(be)) < 14 * 14)) {
				Vec3 dir = m.position().subtract(center(be)).multiply(1, 0, 1);
				dir = dir.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : dir.normalize();
				m.knockback(1.5, -dir.x, -dir.z);
				m.hurt(sl.damageSources().magic(), 4);
				legsShift(sl, be);
				break;
			}
		if (inside(sl, be, who) && t > 10) {
			doors(sl, s, false, null);
			who.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 240, 0));
			CompoundTag m = mem(be, who.getUUID());
			add(m, "wt", 1);
			add(m, "ht", 2);
			if (w != null)
				voice(sl, w, 12, "Отак. Тут тебе ніяка погань не дістане. Сідай біля печі, грійся.");
			tell(who, "Хата зачинила двері перед самим носом у нечисті.");
			return true;
		}
		return false;
	}

	// ---- мітла втекла
	static boolean broom(ServerLevel sl, HutHeartBlockEntity be, CompoundTag ev, int t, Spots s, @Nullable HutWitchEntity w) {
		if (t == 5) {
			BlockPos door = s.doors.isEmpty() ? be.getBlockPos().above() : s.doors.get(0).above();
			Vec3 out = Vec3.atLowerCornerOf(facing(be).getNormal()).yRot((sl.random.nextFloat() - 0.5F) * 1.6F);
			doors(sl, s, true, null);
			be.life.putLong("DoorBackT", sl.getGameTime() + 40);
			ItemEntity it = new ItemEntity(sl, door.getX() + 0.5, door.getY() + 0.5, door.getZ() + 0.5, new ItemStack(HomeContent.broom), out.x * 0.9, 0.55, out.z * 0.9);
			it.setGlowingTag(true);
			it.setUnlimitedLifetime();
			sl.addFreshEntity(it);
			sl.playSound(null, door, SoundEvents.PHANTOM_FLAP, SoundSource.BLOCKS, 1.0F, 1.4F);
			if (w != null)
				voice(sl, w, 24, "Ой лишенько! Мітла втекла! Хто впіймає й принесе — не пошкодую!");
		}
		return ev.getBoolean("done");
	}

	// ---- пиріжки з печі
	static boolean bake(ServerLevel sl, HutHeartBlockEntity be, int t, Spots s, @Nullable HutWitchEntity w) {
		if (w == null)
			return true;
		BlockPos st = any(s.stoves, sl.random);
		if (st != null && t % 20 == 0) {
			work(sl, w, st, 1);
			chimney(sl, s, ParticleTypes.CAMPFIRE_COSY_SMOKE, 4);
		}
		if (t == 20)
			voice(sl, w, 16, "Ану, хатко, грій піч — будуть пиріжки!");
		if (t < 400)
			return false;
		int given = 0;
		for (ServerPlayer p : sl.players()) {
			if (p.isSpectator() || p.distanceToSqr(w) > 10 * 10)
				continue;
			CompoundTag m = mem(be, p.getUUID());
			int r = rec(m);
			if (r < PEACEFUL || r >= OFF_WITCH || m.getLong("pie") == day(sl) + 1)
				continue;
			m.putLong("pie", day(sl) + 1);
			ItemStack pie = switch (sl.random.nextInt(3)) {
				case 0 -> new ItemStack(Items.PUMPKIN_PIE, 2);
				case 1 -> new ItemStack(DecorBlocks.VARENYKY, 2);
				default -> new ItemStack(Items.BREAD, 3);
			};
			give(p, pie);
			add(m, "wt", 1);
			given++;
		}
		voice(sl, w, 16, given > 0 ? "Ось, гарячі, з печі — частуйтеся, поки не захололи!" : "Пиріжки є, а їсти нікому. Ну, хата з'їсть.");
		return true;
	}

	static void give(Player p, ItemStack st) {
		if (!p.getInventory().add(st))
			p.drop(st, false);
	}

	// ------------------------------------------------------------------ розмова з господинею
	static boolean isGift(ItemStack st) {
		return !st.isEmpty() && (st.isEdible() || st.is(Items.HONEY_BOTTLE) || st.is(Items.CAKE) || st.is(DecorBlocks.MEDOVUKHA));
	}

	static int findGift(Player p) {
		if (isGift(p.getMainHandItem()))
			return p.getInventory().selected;
		for (int i = 0; i < p.getInventory().items.size(); i++)
			if (isGift(p.getInventory().items.get(i)))
				return i;
		return -1;
	}

	static int count(Player p, Item item) {
		return p.getInventory().countItem(item);
	}

	static void take(Player p, Item item, int n) {
		for (int i = 0; i < p.getInventory().items.size() && n > 0; i++) {
			ItemStack st = p.getInventory().items.get(i);
			if (st.is(item)) {
				int k = Math.min(n, st.getCount());
				st.shrink(k);
				n -= k;
			}
		}
	}

	static boolean hasHarm(Player p) {
		for (MobEffectInstance e : p.getActiveEffects())
			if (e.getEffect().getCategory() == MobEffectCategory.HARMFUL)
				return true;
		return false;
	}

	/** Звичайна бабуся з хатинки: розмова замість одразу торгівлі. false — розмова неможлива (тоді — торгівля). */
	public static boolean talk(ServerPlayer sp, HutWitchEntity w) {
		BlockPos home = w.home();
		ServerLevel sl = sp.serverLevel();
		if (home == null || !(sl.getBlockEntity(home) instanceof HutHeartBlockEntity be))
			return false;
		if (HutTales.witchTalk(sp, w))
			return true;
		generate(sl, be);
		CompoundTag m = mem(be, sp.getUUID());
		int r = rec(m), pr = profile(be), ch = character(be);
		long now = sl.getGameTime();
		String name = w.getName().getString();
		// ревнощі хати: гість аж надто часто воркує з господинею
		CompoundTag L = be.life;
		int tc = now - L.getLong("TalkT0") < 6000 ? L.getInt("TalkN") + 1 : 1;
		if (tc == 1)
			L.putLong("TalkT0", now);
		L.putInt("TalkN", tc);
		if (tc == 4 && (ch == CAPRICIOUS || ch == CURIOUS || ch == KIND)) {
			Spots s = spots(sl, be);
			shutters(sl, s, false);
			shutters(sl, s, true);
			tell(sp, "Хата ревниво рипнула віконницями: забагато уваги гостеві.");
		}
		if (r == OFF_WITCH) {
			ForestStory.show(sp, w, name, "Ти ще смієш мені на очі показуватись? Після того, що зробив?", List.of(new Opt("Пробачте мені, бабусю...", () -> apologize(sp, w, be)),
					ForestStory.bye("Піду я")));
			return true;
		}
		String text = greeting(sl, be, m, r, pr);
		if (m.getInt("debt") > 0 && day(sl) - m.getLong("dd") > 3)
			text += "|А борг коли віддаси? Я ж не забула.";
		ForestStory.show(sp, w, name, text, opts(sp, w, be));
		return true;
	}

	static String greeting(ServerLevel sl, HutHeartBlockEntity be, CompoundTag m, int r, int pr) {
		int g = r >= FRIEND ? 2 : r >= KNOWN ? 1 : 0;
		String[][] lines = {
				{"Ой, гостю! Заходь, сідай, не стій у дверях. Голодний, мабуть?", "А, це ти! Сідай, сідай, я саме кашу зварила.", "Голубчику мій! Я вже й виглядала тебе. Хата аж віконницями заплескала."},
				{"Ну? Чого тобі? Ходять тут, топчуть мені поріг...", "Знову ти. Ну, кажи вже, чого прийшов.", "А... ти. Ну, сідай. Тільки не рипи лавою, хата того не любить."},
				{"Хе-хе, гість у хату — бабі радість. Чим же тобі, соколику, помогти?", "А я знала, що ти знову прийдеш. Я все наперед знаю... майже все.",
						"Мій найлюбіший гість! Ну що, поторгуємось чесно? Ну, майже чесно."},
				{"Заходь, заходь... Не бійся. Чого ж ти так дивишся? Я ж лише стара бабця.", "Ти знову тут. Сміливий. Або дурний. Побачимо.", "Тебе я не чіпатиму. Поки що. Хе."},
				{"Заходь, дитино. Щось болить? У мене на все трава є.", "Як здоров'я? Покажи-но очі... Ну, жити будеш.", "Сідай, сонечко. Я тобі вже й чебрецю насушила."},
				{"Я гостей не кликала. Кажи, чого треба, і йди собі.", "Ти вже був тут. Ну... кажи.", "Ти — інша річ. Тобі можна. Сідай."}};
		String s = lines[Mth.clamp(pr, 0, 5)][g];
		if (r == OFF_HUT)
			s += "|Хата моя на тебе зла, чуєш, як рипить? Та й я не дуже рада.";
		if (sl.isNight())
			s += "|Ніч надворі, а ти по лісі блукаєш...";
		return s;
	}

	static List<Opt> opts(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		long t = sl.getDayTime() % 24000;
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Поторгувати", () -> {
			if (m.getInt("debt") > 0 && day(sl) - m.getLong("dd") > 7)
				ForestStory.show(sp, w, w.getName().getString(), "Спершу борг віддай, а тоді й торгуйся.", List.of(ForestStory.bye("Гаразд")));
			else
				w.openTradeFor(sp);
		}));
		if (findGift(sp) >= 0)
			o.add(new Opt("Пригостити бабусю", () -> treat(sp, w, be)));
		if (t > 11500 || t < 500)
			o.add(new Opt("Можна у вас переночувати?", () -> stay(sp, w, be)));
		o.add(new Opt("Поворожіть мені", () -> fortune(sp, w, be)));
		if (hasHarm(sp))
			o.add(new Opt("Зніміть з мене лихе", () -> cure(sp, w, be)));
		HutTales.opts(sp, w, be, o);
		o.add(new Opt("Ще дещо...", () -> ForestStory.show(sp, w, w.getName().getString(), "Ну, питай.", more(sp, w, be))));
		o.add(ForestStory.bye("Бувайте здорові"));
		return o;
	}

	static List<Opt> more(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		int pr = profile(be);
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Розкажіть про нечисть", () -> lore(sp, w, be)));
		if (m.getInt("debt") > 0)
			o.add(new Opt("Віддати борг (" + m.getInt("debt") + " смарагд.)", () -> pay(sp, w, be)));
		else
			o.add(new Opt("Позичте зілля в борг", () -> deal(sp, w, be)));
		CompoundTag run = be.life.getCompound("Run");
		if ("broom".equals(run.getString("id")) && count(sp, HomeContent.broom) > 0)
			o.add(new Opt("Ось ваша мітла!", () -> returnBroom(sp, w, be)));
		if ((m.getInt("wt") >= 6 || (m.getInt("f") & F_TRUE) != 0) && (m.getInt("f") & F_CONF) == 0)
			o.add(new Opt("Хто ви насправді?", () -> confess(sp, w, be)));
		if ((pr == HOSPITABLE || pr == CUNNING || pr == HEALER) && m.getInt("wt") >= 3)
			o.add(new Opt("Покажіть якесь диво", () -> magic(sp, w, be)));
		o.add(new Opt("Поговорити з хатою", () -> hutTalk(sp, w, be)));
		o.add(new Opt("Повернімось до розмови", () -> ForestStory.show(sp, w, w.getName().getString(), "Ну, кажи.", opts(sp, w, be))));
		return o;
	}

	static void back(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, String text) {
		ForestStory.show(sp, w, w.getName().getString(), text, List.of(new Opt("Ще дещо...", () -> ForestStory.show(sp, w, w.getName().getString(), "Ну, кажи.", opts(sp, w, be))),
				ForestStory.bye("Дякую")));
	}

	static void apologize(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		CompoundTag m = mem(be, sp.getUUID());
		int slot = findGift(sp);
		if (slot < 0) {
			ForestStory.show(sp, w, w.getName().getString(), "Слова — то вода. Принеси чогось смачного, тоді й поговоримо.", List.of(ForestStory.bye("Принесу")));
			return;
		}
		sp.getInventory().items.get(slot).shrink(1);
		add(m, "hos", -2);
		add(m, "wt", 1);
		if (m.getInt("hos") <= 0) {
			m.putInt("f", m.getInt("f") & ~F_OFF_WITCH);
			ForestStory.show(sp, w, w.getName().getString(), "Ну гаразд... Цього разу пробачаю. Але хата тебе ще пам'ятатиме, так і знай.", List.of(ForestStory.bye("Дякую")));
		} else
			ForestStory.show(sp, w, w.getName().getString(), "Гм. Смачно. Але образа ще не минула. Приходь іншим разом.", List.of(ForestStory.bye("Прийду")));
	}

	static void treat(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		int slot = findGift(sp);
		if (slot < 0) {
			back(sp, w, be, "Та в тебе ж нічого й нема, голубе.");
			return;
		}
		if (m.getLong("trD") == day(sl) + 1) {
			back(sp, w, be, "Та годі вже, нагодував! Бабі ж не можна стільки — хата не підніме.");
			return;
		}
		ItemStack st = sp.getInventory().items.get(slot);
		String what = st.getHoverName().getString();
		st.shrink(1);
		m.putLong("trD", day(sl) + 1);
		add(m, "wt", 2);
		add(m, "ht", 1);
		add(m, "hos", -1);
		sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.2F, 1.3F);
		tell(sp, "Хата задоволено кудкудакнула.");
		w.playSound(SoundEvents.GENERIC_EAT, 1.0F, 1.0F);
		back(sp, w, be, switch (profile(be)) {
			case HOSPITABLE -> "Ой, " + what.toLowerCase() + "! Дякую, дитино. А сідай, і ти поїж зі мною.";
			case GRUMPY -> "Гм. " + what + ". Ну... не найгірше. Дякую, чи що.";
			case CUNNING -> "Хе-хе, задобрюєш бабу? Ну, задобрюй, задобрюй — я памʼятаю добро.";
			case DANGEROUS -> "Смачно. Добре, що ти приніс це. Інакше довелося б з'їсти щось інше. Хе.";
			case HEALER -> "Дякую, сонечко. А тобі — чебрецю до чаю, на здоров'я.";
			default -> "...Дякую. Давно мені ніхто нічого не приносив.";
		});
	}

	static void stay(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		int r = rec(m), pr = profile(be), ch = character(be);
		if (r >= OFF_WITCH || pr == HERMIT && r < KNOWN || pr == GRUMPY && r < PEACEFUL) {
			back(sp, w, be, pr == HERMIT ? "Ночувати? У мене? Ні, гостю. Іди своєю дорогою." : "Ще чого! У мене тут не заїжджий двір.");
			return;
		}
		flag(m, F_STAYED);
		add(m, "wt", 1);
		boolean walk = (be.life.getInt("Evs") & EV_JOURNEY) != 0 && be.kind() != HutKind.BOSS && (ch == CURIOUS || ch == SLY || ch == CAPRICIOUS)
				&& sl.random.nextInt(5) < 2 && !busy(be) && inside(sl, be, sp);
		ForestStory.show(sp, w, w.getName().getString(), switch (pr) {
			case HOSPITABLE -> "Та звісно! Лягай на лаві біля печі, я тобі кожуха дам. На добраніч, дитино.";
			case DANGEROUS -> "Ночуй... Тільки вночі з печі не злазь, що б не почув. Хе.";
			case CUNNING -> "Ночуй, ночуй. А вранці побачимо, де прокинешся. Хе-хе.";
			case HEALER -> "Лягай. Я тобі під голову м'яти покладу — спатимеш, як немовля.";
			default -> "Ну... лягай уже. Тільки не хропи, бо хата хропе за двох.";
		} + "|@(Ти лягаєш на теплу лаву. Тріщить піч, пахне травами, десь під підлогою сонно квокче хата...)", List.of(new Opt("Заснути", () -> {
			if (walk) {
				start(sl, be, "journey", sp, "stay");
				sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
			} else {
				morning(sl, List.of(sp));
				sp.sendSystemMessage(Component.literal("§7Ти прокидаєшся відпочилим. Пахне млинцями."));
			}
		})));
	}

	static final String[] FORTUNES = {"Бачу дорогу. Довгу. І наприкінці — когось, хто чекає з хлібом.", "Не ходи завтра до води — або ходи, але не сам.",
			"Знайдеш те, чого не шукав. Загубиш те, чого не цінував.", "Віск ліг хрестиком і колом. Ой, буде тобі пригода, дитино.",
			"Бачу три сороки. Одна — до гостей, друга — до сварки, третя... третя просто сорока.", "Хтось про тебе думає. Добре чи погано — не скажу, бо й сама не знаю.",
			"Сни тобі будуть дивні. Не бійся: то ліс із тобою говорить.", "Гроші прийдуть і підуть. А от борги — ті вірні, ті лишаються.",
			"Карти кажуть — не довіряй тому, хто надто солодко говорить. Окрім мене, звісно.", "Бачу щастя. Маленьке, кругленьке... А, ні, то крапля воску. Але щастя теж буде."};

	static void fortune(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		if (m.getLong("foD") == day(sl) + 1) {
			back(sp, w, be, "Двічі на день не ворожать — доля сердиться.");
			return;
		}
		boolean free = rec(m) == FRIEND || profile(be) == HOSPITABLE && rec(m) >= KNOWN;
		if (!free && count(sp, Items.EMERALD) < 1) {
			back(sp, w, be, "Ворожба — не каша, задарма не роздається. Один смарагд, голубе.");
			return;
		}
		if (!free)
			take(sp, Items.EMERALD, 1);
		m.putLong("foD", day(sl) + 1);
		sp.addEffect(new MobEffectInstance(MobEffects.LUCK, 6000, 0));
		sl.sendParticles(ParticleTypes.ENCHANT, w.getX(), w.getY() + 1.5, w.getZ(), 30, 0.4, 0.4, 0.4, 0.5);
		back(sp, w, be, "@(Бабуся капає віск у воду й довго вдивляється.)|" + FORTUNES[sl.random.nextInt(FORTUNES.length)]);
	}

	static void cure(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		CompoundTag m = mem(be, sp.getUUID());
		int pr = profile(be), r = rec(m);
		int price = pr == HEALER ? r >= PEACEFUL ? 0 : 1 : r == FRIEND ? 1 : 2;
		if (count(sp, Items.EMERALD) < price) {
			if (m.getInt("debt") == 0)
				ForestStory.show(sp, w, w.getName().getString(), "Зняти можна. Та за це платять — " + price + " смарагд. Нема? Ну, запишу в борг. Віддаси — не забудеш?",
						List.of(new Opt("Запишіть у борг", () -> {
							m.putInt("debt", price + 1);
							m.putLong("dd", day(sp.serverLevel()));
							doCure(sp, w, be);
						}), ForestStory.bye("Ні, не треба")));
			else
				back(sp, w, be, "Ти й так мені винен. Спершу борг, тоді лікування.");
			return;
		}
		take(sp, Items.EMERALD, price);
		doCure(sp, w, be);
	}

	static void doCure(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		List<MobEffectInstance> bad = new ArrayList<>();
		for (MobEffectInstance e : sp.getActiveEffects())
			if (e.getEffect().getCategory() == MobEffectCategory.HARMFUL)
				bad.add(e);
		for (MobEffectInstance e : bad)
			sp.removeEffect(e.getEffect());
		sp.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, sp.getX(), sp.getY() + 1, sp.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
		add(mem(be, sp.getUUID()), "wt", 1);
		back(sp, w, be, "@(Бабуся шепоче над тобою, бризкає водою з чашки й тричі дмухає в лице.)|Ну от. Іди, і більше не підбирай, що на дорозі лежить.");
	}

	static void deal(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		CompoundTag m = mem(be, sp.getUUID());
		if (rec(m) < PEACEFUL) {
			back(sp, w, be, "В борг? Тобі? Я тебе вперше бачу.");
			return;
		}
		ForestStory.show(sp, w, w.getName().getString(), "Можу дати цілюще зілля, а ти мені потім чотири смарагди принесеш. Тільки гляди: я борги пам'ятаю краще, ніж імена.",
				List.of(new Opt("Згода", () -> {
					m.putInt("debt", 4);
					m.putLong("dd", day(sp.serverLevel()));
					give(sp, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING));
					back(sp, w, be, "Бери. І не забудь, чуєш?");
				}), ForestStory.bye("Ні, не треба")));
	}

	static void pay(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		CompoundTag m = mem(be, sp.getUUID());
		int debt = m.getInt("debt");
		if (count(sp, Items.EMERALD) < debt) {
			back(sp, w, be, "Та в тебе ж і нема стільки. Не морочи бабі голову.");
			return;
		}
		take(sp, Items.EMERALD, debt);
		m.putInt("debt", 0);
		add(m, "wt", 1);
		add(m, "ht", 1);
		back(sp, w, be, "Отак. Чесний гість — то рідкість. Хата тобі тепер і двері відчинить ласкавіше.");
	}

	static final String[] LORE = {"Домовикові лиш на ніч молока чи хліба лиш — і в хаті буде лад. Образиш — побачиш, як посуд літає.",
			"Лісовик не любить, коли галасують і рубають без потреби. Зустрінеш — шануй, і він тебе з лісу виведе.",
			"Опівночі старий млин оживає — там нечисть гуляє. Хочеш — заходь, та до перших півнів тікай.",
			"Хатку-сестрицю вмовити можна. Скажи: «Хатко, хатко, стань до лісу задом, а до мене передом» — і вона повернеться.",
			"Є в болоті хата на довжелезних ногах. Туди не ходи, як не готовий до бійки. Там Баба-Яга — найстарша з нас.",
			"Курячі ноги в хат — то не для краси. Хата нюхає землю ногами й чує, хто йде.", "Хата, що спить, — найлагідніша. Тільки не біжи до неї, бо підскочить спросоння.",
			"Як хата зачинила двері — не ломись. Постукай. Хата любить, щоб із нею чемно.", "Мітли, ополоники, свічки — все в хаті живе. Не дивуйся, як щось само поворухнеться."};

	static void lore(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		RandomSource r = sp.serverLevel().random;
		int a = r.nextInt(LORE.length), b = (a + 1 + r.nextInt(LORE.length - 1)) % LORE.length;
		back(sp, w, be, LORE[a] + "|" + LORE[b]);
	}

	static void returnBroom(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		CompoundTag run = be.life.getCompound("Run");
		if (!"broom".equals(run.getString("id")) || count(sp, HomeContent.broom) <= 0) {
			back(sp, w, be, "Та ні, то не моя.");
			return;
		}
		take(sp, HomeContent.broom, 1);
		run.putBoolean("done", true);
		CompoundTag m = mem(be, sp.getUUID());
		add(m, "wt", 3);
		give(sp, new ItemStack(HomeContent.herbBundle, 2));
		give(sp, new ItemStack(Items.PUMPKIN_PIE, 2));
		back(sp, w, be, "Ой, спасибі! Знайшлася, вітрогонка! Тримай за труди — трав пучечок і пиріжки.");
	}

	static void confess(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		CompoundTag m = mem(be, sp.getUUID());
		flag(m, F_CONF | F_TRUE);
		w.flashTrueForm(70);
		w.laugh();
		back(sp, w, be, switch (profile(be)) {
			case HOSPITABLE -> "Хе... Ну, раз ти вже свій, то скажу. Відьма я, дитино. Але добра — пироги печу, а не дітей.";
			case GRUMPY -> "А сам не бачиш? Відьма. Стара, сердита й з хатою на курячих ногах. Задоволений?";
			case CUNNING -> "Хто я? Та всяка! Сьогодні — бабця, завтра — сорока, позавтра — твоя тінь. Хе-хе-хе!";
			case DANGEROUS -> "Ти справді хочеш знати? ...Подивись уважно. Отак. Тепер знаєш. І живи з цим.";
			case HEALER -> "Знахарка я. Трави знаю, слова знаю. А люди кажуть «відьма». Хай кажуть.";
			default -> "Я та, від кого всі тікали. Тому й живу в лісі з хатою. Хата мене не боїться.";
		});
	}

	static void magic(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		Spots s = spots(sl, be);
		candles(sl, s, true);
		BlockPos f = any(s.floor, sl.random);
		if (f != null)
			floating(sl, Vec3.atBottomCenterOf(f).add(0, 0.8, 0), new ItemStack(HomeContent.broom), new Vec3(0.08, 0.02, 0.05), 80);
		w.flashTrueForm(30);
		sl.sendParticles(ParticleTypes.WITCH, w.getX(), w.getY() + 1.2, w.getZ(), 40, 0.6, 0.6, 0.6, 0.1);
		sl.playSound(null, w.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 0.8F, 1.3F);
		flag(mem(be, sp.getUUID()), F_TRUE);
		back(sp, w, be, "Хе-хе! Бачив? А ти думав, що бабуся лише пироги пече.");
	}

	static void hutTalk(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		int ch = character(be), ht = m.getInt("ht");
		add(m, "ht", 1);
		String reply;
		switch (ch) {
			case CAPRICIOUS -> {
				sound(sl, be.getBlockPos(), SoundEvents.WOODEN_DOOR_CLOSE, 1.0F, 0.6F);
				reply = "@(Хата вередливо грюкнула віконцем.)|Не зважай. Вона сьогодні не в дусі. Завтра буде ласкавіша.";
			}
			case CURIOUS -> {
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.0F, 1.4F);
				reply = "@(Хата нахилилась, наче прислухається, і тихенько квокнула.)|Ой, цікавська! Усе їй треба знати.";
			}
			case TIMID -> {
				sound(sl, be.getBlockPos(), SoundEvents.WOOD_STEP, 0.6F, 0.7F);
				reply = "@(Хата ледь чутно зарипіла й підібгала ноги.)|Полохлива вона в мене. Говори тихіше.";
			}
			case BRAWLER -> {
				legsShift(sl, be);
				reply = "@(Хата тупнула ногою так, що аж посуд підскочив.)|Хе, задирака! Не бійся, своїх вона не б'є... здебільшого.";
			}
			case SLY -> {
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 0.8F, 0.9F);
				reply = "@(Хата хитро рипнула дверима: туди-сюди.)|Ти з нею обережно — вона хитріша за мене.";
			}
			case KIND -> {
				sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.2F, 1.2F);
				reply = ht >= 4 ? "@(Підлога під тобою стала теплою, наче піч.)|Ти їй до вподоби. Бачиш — гріє." : "@(Хата задоволено квокче.)|Добра вона в мене. Завжди така була.";
			}
			default -> {
				sound(sl, be.getBlockPos(), SoundEvents.WOOD_STEP, 1.0F, 0.6F);
				reply = "@(Хата слухняно присіла й рипнула.)|Слухняна вона. Скажу — сяде, скажу — побіжить.";
			}
		}
		back(sp, w, be, "Хатко, а привітайся з гостем!|" + reply);
	}
}
