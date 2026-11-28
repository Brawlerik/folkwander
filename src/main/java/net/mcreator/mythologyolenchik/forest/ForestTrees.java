package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.mcreator.mythologyolenchik.forest.ForestItems.BarkFaceBlock.KIND;
import static net.mcreator.mythologyolenchik.forest.ForestItems.BarkFaceBlock.QUIET;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/**
 * Живі дерева. Кожен рід має своє обличчя, свою вдачу і своє прохання:
 * <ul>
 * <li>Спостерігач — стежить очима; коли вже вислухав тебе, просить посадити деревце там, куди він дивиться;</li>
 * <li>Крикун — під лобом у нього вбитий залізний клин; його треба розхитати й вирвати сокирою (тричі);</li>
 * <li>Шептун — загадує загадку, відповідь на яку треба принести в руці;</li>
 * <li>Плакуче — з рани від сокири течуть смоляні сльози; рану замазують глиною, а потім перев'язують мохом;</li>
 * <li>Сторож — не пускає далі без гостинця, а впертого гостя хльоскає корінням;</li>
 * <li>Багатолике — три обличчя на одному стовбурі; справжнє (найстарше) спить, і торкнутися треба саме його;</li>
 * <li>Пожирач — дерево-паща біля самого кореня: підтягує корінням, ковтає, жує і випльовує; його можна
 * приспати навіки, якщо вистачить духу рубати.</li>
 * </ul>
 * Старі блоки-обличчя (з раніше згенерованих світів) самі перетворюються на ці живі обличчя.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestTrees {
    public enum Kind implements StringRepresentable {
        OBSERVER, SCREAM, WHISPER, WEEP, GUARD, MANY, MAW;

        @Override public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private ForestTrees() {}

    // ================================================================ загадки шептуна (відповідь приносять у руці)

    private record Riddle(String text, String answer, Item... items) {}

    private static final Riddle[] RIDDLES = {
            new Riddle("Сидить дівча в коморі, а коса надворі.", "морква", Items.CARROT),
            new Riddle("Під землею птиця кубло звила, яєць нанесла.", "картопля", Items.POTATO),
            new Riddle("Золоте решето чорних хаток повне.", "соняшник", Items.SUNFLOWER),
            new Riddle("Взимку і влітку одним кольором.", "ялинка", Items.SPRUCE_SAPLING),
            new Riddle("Стоїть пан у червоному жупані: хто не йде — уклониться.", "гриб", Items.RED_MUSHROOM, Items.BROWN_MUSHROOM),
            new Riddle("Без вікон, без дверей, повна хата людей.", "гарбуз", Items.PUMPKIN, Items.CARVED_PUMPKIN),
            new Riddle("Хто рано встає, голосно співає, дітям спати не дає? Принеси, що від нього лишилось.", "пір'я півня", Items.FEATHER),
            new Riddle("Біле поле, чорне насіння: хто його сіє, той розуміє.", "аркуш паперу", Items.PAPER, Items.BOOK),
            new Riddle("Влітку сірий, взимку білий, по лісі скаче. Принеси його шубку.", "заяча шкурка", Items.RABBIT_HIDE),
            new Riddle("Маленьке, кругленьке, а за хвостик не піднімеш.", "клубок ниток", Items.STRING),
    };

    // ================================================================ поведінка

    static void think(ForestFace face) {
        if (face.tickCount % 5 != 0) return;
        ServerLevel level = (ServerLevel) face.level();
        Vec3 center = face.position().add(0, face.maw() ? 1.2 : 1, 0);
        ServerPlayer nearest = null;
        double best = 18 * 18;
        for (ServerPlayer player : level.players()) {
            double d = player.distanceToSqr(center);
            if (!player.isSpectator() && d < best) {
                nearest = player;
                best = d;
            }
        }
        double dist = Math.sqrt(best);
        int before = face.mood();
        if (face.cooldown > 0) face.cooldown -= 5;
        if (nearest == null) {
            face.look(null);
            face.mood(ForestFace.SLEEP);
            return;
        }
        face.look(nearest);
        if (face.has(ForestFace.F_QUIET)) {
            face.mood(dist < 7 ? ForestFace.CONTENT : ForestFace.SLEEP);
            return;
        }
        boolean night = level.isNight();
        Kind kind = face.kind();
        int mood = ForestFace.SLEEP;
        switch (kind) {
            case OBSERVER -> {
                boolean cut = recentCut(nearest, level);
                if (face.has(ForestFace.F_WANDER) ? dist < 26 : dist < 12 || cut) mood = cut ? ForestFace.ANGRY : ForestFace.AWAKE;
                if (face.has(ForestFace.F_QUEST) && face.tickCount % 40 == 0 && dist < 16 && saplingPlanted(level, face))
                    finish(nearest, face, new ItemStack(ForestItems.resin, 2),
                            "Спостерігач довго дивиться на деревце. «Тепер я бачу далі». Із кори виступає смола.");
            }
            case SCREAM -> {
                if (!face.has(ForestFace.F_WEDGE_OUT) && dist < 11) {
                    mood = ForestFace.AWAKE;
                    if (face.cooldown <= 0) {
                        face.cooldown = 140 + level.random.nextInt(80);
                        scream(level, face, nearest);
                    }
                }
            }
            case WHISPER -> {
                if (dist < (night ? 12 : 9)) {
                    mood = ForestFace.AWAKE;
                    if (before == ForestFace.SLEEP) {
                        face.talkFor(30);
                        nearest.displayClientMessage(Component.literal("«Ш-ш-ш… " + nearest.getName().getString()
                                + ", підійди. Я знаю загадку»."), true);
                    }
                }
            }
            case WEEP -> {
                if (dist < (night ? 13 : 10)) {
                    mood = ForestFace.AWAKE;
                    int why = weepWhy(face);
                    Vec3 out = Vec3.atLowerCornerOf(face.side().getNormal());
                    Vec3 eye = face.position().add(0, .95, 0).add(rightOf(face).scale(level.random.nextBoolean() ? .18 : -.18)).add(out.scale(.12));
                    switch (why) {
                        case 1 -> { // сестра: ридання поштовхами — сльози частіше, з паузами
                            if (face.tickCount % 40 < 18 && face.tickCount % 6 == 0)
                                level.sendParticles(ParticleTypes.DRIPPING_HONEY, eye.x, eye.y, eye.z, 1, .02, .01, .02, 0);
                        }
                        case 2 -> { // пісня: тихі сльози й пелюстки, що опадають з крони
                            if (face.tickCount % 26 == 0)
                                level.sendParticles(ParticleTypes.DRIPPING_WATER, eye.x, eye.y, eye.z, 1, .02, .01, .02, 0);
                            if (face.tickCount % 11 == 0)
                                level.sendParticles(ParticleTypes.CHERRY_LEAVES, face.getX() + out.x * .6, face.getY() + 3.2, face.getZ() + out.z * .6, 1, .9, .3, .9, 0);
                        }
                        case 3 -> { // спрага: сліз нема — кора сиплеться порохом
                            if (face.tickCount % 9 == 0) {
                                Vec3 m = face.position().add(0, .45, 0).add(out.scale(.2));
                                level.sendParticles(ParticleTypes.WHITE_ASH, m.x, m.y, m.z, 3, .25, .35, .25, .01);
                            }
                        }
                        default -> {
                            if (face.tickCount % 15 == 0)
                                level.sendParticles(ParticleTypes.DRIPPING_HONEY, eye.x, eye.y, eye.z, 1, .02, .01, .02, 0);
                        }
                    }
                    if (face.cooldown <= 0) {
                        face.cooldown = why == 1 ? 140 : 200;
                        switch (why) {
                            case 1 -> Deception.play(level, center, SoundEvents.WOOD_BREAK, .5F, .5F);
                            case 2 -> Deception.play(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, .55F, .55F);
                            case 3 -> Deception.play(level, center, SoundEvents.BAMBOO_WOOD_BREAK, .7F, .45F);
                            default -> Deception.play(level, center, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, .9F, .6F);
                        }
                    }
                }
            }
            case GUARD -> {
                if (dist < 13) mood = ForestFace.AWAKE;
                if (dist < 6.5 && !ForestStory.blessed(nearest) && !nearest.isCreative()) {
                    mood = ForestFace.ANGRY;
                    if (face.cooldown <= 0) {
                        face.cooldown = 160;
                        if (face.progress++ == 0) {
                            face.talkFor(50);
                            Deception.play(level, center, ForestContent.growl, 1.2F, .62F);
                            nearest.displayClientMessage(Component.literal("Дерево-сторож: «Далі — ні кроку без гостинця»."), true);
                        } else guardRoots(level, face, nearest);
                    }
                }
            }
            case MANY -> {
                if (dist < (night ? 13 : 10)) mood = ForestFace.AWAKE;
                if (before == ForestFace.SLEEP && mood == ForestFace.AWAKE) {
                    face.talkFor(40);
                    Deception.play(level, center, ForestContent.laugh, .7F, .96F);
                }
            }
            case MAW -> {
                if (nearest.isCreative()) {
                    mood = dist < 12 ? ForestFace.AWAKE : ForestFace.SLEEP;
                    break;
                }
                if (dist < 7.5) {
                    mood = ForestFace.ANGRY;
                    Vec3 mouth = mouth(face);
                    if (nearest.position().distanceTo(mouth) < 1.5 && !SWALLOWED.containsKey(nearest.getUUID()))
                        swallow(nearest, face);
                    else if (face.cooldown <= 0) {
                        face.cooldown = 70;
                        ForestRoots.grip(nearest, 60, 1, mouth);
                        Deception.play(level, center, ForestContent.growl, 1.3F, .45F);
                        if (ForestRoots.lashesNear(level, face.position(), 6) < 2) {
                            BlockPos g = Deception.surface(level, Mth.floor(face.getX() + rightOf(face).x * 2), Mth.floor(face.getZ() + rightOf(face).z * 2));
                            ForestRoots.lash(level, g, 2, 160);
                        }
                    }
                } else if (dist < 12) mood = ForestFace.AWAKE;
            }
        }
        face.mood(mood);
        if (before == ForestFace.SLEEP && mood != ForestFace.SLEEP) wake(level, face, nearest);
    }

    private static boolean recentCut(ServerPlayer player, ServerLevel level) {
        var walker = Deception.walker(player);
        return walker != null && walker.lastForestCut > 0 && walker.lastForestCut + 160 > level.getGameTime();
    }

    static Vec3 rightOf(ForestFace face) {
        Direction s = face.side();
        return new Vec3(-s.getStepZ(), 0, s.getStepX());
    }

    static Vec3 mouth(ForestFace face) {
        return face.front(.6).add(0, .1, 0);
    }

    private static void wake(ServerLevel level, ForestFace face, ServerPlayer player) {
        Vec3 center = face.position().add(0, 1, 0);
        switch (face.kind()) {
            case OBSERVER -> Deception.play(level, center, recentCut(player, level) ? ForestContent.growl : ForestContent.creak,
                    recentCut(player, level) ? .96F : .55F, .65F);
            case SCREAM -> { }
            case WHISPER -> Deception.play(level, center, ForestContent.hush, .7F, .9F);
            case WEEP -> Deception.play(level, center, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, .9F, .72F);
            case GUARD -> Deception.play(level, center, ForestContent.creak, 1.1F, .5F);
            case MANY -> { }
            case MAW -> Deception.play(level, center, ForestContent.growl, 1.4F, .4F);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(face.anchor())),
                face.getX(), face.getY() + 1, face.getZ(), 12, .25, .35, .25, .02);
    }

    private static void scream(ServerLevel level, ForestFace face, ServerPlayer player) {
        Vec3 center = face.position().add(0, 1, 0);
        face.talkFor(45);
        Deception.play(level, center, ForestContent.call, 1.95F, .55F);
        ForestWildlife.startle(level, center);
        for (Animal animal : level.getEntitiesOfClass(Animal.class, new AABB(face.blockPosition()).inflate(13))) {
            Vec3 escape = animal.position().subtract(center).multiply(1, 0, 1).normalize().scale(9);
            animal.getNavigation().moveTo(animal.getX() + escape.x, animal.getY(), animal.getZ() + escape.z, 1.55);
        }
        if (level.getRandom().nextInt(4) == 0)
            Apparitions.spawnUnseen(level, player, 9, 18, LisovykEntity.R_PEEK, Apparitions.lookFor(Deception.forestAt(level, face.blockPosition())));
    }

    private static void guardRoots(ServerLevel level, ForestFace face, ServerPlayer player) {
        Deception.play(level, face.position().add(0, 1, 0), ForestContent.growl, 1.2F, .55F);
        if (ForestRoots.lashesNear(level, player.position(), 8) >= 3) return;
        Vec3 toPlayer = player.position().subtract(face.position()).multiply(1, 0, 1);
        Vec3 side = new Vec3(-toPlayer.z, 0, toPlayer.x).normalize();
        for (int s : new int[]{-1, 1}) {
            Vec3 at = player.position().subtract(toPlayer.normalize().scale(1.2)).add(side.scale(1.8 * s));
            BlockPos g = Deception.surface(level, Mth.floor(at.x), Mth.floor(at.z));
            if (Math.abs(g.getY() - player.getBlockY()) < 3) ForestRoots.lash(level, g, 1, 140);
        }
    }

    private static boolean saplingPlanted(ServerLevel level, ForestFace face) {
        Vec3 c = face.front(5);
        BlockPos base = BlockPos.containing(c);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-4, -3, -4), base.offset(4, 3, 4)))
            if (level.getBlockState(p).is(BlockTags.SAPLINGS)) return true;
        return false;
    }

    // ================================================================ удари

    static void struck(ServerPlayer player, ForestFace face) {
        ServerLevel level = player.serverLevel();
        var forest = Deception.forestAt(level, face.anchor());
        Swallow sw = SWALLOWED.get(player.getUUID());
        if (sw != null && sw.face == face.getId()) {
            if (++sw.hits >= 3) spit(player, face, true);
            else Deception.play(level, face.position().add(0, 1, 0), ForestContent.growl, 1F, .7F);
            return;
        }
        if (face.has(ForestFace.F_QUIET)) return;
        switch (face.kind()) {
            case MAW -> {
                if (player.getMainHandItem().getItem() instanceof AxeItem) {
                    face.extra(face.extra() + 1);
                    level.playSound(null, face.blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.HOSTILE, 1.2F, .6F);
                    player.getMainHandItem().hurtAndBreak(1, player, p -> p.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
                    if (face.extra() >= 10) {
                        face.flag(ForestFace.F_QUIET, true);
                        face.mood(ForestFace.SLEEP);
                        Deception.play(level, face.position().add(0, 1, 0), ForestContent.creak, 1.6F, .4F);
                        Block.popResource(level, BlockPos.containing(face.front(.8)), new ItemStack(ForestItems.resin, 3));
                        Block.popResource(level, BlockPos.containing(face.front(.8)), new ItemStack(Items.BONE, 2 + level.random.nextInt(3)));
                        ForestPages.drop(level, face.front(1.2), ForestPages.SWALLOWED);
                        player.displayClientMessage(Component.literal("Паща заклякла. Із глибини дупла видно чужі кістки й пожмаканий аркуш."), true);
                        return;
                    }
                }
                face.cooldown = 0;
            }
            case GUARD -> {
                var walker = Deception.walker(player);
                if (walker != null && walker.treeWarningUntil > level.getGameTime()) return;
                if (walker != null) walker.treeWarningUntil = level.getGameTime() + 200;
                if (forest != null) ForestMemory.get(player.server).hostility(player.getUUID(), forest.key, 4);
                guardRoots(level, face, player);
                ForestRoots.grip(player, 60, 1, face.front(.5));
                Apparitions.spawnUnseen(level, player, 8, 16, LisovykEntity.R_STARE, Apparitions.lookFor(forest));
            }
            default -> {
                face.mood(ForestFace.ANGRY);
                face.cooldown = 100;
                Deception.play(level, face.position().add(0, 1, 0), ForestContent.growl, .9F, .7F);
                if (forest != null) ForestMemory.get(player.server).hostility(player.getUUID(), forest.key, 2);
                if (level.random.nextInt(3) == 0) ForestRoots.creep(player, 1);
            }
        }
    }

    // ================================================================ розмови й завдання

    static void interact(ServerPlayer player, ForestFace face, Vec3 hit) {
        Kind kind = face.kind();
        BlockPos pos = face.anchor();
        ServerLevel level = player.serverLevel();
        if (player.isShiftKeyDown() && ForestCouncil.trial(player, pos, kind)) return;
        var forest = Deception.forestAt(level, pos);
        if (face.has(ForestFace.F_QUIET)) {
            if (kind == Kind.OBSERVER && forest != null && !ForestMemory.get(player.server).of(player.getUUID(), forest.key).has(ForestMemory.ANSWERED)) {
                ForestStory.treeTalk(player, pos);
                return;
            }
            face.talkFor(20);
            player.displayClientMessage(Component.literal(kind == Kind.MAW ? "Паща застигла, мов дупло. Живого в ній більше нема."
                    : "Дерево тихо шелестить і задоволено мружиться."), true);
            return;
        }
        if (forest == null) return;
        face.talkFor(60);
        ItemStack held = player.getMainHandItem();
        switch (kind) {
            case OBSERVER -> {
                if (!ForestMemory.get(player.server).of(player.getUUID(), forest.key).has(ForestMemory.ANSWERED)) {
                    ForestStory.treeTalk(player, pos);
                    return;
                }
                if (!face.has(ForestFace.F_QUEST))
                    ForestStory.show(player, null, "Дерево-спостерігач",
                            "Я бачу всю цю галявину, та за мною — порожньо. Мої жолуді гниють у тіні. Посади деревце отам, куди я дивлюся, — і я віддячу.",
                            List.of(new ForestStory.Opt("Посаджу", () -> face.flag(ForestFace.F_QUEST, true)), ForestStory.bye("Не зараз")));
                else player.displayClientMessage(Component.literal("Спостерігач дивиться перед собою: «Туди. Будь-яке деревце»."), true);
            }
            case SCREAM -> {
                if (held.getItem() instanceof AxeItem) {
                    face.progress++;
                    level.playSound(null, face.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1F, .6F + face.progress * .1F);
                    level.sendParticles(ParticleTypes.CRIT, face.getX(), face.getY() + 1.35, face.getZ(), 8, .15, .1, .15, .1);
                    if (!player.getAbilities().instabuild) held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
                    if (face.progress < 3) {
                        scream(level, face, player);
                        player.displayClientMessage(Component.literal("Клин подається… (" + face.progress + "/3)"), true);
                        return;
                    }
                    face.flag(ForestFace.F_WEDGE_OUT, true);
                    Block.popResource(level, BlockPos.containing(face.front(.7)), new ItemStack(Items.IRON_NUGGET, 4));
                    finish(player, face, new ItemStack(ForestItems.resin, 2),
                            "Клин вилетів. Дерево зітхає: «Його вбив дроворуб, щоб я не росло. Тепер я засну»." );
                } else ForestStory.show(player, null, "Крикуче дерево",
                        "А-а-а! Залізо! Залізо в мені! Розхитай клин сокирою, вирви його — і я замовкну.",
                        List.of(ForestStory.bye("Оглянути клин")));
            }
            case WHISPER -> {
                Riddle r = RIDDLES[Math.floorMod(face.variant(), RIDDLES.length)];
                if (!held.isEmpty()) {
                    for (Item item : r.items())
                        if (held.is(item)) {
                            if (!player.getAbilities().instabuild) held.shrink(1);
                            finish(player, face, new ItemStack(level.random.nextBoolean() ? ForestItems.wildHoney : ForestItems.fernFlower),
                                    "«" + Character.toUpperCase(r.answer().charAt(0)) + r.answer().substring(1)
                                            + "! Відгадав». Шептун задоволено замовкає, а з дупла випадає дарунок.");
                            return;
                        }
                    Deception.play(level, face.position().add(0, 1, 0), ForestContent.laugh, .8F, .78F);
                    player.displayClientMessage(Component.literal("Шептун хихоче: «Ні-і, не те. Слухай ще раз»."), true);
                    return;
                }
                ForestStory.show(player, null, "Дерево-шептун", "Відгадай, що це, і принеси мені в руці:|«" + r.text() + "»",
                        List.of(ForestStory.bye("Подумати")));
            }
            case WEEP -> {
                int why = weepWhy(face);
                if (why != 0) {
                    weepOther(player, face, held, why);
                    return;
                }
                if (!face.has(ForestFace.F_CLAY)) {
                    if (held.is(Items.CLAY_BALL)) {
                        if (!player.getAbilities().instabuild) held.shrink(1);
                        face.flag(ForestFace.F_CLAY, true);
                        level.playSound(null, face.blockPosition(), SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 1F, .9F);
                        player.displayClientMessage(Component.literal("Ви замазали рану глиною. Тепер її треба перев'язати мохом."), true);
                    } else ForestStory.show(player, null, "Плакуче дерево",
                            "Мене рубали й покинули. Сік тече і не спиняється… Замаж рану глиною, а тоді перев'яжи мохом — тоді розкажу про того, хто ночував під моїм корінням.",
                            List.of(ForestStory.bye("Піти по глину")));
                } else if (held.is(ForestItems.healingMoss) || held.is(Items.MOSS_BLOCK) || held.is(Items.MOSS_CARPET)) {
                    if (!player.getAbilities().instabuild) held.shrink(1);
                    face.flag(ForestFace.F_MOSS, true);
                    finish(player, face, new ItemStack(ForestItems.wildHoney),
                            "Сльози висихають. «Тут ночував мандрівник. Він пішов за насічками на корі — і вийшов. Шукай насічки»." );
                } else player.displayClientMessage(Component.literal("Глина тримає, але рана ще відкрита. Потрібен мох."), true);
            }
            case GUARD -> {
                if (ForestStory.isGiftFood(held)) {
                    if (!player.getAbilities().instabuild) held.shrink(1);
                    for (ForestRoots r : level.getEntitiesOfClass(ForestRoots.class, face.getBoundingBox().inflate(10)))
                        if (r.mode() == ForestRoots.LASH) r.discard();
                    finish(player, face, ItemStack.EMPTY, "Сторож відводить корені: «Допоки шануєш цей гай — проходь»." );
                } else ForestStory.show(player, null, "Дерево-сторож",
                        "Я стережу цю стежку від тих, хто приходить лише брати. Маєш гостинець для лісу — хліб, мед, яйце?",
                        List.of(ForestStory.bye("Опустити руку")));
            }
            case MANY -> {
                int picked = manyIndex(face, hit);
                if (picked == face.extra()) {
                    finish(player, face, new ItemStack(ForestItems.forestGift),
                            "Найстарше обличчя розплющує очі: «Ти розрізнив нас». Інші замовкають.");
                } else {
                    Deception.play(level, face.position().add(0, 1, 0), ForestContent.laugh, 1F, .9F + level.random.nextFloat() * .2F);
                    player.displayClientMessage(Component.literal("Обличчя регочуть: «Не я! Не я! Шукай того, хто спить»." ), true);
                    ForestRoots.creep(player, 1);
                    face.extra((face.extra() + 1 + level.random.nextInt(2)) % 3);
                }
            }
            case MAW -> {
                ForestRoots.grip(player, 50, 1, mouth(face));
                player.displayClientMessage(Component.literal("Із дупла пахне прілим м'ясом. Щось там ворушиться."), true);
            }
        }
    }

    /** Чому плаче дерево: 0 — рана від сокири, 1 — зрубали сестру, 2 — дівчина перестала співати, 3 — спрага.
     *  Розпочате лікування рани не перемикає причину. Спільне для сервера й рендера. */
    public static int weepWhy(ForestFace face) {
        if (face.has(ForestFace.F_CLAY) || face.has(ForestFace.F_MOSS)) return 0;
        return Math.floorMod(face.variant() >> 9, 4);
    }

    private static void weepOther(ServerPlayer player, ForestFace face, ItemStack held, int why) {
        ServerLevel level = player.serverLevel();
        BlockPos root = face.anchor().below(face.maw() ? 0 : 1).relative(face.side());
        switch (why) {
            case 1 -> {
                if (held.is(ItemTags.SAPLINGS) && held.getItem() instanceof net.minecraft.world.item.BlockItem bi) {
                    BlockPos spot = null;
                    for (BlockPos q : BlockPos.betweenClosed(root.offset(-4, -2, -4), root.offset(4, 2, 4))) {
                        BlockState below = level.getBlockState(q.below());
                        if (level.getBlockState(q).isAir() && below.is(BlockTags.DIRT) && q.distSqr(root) > 4
                                && (spot == null || q.distSqr(root) < spot.distSqr(root))) spot = q.immutable();
                    }
                    if (spot == null) {
                        player.displayClientMessage(Component.literal("Біля коріння ніде посадити — нема вільної землі."), true);
                        return;
                    }
                    level.setBlock(spot, bi.getBlock().defaultBlockState(), 3);
                    if (!player.getAbilities().instabuild) held.shrink(1);
                    level.playSound(null, spot, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1F, .9F);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, spot.getX() + .5, spot.getY() + .4, spot.getZ() + .5, 8, .3, .3, .3, 0);
                    finish(player, face, new ItemStack(ForestItems.wildHoney),
                            "Дерево довго дивиться на паросток. «Ти виростеш і знов шумітимеш поруч»… Потім тихо: «Ті, що рубали, пішли на схід, до броду. Не ходи там сам»." );
                } else ForestStory.show(player, null, "Плакуче дерево",
                        "Тут стояла моя сестра. Ми двісті літ шуміли одне одному…|Її зрубали, а пень повезли на дошки. Тепер поруч порожньо, і вітер не має з ким говорити.|@Чим я можу зарадити?|Посади поруч паросток. Будь-який — ліс не перебирає.",
                        List.of(ForestStory.bye("Пошукати паросток")));
            }
            case 2 -> {
                if (held.is(ItemTags.SMALL_FLOWERS) && held.getItem() instanceof net.minecraft.world.item.BlockItem bi) {
                    BlockPos spot = level.getBlockState(root).isAir() && level.getBlockState(root.below()).is(BlockTags.DIRT) ? root : null;
                    if (spot == null)
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            BlockPos q = root.relative(d);
                            if (level.getBlockState(q).isAir() && level.getBlockState(q.below()).is(BlockTags.DIRT)) { spot = q; break; }
                        }
                    if (spot != null) level.setBlock(spot, bi.getBlock().defaultBlockState(), 3);
                    if (!player.getAbilities().instabuild) held.shrink(1);
                    level.playSound(null, face.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, .8F, 1.2F);
                    finish(player, face, new ItemStack(ForestItems.fernFlower),
                            "Повіки дерева тремтять, і з кори ледь чутно лунає мелодія — та сама. «Вона вийшла заміж за річку… Я тепер пам'ятатиму за двох». Під корінням щось блищить." );
                } else ForestStory.show(player, null, "Плакуче дерево",
                        "Щовесни під мною сиділа дівчина й співала. Плела вінки з того, що росло в моїй тіні.|Вже кілька весен її нема. Я забуваю пісню — пам'ятаю лише, як пахли квіти.|@Що тобі принести?|Квітку. Поклади до коріння, як вона клала. Може, згадаю.",
                        List.of(ForestStory.bye("Нарвати квітку")));
            }
            default -> {
                if (held.is(Items.WATER_BUCKET)) {
                    if (!player.getAbilities().instabuild) { held.shrink(1); ForestStory.give(player, new ItemStack(Items.BUCKET)); }
                    level.playSound(null, root, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1F, .8F);
                    level.sendParticles(ParticleTypes.SPLASH, root.getX() + .5, root.getY() + .2, root.getZ() + .5, 40, .6, .1, .6, .1);
                    level.sendParticles(ParticleTypes.FALLING_WATER, root.getX() + .5, root.getY() + .8, root.getZ() + .5, 12, .4, .2, .4, 0);
                    finish(player, face, new ItemStack(ForestItems.healingMoss),
                            "Дерево п'є так, що чути, як рипить коріння. «Джерело під пагорбом завалили каменем… Хтось не хоче, щоб ліс пив»." );
                } else ForestStory.show(player, null, "Плакуче дерево",
                        "П… пити…|Струмок, що біг під корінням, замовк ще навесні. Я плачу без сліз — нема чим.|@Я принесу води.|Відро. Вилий на коріння, не жалій.",
                        List.of(ForestStory.bye("Набрати води")));
            }
        }
    }

    /** Котре з трьох облич торкнули: 0 — верхнє, 1 — ліве нижнє, 2 — праве. */
    static int manyIndex(ForestFace face, Vec3 hit) {
        Vec3 r = rightOf(face);
        double lat = hit.x * r.x + hit.z * r.z, y = hit.y;
        double[][] spots = {{0, 1.9}, {-.25, .55}, {.27, 1.15}};
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            double d = (lat - spots[i][0]) * (lat - spots[i][0]) + (y - spots[i][1]) * (y - spots[i][1]);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return best;
    }

    private static void finish(ServerPlayer player, ForestFace face, ItemStack gift, String feedback) {
        ServerLevel level = player.serverLevel();
        face.flag(ForestFace.F_QUIET, true);
        face.mood(ForestFace.CONTENT);
        face.talkFor(50);
        Direction side = face.side();
        BlockPos plug = face.anchor().below(face.maw() ? 0 : 1).relative(side);
        boolean popped = false;
        if (level.getBlockState(plug).is(Blocks.MANGROVE_ROOTS)) {
            level.removeBlock(plug, false);
            if (!gift.isEmpty()) Block.popResource(level, plug, gift);
            popped = true;
        }
        if (!popped) ForestStory.give(player, gift);
        var forest = Deception.forestAt(level, face.anchor());
        if (forest != null) ForestMemory.get(player.server).favor(player.getUUID(), forest.key, 8);
        Deception.play(level, face.position().add(0, 1, 0), ForestContent.creak, .9F, 1.05F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, face.getX(), face.getY() + 1, face.getZ(), 12, .3, .45, .3, .01);
        player.displayClientMessage(Component.literal(feedback), true);
    }

    // ================================================================ пожирач: ковтає й жує

    private static final class Swallow {
        final int face;
        final long until;
        int hits;
        Swallow(int face, long until) { this.face = face; this.until = until; }
    }

    private static final Map<UUID, Swallow> SWALLOWED = new HashMap<>();

    private static void swallow(ServerPlayer player, ForestFace face) {
        ServerLevel level = player.serverLevel();
        SWALLOWED.put(player.getUUID(), new Swallow(face.getId(), level.getGameTime() + 80));
        face.talkFor(80);
        level.playSound(null, face.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 1.6F, .4F);
        Deception.play(level, face.position().add(0, 1, 0), ForestContent.growl, 1.6F, .35F);
        player.displayClientMessage(Component.literal("Паща змикається довкола вас! Бийте зсередини!"), true);
    }

    private static void spit(ServerPlayer player, ForestFace face, boolean fought) {
        SWALLOWED.remove(player.getUUID());
        ServerLevel level = player.serverLevel();
        player.removeEffect(MobEffects.BLINDNESS);
        player.removeEffect(MobEffects.DARKNESS);
        player.removeEffect(MobEffects.CONFUSION);
        Vec3 out = Vec3.atLowerCornerOf(face.side().getNormal());
        player.push(out.x * 1.3, .45, out.z * 1.3);
        player.hurtMarked = true;
        face.cooldown = 160;
        level.playSound(null, face.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.2F, .5F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()),
                player.getX(), player.getY() + 1, player.getZ(), 30, .4, .5, .4, .2);
        player.displayClientMessage(Component.literal(fought ? "Ви вирвалися з пащі, обдерті й липкі від соку."
                : "Дерево виплюнуло вас — певно, гіркий."), true);
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || SWALLOWED.isEmpty()) return;
        Swallow sw = SWALLOWED.get(player.getUUID());
        if (sw == null) return;
        ServerLevel level = player.serverLevel();
        if (!(level.getEntity(sw.face) instanceof ForestFace face) || !player.isAlive() || face.has(ForestFace.F_QUIET)) {
            SWALLOWED.remove(player.getUUID());
            return;
        }
        long now = level.getGameTime();
        if (now >= sw.until || player.getHealth() < 5) {
            spit(player, face, false);
            return;
        }
        Vec3 mouth = mouth(face).add(Vec3.atLowerCornerOf(face.side().getNormal()).scale(-.25));
        Vec3 to = mouth.subtract(player.position());
        player.setDeltaMovement(to.scale(.35));
        player.hurtMarked = true;
        player.fallDistance = 0;
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 30, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0, false, false, false));
        face.mood(ForestFace.ANGRY);
        if ((now - sw.until) % 16 == 0) {
            player.hurt(player.damageSources().magic(), 1.5F);
            level.playSound(null, face.blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.HOSTILE, 1F, .5F + level.random.nextFloat() * .2F);
            level.playSound(null, face.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 1F, .45F);
        }
    }

    // ================================================================ поява живих дерев довкола

    /** Час від часу в середніх і глибоких частинах лісу на стовбурах біля стежок проступають обличчя. */
    static void populate(ServerPlayer player, HiddenForests.Forest forest) {
        ServerLevel level = player.serverLevel();
        int zone = forest.zone(player.getX(), player.getZ());
        if (zone < HiddenForests.MIDDLE || player.tickCount % 100 != 0) return;
        int cx = Mth.floor(player.getX() / 36), cz = Mth.floor(player.getZ() / 36);
        long h = forest.key * 31 + cx * 73856093L ^ cz * 19349663L;
        int roll = (int) Math.floorMod(h, 7);
        if (roll > (zone >= HiddenForests.DEEP ? 3 : 1)) return;
        if (!level.getEntitiesOfClass(ForestFace.class, player.getBoundingBox().inflate(34)).isEmpty()) return;
        BlockPos trunk = Apparitions.trunkNear(level, player, 9, 22);
        if (trunk == null) return;
        boolean maw = zone >= HiddenForests.DEEP && Math.floorMod(h >> 5, 4) == 0;
        while (level.getBlockState(trunk.below()).is(BlockTags.LOGS) && trunk.getY() > level.getMinBuildHeight()) trunk = trunk.below();
        if (!maw) trunk = trunk.above();
        if (!level.getBlockState(trunk).is(BlockTags.LOGS)) return;
        Direction side = sideToward(level, trunk, player.position(), maw);
        if (side == null || !Deception.unseen(player, trunk, Deception.fogFor(player))) return;
        Kind[] pool = {Kind.OBSERVER, Kind.WHISPER, Kind.WEEP, Kind.SCREAM, Kind.GUARD, Kind.MANY, Kind.OBSERVER, Kind.WHISPER};
        Kind kind = maw ? Kind.MAW : pool[(int) Math.floorMod(h >> 9, pool.length)];
        ForestFace.attach(level, trunk, side, kind, 0);
    }

    static Direction sideToward(ServerLevel level, BlockPos trunk, Vec3 toward, boolean ground) {
        Direction best = null;
        double score = -9;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos front = trunk.relative(d);
            if (!level.getBlockState(front).canBeReplaced() || !level.getBlockState(front.above()).canBeReplaced()) continue;
            if (ground && !level.getBlockState(front.below()).isFaceSturdy(level, front.below(), Direction.UP)) continue;
            Vec3 to = toward.subtract(Vec3.atCenterOf(trunk)).multiply(1, 0, 1).normalize();
            double s = to.x * d.getStepX() + to.z * d.getStepZ();
            if (s > score) {
                score = s;
                best = d;
            }
        }
        return best;
    }

    // ================================================================ старі блоки-обличчя → живі обличчя

    private static final ArrayDeque<Object[]> PENDING = new ArrayDeque<>();

    /** Виклик із ForestScenery: блок-обличчя, яке гравець ось-ось побачить, перетворюємо одразу. */
    static void observe(ServerPlayer viewer, BlockPos pos, BlockState state) {
        convert(viewer.serverLevel(), pos, state);
    }

    @SubscribeEvent
    public static void chunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk) || ForestItems.barkFace == null) return;
        for (LevelChunkSection section : chunk.getSections())
            if (!section.hasOnlyAir() && section.maybeHas(s -> s.is(ForestItems.barkFace))) {
                synchronized (PENDING) {
                    PENDING.add(new Object[]{level, chunk.getPos()});
                }
                return;
            }
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (int n = 0; n < 2; n++) {
            Object[] job;
            synchronized (PENDING) {
                job = PENDING.poll();
            }
            if (job == null) return;
            ServerLevel level = (ServerLevel) job[0];
            ChunkPos cp = (ChunkPos) job[1];
            if (!level.hasChunk(cp.x, cp.z)) continue;
            LevelChunk chunk = level.getChunk(cp.x, cp.z);
            List<BlockPos> found = new ArrayList<>();
            LevelChunkSection[] sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                LevelChunkSection section = sections[i];
                if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(ForestItems.barkFace))) continue;
                int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
                for (int y = 0; y < 16; y++)
                    for (int z = 0; z < 16; z++)
                        for (int x = 0; x < 16; x++)
                            if (section.getBlockState(x, y, z).is(ForestItems.barkFace))
                                found.add(new BlockPos(cp.getMinBlockX() + x, baseY + y, cp.getMinBlockZ() + z));
            }
            for (BlockPos pos : found) convert(level, pos, level.getBlockState(pos));
        }
    }

    private static void convert(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(ForestItems.barkFace)) return;
        BlockState wood = Blocks.SPRUCE_LOG.defaultBlockState();
        for (BlockPos n : new BlockPos[]{pos.below(), pos.above(), pos.relative(state.getValue(FACING).getOpposite())}) {
            BlockState s = level.getBlockState(n);
            if (s.is(BlockTags.LOGS) && !s.is(ForestItems.barkFace)) {
                wood = s;
                break;
            }
        }
        if (ForestEdits.edited(pos)) {
            ForestEdits.restoreNow(level, pos);
            return;
        }
        level.setBlock(pos, wood, 2);
        Kind kind = state.getValue(KIND);
        int flags = state.getValue(QUIET) ? ForestFace.F_QUIET : 0;
        ForestFace.attach(level, pos, state.getValue(FACING), kind, flags);
    }

    /** Чи стоїть на цьому стовбурі живе обличчя (для перевірок ради). */
    static boolean isFace(ServerLevel level, BlockPos trunk) {
        return !level.getEntitiesOfClass(ForestFace.class, new AABB(trunk).inflate(1.5), f -> f.anchor().equals(trunk)).isEmpty();
    }
}
