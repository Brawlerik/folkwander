package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestEvidence {
    static final int COVENANT = 1, WOODCUTTER = 2, WARDEN = 4;
    private static final int ALL = COVENANT | WOODCUTTER | WARDEN;
    private static final String READ = "ForestEvidence", ECHOES = "ForestEvidenceEchoes";

    private ForestEvidence() {}

    @SubscribeEvent
    public static void read(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || !event.getItemStack().is(Items.WRITTEN_BOOK) || event.getItemStack().getTag() == null) return;
        learn(player, event.getItemStack().getTag().getInt("ForestClue"));
    }

    static void learn(ServerPlayer player, int clue) {
        if (clue != COVENANT && clue != WOODCUTTER && clue != WARDEN) return;
        var data = ForestStory.data(player);
        int known = data.getInt(READ);
        if ((known & clue) != 0) return;
        data.putInt(READ, known | clue);
        data.putLong("ForestEvidenceReadAt", player.serverLevel().getGameTime());
        player.displayClientMessage(Component.translatable("forest.mythology_olenchik.page.evidence", Integer.bitCount((known | clue) & ALL)), true);
    }

    static void tick(ServerPlayer player, HiddenForests.Forest forest, Deception.Walker visit) {
        if (!forest.master || player.isSpectator()) return;
        var data = ForestStory.data(player);
        int pending = data.getInt(READ) & ~data.getInt(ECHOES);
        ServerLevel level = player.serverLevel();
        if (pending != 0 && level.getGameTime() - data.getLong("ForestEvidenceReadAt") > 65) {
            for (int[] place : forest.trails().places) {
                int clue = switch (place[2]) {
                    case P_COVENANT -> COVENANT;
                    case P_OLD_HAMLET -> WOODCUTTER;
                    case P_WATCHPOST -> WARDEN;
                    default -> 0;
                };
                if ((pending & clue) == 0 || Math.hypot(player.getX() - place[0], player.getZ() - place[1]) > 19) continue;
                int scene = clue == COVENANT ? 1 : clue == WOODCUTTER ? 3 : 2;
                if (Apparitions.siteMemory(player, scene, place[0], place[1])) {
                    data.putInt(ECHOES, data.getInt(ECHOES) | clue);
                    return;
                }
            }
        }

        if (!level.isNight() || visit.lakeEchoAt > level.getGameTime()) return;
        int[] lake = forest.trails().place(P_REFLECTION);
        if (lake == null || Math.hypot(player.getX() - lake[0], player.getZ() - lake[1]) > 15) return;
        visit.lakeEchoAt = level.getGameTime() + 2400;
        BlockPos surface = Deception.surface(level, lake[0], lake[1]);
        if (!level.getFluidState(surface).is(net.minecraft.tags.FluidTags.WATER)) return;
        Vec3 position = Vec3.atBottomCenterOf(surface.above());
        LisovykEntity ghost = LisovykEntity.spawn(level, position, LisovykEntity.R_MEMORY,
                net.mcreator.mythologyolenchik.client.model.LisovykModel.LOOK_PEASANT, player);
        if (ghost == null) return;
        ghost.setFlag(LisovykEntity.F_GHOST, true);
        ghost.setPoseId(net.mcreator.mythologyolenchik.client.model.LisovykModel.BOW);
        ghost.anchor = surface.above();
        ghost.life = 120;
        level.sendParticles(ParticleTypes.FISHING, position.x, position.y, position.z, 12, 2.1, .1, 2.1, .006);
        Deception.play(level, position, ForestContent.hush, .85F, 1.2F);
    }

    static void appendToMaster(ServerPlayer player, LisovykEntity master, List<ForestStory.Opt> choices) {
        var data = ForestStory.data(player);
        int evidence = data.getInt(READ) & ALL;
        if (evidence == 0) return;
        choices.add(new ForestStory.Opt("Я знайшов записи про давню угоду", () -> {
            if (evidence != ALL) {
                var missing = new ArrayList<String>();
                if ((evidence & COVENANT) == 0) missing.add("слова самої угоди при старій святині");
                if ((evidence & WOODCUTTER) == 0) missing.add("слова лісоруба в покинутому хуторі");
                if ((evidence & WARDEN) == 0) missing.add("свідчення Вартового на помості");
                ForestStory.show(player, master, "Господар лісів",
                        "Ти чув лише частину правди. Шукай ще " + String.join(" і ", missing) + ".",
                        List.of(ForestStory.bye("Повернуся")));
                return;
            }
            if (data.getBoolean("ForestEvidenceVerdict")) {
                master.say(player, "Пам'ятаю нашу розмову. Своє слово я тримаю.");
                return;
            }
            ForestStory.show(player, master, "Господар лісів",
                    "Вогонь гнав їх, а сокири прийшли слідом. Я чув перші удари й звелів корінню замкнути стежку. Тільки згодом дізнався, кого вона замкнула.",
                    List.of(new ForestStory.Opt("Попросити безпечний вихід для мандрівників", () -> {
                        if (data.getBoolean("ForestEvidenceVerdict")) return;
                        data.putBoolean("ForestEvidenceVerdict", true);
                        var forest = Deception.forestAt(player.serverLevel(), master.blockPosition());
                        if (forest != null) ForestMemory.get(player.server).favor(player.getUUID(), forest.key, 16);
                        ForestStory.clearUntil(player, 12000);
                        master.say(player, "Ті, хто покличе по допомогу, матимуть провідника. Я скажу варті відвести їх до узлісся.");
                    }), ForestStory.bye("Подумати над почутим")));
        }));
    }
}
