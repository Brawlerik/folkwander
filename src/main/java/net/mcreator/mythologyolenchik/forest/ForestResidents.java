package net.mcreator.mythologyolenchik.forest;

import java.util.List;
import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.mcreator.mythologyolenchik.pottery.WheelEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

final class ForestResidents {
    private static final String MOSS_CHILD = "missing_mossling";
    private static final Item[] TOOLS = {Items.WOODEN_AXE, Items.STICK, Items.CLAY_BALL, Items.SHEARS, Items.STRING, Items.FERN};

    private ForestResidents() {}

    private record Work(BlockPos block, BlockPos stand) {}

    static boolean routine(ServerLevel level, LisovykEntity actor, ServerPlayer visitor) {
        if (actor.anchor == null) return false;
        var layout = HiddenForests.get();
        var forest = layout == null ? null : layout.at(actor.anchor.getX(), actor.anchor.getZ());
        if (forest == null) return false;
        if (visitor != null && ForestStory.speakingWith(visitor, actor)) {
            actor.getNavigation().stop();
            actor.lookAtPlayer(visitor);
            actor.setPoseId(-1);
            return true;
        }
        long time = Math.floorMod(level.getDayTime(), 24000);
        if (actor.role() == LisovykEntity.R_MOKHOVYK) {
            mossRoutine(level, actor, forest, visitor, time);
            return true;
        }
        int[] village = forest.trails().place(P_VILLAGE);
        if (village == null) return false;
        int trade = Math.floorMod(actor.variant, TOOLS.length);
        long shift = time - trade * 95L;
        if (shift >= 500 && shift < 9750 && chores(level, actor, village, trade, shift)) {
            // доручення, випал або розмова з сусідом-майстром — усе всередині chores
        } else if (shift >= 500 && shift < 9750) {
            Work job = job(level, village, actor.anchor, trade, shift);
            if (approach(actor, job.stand(), .67)) {
                actor.faceTo(Vec3.atCenterOf(job.block()));
                actor.setPoseId(trade <= 1 ? LisovykModel.CHOP : LisovykModel.OFFER);
                held(actor, TOOLS[trade]);
                if (trade == 2 && level.getBlockEntity(job.block()) instanceof WheelEntity wheel) wheel.npcWork(actor);
                if ((actor.timer + 13 * trade) % 60 == 0)
                    Deception.play(level, Vec3.atCenterOf(job.block()), switch (trade) {
                        case 0, 1 -> SoundEvents.WOOD_HIT;
                        case 2 -> SoundEvents.MUD_STEP;
                        case 3 -> SoundEvents.BEE_POLLINATE;
                        case 4 -> SoundEvents.WOOL_HIT;
                        default -> SoundEvents.GRASS_STEP;
                    }, .48F, .87F);
            }
        } else if (time >= 10800 && time < 12900) {
            Vec3 hearth = new Vec3(village[0] + 6.5, actor.getY(), village[1] + 3.5);
            double angle = trade * Math.PI / 3;
            BlockPos seat = Apparitions.ground(level, hearth.x + Math.cos(angle) * 3, hearth.z + Math.sin(angle) * 3);
            if (approach(actor, seat, .68)) {
                actor.faceTo(hearth);
                actor.setPoseId(time < 11600 ? LisovykModel.OFFER : LisovykModel.SIT);
                held(actor, time < 11600 && trade % 2 == 0 ? Items.BREAD : null);
                if (trade == 0 && time >= 11200 && time < 11240 && actor.timer % 20 == 0)
                    actor.say(null, "За суху деревину й теплі стріхи. Нехай ліс пам’ятає наше слово.");
            }
        } else if (approach(actor, actor.anchor, .63)) {
            held(actor, null);
            actor.setPoseId(LisovykModel.SIT);
        }
        return true;
    }

