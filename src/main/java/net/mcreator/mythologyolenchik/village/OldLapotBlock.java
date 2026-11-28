package net.mcreator.mythologyolenchik.village;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.entity.DomovykIdentity;

/**
 * Старий личак на холодній печі в пустці. У ньому живе сирота-домовик, що лишився без хати.
 * Уночі, коли піч під личаком знову горить, він озивається. Пригостиш тим, що він любить, — піде з тобою в личаку.
 * Хто він (ім'я, вдача, смаки) — визначає місце пустки, тож це завжди той самий дід.
 */
public class OldLapotBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape SHAPE = Block.box(4, 0, 2, 12, 4, 14);

	/** Загадки: що дід любить (сирота соромиться сказати прямо). */
	private static final String[] RIDDLES = {"Явдоха, бувало, ставила мені те, що бджілки носять...", "Бувало, лишала мені глечик білого, від корівки...",
			"Пахло в хаті, як Явдоха пекла те, що всьому голова...", "Восени Явдоха пекла щось солодке з того, що росте на баштані...",
			"Іван носив мені з лісу жменьку солодкого, що на кущиках росте...", "Пам'ятаю, з печі виймали щось у шкірці, гаряче, розсипчасте...",
			"Онуки сусідські, бувало, крихти солодкі лишали, круглі такі...", "Іван, малим, ділився зі мною тим, що з дерева в садку падає...",
			"Червона страва в мисці — з буряком, — ох і пахло ж...", "Іван вудив у ставку, а Явдоха смажила... пам'ятаю той дух..."};

	public OldLapotBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.GRASS).strength(0.3F).noOcclusion().randomTicks());
		registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	public static DomovykIdentity orphanAt(ServerLevel level, BlockPos pos) {
		return DomovykIdentity.fromSeed(pos.asLong() ^ level.getSeed());
	}

	private static boolean awake(Level level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return !level.isDay() && below.getBlock() instanceof AbstractFurnaceBlock && below.getValue(AbstractFurnaceBlock.LIT);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (awake(level, pos) && random.nextInt(3) == 0)
			level.addParticle(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 0, 0.02, 0);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide())
			return InteractionResult.SUCCESS;
		ServerLevel sl = (ServerLevel) level;
		if (!awake(level, pos)) {
			player.displayClientMessage(Component.literal(level.isDay() ? "§7Старий личак на холодній печі. Удень тут тихо, наче й нема нікого..."
					: "§7Із личака ледь чутно зітхнуло... Піч холодна. Може, розпалити?"), true);
			return InteractionResult.CONSUME;
		}
		DomovykIdentity id = orphanAt(sl, pos);
		ItemStack stack = player.getItemInHand(hand);
		String who = "§6Голос із личака: §f";
		DomovykIdentity.Food food = DomovykIdentity.Food.of(stack);
		if (food == null) {
			player.displayClientMessage(Component.literal(who + "Тепло... Давно вже ніхто не палив цієї печі. Хто ти, добра душе? Я тут сам-один лишився... " + RIDDLES[id.likes.ordinal()]),
					false);
			if (!Quests.isStarted(player, Quest.INVITE))
				Quests.start(player, Quest.INVITE);
			Quests.reach(player, Quest.INVITE, 1);
			return InteractionResult.CONSUME;
		}
		if (!player.getAbilities().instabuild)
			stack.shrink(1);
		sl.playSound(null, pos, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.8f, 1.3f);
		if (food != id.likes) {
			player.displayClientMessage(Component.literal(who + "Дякую... але не те. " + RIDDLES[id.likes.ordinal()]), false);
			return InteractionResult.CONSUME;
		}
		// вгадав — сирота йде з гравцем
		ItemStack lapot = LapotItem.create(id, pos, sl);
		level.removeBlock(pos, false);
		if (!player.getInventory().add(lapot))
			player.drop(lapot, false);
		sl.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
		sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1f, 1.2f);
		player.sendSystemMessage(Component.literal(who + "Ох... " + id.likes.name + "! Як у Явдохи... Я — " + id.name() + ". Візьмеш мене до себе? Неси в цьому личаку, тільки не загуби."));
		player.sendSystemMessage(Component.literal("§8(Удома вночі ПКМ личаком по печі. У хаті має бути рушник на стіні, і хата не може бути проклята.)"));
		if (!Quests.isStarted(player, Quest.INVITE))
			Quests.start(player, Quest.INVITE);
		Quests.reach(player, Quest.INVITE, 2);
		return InteractionResult.CONSUME;
	}

	/** Повертає сироту на його піч (коли личак загубили). */
	public static void restore(ServerLevel level, BlockPos pos) {
		if (HomeContent.oldLapot != null && (level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced()))
			level.setBlock(pos, HomeContent.oldLapot.defaultBlockState(), 3);
	}
}
