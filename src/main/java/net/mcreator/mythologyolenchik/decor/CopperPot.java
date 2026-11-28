package net.mcreator.mythologyolenchik.decor;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Мідний посуд (джезва й дві чашечки на таці). ТЗ V.4: закладка сировини — ПКМ, вариться з парою й булькотінням,
 * готове — до 3 порцій, наливаються по одній у гончарну чашку чи кухоль (або пляшку). Рівень видно: у джезві й чашках.
 * <pre>
 * какао-боби            → какао
 * пучок зілля, папороть → трав'яний чай (мед у руці до чашки чаю — чай з медом, без жодного меню)
 * яблуко                → узвар
 * солодкі / світні ягоди → ягідний відвар
 * </pre>
 * Кави з какао-бобів нема: кавових зерен у грі нема.
 */
public final class CopperPot extends BlockEntity {
	public static BlockEntityType<CopperPot> TYPE;
	public static Item KAKAO, CHAI, CHAI_MED, UZVAR, VIDVAR;
	public static final int NONE = -1, COCOA = 0, TEA = 1, UZV = 2, BERRY = 3;
	/** Колір напою (RGB) — для рендера рідини. */
	public static final int[] COLOR = {0x5A3420, 0x9C8A3A, 0xA0562A, 0x8E2346};
	static final String[] NAME = {"какао", "трав'яний чай", "узвар", "ягідний відвар"};
	static final int BREW = 200;

	int drink = NONE, portions;
	long ready;

	public CopperPot(BlockPos pos, BlockState state) {
		super(TYPE, pos, state);
	}

	public int drink() {
		return drink;
	}

	public int portions() {
		return portions;
	}

	public boolean brewing() {
		return drink != NONE && portions > 0 && level != null && level.getGameTime() < ready;
	}