    /** Що майстер несе до вогнища посеред зміни: дрова, горщики на випал, стільники, сувій полотна, в'язку трав. */
    private static final Item[] CARRY = {Items.OAK_LOG, Items.SPRUCE_LOG, Items.FLOWER_POT, Items.HONEYCOMB, Items.WHITE_WOOL, Items.FERN};
    /** Розмови сусідів-майстрів (пари 0-1, 2-3, 4-5): репліки по черзі, першим говорить менший номер ремесла. */
    private static final String[][] TALKS = {
            {"Сухостій на північному схилі вже дозрів. Завтра візьмемо?", "Візьмемо лиш той, що сам ліг. Живого не чіпай.",
                    "Та знаю. Дід би й з-під землі дістав за живе.", "От і добре. А тріски — травниці на розпал."},
            {"Глечики знов тріснули — глина з яру худа.", "Додай воску в полив. Мої бджоли поділяться.",
                    "Тоді тобі першому меду в нові горщики наллю.", "Наливай у той, що з квіткою. Бджоли його люблять."},
            {"Нитки з кропиви вийшли довгі, як ніколи.", "Бо рвала до Купала, як я казала.",
                    "Пофарбуєш мені звіробоєм? Хочу жовтий пояс.", "Принеси кору вільхи — дам і чорного, на облямівку."},
    };
    private static final String[][] TALKS_LATE = {
            {"Чув, як учора дерево під горою плакало?", "Чув. Комусь треба йому води наносити, а нам ніколи."},
            {"Нова партія задзвенить — віддам у город на ярмарок.", "Тільки людям не кажи, де глину береш."},
            {"Гість приходив, питав про Господаря.", "Хай питає. Хто з добрим серцем — той сам знайде."},
    };

