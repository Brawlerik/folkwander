package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
final class BridgeStyles {
	private static final String KEY = "TrollBridges", TROLL = "BridgeTrollAt";

	enum Style {
		PILES("Дерев’яний міст на палях", "bridge_piles", Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.SPRUCE_FENCE.defaultBlockState(), Blocks.SPRUCE_LOG.defaultBlockState()),
		ARCH("Кам’яний арковий міст", "bridge_arch", Blocks.STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICK_WALL.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState()),
		SUSPENDED("Підвісний міст", "bridge_suspended", Blocks.DARK_OAK_PLANKS.defaultBlockState(), Blocks.DARK_OAK_FENCE.defaultBlockState(), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()),
		LONG("Довгий дерев’яний міст", "bridge_long", Blocks.OAK_PLANKS.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(), Blocks.STRIPPED_OAK_LOG.defaultBlockState()),
		RAVINE("Міст над сухим яром", "bridge_ravine", Blocks.DARK_OAK_PLANKS.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState()),
		ANCIENT("Стародавній міст", "bridge_ancient", Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());

		final String title, id;
		final BlockState deck, rail, support;
		Style(String title, String id, BlockState deck, BlockState rail, BlockState support) {
			this.title = title;
			this.id = id;
			this.deck = deck;
			this.rail = rail;
			this.support = support;
		}
	}

	enum Temper { TOLL, EXTORTION, BUILDER, TWINS, SLEEPER }

	record Span(int first, int last, Style style, Direction.Axis axis) {
		int length() { return last - first + 1; }
		int center() { return (first + last) / 2; }
	}

	private BridgeStyles() {}

	static Span[] spans(ServerLevel level, List<int[]> points) {
		var result = new Span[points.size()];
		for (int i = 0; i < points.size();) {
			if (points.get(i)[3] != 1 && points.get(i)[3] != 2) {
				i++;
				continue;
			}
			int start = i, wet = 0;
			while (i < points.size() && (points.get(i)[3] == 1 || points.get(i)[3] == 2)) {
				if (points.get(i)[3] == 1)
					wet++;
				i++;
			}
			int[] middle = points.get((start + i - 1) / 2);
			int roll = hash(level.getSeed(), middle[0], middle[1], 97);
			int length = i - start;
			Style style;
			if (length >= 14 && roll < 3)
				style = Style.ANCIENT;
			else if (wet == 0)
				style = length >= 12 && roll % 3 != 0 ? Style.SUSPENDED : Style.RAVINE;
			else if (length >= 34)
				style = Style.LONG;
			else if (length >= 12 && roll % 3 == 0)
				style = Style.ARCH;
			else
				style = Style.PILES;
			int[] a = points.get(start), b = points.get(i - 1);
			var axis = Math.abs(a[0] - b[0]) >= Math.abs(a[1] - b[1]) ? Direction.Axis.X : Direction.Axis.Z;
			var span = new Span(start, i - 1, style, axis);
			java.util.Arrays.fill(result, start, i, span);
		}
		return result;
	}

	private static int hash(long seed, int x, int z, int mod) {
		long h = seed ^ (x * 341873128712L + z * 132897987541L);
		h ^= h >>> 31;
		h *= 0x9E3779B97F4A7C15L;
		return Math.floorMod(h ^ h >>> 23, mod);
	}

	/** Підйом настилу над водою дугою, у півблоках: біля берегів 0, посередині найвище. */
	static int arc(Span span, double index) {
		if (span == null)
			return 0;
		int top = switch (span.style()) {
			case ARCH, ANCIENT -> Math.min(6, span.length() / 4);
			case PILES -> Math.min(4, span.length() / 5);
			case LONG -> Math.min(5, span.length() / 8);
			default -> 0;
		};
		if (top <= 0)
			return 0;
		double u = Math.max(0, Math.min(1, (index - span.first() + .5) / span.length()));
		return (int) Math.round(top * Math.sin(Math.PI * u));
	}

	/** Плита з того ж матеріалу, що й настил (для півблокових сходинок дуги). */
	static BlockState slab(Style style) {
		return (switch (style) {
			case PILES -> Blocks.SPRUCE_SLAB;
			case ARCH -> Blocks.STONE_BRICK_SLAB;
			case LONG -> Blocks.OAK_SLAB;
			case ANCIENT -> Blocks.MOSSY_STONE_BRICK_SLAB;
			default -> Blocks.DARK_OAK_SLAB;
		}).defaultBlockState();
	}