	public static void items(net.minecraftforge.registries.RegisterEvent.RegisterHelper<Item> h) {
		h.register(id("kakao"), KAKAO = new CupDrinkItem(new FoodProperties.Builder().nutrition(4).saturationMod(0.6F).alwaysEat()
				.effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 900, 0), 1F).build()));
		h.register(id("travianyi_chai"), CHAI = new CupDrinkItem(new FoodProperties.Builder().nutrition(2).saturationMod(0.4F).alwaysEat()
				.effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 120, 0), 1F).build()));
		h.register(id("chai_z_medom"), CHAI_MED = new CupDrinkItem(new FoodProperties.Builder().nutrition(4).saturationMod(0.7F).alwaysEat()
				.effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 240, 0), 1F).build()));
		h.register(id("uzvar"), UZVAR = new CupDrinkItem(new FoodProperties.Builder().nutrition(3).saturationMod(0.6F).alwaysEat()
				.effect(() -> new MobEffectInstance(MobEffects.SATURATION, 1, 0), 1F).build()));
		h.register(id("yahidnyi_vidvar"), VIDVAR = new CupDrinkItem(new FoodProperties.Builder().nutrition(3).saturationMod(0.5F).alwaysEat()
				.effect(() -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 0), 1F).build()));
	}

	private static net.minecraft.resources.ResourceLocation id(String s) {
		return new net.minecraft.resources.ResourceLocation("mythology_olenchik", s);
	}

	static int ingredient(ItemStack s) {
		if (s.is(Items.COCOA_BEANS))
			return COCOA;
		if (s.is(HomeContent.herbBundle) || s.is(Items.FERN) || s.is(ItemTags.SMALL_FLOWERS))
			return TEA;
		if (s.is(Items.APPLE))
			return UZV;
		if (s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES))
			return BERRY;
		return NONE;
	}

	static Item drinkItem(int d) {
		return switch (d) {
			case COCOA -> KAKAO;
			case TEA -> CHAI;
			case UZV -> UZVAR;
			default -> VIDVAR;
		};
	}

	/** ПКМ по посуду. true — оброблено. */
	boolean use(Player p, InteractionHand hand, ItemStack held) {
		boolean server = level != null && !level.isClientSide;
		int in = ingredient(held);
		if (drink == NONE || portions == 0) {
			if (in == NONE) {
				if (held.is(Items.COCOA_BEANS) || held.isEmpty())
					return false;
				return false;
			}
			if (server) {
				if (!p.getAbilities().instabuild)
					held.shrink(1);
				drink = in;
				portions = 3;
				ready = level.getGameTime() + BREW;
				level.scheduleTick(worldPosition, getBlockState().getBlock(), BREW);
				level.setBlock(worldPosition, getBlockState().setValue(WorkBlock.STAGE, 1), 3);
				level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, .6F, 1.2F);
				say(p, "§7Вариться " + NAME[in] + "...");
				sync();
			}
			return true;
		}
		if (brewing()) {
			if (server)
				say(p, "§7Ще вариться " + NAME[drink] + ".");
			return true;
		}
		if (CupDrinkItem.vessel(held)) {
			if (server) {
				ItemStack cup = CupDrinkItem.pour(drinkItem(drink), held);
				if (!p.getAbilities().instabuild)
					held.shrink(1);
				if (!p.getInventory().add(cup))
					p.drop(cup, false);
				level.playSound(null, worldPosition, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, .9F);
				if (--portions <= 0) {
					drink = NONE;
					level.setBlock(worldPosition, getBlockState().setValue(WorkBlock.STAGE, 0), 3);
				} else
					level.setBlock(worldPosition, getBlockState().setValue(WorkBlock.STAGE, 1 + portions), 3);
				sync();
			}
			return true;
		}
		if (server)
			say(p, "§7Готово: " + NAME[drink] + " (" + portions + " порц.). Наливають у чашку, кухоль чи пляшку.");
		return true;
	}

	/** Запланований тик: відвар готовий. */
	void done() {
		if (drink != NONE && portions > 0 && level != null) {
			level.setBlock(worldPosition, getBlockState().setValue(WorkBlock.STAGE, 1 + portions), 3);
			level.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, .8F, 1.1F);
			sync();
		}
	}

	private static void say(Player p, String s) {
		p.displayClientMessage(Component.literal(s), true);
	}

	private void sync() {
		setChanged();
		if (level != null && !level.isClientSide)
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putInt("Drink", drink);
		tag.putInt("Portions", portions);
		tag.putLong("Ready", ready);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		drink = tag.contains("Drink") ? tag.getInt("Drink") : NONE;
		portions = tag.getInt("Portions");
		ready = tag.getLong("Ready");
	}

	@Override
	public CompoundTag getUpdateTag() {
		return saveWithoutMetadata();
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** Сам блок: той самий WorkBlock (модель, стани), з блок-сутністю для вмісту. */
	public static final class Pot extends WorkBlock implements net.minecraft.world.level.block.EntityBlock {
		public Pot(BlockBehaviour.Properties props, double[][] boxes) {
			super(props, 0, 0, boxes);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new CopperPot(pos, state);
		}
	}

	/** Мед до готової чашки чаю: ПКМ медовою пляшкою, тримаючи чай у другій руці — або чай у руці, пляшка меду в іншій. */
	public static boolean honey(Player p, Level level) {
		ItemStack main = p.getMainHandItem(), off = p.getOffhandItem();
		ItemStack tea = main.is(CHAI) ? main : off.is(CHAI) ? off : ItemStack.EMPTY;
		ItemStack honey = main.is(Items.HONEY_BOTTLE) ? main : off.is(Items.HONEY_BOTTLE) ? off : ItemStack.EMPTY;
		if (tea.isEmpty() || honey.isEmpty())
			return false;
		if (!level.isClientSide) {
			ItemStack sweet = new ItemStack(CHAI_MED);
			if (tea.hasTag())
				sweet.setTag(tea.getTag().copy());
			tea.shrink(1);
			honey.shrink(1);
			if (!p.getInventory().add(sweet))
				p.drop(sweet, false);
			if (!p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE)))
				p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
			level.playSound(null, p.blockPosition(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, .6F, 1.3F);
		}
		return true;
	}

	static Item item(String id) {
		Item i = ForgeRegistries.ITEMS.getValue(id(id));
		return i == null ? Items.AIR : i;
	}
}
