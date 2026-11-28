package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;

import java.util.List;

/**
 * Пучок зілля: папороть, кульбаба, волошка, перев'язані ниткою. Ним обкурюють хату, звідки прогнали господаря:
 * затисни ПКМ у прибраній проклятій хаті — прокляття зникає, і можна шукати нового домовика.
 */
public class HerbBundleItem extends Item {
	public HerbBundleItem() {
		super(new Item.Properties().stacksTo(16));
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.BOW;
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 80;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		if (level instanceof ServerLevel sl && remaining % 4 == 0) {
			sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, entity.getX(), entity.getY() + 1.3, entity.getZ(), 1, 0.3, 0.1, 0.3, 0.01);
			sl.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY() + 1.2, entity.getZ(), 4, 0.6, 0.3, 0.6, 0.01);
			if (remaining % 20 == 0)
				sl.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.PLAYERS, 0.8f, 1.2f);
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (!(level instanceof ServerLevel sl) || !(entity instanceof Player p))
			return stack;
		HomeMemory mem = HomeMemory.get(sl);
		BlockPos curse = mem.cursedNear(p.blockPosition());
		if (curse == null) {
			p.displayClientMessage(Component.literal("§7Пахне зіллям... Тут і так чисто — лиха в цій хаті нема."), true);
			return stack;
		}
		HomeScanner.Home home = HomeScanner.scan(sl, curse);
		if (!home.outdoors && !HouseDecay.findMess(sl, home).isEmpty()) {
			p.displayClientMessage(Component.literal("§7Дим чіпляється за пил і павутиння й не йде в кути. Спершу прибери хату."), false);
			return stack;
		}
		mem.uncurse(curse);
		if (!p.getAbilities().instabuild)
			stack.shrink(1);
		sl.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 30, 2, 1, 2, 0.02);
		sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.8f);
		p.sendSystemMessage(Component.literal("§aДим зілля пройшов по всіх кутках — лихо вийшло з хати. Тепер вона чекає на нового господаря."));
		if (Quests.isActive(p, Quest.BANISHED)) {
			Quests.complete(p, Quest.BANISHED);
			Quests.start(p, Quest.INVITE);
		}
		return stack;
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> list, TooltipFlag flag) {
		list.add(Component.literal("§7Папороть, кульбаба й волошка, перев'язані ниткою."));
		list.add(Component.literal("§8Затисни ПКМ у прибраній хаті, щоб обкурити її."));
	}
}
