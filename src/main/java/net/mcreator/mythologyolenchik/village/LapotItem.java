package net.mcreator.mythologyolenchik.village;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.home.TowelBlock;
import net.mcreator.mythologyolenchik.home.HomeScanner;
import net.mcreator.mythologyolenchik.home.HomeMemory;
import net.mcreator.mythologyolenchik.entity.DomovykIdentity;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;

import java.util.List;

/**
 * Личак із домовиком-сиротою. Його несуть додому й уночі випускають на свою піч (ПКМ по печі).
 * Хата має бути під дахом, з рушником на стіні, не проклята, і без іншого домовика.
 * Якщо личак викинути чи загинути з ним — сирота повертається на свою стару піч у пустку.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public class LapotItem extends Item {
	public LapotItem() {
		super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	}

	public static ItemStack create(DomovykIdentity id, BlockPos origin, ServerLevel level) {
		ItemStack s = new ItemStack(net.mcreator.mythologyolenchik.home.HomeContent.lapotItem);
		CompoundTag t = s.getOrCreateTag();
		t.putInt("Identity", id.pack());
		t.putLong("Origin", origin.asLong());
		t.putString("Dim", level.dimension().location().toString());
		return s;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		Player p = ctx.getPlayer();
		BlockPos pos = ctx.getClickedPos();
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof AbstractFurnaceBlock))
			return InteractionResult.PASS;
		if (level.isClientSide() || p == null)
			return InteractionResult.SUCCESS;
		ServerLevel sl = (ServerLevel) level;
		ItemStack stack = ctx.getItemInHand();
		DomovykIdentity id = DomovykIdentity.unpack(stack.getOrCreateTag().getInt("Identity"));
		String who = "§6" + id.name() + " §7(з личака): §f";
		if (level.isDay()) {
			p.displayClientMessage(Component.literal(who + "Удень? Ні-ні, ми, домовики, у хату входимо тільки вночі."), true);
			return InteractionResult.CONSUME;
		}
		HomeScanner.Home home = HomeScanner.scan(sl, pos.above());
		if (home.outdoors) {
			p.displayClientMessage(Component.literal(who + "Та тут і даху нема! Яка ж це хата?"), true);
			return InteractionResult.CONSUME;
		}
		if (HomeMemory.get(sl).isCursed(pos)) {
			p.displayClientMessage(Component.literal(who + "Ой, ні... Тут когось із наших скривдили, лихом тхне. Спершу очисти хату зіллям."), false);
			return InteractionResult.CONSUME;
		}
		boolean towel = false;
		for (BlockPos b : home.blocks)
			if (sl.getBlockState(b).getBlock() instanceof TowelBlock)
				towel = true;
		if (!towel) {
			p.displayClientMessage(Component.literal(who + "Холодна хата, чужа... Ні рушника на стіні, ні обереги. Не піду я в таку."), false);
			return InteractionResult.CONSUME;
		}
		if (!sl.getEntitiesOfClass(DomovykEntity.class, new AABB(pos).inflate(24)).isEmpty()) {
			p.displayClientMessage(Component.literal(who + "Тут уже є господар. Двом домовикам під одним дахом не жити."), true);
			return InteractionResult.CONSUME;
		}
		BlockPos at = pos.above();
		if (!sl.getBlockState(at).isAir())
			at = pos.relative(ctx.getClickedFace());
		DomovykEntity d = DomovykEntity.spawnInvited(sl, at, id, p);
		if (d == null)
			return InteractionResult.FAIL;
		stack.shrink(1);
		DomovykEntity.markHadDomovyk(p);
		sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
		sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.1);
		sl.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1f, 1f);
		p.sendSystemMessage(Component.literal("§6" + id.name() + ": §fОт і рушник, і піч тепла... Дякую, господарю. Буду тепер твою хату берегти."));
		Quests.complete(p, Quest.INVITE);
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> list, TooltipFlag flag) {
		CompoundTag t = stack.getTag();
		if (t != null && t.contains("Identity")) {
			DomovykIdentity id = DomovykIdentity.unpack(t.getInt("Identity"));
			list.add(Component.literal("§7У личаку тихенько сопе §6" + id.name()));
			list.add(Component.literal("§8Вдача: " + id.character.title + " — " + id.character.desc));
		}
		list.add(Component.literal("§8Уночі ПКМ по печі у своїй хаті (з рушником)."));
	}

	// ------------------------------------------------------------------ загубили личак — сирота повертається додому

	private static void returnHome(ServerLevel any, ItemStack stack) {
		CompoundTag t = stack.getTag();
		if (t == null || !t.contains("Origin"))
			return;
		ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(t.getString("Dim")));
		ServerLevel level = any.getServer().getLevel(dim);
		if (level != null)
			OldLapotBlock.restore(level, BlockPos.of(t.getLong("Origin")));
	}

	@SubscribeEvent
	public static void onToss(ItemTossEvent event) {
		ItemStack s = event.getEntity().getItem();
		if (s.getItem() instanceof LapotItem && event.getPlayer().level() instanceof ServerLevel sl) {
			event.setCanceled(true);
			returnHome(sl, s);
			event.getPlayer().displayClientMessage(Component.literal("§7Личак вислизнув із рук і зник — дід повернувся на свою стару піч у пустці."), false);
		}
	}

	@SubscribeEvent
	public static void onDrops(LivingDropsEvent event) {
		if (!(event.getEntity() instanceof Player) || !(event.getEntity().level() instanceof ServerLevel sl))
			return;
		event.getDrops().removeIf(e -> {
			ItemStack s = e.getItem();
			if (s.getItem() instanceof LapotItem) {
				returnHome(sl, s);
				return true;
			}
			return false;
		});
	}
}
