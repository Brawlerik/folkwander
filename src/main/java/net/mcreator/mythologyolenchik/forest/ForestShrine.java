package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.P_COVENANT;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestShrine {
    private ForestShrine() {}

    static void place(ForestSites.Sink s, int x, int z) {
        int wx = x + 6, wz = z + 4, y = s.ground(wx, wz);
        if (s.solidGround(wx, wz) != y) return;
        for (int h = 1; h <= 14; h++) {
            s.block(wx, y + h, wz, h == 2 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_WOOD);
            if (h < 8) s.block(wx + 1, y + h, wz, Blocks.DARK_OAK_WOOD);
        }
        for (int side : new int[]{-1, 1})
            for (int step = 1; step <= 3; step++) {
                s.block(wx, y + 11 + step / 2, wz + step * side, Blocks.DARK_OAK_WOOD);
                int root = s.ground(wx, wz + step * side);
                if (s.solidGround(wx, wz + step * side) == root) s.block(wx, root + 1, wz + step * side, Blocks.ROOTED_DIRT);
            }
        int footing = s.ground(wx - 1, wz);
        if (s.solidGround(wx - 1, wz) == footing) {
            s.block(wx - 1, footing + 1, wz, Blocks.IRON_BARS);
            s.block(wx - 1, footing, wz, Blocks.PODZOL);
        }
    }

    private record Tree(BlockPos scar, BlockPos nail) {}

    private static Tree tree(ServerLevel level, HiddenForests.Forest forest) {
        int[] site = forest.trails().place(P_COVENANT);
        if (site == null) return null;
        int x = site[0] + 6, z = site[1] + 4;
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        return new Tree(ForestStory.generatedSurface(level, x, z).above(2), ForestStory.generatedSurface(level, x - 1, z).above());
    }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        var forest = Deception.forestAt(level, event.getPos());
        if (forest == null || !forest.master || !Deception.nearPlace(forest, P_COVENANT, p, 14)) return;
        var t = tree(level, forest);
        if (t == null || !level.getBlockState(t.scar()).is(Blocks.STRIPPED_DARK_OAK_WOOD)) return;
        boolean atScar = event.getPos().equals(t.scar());
        boolean atNail = event.getPos().equals(t.nail()) && level.getBlockState(t.nail()).is(Blocks.IRON_BARS);
        if (!atScar && !atNail) return;
        var sacred = ForestCouncil.of(level);
        int stage = sacred.restoration();
        long now = level.getGameTime();
        if (stage == 0) {
            sacred.restoration(1, 0);
            tell(p, "Дуб усихає. Біля західного кореня блищить залізо.");
        } else if (stage == 1) {
            if (!atNail && level.getBlockState(t.nail()).is(Blocks.IRON_BARS) || !(event.getItemStack().getItem() instanceof AxeItem))
                tell(p, "Підваж залізний клин сокирою, тоді оглянь кору.");
            else {
                if (atNail) level.removeBlock(t.nail(), false);
                if (!p.isCreative()) event.getItemStack().hurtAndBreak(1, p, user -> user.broadcastBreakEvent(InteractionHand.MAIN_HAND));
                sacred.restoration(2, 0);
                tell(p, "Корінь звільнився. Притули до шраму цілющий мох і кісткове борошно.");
            }
        } else if (stage == 2) {
            if (atScar && (p.isCreative() || p.getInventory().contains(new ItemStack(ForestItems.healingMoss))
                    && p.getInventory().contains(new ItemStack(Items.BONE_MEAL)))) {
                if (!p.isCreative()) {
                    ForestStory.pay(p, ForestItems.healingMoss, 1);
                    ForestStory.pay(p, Items.BONE_MEAL, 1);
                }
                sacred.restoration(3, now + 480);
                ForestMemory.get(p.server).favor(p.getUUID(), forest.key, 16);
                Deception.play(level, Vec3.atCenterOf(t.scar()), ForestContent.creak, 1F, .7F);
                tell(p, "Кора теплішає. Зачекай трохи або повернися пізніше.");
            } else tell(p, "Для обряду потрібні цілющий мох і кісткове борошно.");
        } else if (stage == 3) tell(p, "У корені вже пішов сік. Дай йому час, щоб дістатися гілок.");
        else tell(p, "Крона знову зелена. Дерево пам’ятає твою поміч.");
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    static void tick(ServerPlayer p, HiddenForests.Forest forest) {
        if (!forest.master || !Deception.nearPlace(forest, P_COVENANT, p, 30)) return;
        var level = p.serverLevel();
        var sacred = ForestCouncil.of(level);
        if (sacred.restoration() != 3) return;
        Tree t = tree(level, forest);
        if (t == null || !level.getBlockState(t.scar()).is(Blocks.STRIPPED_DARK_OAK_WOOD)) return;
        long now = level.getGameTime();
        if (now + 300 < sacred.growsAt()) return;
        int radius = now >= sacred.growsAt() ? 4 : now + 160 >= sacred.growsAt() ? 3 : 2;
        BlockPos crown = t.scar().above(12);
        if (!level.isLoaded(crown.offset(-radius, 0, -radius)) || !level.isLoaded(crown.offset(radius, 0, radius))
                || !level.isLoaded(crown.offset(-radius, 0, radius)) || !level.isLoaded(crown.offset(radius, 0, -radius))) return;
        var leaf = ForestItems.crownLeaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++)
                for (int y = -1; y <= 1; y++) {
                    BlockPos pos = crown.offset(x, y, z);
                    if (x * x + z * z + y * y * 3 <= radius * radius && level.getBlockState(pos).isAir()
                            && level.setBlock(pos, leaf, 2) && (x + z) % 3 == 0)
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 2, .22, .25, .22, .01);
                }
        if (radius == 4) {
            sacred.restoration(4, 0);
            Deception.play(level, Vec3.atCenterOf(t.scar()), ForestContent.whistle, 1.25F, 1.15F);
            tell(p, "Священний дуб знову вкрився листям.");
        }
    }

    private static void tell(ServerPlayer p, String text) { p.displayClientMessage(Component.literal(text), true); }
}
