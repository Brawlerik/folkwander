package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForestItems {
    public static Item oldMap;
    public static Item forestMap, masterToken, forestGift, fernFlower, wildHoney, healingMoss, resin;
    public static BarkFaceBlock barkFace;
    public static HangingCharmBlock hangingCharm;
    public static Item guardianEgg;
    public static net.minecraft.world.level.block.entity.BlockEntityType<CharmEntity> charmEntity;
    public static ForestEnt.Trunk entTrunk;
    public static ForestEnt.Crown entCrown;
    public static BasketBlock woodlandBasket;
    public static Block forestTracks, giantTracks, gloamLeaves, crownLeaves;
    public static Block duelKnot;
    public static MobEffect blessing;

    private ForestItems() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, h -> {
            h.register(ForestContent.id("bark_face"), barkFace = new BarkFaceBlock());
            h.register(ForestContent.id("hanging_charm"), hangingCharm = new HangingCharmBlock());
            h.register(ForestContent.id("ent_trunk"), entTrunk = new ForestEnt.Trunk());
            h.register(ForestContent.id("ent_crown"), entCrown = new ForestEnt.Crown());
            h.register(ForestContent.id("woodland_basket"), woodlandBasket = new BasketBlock());
            h.register(ForestContent.id("forest_tracks"), forestTracks = new TrackBlock());
            h.register(ForestContent.id("giant_tracks"), giantTracks = new TrackBlock());
            h.register(ForestContent.id("duel_knot"), duelKnot = new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                    .strength(.35F).noLootTable().noOcclusion().sound(SoundType.WOOD).lightLevel(state -> 5)));
            h.register(ForestContent.id("gloam_leaves"), gloamLeaves = new net.minecraft.world.level.block.LeavesBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.AZALEA_LEAVES)));
            h.register(ForestContent.id("crown_leaves"), crownLeaves = new net.minecraft.world.level.block.LeavesBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.AZALEA_LEAVES)));
        });
        event.register(Registries.ITEM, h -> {
            h.register(ForestContent.id("forest_map"), forestMap = new ForestMapItem());
            h.register(ForestContent.id("old_map"), oldMap = new net.mcreator.mythologyolenchik.settlement.OldMap.MapItem());
            h.register(ForestContent.id("master_token"), masterToken = new Item(new Item.Properties().stacksTo(1)) {
                public boolean isFoil(ItemStack stack) { return true; }
            });
            h.register(ForestContent.id("forest_gift"), forestGift = new Item(new Item.Properties()));
            h.register(ForestContent.id("fern_flower"), fernFlower = food(2, .4F, p -> {
                p.addEffect(new MobEffectInstance(MobEffects.LUCK, 6000));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200));
                ForestStory.clearUntil(p, 6000);
            }));
            h.register(ForestContent.id("wild_honey"), wildHoney = food(6, .8F,
                    p -> p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100))));
            h.register(ForestContent.id("healing_moss"), healingMoss = food(1, .1F, p -> {
                p.heal(6);
                p.removeEffect(MobEffects.POISON);
            }));
            h.register(ForestContent.id("forest_resin"), resin = food(1, .1F, p -> {
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 900));
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 900));
            }));
            h.register(ForestContent.id("bark_face"), new BlockItem(barkFace, new Item.Properties()) {
                // кожне обличчя — окремий предмет у творчому, з власною назвою (ТЗ IV.51)
                @Override public net.minecraft.network.chat.Component getName(ItemStack stack) {
                    var t = stack.getTagElement("BlockStateTag");
                    String k = t == null ? "observer" : t.getString("kind");
                    String n = switch (k) {
                        case "scream" -> "крикун"; case "whisper" -> "шептун"; case "weep" -> "плакальниця";
                        case "guard" -> "вартовий"; case "many" -> "многолике"; default -> "спостерігач";
                    };
                    return net.minecraft.network.chat.Component.literal(super.getName(stack).getString() + ": " + n);
                }
            });
            h.register(ForestContent.id("hanging_charm"), new BlockItem(hangingCharm, new Item.Properties()));
            h.register(ForestContent.id("forest_guardian_spawn_egg"), guardianEgg = new net.minecraftforge.common.ForgeSpawnEggItem(
                    () -> ForestContent.guardian, 0x5c4630, 0x4f7a2c, new Item.Properties()));
            h.register(ForestContent.id("woodland_basket"), new BlockItem(woodlandBasket, new Item.Properties()));
        });
        event.register(Registries.BLOCK_ENTITY_TYPE, h -> h.register(ForestContent.id("hanging_charm"),
                charmEntity = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(CharmEntity::new, hangingCharm).build(null)));
        event.register(Registries.MOB_EFFECT, h -> h.register(ForestContent.id("forest_blessing"),
                blessing = new MobEffect(MobEffectCategory.BENEFICIAL, 0x64843b) {}
                        .addAttributeModifier(Attributes.LUCK, "b4e5f223-2831-4b6c-b867-4b6f354d1b3c", 1, AttributeModifier.Operation.ADDITION)));
    }

    @SubscribeEvent
    public static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(forestMap);
            event.accept(oldMap);
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(guardianEgg);
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS)
            for (Item item : new Item[]{masterToken, forestGift, fernFlower, wildHoney, healingMoss, resin})
                event.accept(item);
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            for (ForestTrees.Kind k : ForestTrees.Kind.values()) {
                if (k == ForestTrees.Kind.MAW) continue;
                ItemStack face = new ItemStack(barkFace);
                face.getOrCreateTagElement("BlockStateTag").putString("kind", k.getSerializedName());
                event.accept(face);
            }
            event.accept(hangingCharm);
            event.accept(woodlandBasket);
        }
    }

    public static final class TrackBlock extends HorizontalDirectionalBlock {
        /** Ліва нога — дзеркальний відбиток. */
        public static final BooleanProperty LEFT = BooleanProperty.create("left");
        /** Мокрий відбиток (темна багнюка з калюжкою) — сліди упиря від цвинтаря; колишній блок «мокрі сліди». */
        public static final BooleanProperty WET = BooleanProperty.create("wet");
        TrackBlock() {
            super(Properties.of().noCollission().noLootTable().noOcclusion().instabreak().sound(SoundType.MUD));
            registerDefaultState(defaultBlockState().setValue(LEFT, false).setValue(WET, false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LEFT, WET); }
        public static BlockState wet(Direction facing, boolean left) {
            return forestTracks.defaultBlockState().setValue(FACING, facing).setValue(LEFT, left).setValue(WET, true);
        }
        @Override public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
            return world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP);
        }
        @Override public BlockState updateShape(BlockState state, Direction side, BlockState adjacent, LevelAccessor world, BlockPos pos, BlockPos neighbor) {
            return side == Direction.DOWN && !canSurvive(state, world, pos) ? Blocks.AIR.defaultBlockState() : state;
        }
        @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
            return box(2, 0, 2, 14, 1, 14);
        }
    }

    /** Плетений кошик: переносне сховище на 9 місць (ТЗ V.1); кошик-приманка з квесту лісу працює, як і раніше. */
    public static final class BasketBlock extends Block implements net.mcreator.mythologyolenchik.decor.Portable.Host {
        static final BooleanProperty BAIT = BooleanProperty.create("bait");
        BasketBlock() {
            super(Properties.of().strength(.6F).noOcclusion().sound(SoundType.BAMBOO));
            registerDefaultState(defaultBlockState().setValue(BAIT, false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BAIT); }
        @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
            return box(2, 0, 2, 14, 10, 14);
        }
        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!state.getValue(BAIT)) return net.mcreator.mythologyolenchik.decor.Portable.use(state, level, pos, player, "Плетений кошик");
            if (player instanceof ServerPlayer server)
                ForestSites.inspectBasket(server, pos, state);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Override public void playerWillDestroy(Level level, BlockPos pos, BlockState st, Player p) {
            net.mcreator.mythologyolenchik.decor.Portable.playerWillDestroy(level, pos, st, p);
            super.playerWillDestroy(level, pos, st, p);
        }
        @Override public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
            net.mcreator.mythologyolenchik.decor.Portable.onRemove(level, pos, st, next);
            super.onRemove(st, level, pos, next, moving);
        }
        @Override public java.util.List<ItemStack> getDrops(BlockState st, net.minecraft.world.level.storage.loot.LootParams.Builder b) {
            return net.mcreator.mythologyolenchik.decor.Portable.drops(super.getDrops(st, b), b);
        }
    }

    private static Item food(int nutrition, float saturation, Consumer<ServerPlayer> effect) {
        return new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(nutrition).saturationMod(saturation).alwaysEat().build())) {
            @Override
            public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
                ItemStack remaining = super.finishUsingItem(stack, level, entity);
                if (entity instanceof ServerPlayer player) effect.accept(player);
                return remaining;
            }
        };
    }

    public static final class BarkFaceBlock extends HorizontalDirectionalBlock {
        static final BooleanProperty AWAKE = BooleanProperty.create("awake");
        static final BooleanProperty QUIET = BooleanProperty.create("quiet");
        static final EnumProperty<ForestTrees.Kind> KIND = EnumProperty.create("kind", ForestTrees.Kind.class, k -> k != ForestTrees.Kind.MAW);
        BarkFaceBlock() {
            super(Properties.of().strength(2).sound(SoundType.WOOD).lightLevel(state -> state.getValue(AWAKE) ? 4 : 0));
            registerDefaultState(defaultBlockState().setValue(AWAKE, false).setValue(QUIET, false).setValue(KIND, ForestTrees.Kind.OBSERVER));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, AWAKE, QUIET, KIND);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (player instanceof ServerPlayer server) ForestTrees.observe(server, pos, state);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Override public void attack(BlockState state, Level level, BlockPos pos, Player player) {
            if (player instanceof ServerPlayer server && !player.isCreative()) ForestTrees.observe(server, pos, state);
        }
    }

    /**
     * Відьомський знак на нитці: під гілкою (модель малює CharmRenderer і час від часу прокручує її навколо нитки) або на
     * цвяшку в стіні (wall=true, facing — від стіни; висить пласко й ледь гойдається). Колишній «знак на цвяшку» — це він.
     */
    public static final class HangingCharmBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
        public static final IntegerProperty SYMBOL = IntegerProperty.create("symbol", 0, 3);
        public static final BooleanProperty WALL = BooleanProperty.create("wall");
        public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
        HangingCharmBlock() {
            super(Properties.of().strength(.6F).sound(SoundType.WOOD).noOcclusion().noCollission());
            registerDefaultState(defaultBlockState().setValue(SYMBOL, 0).setValue(WALL, false).setValue(FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(SYMBOL, WALL, FACING); }

        public static BlockState onWall(Direction facing, int symbol) {
            return hangingCharm.defaultBlockState().setValue(WALL, true).setValue(FACING, facing).setValue(SYMBOL, symbol & 3);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
            if (!state.getValue(WALL)) return box(3, 0, 3, 13, 16, 13);
            return switch (state.getValue(FACING)) {
                case NORTH -> box(3, 1, 11, 13, 15, 16);
                case SOUTH -> box(3, 1, 0, 13, 15, 5);
                case WEST -> box(11, 1, 3, 16, 15, 13);
                default -> box(0, 1, 3, 5, 15, 13);
            };
        }

        @Override public net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
            return net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CharmEntity(pos, state);
        }

        /** Висить на будь-чому, що тримає ліхтар знизу: гілка, листя, тин, балка. */
        public static boolean holds(LevelReader world, BlockPos above) {
            BlockState a = world.getBlockState(above);
            return a.is(net.minecraft.tags.BlockTags.LEAVES) || Block.canSupportCenter(world, above, Direction.DOWN);
        }

        @Override public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
            if (!state.getValue(WALL)) return holds(world, pos.above());
            Direction face = state.getValue(FACING);
            BlockPos support = pos.relative(face.getOpposite());
            return world.getBlockState(support).isFaceSturdy(world, support, face);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState state = defaultBlockState().setValue(SYMBOL, (int) (context.getClickedPos().asLong() & 3));
            Direction side = context.getClickedFace();
            // на стіну (на цвяшок), якщо клацнули по боковій грані; інакше — під гілку чи балку
            if (side.getAxis().isHorizontal()) {
                BlockState wall = state.setValue(WALL, true).setValue(FACING, side);
                if (wall.canSurvive(context.getLevel(), context.getClickedPos())) return wall;
            }
            if (state.canSurvive(context.getLevel(), context.getClickedPos())) return state;
            for (Direction d : context.getNearestLookingDirections())
                if (d.getAxis().isHorizontal()) {
                    BlockState wall = state.setValue(WALL, true).setValue(FACING, d.getOpposite());
                    if (wall.canSurvive(context.getLevel(), context.getClickedPos())) return wall;
                }
            return null;
        }

        @Override public BlockState updateShape(BlockState state, Direction side, BlockState adjacent, LevelAccessor world,
                BlockPos pos, BlockPos neighbor) {
            Direction support = state.getValue(WALL) ? state.getValue(FACING).getOpposite() : Direction.UP;
            if (side == support && !state.canSurvive(world, pos)) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            return super.updateShape(state, side, adjacent, world, pos, neighbor);
        }

        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                BlockHitResult hit) {
            if (player instanceof ServerPlayer server) {
                boolean freed = ForestWandering.readMark(server);
                server.displayClientMessage(Component.translatable("forest.mythology_olenchik.mark."
                        + (freed ? "release" : state.getValue(SYMBOL))), true);
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BAMBOO_WOOD_HIT, net.minecraft.sounds.SoundSource.BLOCKS, .5F, 1.3F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static final class CharmEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public CharmEntity(BlockPos pos, BlockState state) { super(charmEntity, pos, state); }
        @Override public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(.5); }
    }
}
