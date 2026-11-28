package net.mcreator.mythologyolenchik.forest;

import java.util.List;
import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestLocalStories {
    private static final String HELD = "hollow_prisoner", SCOUT = "lost_camp_scout";
    private static final String SLEEP_START = "ForestGladeSleepStart", SLEEP_FOREST = "ForestGladeSleepForest";

    private ForestLocalStories() {}

    static void tick(ServerPlayer p, HiddenForests.Forest forest) {
        if (p.isSpectator()) return;
        ServerLevel level = p.serverLevel();
        var data = ForestStory.data(p);
        if (p.isSleeping() && (Deception.nearPlace(forest, P_REST_GLADE, p, 15) || Deception.nearPlace(forest, P_DREAM_GLADE, p, 14))
                && !data.getBoolean(key("Night", forest)) && !data.contains(SLEEP_START)) {
            data.putLong(SLEEP_START, level.getGameTime());
            data.putLong(SLEEP_FOREST, forest.key);
        }
        if (p.tickCount % 40 == 0) atmosphere(p, forest);
        if (p.isCreative()) return;
        if (!data.getBoolean(key("HollowHelp", forest))) prisoner(p, forest);
        if (data.getInt(key("Scout", forest)) == 1) scout(p, forest);
    }

    private static String key(String event, HiddenForests.Forest forest) {
        return "Forest" + event + "_" + Long.toUnsignedString(forest.key);
    }

    private static void prisoner(ServerPlayer p, HiddenForests.Forest forest) {
        int[] tree = forest.trails().place(P_HOLLOW_TOWER);
        if (tree == null || Math.hypot(tree[0] - p.getX(), tree[1] - p.getZ()) > 15 || hasActor(p, HELD)) return;
        ServerLevel level = p.serverLevel();
        BlockPos trunk = ForestStory.generatedSurface(level, tree[0], tree[1]);
        if (!level.isLoaded(trunk) || !level.getBlockState(trunk).is(net.minecraft.tags.BlockTags.LOGS)
                || !level.getBlockState(trunk.offset(0, 1, 3)).is(Blocks.MANGROVE_ROOTS)) return;
        BlockPos spot = trunk.offset(1, 1, -1);
        if (!Apparitions.standable(level, spot)) return;
        LisovykEntity resident = Apparitions.at(level, spot, p, LisovykEntity.R_GATHER, LisovykModel.LOOK_PEASANT);
        if (resident == null) return;
        resident.site = HELD;
        resident.anchor = spot;
        resident.life = 5200;
        resident.setPoseId(LisovykModel.LOST);
        Deception.play(level, resident.position(), ForestContent.call, .95F, .87F);
        resident.say(p, "Ей! Я всередині! Щось заціпило корінням прохід!");
    }

    private static void scout(ServerPlayer p, HiddenForests.Forest forest) {
        int[] camp = forest.trails().place(P_HUNT_CAMP);
        if (camp == null) return;
        int[] hide = scoutPosition(camp);
        if (Math.hypot(hide[0] - p.getX(), hide[1] - p.getZ()) > 16 || hasActor(p, SCOUT)) return;
        var level = p.serverLevel();
        BlockPos spot = Apparitions.ground(level, hide[0], hide[1]);
        var actor = Apparitions.at(level, spot, p, LisovykEntity.R_LOST, LisovykModel.LOOK_HUNTER);
        if (actor == null) return;
        actor.site = SCOUT;
        actor.anchor = spot;
        actor.life = 5000;
        Deception.play(level, actor.position(), ForestContent.whistle, .8F, 1.1F);
    }

    private static int[] scoutPosition(int[] camp) { return new int[]{camp[0] + 21, camp[1] + 12}; }

    static int[] mapTarget(ServerPlayer p, HiddenForests.Forest forest) {
        int[] camp = forest.trails().place(P_HUNT_CAMP);
        if (camp == null || ForestStory.data(p).getInt(key("Scout", forest)) != 1) return null;
        if (!p.serverLevel().getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(26),
                actor -> SCOUT.equals(actor.site) && actor.role() == LisovykEntity.R_FOLLOW
                        && p.getUUID().equals(actor.subject)).isEmpty()) return camp;
        return scoutPosition(camp);
    }

    private static boolean hasActor(ServerPlayer p, String scene) {
        return !p.serverLevel().getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(65),
                actor -> scene.equals(actor.site) && p.getUUID().equals(actor.subject)).isEmpty();
    }

    static boolean startsHere(LisovykEntity actor) { return HELD.equals(actor.site); }

    static boolean talk(ServerPlayer p, LisovykEntity actor, ItemStack held) {
        boolean hostage = HELD.equals(actor.site);
        if (!hostage && !SCOUT.equals(actor.site)) return false;
        if (!p.getUUID().equals(actor.subject)) return true;
        var forest = Deception.forestAt(p.serverLevel(), actor.blockPosition());
        if (forest == null) return true;
        if (actor.role() == LisovykEntity.R_FOLLOW) {
            actor.say(p, "Іду за тобою. Покажи, куди ступати.");
            return true;
        }
        if (hostage) {
            boolean axe = held.getItem() instanceof AxeItem;
            ForestStory.show(p, actor, "Затриманий мандрівник", "Я заліз у дупло від дощу і ненароком відламав гілку над гніздом. Відтоді воно не випускає.",
                    List.of(new ForestStory.Opt("Залишити хліб дереву й попросити відпустити", () -> {
                        if (!ForestStory.pay(p, Items.BREAD, 1)) {
                            actor.say(p, "Хліба немає. Може, зможеш підважити корінь сокирою?");
                            return;
                        }
                        release(p, actor, forest, false);
                    }), new ForestStory.Opt("Підважити корінь", () -> {
                        if (!axe || !(p.getMainHandItem().getItem() instanceof AxeItem)) {
                            actor.say(p, "Для цього потрібна сокира в руці.");
                            return;
                        }
                        release(p, actor, forest, true);
                    }), ForestStory.bye("Зачекай тут")));
        } else {
            ForestStory.show(p, actor, "Загублений мисливець", "Свиснув, але мені відповів хтось із того боку, звідки я прийшов. Не хочу йти навмання. Покажеш дорогу до згаслого табору?",
                    List.of(new ForestStory.Opt("Ходімо до табору", () -> actor.setRole(LisovykEntity.R_FOLLOW)), ForestStory.bye("Повернуся")));
        }
        return true;
    }

    private static void release(ServerPlayer p, LisovykEntity actor, HiddenForests.Forest forest, boolean force) {
        var data = ForestStory.data(p);
        if (data.getBoolean(key("HollowHelp", forest))) return;
        data.putBoolean(key("HollowHelp", forest), true);
        int[] tree = forest.trails().place(P_HOLLOW_TOWER);
        if (tree != null) {
            BlockPos plug = ForestStory.generatedSurface(p.serverLevel(), tree[0], tree[1]).offset(0, 1, 3);
            if (p.serverLevel().getBlockState(plug).is(Blocks.MANGROVE_ROOTS)) p.serverLevel().removeBlock(plug, false);
            p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, plug.getX() + .5, plug.getY() + .5, plug.getZ() + .5, 12, .4, .4, .4, .02);
        }
        if (force) {
            if (!p.isCreative()) p.getMainHandItem().hurtAndBreak(1, p, player -> player.broadcastBreakEvent(InteractionHand.MAIN_HAND));
            ForestMemory.get(p.server).hostility(p.getUUID(), forest.key, 11);
            Apparitions.stare(p, forest);
        } else ForestMemory.get(p.server).favor(p.getUUID(), forest.key, 12);
        ForestStory.give(p, ForestItems.resin.getDefaultInstance());
        actor.say(p, "Коріння відпустило. Цього дерева я вдруге не зачеплю.");
        actor.leave();
    }

    static boolean escort(ServerLevel level, LisovykEntity actor, ServerPlayer p) {
        if (!SCOUT.equals(actor.site)) return false;
        if (p == null || !p.getUUID().equals(actor.subject)) return true;
        var forest = Deception.forestAt(level, p.blockPosition());
        int[] camp = forest == null ? null : forest.trails().place(P_HUNT_CAMP);
        if (camp != null && Math.hypot(actor.getX() - camp[0], actor.getZ() - camp[1]) < 6.5) {
            var data = ForestStory.data(p);
            if (data.getInt(key("Scout", forest)) == 1) {
                data.putInt(key("Scout", forest), 2);
                ForestMemory.get(p.server).favor(p.getUUID(), forest.key, 12);
                ForestStory.give(p, new ItemStack(Items.EMERALD, 2));
                actor.say(p, "Це моє вогнище! Тепер і зворотне узлісся знаю.");
            }
            actor.leave();
        } else if (actor.timer % 12 == 0 && actor.distanceTo(p) > 2.6) actor.moveTo(p.position(), .9);
        return true;
    }

    @SubscribeEvent
    public static void wake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var data = ForestStory.data(p);
        if (!data.contains(SLEEP_START)) return;
        long began = data.getLong(SLEEP_START), id = data.getLong(SLEEP_FOREST);
        data.remove(SLEEP_START);
        data.remove(SLEEP_FOREST);
        var level = p.serverLevel();
        var forest = Deception.forestAt(level, p.blockPosition());
        if (forest == null || forest.key != id || level.getGameTime() - began < 40 || data.getBoolean(key("Night", forest))) return;
        data.putBoolean(key("Night", forest), true);
        Deception.schedule(p, 12, () -> {
            if (p.serverLevel() != level || Deception.forestAt(level, p.blockPosition()) != forest) return;
            Apparitions.giantSteps(p);
            Apparitions.eyes(level, p, 1);
            p.displayClientMessage(Component.literal("Щось велике пройшло повз ліжко, поки ти спав. На траві лишилися сліди."), true);
        });
    }

    @SubscribeEvent
    public static void rightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        var level = p.serverLevel();
        var forest = Deception.forestAt(level, event.getPos());
        if (forest == null) return;
        if (Deception.nearPlace(forest, P_HUNT_CAMP, p, 11) && level.getBlockState(event.getPos()).is(Blocks.CAMPFIRE)) {
            var data = ForestStory.data(p);
            int[] camp = forest.trails().place(P_HUNT_CAMP);
            if (data.getInt(key("Scout", forest)) != 0 || !event.getPos().equals(ForestStory.generatedSurface(level, camp[0], camp[1]).offset(0, 1, 1))) return;
            data.putInt(key("Scout", forest), 1);
            int[] hide = scoutPosition(camp);
            p.displayClientMessage(Component.literal("Від згаслого вогнища видно сліди до " + hide[0] + ", " + hide[1] + "."), true);
        } else if (Deception.nearPlace(forest, P_CURSED, p, 12)) cleanse(event, p, forest);
        else if (p.getMainHandItem().isEmpty() && level.isNight() && level.getBlockState(event.getPos()).is(Blocks.OAK_LOG)) {
            BlockPos stump = event.getPos();
            if (!forest.trails().places.stream().anyMatch(place -> place[2] == P_ENTRANCE && place[0] + 2 == stump.getX()
                    && place[1] == stump.getZ() && ForestStory.generatedSurface(level, stump.getX(), stump.getZ()).above().equals(stump))) return;
            if (ForestEdits.set(level, stump, Blocks.OAK_LOG.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, net.minecraft.core.Direction.Axis.X), 160)) {
                Vec3 at = Vec3.atCenterOf(stump);
                Deception.play(level, at, ForestContent.creak, .85F, .66F);
                level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, at.x, at.y + .4, at.z, 9, .3, .5, .3, .015);
            }
        }
    }

    private static void cleanse(PlayerInteractEvent.RightClickBlock event, ServerPlayer p, HiddenForests.Forest forest) {
        int[] site = forest.trails().place(P_CURSED);
        var level = p.serverLevel();
        BlockPos altar = ForestStory.generatedSurface(level, site[0], site[1]).above();
        if (!event.getPos().equals(altar) || !level.getBlockState(altar).is(Blocks.CRYING_OBSIDIAN)) return;
        if (!p.getMainHandItem().is(Items.HONEY_BOTTLE)) {
            p.displayClientMessage(Component.literal("Камінь тягне в себе сирість. Тут бракує меду, щоб розбудити землю."), true);
            return;
        }
        if (!p.isCreative()) {
            p.getMainHandItem().shrink(1);
            ForestStory.give(p, Items.GLASS_BOTTLE.getDefaultInstance());
        }
        level.setBlock(altar, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > 18) continue;
                BlockPos floor = altar.offset(dx, -1, dz);
                if (!level.getBlockState(floor).is(Blocks.COARSE_DIRT)) continue;
                level.setBlock(floor, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
                if (level.getBlockState(floor.above()).isAir() && (dx + dz) % 3 == 0)
                    level.setBlock(floor.above(), Blocks.FERN.defaultBlockState(), 2);
            }
        ForestMemory.get(p.server).favor(p.getUUID(), forest.key, 13);
        Deception.play(level, Vec3.atCenterOf(altar), SoundEvents.ALLAY_AMBIENT_WITH_ITEM, .85F, .7F);
        p.displayClientMessage(Component.literal("Мох повернувся. Навколо знову чути життя."), true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static void atmosphere(ServerPlayer p, HiddenForests.Forest forest) {
        var level = p.serverLevel();
        for (int[] place : forest.trails().places) {
            double distance = Math.hypot(place[0] - p.getX(), place[1] - p.getZ());
            if (distance > 22) continue;
            boolean flies = level.isNight() && (place[2] == P_BOG || place[2] == P_FUNGUS || place[2] == P_REFLECTION
                    || place[2] == P_DREAM_GLADE || place[2] == P_SAFE_GLADE);
            boolean hollow = (level.isRaining() || level.isNight()) && (place[2] == P_HOLLOW || place[2] == P_ROOT_HIDE || place[2] == P_ROOT_NEST);
            if (!flies && !hollow) continue;
            if (flies) {
                for (int i = 0; i < 3; i++) {
                    BlockPos spot = Apparitions.ground(level, place[0] + p.getRandom().nextInt(12) - 6, place[1] + p.getRandom().nextInt(12) - 6);
                    if (spot != null)
                        level.sendParticles(p, ParticleTypes.WAX_ON, false, spot.getX() + .5, spot.getY() + .55,
                                spot.getZ() + .5, 2, .7, .45, .7, .01);
                }
            }
            if (hollow) {
                BlockPos mouth = Apparitions.ground(level, place[0], place[1] + (place[2] == P_HOLLOW ? 6 : 3));
                if (mouth != null)
                    level.sendParticles(p, ParticleTypes.CLOUD, false, mouth.getX() + .5, mouth.getY() + .23, mouth.getZ() + .5, 2, .8, .08, .46, .007);
            }
            break;
        }
    }
}
