package net.mcreator.mythologyolenchik.home;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;

import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;

import javax.annotation.Nullable;

/**
 * Підкова над дверима — оберіг. Ріжками догори, щоб «тримала» щастя.
 * Двері, над якими (на 1–3 блоки вище й до 2 убік) висить підкова:
 *  - нечисть не виламає (зомбі не ламають двері);
 *  - уночі ніхто не ходить хатою й не рипить дверима (лихо NIGHT_NOISES не стається);
 *  - хто прокинувся в хаті з підковою — має удачу на півдня.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public class HorseshoeBlock extends WallDecorBlock {
	public HorseshoeBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).strength(1.0F), 3, 3, 13, 13);
	}

	/** Чи двері біля pos (будь-яка половина) береже підкова. */
	public static boolean protects(BlockGetter level, BlockPos doorPos) {
		if (HomeContent.horseshoe == null)
			return false;
		BlockState s = level.getBlockState(doorPos);
		BlockPos lower = s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? doorPos.below() : doorPos;
		for (BlockPos p : BlockPos.betweenClosed(lower.offset(-2, 2, -2), lower.offset(2, 4, 2)))
			if (level.getBlockState(p).is(HomeContent.horseshoe))
				return true;
		return false;
	}

	/** Чи є підкова над будь-якими дверима біля pos (у межах r). */
	public static boolean nearProtectedDoor(Level level, BlockPos pos, int r) {
		if (HomeContent.horseshoe == null)
			return false;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -3, -r), pos.offset(r, 4, r)))
			if (level.getBlockState(p).is(HomeContent.horseshoe))
				for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -4, -2), p.offset(2, -2, 2)))
					if (level.getBlockState(q).getBlock() instanceof DoorBlock)
						return true;
		return false;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (level.isClientSide() || !(placer instanceof Player p))
			return;
		boolean overDoor = false;
		for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, -4, -2), pos.offset(2, -2, 2)))
			if (level.getBlockState(q).getBlock() instanceof DoorBlock)
				overDoor = true;
		if (overDoor) {
			if (Quests.isActive(p, Quest.HORSESHOE))
				Quests.complete(p, Quest.HORSESHOE);
			p.displayClientMessage(Component.literal("§7Підкова над дверима — тепер лихо не перейде порогу."), true);
		} else {
			p.displayClientMessage(Component.literal("§7Підкову вішають над дверима — тоді вона береже хату."), true);
		}
	}

	@SubscribeEvent
	public static void onDestroyBlock(LivingDestroyBlockEvent event) {
		if (event.getState().getBlock() instanceof DoorBlock && protects(event.getEntity().level(), event.getPos()))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onWakeUp(PlayerWakeUpEvent event) {
		Player p = event.getEntity();
		if (p.level().isClientSide() || event.updateLevel())
			return;
		if (nearProtectedDoor(p.level(), p.blockPosition(), 8)) {
			p.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 60 * 10, 0));
			p.displayClientMessage(Component.literal("§7Підкова над дверима — на щастя."), true);
		}
	}
}
