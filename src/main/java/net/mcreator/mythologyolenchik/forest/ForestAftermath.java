package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

/**
 * Довгі наслідки фіналу з Господарем — у кожному прихованому лісі, днями й тижнями після угоди:
 * 1 (подякував) і 3 (суворий мир) — вузлики-гостинці на пнях і знак миру при вході;
 * 2 (безпечний прохід) — ліс нейтральний, ворожість згасає, межовий кілок;
 * 4 (без угоди) — ліс холодний, ворожість росте вночі, засіка з сухостою; та за дари через кілька днів
 *   Господар пом'якшує умови до безпечного проходу.
 * Окремо — помилуваний на Раді затриманий згодом трапляється в селі майстрів.
 */
final class ForestAftermath {
    private static final String DAY = "ForestFinaleDay", GIFTS = "ForestFinaleGifts", TERMS = "ForestDuelTerms";
    private ForestAftermath() {}

    static void tick(ServerPlayer p, HiddenForests.Forest f) {
        var data = ForestStory.data(p);
        int terms = data.getInt(TERMS);
        if (terms == 0 || p.isCreative() || p.isSpectator()) return;
        ServerLevel level = p.serverLevel();
        long today = Math.floorDiv(level.getDayTime(), 24000);
        ForestMemory mem = ForestMemory.get(p.server);
        if (!data.contains(DAY)) {
            data.putLong(DAY, today);
            data.putInt(GIFTS, totalGifts(mem, p));
        }
        long days = today - data.getLong(DAY);
        ForestMemory.Mem m = mem.of(p.getUUID(), f.key);
        String dayKey = "ForestAfter_" + Long.toUnsignedString(f.key);
        boolean firstToday = data.getLong(dayKey) != today + 1;
        int zone = f.zone(p.getX(), p.getZ());
        long time = Math.floorMod(level.getDayTime(), 24000);

        // помилуваний на Раді — через два дні працює в селі майстрів
        if (f.master && ForestCouncil.terms(p) == 1 && days >= 2 && !data.getBoolean("ForestPardonSeen")
                && Deception.nearPlace(f, P_VILLAGE, p, 20)) {
            data.putBoolean("ForestPardonSeen", true);
            p.displayClientMessage(Component.literal("Біля криниці той, кого ти просив помилувати, носить воду. Помітивши тебе, він мовчки знімає шапку."), false);
        }

        if (terms == 4 && days >= 5 && totalGifts(mem, p) >= data.getInt(GIFTS) + 3) {
            data.putInt(TERMS, 2);
            data.putLong(DAY, today);
            Deception.play(level, p.position(), ForestContent.creak, .9F, .7F);
            p.displayClientMessage(Component.literal("Вітер приносить голос Господаря: «Твої дари прийняли. Проходь лісом — але пам'ятай, з чим ти пішов»."), false);
            return;
        }

        if (firstToday && zone == HiddenForests.EDGE) {
            data.putLong(dayKey, today + 1);
            switch (terms) {
                case 1, 3 -> {
                    if (days >= 1 && Math.floorMod(today + f.key, 3) == 0) gift(level, p);
                    marker(level, p, f, terms);
                    if (days >= 7 && Math.floorMod(today, 4) == 0)
                        p.displayClientMessage(Component.literal("Вартові дерева біля стежки ворушать гілками — ніби вітаються."), true);
                }
                case 2 -> {
                    mem.hostility(p.getUUID(), f.key, -6);
                    marker(level, p, f, 2);
                    p.displayClientMessage(Component.literal("Корені на стежці трохи розступаються. Ліс пам'ятає угоду — і тільки."), true);
                }
                default -> {
                    marker(level, p, f, 4);
                    p.displayClientMessage(Component.literal("Ліс зустрічає тебе тишею. Ні пташки, ні шелесту."), true);
                }
            }
        }

        // без угоди: вночі ліс поступово озлоблюється, але межу не переходить
        if (terms == 4 && (time > 13000 && time < 23000) && p.tickCount % 400 == 0 && zone != HiddenForests.EDGE) {
            if (m.hostility < 60) mem.hostility(p.getUUID(), f.key, 3);
            Deception.play(level, p.position().add(p.getLookAngle().scale(-6)), SoundEvents.WOOD_BREAK, .8F, .55F);
            if (level.random.nextInt(3) == 0)
                p.displayClientMessage(Component.literal("Позаду тріщить гілка. Ти пішов без слова — ліс це пам'ятає."), true);
        }
    }