	static boolean owned(BlockState state) {
		for (Style style : Style.values())
			if (state.is(style.deck.getBlock()) || state.is(style.rail.getBlock()) || state.is(style.support.getBlock()) || state.is(slab(style).getBlock()))
				return true;
		return false;
	}

	static int supportDepth(Span span, int index) {
		int offset = index - span.first();
		return switch (span.style()) {
			case ARCH, ANCIENT -> {
				double t = Math.floorMod(offset, 17) / 16.0;
				yield 2 + (int)Math.round(11 * Math.pow(Math.abs(t * 2 - 1), 2));
			}
			case SUSPENDED -> offset < 3 || index >= span.last() - 2 ? 25 : 0;
			case LONG -> offset % 7 == 1 ? 24 : 1;
			case PILES -> offset % 5 == 0 ? 22 : 0;
			case RAVINE -> offset % 8 <= 1 ? 22 : 2;
		};
	}

	static void atlas(ServerLevel level, Builder b, Style style) {
		int length = style == Style.LONG ? 34 : 22;
		int drop = style == Style.SUSPENDED ? 13 : 7;
		boolean wet = style == Style.PILES || style == Style.LONG || style == Style.ARCH;
		var span = new Span(0, length - 1, style, Direction.Axis.Z);
		for (int z = 0; z < length; z++) {
			for (int x = -7; x <= 7; x++) {
				b.air(x, -drop + 1, z, x, -1, z);
				b.set(x, -drop, z, wet ? Blocks.GRAVEL.defaultBlockState() : Blocks.TUFF.defaultBlockState());
				if (wet)
					b.fill(x, -drop + 1, z, x, -3, z, Blocks.WATER.defaultBlockState());
			}
			for (int x = -3; x <= 3; x++) {
				b.set(x, 0, z, style.deck);
				if (Math.abs(x) == 3) {
					b.set(x, 1, z, style.rail);
					if (style == Style.SUSPENDED)
						b.set(x, 2, z, line(span, z));
					int foot = Math.min(drop - 1, supportDepth(span, z));
					for (int y = -foot; y <= -1; y++)
						b.set(x, y, z, style.support);
				}
			}
		}
		if (style == Style.ANCIENT || style == Style.ARCH) {
			BlockPos mid = b.world(0, 0, length / 2);
			for (int z = length / 2 - 2; z <= length / 2 + 2; z++) {
				b.fill(3, -4, z, 5, -4, z, style.support);
				b.air(4, -3, z, 5, -1, z);
			}
			WaysideWells.cache(b, 5, -3, length / 2 + 2, new ItemStack(Items.MOSS_BLOCK, 2), new ItemStack(Economy.copper, 4));
			record(level, mid, b.world(4, -3, length / 2), style == Style.ANCIENT ? Temper.TWINS : Temper.BUILDER);
		}
	}

