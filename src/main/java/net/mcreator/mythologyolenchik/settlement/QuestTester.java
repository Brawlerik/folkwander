package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Інструмент для перевірки квестів. «Квестовий покажчик» (лише в творчому меню) або /olenchik kvesty [таємниця]:
 * у чаті — усі відомі села з їхньою таємницею, станом і відстанню; [перенестись] ставить гравця на майдан, [скинути]
 * починає таємницю спочатку, [інша] — загадати селу іншу. Окремо — село Вія.
 */
public final class QuestTester {
	private QuestTester() {
	}

	public static Item ITEM;

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Reg {
		@SubscribeEvent
		public static void register(RegisterEvent event) {
			event.register(Registries.ITEM, h -> h.register(new ResourceLocation("mythology_olenchik", "quest_pointer"),
					ITEM = new Pointer(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))));
		}

		@SubscribeEvent
		public static void tabs(BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS || event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
				event.accept(ITEM);
		}
	}

	static final class Pointer extends Item {
		Pointer(Properties p) {
			super(p);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			if (player instanceof ServerPlayer sp)
				list(sp, player.isShiftKeyDown() ? "viy" : "");
			return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
		}

		@Override
		public void appendHoverText(ItemStack st, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
			tip.add(Component.literal("§7Для перевірки квестів"));
			tip.add(Component.literal("§7ПКМ — усі села з таємницями"));
			tip.add(Component.literal("§7Shift+ПКМ — село Вія"));
		}
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik")
	public static final class Cmd {
		@SubscribeEvent
		public static void commands(RegisterCommandsEvent event) {
			event.getDispatcher().register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("kvesty")
					.executes(c -> list(c.getSource().getPlayerOrException(), ""))
					.then(Commands.literal("tp").then(Commands.argument("id", IntegerArgumentType.integer()).executes(c ->
							tp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "id"), false))))
					.then(Commands.literal("viytp").executes(c -> viyTp(c.getSource().getPlayerOrException())))
					.then(Commands.literal("viyskynuty").executes(c -> {
						ServerPlayer sp = c.getSource().getPlayerOrException();
						sp.sendSystemMessage(Component.literal(ViyStory.resetDebug(sp, SettlementData.get(sp.serverLevel()))));
						return 1;
					}))
					.then(Commands.literal("skynuty").then(Commands.argument("id", IntegerArgumentType.integer()).executes(c -> {
						ServerPlayer sp = c.getSource().getPlayerOrException();
						Settlement s = SettlementData.get(sp.serverLevel()).byId(IntegerArgumentType.getInteger(c, "id"));
						if (s == null)
							return 0;
						sp.sendSystemMessage(Component.literal(Mystery.debugSet(sp, s, s.mystery, SettlementData.get(sp.serverLevel()))));
						return 1;
					})))
					.then(Commands.literal("zadaty").then(Commands.argument("id", IntegerArgumentType.integer())
							.then(Commands.argument("m", StringArgumentType.word()).suggests((c, b) -> {
								for (Mystery m : Mystery.values())
									if (m != Mystery.NONE && !Mystery.retired(m))
										b.suggest(m.name());
								return b.buildFuture();
							}).executes(c -> {
								ServerPlayer sp = c.getSource().getPlayerOrException();
								SettlementData data = SettlementData.get(sp.serverLevel());
								Settlement s = data.byId(IntegerArgumentType.getInteger(c, "id"));
								Mystery m = Mystery.byName(StringArgumentType.getString(c, "m").toUpperCase(Locale.ROOT));
								if (s == null || m == Mystery.NONE)
									return 0;
								sp.sendSystemMessage(Component.literal(Mystery.debugSet(sp, s, m, data)));
								return 1;
							}))))
					.then(Commands.argument("filtr", StringArgumentType.word()).suggests((c, b) -> {
						b.suggest("viy");
						for (Mystery m : Mystery.values())
							if (m != Mystery.NONE && !Mystery.retired(m))
								b.suggest(m.name().toLowerCase(Locale.ROOT));
						return b.buildFuture();
					}).executes(c -> list(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "filtr"))))));
		}
	}

	private static MutableComponent button(String label, ChatFormatting color, String command, String hover) {
		return Component.literal(label).withStyle(st -> st.withColor(color).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
				.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hover))));
	}

	static int list(ServerPlayer sp, String filter) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		String f = filter.toUpperCase(Locale.ROOT);
		if (f.equals("VIY")) {
			viyInfo(sp, data);
			return 1;
		}
		List<Settlement> list = new ArrayList<>();
		for (Settlement s : data.all())
			if (!s.inn() && s.mystery != Mystery.NONE && (f.isEmpty() || s.mystery.name().equals(f)))
				list.add(s);
		list.sort(Comparator.comparingDouble(s -> s.center.distSqr(sp.blockPosition())));
		sp.sendSystemMessage(Component.literal("§6§l— Квести у відомих селах (" + list.size() + ") —"));
		if (list.isEmpty())
			sp.sendSystemMessage(Component.literal("§7Нема. Села з'являються в записі, коли згенеровані (пройди поруч або /locate structure)."));
		int n = 0;
		for (Settlement s : list) {
			if (n++ >= 40) {
				sp.sendSystemMessage(Component.literal("§7… ще " + (list.size() - 40) + ". Звузь: /olenchik kvesty upyr"));
				break;
			}
			int dist = (int) Math.sqrt(s.center.distSqr(sp.blockPosition()));
			String state = Mystery.solved(s) ? "§aрозгадано" : s.mysteryKnown.contains(sp.getUUID()) ? "§eіде (ст. " + s.mysteryStage + ")" : "§7не почато";
			MutableComponent line = Component.literal("§f" + s.name + " §8· §d" + s.mystery.title + " §8· " + state + " §8· §7" + dist + " бл. ");
			line.append(button("[перенестись]", ChatFormatting.GREEN, "/olenchik kvesty tp " + s.id, "На майдан " + s.name));
			line.append(Component.literal(" "));
			line.append(button("[скинути]", ChatFormatting.GOLD, "/olenchik kvesty skynuty " + s.id, "Почати «" + s.mystery.title + "» спочатку"));
			line.append(Component.literal(" "));
			line.append(Component.literal("[інша]").withStyle(st -> st.withColor(ChatFormatting.AQUA)
					.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/olenchik kvesty zadaty " + s.id + " "))
					.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Загадати селу іншу таємницю")))));
			sp.sendSystemMessage(line);
		}
		MutableComponent viy = Component.literal("§5Вій: ");
		viy.append(button("[село Вія]", ChatFormatting.LIGHT_PURPLE, "/olenchik kvesty viy", "Де квест «Вій»"));
		sp.sendSystemMessage(viy);
		return 1;
	}

	private static void viyInfo(ServerPlayer sp, SettlementData data) {
		Settlement site = ViyStory.site(data);
		if (site != null) {
			int dist = (int) Math.sqrt(site.center.distSqr(sp.blockPosition()));
			MutableComponent line = Component.literal("§5Вій: §f" + site.name + " §8· §7" + dist + " бл. · " + ViyStory.debugState(site) + " ");
			line.append(button("[до церкви]", ChatFormatting.GREEN, "/olenchik kvesty viytp", "Перенестись до церкви"));
			line.append(Component.literal(" "));
			line.append(button("[скинути]", ChatFormatting.GOLD, "/olenchik kvesty viyskynuty", "Почати квест Вія спочатку (для всіх)"));
			sp.sendSystemMessage(line);
			return;
		}
		List<Settlement> ok = new ArrayList<>();
		for (Settlement s : data.all())
			if (ViyStory.eligible(s))
				ok.add(s);
		ok.sort(Comparator.comparingDouble(s -> s.center.distSqr(sp.blockPosition())));
		sp.sendSystemMessage(Component.literal("§5Села Вія ще нема. Придатні (наддніпрянські з бароковою церквою, шинком і маєтком): " + ok.size()));
		for (Settlement s : ok.subList(0, Math.min(10, ok.size()))) {
			MutableComponent line = Component.literal("§f" + s.name + " §8· §7" + (int) Math.sqrt(s.center.distSqr(sp.blockPosition())) + " бл. ");
			line.append(button("[перенестись]", ChatFormatting.GREEN, "/olenchik kvesty tp " + s.id, "Перенестись, а там — /olenchik viy"));
			sp.sendSystemMessage(line);
		}
		if (!ok.isEmpty())
			sp.sendSystemMessage(Component.literal("§7Стань у такому селі й набери §f/olenchik viy§7 — квест прив'яжеться до нього."));
	}

	private static int tp(ServerPlayer sp, int id, boolean quiet) {
		Settlement s = SettlementData.get(sp.serverLevel()).byId(id);
		if (s == null)
			return 0;
		go(sp, s.square());
		if (!quiet)
			sp.sendSystemMessage(Component.literal("§a" + s.name + ": «" + s.mystery.title + "». §7" + Mystery.debugInfo(s).split("\n")[0]));
		return 1;
	}

	private static int viyTp(ServerPlayer sp) {
		Settlement site = ViyStory.site(SettlementData.get(sp.serverLevel()));
		if (site == null)
			return 0;
		BlockPos at = ViyStory.debugSpot(site);
		go(sp, at != null ? at : site.square());
		return 1;
	}

	private static void go(ServerPlayer sp, BlockPos p) {
		ServerLevel l = sp.serverLevel();
		l.getChunk(p.getX() >> 4, p.getZ() >> 4);
		int y = Math.max(p.getY(), l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()));
		sp.teleportTo(l, p.getX() + .5, y, p.getZ() + .5, sp.getYRot(), sp.getXRot());
	}
}
