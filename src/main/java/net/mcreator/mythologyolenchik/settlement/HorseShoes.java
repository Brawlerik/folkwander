package net.mcreator.mythologyolenchik.settlement;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HorseShoes {
	private HorseShoes() {}

	static final int OWN = 1851, KIT = 1852;
	static final int LABOUR = 20;
	public static final int PRICE = 24;
	public static final int LIFE = 12000;
	public static final String WEAR = "FittedWear";
	private static final String FITTED = "MOFittedShoes";
	private static final UUID SPEED = UUID.fromString("fd6ccace-41a2-43e3-9930-96ca987c9b21");
	private static final AttributeModifier BONUS = new AttributeModifier(SPEED, "Fitted horseshoes", .5, AttributeModifier.Operation.MULTIPLY_TOTAL);
	private static final Map<Horse, Travel> TRAVEL = new WeakHashMap<>();
	private static final Map<Horse, SimpleContainer> MENUS = new WeakHashMap<>();

	private static final class Travel {
		Vec3 last;
		double blocks;
	}

	public static boolean fitted(Horse horse) {
		var attr = horse.getAttribute(Attributes.MOVEMENT_SPEED);
		return attr != null && attr.getModifier(SPEED) != null;
	}

	static int life(Horse horse) {
		return Math.max(0, Math.min(LIFE, horse.getPersistentData().getInt(FITTED)));
	}

	static void life(Horse horse, int left) {
		if (left > 0)
			horse.getPersistentData().putInt(FITTED, Math.min(LIFE, left));
		else
			horse.getPersistentData().remove(FITTED);
		var attr = horse.getAttribute(Attributes.MOVEMENT_SPEED);
		if (attr != null) {
			if (left > 0 && attr.getModifier(SPEED) == null)
				attr.addTransientModifier(BONUS);
			else if (left <= 0)
				attr.removeModifier(SPEED);
		}
		var view = MENUS.get(horse);
		if (view != null)
			view.setItem(0, display(horse));
	}

	private static ItemStack display(Horse horse) {
		int life = life(horse);
		if (life <= 0)
			return ItemStack.EMPTY;
		ItemStack shoes = new ItemStack(HomeContent.horseshoeItem, 4);
		shoes.getOrCreateTag().putInt(WEAR, life);
		return shoes;
	}

	@SubscribeEvent
	public static void join(EntityJoinLevelEvent event) {
		if (!event.getLevel().isClientSide() && event.getEntity() instanceof Horse horse && life(horse) > 0)
			life(horse, life(horse));
	}

	@SubscribeEvent
	public static void tick(LivingEvent.LivingTickEvent event) {
		if (!(event.getEntity() instanceof Horse horse) || horse.level().isClientSide() || life(horse) <= 0)
			return;
		Travel travel = TRAVEL.computeIfAbsent(horse, key -> new Travel());
		Vec3 now = horse.position();
		Vec3 previous = travel.last;
		travel.last = now;
		if (previous == null || !horse.onGround() || horse.isInWater() || horse.isPassenger())
			return;
		double step = now.subtract(previous).horizontalDistance();
		if (step < .015 || step > 2.5)
			return;
		travel.blocks += step;
		int spent = (int) travel.blocks;
		if (spent == 0)
			return;
		travel.blocks -= spent;
		int left = Math.max(0, life(horse) - spent);
		life(horse, left);
		if (left == 0) {
			TRAVEL.remove(horse);
			horse.level().playSound(null, horse.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.NEUTRAL, .7F, .85F);
			if (horse.getControllingPassenger() instanceof ServerPlayer rider)
				rider.displayClientMessage(Component.translatable("message.mythology_olenchik.horseshoes_broken"), true);
		}
	}

	@SubscribeEvent
	public static void open(PlayerContainerEvent.Open event) {
		if (event.getContainer() instanceof HorseInventoryMenu menu && menu.horse instanceof Horse horse) {
			addSlot(menu, MENUS.computeIfAbsent(horse, key -> new SimpleContainer(display(key))));
			menu.broadcastChanges();
		}
	}

	public static void addSlot(HorseInventoryMenu menu, SimpleContainer view) {
		if (!(menu.horse instanceof Horse) || menu.slots.size() != 38)
			return;
		menu.addSlot(new Slot(view, 0, 8, 54) {
			@Override
			public boolean mayPlace(ItemStack stack) { return false; }

			@Override
			public boolean mayPickup(Player player) { return false; }
		});
	}

	private static boolean available(Horse horse, ServerPlayer player) {
		return horse.isAlive() && !horse.isBaby() && (horse.getOwnerUUID() == null || player.getUUID().equals(horse.getOwnerUUID()))
				&& (!(horse.getFirstPassenger() instanceof Player rider) || rider == player)
				&& (!(horse.getLeashHolder() instanceof Player holder) || holder == player);
	}

	static Horse target(ServerPlayer player, SettlerEntity smith) {
		if (player.getVehicle() instanceof Horse mount && available(mount, player) && mount.distanceToSqr(smith) <= 81)
			return mount;
		var nearby = player.serverLevel().getEntitiesOfClass(Horse.class, smith.getBoundingBox().inflate(9), horse -> available(horse, player));
		for (Horse horse : nearby)
			if (horse.getLeashHolder() == player && horse.distanceToSqr(smith) <= 81)
				return horse;
		return nearby.stream().filter(horse -> horse.distanceToSqr(smith) <= 25)
				.min(Comparator.comparingDouble(smith::distanceToSqr)).orElse(null);
	}

	static void options(ServerPlayer player, SettlerEntity smith, net.minecraft.nbt.ListTag options) {
		var horse = target(player, smith);
		if (horse == null || life(horse) == LIFE)
			return;
		String name = horse.getDisplayName().getString();
		Services.opt(options, "Підкувати " + name + " · свої 4 підкови · " + Economy.format(LABOUR), OWN);
		Services.opt(options, "Підкувати " + name + " · з підковами · " + Economy.format(LABOUR + 4 * PRICE), KIT);
	}

	static void smith(ServerPlayer player, SettlerEntity smith, boolean withKit) {
		Horse horse = target(player, smith);
		if (horse == null) {
			Dialogue.open(player, smith, "Підведи коня до мене, тримай на повідку або під'їдь верхи.");
			return;
		}
		if (life(horse) == LIFE) {
			Dialogue.open(player, smith, "У коня вже чотири нові підкови.");
			return;
		}
		int cost = LABOUR + (withKit ? 4 * PRICE : 0);
		ItemStack material = withKit ? ItemStack.EMPTY : new ItemStack(HomeContent.horseshoeItem, 4);
		if (!player.getAbilities().instabuild && !Economy.transact(player.getInventory(), -cost, material, ItemStack.EMPTY)) {
			Dialogue.open(player, smith, withKit ? "За чотири підкови й роботу разом — " + Economy.format(cost) + "."
					: "Потрібні чотири підкови й " + Economy.format(cost) + " за роботу.");
			return;
		}
		TRAVEL.remove(horse);
		life(horse, LIFE);
		smith.getLookControl().setLookAt(horse);
		smith.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		player.serverLevel().playSound(null, horse.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, .55F, 1.12F);
		Dialogue.open(player, smith, "Готово, чотири підкови тримаються. Поки цілі, кінь бігтиме швидше.");
	}
}

