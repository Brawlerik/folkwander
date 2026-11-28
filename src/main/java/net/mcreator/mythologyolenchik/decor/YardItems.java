package net.mcreator.mythologyolenchik.decor;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegisterEvent;

public final class YardItems {
	private static final String ANCHOR = "RuralDisplayAnchor";
	private static final Set<Display.ItemDisplay> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());
	public static Item shirt;

	private YardItems() {}

	/** Льон: вишиванку справді вдягають (ТЗ IV.49) — легкий одяг, майже без захисту, латається білою вовною. */
	public static final net.minecraft.world.item.ArmorMaterial LINEN = new net.minecraft.world.item.ArmorMaterial() {
		@Override public int getDurabilityForType(net.minecraft.world.item.ArmorItem.Type t) { return 60; }
		@Override public int getDefenseForType(net.minecraft.world.item.ArmorItem.Type t) { return t == net.minecraft.world.item.ArmorItem.Type.CHESTPLATE ? 1 : 0; }
		@Override public int getEnchantmentValue() { return 15; }
		@Override public net.minecraft.sounds.SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
		@Override public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() { return net.minecraft.world.item.crafting.Ingredient.of(Items.WHITE_WOOL); }
		@Override public String getName() { return "mythology_olenchik:linen"; }
		@Override public float getToughness() { return 0; }
		@Override public float getKnockbackResistance() { return 0; }
	};

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Content {
		@SubscribeEvent public static void item(RegisterEvent event) {
			event.register(Registries.ITEM, r -> r.register(new ResourceLocation("mythology_olenchik", "linen_shirt"),
					shirt = new net.minecraft.world.item.ArmorItem(LINEN, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, new Item.Properties())));
		}
		@SubscribeEvent public static void tabs(BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey() == CreativeModeTabs.COMBAT)
				event.accept(shirt);
		}
	}
	@Mod.EventBusSubscriber(modid = "mythology_olenchik")
	public static final class Events {
		@SubscribeEvent public static void migrate(MissingMappingsEvent event) {
			for (var map : event.getMappings(Registries.BLOCK, "mythology_olenchik")) {
				if (map.getKey().getPath().equals("chopping_block")) map.remap(net.minecraft.world.level.block.Blocks.OAK_LOG);
				if (oldCrate(map.getKey().getPath())) map.remap(CityDecorBlocks.FOOD_CRATE);
				if (map.getKey().getPath().equals("wall_plaque")) map.remap(net.minecraft.world.level.block.Blocks.AIR);
				if ((map.getKey().getPath().equals("cart_shafts") || map.getKey().getPath().equals("cart_wheel"))) map.remap(net.minecraft.world.level.block.Blocks.AIR);
			}
			for (var map : event.getMappings(Registries.ITEM, "mythology_olenchik")) {
				if (map.getKey().getPath().equals("chopping_block")) map.remap(Items.OAK_LOG);
				if (oldCrate(map.getKey().getPath())) map.remap(CityDecorBlocks.FOOD_CRATE.asItem());
				if (map.getKey().getPath().equals("wall_plaque")) map.remap(Items.GOLD_NUGGET);
				if ((map.getKey().getPath().equals("cart_shafts") || map.getKey().getPath().equals("cart_wheel"))) map.remap(Items.STICK);
			}
		}
		private static boolean oldCrate(String path) {
			return switch (path) {
				case "crate_apples", "crate_carrots", "crate_cabbage", "crate_beets" -> true;
				default -> false;
			};
		}

		@SubscribeEvent public static void click(PlayerInteractEvent.RightClickBlock event) {
			var player = event.getEntity();
			BlockPos pos = event.getPos();
			ItemStack held = event.getItemStack();
			BlockState state = event.getLevel().getBlockState(pos);
			// мотузка тепер сама тримає речі (DryingLine); тут лише знімаємо те, що висіло по-старому (ItemDisplay)
			boolean laundry = state.is(RuralProps.laundry) && event.getLevel() instanceof ServerLevel sl0 && display(sl0, pos) != null;
			boolean log = event.getFace() == Direction.UP && state.is(BlockTags.LOGS)
					&& state.hasProperty(RotatedPillarBlock.AXIS) && state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y;
			boolean take = held.isEmpty() && player.isShiftKeyDown();
			boolean hang = false;
			boolean axe = log && player.isShiftKeyDown() && held.getItem() instanceof AxeItem;
			if (!(take && (laundry || log) || hang || axe))
				return;
			if (event.getLevel() instanceof ServerLevel level) {
				var old = display(level, pos);
				if (take && old != null) {
					ItemStack stack = savedItem(old);
					if (!player.getInventory().add(stack))
						player.drop(stack, false);
					old.discard();
				} else if ((hang || axe) && old == null) {
					if (!put(level, pos, held, hang, player.getDirection(), false))
						return;
					if (!player.getAbilities().instabuild)
						held.shrink(1);
					level.playSound(null, pos, axe ? SoundEvents.WOOD_HIT : SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, .7F, 1F);
				} else if (!laundry) {
					return;
				}
			}
			event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
			event.setCanceled(true);
		}
		@SubscribeEvent public static void loaded(EntityJoinLevelEvent event) {
			if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Display.ItemDisplay d && d.getPersistentData().contains(ANCHOR))
				ACTIVE.add(d);
		}
		@SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
			if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel l) || l.getGameTime() % 20 != 0)
				return;
			for (var iter = ACTIVE.iterator(); iter.hasNext();) {
				var d = iter.next();
				if (d.isRemoved()) {
					iter.remove();
					continue;
				}
				if (d.level() != l)
					continue;
				var tag = d.getPersistentData();
				BlockPos p = BlockPos.of(tag.getLong(ANCHOR));
				if (!l.isLoaded(p))
					continue;
				boolean line = tag.getBoolean("Cloth");
				boolean valid = line ? l.getBlockState(p).is(RuralProps.laundry) : l.getBlockState(p).is(BlockTags.LOGS);
				long dry = tag.getLong("DryAt");
				if (!valid || dry > 0 && dry <= l.getGameTime()) {
					if (!valid && dry == 0)
						Block.popResource(l, p, savedItem(d));
					d.discard();
					iter.remove();
				}
			}
		}
	}

	private static boolean clothes(ItemStack s) {
		if (s.is(shirt) || s.is(Items.LEATHER_CHESTPLATE))
			return true;
		for (Block towel : HomeContent.towels)
			if (s.is(towel.asItem()))
				return true;
		return false;
	}
	private static ItemStack savedItem(Display.ItemDisplay d) {
		return ItemStack.of(d.getPersistentData().getCompound("StoredItem"));
	}
	private static Display.ItemDisplay display(ServerLevel l, BlockPos p) {
		return l.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(p).inflate(1), d -> d.getPersistentData().contains(ANCHOR)
				&& d.getPersistentData().getLong(ANCHOR) == p.asLong()).stream().findFirst().orElse(null);
	}
	public static boolean vacant(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).is(RuralProps.laundry) && display(level, pos) == null
				&& level.getBlockEntity(pos) instanceof DryingLine line && line.vacant();
	}
	public static boolean hangForResident(ServerLevel level, BlockPos pos, Item item) {
		return vacant(level, pos) && level.getBlockEntity(pos) instanceof DryingLine line && line.hangForResident(item, level.getGameTime() + 7000);
	}

	private static boolean put(ServerLevel l, BlockPos p, ItemStack source, boolean cloth, Direction heading, boolean resident) {
		CompoundTag nbt = new CompoundTag(), meta = new CompoundTag(), trans = new CompoundTag();
		ItemStack copy = source.copyWithCount(1);
		CompoundTag inside = copy.save(new CompoundTag());
		meta.putLong(ANCHOR, p.asLong());
		meta.putBoolean("Cloth", cloth);
		meta.put("StoredItem", inside.copy());
		if (resident)
			meta.putLong("DryAt", l.getGameTime() + 7000);
		nbt.putString("id", "minecraft:item_display");
		nbt.put("ForgeData", meta);
		nbt.put("item", inside);
		nbt.putString("billboard", "fixed");
		nbt.putString("item_display", "fixed");
		float a = cloth ? 0 : (float) Math.toRadians(38);
		trans.put("left_rotation", floats(0, 0, (float) Math.sin(a / 2), (float) Math.cos(a / 2)));
		trans.put("right_rotation", floats(0, 0, 0, 1));
		trans.put("translation", floats(0, 0, 0));
		trans.put("scale", cloth ? floats(1.25F, 1.25F, 1.25F) : floats(1.12F, 1.12F, 1.12F));
		nbt.put("transformation", trans);
		Direction facing = cloth ? l.getBlockState(p).getValue(DecorBlock.FACING) : heading;
		var made = EntityType.loadEntityRecursive(nbt, l, e -> {
			e.moveTo(p.getX() + .5, p.getY() + (cloth ? .59 : 1.28), p.getZ() + .5, facing.toYRot(), 0);
			return e;
		});
		return made != null && l.addFreshEntity(made);
	}

	private static ListTag floats(float... values) {
		ListTag list = new ListTag();
		for (float value : values)
			list.add(FloatTag.valueOf(value));
		return list;
	}
}

