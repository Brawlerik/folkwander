package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelReader;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/**
 * Пил на підлозі занедбаної хати. Тонший за килим шар (як сніг), крізь який можна пройти,
 * але він трохи сповільнює і здіймається хмаркою під ногами.
 * Зламати його не можна (лише в творчому режимі) — тільки змести віником (BroomItem). Нічого не випадає.
 * Ставити його гравець не може — він з'являється сам (див. HouseDecay).
 */
public class DustBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 0.5, 16);

	public DustBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).sound(SoundType.SAND).strength(-1.0F, 3600000.0F).noCollission().noOcclusion()
				.noLootTable().speedFactor(0.7F).pushReaction(PushReaction.BLOCK));
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
		return world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP);
	}

	/** Блок під пилом зламали — пил розлітається хмаркою ("пух!"). */
	@Override
	public void neighborChanged(BlockState state, Level world, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
		if (canSurvive(state, world, pos))
			return;
		world.removeBlock(pos, false);
		if (world instanceof ServerLevel server) {
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.02);
			server.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 4, 0.25, 0.05, 0.25, 0.01);
			server.playSound(null, pos, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.6f, 1.4f);
		}
	}

	@Override
	public void entityInside(BlockState state, Level world, BlockPos pos, Entity entity) {
		// пил здіймається з-під ніг
		if (world.isClientSide() && entity.getDeltaMovement().horizontalDistanceSqr() > 0.001 && world.getRandom().nextInt(4) == 0)
			world.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), entity.getX() + (world.getRandom().nextDouble() - 0.5) * 0.4, pos.getY() + 0.1,
					entity.getZ() + (world.getRandom().nextDouble() - 0.5) * 0.4, 0, 0.05, 0);
		if (world instanceof ServerLevel server && entity instanceof Player player && !player.isCreative() && !player.isSpectator())
			maybeSneeze(server, player);
	}

	private static final String SNEEZE_TAG = "mythology_olenchik_next_sneeze";

	/** Гравець у пилу час від часу чхає: трохи слабшає, витрачає сили й аж відсахується. */
	private static void maybeSneeze(ServerLevel level, Player player) {
		CompoundTag data = player.getPersistentData();
		long now = level.getGameTime();
		if (now < data.getLong(SNEEZE_TAG) || level.random.nextInt(player.getDeltaMovement().horizontalDistanceSqr() > 0.001 ? 40 : 120) != 0)
			return;
		data.putLong(SNEEZE_TAG, now + 160 + level.random.nextInt(200));
		Vec3 look = player.getViewVector(1.0F);
		Vec3 nose = player.getEyePosition().add(look.scale(0.4));
		level.sendParticles(ParticleTypes.SNEEZE, nose.x, nose.y - 0.1, nose.z, 6, look.x * 0.2, 0.05, look.z * 0.2, 0.08);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, HomeContent.dust.defaultBlockState()), player.getX(), player.getY() + 0.1, player.getZ(), 10, 0.4, 0.05, 0.4, 0.03);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 0.9f, 1.3f + level.random.nextFloat() * 0.2f);
		player.displayClientMessage(Component.literal("§7Апчхи! §8Пил лоскоче в носі..."), true);
		player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0, false, true));
		player.causeFoodExhaustion(0.6F);
		player.push(-look.x * 0.25, 0.08, -look.z * 0.25);
		player.hurtMarked = true;
	}
}
