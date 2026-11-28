package net.mcreator.mythologyolenchik.forest;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
final class ForestFavors {
    static final int POACHERS = 0, TRAP = 1, CLEANUP = 2;
    private static final String ANIMAL = "ForestFavorAnimal", DEBRIS = "ForestFavorDebris";
    private static final int HOLD = 24000;
    private static final Block[] CLEANUP_BLOCKS = {Blocks.GRAVEL, Blocks.DEAD_BUSH, Blocks.SPRUCE_TRAPDOOR};
    private static final int[][] OFFSETS = {{-1, 0}, {0, -1}, {1, 0}};

    record Task(BlockPos at, int type) {}

    private ForestFavors() {}

    static Task start(ServerPlayer player, HiddenForests.Forest forest) {
        int pick = player.getRandom().nextInt(3);
        for (int i = 0; i < 3; i++) {
            int type = (i + pick) % 3;
            BlockPos at = type == POACHERS ? Apparitions.poachersFor(player.serverLevel(), player, forest)
                    : build(player, type);
            if (at != null) {
                ForestStory.setTask(player, forest.key, at);
                ForestStory.data(player).putInt("TaskType", type);
                return new Task(at, type);
            }
        }
        return null;
    }

    private static BlockPos build(ServerPlayer player, int type) {
        ServerLevel level = player.serverLevel();
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos site = Apparitions.unseenSpot(level, player, 24, 42);
            if (site == null || ForestEdits.edited(site)) continue;
            boolean space = true;
            for (int[] offset : OFFSETS) {
                BlockPos pos = site.offset(offset[0], 0, offset[1]);
                if (!level.getBlockState(pos).isAir() || !ForestFeatures.soil(level.getBlockState(pos.below()))) {
                    space = false;
                    break;
                }
            }
            if (!space) continue;
            if (type == TRAP) {
                Mob beast = (player.getRandom().nextBoolean() ? EntityType.RABBIT : EntityType.FOX).create(level);
                if (beast == null) return null;
                beast.moveTo(site.getX() + .5, site.getY(), site.getZ() + .5, player.getYRot(), 0);
                beast.setNoAi(true);
                beast.setPersistenceRequired();
                beast.getPersistentData().putUUID(ANIMAL, player.getUUID());
                if (!level.addFreshEntity(beast)) continue;
                ForestEdits.set(level, site, Blocks.COBWEB.defaultBlockState(), HOLD);
                ForestEdits.set(level, site.east(), Blocks.SPRUCE_FENCE.defaultBlockState(), HOLD);
                ForestEdits.set(level, site.east(2), Blocks.TRIPWIRE_HOOK.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.TripWireHookBlock.FACING, net.minecraft.core.Direction.EAST), HOLD);
            } else {
                ForestEdits.set(level, site, Blocks.OAK_LOG.defaultBlockState(), HOLD);
                for (int i = 0; i < OFFSETS.length; i++)
                    ForestEdits.set(level, site.offset(OFFSETS[i][0], 0, OFFSETS[i][1]), CLEANUP_BLOCKS[i].defaultBlockState(), HOLD);
                for (int i = 0; i < 2; i++) {
                    ItemEntity clutter = new ItemEntity(level, site.getX() + .27 + i * .47, site.getY() + 1.02,
                            site.getZ() + .5, new ItemStack(i == 0 ? Items.BONE : Items.WOODEN_AXE));
                    clutter.setDeltaMovement(0, 0, 0);
                    clutter.setNoGravity(true);
                    clutter.setNeverPickUp();
                    clutter.getPersistentData().putUUID(DEBRIS, player.getUUID());
                    level.addFreshEntity(clutter);
                }
            }
            return site;
        }
        return null;
    }

    static boolean completed(ServerLevel level, ServerPlayer player, BlockPos site, int type) {
        if (type == POACHERS)
            return level.getEntitiesOfClass(LisovykEntity.class, new AABB(site).inflate(48),
                    mob -> mob.role() == LisovykEntity.R_POACHER && player.getUUID().equals(mob.subject) && mob.isAlive()).isEmpty();
        if (type == TRAP) {
            if (level.getBlockState(site).is(Blocks.COBWEB)) return false;
            var animals = level.getEntitiesOfClass(Mob.class, new AABB(site).inflate(8),
                    mob -> belongsTo(mob, ANIMAL, player.getUUID()));
            for (Mob mob : animals) {
                mob.getPersistentData().remove(ANIMAL);
                mob.setNoAi(false);
                mob.getNavigation().moveTo(site.getX() - 9.5, site.getY(), site.getZ(), 1.25);
            }
            ForestEdits.restoreNow(level, site.east(2));
            ForestEdits.restoreNow(level, site.east());
        } else {
            for (int i = 0; i < OFFSETS.length; i++)
                if (level.getBlockState(site.offset(OFFSETS[i][0], 0, OFFSETS[i][1])).is(CLEANUP_BLOCKS[i])) return false;
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(site).inflate(3),
                    entity -> belongsTo(entity, DEBRIS, player.getUUID())))
                item.discard();
        }
        return true;
    }

    private static boolean belongsTo(Entity entity, String key, UUID owner) {
        CompoundTag data = entity.getPersistentData();
        return data.hasUUID(key) && data.getUUID(key).equals(owner);
    }

    @SubscribeEvent
    public static void freeAnimal(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !belongsTo(event.getTarget(), ANIMAL, player.getUUID())) return;
        CompoundTag story = ForestStory.data(player);
        if (!story.contains("TaskPos") || story.getInt("TaskType") != TRAP) return;
        BlockPos pos = BlockPos.of(story.getLong("TaskPos"));
        ForestEdits.restoreNow(player.serverLevel(), pos);
        if (player.serverLevel().getBlockState(pos).is(Blocks.COBWEB))
            player.serverLevel().destroyBlock(pos, false);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