	static BlockState line(Span span, int index) {
		return index < span.first() + 2 || index > span.last() - 2 ? Blocks.DARK_OAK_LOG.defaultBlockState()
				: Blocks.CHAIN.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, span.axis());
	}

	static void consider(ServerLevel level, List<int[]> route, Span span) {
		if (span.length() < 10 || span.style() == Style.SUSPENDED)
			return;
		int[] center = route.get(span.center());
		int lift = arc(span, span.center());
		var deck = new BlockPos(center[0], center[2] + lift / 2, center[1]);
		int roll = hash(level.getSeed() ^ 0xBA6DDE, center[0], center[1], 512);
		if (!level.getBlockState(deck).is(span.style().deck.getBlock()) || roll >= 170 || entries(level).contains(atKey(deck)))
			return;
		// троль живе не на землі під мостом, а на полиці збоку настилу: звідти видирається через поруччя,
		// тож йому не потрібен берег під мостом
		var side = span.axis() == Direction.Axis.X ? (roll % 2 == 0 ? Direction.NORTH : Direction.SOUTH) : (roll % 2 == 0 ? Direction.WEST : Direction.EAST);
		var along = span.axis() == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
		var home = deck.relative(side, 4).below(1);
		for (int d = 3; d <= 5; d++)
			for (int a = -1; a <= 1; a++)
				if (!level.hasChunkAt(deck.relative(side, d).relative(along, a)))
					return;
		for (int d = 4; d <= 5; d++)
			for (int a = -1; a <= 1; a++) {
				var shelf = deck.relative(side, d).relative(along, a).below(2);
				level.setBlock(shelf, span.style().support, 2);
				for (int y = 1; y <= 2; y++)
					if (!level.getBlockState(shelf.above(y)).isAir() && level.getFluidState(shelf.above(y)).isEmpty())
						level.setBlock(shelf.above(y), Blocks.AIR.defaultBlockState(), 2);
			}
		// підкіс до мосту, бочка й ланцюг: видно, що там хтось живе
		level.setBlock(deck.relative(side, 3).below(2), span.style().support, 2);
		level.setBlock(deck.relative(side, 5).relative(along, 1).below(1), Blocks.BARREL.defaultBlockState(), 2);
		level.setBlock(deck.relative(side, 3).relative(along, -1).below(1), Blocks.CHAIN.defaultBlockState(), 2);
		record(level, deck, home, Temper.values()[roll % Temper.values().length]);
		var site = entries(level).getCompound(atKey(deck));
		site.putInt("Side", side.get3DDataValue());
		int[] bank = route.get(Math.max(0, span.first() - 1));
		site.putLong("Post", new BlockPos(bank[0], bank[2] + 1, bank[1]).asLong());
	}

	private static CompoundTag entries(ServerLevel level) {
		var global = SettlementData.get(level).global;
		if (!(global.get(KEY) instanceof CompoundTag))
			global.put(KEY, new CompoundTag());
		return global.getCompound(KEY);
	}

	private static String atKey(BlockPos at) {
		return Long.toString(at.asLong());
	}

	private static void record(ServerLevel level, BlockPos deck, BlockPos home, Temper temper) {
		var entries = entries(level);
		String key = atKey(deck);
		if (entries.contains(key))
			return;
		var data = new CompoundTag();
		data.putLong("Deck", deck.asLong());
		data.putLong("Home", home.asLong());
		data.putInt("Temper", temper.ordinal());
		entries.put(key, data);
		for (int i = 0; i < (temper == Temper.TWINS ? 2 : 1); i++) {
			var troll = SettlementContent.millGuest.create(level);
			if (troll == null)
				continue;
			troll.setKind(MillGuestEntity.TROLL);
			troll.setInvulnerable(false);
			troll.setCustomName(Component.literal(temper == Temper.TWINS ? i == 0 ? "Троль Грунь" : "Троль Крунь" : "Мостовий троль"));
			troll.getPersistentData().putLong(TROLL, deck.asLong());
			troll.getPersistentData().putInt("BridgeBrother", i);
			troll.moveTo(home.offset(0, 0, i), 180, 0);
			troll.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(42);
			troll.setHealth(42);
			if (level.addFreshEntity(troll))
				data.putUUID("Actor" + i, troll.getUUID());
		}
		SettlementData.get(level).changed();
	}

	static boolean owns(MillGuestEntity guest) {
		return guest.getPersistentData().contains(TROLL);
	}

	/** Стан троля: 0 — під мостом на полиці, 1 — видирається, 2 — на мосту, 3 — злазить назад. */
	private static final String CLIMB = "TrollClimb";

	static void tick(MillGuestEntity guest, ServerLevel level) {
		var at = BlockPos.of(guest.getPersistentData().getLong(TROLL));
		var site = entries(level).getCompound(atKey(at));
		var home = BlockPos.of(site.getLong("Home"));
		var temper = Temper.values()[Math.floorMod(site.getInt("Temper"), Temper.values().length)];
		if (guest.kind() != MillGuestEntity.TROLL)
			guest.setKind(MillGuestEntity.TROLL); // старі збереження: троль був циклопом
		var tags = guest.getPersistentData();
		int state = tags.getInt(CLIMB);
		boolean sleeping = temper == Temper.SLEEPER && site.getLong("AwakeUntil") < level.getGameTime();
		var side = site.contains("Side") ? Direction.from3DDataValue(site.getInt("Side")) : null;
		ServerPlayer near = level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 14, false) instanceof ServerPlayer p && !p.isSpectator() ? p : null;
		boolean wanted = near != null && !sleeping && !site.getBoolean("Defeated") && !hasPass(site, near);
		land(guest, level);
		if (tags.contains("TrollLand") && !guest.onGround())
			return; // ще летить — нехай падає сам
		if (side != null && (state == 1 || state == 3)) {
			climb(guest, at, home, side, state == 1);
			return;
		}
		if (side != null && state == 0) {
			guest.getNavigation().stop();
			if (guest.tickCount % 30 == 7)
				guest.setAct(sleeping ? MillGuestEntity.SIT : MillGuestEntity.IDLE);
			if (near != null)
				guest.getLookControl().setLookAt(near, 30, 20);
			if (wanted || near != null && site.getLong("HostileUntil") > level.getGameTime())
				start(guest, level, 1);
			return;
		}
		if (guest.tickCount % 30 == 7) {
			guest.setAct(sleeping ? MillGuestEntity.SIT : MillGuestEntity.IDLE);
			if (near != null && wanted) {
				tags.putLong("TrollSeen", level.getGameTime());
				guest.getLookControl().setLookAt(near, 30, 20);
				if (site.contains("Post") && guest.distanceToSqr(near) > 20) {
					BlockPos post = BlockPos.of(site.getLong("Post"));
					if (level.hasChunkAt(post))
						guest.getNavigation().moveTo(post.getX() + .5, post.getY(), post.getZ() + .5, .9);
				}
				if (guest.distanceToSqr(near) < 10 && site.getLong("HostileUntil") > level.getGameTime() && guest.tickCount % 60 == 7
						&& !near.isCreative()) {
					guest.setAct(MillGuestEntity.LAUGH);
					near.hurt(guest.damageSources().mobAttack(guest), 4);
					near.knockback(.65, guest.getX() - near.getX(), guest.getZ() - near.getZ());
				}
			} else if (side == null) {
				if (!home.closerToCenterThan(guest.position(), 4))
					guest.getNavigation().moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, .75);
			} else if (level.getGameTime() - tags.getLong("TrollSeen") > 240) {
				// нікого — іде до краю над своєю полицею й злазить униз
				var edge = at.relative(side, 1).above();
				if (edge.closerToCenterThan(guest.position(), 1.6))
					start(guest, level, 3);
				else
					guest.getNavigation().moveTo(edge.getX() + .5, edge.getY(), edge.getZ() + .5, .8);
			}
		}
	}

	private static void start(MillGuestEntity guest, ServerLevel level, int state) {
		var tags = guest.getPersistentData();
		tags.putInt(CLIMB, state);
		tags.putInt("TrollClimbT", 0);
		tags.putLong("TrollSeen", level.getGameTime());
		guest.getNavigation().stop();
		guest.noPhysics = true;
		guest.setNoGravity(true);
		guest.setAct(MillGuestEntity.CLIMB);
	}

	private static double smooth(double v) {
		v = Math.max(0, Math.min(1, v));
		return v * v * (3 - 2 * v);
	}

	/**
	 * Лізе по боці мосту, як важке тіло: присідає, вистрибує й чіпляється, підтягується ривками з перепочинками,
	 * перевалюється через поруччя — і далі вже справжня фізика: зіскакує на настил і гупає. Униз — навпаки:
	 * перелазить через поруччя, спускається перехватами, а над полицею відпускає руки й падає.
	 */
	private static void climb(MillGuestEntity guest, BlockPos deck, BlockPos home, Direction side, boolean up) {
		var tags = guest.getPersistentData();
		int t = tags.getInt("TrollClimbT") + 1;
		tags.putInt("TrollClimbT", t);
		double ox = side.getStepX(), oz = side.getStepZ();
		double cx = deck.getX() + .5, cz = deck.getZ() + .5;
		double hy = home.getY(), topY = deck.getY() + 2.6, dy = deck.getY() + 1;
		double grabY = hy + 1.25, hangTop = topY - 1.0;
		int pulls = Math.max(1, (int) Math.ceil((hangTop - grabY) / .7));
		double pullH = (hangTop - grabY) / pulls;
		final int APPROACH = 10, JUMP = 6, SAG = 5, PULL = 15, MANTLE = 16, HOP = 9;
		// відстань від осі мосту: 4 — полиця, 3 — стіна, по якій лізе, 2 — поруччя, 1 — настил
		double d, y;
		boolean faceOut = false;
		boolean done;
		var level = (ServerLevel) guest.level();
		if (up) {
			int jumpAt = APPROACH, sagAt = jumpAt + JUMP, pullAt = sagAt + SAG, mantleAt = pullAt + pulls * PULL, end = mantleAt + MANTLE;
			if (t < jumpAt) { // підходить до стіни й присідає перед стрибком
				double f = t / (double) APPROACH;
				d = 4 - smooth(f * 1.4) * .8;
				y = hy - .25 * smooth((f - .55) / .45);
			} else if (t < sagAt) { // стрибок: швидко вгору, біля верху сповільнюється
				double f = (t - jumpAt + 1) / (double) JUMP;
				d = 3.2 - .2 * f;
				y = hy - .25 + (grabY + .2 - hy + .25) * Math.sin(f * Math.PI / 2);
				if (t == jumpAt)
					level.playSound(null, guest.blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 1.2F, .7F);
			} else if (t < pullAt) { // учепився — тіло під вагою провисає й гойдається
				double f = (t - sagAt + 1) / (double) SAG;
				d = 3;
				y = grabY + .2 - .2 * smooth(f) - .05 * Math.sin(f * Math.PI);
				if (t == sagAt)
					grip(level, guest, 1.1F);
			} else if (t < mantleAt) { // ривок — перепочинок — ривок
				int i = (t - pullAt) / PULL, u = (t - pullAt) % PULL;
				d = 3;
				y = grabY + i * pullH + pullH * smooth(u / 9.0) - (u >= 9 ? .04 * Math.sin((u - 9) / 5.0 * Math.PI) : 0);
				if (u == 9)
					grip(level, guest, .9F);
			} else if (t < end) { // перевалюється грудьми через поруччя
				double f = (t - mantleAt + 1) / (double) MANTLE;
				d = 3 - smooth((f - .35) / .65);
				y = hangTop + (topY + .15 - hangTop) * smooth(f * 1.3);
			} else {
				d = 2;
				y = topY + .15;
			}
			done = t >= end;
		} else {
			int mantleAt = HOP, pullAt = mantleAt + MANTLE, end = pullAt + pulls * PULL;
			if (t < mantleAt) { // підскакує на поруччя
				double f = (t + 1) / (double) HOP;
				d = 1 + smooth(f);
				y = dy + (topY + .15 - dy) * Math.sin(f * Math.PI / 2);
				faceOut = true;
				if (t == 0)
					level.playSound(null, guest.blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 1.2F, .7F);
			} else if (t < pullAt) { // перелазить і звисає зовні
				double f = (t - mantleAt + 1) / (double) MANTLE;
				d = 2 + smooth(f * 1.6);
				y = topY + .15 - (topY + .15 - hangTop) * smooth((f - .3) / .7);
				faceOut = f < .3;
			} else if (t < end) { // спускається перехватами
				int i = pulls - 1 - (t - pullAt) / PULL, u = (t - pullAt) % PULL;
				d = 3;
				y = grabY + (i + 1) * pullH - pullH * smooth(u / 9.0) + (u >= 9 ? .03 * Math.sin((u - 9) / 5.0 * Math.PI) : 0);
				if (u == 9)
					grip(level, guest, .9F);
			} else {
				d = 3;
				y = grabY;
			}
			done = t >= end;
		}
		guest.setDeltaMovement(0, 0, 0);
		guest.setPos(cx + ox * d, y, cz + oz * d);
		float yaw = (float) Math.toDegrees(Math.atan2(ox, -oz)); // обличчям до мосту
		guest.setYRot(faceOut ? yaw + 180 : yaw);
		guest.yBodyRot = guest.getYRot();
		guest.yHeadRot = guest.getYRot();
		if (done) {
			// далі — справжня вага: тіло летить саме й гупає, де впаде
			tags.putInt(CLIMB, up ? 2 : 0);
			tags.putBoolean("TrollLand", true);
			guest.noPhysics = false;
			guest.setNoGravity(false);
			guest.setDeltaMovement(up ? -ox * .2 : ox * .1, up ? .24 : 0, up ? -oz * .2 : oz * .1);
			guest.hasImpulse = true;
		}
	}

	/** Хапається за камінь: глухий звук і крихти з-під пальців. */
	private static void grip(ServerLevel level, MillGuestEntity guest, float volume) {
		level.playSound(null, guest.blockPosition(), SoundEvents.STONE_HIT, SoundSource.NEUTRAL, volume, .55F);
		var below = guest.blockPosition().above(2);
		var state = level.getBlockState(below);
		if (state.isAir())
			state = Blocks.COBBLESTONE.defaultBlockState();
		level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
				guest.getX(), guest.getY() + 2.4, guest.getZ(), 6, .3, .1, .3, .05);
	}

	/** Після стрибка чи падіння — важке приземлення. */
	private static void land(MillGuestEntity guest, ServerLevel level) {
		var tags = guest.getPersistentData();
		if (!tags.getBoolean("TrollLand") || !guest.onGround() && !guest.isInWater())
			return;
		tags.remove("TrollLand");
		var ground = level.getBlockState(guest.blockPosition().below());
		level.playSound(null, guest.blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 2.2F, .45F);
		if (!ground.isAir())
			level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, ground),
					guest.getX(), guest.getY() + .1, guest.getZ(), 26, .6, .05, .6, .15);
		guest.setAct(tags.getInt(CLIMB) == 2 ? MillGuestEntity.LAUGH : MillGuestEntity.IDLE);
	}

	static void talk(MillGuestEntity guest, ServerPlayer player) {
		var level = player.serverLevel();
		var at = BlockPos.of(guest.getPersistentData().getLong(TROLL));
		var site = entries(level).getCompound(atKey(at));
		var temper = Temper.values()[Math.floorMod(site.getInt("Temper"), Temper.values().length)];
		if (site.getBoolean("Defeated") || hasPass(site, player)) {
			show(player, guest, "Гаразд, твоє право проїзду пам’ятаю.", List.of(ForestStory.bye("До зустрічі.")));
			return;
		}
		if (temper == Temper.SLEEPER)
			site.putLong("AwakeUntil", level.getGameTime() + 800);
		int toll = site.getBoolean("Maintained") ? 2 : temper == Temper.EXTORTION ? 15 : temper == Temper.SLEEPER ? 9 : 6;
		offer(guest, player, site, temper, toll);
	}

	private static void offer(MillGuestEntity guest, ServerPlayer player, CompoundTag site, Temper temper, int toll) {
		var level = player.serverLevel();
		var options = new ArrayList<ForestStory.Opt>();
		options.add(new ForestStory.Opt("Мито — " + Economy.format(toll), () -> {
			if (player.distanceToSqr(guest) > 36 || hasPass(site, player) || !Economy.pay(player, toll))
				return;
			if (temper == Temper.EXTORTION && !site.getBoolean("Caught")) {
				site.putBoolean("Caught", true);
				Economy.award(player, toll);
				pass(site, player, 24000);
				show(player, guest, "А тепер ще за тінь… Гаразд, бачу, що з тобою цей номер не пройде. Забирай гроші й проходь.",
						List.of(ForestStory.bye("Я запам’ятав.")));
			} else {
				pass(site, player, 72000);
				var ticket = new ItemStack(Items.PAPER).setHoverName(Component.literal("Перепустка через міст"));
				WaysideResidents.give(player, ticket);
			}
		}));
		if (toll > 4)
			options.add(new ForestStory.Opt("Поторгуватися", () -> {
				if (player.distanceToSqr(guest) <= 36)
					offer(guest, player, site, temper, Math.max(4, toll - 3));
			}));
		if (temper == Temper.BUILDER && !site.getBoolean("Maintained"))
			options.add(new ForestStory.Opt("Дати 8 дощок на ремонт", () -> {
				var stack = player.getMainHandItem();
				if (player.distanceToSqr(guest) > 36 || site.getBoolean("Maintained") || stack.getCount() < 8
						|| !stack.is(net.minecraft.tags.ItemTags.PLANKS))
					return;
				stack.shrink(8);
				site.putBoolean("Maintained", true);
				pass(site, player, 168000);
			}));
		if (temper == Temper.TWINS)
			options.add(new ForestStory.Opt("Розділити мито навпіл між братами", () -> {
				if (player.distanceToSqr(guest) <= 36) {
					site.putBoolean("Maintained", true);
					pass(site, player, 72000);
					show(player, guest, "То ти кажеш, один ремонтує палю, інший — поручні? Добре. Першим проходь ти.", List.of(ForestStory.bye("Домовились.")));
				}
			}));
		options.add(new ForestStory.Opt("Сказати, що міст і так відкритий", () -> {
			if (player.distanceToSqr(guest) <= 36) {
				site.putLong("HostileUntil", level.getGameTime() + 300);
				SettlementData.get(level).changed();
			}
		}));
		options.add(ForestStory.bye("Пошукаю іншу переправу."));
		String text = switch (temper) {
			case BUILDER -> "Настил треба лагодити. Можеш сплатити або принести дошки.";
			case TWINS -> "Міст мій! Що б там не казав брат, плати сюди.";
			case SLEEPER -> "Розбудив! Тепер і за міст, і за сон доведеться заплатити.";
			case EXTORTION -> "Дай трохи монет. Про дрібний шрифт поговоримо згодом.";
			default -> "За міст беру мито. Хочеш — виторгуй перепустку.";
		};
		show(player, guest, text, options);
	}

	private static void show(ServerPlayer p, MillGuestEntity troll, String text, List<ForestStory.Opt> choices) {
		ForestStory.show(p, troll, troll.getName().getString(), text, choices);
	}

	private static boolean hasPass(CompoundTag site, ServerPlayer player) {
		return site.getCompound("Passes").getLong(player.getUUID().toString()) > player.serverLevel().getGameTime();
	}

	private static void pass(CompoundTag site, ServerPlayer player, long ticks) {
		if (!(site.get("Passes") instanceof CompoundTag))
			site.put("Passes", new CompoundTag());
		site.getCompound("Passes").putLong(player.getUUID().toString(), player.serverLevel().getGameTime() + ticks);
		SettlementData.get(player.serverLevel()).changed();
	}

	@SubscribeEvent
	public static void death(LivingDeathEvent event) {
		if (event.getEntity() instanceof MillGuestEntity troll && troll.level() instanceof ServerLevel level && owns(troll)) {
			var site = entries(level).getCompound(Long.toString(troll.getPersistentData().getLong(TROLL)));
			site.putBoolean("Defeated", true);
			SettlementData.get(level).changed();
			level.playSound(null, troll.blockPosition(), SoundEvents.RAVAGER_AMBIENT, SoundSource.NEUTRAL, 1.2F, .55F);
		}
	}

	static boolean stall(Entity traveler, ServerLevel level, boolean oxCart) {
		var tags = traveler.getPersistentData();
		long now = level.getGameTime();
		if (tags.getLong("TrollPauseUntil") > now)
			return true;
		if (traveler.tickCount % 12 != 0)
			return false;
		var entries = entries(level);
		for (String id : entries.getAllKeys()) {
			var site = entries.getCompound(id);
			var at = BlockPos.of(site.getLong("Deck"));
			if (site.getBoolean("Defeated") || !at.closerToCenterThan(traveler.position(), 12))
				continue;
			if (tags.contains("TrollMet") && tags.getLong("TrollMet") == at.asLong() && tags.getLong("TrollPassedUntil") > now
					|| site.getInt("Temper") == Temper.SLEEPER.ordinal() && !oxCart && now >= site.getLong("AwakeUntil"))
				return false;
			tags.putLong("TrollMet", at.asLong());
			tags.putLong("TrollPassedUntil", now + 850);
			tags.putLong("TrollPauseUntil", now + (oxCart ? 55 : 34));
			site.putLong("AwakeUntil", now + 600);
			site.putInt("Caravans", site.getInt("Caravans") + (oxCart ? 1 : 0));
			if (site.hasUUID("Actor0") && level.getEntity(site.getUUID("Actor0")) instanceof MillGuestEntity troll) {
				troll.setAct(MillGuestEntity.LAUGH);
				troll.getLookControl().setLookAt(traveler);
			}
			if (traveler instanceof CartEntity && traveler.getFirstPassenger() instanceof SettlerEntity driver)
				driver.say("Ой, пане тролю, за віз уже внесено. Дай дорогу.");
			else if (traveler instanceof SettlerEntity walker)
				walker.say("Та добре, тримай свій мідяк. Треба йти далі.");
			level.playSound(null, at, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, .6F, .8F);
			SettlementData.get(level).changed();
			return true;
		}
		return false;
	}
}
