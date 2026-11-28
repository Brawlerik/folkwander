package net.mcreator.mythologyolenchik.settlement;

import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Корчмар за шинквасом, коли нікого не обслуговує. Хвилинний цикл, однаковий на сервері (що в руці, пляшки на
 * шинквасі, звуки) і в моделі (рухи рук): наливає з бочки — повна пляшка в руці; ставить її на шинквас (вона там і
 * стоїть); протирає шинквас; бере одну пляшку, роздивляється й переставляє; ховає пляшку за спину, зиркаючи довкола;
 * присідає під шинквас і бере нові порожні; і або натирає порожню, або — зрідка — сам пригублює.
 */
public final class BarWork {
	private BarWork() {
	}

	public static final int CYCLE = 1200;
	public static final int FILL = 0, PLACE = 1, WIPE = 2, SWAP = 3, HIDE = 4, TAKE = 5, DRINK = 6, POLISH = 7;
	private static final int[] START = {0, 180, 260, 520, 640, 760, 880, CYCLE};
	private static final String TAG = "olenchik_bar";

	/** Фаза циклу для цього корчмаря (age — тіки від початку роботи). */
	public static int phase(int id, float age) {
		int u = (int) (age % CYCLE);
		for (int i = 6; i >= 0; i--)
			if (u >= START[i])
				return i == 6 ? drinks(id, (int) (age / CYCLE)) ? DRINK : POLISH : i;
		return FILL;
	}

	/** Скільки тіків від початку цієї фази. */
	public static float local(float age) {
		float u = age % CYCLE;
		for (int i = 6; i >= 0; i--)
			if (u >= START[i])
				return u - START[i];
		return u;
	}

	/** Довжина фази в тіках. */
	public static float length(int phase) {
		int i = Math.min(phase, 6);
		return START[i + 1] - START[i];
	}

	/** Чи цього разу корчмар сам пригубить (раз на три цикли, у кожного свій). */
	static boolean drinks(int id, int n) {
		return Math.floorMod(id * 7 + n, 3) == 0;
	}

	/** Щотіку, поки корчмар на своєму місці й нікого не обслуговує. */
	static void tick(SettlerEntity e, ServerLevel l, int age) {
		if (e.profession() != Profession.INNKEEPER || Profession.INNKEEPER.tool(e.culture()) != Items.GLASS_BOTTLE)
			return;
		int u = age % CYCLE;
		int ph = phase(e.getId(), age);
		BlockPos counter = counter(l, e);
		if (counter == null)
			return;
		if (ph != FILL && ph != TAKE)
			e.getLookControl().setLookAt(counter.getX() + 0.5, counter.getY() + 1.0, counter.getZ() + 0.5, 30F, 30F);
		switch (u) {
			case 0 -> hand(e, Items.GLASS_BOTTLE);
			case 70 -> e.playSound(SoundEvents.BARREL_OPEN, 0.35F, 1.3F);
			case 100 -> e.playSound(SoundEvents.BOTTLE_FILL, 0.5F, 0.9F);
			case 160 -> {
				hand(e, Items.HONEY_BOTTLE);
				e.playSound(SoundEvents.BARREL_CLOSE, 0.35F, 1.3F);
			}
			case 240 -> {
				put(l, counter, slot(l, counter));
				hand(e, Items.AIR);
			}
			case 560 -> {
				// узяти одну пляшку — роздивитися проти світла
				Display.ItemDisplay d = nearest(l, counter);
				if (d != null) {
					d.discard();
					hand(e, Items.HONEY_BOTTLE);
					e.playSound(SoundEvents.GLASS_HIT, 0.25F, 1.6F);
				}
			}
			case 620 -> {
				if (e.getMainHandItem().is(Items.HONEY_BOTTLE)) {
					put(l, counter, slot(l, counter));
					hand(e, Items.AIR);
				}
			}
			case 650 -> {
				// одну — за спину; як хтось дивиться, ще й відмагається
				Display.ItemDisplay d = nearest(l, counter);
				if (d != null)
					d.discard();
				hand(e, Items.HONEY_BOTTLE);
				if (l.getNearestPlayer(e, 6) != null && e.getRandom().nextInt(3) == 0)
					e.say(new String[] {"Що? Нема в мене нічого...", "Оця — не продається, це для своїх.", "А ви нічого не бачили."}[e.getRandom().nextInt(3)]);
			}
			case 770 -> hand(e, Items.AIR);
			case 840 -> {
				hand(e, Items.GLASS_BOTTLE);
				e.playSound(SoundEvents.ARMOR_EQUIP_GENERIC, 0.3F, 1.5F);
			}
			case 880 -> hand(e, ph == DRINK ? Items.HONEY_BOTTLE : Items.GLASS_BOTTLE);
			case 940, 975, 1010 -> {
				if (ph == DRINK)
					e.playSound(SoundEvents.GENERIC_DRINK, 0.45F, 1F);
			}
			case 1060 -> {
				if (ph == DRINK && e.getRandom().nextInt(2) == 0)
					e.say(new String[] {"Кхм... добра. Перевірив.", "Ух! Оце горілочка!", "Тільки щоб жінка не бачила..."}[e.getRandom().nextInt(3)]);
			}
			case 1100 -> {
				if (ph == DRINK)
					hand(e, Items.GLASS_BOTTLE);
			}
			default -> {
			}
		}
	}

