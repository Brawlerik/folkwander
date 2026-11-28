package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.sky.AirShipEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Піднебесся (N1): окремий вимір летючих островів. Корабель, піднятий вище 230, підхоплює хмарна течія — під час
 * переходу гравцеві темніє в очах (хмари), і він уже в Піднебессі на тому самому кораблі. Униз — так само, нижче 25.
 * Хто впаде з острова, того вітер приносить назад на пристань. Перший острів — стара пристань без маяка.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class SkyWorld {
	public static final ResourceKey<Level> SKY = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("mythology_olenchik", "sky"));
	static final String DATA = "SkyHarbor";
	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	record Pending(UUID ship, ResourceKey<Level> dim, int at) {
	}

	private SkyWorld() {
	}

	static void wire() {
		Story.TALKERS.put("keeper", SkyWorld::talkKeeper);
	}

	static CompoundTag harbor(ServerLevel any) {
		var data = SettlementData.get(any.getServer().overworld());
		if (!data.global.contains(DATA))
			data.global.put(DATA, new CompoundTag());
		return data.global.getCompound(DATA);
	}

	static void changed(ServerLevel any) {
		SettlementData.get(any.getServer().overworld()).changed();
	}

	public static boolean inSky(Entity e) {
		return e.level().dimension() == SKY;
	}

	// ================================================================ переходи

	public static void shipTick(AirShipEntity ship) {
		if (!(ship.getControllingPassenger() instanceof ServerPlayer p) || ship.tickCount % 5 != 0)
			return;
		ServerLevel level = (ServerLevel) ship.level();
		if (level.dimension() == Level.OVERWORLD && ship.getY() > 230 && Quests.isDone(p, Quest.SHIP_K5)) {
			ServerLevel sky = level.getServer().getLevel(SKY);
			if (sky != null)
				carry(p, ship, sky, 180);
		} else if (level.dimension() == SKY && ship.getY() < 25)
			carry(p, ship, level.getServer().overworld(), 215);
	}

	/** Перенести корабель із керманичем в інший вимір (хмарна течія). */
	static void carry(ServerPlayer p, AirShipEntity ship, ServerLevel to, double y) {
		double x = ship.getX(), z = ship.getZ();
		float yaw = ship.getYRot();
		p.stopRiding();
		ship.discard();
		p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false));
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false));
		p.teleportTo(to, x, y + SkyShip.SHIP_Y + 1, z, yaw, p.getXRot());
		AirShipEntity again = AirShipEntity.spawn(to, new Vec3(x, y, z), yaw);
		if (again != null)
			PENDING.put(p.getUUID(), new Pending(again.getUUID(), to.dimension(), p.server.getTickCount() + 8));
		to.playSound(null, BlockPos.containing(x, y, z), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, .6F, .7F);
		if (to.dimension() == SKY) {
			p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§bХмари розступилися — під кілем пливуть острови Піднебесся."));
			arrived(p, to, x, y, z, yaw);
		} else
			p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7Корабель пірнув у хмари й вийшов над рідною землею."));
	}

	@SubscribeEvent
	public static void serverTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || PENDING.isEmpty())
			return;
		int now = event.getServer().getTickCount();
		PENDING.entrySet().removeIf(en -> {
			Pending pd = en.getValue();
			if (now < pd.at)
				return false;
			ServerPlayer p = event.getServer().getPlayerList().getPlayer(en.getKey());
			ServerLevel l = event.getServer().getLevel(pd.dim);
			if (p != null && l != null && p.level() == l && l.getEntity(pd.ship) instanceof AirShipEntity s)
				p.startRiding(s, true);
			return true;
		});
	}

	/** Падіння з острова: вітер повертає на пристань. */
	@SubscribeEvent
	public static void playerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 10 != 3 || !inSky(p))
			return;
		ServerLevel level = p.serverLevel();
		if (p.getY() < 8 && !p.isPassenger() && !p.isSpectator()) {
			CompoundTag h = harbor(level);
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
			p.fallDistance = 0;
			if (h.contains("At")) {
				BlockPos at = BlockPos.of(h.getLong("At"));
				p.teleportTo(level, at.getX() + .5, at.getY() + 2, at.getZ() + .5, p.getYRot(), p.getXRot());
				p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7Вітер підхопив тебе й поклав на дошки пристані."));
			} else {
				ServerLevel ow = level.getServer().overworld();
				BlockPos s = ow.getSharedSpawnPos();
				p.teleportTo(ow, s.getX() + .5, Builder.realGround(ow, s.getX(), s.getZ()) + 1, s.getZ() + .5, p.getYRot(), p.getXRot());
			}
		}
		if (Quests.isActive(p, Quest.SKY_N1) && Quests.step(p, Quest.SKY_N1) == 1 && p.tickCount % 20 == 3) {
			CompoundTag h = harbor(level);
			if (h.getInt("Tied") == 7 && h.contains("Fire") && level.getBlockState(BlockPos.of(h.getLong("Fire"))).getOptionalValue(CampfireBlock.LIT).orElse(false)) {
				Story.step(p, Quest.SKY_N1, 2, null);
				BlockPos f = BlockPos.of(h.getLong("Fire"));
				level.sendParticles(ParticleTypes.END_ROD, f.getX() + .5, f.getY() + 1, f.getZ() + .5, 40, .5, 2, .5, .02);
				Story.note(p, "Маяк вітру спалахнув — світло пішло крізь хмари аж до землі.");
			}
		}
	}

	// ================================================================ пристань

	private static void arrived(ServerPlayer p, ServerLevel sky, double x, double y, double z, float yaw) {
		CompoundTag h = harbor(sky);
		if (!h.contains("At")) {
			double r = Math.toRadians(yaw);
			int hx = (int) Math.floor(x - Math.sin(r) * 40), hz = (int) Math.floor(z + Math.cos(r) * 40), hy = 170;
			BlockPos at = new BlockPos(hx, hy, hz);
			for (int cx = (hx - 24) >> 4; cx <= (hx + 24) >> 4; cx++)
				for (int cz = (hz - 24) >> 4; cz <= (hz + 24) >> 4; cz++)
					sky.getChunk(cx, cz);
			h.putLong("At", at.above(1).asLong());
			buildHarbor(new Builder(sky, new BoundingBox(hx - 30, hy - 30, hz - 30, hx + 30, hy + 40, hz + 30), at, Direction.NORTH), h);
			changed(sky);
		}
		if (Quests.isActive(p, Quest.SKY_N1))
			Story.step(p, Quest.SKY_N1, 1, null);
	}

	private static void buildHarbor(Builder b, CompoundTag h) {
		BlockState stone = STONE.defaultBlockState(), moss = MOSS_BLOCK.defaultBlockState(), plank = SPRUCE_PLANKS.defaultBlockState();
		// острівець: перевернутий конус каменю з мохом зверху
		for (int x = -11; x <= 11; x++)
			for (int z = -11; z <= 11; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d > 11)
					continue;
				int depth = (int) ((11 - d) * 1.3) + 1;
				for (int y = -depth; y <= -1; y++)
					b.set(x, y, z, (x * 7 + y * 3 + z) % 11 == 0 ? ANDESITE.defaultBlockState() : stone);
				b.set(x, 0, z, d > 9.5 ? stone : moss);
			}
		// дерев'яна пристань на південь
		for (int z = 10; z <= 22; z++)
			for (int x = -2; x <= 2; x++) {
				b.set(x, 0, z, plank);
				if (Math.abs(x) == 2 && z % 4 == 2)
					b.set(x, -1, z, SPRUCE_FENCE.defaultBlockState());
			}
		// три кнехти
		int[][] bol = {{-2, 1, 14}, {2, 1, 18}, {-2, 1, 22}};
		long[] list = new long[3];
		for (int i = 0; i < 3; i++) {
			b.set(bol[i][0], bol[i][1], bol[i][2], ANDESITE_WALL.defaultBlockState());
			list[i] = b.world(bol[i][0], bol[i][1], bol[i][2]).asLong();
		}
		h.putLongArray("Bollards", list);
		h.putInt("Tied", 0);
		// маяк: кам'яна вежа з жаровнею
		for (int y = 1; y <= 12; y++)
			for (int x = -6; x <= -3; x++)
				for (int z = -6; z <= -3; z++) {
					boolean edge = x == -6 || x == -3 || z == -6 || z == -3;
					b.set(x, y, z, edge ? (y % 4 == 0 ? POLISHED_ANDESITE.defaultBlockState() : STONE_BRICKS.defaultBlockState()) : AIR.defaultBlockState());
				}
		for (int y = 1; y <= 12; y++)
			b.set(-4, y, -4, LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH));
		b.air(-4, 1, -3, -4, 2, -3);
		b.fill(-7, 13, -7, -2, 13, -2, STONE_BRICK_SLAB.defaultBlockState());
		b.set(-4, 13, -4, AIR.defaultBlockState());
		b.set(-5, 14, -5, CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		b.set(-5, 13, -5, POLISHED_ANDESITE.defaultBlockState());
		for (int[] c : new int[][] {{-7, -7}, {-2, -7}, {-7, -2}, {-2, -2}})
			b.set(c[0], 14, c[1], STONE_BRICK_WALL.defaultBlockState());
		h.putLong("Fire", b.world(-5, 14, -5).asLong());
		// хатка доглядача
		for (int x = 3; x <= 8; x++)
			for (int z = -7; z <= -2; z++) {
				boolean edge = x == 3 || x == 8 || z == -7 || z == -2;
				for (int y = 1; y <= 3; y++)
					b.set(x, y, z, edge ? SPRUCE_PLANKS.defaultBlockState() : AIR.defaultBlockState());
				b.set(x, 4, z, DARK_OAK_SLAB.defaultBlockState());
			}
		b.air(5, 1, -2, 5, 2, -2);
		b.set(3, 2, -4, GLASS_PANE.defaultBlockState());
		b.set(7, 1, -6, BARREL.defaultBlockState());
		b.set(6, 3, -4, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		Story.actor(b, "keeper_harbor", "Доглядач Ярема", Profession.CHUMAK, false, true, 5, 1, -4);
	}

	@SubscribeEvent
	public static void use(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !inSky(p))
			return;
		CompoundTag h = harbor(p.serverLevel());
		long[] bol = h.getLongArray("Bollards");
		for (int i = 0; i < bol.length; i++)
			if (bol[i] == event.getPos().asLong()) {
				event.setCanceled(true);
				int t = h.getInt("Tied");
				if ((t & 1 << i) != 0) {
					Story.hint(p, "Цей кнехт уже обмотано канатом.");
					return;
				}
				h.putInt("Tied", t | 1 << i);
				changed(p.serverLevel());
				p.serverLevel().playSound(null, event.getPos(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1F, .8F);
				int n = Integer.bitCount(t | 1 << i);
				Story.hint(p, n < 3 ? "Канат заведено (" + n + "/3)." : "Причал тримає! Тепер — маяк: жаровня на вежі.");
				return;
			}
	}

	private static void talkKeeper(SettlerEntity k, ServerPlayer p, String role) {
		if (Quests.isActive(p, Quest.SKY_N1) && Quests.step(p, Quest.SKY_N1) >= 2) {
			Story.say(p, k, "Сорок зим я сидів при згаслому маяку — думав, що вже ніхто не прилетить. А ти прилетів, ще й маяк засвітив. "
					+ "Тепер кораблі з низу бачитимуть, куди правити. Острови довкола — старі й мовчазні; не все, що там лежить, мертве. Ласкаво просимо в Піднебесся.",
					List.of(Story.opt("Дякую, доглядачу", () -> Story.finish(p, Quest.SKY_N1, "N1", 155, "Пристань Піднебесся відновлено, маяк вітру світить.")), Story.bye()));
			return;
		}
		if (Quests.isActive(p, Quest.SKY_N1)) {
			Story.say(p, k, "Гість! Та ще й на кораблі... Причал старий: заведи канати на три кнехти, а тоді запали маяк — жаровня нагорі вежі.", List.of(Story.bye()));
			return;
		}
		Story.say(p, k, "Вітер сьогодні добрий. Тримайся подалі від країв — хоча вітер своїх і так повертає.", List.of(Story.bye()));
	}
}
