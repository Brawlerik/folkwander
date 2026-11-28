package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Holder;

import java.util.function.Supplier;

/** Кобза, трембіта, скрипка, ліра: грає пентатоніку; жителі поруч радіють. */
public class InstrumentItem extends Item {
	private static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16};
	private final Supplier<Holder<SoundEvent>> sound;
	private final int cooldown;

	public InstrumentItem(Item.Properties props, Supplier<Holder<SoundEvent>> sound, int cooldown) {
		super(props.stacksTo(1));
		this.sound = sound;
		this.cooldown = cooldown;
	}

	public SoundEvent sound() {
		return sound.get().value();
	}

	/** Висота для кроку ладу; трембіта має свої натуральні тони. */
	public float pitchFor(int step) {
		return pitch(step);
	}

	/** Бурдон, що звучить разом із мелодією (ліра); null — нема. */
	public SoundEvent drone() {
		return null;
	}

	public static float pitch(int step) {
		return (float) Math.pow(2, (SCALE[Math.floorMod(step, SCALE.length)] - 12) / 12.0);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack st = player.getItemInHand(hand);
		if (!level.isClientSide) {
			level.playSound(null, player.blockPosition(), sound(), SoundSource.PLAYERS, 1.2F, pitchFor(level.random.nextInt(SCALE.length)));
			if (drone() != null)
				level.playSound(null, player.blockPosition(), drone(), SoundSource.PLAYERS, .55F, .5F);
			((ServerLevel) level).sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 2.1, player.getZ(), 1, 0.3, 0.1, 0.3, level.random.nextDouble());
			net.mcreator.mythologyolenchik.settlement.Emotions.music(player);
		}
		player.getCooldowns().addCooldown(this, cooldown);
		return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
	}
}
