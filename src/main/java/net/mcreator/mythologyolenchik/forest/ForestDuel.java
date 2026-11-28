package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.P_ARENA;
import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.P_HEART;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestDuel {
    private static final String PASS = "ForestDuelPass", REQUEST = "ForestDuelRequested", FRIENDLY = "ForestDuelFriendly",
            TERMS = "ForestDuelTerms";
    private static Fight active;

    private ForestDuel() {}

    private static final class Fight {
        final ServerPlayer player;
        final LisovykEntity master;
        final Vec3 home;
        final Vec3 arena;
        final boolean friendly;
        final float initialHealth;
        final ServerBossEvent bar = new ServerBossEvent(Component.literal("Господар лісів"), BossEvent.BossBarColor.GREEN,
                BossEvent.BossBarOverlay.PROGRESS);
        final Set<BlockPos> knots = new HashSet<>();
        final Set<BlockPos> roots = new HashSet<>();
        final List<LisovykEntity> actors = new ArrayList<>();
        long attackAt, hitAt, lastHit, beganPhase, receivedAt;
        Vec3 target;
        int phase = 1;

        Fight(ServerPlayer player, LisovykEntity master, Vec3 arena, boolean friendly, long now) {
            this.player = player;
            this.master = master;
            this.home = master.position();
            this.arena = arena;
            this.friendly = friendly;
            initialHealth = master.getHealth();
            attackAt = now + 75;
            beganPhase = now;
            receivedAt = now;
        }
    }

    static boolean pass(ServerPlayer player) {
        return ForestStory.data(player).getLong(PASS) > player.serverLevel().getGameTime()
                || ForestStory.data(player).getInt(TERMS) == 2;
    }

    static int terms(ServerPlayer player) { return ForestStory.data(player).getInt(TERMS); }

    static float pressure(ServerPlayer player) {
        return ForestStory.data(player).getInt(TERMS) == 2 ? .8F : 1;
    }

    static void ask(ServerPlayer player, LisovykEntity speaker, boolean friendly) {
        String prompt = friendly
                ? "На галявині є місце для випробування. Зброя, броня й їжа — твої. Наше слово лишиться чинним."
                : "Виклик прийму на галявині, де нема ні хат, ні мандрівників. Даю пройти до неї. Приготуйся, перш ніж увійти в кам'яне коло.";
        ForestStory.show(player, speaker, speaker.speakerName(), prompt,
                List.of(new ForestStory.Opt("Приймаю виклик і піду на галявину", () -> request(player, friendly)),
                        ForestStory.bye("Мені ще треба зібратися")));
    }

    static boolean request(ServerPlayer player, boolean friendly) {
        var f = Deception.forestAt(player.serverLevel(), player.blockPosition());
        int[] location = f != null && f.master ? f.trails().place(P_ARENA) : null;
        if (location == null) {
            player.displayClientMessage(Component.literal("У цій місцевості я не знайшов придатної галявини для поєдинку."), true);
            return false;
        }
        long now = player.serverLevel().getGameTime();
        var data = ForestStory.data(player);
        data.putLong(PASS, now + 24000);
        data.putLong(REQUEST, now + 12000);
        data.putBoolean(FRIENDLY, friendly);
        player.sendSystemMessage(Component.literal("Галявина поєдинку " + location[0] + ", " + location[1]
                + ". Увійди до середини кам'яного кола, коли підготуєшся."));
        return true;
    }

    static void enter(ServerPlayer player, HiddenForests.Forest forest, long now) {
        if (active != null || !forest.master || player.isCreative() || player.isSpectator() || !player.isAlive()) return;
        var data = ForestStory.data(player);
        if (data.getLong(REQUEST) <= now) return;
        int[] arena = forest.trails().place(P_ARENA);
        int[] heart = forest.trails().place(P_HEART);
        if (arena == null || heart == null || Math.hypot(player.getX() - arena[0], player.getZ() - arena[1]) > 10) return;
        ServerLevel level = player.serverLevel();
        BlockPos center = Deception.surface(level, arena[0], arena[1]);
        if (!level.getBlockState(center).is(Blocks.MOSSY_COBBLESTONE) || Math.abs(player.getY() - center.getY()) > 4) return;
        // Heart and arena are within view range of one another on the tested layout.
        AABB nearHome = new AABB(heart[0] - 14, level.getMinBuildHeight(), heart[1] - 14,
                heart[0] + 14, level.getMaxBuildHeight(), heart[1] + 14);
        var masters = level.getEntitiesOfClass(LisovykEntity.class, nearHome, e -> e.role() == LisovykEntity.R_MASTER);
        if (masters.isEmpty()) return;
        LisovykEntity boss = masters.get(0);
        Vec3 seat = Vec3.atBottomCenterOf(center.above());
        active = new Fight(player, boss, seat, data.getBoolean(FRIENDLY), now);
        boss.getNavigation().stop();
        boss.setHealth(boss.getMaxHealth());
        boss.teleportTo(seat.x, seat.y, seat.z);
        boss.setPoseId(LisovykModel.WARN);
        active.bar.addPlayer(player);
        data.remove(REQUEST);
        boss.say(player, active.friendly ? "Побачимо, чого тебе навчив ліс." : "Ти викликав мене. Стій, коли почуєш, що каже коріння.");
    }

    static boolean controls(LisovykEntity master) {
        return active != null && active.master == master;
    }

    static boolean hurt(LisovykEntity master, DamageSource source, float amount) {
        Fight f = active;
        if (f == null || f.master != master || source.getEntity() != f.player || f.phase == 2 || f.phase == 4
                || !f.player.isAlive() || !inside(f, f.player.position(), 14)) return false;
        long now = master.level().getGameTime();
        if (now < f.receivedAt + 8 || now < f.beganPhase + 40) return false;
        f.receivedAt = now;
        float health = Math.max(1, master.getHealth() - Math.min(16, amount * .87F));
        master.setHealth(health);
        master.level().broadcastEntityEvent(master, (byte)2);
        f.bar.setProgress(health / master.getMaxHealth());
        if (health <= 1) victory(f, now);
        else if (f.phase == 1 && health < master.getMaxHealth() * .63F) shield(f, now);
        return true;
    }

    private static void shield(Fight f, long now) {
        ServerLevel level = f.player.serverLevel();
        f.phase = 2;
        f.beganPhase = now;
        f.target = null;
        f.master.setHealth(Math.max(f.master.getHealth(), f.master.getMaxHealth() * .50F));
        f.master.teleportTo(f.arena.x, f.arena.y, f.arena.z);
        f.master.setPoseId(LisovykModel.LOOM);
        f.master.say(f.player, "Пуща мене підтримає. Шукай три багряні вузли. Доки вони цілі, коріння закриває мене.");
        for (int[] offset : new int[][]{{-6, 3}, {6, 3}, {0, -7}}) {
            BlockPos pos = BlockPos.containing(f.arena.add(offset[0], 0, offset[1]));
            if (level.getBlockState(pos).isAir() && ForestEdits.set(level, pos, ForestItems.duelKnot.defaultBlockState(), 3600))
                f.knots.add(pos);
        }
        for (int side : f.friendly ? new int[0] : new int[]{-1, 1}) {
            var spirit = Apparitions.at(level, BlockPos.containing(f.arena.add(side * 6, 0, -4)), f.player,
                    LisovykEntity.R_FIGHT, LisovykModel.LOOK_GUARD);
            if (spirit != null) {
                spirit.phase = 1;
                spirit.life = 380;
                f.actors.add(spirit);
            }
        }
        f.bar.setColor(BossEvent.BossBarColor.YELLOW);
    }

    @SubscribeEvent
    public static void breakKnot(BlockEvent.BreakEvent event) {
        Fight f = active;
        if (f == null || !f.knots.contains(event.getPos()) || event.getLevel() != f.master.level()) return;
        event.setCanceled(true);
        if (event.getPlayer() != f.player) return;
        f.knots.remove(event.getPos());
        ForestEdits.restoreNow(f.player.serverLevel(), event.getPos());
        f.player.displayClientMessage(Component.literal("Вузлів лишилося " + f.knots.size()), true);
        Deception.play(f.player.serverLevel(), Vec3.atCenterOf(event.getPos()), ForestContent.creak, 1.3F, .64F);
    }

    static void tick(ServerLevel level) {
        Fight f = active;
        if (f == null || f.master.level() != level) return;
        long now = level.getGameTime();
        if (f.player.isRemoved() || f.player.isSpectator() || f.player.serverLevel() != level || !f.player.isAlive() || !f.master.isAlive()
                || !inside(f, f.player.position(), 24) || now - f.beganPhase > (f.phase == 4 ? 900 : 5400)) {
            finish(level);
            return;
        }
        f.master.lookAtPlayer(f.player);
        if (f.phase == 4) return;
        if (f.phase == 2) {
            f.knots.removeIf(node -> !level.getBlockState(node).is(ForestItems.duelKnot));
            if (now % 8 == 0)
                for (BlockPos knot : f.knots)
                    level.sendParticles(ParticleTypes.CRIMSON_SPORE, knot.getX() + .5, knot.getY() + .4, knot.getZ() + .5, 9, .32, .6, .32, .02);
            if (f.knots.isEmpty() || now - f.beganPhase >= 1200) {
                clearActors(level, f);
                f.phase = 3;
                f.attackAt = now + 50;
                f.beganPhase = now;
                f.bar.setColor(BossEvent.BossBarColor.RED);
                f.master.say(f.player, "Добре. Тепер дивися, у кого посох лишає слід.");
                Deception.hush(f.player, 130);
                for (int edge : new int[]{-9, 9}) {
                    var echo = Apparitions.at(level, BlockPos.containing(f.arena.add(edge, 0, -4)), f.player,
                            LisovykEntity.R_MEMORY, LisovykModel.LOOK_MASTER);
                    if (echo != null) {
                        echo.setFlag(LisovykEntity.F_GHOST, true);
                        echo.setSize(1.6F);
                        echo.setPoseId(LisovykModel.LOOM);
                        echo.anchor = echo.blockPosition();
                        echo.life = 160;
                        f.actors.add(echo);
                    }
                }
            }
            return;
        }
        if (f.target != null) {
            if (now % 3 == 0) {
                circle(level, f.target, f.phase == 3 ? 4 : 2.8);
                if (f.phase == 3)
                    level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, f.master.getX(), f.master.getY() + .2,
                            f.master.getZ(), 4, .25, .1, .25, .02);
            }
            if (now >= f.hitAt) {
                f.master.setPoseId(LisovykModel.SWING);
                strike(level, f, now);
            }
            return;
        }
        if (now >= f.attackAt) {
            f.target = f.player.position();
            f.hitAt = now + (f.phase == 3 ? 24 : 32);
            f.master.setPoseId(LisovykModel.LOOM);
            f.master.getNavigation().stop();
            Deception.play(level, f.target, ForestContent.creak, 1.3F, .54F);
            return;
        }
        if (now % 14 == 0 && inside(f, f.player.position(), 12)) f.master.moveTo(f.player.position(), f.phase == 3 ? .98 : .72);
    }

    private static void circle(ServerLevel level, Vec3 center, double radius) {
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, center.x + Math.cos(angle) * radius, center.y + .13,
                    center.z + Math.sin(angle) * radius, 1, 0, .02, 0, 0);
        }
    }

    private static void strike(ServerLevel level, Fight f, long now) {
        Vec3 target = f.target;
        f.target = null;
        f.attackAt = now + (f.phase == 3 ? 67 : 83);
        double radius = f.phase == 3 ? 4 : 2.8;
        Deception.play(level, target, ForestContent.growl, 1.35F, .62F);
        if (f.player.distanceToSqr(target) < radius * radius) {
            float damage = f.friendly ? 4 : f.phase == 3 ? 9 : 6;
            if (!f.friendly || f.player.getHealth() > damage) f.player.hurt(level.damageSources().mobAttack(f.master), damage);
        }
        for (int i = -2; i <= 2; i += 2) {
            BlockPos above = BlockPos.containing(target.add(i, .2, .7));
            if (inside(f, Vec3.atCenterOf(above), 12) && Apparitions.growRoot(level, above, above.below())) f.roots.add(above);
        }
    }

    private static void victory(Fight f, long now) {
        f.phase = 4;
        f.beganPhase = now;
        f.master.getNavigation().stop();
        f.master.setPoseId(LisovykModel.BOW);
        f.bar.setName(Component.literal("Господар визнає поразку"));
        f.master.say(f.player, f.friendly ? "Гаразд, досить. Випробування ти витримав." : "Я визнаю, що ти переміг. Підійди й скажи, чого вимагаєш.");
    }

    static boolean talk(ServerPlayer player, LisovykEntity master) {
        Fight f = active;
        if (f == null || f.master != master) return false;
        if (f.player != player || f.phase != 4) return true;
        List<ForestStory.Opt> choices = new ArrayList<>();
        if (f.friendly) choices.add(new ForestStory.Opt("Подякувати за випробування", () -> settle(player, f, 1)));
        else {
            choices.add(new ForestStory.Opt("Вимагати безпечного проходу", () -> settle(player, f, 2)));
            choices.add(new ForestStory.Opt("Укласти суворий мир", () -> settle(player, f, 3)));
            choices.add(new ForestStory.Opt("Піти без угоди", () -> settle(player, f, 4)));
        }
        ForestStory.show(player, master, master.speakerName(), f.friendly ? "Пам'ятай, чого навчився." : "Я слухаю твої умови.", choices);
        return true;
    }

    private static void settle(ServerPlayer p, Fight f, int terms) {
        if (active != f || f.phase != 4) return;
        var data = ForestStory.data(p);
        if (terms != 1 || data.getInt(TERMS) == 0) data.putInt(TERMS, terms);
        data.remove("ForestFinaleDay"); // ForestAftermath почне відлік наслідків наново
        if (terms == 3) {
            data.putBoolean("Blessed", true);
            data.putInt("OathLogs", 0);
            data.remove("AngryUntil");
            data.remove("BanUntil");
            ForestStory.completeTruce(p);
        }
        if (terms == 1 || terms == 3) ForestStory.give(p, ForestItems.fernFlower.getDefaultInstance());
        if (terms == 4) data.remove(PASS);
        f.master.say(p, terms == 2 ? "Варта тебе пропустить. Далі кожен іде своїм шляхом."
                : terms == 4 ? "Так і буде. Іди." : "Домовились. Стежка додому відкрита.");
        finish(p.serverLevel());
    }

    private static boolean inside(Fight f, Vec3 point, int radius) {
        return Math.hypot(point.x - f.arena.x, point.z - f.arena.z) <= radius && Math.abs(point.y - f.arena.y) <= 9;
    }

    private static void clearActors(ServerLevel level, Fight f) {
        for (BlockPos knot : f.knots) ForestEdits.restoreNow(level, knot);
        f.knots.clear();
        for (LisovykEntity actor : f.actors) if (actor.isAlive()) actor.discard();
        f.actors.clear();
    }

    static void finish(ServerLevel level) {
        Fight f = active;
        if (f == null) return;
        active = null;
        clearActors(level, f);
        for (BlockPos root : f.roots) ForestEdits.restoreNow(level, root);
        f.bar.removeAllPlayers();
        if (!f.master.isAlive()) return;
        f.master.getNavigation().stop();
        f.master.setHealth(f.initialHealth);
        f.master.teleportTo(f.home.x, f.home.y, f.home.z);
        f.master.setPoseId(LisovykModel.SIT);
    }
}
