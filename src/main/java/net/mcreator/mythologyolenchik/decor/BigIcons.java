package net.mcreator.mythologyolenchik.decor;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Великі ікони: картини Minecraft 1×2 (святий на повний зріст) і 2×2 (свято), по 15 різних сюжетів (текстури —
 * blockbench/big_icons_paint.py через big_icons_gen.py). У меню — один предмет «Велика ікона»: ПКМ у повітря — інший сюжет, Shift+ПКМ —
 * інший розмір, ПКМ по стіні — повісити. Звичайна картина їх не вішає (вони не в тегу placeable). Зняти — удар:
 * повертається та сама ікона, а не звичайна картина.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BigIcons {
	private BigIcons() {
	}

	public static final int[][] SIZES = {{1, 2}, {2, 2}, {1, 1}};
	public static final int PER = 15;
	/** Сюжети (порядок — як у blockbench/big_icons_paint.py). */
	static final String[][] TITLES = {
			{"Святий Миколай", "Святий Юрій", "Архангел Михаїл", "Архангел Гавриїл", "Іван Хреститель", "Апостол Петро", "Апостол Павло",
					"Свята Варвара", "Свята Параскева", "Святий Пантелеймон", "Святий Дмитро", "Свята Ольга", "Святий Володимир", "Пророк Ілля",
					"Богородиця Знамення"},
			{"Деісус", "Покрова", "Трійця", "Різдво", "Хрещення", "Благовіщення", "Воскресіння", "Вознесіння", "Преображення", "Юрій Змієборець",
					"Собор архангелів", "Тайна вечеря", "Розп'яття", "Успіння", "Вхід у Єрусалим"},
			{"Святий Миколай", "Святий Юрій", "Архангел Михаїл", "Архангел Гавриїл", "Іван Хреститель", "Апостол Петро", "Апостол Павло",
					"Свята Варвара", "Свята Параскева", "Святий Пантелеймон", "Святий Дмитро", "Свята Ольга", "Святий Володимир", "Пророк Ілля",
					"Богородиця Знамення"}};
	public static Item ITEM;

	private static ResourceLocation id(String p) {
		return new ResourceLocation("mythology_olenchik", p);
	}

	static String path(int size, int variant) {
		return "big_icon_" + SIZES[size][0] + "x" + SIZES[size][1] + "_" + (variant + 1);
	}

	/** {розмір, складень} картини з нашого набору, або null. */
	@Nullable
	static int[] parse(Holder<PaintingVariant> h) {
		Optional<ResourceKey<PaintingVariant>> k = h.unwrapKey();
		if (k.isEmpty() || !k.get().location().getNamespace().equals("mythology_olenchik"))
			return null;
		String p = k.get().location().getPath();
		for (int s = 0; s < SIZES.length; s++)
			for (int v = 0; v < PER; v++)
				if (p.equals(path(s, v)))
					return new int[] {s, v};
		return null;
	}

	public static ItemStack stack(int size, int variant) {
		ItemStack st = new ItemStack(ITEM);
		CompoundTag t = st.getOrCreateTag();
		t.putInt("Size", size);
		t.putInt("Variant", variant);
		return st;
	}

	static int size(ItemStack st) {
		return st.hasTag() ? Math.floorMod(st.getTag().getInt("Size"), SIZES.length) : 1;
	}

	static int variant(ItemStack st) {
		return st.hasTag() ? Math.floorMod(st.getTag().getInt("Variant"), PER) : 0;
	}

	static String label(int size, int variant) {
		return "Ікона " + SIZES[size][0] + "×" + SIZES[size][1] + ": " + TITLES[size][variant] + " (" + (variant + 1) + "/" + PER + ")";
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.PAINTING_VARIANT, h -> {
			for (int s = 0; s < SIZES.length; s++)
				for (int v = 0; v < PER; v++)
					h.register(id(path(s, v)), new PaintingVariant(SIZES[s][0] * 16, SIZES[s][1] * 16));
		});
		event.register(Registries.ITEM, h -> h.register(id("big_icon"), ITEM = new BigIconItem(new Item.Properties().stacksTo(16))));
	}

	@SubscribeEvent
	public static void tabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS)
			event.accept(ITEM);
	}

	static class BigIconItem extends Item {
		BigIconItem(Properties p) {
			super(p);
		}

		@Override
		public Component getName(ItemStack st) {
			return Component.literal("Ікона " + SIZES[size(st)][0] + "×" + SIZES[size(st)][1]);
		}

		@Override
		public void appendHoverText(ItemStack st, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
			tip.add(Component.literal("§6" + TITLES[size(st)][variant(st)] + " §7(" + (variant(st) + 1) + " з " + PER + ")"));
			tip.add(Component.literal("§7ПКМ по стіні — повісити"));
			tip.add(Component.literal("§7ПКМ у повітря — вибір розміру й малюнка"));
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			return DecorPicker.open(level, player, hand);
		}

		@Override
		public InteractionResult useOn(UseOnContext ctx) {
			Direction face = ctx.getClickedFace();
			if (face.getAxis().isVertical())
				return InteractionResult.FAIL;
			BlockPos pos = ctx.getClickedPos().relative(face);
			Player player = ctx.getPlayer();
			ItemStack st = ctx.getItemInHand();
			if (player != null && !player.mayUseItemAt(pos, face, st))
				return InteractionResult.FAIL;
			Level level = ctx.getLevel();
			Optional<Holder.Reference<PaintingVariant>> h = level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT)
					.getHolder(ResourceKey.create(Registries.PAINTING_VARIANT, id(path(size(st), variant(st)))));
			if (h.isEmpty())
				return InteractionResult.FAIL;
			Painting p = new Painting(level, pos, face, h.get());
			if (!p.survives()) {
				if (player != null && !level.isClientSide)
					player.displayClientMessage(Component.literal("§7Тут не вміститься: треба " + SIZES[size(st)][0] + "×" + SIZES[size(st)][1] + " вільної стіни"), true);
				return InteractionResult.FAIL;
			}
			if (!level.isClientSide) {
				p.playPlacementSound();
				level.gameEvent(player, GameEvent.ENTITY_PLACE, p.position());
				level.addFreshEntity(p);
			}
			if (player == null || !player.getAbilities().instabuild)
				st.shrink(1);
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
	}

	/** Зняти складень ударом — повертається та сама ікона (звичайна картина випала б як «Картина»). */
	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.FORGE)
	public static final class Breaking {
		@SubscribeEvent
		public static void attack(AttackEntityEvent e) {
			if (!(e.getTarget() instanceof Painting p))
				return;
			int[] sv = parse(p.getVariant());
			ItemStack decor = sv == null ? DecorPicker.drop(p) : stack(sv[0], sv[1]);
			if (decor.isEmpty())
				return;
			e.setCanceled(true);
			if (p.level().isClientSide || p.isRemoved())
				return;
			p.playSound(SoundEvents.PAINTING_BREAK, 1.0F, 1.0F);
			p.discard();
			if (!e.getEntity().getAbilities().instabuild)
				p.spawnAtLocation(decor);
		}
	}
}