	private static void hand(SettlerEntity e, Item it) {
		e.setItemSlot(EquipmentSlot.MAINHAND, it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it));
	}

	@Nullable
	private static BlockPos counter(ServerLevel level, SettlerEntity keeper) {
		SettlementData.Settlement village = SettlementData.get(level).byId(keeper.settlementId());
		if (village == null)
			return null;
		SettlementData.Building tavern = village.building(village.find(BuildingType.TAVERN));
		if (tavern == null)
			return null;
		for (int z : new int[] {4, 1}) {
			BlockPos top = tavern.local(tavern.hx() + 8, 2, tavern.hz() + z);
			if (top.closerToCenterThan(keeper.position(), 3) && isServingSurface(level, top))
				return top;
		}
		return null;
	}

	static boolean isServingSurface(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		boolean serving = state.is(DecorBlocks.STIL)
				|| state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.TOP;
		return serving && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
	}

	static void removeUnsupported(ServerLevel level, AABB area) {
		for (Display.ItemDisplay bottle : level.getEntitiesOfClass(Display.ItemDisplay.class, area, d -> d.getTags().contains(TAG))) {
			CompoundTag metadata = bottle.getPersistentData();
			BlockPos rest = metadata.contains("BarSupport") ? BlockPos.of(metadata.getLong("BarSupport"))
					: BlockPos.containing(bottle.getX(), bottle.getY() - .01, bottle.getZ());
			if (level.isLoaded(rest) && !isServingSurface(level, rest))
				bottle.discard();
		}
	}

	/** Де на шинкваші поставити: одне з трьох місць уздовж, вільне; усі зайняті — найстарішу «продали». */
	private static double[] slot(ServerLevel l, BlockPos counter) {
		List<Display.ItemDisplay> ds = around(l, counter);
		double[][] slots = {{0.5, 0.5}, {0.22, 0.3}, {0.78, 0.7}, {0.25, 0.75}, {0.75, 0.25}};
		for (double[] s : slots) {
			double x = counter.getX() + s[0], z = counter.getZ() + s[1];
			boolean busy = false;
			for (Display.ItemDisplay d : ds)
				if (d.distanceToSqr(x, d.getY(), z) < 0.04)
					busy = true;
			if (!busy) {
				if (ds.size() >= 3)
					ds.stream().min(Comparator.comparingInt(Display.ItemDisplay::getId)).ifPresent(Display.ItemDisplay::discard);
				return s;
			}
		}
		ds.stream().min(Comparator.comparingInt(Display.ItemDisplay::getId)).ifPresent(Display.ItemDisplay::discard);
		return slots[0];
	}

	private static List<Display.ItemDisplay> around(ServerLevel l, @Nullable BlockPos counter) {
		if (counter == null)
			return List.of();
		return l.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(counter).inflate(0.2, 0.6, 0.2), d -> d.getTags().contains(TAG));
	}

	@Nullable
	private static Display.ItemDisplay nearest(ServerLevel l, @Nullable BlockPos counter) {
		List<Display.ItemDisplay> ds = around(l, counter);
		return ds.isEmpty() ? null : ds.get(ds.size() - 1);
	}

	/** Поставити пляшку на шинквас — справжню річ, яку видно (стоїть, поки її не візьмуть). */
	private static void put(ServerLevel l, BlockPos counter, double[] s) {
		double top = l.getBlockState(counter).getCollisionShape(l, counter).max(Direction.Axis.Y);
		CompoundTag t = new CompoundTag();
		t.putString("id", "minecraft:item_display");
		CompoundTag metadata = new CompoundTag();
		metadata.putLong("BarSupport", counter.asLong());
		t.put("ForgeData", metadata);
		CompoundTag item = new CompoundTag();
		item.putString("id", "minecraft:honey_bottle");
		item.putByte("Count", (byte) 1);
		t.put("item", item);
		t.putString("billboard", "vertical");
		t.putString("item_display", "ground");
		CompoundTag tr = new CompoundTag();
		tr.put("left_rotation", floats(0, 0, 0, 1));
		tr.put("right_rotation", floats(0, 0, 0, 1));
		tr.put("translation", floats(0, 0.22F, 0));
		tr.put("scale", floats(0.8F, 0.8F, 0.8F));
		t.put("transformation", tr);
		ListTag tags = new ListTag();
		tags.add(StringTag.valueOf(TAG));
		t.put("Tags", tags);
		var made = EntityType.loadEntityRecursive(t, l, x -> {
			x.moveTo(counter.getX() + s[0], counter.getY() + top, counter.getZ() + s[1], 0, 0);
			return x;
		});
		if (made != null && l.addFreshEntity(made))
			l.playSound(null, made.getX(), made.getY(), made.getZ(), SoundEvents.GLASS_PLACE, SoundSource.NEUTRAL, 0.3F, 1.5F);
	}

	private static ListTag floats(float... v) {
		ListTag t = new ListTag();
		for (float f : v)
			t.add(FloatTag.valueOf(f));
		return t;
	}
}
