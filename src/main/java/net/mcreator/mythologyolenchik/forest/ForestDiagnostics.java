package net.mcreator.mythologyolenchik.forest;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestDiagnostics {
    private ForestDiagnostics() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("forestdebug").requires(source -> source.hasPermission(2))
                .then(Commands.literal("layout").executes(context -> layout(context.getSource(), context.getSource().getPlayerOrException())))
                .then(Commands.literal("chances").executes(context -> chances(context.getSource(), context.getSource().getPlayerOrException())))
                .then(Commands.literal("duel").executes(context -> ForestDuel.request(context.getSource().getPlayerOrException(), false) ? 1 : 0))
                .then(Commands.literal("council").executes(context -> {
                    var p = context.getSource().getPlayerOrException();
                    var forest = Deception.forestAt(p.serverLevel(), p.blockPosition());
                    if (forest != null && forest.master && ForestCouncil.call(p, forest)) return 1;
                    context.getSource().sendFailure(Component.literal("Підійди до кола старих дерев. Якщо Рада вже зібралася, поговори з Вартовим."));
                    return 0;
                }))
                .then(Commands.literal("scene").then(Commands.argument("name", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                            java.util.Arrays.stream(Deception.Trick.values()).map(trick -> trick.name().toLowerCase(Locale.ROOT)), builder))
                    .executes(context -> scene(context.getSource(), context.getSource().getPlayerOrException(),
                            StringArgumentType.getString(context, "name"))))));
    }

    private static int layout(CommandSourceStack source, ServerPlayer player) {
        HiddenForests layout = HiddenForests.get();
        if (layout == null || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            source.sendFailure(Component.literal("Діагностика доступна у Верхньому світі."));
            return 0;
        }
        var forest = layout.nearest(player.getBlockX(), player.getBlockZ(), 1800, true);
        if (forest == null) {
            source.sendFailure(Component.literal("Поблизу немає лісу для діагностики."));
            return 0;
        }
        var trails = forest.trails();
        var visit = Deception.walker(player);
        long forks = trails.segs.stream().filter(segment -> segment.kind == FORK || segment.kind == LOOP && segment.parent >= 0).count();
        source.sendSuccess(() -> Component.literal((forest.master ? "Пуща Господаря" : "Прихований ліс")
                + " · " + forest.character.label + " · центр " + forest.cx + ", " + forest.cz
                + " · точок розкладки " + trails.places.size() + " · розвилок " + forks), false);
        if (visit != null && visit.forest == forest.key && visit.visit != null)
            source.sendSuccess(() -> Component.literal("Коло: " + visit.visit.repeats + " повернень. Сцени за цей візит: " + visit.seen), false);
        for (int[] place : trails.places) {
            String name = switch (place[2]) {
                case P_ENTRANCE -> "вхід";
                case P_REST_GLADE -> "галявина Лісовика";
                case P_SIGN -> "Межа Пущі";
                case P_GATE -> "брама";
                case P_VILLAGE -> "село майстрів";
                case P_HAMLET -> "хутір моховиків";
                case P_SAFE_GLADE -> "безпечна галявина";
                case P_RUINS -> "руїни";
                case P_HEART -> "Прадерево";
                case P_FACES -> "гай облич";
                case P_FUNGUS -> "грибний гай";
                case P_HOLLOW -> "порожнистий стовбур";
                case P_BOG -> "низина";
                case P_STONE -> "галявина знаків";
                case P_SHELTER -> "землянка";
                case P_HERBALIST -> "прихисток травниці";
                case P_ASSEMBLY -> "коло старих дерев";
                case P_RAVINE -> "кореневий міст над яром";
                case P_LABYRINTH -> "лабіринт коріння";
                case P_BOWED -> "гай уклінних дерев";
                case P_REFLECTION -> "озеро відображень";
                case P_HOLLOW_TOWER -> "дуплистий велетень";
                case P_OLD_HAMLET -> "поглинутий хутір";
                case P_COVENANT -> "святиня угоди";
                case P_WATCHPOST -> "сторожовий поміст";
                case P_OLD_CAMP -> "покинутий табір";
                case P_ROOT_HIDE -> "притулок під корінням";
                case P_ARENA -> "галявина поєдинку";
                case P_HUNT_CAMP -> "зламаний мисливський табір";
                case P_DREAM_GLADE -> "галявина дивної ночівлі";
                case P_CURSED -> "проклятий гай";
                case P_ROOT_NEST -> "гніздо під корінням";
                case P_WRECK -> "поламаний чумацький віз";
                case P_FLOODED_HUT -> "затоплена хижа";
                case P_HEARTH -> "стара піч";
                case P_WEIR -> "заросла переправа";
                case P_CELLAR -> "льох під корінням";
                case P_EXILE -> "галявина вигнання";
                case P_HOLLOW_CHAIN -> "з’єднані дупла";
                case P_SIGN_GLADE -> "галявина повішених знаків";
                case P_WARDEN_HOME -> "оселя старого сторожа";
                case P_CACHE_TREE -> "дерево-схованка";
                default -> "орієнтир";
            };
            source.sendSuccess(() -> Component.literal(name + " · " + place[0] + ", " + place[1]), false);
        }
        return 1;
    }

    private static int chances(CommandSourceStack source, ServerPlayer player) {
        var forest = Deception.forestAt(player.serverLevel(), player.blockPosition());
        var visit = Deception.walker(player);
        if (forest == null || visit == null || visit.forest != forest.key) {
            source.sendFailure(Component.literal("Зайди до лісу, щоб переглянути умови сцен."));
            return 0;
        }
        var memory = ForestMemory.get(player.server).of(player.getUUID(), forest.key);
        int zone = forest.zone(player.getX(), player.getZ());
        long now = player.serverLevel().getGameTime();
        boolean safe = Deception.nearPlace(forest, P_SAFE_GLADE, player, 14);
        boolean retreat = visit.normTrend > .04 || zone == HiddenForests.EDGE && forest.norm(player.getX(), player.getZ()) > .85;
        float pressure = Deception.pressure(forest, zone, memory, retreat, player);
        String gate = player.isCreative() ? "творчий режим" : safe ? "безпечна галявина"
                : now < memory.calmUntil ? "тимчасовий спокій"
                : pressure < .055F ? "замалий тиск лісу"
                : Apparitions.crowded(player.serverLevel(), player) ? "поруч уже забагато активних постатей" : "очікування черги";
        source.sendSuccess(() -> Component.literal("Зона «" + forest.zoneName(zone) + "» · ворожість " + (int) memory.hostility
                + " · прихильність " + (int) memory.favor + " · до спроби приблизно "
                + Math.max(0, visit.cooldown * 5 / 20) + " с · " + gate), false);
        var allowed = Deception.sceneWeights(player, forest, zone, memory, pressure, retreat);
        String names = allowed.entrySet().stream().filter(entry -> entry.getValue() > 0)
                .map(entry -> entry.getKey().name().toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.joining(", "));
        source.sendSuccess(() -> Component.literal("Кандидати для поточних умов: " + names
                + ". Старт окремої сцени залежить від вільного місця й активних істот."), false);
        return 1;
    }

    private static int scene(CommandSourceStack source, ServerPlayer player, String name) {
        var forest = Deception.forestAt(player.serverLevel(), player.blockPosition());
        var visit = Deception.walker(player);
        if (forest == null || visit == null || visit.forest != forest.key) {
            source.sendFailure(Component.literal("Зайди до лісу і стій на поверхні."));
            return 0;
        }
        Deception.Trick trick;
        try {
            trick = Deception.Trick.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            source.sendFailure(Component.literal("Невідома сцена. Натисни Tab для списку."));
            return 0;
        }
        var memory = ForestMemory.get(player.server).of(player.getUUID(), forest.key);
        int zone = forest.zone(player.getX(), player.getZ());
        if (!Deception.run(trick, player, visit, forest, zone, memory, Deception.pressure(forest, zone, memory, false, player))) {
            source.sendFailure(Component.literal("Сцена " + name + " не стартувала. Зона «" + forest.zoneName(zone)
                    + "». Перевір, чи є вільна поверхня або стежка попереду і чи сцена вже активна."));
            return 0;
        }
        visit.seen.add(trick);
        source.sendSuccess(() -> Component.literal("Сцена " + name + " запущена. Зона «" + forest.zoneName(zone) + "»."), false);
        return 1;
    }
}
