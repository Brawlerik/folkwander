package net.mcreator.mythologyolenchik.home;

import net.minecraftforge.registries.ForgeRegistries;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.Map;
import java.util.HashMap;

/**
 * Пам'ять світу про лиха, яку треба пам'ятати між сесіями:
 *  - зів'ялі вазони: яка квітка там була (Домовик згодом оживить саме її);
 *  - згаслі печі: що в них лежало на момент згасання (піч не розгориться, поки гравець не перекладе паливо чи те, що плавиться).
 */
public class HomeMemory extends SavedData {
	private static final String NAME = "mythology_olenchik_home_memory";

	/** Що лежало в згаслій печі (вхід і паливо). */
	public record DeadFurnace(ItemStack input, ItemStack fuel) {
		boolean matches(ItemStack in, ItemStack fu) {
			return ItemStack.matches(input, in) && ItemStack.matches(fuel, fu);
		}
	}

	public final Map<BlockPos, ResourceLocation> witheredPots = new HashMap<>();
	public final Map<BlockPos, DeadFurnace> deadFurnaces = new HashMap<>();
	/** Прокляті хати: звідси прогнали господаря. Тут пустка, поки хату не очистять. */
	public final java.util.Set<BlockPos> cursed = new java.util.HashSet<>();
	public static final int CURSE_RADIUS = 16;

	public void curse(BlockPos pos) {
		if (cursed.add(pos.immutable()))
			setDirty();
	}

	/** Найближче прокляття біля pos (або null). */
	@Nullable
	public BlockPos cursedNear(BlockPos pos) {
		for (BlockPos c : cursed)
			if (c.closerThan(pos, CURSE_RADIUS))
				return c;
		return null;
	}

	public boolean isCursed(BlockPos pos) {
		return cursedNear(pos) != null;
	}

	/** Знімає всі прокляття поблизу. Повертає true, якщо щось зняли. */
	public boolean uncurse(BlockPos pos) {
		boolean any = cursed.removeIf(c -> c.closerThan(pos, CURSE_RADIUS));
		if (any)
			setDirty();
		return any;
	}

	public static HomeMemory get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(HomeMemory::load, HomeMemory::new, NAME);
	}

	public void witherPot(BlockPos pos, Block original) {
		ResourceLocation id = ForgeRegistries.BLOCKS.getKey(original);
		if (id != null) {
			witheredPots.put(pos.immutable(), id);
			setDirty();
		}
	}

	@Nullable
	public Block witheredOriginal(BlockPos pos) {
		ResourceLocation id = witheredPots.get(pos);
		return id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
	}

	public void forgetPot(BlockPos pos) {
		if (witheredPots.remove(pos) != null)
			setDirty();
	}

	public void killFurnace(BlockPos pos, ItemStack input, ItemStack fuel) {
		deadFurnaces.put(pos.immutable(), new DeadFurnace(input.copy(), fuel.copy()));
		setDirty();
	}

	public void reviveFurnace(BlockPos pos) {
		if (deadFurnaces.remove(pos) != null)
			setDirty();
	}

	public static HomeMemory load(CompoundTag tag) {
		HomeMemory m = new HomeMemory();
		for (Tag t : tag.getList("Pots", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			m.witheredPots.put(NbtUtils.readBlockPos(c.getCompound("Pos")), new ResourceLocation(c.getString("Block")));
		}
		for (Tag t : tag.getList("Furnaces", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			m.deadFurnaces.put(NbtUtils.readBlockPos(c.getCompound("Pos")), new DeadFurnace(ItemStack.of(c.getCompound("Input")), ItemStack.of(c.getCompound("Fuel"))));
		}
		for (Tag t : tag.getList("Cursed", Tag.TAG_LONG))
			m.cursed.add(BlockPos.of(((net.minecraft.nbt.LongTag) t).getAsLong()));
		return m;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		ListTag pots = new ListTag();
		witheredPots.forEach((pos, id) -> {
			CompoundTag c = new CompoundTag();
			c.put("Pos", NbtUtils.writeBlockPos(pos));
			c.putString("Block", id.toString());
			pots.add(c);
		});
		tag.put("Pots", pots);
		ListTag furnaces = new ListTag();
		deadFurnaces.forEach((pos, f) -> {
			CompoundTag c = new CompoundTag();
			c.put("Pos", NbtUtils.writeBlockPos(pos));
			c.put("Input", f.input().save(new CompoundTag()));
			c.put("Fuel", f.fuel().save(new CompoundTag()));
			furnaces.add(c);
		});
		tag.put("Furnaces", furnaces);
		ListTag cursedList = new ListTag();
		for (BlockPos c : cursed)
			cursedList.add(net.minecraft.nbt.LongTag.valueOf(c.asLong()));
		tag.put("Cursed", cursedList);
		return tag;
	}
}