    private static boolean chores(ServerLevel level, LisovykEntity actor, int[] village, int trade, long shift) {
        long day = Math.floorDiv(level.getDayTime(), 24000);
        Vec3 hearth = new Vec3(village[0] + 6.5, actor.getY(), village[1] + 3.5);
        // 1) доручення: віднести ношу до вогнища і повернутися (не щодня — через день, різним майстрам у різні дні)
        if ((day + trade) % 2 == 0 && shift >= 3000 && shift < 3500) {
            double angle = trade * Math.PI / 3 + .4;
            BlockPos drop = Apparitions.ground(level, hearth.x + Math.cos(angle) * 2, hearth.z + Math.sin(angle) * 2);
            boolean loaded = shift < 3300;
            if (loaded) {
                if (approach(actor, drop, .58)) {
                    actor.faceTo(hearth);
                    actor.setPoseId(LisovykModel.BOW);
                    if (actor.timer % 40 == 0) {
                        Deception.play(level, Vec3.atCenterOf(drop), trade == 2 ? SoundEvents.DECORATED_POT_PLACE : SoundEvents.WOOD_PLACE, .5F, .9F);
                        level.sendParticles(ParticleTypes.POOF, drop.getX() + .5, drop.getY() + .2, drop.getZ() + .5, 3, .2, .05, .2, 0);
                    }
                }
                held(actor, CARRY[trade]);
            } else return false;
            return true;
        }
        // 2) гончар випалює партію горщиків на вогнищі (раз на три дні — велика партія, з перевіркою дзвоном)
        if (trade == 2 && day % 3 == 0 && shift >= 7000 && shift < 7800) {
            double angle = 2 * Math.PI / 3 + .9;
            BlockPos seat = Apparitions.ground(level, hearth.x + Math.cos(angle) * 2.2, hearth.z + Math.sin(angle) * 2.2);
            if (approach(actor, seat, .6)) {
                actor.faceTo(hearth);
                boolean check = shift >= 7600;
                actor.setPoseId(check ? LisovykModel.OFFER : (shift / 120) % 2 == 0 ? LisovykModel.SIT : LisovykModel.CHOP);
                held(actor, check ? Items.FLOWER_POT : Items.STICK);
                if (actor.timer % 6 == 0)
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, hearth.x, hearth.y + .6, hearth.z, 1, .25, .05, .25, .01);
                if (!check && actor.timer % 30 == 0) {
                    level.sendParticles(ParticleTypes.FLAME, hearth.x, hearth.y + .3, hearth.z, 4, .3, .1, .3, .01);
                    Deception.play(level, hearth, SoundEvents.CAMPFIRE_CRACKLE, .7F, .9F);
                }
                if (check && actor.timer % 25 == 0)
                    Deception.play(level, hearth, SoundEvents.AMETHYST_BLOCK_HIT, .6F, 1.4F + level.random.nextFloat() * .2F);
                if (shift >= 7700 && shift < 7720 && actor.timer % 20 == 0)
                    actor.say(null, level.random.nextInt(4) == 0 ? "Один тріснув. Нічого — на черепки для доріжки." : "Дзвенять! Уся партія вийшла.");
            }
            return true;
        }
        // 3) полуденна розмова з сусідом по ремеслу: сходяться посередині між майстернями
        boolean late = day % 2 == 1;
        if (shift >= 5200 && shift < (late ? 5560 : 5800)) {
            int pair = trade / 2, other = trade ^ 1;
            ForestBuild.Frame mine = ForestSites.craftHome(village, trade, actor.anchor.getY() - 1);
            ForestBuild.Frame theirs = ForestSites.craftHome(village, other, actor.anchor.getY() - 1);
            BlockPos a = ForestSites.craftCell(mine, 0, 6), b = ForestSites.craftCell(theirs, 0, 6);
            double mx = (a.getX() + b.getX()) / 2.0, mz = (a.getZ() + b.getZ()) / 2.0;
            double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ(), len = Math.max(1, Math.hypot(dx, dz));
            double side = (trade & 1) == 0 ? -.9 : .9;
            BlockPos stand = Apparitions.ground(level, mx + dx / len * side, mz + dz / len * side);
            if (approach(actor, stand, .6)) {
                actor.faceTo(new Vec3(mx - dx / len * side, actor.getY() + 1.4, mz - dz / len * side));
                String[] lines = late ? TALKS_LATE[pair] : TALKS[pair];
                int line = (int) ((shift - 5260) / 120);
                boolean mineLine = line >= 0 && line < lines.length && line % 2 == (trade & 1);
                actor.setPoseId(mineLine && (shift - 5260) % 120 < 70 ? LisovykModel.OFFER : (trade + line) % 3 == 0 ? LisovykModel.SIT : -1);
                held(actor, null);
                if (mineLine && (shift - 5260) % 120 < 20 && actor.timer % 20 == 0) actor.say(null, lines[line]);
            }
            return true;
        }
        return false;
    }

    /** Робоче місце — за садибою з ForestSites.craftHome: майстерня під піддашшям, вулики, грядка з травами. */
    private static Work job(ServerLevel level, int[] village, BlockPos home, int trade, long time) {
        ForestBuild.Frame f = ForestSites.craftHome(village, trade, home.getY() - 1);
        if (trade == 3 && time >= 3700 && time < 7800)
            return new Work(ForestSites.craftCell(f, -4, 5), ForestSites.craftCell(f, -3, 4));
        if (trade == 5 && time < 3800)
            return new Work(ForestSites.craftCell(f, -3, 5), ForestSites.craftCell(f, -3, 4));
        int m = ForestSites.craftSide(trade);
        return new Work(ForestSites.craftCell(f, 3 * m, 4), ForestSites.craftCell(f, 3 * m, 5));
    }

    private static boolean approach(LisovykEntity actor, BlockPos target, double speed) {
        if (target == null) return false;
        Vec3 position = Vec3.atBottomCenterOf(target);
        if (actor.distanceToSqr(position) < 1.6) {
            actor.getNavigation().stop();
            return true;
        }
        if (actor.timer % 18 == 0) actor.moveTo(position, speed);
        actor.setPoseId(-1);
        held(actor, null);
        return false;
    }

    private static void held(LisovykEntity actor, Item item) {
        if (item == null ? actor.getMainHandItem().isEmpty() : actor.getMainHandItem().is(item)) return;
        actor.setItemSlot(EquipmentSlot.MAINHAND, item == null ? ItemStack.EMPTY : item.getDefaultInstance());
        actor.setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    private static void mossRoutine(ServerLevel level, LisovykEntity actor, HiddenForests.Forest forest, ServerPlayer visitor, long time) {
        int[] hamlet = forest.trails().place(P_HAMLET);
        if (hamlet == null) return;
        if (visitor != null && visitor.isSprinting() && actor.distanceTo(visitor) < 4.5 && !visitor.isCreative()) {
            if (approach(actor, actor.anchor, .9)) actor.setPoseId(LisovykModel.HIDE);
            return;
        }
        int cycle = (int)((time + actor.anchor.getX() * 13L & 2047L) % 1000);
        if (time < 12400 && cycle < 650) {
            int dx = actor.anchor.getX() - hamlet[0];
            int dz = actor.anchor.getZ() - hamlet[1];
            BlockPos own = ForestSites.mossPatch(hamlet, actor.anchor);
            BlockPos patch = own != null ? Apparitions.ground(level, own.getX(), own.getZ())
                    : Apparitions.ground(level, hamlet[0] + Integer.signum(dx) * 4, hamlet[1] + Integer.signum(dz) * 4);
            boolean returning = cycle >= 380;
            held(actor, returning ? Items.BROWN_MUSHROOM : null);
            if (approach(actor, returning ? actor.anchor : patch, .64)) {
                actor.setPoseId(LisovykModel.OFFER);
                if (!returning && actor.timer % 48 == 0)
                    level.sendParticles(ParticleTypes.MYCELIUM, actor.getX(), actor.getY() + .15, actor.getZ(), 7, .28, .14, .28, .01);
            } else if (returning) held(actor, Items.BROWN_MUSHROOM);
        } else if (time < 12400 && cycle < 820) {
            long day = Math.floorDiv(level.getDayTime(), 24000);
            BlockPos own = ForestSites.mossPatch(hamlet, actor.anchor);
            if ((day + actor.anchor.getZ()) % 2 == 0 && own != null) {
                // полив грибниці: несуть воду в мисці й крапають на шапки
                held(actor, Items.BOWL);
                if (approach(actor, Apparitions.ground(level, own.getX(), own.getZ()), .55)) {
                    actor.setPoseId(LisovykModel.BOW);
                    held(actor, Items.BOWL);
                    if (actor.timer % 12 == 0)
                        level.sendParticles(ParticleTypes.FALLING_WATER, actor.getX(), actor.getY() + .5, actor.getZ(), 3, .3, .05, .3, 0);
                }
            } else {
                // збирання ягід під кущами на краю хутора і складання в спільний кошик посередині
                boolean back = cycle >= 740;
                BlockPos bush = Apparitions.ground(level, hamlet[0] + ((actor.anchor.getX() & 1) == 0 ? -7 : 7), hamlet[1] + 5);
                BlockPos basket = Apparitions.ground(level, hamlet[0], hamlet[1]);
                held(actor, back ? Items.SWEET_BERRIES : null);
                if (approach(actor, back ? basket : bush, .62)) {
                    actor.setPoseId(back ? LisovykModel.OFFER : LisovykModel.BOW);
                    held(actor, back ? Items.SWEET_BERRIES : null);
                    if (!back && actor.timer % 30 == 0) Deception.play(level, actor.position(), SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, .5F, 1.2F);
                }
            }
        } else if (approach(actor, actor.anchor, .6)) {
            held(actor, null);
            actor.setPoseId(LisovykModel.SIT);
        }
    }

    static String reaction(ServerPlayer p) {
        if (ForestStory.angry(p)) return "Ми чули, що сталося після твоєї обіцянки. Не дивуйся нашій настороженості.|";
        return switch (ForestDuel.terms(p)) {
            case 2 -> "Господар дав тобі прохід. У нас є своя угода з ним, тож не чіпай живих дерев біля хат.|";
            case 3 -> "Мир вистояв. Біля криниці тепер дякуємо і за те, що гості можуть повернутися додому.|";
            case 4 -> "Після твого відходу варта довго стояла під брамою. Сідай, якщо прийшов із миром.|";
            default -> ForestCouncil.terms(p) == 1 ? "У селі кажуть, ти просив для затриманого роботу замість помсти.|" : "";
        };
    }

    static void appendMasterOptions(ServerPlayer p, LisovykEntity master, List<ForestStory.Opt> options) {
        options.add(new ForestStory.Opt("Що роблять лісовики на Раді?", () -> {
            var f = Deception.forestAt(p.serverLevel(), master.blockPosition());
            int[] council = f == null ? null : f.trails().place(P_ASSEMBLY);
            if (council != null) {
                ForestStory.data(p).putLong("ForestCouncilInvite", p.serverLevel().getGameTime() + 24000);
                master.say(p, "Сьогодні я скличу Раду. Коло старих дерев стоїть біля " + council[0] + ", " + council[1] + ".");
            } else master.say(p, "Раді цього разу ніде зібратися.");
        }));
    }

    static void appendCrafterOptions(ServerPlayer p, LisovykEntity actor, List<ForestStory.Opt> options) {
        if (actor.variant != 5) return;
        long day = Math.floorDiv(p.serverLevel().getDayTime(), 24000);
        if (ForestStory.data(p).contains("ForestHerbTradeDay") && ForestStory.data(p).getLong("ForestHerbTradeDay") == day) return;
        options.add(new ForestStory.Opt("Принести травниці папороть для обряду", () -> {
            if (ForestStory.pay(p, Items.FERN, 2)) {
                ForestStory.data(p).putLong("ForestHerbTradeDay", day);
                ForestStory.favor(p, actor, 4);
                ForestStory.give(p, ForestItems.healingMoss.getDefaultInstance());
                actor.say(p, "Свіжа. Ввечері лишу її біля криниці зі шматком хліба.");
            } else actor.say(p, "Принеси дві папороті з узлісся.");
        }));
    }

    private static String task(HiddenForests.Forest forest) {
        return "MissingMossling_" + Long.toUnsignedString(forest.key);
    }

    private static int[] childSite(HiddenForests.Forest forest, int[] hamlet) {
        return forest.trails().places.stream().filter(site -> site[2] == P_HOLLOW || site[2] == P_ROOT_HIDE || site[2] == P_FUNGUS)
                .filter(site -> Math.hypot(site[0] - hamlet[0], site[1] - hamlet[1]) < 140)
                .min(java.util.Comparator.comparingDouble(site -> Math.hypot(site[0] - hamlet[0], site[1] - hamlet[1])))
                .orElse(new int[]{hamlet[0] + 15, hamlet[1] - 10, -1});
    }

    static int[] mapTarget(ServerPlayer p, HiddenForests.Forest forest) {
        int[] hamlet = forest.trails().place(P_HAMLET);
        if (hamlet == null || ForestStory.data(p).getInt(task(forest)) != 1) return null;
        if (!p.serverLevel().getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(28),
                actor -> MOSS_CHILD.equals(actor.site) && actor.role() == LisovykEntity.R_FOLLOW
                        && p.getUUID().equals(actor.subject)).isEmpty()) return hamlet;
        return childSite(forest, hamlet);
    }

    static void appendMokhovykOptions(ServerPlayer p, LisovykEntity actor, List<ForestStory.Opt> options) {
        var forest = Deception.forestAt(p.serverLevel(), actor.blockPosition());
        int[] hamlet = forest == null ? null : forest.trails().place(P_HAMLET);
        if (hamlet == null) return;
        var data = ForestStory.data(p);
        if (data.getInt(task(forest)) == 2) return;
        options.add(new ForestStory.Opt("Чому ви шукаєте біля грибів?", () -> {
            data.putInt(task(forest), 1);
            int[] spot = childSite(forest, hamlet);
            actor.say(p, "Малий поніс гриби й не вернувся. Сліди довели нас до " + spot[0] + ", " + spot[1]
                    + ". Проведи його назад, від тебе він не відстане.");
        }));
    }

    static void tick(ServerPlayer p, HiddenForests.Forest forest) {
        var level = p.serverLevel();
        if (forest.master) {
            if (ForestStory.metMaster(p) && ForestStory.permitted(p) && Deception.nearPlace(forest, P_HEART, p, 23))
                heartNight(level, p, forest);
            return;
        }
        int[] hamlet = forest.trails().place(P_HAMLET);
        if (hamlet == null || ForestStory.data(p).getInt(task(forest)) != 1) return;
        int[] hide = childSite(forest, hamlet);
        if (Math.hypot(p.getX() - hide[0], p.getZ() - hide[1]) > 18 || !level.getEntitiesOfClass(LisovykEntity.class,
                p.getBoundingBox().inflate(90), actor -> MOSS_CHILD.equals(actor.site) && p.getUUID().equals(actor.subject)).isEmpty()) return;
        BlockPos spot = Apparitions.ground(level, hide[0] + 1, hide[1] + 3);
        var child = Apparitions.at(level, spot, p, LisovykEntity.R_LOST, LisovykModel.LOOK_MOKHOVYK);
        if (child == null) return;
        child.site = MOSS_CHILD;
        child.anchor = spot;
        child.life = 4800;
        child.setSize(.48F);
        held(child, Items.RED_MUSHROOM);
        Deception.play(level, child.position(), ForestContent.call, .85F, 1.3F);
    }

    private static void heartNight(ServerLevel level, ServerPlayer p, HiddenForests.Forest forest) {
        var data = ForestStory.data(p);
        long day = Math.floorDiv(level.getDayTime(), 24000);
        long time = Math.floorMod(level.getDayTime(), 24000);
        if (time < 12800 || time > 15000 || data.contains("ForestHeartMeetingDay") && data.getLong("ForestHeartMeetingDay") == day) return;
        int[] heart = forest.trails().place(P_HEART);
        if (!level.getEntitiesOfClass(LisovykEntity.class, p.getBoundingBox().inflate(45),
                actor -> "heart_visitor".equals(actor.site)).isEmpty()) return;
        int count = 0;
        for (int side : new int[]{-1, 1}) {
            BlockPos foot = Apparitions.ground(level, heart[0] + side * 6, heart[1] + 7);
            var spirit = Apparitions.at(level, foot, p, LisovykEntity.R_GATHER,
                    side < 0 ? LisovykModel.LOOK_GUARD : LisovykModel.LOOK_OLD);
            if (spirit == null) continue;
            count++;
            spirit.site = "heart_visitor";
            spirit.anchor = ForestStory.generatedSurface(level, heart[0], heart[1]);
            spirit.life = 820;
            int speaker = side;
            Deception.schedule(p, side < 0 ? 35 : 110, () -> {
                if (spirit.isAlive() && p.serverLevel() == level && spirit.distanceTo(p) < 25)
                    spirit.say(null, speaker < 0
                            ? ForestDuel.terms(p) == 2 ? "Той гість має право пройти. Господар велів не заступати дороги."
                                    : "Вечірня варта повернулась. Від узлісся до брами тихо."
                            : ForestCouncil.trialsComplete(p) ? "Старі дерева передають: гість пам’ятає і слово, і милосердя."
                                    : "А коло старих дерев досі сперечається про людей. Уранці підемо слухати.");
            });
        }
        if (count > 0) {
            data.putLong("ForestHeartMeetingDay", day);
            Deception.play(level, p.position(), ForestContent.creak, .85F, .61F);
        }
    }

    static boolean talkMossChild(ServerPlayer p, LisovykEntity actor) {
        if (!MOSS_CHILD.equals(actor.site)) return false;
        if (!p.getUUID().equals(actor.subject)) return true;
        ForestStory.show(p, actor, "Малий моховик", "Я знайшов гриб під корчем. Потім за мною хруснуло, і я забув, де наш хутір.",
                List.of(new ForestStory.Opt("Іди за мною, проведу додому", () -> {
                    actor.setRole(LisovykEntity.R_FOLLOW);
                    actor.dest = null;
                })));
        return true;
    }

    static boolean escort(ServerLevel level, LisovykEntity child, ServerPlayer p) {
        if (!MOSS_CHILD.equals(child.site)) return false;
        if (p == null || !p.getUUID().equals(child.subject)) return true;
        var f = Deception.forestAt(level, p.blockPosition());
        int[] home = f == null ? null : f.trails().place(P_HAMLET);
        if (home != null && ForestStory.data(p).getInt(task(f)) == 1
                && Math.hypot(child.getX() - home[0], child.getZ() - home[1]) < 12) {
            ForestStory.data(p).putInt(task(f), 2);
            ForestStory.favor(p, child, 18);
            ForestStory.give(p, new ItemStack(ForestItems.healingMoss, 2));
            child.say(p, "Ось і наші шапки над дахами! Дякую, тепер я пам’ятаю стежку.");
            child.leave();
            return true;
        }
        if (child.timer % 10 == 0 && child.distanceTo(p) >= 2.5) child.moveTo(p.position(), .95);
        child.setPoseId(-1);
        return true;
    }
}
