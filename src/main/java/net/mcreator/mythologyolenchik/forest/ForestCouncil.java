package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayList;
import java.util.List;
import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.P_ASSEMBLY;

final class ForestCouncil extends SavedData {
    private static final String MEMBER = "council_member", CAPTIVE = "council_captive";
    private static final String TRIALS = "ForestTreeTrials";
    private long verdictDay = -1;
    private int verdict;
    private int restoration;
    private long growsAt;

    static ForestCouncil of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(ForestCouncil::load, ForestCouncil::new, "mythology_olenchik_council");
    }

    private static ForestCouncil load(CompoundTag tag) {
        var council = new ForestCouncil();
        council.verdictDay = tag.contains("VerdictDay") ? tag.getLong("VerdictDay") : -1;
        council.verdict = tag.getInt("Verdict");
        council.restoration = tag.getInt("Restoration");
        council.growsAt = tag.getLong("GrowsAt");
        return council;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putLong("VerdictDay", verdictDay);
        tag.putInt("Verdict", verdict);
        tag.putInt("Restoration", restoration);
        tag.putLong("GrowsAt", growsAt);
        return tag;
    }

    int restoration() { return restoration; }
    long growsAt() { return growsAt; }
    void restoration(int next, long at) {
        restoration = next;
        growsAt = at;
        setDirty();
    }

    static void tick(ServerPlayer player, HiddenForests.Forest forest) {
        if (!forest.master || player.isSpectator()) return;
        int[] site = forest.trails().place(P_ASSEMBLY);
        if (site == null || Math.hypot(site[0] - player.getX(), site[1] - player.getZ()) > 38) return;
        ServerLevel level = player.serverLevel();
        long day = day(level), time = Math.floorMod(level.getDayTime(), 24000);
        if ((day % 3 == 1 && time >= 10800 && time <= 14500) || ForestStory.data(player).getLong("ForestCouncilInvite") > level.getGameTime())
            convene(player, site, day);
    }

    static boolean call(ServerPlayer player, HiddenForests.Forest forest) {
        int[] site = forest.trails().place(P_ASSEMBLY);
        if (site == null || Math.hypot(site[0] - player.getX(), site[1] - player.getZ()) > 40) return false;
        return convene(player, site, day(player.serverLevel()));
    }

    private static long day(ServerLevel level) {
        return Math.floorDiv(level.getDayTime(), 24000);
    }

    private static List<LisovykEntity> people(ServerLevel level, Vec3 center) {
        return level.getEntitiesOfClass(LisovykEntity.class, AABB.ofSize(center, 34, 20, 34),
                actor -> MEMBER.equals(actor.site) || CAPTIVE.equals(actor.site));
    }

    private static boolean convene(ServerPlayer player, int[] site, long day) {
        ServerLevel level = player.serverLevel();
        BlockPos floor = ForestStory.generatedSurface(level, site[0], site[1]);
        if (!level.isLoaded(floor) || !level.getBlockState(floor.above()).is(net.minecraft.world.level.block.Blocks.CHISELED_STONE_BRICKS)) return false;
        Vec3 center = Vec3.atCenterOf(floor.above());
        if (!people(level, center).isEmpty()) return false;
        var council = of(level);
        boolean hearings = council.verdictDay != day;
        BlockPos[] seats = {
                Apparitions.ground(level, center.x, center.z - 3),
                Apparitions.ground(level, center.x + 3, center.z + 1),
                Apparitions.ground(level, center.x - 3, center.z + 1),
                Apparitions.ground(level, center.x, center.z + 3)};
        for (int i = 0; i < (hearings ? 4 : 3); i++) if (seats[i] == null) return false;
        var actors = new ArrayList<LisovykEntity>();
        for (int i = 0; i < (hearings ? 4 : 3); i++) {
            int look = switch (i) {
                case 0 -> LisovykModel.LOOK_GUARD;
                case 1 -> LisovykModel.LOOK_OLD;
                case 2 -> LisovykModel.LOOK_PRANK;
                default -> day % 2 == 0 ? LisovykModel.LOOK_PEASANT : LisovykModel.LOOK_HUNTER;
            };
            var actor = Apparitions.at(level, seats[i], player, LisovykEntity.R_GATHER, look);
            if (actor == null) {
                actors.forEach(LisovykEntity::discard);
                return false;
            }
            actor.site = i == 3 ? CAPTIVE : MEMBER;
            actor.anchor = floor.above();
            actor.variant = i;
            actor.life = 2000;
            actors.add(actor);
        }
        ForestStory.data(player).remove("ForestCouncilInvite");
        Deception.play(level, center, ForestContent.creak, 1.3F, .8F);
        return true;
    }

    static boolean member(LisovykEntity actor) {
        return MEMBER.equals(actor.site) || CAPTIVE.equals(actor.site);
    }

    static void roleTick(LisovykEntity actor, ServerLevel level) {
        actor.getNavigation().stop();
        if (actor.anchor == null) return;
        actor.faceTo(Vec3.atBottomCenterOf(actor.anchor));
        actor.setPoseId(actor.variant == 3 ? LisovykModel.LOST
                : (actor.timer + 70 * actor.variant) % 300 < 108 ? LisovykModel.POINT : LisovykModel.SIT);
        if (actor.timer == 45 + actor.variant * 73 && actor.variant < 3) {
            boolean decided = of(level).verdictDay == day(level);
            actor.say(null, decided ? switch (actor.variant) {
                case 0 -> "Після присуду варта триматиме своє слово.";
                case 1 -> "Хтось уже поклав край справі. Поговорімо про сухий гай.";
                default -> "Сідайте тихіше. Коріння чує й тих, хто мовчить.";
            } : switch (actor.variant) {
                case 0 -> day(level) % 2 == 0 ? "Сокиру знайшли під живим дубом. Нехай спершу скаже, чому прийшов."
                        : "Його петлю знайшли в нашому гаю. Хай розкаже, на кого ставив.";
                case 1 -> "Сліди слідами, а спитайте, кому належала сокира.";
                default -> "Людина боїться. Хай скаже сама, доки ми за неї не вигадали причини.";
            });
        }
    }

    static void talk(ServerPlayer player, LisovykEntity actor) {
        var council = of(player.serverLevel());
        var data = ForestStory.data(player);
        long day = day(player.serverLevel());
        if (data.getLong("ForestHearingDay") != day || !data.contains("ForestHearingDay")) {
            data.putLong("ForestHearingDay", day);
            data.putInt("ForestHearingWitnesses", 0);
        }
        int witnesses = data.getInt("ForestHearingWitnesses") | 1 << actor.variant;
        data.putInt("ForestHearingWitnesses", witnesses);
        boolean lumber = day % 2 == 0;
        var options = new ArrayList<ForestStory.Opt>();
        String text = council.verdictDay == day ? "Справу цього вечора розібрано. Рада ще трохи побуде тут."
                : switch (actor.variant) {
                    case 0 -> lumber ? "Ніхто не заперечує, що він рубав живе дерево. Ми маємо з’ясувати, чому саме це."
                            : "Пастка стояла в нашому гаю. У ній знайшли вовченя, а цей чоловік мав інші такі ж петлі.";
                    case 1 -> lumber ? "Я бачив утікачів під дощем. Але він встиг звалити дуб і після того, як знайшов сухостій."
                            : "Зайця на вечерю він і справді шукав. Вовка не цілив, але й не зняв старих петель.";
                    case 2 -> ForestStory.metMaster(player) ? "Господар уже чув твоє слово. Може, маєш думку про наші правила?"
                            : "Є правило і є причина. Мені цікаво, яке з двох ти ставиш вище.";
                    default -> lumber ? "У хаті провалився дах, діти мокли. Я знав про заборону. Думав, що одного дуба не помітять."
                            : "Вовченяти я не хотів, та петлю ставив. Піду за вами й зніму решту, тільки дайте повернутись.";
                };
        if (MEMBER.equals(actor.site)) {
            options.add(new ForestStory.Opt("Що сталося зі священним деревом?", () -> {
                var forest = Deception.forestAt(player.serverLevel(), actor.blockPosition());
                int[] shrine = forest == null ? null : forest.trails().place(HiddenForests.Trails.P_COVENANT);
                actor.say(player, shrine == null ? "Шукай стару святиню угоди." : "Біля святині, " + shrine[0] + ", " + shrine[1]
                        + ", всихає дерево. Роздивись при корінні, що йому заважає.");
            }));
        }
        boolean trusted = ForestStory.blessed(player) || ForestStory.metMaster(player) || (witnesses & 9) == 9
                && Integer.bitCount(witnesses) >= 3;
        if (actor.variant == 0 && council.verdictDay != day && trusted && (witnesses & 9) == 9) {
            options.add(new ForestStory.Opt("Нехай виправить шкоду й повернеться додому", () -> verdict(player, actor, day, 1)));
            options.add(new ForestStory.Opt("Відпустіть під моє слово", () -> verdict(player, actor, day, 2)));
            options.add(new ForestStory.Opt("Підтримати покарання варти", () -> verdict(player, actor, day, 3)));
        }
        options.add(ForestStory.bye("Послухати інших"));
        String speaker = actor.variant == 3 ? (lumber ? "Затриманий дроворуб" : "Затриманий мисливець")
                : actor.variant == 0 ? "Вартовий Ради" : actor.variant == 1 ? "Старий лісовик" : "Молодий лісовик";
        ForestStory.show(player, actor, speaker, text, options);
    }

    private static void verdict(ServerPlayer p, LisovykEntity actor, long trialDay, int choice) {
        ServerLevel level = p.serverLevel();
        var state = of(level);
        if (trialDay != day(level) || state.verdictDay == trialDay) return;
        state.verdictDay = trialDay;
        state.verdict = choice;
        state.setDirty();
        var forest = Deception.forestAt(level, actor.blockPosition());
        if (forest != null) {
            var memory = ForestMemory.get(p.server);
            if (choice == 1) memory.favor(p.getUUID(), forest.key, 14);
            else if (choice == 2) memory.favor(p.getUUID(), forest.key, 5);
            else memory.hostility(p.getUUID(), forest.key, 6);
        }
        ForestStory.data(p).putInt("ForestCouncilVote", choice);
        actor.say(p, switch (choice) {
            case 1 -> "До ранку виправить, що може. Відведіть його до стежки, коли скінчить.";
            case 2 -> "Хай виходить. Його слово тепер і на тобі.";
            default -> "Варта забере його зі сходу сонця. Рада зійшлася на цьому.";
        });
        if (choice != 3)
            for (LisovykEntity person : people(level, actor.position()))
                if (CAPTIVE.equals(person.site)) person.leave();
    }

    static int terms(ServerPlayer p) {
        return ForestStory.data(p).getInt("ForestCouncilVote");
    }

    static boolean trial(ServerPlayer player, BlockPos tree, ForestTrees.Kind kind) {
        var forest = Deception.forestAt(player.serverLevel(), tree);
        if (forest == null || !forest.master || !Deception.nearPlace(forest, P_ASSEMBLY, player, 12)) return false;
        var data = ForestStory.data(player);
        int bit = switch (kind) {
            case MANY -> 1;
            case OBSERVER -> 2;
            case SCREAM -> 4;
            case GUARD -> 8;
            default -> 0;
        };
        if (bit == 0) return false;
        if ((data.getInt(TRIALS) & bit) != 0) {
            player.displayClientMessage(Component.literal("Це дерево вже прийняло твою відповідь."), true);
            return true;
        }
        var options = new ArrayList<ForestStory.Opt>();
        String text;
        switch (bit) {
            case 1 -> {
                text = "Згадай, кому ти допоміг. Чи є в лісі хтось, хто вийшов цілим завдяки тобі?";
                options.add(new ForestStory.Opt("Розповісти, кому я допоміг", () -> {
                    boolean mercy = terms(player) == 1 || terms(player) == 2
                            || ForestMemory.get(player.server).all(player.getUUID()).values().stream()
                            .anyMatch(m -> m.has(ForestMemory.HELPED_ANIMAL) || m.has(ForestMemory.SAVED_PEASANT));
                    answerTrial(player, tree, forest, bit, mercy);
                }));
            }
            case 2 -> {
                text = "Уважність. Поглянь у середину нашого кола. З чого зроблена позначка там?";
                options.add(new ForestStory.Opt("З різьбленого каменю", () -> answerTrial(player, tree, forest, bit, true)));
                options.add(new ForestStory.Opt("З висохлої кори", () -> answerTrial(player, tree, forest, bit, false)));
            }
            case 4 -> {
                text = "Як знайдеш пень для дарів, що можна залишити на ньому за звичаєм Пущі?";
                options.add(new ForestStory.Opt("Хліб або мед", () -> answerTrial(player, tree, forest, bit, true)));
                options.add(new ForestStory.Opt("Залізну сокиру", () -> answerTrial(player, tree, forest, bit, false)));
            }
            default -> {
                text = "Дай слово. Проведи в Пущі хвилину, не зрубавши живого дерева, потім повернись.";
                options.add(new ForestStory.Opt("Дотриматися слова", () -> {
                    if (!tree.closerToCenterThan(player.position(), 6)) return;
                    int logs = ForestMemory.get(player.server).of(player.getUUID(), forest.key).logs;
                    long time = player.serverLevel().getGameTime(), began = data.getLong("ForestTreeOathTime");
                    if (!data.contains("ForestTreeOathTime") || data.getInt("ForestTreeOathLogs") != logs) {
                        data.putLong("ForestTreeOathTime", time);
                        data.putInt("ForestTreeOathLogs", logs);
                        player.displayClientMessage(Component.literal("Дерево запам’ятало слово. Повертайся через хвилину."), true);
                    } else answerTrial(player, tree, forest, bit, time - began >= 1200);
                }));
            }
        }
        options.add(ForestStory.bye("Відійти"));
        ForestStory.show(player, null, "Прадавнє дерево", text, options);
        return true;
    }

    private static void answerTrial(ServerPlayer player, BlockPos tree, HiddenForests.Forest forest, int bit, boolean pass) {
        if (!tree.closerToCenterThan(player.position(), 6) || !ForestTrees.isFace(player.serverLevel(), tree)) return;
        if (!pass) {
            player.displayClientMessage(Component.literal("Дерево ще не приймає твоєї відповіді."), true);
            return;
        }
        var data = ForestStory.data(player);
        int before = data.getInt(TRIALS);
        if ((before & bit) != 0) return;
        int after = before | bit;
        data.putInt(TRIALS, after);
        ForestMemory.get(player.server).favor(player.getUUID(), forest.key, 4);
        if (after == 15) ForestStory.give(player, ForestItems.fernFlower.getDefaultInstance());
        player.displayClientMessage(Component.literal("Випробування прадавніх дерев · " + Integer.bitCount(after) + "/4"), true);
    }

    static boolean trialsComplete(ServerPlayer p) { return ForestStory.data(p).getInt(TRIALS) == 15; }
}