    private static int totalGifts(ForestMemory mem, ServerPlayer p) {
        int sum = 0;
        for (ForestMemory.Mem m : mem.all(p.getUUID()).values()) sum += m.gifts;
        return sum;
    }

    /** Точка позаду гравця, яку він зараз не бачить. */
    private static BlockPos behind(ServerLevel level, ServerPlayer p, double dist) {
        Vec3 back = p.getLookAngle().multiply(1, 0, 1).normalize().scale(-dist);
        BlockPos at = Apparitions.ground(level, p.getX() + back.x, p.getZ() + back.z);
        if (at == null || !Deception.unseen(p, at, 999) || !level.getBlockState(at).isAir()) return null;
        return at;
    }

    private static void gift(ServerLevel level, ServerPlayer p) {
        BlockPos at = behind(level, p, 6 + level.random.nextInt(3));
        if (at == null) return;
        if (level.getBlockState(at.below()).is(net.minecraft.tags.BlockTags.DIRT)) level.setBlock(at, Blocks.OAK_LOG.defaultBlockState(), 3);
        else at = at.below();
        ItemStack bundle = switch (level.random.nextInt(4)) {
            case 0 -> new ItemStack(ForestItems.wildHoney);
            case 1 -> new ItemStack(Items.SWEET_BERRIES, 6);
            case 2 -> new ItemStack(ForestItems.healingMoss);
            default -> new ItemStack(Items.BROWN_MUSHROOM, 4);
        };
        ItemEntity item = new ItemEntity(level, at.getX() + .5, at.getY() + 1.05, at.getZ() + .5, bundle, 0, 0, 0);
        item.setPickUpDelay(10);
        level.addFreshEntity(item);
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, at.getX() + .5, at.getY() + 1.3, at.getZ() + .5, 10, .3, .3, .3, 0);
        p.displayClientMessage(Component.literal("Десь позаду на пні хтось лишив вузлик. Для тебе."), true);
    }

    /** Знак при вході — ставиться раз на ліс, де гравця не видно. */
    private static void marker(ServerLevel level, ServerPlayer p, HiddenForests.Forest f, int terms) {
        var data = ForestStory.data(p);
        String key = "ForestMark_" + Long.toUnsignedString(f.key);
        if (data.getInt(key) == terms) return;
        BlockPos at = behind(level, p, 7);
        if (at == null || !level.getBlockState(at.below()).isSolidRender(level, at.below())) return;
        switch (terms) {
            case 1, 3 -> { // знак миру: обтесаний пеньок із квіткою в горщику
                level.setBlock(at, Blocks.STRIPPED_OAK_LOG.defaultBlockState(), 3);
                level.setBlock(at.above(), Blocks.POTTED_CORNFLOWER.defaultBlockState(), 3);
            }
            case 2 -> { // межовий кілок, обмотаний мохом
                level.setBlock(at, Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                level.setBlock(at.above(), Blocks.MOSS_CARPET.defaultBlockState(), 3);
            }
            default -> { // засіка з сухостою — «далі тобі не раді»
                level.setBlock(at.below(), Blocks.COARSE_DIRT.defaultBlockState(), 3);
                level.setBlock(at, Blocks.DEAD_BUSH.defaultBlockState(), 3);
                BlockPos side = at.relative(p.getDirection().getClockWise());
                if (level.getBlockState(side).isAir() && level.getBlockState(side.below()).isSolidRender(level, side.below()))
                    level.setBlock(side, Blocks.SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS,
                            p.getDirection().getClockWise().getAxis()), 3);
            }
        }
        data.putInt(key, terms);
    }
}
