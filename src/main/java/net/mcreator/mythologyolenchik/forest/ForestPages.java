package net.mcreator.mythologyolenchik.forest;

import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Сторінки, що лежать на землі: вирвані аркуші, бересто, листи з печаткою, сторінки мисливського записника,
 * малюнки вуглиною та клапті мап. Їх піднімають і одразу читають; у деякі загорнуто подарунок.
 * Замість старих книжок у бочках.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForestPages {
    public static final int TORN = 0, BARK = 1, LETTER = 2, NOTEBOOK = 3, DRAWING = 4, MAP = 5, KINDS = 6;

    // авторські історії (тексти в мовних файлах: forest.mythology_olenchik.page.<id>.title / .body)
    public static final String SWALLOWED = "swallowed", HUNTER = "hunter", FACES = "faces", ROOTS = "roots", LOST = "lost",
            SIGNS = "signs", WIFE = "wife", CHILD = "child", MASTER = "master", POACHER = "poacher", TALK = "talk",
            ORDER = "order", STEPS = "steps", MOKHOVYK = "mokhovyk", DEER = "deer";
    /** Історії, які ліс підкидає мандрівникові по дорозі, з видом аркуша. Порядок = біт у прочитаних. */
    static final String[] WANDER = {HUNTER, FACES, ROOTS, LOST, SIGNS, WIFE, CHILD, MASTER, POACHER, TALK, ORDER, STEPS, MOKHOVYK, DEER};
    static final int[] WANDER_KIND = {NOTEBOOK, BARK, TORN, MAP, DRAWING, LETTER, DRAWING, BARK, NOTEBOOK, TORN, LETTER, NOTEBOOK, BARK, TORN};
    private static final String READ = "ForestPagesRead", OFFERED = "ForestPagesOffered", NEXT = "ForestPagesNext";

    public static PageBlock block;
    public static PageItem item;
    public static BlockEntityType<PageEntity> entity;

    private ForestPages() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, h -> h.register(ForestContent.id("forest_page"), block = new PageBlock()));
        event.register(Registries.ITEM, h -> h.register(ForestContent.id("forest_page"), item = new PageItem()));
        event.register(Registries.BLOCK_ENTITY_TYPE, h -> h.register(ForestContent.id("forest_page"),
                entity = BlockEntityType.Builder.of(PageEntity::new, block).build(null)));
    }

    @SubscribeEvent
    public static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
        event.accept(story(SWALLOWED, TORN));
    }

    // ================================================================ створення

    /** Сторінка з авторською історією. */
    public static ItemStack story(String story, int kind) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("Story", story);
        tag.putInt("Kind", kind);
        tag.putInt("CustomModelData", kind + 1);
        return stack;
    }

    /** Сторінка з власним текстом (старі записки GPT із бочок). */
    public static ItemStack note(String title, String body, int kind, int clue) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("Title", title);
        tag.putString("Body", body);
        tag.putInt("Kind", kind);
        if (clue != 0) tag.putInt("ForestClue", clue);
        tag.putInt("CustomModelData", kind + 1);
        return stack;
    }

    static int kind(ItemStack stack) {
        return stack.getTag() == null ? TORN : Mth.clamp(stack.getTag().getInt("Kind"), 0, KINDS - 1);
    }

    static Component title(CompoundTag tag) {
        if (tag == null) return Component.translatable("item.mythology_olenchik.forest_page");
        if (tag.contains("Title")) return Component.literal(tag.getString("Title"));
        if (tag.contains("Story")) return Component.translatable("forest.mythology_olenchik.page." + tag.getString("Story") + ".title");
        return Component.translatable("item.mythology_olenchik.forest_page");
    }

    static Component body(CompoundTag tag) {
        if (tag == null) return Component.empty();
        if (tag.contains("Body")) return Component.literal(tag.getString("Body"));
        if (tag.contains("Story")) return Component.translatable("forest.mythology_olenchik.page." + tag.getString("Story") + ".body");
        return Component.empty();
    }

    /** Вид аркуша за назвою старої записки. */
    static int kindFor(String title) {
        String t = title.toLowerCase();
        if (t.contains("лист")) return LETTER;
        if (t.contains("мислив") || t.contains("табор") || t.contains("помост") || t.contains("вартов")) return NOTEBOOK;
        if (t.contains("угод") || t.contains("зарубк") || t.contains("корін") || t.contains("корч")) return BARK;
        if (t.contains("берег") || t.contains("дупл") || t.contains("крон")) return MAP;
        return TORN;
    }

    /** Кладе сторінку на землю біля точки (опускається до твердого ґрунту). Повертає місце або null. */
    @Nullable
    public static BlockPos drop(ServerLevel level, Vec3 at, String story) {
        int kind = TORN;
        for (int i = 0; i < WANDER.length; i++) if (WANDER[i].equals(story)) kind = WANDER_KIND[i];
        return place(level, BlockPos.containing(at), story(story, kind), ItemStack.EMPTY, level.random);
    }

    @Nullable
    static BlockPos place(ServerLevel level, BlockPos near, ItemStack page, ItemStack gift, RandomSource random) {
        for (int k = 0; k < 12; k++) {
            BlockPos p = k == 0 ? near : near.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
            for (int dy = 2; dy >= -4; dy--) {
                BlockPos q = p.above(dy);
                if (!fits(level, q)) continue;
                if (!level.getBlockState(q).isAir()) level.destroyBlock(q, false);
                level.setBlock(q, state(kind(page), gift, random), 3);
                if (level.getBlockEntity(q) instanceof PageEntity e) e.fill(page, gift);
                return q;
            }
        }
        return null;
    }

    static BlockState state(int kind, ItemStack gift, RandomSource random) {
        return block.defaultBlockState().setValue(PageBlock.KIND, kind)
                .setValue(HorizontalDirectionalBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random))
                .setValue(PageBlock.TILT, random.nextBoolean())
                .setValue(PageBlock.WEIGHT, !gift.isEmpty() || random.nextInt(3) == 0);
    }

    static boolean fits(LevelReader level, BlockPos q) {
        BlockState here = level.getBlockState(q);
        if (!(here.isAir() || here.canBeReplaced() && !here.liquid() && !here.is(BlockTags.SAPLINGS))) return false;
        return level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP);
    }

    /** Сторінка в споруді на місці старої «бочки з книжкою»: лежить на підлозі, подарунок загорнуто в неї. */
    static void worldgen(ForestSites.Sink s, int x, int y, int z, ItemStack gift, String title, String body, int clue) {
        if (!s.contains(x, z)) return;
        RandomSource random = RandomSource.create(x * 341873128712L ^ z * 132897987541L ^ y);
        int kind = kindFor(title);
        s.state(x, y, z, state(kind, gift, random));
        if (s.world.getBlockEntity(new BlockPos(x, y, z)) instanceof PageEntity e)
            e.fill(note(title, body, kind, clue), gift);
    }

    // ================================================================ мандрівні сторінки

    /** Раз на кілька хвилин ліс підкидає попереду, у невидному місці, сторінку, яку гравець ще не читав. */
    static void tick(ServerPlayer player, HiddenForests.Forest forest) {
        ServerLevel level = player.serverLevel();
        var data = ForestStory.data(player);
        long now = level.getGameTime();
        if (data.getLong(NEXT) == 0) data.putLong(NEXT, now + 1400);
        if (now < data.getLong(NEXT) || player.isSpectator()) return;
        int read = data.getInt(READ), offered = data.getInt(OFFERED);
        int choice = -1, seen = 0;
        for (int i = 0; i < WANDER.length; i++) {
            if ((read & 1 << i) != 0 || (offered & 1 << i) != 0) continue;
            if (player.getRandom().nextInt(++seen) == 0) choice = i;
        }
        if (choice < 0) {
            if (offered != 0 && (offered & ~read) != 0) data.putInt(OFFERED, offered & read); // нечитані знову можна підкинути
            data.putLong(NEXT, now + 6000);
            return;
        }
        BlockPos spot = Apparitions.unseenSpot(level, player, 10, 18);
        if (spot == null) return;
        BlockPos placed = place(level, spot.above(), story(WANDER[choice], WANDER_KIND[choice]), ItemStack.EMPTY, player.getRandom());
        if (placed == null) return;
        data.putInt(OFFERED, offered | 1 << choice);
        data.putLong(NEXT, now + 3600 + player.getRandom().nextInt(3600));
        // аркуш приносить вітер: шелест і кілька листочків, а не поява з повітря
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, placed.getX() + .5, placed.getY() + 1.2, placed.getZ() + .5, 6, .8, .4, .8, 0);
        level.playSound(null, placed, SoundEvents.AZALEA_LEAVES_STEP, SoundSource.AMBIENT, .7F, .8F);
    }

    static void learned(ServerPlayer player, CompoundTag tag) {
        if (tag == null) return;
        if (tag.contains("ForestClue")) ForestEvidence.learn(player, tag.getInt("ForestClue"));
        String story = tag.getString("Story");
        for (int i = 0; i < WANDER.length; i++)
            if (WANDER[i].equals(story)) {
                var data = ForestStory.data(player);
                data.putInt(READ, data.getInt(READ) | 1 << i);
            }
    }

    // ================================================================ блок

    public static final class PageBlock extends HorizontalDirectionalBlock implements EntityBlock {
        public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, KINDS - 1);
        /** Камінець або шишка, що притискає аркуш (і завжди — якщо в нього щось загорнуто). */
        public static final BooleanProperty WEIGHT = BooleanProperty.create("weight");
        /** Аркуш лежить навскіс (повернутий на 22,5°). */
        public static final BooleanProperty TILT = BooleanProperty.create("tilt");

        PageBlock() {
            super(Properties.of().noCollission().noOcclusion().instabreak().sound(SoundType.AZALEA_LEAVES)
                    .pushReaction(PushReaction.DESTROY).noLootTable());
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(KIND, TORN)
                    .setValue(WEIGHT, false).setValue(TILT, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, KIND, WEIGHT, TILT);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
            return box(2, 0, 2, 14, state.getValue(WEIGHT) ? 3 : 1, 14);
        }

        @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }

        @Override public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return side == Direction.DOWN && !canSurvive(state, level, pos) ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                    : super.updateShape(state, side, other, level, pos, otherPos);
        }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PageEntity(pos, state); }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof PageEntity page)) return InteractionResult.PASS;
            if (level.isClientSide) {
                ItemStack shown = page.page.copy();
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        net.mcreator.mythologyolenchik.client.gui.ForestPageScreen.open(shown, !page.gift.isEmpty()));
                return InteractionResult.SUCCESS;
            }
            if (player instanceof ServerPlayer server) page.take(server);
            return InteractionResult.CONSUME;
        }

        @Override
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            if (!state.is(next.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof PageEntity page && !page.taken) {
                Vec3 c = Vec3.atCenterOf(pos);
                if (!page.page.isEmpty()) server.addFreshEntity(new ItemEntity(server, c.x, c.y, c.z, page.page.copy()));
                if (!page.gift.isEmpty()) server.addFreshEntity(new ItemEntity(server, c.x, c.y, c.z, page.gift.copy()));
            }
            super.onRemove(state, level, pos, next, moved);
        }
    }

    public static final class PageEntity extends BlockEntity {
        ItemStack page = ItemStack.EMPTY, gift = ItemStack.EMPTY;
        boolean taken;

        public PageEntity(BlockPos pos, BlockState state) { super(entity, pos, state); }

        void fill(ItemStack page, ItemStack gift) {
            this.page = page.copy();
            this.gift = gift.copy();
            setChanged();
        }

        void take(ServerPlayer player) {
            ServerLevel level = player.serverLevel();
            taken = true;
            learned(player, page.getTag());
            if (!page.isEmpty() && !player.getInventory().add(page.copy())) player.drop(page.copy(), false);
            if (!gift.isEmpty()) {
                if (!player.getInventory().add(gift.copy())) player.drop(gift.copy(), false);
                player.displayClientMessage(Component.translatable("forest.mythology_olenchik.page.wrapped", gift.getHoverName()), true);
            }
            level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, .9F, .85F + level.random.nextFloat() * .3F);
            level.removeBlock(worldPosition, false);
        }

        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            if (!page.isEmpty()) tag.put("Page", page.save(new CompoundTag()));
            if (!gift.isEmpty()) tag.put("Gift", gift.save(new CompoundTag()));
        }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            page = tag.contains("Page") ? ItemStack.of(tag.getCompound("Page")) : ItemStack.EMPTY;
            gift = tag.contains("Gift") ? ItemStack.of(tag.getCompound("Gift")) : ItemStack.EMPTY;
        }

        @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

        @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    }

    // ================================================================ предмет

    public static final class PageItem extends Item {
        PageItem() { super(new Properties().stacksTo(1)); }

        @Override public Component getName(ItemStack stack) { return title(stack.getTag()); }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("forest.mythology_olenchik.page.kind." + kind(stack)).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }

        /** ПКМ по верху блока — покласти аркуш на землю (його й далі можна прочитати чи підняти). */
        @Override
        public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext ctx) {
            Player player = ctx.getPlayer();
            if (player == null || player.isShiftKeyDown() || ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
            if (copyFromBook(player, ctx.getHand())) return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
            Level level = ctx.getLevel();
            BlockPos pos = ctx.getClickedPos().above();
            BlockState here = level.getBlockState(pos);
            if (!(here.isAir() || here.canBeReplaced() && here.getFluidState().isEmpty())) return InteractionResult.PASS;
            BlockState st = block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, player.getDirection().getOpposite())
                    .setValue(PageBlock.KIND, kind(ctx.getItemInHand())).setValue(PageBlock.TILT, level.random.nextInt(3) == 0);
            if (!st.canSurvive(level, pos)) return InteractionResult.PASS;
            if (!level.isClientSide) {
                level.setBlock(pos, st, 3);
                if (level.getBlockEntity(pos) instanceof PageEntity page) page.fill(ctx.getItemInHand().copyWithCount(1), ItemStack.EMPTY);
                if (!player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, .8F, 1.1F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        /**
         * Книга з пером у другій руці — переписати її текст на аркуш: перший рядок стає назвою, решта — текстом. Писати
         * можна на чистих аркушах і на власних (знайдені лісові записки лишаються як є).
         */
        static boolean copyFromBook(Player player, InteractionHand hand) {
            ItemStack page = player.getItemInHand(hand);
            ItemStack book = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!book.is(net.minecraft.world.item.Items.WRITABLE_BOOK)) return false;
            CompoundTag t = page.getTag();
            if (t != null && t.contains("Story")) {
                if (!player.level().isClientSide) player.displayClientMessage(Component.literal("§7Це чужа записка — на ній не пишуть. Візьми чистий аркуш."), true);
                return true;
            }
            var pages = book.getTag() == null ? null : book.getTag().getList("pages", net.minecraft.nbt.Tag.TAG_STRING);
            if (pages == null || pages.isEmpty() || pages.getString(0).isBlank()) {
                if (!player.level().isClientSide) player.displayClientMessage(Component.literal("§7Спершу напиши щось у книзі з пером — аркуш перепише її текст."), true);
                return true;
            }
            if (!player.level().isClientSide) {
                StringBuilder all = new StringBuilder();
                for (int i = 0; i < Math.min(3, pages.size()); i++) all.append(i > 0 ? "\n" : "").append(pages.getString(i));
                String text = all.toString().strip();
                int nl = text.indexOf('\n');
                String title = (nl > 0 ? text.substring(0, nl) : text).strip();
                if (title.length() > 32) title = title.substring(0, 32);
                CompoundTag tag = page.getOrCreateTag();
                tag.putString("Title", title);
                tag.putString("Body", nl > 0 ? text.substring(nl + 1).strip() : "");
                tag.putString("Author", player.getName().getString());
                if (!tag.contains("Kind")) tag.putInt("Kind", TORN);
                player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, .8F, 1.2F);
                player.displayClientMessage(Component.literal("§7Переписано на аркуш: «" + title + "»."), true);
            }
            return true;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (copyFromBook(player, hand)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            if (player.isShiftKeyDown())
                return net.mcreator.mythologyolenchik.decor.DecorPicker.open(level, player, hand);
            if (level.isClientSide) {
                ItemStack shown = stack.copy();
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        net.mcreator.mythologyolenchik.client.gui.ForestPageScreen.open(shown, false));
            } else if (player instanceof ServerPlayer server) learned(server, stack.getTag());
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    // доступ для екрана
    public static Component screenTitle(ItemStack stack) { return title(stack.getTag()); }
    public static Component screenBody(ItemStack stack) { return body(stack.getTag()); }
    public static int screenKind(ItemStack stack) { return kind(stack); }
    public static String screenStory(ItemStack stack) { return stack.getTag() == null ? "" : stack.getTag().getString("Story"); }
}
