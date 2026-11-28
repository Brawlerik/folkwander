package net.mcreator.mythologyolenchik.hut;

import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.BossEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.Set;
import java.util.List;
import java.util.HashSet;
import java.util.EnumSet;
import java.util.Comparator;
import java.util.ArrayList;

/**
 * Хатинка на курячих ніжках, що встала й пішла. Несе в собі справжні блоки хати (pieces) — рендерер малює
 * їх над ногами, тож хата-моб і хата-будівля виглядають однаково. Присідаючи, ставить блоки назад і зникає.
 * <p>
 * Болотяна (HutKind.BOSS) — бос: смуга здоров'я, зілля з дверей, вогонь із комина, стрибки, біг напролом.
 * Переможена — гепається на дупу, зводиться й стає хатою НА НОГАХ: блоки — у світі, ноги (ця сутність) нерухомі
 * й тверді (HutLegBlock), з ґанку спускається драбина. Підеш — забирає драбину й ходить; підійдеш — знову стає.
 * <p>
 * Локальні координати — як у шаблоні: відносно серця, двері дивляться на +z («перед»).
 */
public class HutEntity extends Monster implements IEntityAdditionalSpawnData {
	public static final int RISING = 0, ACTIVE = 1, SITTING = 2, FALLING = 3, GETUP = 4, LADDER_DOWN = 5, PERCHED = 6, LADDER_UP = 7;
	public static final int WANDER = 0, ANGRY = 1, TURN = 2, RETREAT = 3, RELOCATE = 4, BOSS = 5, TAME = 6, STALK = 7, LEAD = 8;
	private static final int A_NONE = 0, A_KICK = 1, A_STOMP = 2, A_LEAP = 3, A_POTION = 4, A_CHARGE = 5, A_FIRE = 6;
	private static final int FALL_TICKS = 60, GETUP_TICKS = 50, LADDER_TICKS = 40;
	private static final byte EV_KICK = 70, EV_STOMP = 71, EV_LEAP = 72, EV_TOSS = 73, EV_HOP = 74;
	private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(HutEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_LADDER = SynchedEntityData.defineId(HutEntity.class, EntityDataSerializers.FLOAT);

	public record Piece(int x, int y, int z, BlockState state, @Nullable CompoundTag tag) {
	}

	public final AnimationState riseState = new AnimationState(), sitState = new AnimationState(), kickState = new AnimationState(), stompState = new AnimationState(),
			leapState = new AnimationState(), hopState = new AnimationState(), tossState = new AnimationState(), fallState = new AnimationState(),
			getupState = new AnimationState();
	/** Кеш меша блоків для рендерера (лише на клієнті). */
	public Object clientMesh;

	private HutKind kind = HutKind.MEDIUM;
	private int color;
	private boolean defeated;
	private List<Piece> pieces = new ArrayList<>();
	/** Хазяйки, що їдуть у хаті (збережені сутності з місцем у хаті). */
	/** Старі збереження: бабусі, які раніше «їхали» в хаті як NBT. */
	private List<CompoundTag> witches = new ArrayList<>();
	private BlockPos home = BlockPos.ZERO;
	private Direction homeFacing = Direction.SOUTH;
	private int mode = WANDER;
	@Nullable
	private UUID who;
	private int stateTicks, idle, homeTicks, stuck, turnTicks, attackCooldown, attack, attackT, hopDelay, hopPending, awayTicks, perchCooldown;
	private boolean airborne;
	/** Повертається не дверима, а спиною до гостя (полохлива чи вередлива хата не хоче гостей). */
	private boolean away;
	private Vec3 hopDir = Vec3.ZERO;
	private final Set<Integer> chargeHit = new HashSet<>();
	@Nullable
	private BlockPos relocTarget;
	/** Скрадання: скільки разів її «спіймали» поглядом і скільки тіків уже стоїть. */
	private int stalkCaught, stalkFrozen;
	private Direction sitFacing = Direction.SOUTH;
	private BlockPos sitPos = BlockPos.ZERO;
	private BlockPos perchPos = BlockPos.ZERO;
	private Direction perchFacing = Direction.SOUTH;
	private int clientState = -1;
	private final ServerBossEvent bossEvent = new ServerBossEvent(Component.literal("Болотяна хата"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);

	public HutEntity(EntityType<? extends HutEntity> type, Level level) {
		super(type, level);
		setMaxUpStep(1.5F);
		setPersistenceRequired();
		xpReward = 0;
		moveControl = new HopMoveControl(this);
		bossEvent.setVisible(false);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 140).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 9)
				.add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.ARMOR, 8);
	}

	private void setup(HutKind kind, int color, List<Piece> pieces) {
		this.kind = kind;
		this.color = color;
		this.pieces = pieces;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health);
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind.speed);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage);
		getAttribute(Attributes.ARMOR).setBaseValue(kind.armor);
		getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(kind == HutKind.BOSS ? 40 : 24);
		setHealth(getMaxHealth());
		refreshDimensions();
	}

	// ================================================================== геометрія
	/** Яким обертом шаблон (двері на південь) повернути, щоб двері дивилися в facing. */
	public static Rotation rotationFor(Direction facing) {
		return switch (facing) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	private static Rotation inverse(Rotation r) {
		return r == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : r == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : r;
	}

	/** Світова позиція локальної клітинки (відносно серця) для серця в heart, повернутого в facing. */
	public static BlockPos worldPos(BlockPos heart, Direction facing, int x, int y, int z) {
		return heart.offset(new BlockPos(x, y, z).rotate(rotationFor(facing)));
	}

	/** Чи блок pos — частина хати з серцем heart. */
	public static boolean inHut(Level level, BlockPos heart, BlockPos pos) {
		BlockState hs = level.getBlockState(heart);
		if (!(hs.getBlock() instanceof HutHeartBlock))
			return false;
		HutKind k = hs.getValue(HutHeartBlock.KIND);
		BlockPos l = pos.subtract(heart).rotate(inverse(rotationFor(hs.getValue(HutHeartBlock.FACING))));
		return l.getX() >= k.minX() && l.getX() <= k.maxX() && l.getZ() >= k.minZ() && l.getZ() <= k.maxZ() && l.getY() >= 0 && l.getY() < k.sizeY();
	}

	/** Точка в локальних координатах хати (відносно центру серця на землі) — у світі, з поточним поворотом сутності. */
	private Vec3 localToWorld(double lx, double ly, double lz) {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		double c = Mth.cos(yaw), s = Mth.sin(yaw);
		return new Vec3(getX() + lx * c - lz * s, getY() + ly, getZ() + lx * s + lz * c);
	}

	/** Чуже, що потрапило в габарит хати: листя дерев, трава, квіти, гриби, сніг. Хата злітає без них (у шаблонах їх нема). */
	private static boolean foreign(BlockState st) {
		return st.getBlock() instanceof LeavesBlock || st.getBlock() instanceof net.minecraft.world.level.block.BushBlock || st.is(Blocks.SNOW)
				|| st.is(Blocks.BROWN_MUSHROOM_BLOCK) || st.is(Blocks.RED_MUSHROOM_BLOCK) || st.is(Blocks.MUSHROOM_STEM) || st.is(Blocks.BAMBOO) || st.is(Blocks.SUGAR_CANE)
				|| st.is(Blocks.COCOA) || st.is(Blocks.BEE_NEST);
	}

	/** Забрати блоки хати зі світу (вміст контейнерів їде разом із хатою). */
	private static List<Piece> capture(ServerLevel level, BlockPos heart, Direction facing, HutKind kind) {
		Rotation inv = inverse(rotationFor(facing));
		List<Piece> pieces = new ArrayList<>();
		List<BlockPos> taken = new ArrayList<>();
		for (int y = 0; y < kind.sizeY(); y++)
			for (int z = kind.minZ(); z <= kind.maxZ(); z++)
				for (int x = kind.minX(); x <= kind.maxX(); x++) {
					BlockPos wp = worldPos(heart, facing, x, y, z);
					BlockState st = level.getBlockState(wp);
					if (st.isAir() || st.getBlock() instanceof LiquidBlock || st.getDestroySpeed(level, wp) < 0 && !(st.getBlock() instanceof HutHeartBlock) || foreign(st))
						continue;
					CompoundTag tag = null;
					BlockEntity be = level.getBlockEntity(wp);
					if (be != null) {
						tag = be.saveWithoutMetadata();
						Clearable.tryClear(be);
					}
					pieces.add(new Piece(x, y, z, st.rotate(inv), tag));
					taken.add(wp.immutable());
				}
		for (int i = taken.size() - 1; i >= 0; i--) // згори вниз, без оновлень сусідів — щоб двері й ліхтарі не обсипались
			level.setBlock(taken.get(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
		return pieces;
	}

	/**
	 * Хата при генерації світу сіла в яму (на схилі центр нижчий за землю довкола) — піднімаємо її на рівень землі
	 * й засипаємо яму під нею та довкола. dy — на скільки блоків підняти.
	 */
	/** Верх природної землі (з генератора, до підрізання під будови); MIN_VALUE — там вода. */
	public static int natural(ServerLevel sl, int x, int z) {
		net.minecraft.world.level.chunk.ChunkGenerator gen = sl.getChunkSource().getGenerator();
		var rs = sl.getChunkSource().randomState();
		int floor = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, sl, rs), surf = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, sl, rs);
		return surf > floor ? Integer.MIN_VALUE : floor - 1;
	}

	public static void lift(ServerLevel sl, BlockPos heart, int dy) {
		BlockState hs = sl.getBlockState(heart);
		if (!(hs.getBlock() instanceof HutHeartBlock))
			return;
		HutKind kind = hs.getValue(HutHeartBlock.KIND);
		Direction facing = hs.getValue(HutHeartBlock.FACING);
		List<Piece> pieces = capture(sl, heart, facing, kind);
		BlockPos nh = heart.above(dy);
		BlockState dirt = Blocks.DIRT.defaultBlockState(), grass = Blocks.GRASS_BLOCK.defaultBlockState();
		// засипати яму, в якій сиділа хата: під хатою — до нової підлоги, довкола (до 8 блоків) — до природної землі
		for (int lx = kind.minX() - 8; lx <= kind.maxX() + 8; lx++)
			for (int lz = kind.minZ() - 8; lz <= kind.maxZ() + 8; lz++) {
				BlockPos c = worldPos(heart, facing, lx, 0, lz);
				boolean under = lx >= kind.minX() - 1 && lx <= kind.maxX() + 1 && lz >= kind.minZ() - 1 && lz <= kind.maxZ() + 1;
				int nat = natural(sl, c.getX(), c.getZ());
				if (!under && nat == Integer.MIN_VALUE)
					continue;
				int want = under ? nh.getY() : Math.min(nh.getY(), nat + 1);
				int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
				if (top >= want || top < heart.getY() - 6 || !sl.getFluidState(new BlockPos(c.getX(), top - 1, c.getZ())).isEmpty())
					continue;
				for (int y = top; y < want; y++) {
					BlockPos b = new BlockPos(c.getX(), y, c.getZ());
					if (sl.getBlockState(b).canBeReplaced())
						sl.setBlock(b, y == want - 1 ? grass : dirt, Block.UPDATE_CLIENTS);
				}
			}
		putPieces(sl, pieces, nh, facing);
	}

	/** Поставити блоки хати у світ. */
	private void placePieces(ServerLevel sl, BlockPos heart, Direction facing, boolean perched) {
		putPieces(sl, pieces, heart, facing);
		if (sl.getBlockEntity(heart) instanceof HutHeartBlockEntity be) {
			be.color = color;
			be.perched = perched;
			be.setChanged();
		}
		dropWitches(sl, heart, facing);
		restoreWitches(sl, heart, facing);
	}

	private static void putPieces(ServerLevel sl, List<Piece> pieces, BlockPos heart, Direction facing) {
		Rotation r = rotationFor(facing);
		List<Piece> sorted = new ArrayList<>(pieces);
		sorted.sort(Comparator.comparingInt(Piece::y));
		boolean drops = sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
		for (Piece p : sorted) {
			BlockPos wp = worldPos(heart, facing, p.x(), p.y(), p.z());
			BlockState cur = sl.getBlockState(wp);
			if (cur.getDestroySpeed(sl, wp) < 0 || sl.getBlockEntity(wp) != null)
				continue; // чуже добро з вмістом не чіпаємо
			if (!cur.isAir() && !cur.canBeReplaced())
				sl.destroyBlock(wp, drops);
			sl.setBlock(wp, p.state().rotate(r), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			if (p.tag() != null) {
				BlockEntity be = sl.getBlockEntity(wp);
				if (be != null) {
					be.load(p.tag());
					be.setChanged();
				}
			}
		}
	}

	// ================================================================== хазяйка їде в хаті
	/** Поворот вектора (x, z) так само, як BlockPos.rotate. */
	private static double[] rot(double x, double z, Rotation r) {
		return switch (r) {
			case CLOCKWISE_90 -> new double[] {-z, x};
			case CLOCKWISE_180 -> new double[] {-x, -z};
			case COUNTERCLOCKWISE_90 -> new double[] {z, -x};
			default -> new double[] {x, z};
		};
	}

	/** Бабусі (відьми), що в хаті, — їдуть із нею: запам'ятовуємо місце кожної в хаті (сідають у хату після addFreshEntity). */
	private static List<HutWitchEntity> captureWitches(ServerLevel level, BlockPos heart, Direction facing, HutKind kind) {
		Rotation inv = inverse(rotationFor(facing));
		AABB box = new AABB(worldPos(heart, facing, kind.minX(), 0, kind.minZ()), worldPos(heart, facing, kind.maxX(), kind.sizeY(), kind.maxZ())).inflate(1.0);
		List<HutWitchEntity> out = new ArrayList<>();
		for (HutWitchEntity w : level.getEntitiesOfClass(HutWitchEntity.class, box, e -> e.isAlive() && !e.isPassenger())) {
			if (w.getTradingPlayer() != null) {
				w.getTradingPlayer().closeContainer();
				w.setTradingPlayer(null);
			}
			double[] l = rot(w.getX() - (heart.getX() + 0.5), w.getZ() - (heart.getZ() + 0.5), inv);
			w.setSeat(l[0], w.getY() - heart.getY(), l[1], w.getYRot() - facing.toYRot());
			w.getNavigation().stop();
			w.setDeltaMovement(Vec3.ZERO);
			out.add(w);
		}
		return out;
	}

	/** Хата встала — бабусі сідають у неї (живі, ті самі, нікуди не зникають). */
	private void board(List<HutWitchEntity> ws) {
		for (HutWitchEntity w : ws)
			if (w.isAlive())
				w.startRiding(this, true);
	}

	/** Хата сіла чи стала будівлею на ногах — бабусі лишаються там, де сиділи, тепер уже в хаті з блоків. */
	private void dropWitches(ServerLevel sl, BlockPos heart, Direction facing) {
		for (Entity e : List.copyOf(getPassengers())) {
			if (!(e instanceof HutWitchEntity w))
				continue;
			w.stopRiding();
			org.joml.Vector3f st = w.seat();
			double[] p = rot(st.x(), st.z(), rotationFor(facing));
			float yaw = w.seatYaw() + facing.toYRot();
			w.moveTo(heart.getX() + 0.5 + p[0], heart.getY() + st.y() + 0.05, heart.getZ() + 0.5 + p[1], yaw, 0);
			w.setYHeadRot(yaw);
			w.setYBodyRot(yaw);
			w.setDeltaMovement(Vec3.ZERO);
			w.fallDistance = 0;
			w.setHome(heart);
			if (defeated && kind == HutKind.BOSS)
				w.makeMistress(); // переможена болотяна — Яга лишається відьмою й говорить із героєм
		}
	}

	/** Хто сидить у хаті (для моделі): бабусі-пасажирки. */
	public List<HutWitchEntity> riders() {
		List<HutWitchEntity> out = new ArrayList<>();
		for (Entity e : getPassengers())
			if (e instanceof HutWitchEntity w)
				out.add(w);
		return out;
	}

	@Override
	protected boolean canAddPassenger(Entity p) {
		return p instanceof HutWitchEntity && getPassengers().size() < 4;
	}

	@Override
	public boolean shouldRiderSit() {
		return false;
	}

	@Override
	@Nullable
	public LivingEntity getControllingPassenger() {
		return null; // хатою править сама хата, не бабуся
	}

	@Override
	public boolean canBeRiddenUnderFluidType(net.minecraftforge.fluids.FluidType type, Entity rider) {
		return true;
	}

	@Override
	protected void positionRider(Entity p, Entity.MoveFunction f) {
		if (!hasPassenger(p))
			return;
		if (!(p instanceof HutWitchEntity w)) {
			super.positionRider(p, f);
			return;
		}
		org.joml.Vector3f st = w.seat();
		double r = Math.toRadians(yBodyRot), c = Math.cos(r), sn = Math.sin(r);
		double y = getY() + (isActiveState() ? kind.legBlocks() : 0) + st.y();
		f.accept(w, getX() + st.x() * c - st.z() * sn, y, getZ() + st.x() * sn + st.z() * c);
		float yaw = yBodyRot + w.seatYaw();
		w.setYRot(yaw);
		w.setYBodyRot(yaw);
		w.setYHeadRot(yaw);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity p) {
		return p.position();
	}

	/** Хата сіла (або стала на ногах) — бабуся знову в хаті, на своєму місці. */
	private void restoreWitches(ServerLevel sl, BlockPos heart, Direction facing) {
		for (CompoundTag t : witches) {
			HutWitchEntity w = HutContent.witch.create(sl);
			if (w == null)
				continue;
			w.load(t);
			double[] p = rot(t.getDouble("HutX"), t.getDouble("HutZ"), rotationFor(facing));
			float yaw = t.getFloat("HutYaw") + facing.toYRot();
			w.moveTo(heart.getX() + 0.5 + p[0], heart.getY() + t.getDouble("HutY") + 0.05, heart.getZ() + 0.5 + p[1], yaw, 0);
			w.setYHeadRot(yaw);
			w.setDeltaMovement(Vec3.ZERO);
			w.setHome(heart);
			if (defeated && kind == HutKind.BOSS)
				w.makeMistress(); // переможена болотяна — Яга лишається відьмою й говорить із героєм
			sl.addFreshEntity(w);
		}
		witches = new ArrayList<>();
	}

	// ================================================================== прокидається / сідає
	/** Хата встає на ноги: забирає свої блоки зі світу й стає мобом. who — на кого розгнівалась / до кого повертається. */
	@Nullable
	public static HutEntity wake(ServerLevel level, BlockPos heart, int mode, @Nullable Player who) {
		return wake(level, heart, mode, who, false);
	}

	/** quiet — встає тихенько, без гуркоту й кудкудакання (коли скрадається за гостем). */
	@Nullable
	public static HutEntity wake(ServerLevel level, BlockPos heart, int mode, @Nullable Player who, boolean quiet) {
		BlockState hs = level.getBlockState(heart);
		if (!(hs.getBlock() instanceof HutHeartBlock))
			return null;
		HutKind kind = hs.getValue(HutHeartBlock.KIND);
		Direction facing = hs.getValue(HutHeartBlock.FACING);
		int color = level.getBlockEntity(heart) instanceof HutHeartBlockEntity be ? Math.max(0, be.color) : 0;
		HutEntity hut = HutContent.chickenHut.create(level);
		if (hut == null)
			return null;
		List<HutWitchEntity> riders = captureWitches(level, heart, facing, kind);
		hut.setup(kind, color, capture(level, heart, facing, kind));
		float yaw = facing.toYRot();
		hut.moveTo(heart.getX() + 0.5, heart.getY(), heart.getZ() + 0.5, yaw, 0);
		hut.yBodyRot = hut.yBodyRotO = hut.yHeadRot = hut.yHeadRotO = yaw;
		hut.home = heart.immutable();
		hut.homeFacing = facing;
		hut.mode = mode;
		hut.who = who == null ? null : who.getUUID();
		hut.entityData.set(DATA_STATE, RISING);
		level.addFreshEntity(hut);
		hut.board(riders);
		if (quiet) {
			level.playSound(null, heart, SoundEvents.WOOD_STEP, SoundSource.NEUTRAL, 0.6F, 0.5F);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), heart.getX() + 0.5, heart.getY() + 0.2, heart.getZ() + 0.5, 12,
					kind.maxX(), 0.1, kind.maxX(), 0.05);
			return hut;
		}
		level.playSound(null, heart, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.5F, 0.5F);
		level.playSound(null, heart, SoundEvents.CHICKEN_AMBIENT, SoundSource.HOSTILE, 2.5F, kind == HutKind.BOSS ? 0.25F : 0.35F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), heart.getX() + 0.5, heart.getY() + 0.2, heart.getZ() + 0.5, 60,
				kind.maxX(), 0.2, kind.maxX(), 0.1);
		if (kind == HutKind.BOSS) {
			for (Player p : level.getEntitiesOfClass(Player.class, hut.getBoundingBox().inflate(40)))
				p.displayClientMessage(Component.literal("§2Болото здригнулося... Хата встає на свої ноги!"), true);
			HutLife.bossWoke(level, heart);
		}
		return hut;
	}

	/** Хата присіла: ставимо блоки назад і зникаємо. */
	private void settle() {
		if (!(level() instanceof ServerLevel sl))
			return;
		sitPos = floorAt(sl, sitPos, sitFacing);
		placePieces(sl, sitPos, sitFacing, false);
		sl.playSound(null, sitPos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.HOSTILE, 1.5F, 0.6F);
		HutLife.settled(sl, sitPos, mode, who);
		discard();
	}

	/**
	 * Де лягти підлозі: хата стоїть на мулі, стежці, ріллі чи снігу «в» блоці (вони нижчі за повний), і blockPosition()
	 * дає сам цей блок — підлога тоді вкопувалась на блок. Беремо медіану верху землі під усією хатою (не нижче, ніж є, і
	 * не вище ніж на 2).
	 */
	private BlockPos floorAt(ServerLevel sl, BlockPos at, Direction facing) {
		List<Integer> hs = new ArrayList<>();
		for (int lx = kind.minX(); lx <= kind.maxX(); lx++)
			for (int lz = kind.minZ(); lz <= kind.maxZ(); lz++) {
				BlockPos c = worldPos(at, facing, lx, 0, lz);
				int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
				if (top > at.getY() + 4 || top < at.getY() - 4 || !sl.getFluidState(new BlockPos(c.getX(), top - 1, c.getZ())).isEmpty())
					continue;
				hs.add(top);
			}
		int y = at.getY();
		BlockState in = sl.getBlockState(at);
		if (!in.isAir() && !in.canBeReplaced() && in.getFluidState().isEmpty())
			y++; // стоїть у неповному блоці (мул, стежка) — підлога над ним
		if (hs.size() >= 4) {
			java.util.Collections.sort(hs);
			y = Math.max(y, Math.min(at.getY() + 2, hs.get(hs.size() / 2)));
		}
		return at.atY(y);
	}

	private void startSit(Direction facing) {
		sitFacing = facing;
		sitPos = blockPosition();
		lockYaw(facing.toYRot());
		setTarget(null);
		getNavigation().stop();
		setDeltaMovement(0, getDeltaMovement().y, 0);
		attack = A_NONE;
		setState(SITTING);
		playSound(SoundEvents.CHICKEN_AMBIENT, 2.0F, 0.3F);
	}

	// ================================================================== хата на ногах (переможена болотяна)
	private List<BlockPos> legCells() {
		List<BlockPos> out = new ArrayList<>();
		for (int[] c : HutShapes.LEG_CELLS[kind.ordinal()])
			out.add(worldPos(perchPos, perchFacing, c[0], c[1], c[2]));
		return out;
	}

	private List<BlockPos> ladderCells() {
		List<BlockPos> out = new ArrayList<>();
		int[] l = HutShapes.LADDER[kind.ordinal()];
		BlockPos top = perchPos.above(kind.legBlocks());
		for (int k = 0; k <= kind.legBlocks(); k++)
			out.add(worldPos(top, perchFacing, l[0], -k, l[1]));
		return out;
	}

	/** Зупинилась і стала хатою на ногах: блоки — у світ на висоті ніг, ноги тверднуть, далі спускається драбина. */
	private void perchStart() {
		if (!(level() instanceof ServerLevel sl))
			return;
		perchPos = blockPosition();
		perchFacing = Direction.fromYRot(getYRot());
		setPos(perchPos.getX() + 0.5, perchPos.getY(), perchPos.getZ() + 0.5);
		lockYaw(perchFacing.toYRot());
		getNavigation().stop();
		setDeltaMovement(Vec3.ZERO);
		setNoGravity(true);
		noPhysics = true;
		attack = A_NONE;
		placePieces(sl, perchPos.above(kind.legBlocks()), perchFacing, true);
		pieces = new ArrayList<>();
		for (BlockPos p : legCells())
			if (sl.getBlockState(p).canBeReplaced())
				sl.setBlock(p, HutContent.legBlock.defaultBlockState(), Block.UPDATE_ALL);
		entityData.set(DATA_LADDER, 0F);
		setState(LADDER_DOWN);
		sl.playSound(null, perchPos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.NEUTRAL, 1.5F, 0.7F);
	}

	private void placeLadder(ServerLevel sl) {
		BlockState ladder = HutContent.ladder.defaultBlockState().setValue(HutLadderBlock.FACING, perchFacing);
		for (BlockPos p : ladderCells())
			if (sl.getBlockState(p).canBeReplaced())
				sl.setBlock(p, ladder, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	private void removeLadder(ServerLevel sl) {
		for (BlockPos p : ladderCells())
			if (sl.getBlockState(p).getBlock() instanceof HutLadderBlock)
				sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	/** Забрала драбину — знову хата-моб. Нова сутність, бо клієнт мусить отримати оновлені блоки (там могли щось переставити). */
	private void unperch() {
		if (!(level() instanceof ServerLevel sl))
			return;
		for (BlockPos p : legCells())
			if (sl.getBlockState(p).getBlock() instanceof HutLegBlock)
				sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		BlockPos top = perchPos.above(kind.legBlocks());
		if (!(sl.getBlockState(top).getBlock() instanceof HutHeartBlock)) {
			// серце хтось вибив — хата так і лишилась будівлею без ніг
			discard();
			return;
		}
		HutEntity n = HutContent.chickenHut.create(sl);
		if (n == null)
			return;
		List<HutWitchEntity> riders = captureWitches(sl, top, perchFacing, kind);
		n.setup(kind, color, capture(sl, top, perchFacing, kind));
		n.moveTo(getX(), getY(), getZ(), getYRot(), 0);
		n.yBodyRot = n.yBodyRotO = n.yHeadRot = n.yHeadRotO = getYRot();
		n.home = home;
		n.homeFacing = homeFacing;
		n.mode = TAME;
		n.defeated = true;
		n.perchCooldown = 60;
		sl.addFreshEntity(n);
		n.board(riders);
		sl.playSound(null, perchPos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.NEUTRAL, 1.5F, 0.6F);
		discard();
	}

	private void defeat() {
		defeated = true;
		mode = TAME;
		setTarget(null);
		attack = A_NONE;
		getNavigation().stop();
		bossEvent.removeAllPlayers();
		bossEvent.setVisible(false);
		setState(FALLING);
		playSound(SoundEvents.CHICKEN_DEATH, 3.0F, 0.25F);
		for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48)))
			p.displayClientMessage(Component.literal("§2Болотяна хата впала! Здається, вона вас визнала..."), false);
	}

	// ================================================================== стан
	public int getState() {
		return entityData.get(DATA_STATE);
	}

	private void setState(int s) {
		entityData.set(DATA_STATE, s);
		stateTicks = 0;
	}

	public HutKind kind() {
		return kind;
	}

	public int legColor() {
		return color;
	}

	public float ladderProgress() {
		return entityData.get(DATA_LADDER);
	}

	public boolean isActiveState() {
		return getState() == ACTIVE;
	}

	/** Для моделі: ноги крокують, лише коли хата на ногах і йде. */
	public boolean isWalkingState() {
		return getState() == ACTIVE;
	}

	/** Чи малювати блоки хати (коли хата на ногах як будівля — блоки у світі). */
	public boolean carriesBlocks() {
		int s = getState();
		return s != LADDER_DOWN && s != PERCHED && s != LADDER_UP;
	}

	public List<Piece> pieces() {
		return pieces;
	}

	public static boolean isFriend(Player p) {
		return p.getPersistentData().getLong(HutEvents.FRIEND_TAG) > p.level().getGameTime();
	}

	private boolean isAttacking() {
		return attack != A_NONE;
	}

	private void lockYaw(float yaw) {
		setYRot(yaw);
		yBodyRot = yHeadRot = yaw;
	}

	/** Хтось сказав «Хатко, хатко...» — повертається до нього дверима й сідає. */
	public boolean turnTo(Player p) {
		if (kind == HutKind.BOSS)
			return false;
		mode = TURN;
		who = p.getUUID();
		turnTicks = 0;
		away = false;
		setTarget(null);
		getNavigation().stop();
		return true;
	}

	/** Не хоче гостя — обертається до нього спиною й сідає. */
	public boolean turnAwayFrom(Player p) {
		boolean ok = turnTo(p);
		away = ok;
		return ok;
	}

	public int mode() {
		return mode;
	}

	@Nullable
	public UUID who() {
		return who;
	}

	/** Перенести хату (блоки, вміст скринь, серце з усією пам'яттю) з heart у dest одним махом — для подорожей із гостем усередині. */
	public static boolean transplant(ServerLevel sl, BlockPos heart, BlockPos dest) {
		BlockState hs = sl.getBlockState(heart);
		if (!(hs.getBlock() instanceof HutHeartBlock))
			return false;
		HutKind kind = hs.getValue(HutHeartBlock.KIND);
		Direction facing = hs.getValue(HutHeartBlock.FACING);
		List<Piece> pieces = capture(sl, heart, facing, kind);
		putPieces(sl, pieces, dest, facing);
		return true;
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_STATE, ACTIVE);
		entityData.define(DATA_LADDER, 0F);
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return kind == null ? super.getDimensions(pose) : EntityDimensions.fixed(kind.width, kind.height);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(2, new HutAttackGoal(this));
		goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8, 60) {
			@Override
			public boolean canUse() {
				return isActiveState() && (mode == WANDER && level().isNight() || mode == TAME) && getTarget() == null && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return isActiveState() && (mode == WANDER || mode == TAME) && super.canContinueToUse();
			}

			@Nullable
			@Override
			protected Vec3 getPosition() {
				// бродить довкола свого місця, далеко не відходить
				int r = mode == TAME ? 40 : 20;
				if (home.distSqr(blockPosition()) > r * r)
					return DefaultRandomPos.getPosTowards(HutEntity.this, 14, 7, Vec3.atBottomCenterOf(home), Math.PI / 2);
				return DefaultRandomPos.getPos(HutEntity.this, 14, 7);
			}
		});
		targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return isActiveState() && mode != TURN && mode != RETREAT && mode != TAME && super.canUse();
			}
		});
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
				e -> isActiveState() && e instanceof Player p && (mode == BOSS || mode == WANDER && level().isNight() && !isFriend(p))));
	}

	// ================================================================== тік
	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			int s = getState();
			if (s != clientState) {
				riseState.stop();
				sitState.stop();
				fallState.stop();
				getupState.stop();
				switch (s) {
					case RISING -> riseState.start(tickCount);
					case SITTING -> sitState.start(tickCount);
					case FALLING -> fallState.start(tickCount);
					case GETUP -> getupState.start(tickCount);
					default -> {
					}
				}
				clientState = s;
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide || !(level() instanceof ServerLevel sl))
			return;
		stateTicks++;
		if (kind == HutKind.BOSS) {
			boolean show = !defeated && (getState() == ACTIVE || getState() == RISING);
			bossEvent.setVisible(show);
			bossEvent.setProgress(getHealth() / getMaxHealth());
		}
		int s = getState();
		if (s != ACTIVE) {
			// поки встає, сідає чи стоїть будівлею — нерухома
			getNavigation().stop();
			setDeltaMovement(0, s >= LADDER_DOWN ? 0 : getDeltaMovement().y, 0);
			switch (s) {
				case RISING -> {
					if (stateTicks == kind.riseTicks() / 2)
						playSound(SoundEvents.CHICKEN_AMBIENT, 2.5F, 0.4F);
					if (stateTicks >= kind.riseTicks()) {
						setState(ACTIVE);
						if ((mode == ANGRY || mode == BOSS) && who != null) {
							Player p = sl.getPlayerByUUID(who);
							if (p != null && !p.isCreative() && !p.isSpectator())
								setTarget(p);
						}
					}
				}
				case SITTING -> {
					lockYaw(sitFacing.toYRot());
					if (stateTicks == kind.riseTicks() * 3 / 5)
						playSound(SoundEvents.ANVIL_LAND, 0.6F, 0.5F); // гуп об землю
					if (stateTicks >= kind.riseTicks())
						settle();
				}
				case FALLING -> {
					if (stateTicks == 20) { // гепнулась на дупу
						playSound(SoundEvents.ANVIL_LAND, 2.0F, 0.35F);
						sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState()), getX(), getY() + 0.2, getZ(), 120, 3, 0.2, 3, 0.2);
					}
					if (stateTicks >= FALL_TICKS)
						setState(GETUP);
				}
				case GETUP -> {
					if (stateTicks >= GETUP_TICKS) {
						setHealth(getMaxHealth());
						if (onGround())
							perchStart();
						else
							setState(ACTIVE);
					}
				}
				case LADDER_DOWN -> {
					entityData.set(DATA_LADDER, Math.min(1F, stateTicks / (float) LADDER_TICKS));
					if (stateTicks % 5 == 0)
						sl.playSound(null, perchPos, SoundEvents.LADDER_STEP, SoundSource.NEUTRAL, 1.0F, 0.8F);
					if (stateTicks >= LADDER_TICKS) {
						placeLadder(sl);
						entityData.set(DATA_LADDER, 1F);
						awayTicks = 0;
						setState(PERCHED);
					}
				}
				case PERCHED -> {
					lockYaw(perchFacing.toYRot());
					if (stateTicks % 10 == 0) {
						boolean near = sl.getNearestPlayer(getX(), getY(), getZ(), 15, p -> !p.isSpectator()) != null;
						awayTicks = near ? 0 : awayTicks + 10;
						if (awayTicks >= 100) {
							removeLadder(sl);
							setState(LADDER_UP);
						}
					}
				}
				case LADDER_UP -> {
					entityData.set(DATA_LADDER, Math.max(0F, 1F - stateTicks / (float) LADDER_TICKS));
					if (stateTicks % 5 == 0)
						sl.playSound(null, perchPos, SoundEvents.LADDER_STEP, SoundSource.NEUTRAL, 1.0F, 1.0F);
					if (stateTicks >= LADDER_TICKS)
						unperch();
				}
				default -> {
				}
			}
			return;
		}
		if (attackCooldown > 0)
			attackCooldown--;
		if (hopDelay > 0)
			hopDelay--;
		hopTick();
		attackTick(sl);
		clearTreesInWay();
		if (tickCount % 20 == 0)
			HutLife.walking(sl, this);
		switch (mode) {
			case TURN -> turnTick();
			case TAME -> tameTick(sl);
			case RELOCATE -> relocateTick(sl);
			case STALK -> stalkTick(sl);
			case LEAD -> leadTick(sl);
			default -> combatTick(sl);
		}
	}

	private void combatTick(ServerLevel sl) {
		if (mode == RETREAT)
			setTarget(null);
		LivingEntity t = getTarget();
		boolean hostile = mode == ANGRY || mode == BOSS;
		if (t != null && (!t.isAlive() || t instanceof Player p && (p.isCreative() || p.isSpectator() || isFriend(p) && !hostile))) {
			setTarget(null);
			t = null;
		}
		Player foe = who == null ? null : sl.getPlayerByUUID(who);
		double range = mode == BOSS ? 40 : 48;
		if (hostile && t == null && foe != null && foe.isAlive() && !foe.isCreative() && !foe.isSpectator() && distanceToSqr(foe) < range * range && idle < 200)
			setTarget(t = foe);
		idle = t == null ? idle + 1 : 0;
		boolean goHome = mode == RETREAT || idle > (mode == BOSS ? 200 : 100) && (hostile || !level().isNight());
		if (goHome)
			homeTick();
		else
			homeTicks = stuck = 0;
	}

	/** Повертається на своє місце й сідає; застрягла чи заблукала — сідає, де стоїть. */
	private void homeTick() {
		homeTicks++;
		double dx = home.getX() + 0.5 - getX(), dz = home.getZ() + 0.5 - getZ();
		double d = Math.sqrt(dx * dx + dz * dz);
		if (d < 1.2 && Math.abs(getY() - home.getY()) < 1.0) {
			setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
			startSit(homeFacing);
			return;
		}
		if (homeTicks % 20 == 1)
			getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
		stuck = getNavigation().isDone() && hopPending == 0 && onGround() ? stuck + 1 : 0;
		if (stuck > 60 || homeTicks > 1200)
			startSit(Direction.fromYRot(getYRot()));
	}

	private void turnTick() {
		getNavigation().stop();
		Player p = who == null ? null : level().getPlayerByUUID(who);
		if (p == null || distanceToSqr(p) > 64 * 64) {
			startSit(Direction.fromYRot(getYRot()));
			return;
		}
		turnTicks++;
		float want = (float) (Mth.atan2(p.getZ() - getZ(), p.getX() - getX()) * Mth.RAD_TO_DEG) - 90F;
		if (away)
			want += 180F;
		Direction face = Direction.fromYRot(want);
		float diff = Mth.wrapDegrees(face.toYRot() - getYRot());
		setYRot(getYRot() + Mth.clamp(diff, -6F, 6F));
		if (turnTicks % 12 == 0)
			playSound(SoundEvents.WOOD_STEP, 1.5F, 0.5F);
		if (Math.abs(diff) < 0.5F && turnTicks > 10)
			startSit(face);
	}

	/** Переможена болотяна: блукає; хтось підійшов — зупиняється й стає хатою на ногах. */
	private void tameTick(ServerLevel sl) {
		setTarget(null);
		if (perchCooldown > 0) {
			perchCooldown--;
			return;
		}
		if (onGround() && hopPending == 0 && sl.getNearestPlayer(getX(), getY(), getZ(), 12, p -> !p.isSpectator()) != null)
			perchStart();
	}

	/** Куди вести (для LEAD) чи куди переїхати (для RELOCATE). */
	public void guide(@Nullable BlockPos to) {
		relocTarget = to == null ? null : to.immutable();
	}

	private void goHome() {
		mode = RETREAT;
		homeTicks = stuck = 0;
		getNavigation().stop();
	}

	/**
	 * Скрадається за гостем, що пішов від неї: тримається кроків за десять позаду; щойно гість обернеться й гляне —
	 * завмирає, ніби й не рухалась. Тричі спіймана зблизька (або набридло) — чимчикує додому.
	 */
	private void stalkTick(ServerLevel sl) {
		setTarget(null);
		homeTicks++;
		Player p = who == null ? null : sl.getPlayerByUUID(who);
		if (p == null || !p.isAlive() || p.isSpectator() || distanceToSqr(p) > 72 * 72 || homeTicks > 2400 || stalkCaught >= 3) {
			HutOutings.stalkEnd(sl, this, p, stalkCaught);
			goHome();
			return;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 me = position().add(0, kind.legHeight() + kind.sizeY() * 0.5, 0);
		Vec3 to = me.subtract(eye);
		double d = to.length();
		boolean seen = d < 56 && p.getViewVector(1F).dot(to.scale(1 / Math.max(0.01, d))) > 0.55;
		if (seen) {
			getNavigation().stop();
			setDeltaMovement(0, getDeltaMovement().y, 0);
			if (stalkFrozen++ == 0) {
				playSound(SoundEvents.WOOD_STEP, 1.2F, 0.45F); // рипнула й стала
				if (d < 20)
					HutOutings.stalkCaught(sl, this, p, ++stalkCaught);
			}
			return;
		}
		stalkFrozen = 0;
		double hd = Math.sqrt(Mth.square(p.getX() - getX()) + Mth.square(p.getZ() - getZ()));
		if (hd > 11) {
			if (homeTicks % 10 == 1 || getNavigation().isDone())
				getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), hd > 24 ? 1.0 : 0.7);
		} else
			getNavigation().stop();
		if (homeTicks % 30 == 0 && getDeltaMovement().horizontalDistanceSqr() > 1.0E-3)
			playSound(SoundEvents.WOOD_STEP, 0.4F, 0.6F + random.nextFloat() * 0.2F); // тихесенько ступає
	}

	/** Веде друга до знахідки: іде попереду, озирається й чекає, якщо той відстав; на місці — гребе землю. */
	private void leadTick(ServerLevel sl) {
		setTarget(null);
		homeTicks++;
		Player p = who == null ? null : sl.getPlayerByUUID(who);
		if (relocTarget == null || p == null || !p.isAlive() || distanceToSqr(p) > 80 * 80 || homeTicks > 3600) {
			goHome();
			return;
		}
		double dx = relocTarget.getX() + 0.5 - getX(), dz = relocTarget.getZ() + 0.5 - getZ();
		if (dx * dx + dz * dz < 9 || stuck > 100) {
			HutOutings.ledArrived(sl, this, p, stuck > 100 ? blockPosition() : relocTarget);
			relocTarget = null;
			goHome();
			return;
		}
		if (distanceToSqr(p) > 16 * 16) { // відстав — стоїть, озирається, кличе
			getNavigation().stop();
			getLookControl().setLookAt(p, 10F, 10F);
			float want = (float) (Mth.atan2(p.getZ() - getZ(), p.getX() - getX()) * Mth.RAD_TO_DEG) - 90F;
			setYRot(getYRot() + Mth.clamp(Mth.wrapDegrees(want - getYRot()), -4F, 4F));
			yBodyRot = getYRot();
			if (homeTicks % 60 == 0)
				playSound(SoundEvents.CHICKEN_AMBIENT, 2.0F, 0.5F);
			stuck = 0;
			return;
		}
		if (homeTicks % 20 == 1)
			getNavigation().moveTo(relocTarget.getX() + 0.5, relocTarget.getY(), relocTarget.getZ() + 0.5, 0.8);
		stuck = getNavigation().isDone() && hopPending == 0 && onGround() ? stuck + 1 : 0;
		if (homeTicks % 80 == 0)
			playSound(SoundEvents.CHICKEN_AMBIENT, 1.5F, 0.6F);
	}

	/** Переїзд: іде на нове місце й сідає там. */
	private void relocateTick(ServerLevel sl) {
		if (getTarget() != null) { // зачепили дорогою
			mode = ANGRY;
			return;
		}
		if (relocTarget == null) {
			relocTarget = pickSpot(sl);
			if (relocTarget == null) {
				startSit(homeFacing);
				return;
			}
		}
		homeTicks++;
		double dx = relocTarget.getX() + 0.5 - getX(), dz = relocTarget.getZ() + 0.5 - getZ();
		if (dx * dx + dz * dz < 2.0) {
			startSit(Direction.fromYRot(getYRot()));
			return;
		}
		if (homeTicks % 20 == 1)
			getNavigation().moveTo(relocTarget.getX() + 0.5, relocTarget.getY(), relocTarget.getZ() + 0.5, 0.9);
		stuck = getNavigation().isDone() && hopPending == 0 && onGround() ? stuck + 1 : 0;
		if (stuck > 80 || homeTicks > 1600)
			startSit(Direction.fromYRot(getYRot()));
	}

	/** Рівне сухе місце за 20–40 блоків, де хата вміститься. */
	@Nullable
	private BlockPos pickSpot(ServerLevel sl) {
		int r = Math.max(kind.maxX(), kind.maxZ());
		boolean away = net.mcreator.mythologyolenchik.settlement.Roads.civilised(sl, blockPosition(), 56);
		for (int i = 0; i < 40; i++) {
			double a = random.nextDouble() * Math.PI * 2, d = (away ? 40 : 20) + random.nextDouble() * 24;
			int x = Mth.floor(getX() + Math.cos(a) * d), z = Mth.floor(getZ() + Math.sin(a) * d);
			int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos p = new BlockPos(x, y, z);
			if (!sl.getFluidState(p.below()).isEmpty() || !sl.getFluidState(p).isEmpty())
				continue;
			// не до села й не до шляху
			if (net.mcreator.mythologyolenchik.settlement.Roads.civilised(sl, p, 56))
				continue;
			boolean flat = true;
			for (int[] c : new int[][] {{-r, -r}, {r, -r}, {-r, r}, {r, r}})
				if (Math.abs(sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + c[0], z + c[1]) - y) > 1)
					flat = false;
			if (flat)
				return p;
		}
		return null;
	}

	/** Хата прибирає гілки й стовбури на шляху. */
	private void clearTreesInWay() {
		if (tickCount % 4 != 0 || getDeltaMovement().horizontalDistanceSqr() < 1.0E-4 || !ForgeEventFactory.getMobGriefingEvent(level(), this))
			return;
		double r = Math.max(kind.maxX(), kind.maxZ()) + 0.5;
		double y0 = getY() + kind.legHeight();
		AABB box = new AABB(getX() - r, y0, getZ() - r, getX() + r, y0 + kind.sizeY(), getZ() + r);
		for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)))
			if (level().getBlockState(pos).is(net.minecraft.tags.BlockTags.LEAVES)
					|| level().getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS))
				level().destroyBlock(pos, true, this);
	}

	private BlockState groundState() {
		BlockState g = level().getBlockState(blockPosition().below());
		return g.isAir() ? Blocks.DIRT.defaultBlockState() : g;
	}

	// ================================================================== хода стрибками (мала хата на одній нозі)
	void startHop(double dx, double dz, double speed) {
		double d = Math.sqrt(dx * dx + dz * dz);
		if (d < 1.0E-3)
			return;
		hopDir = new Vec3(dx / d, 0, dz / d).scale(Math.min(0.5, 0.32 * speed + d * 0.02));
		hopDelay = 18;
		hopPending = 5;
		level().broadcastEntityEvent(this, EV_HOP);
	}

	private void hopTick() {
		if (hopPending > 0 && --hopPending == 0) {
			setDeltaMovement(hopDir.x, 0.55, hopDir.z);
			hasImpulse = true;
			airborne = true;
		} else if (attack != A_LEAP && airborne && onGround() && hopPending == 0) {
			airborne = false;
			playSound(SoundEvents.RAVAGER_STEP, 1.2F, 0.6F);
		}
	}

	static class HopMoveControl extends MoveControl {
		HopMoveControl(HutEntity hut) {
			super(hut);
		}

		@Override
		public void tick() {
			HutEntity h = (HutEntity) mob;
			if (h.kind != HutKind.SMALL) {
				super.tick();
				return;
			}
			mob.setSpeed(0);
			mob.setZza(0);
			if (operation != MoveControl.Operation.MOVE_TO)
				return;
			double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ();
			if (dx * dx + dz * dz < 0.3) {
				operation = MoveControl.Operation.WAIT;
				return;
			}
			float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
			mob.setYRot(rotlerp(mob.getYRot(), yaw, 25F));
			if (mob.onGround() && h.hopDelay <= 0 && h.hopPending == 0 && !h.isAttacking())
				h.startHop(dx, dz, speedModifier);
		}
	}

	// ================================================================== напад
	void chooseAttack(LivingEntity t, double d) {
		boolean boss = kind == HutKind.BOSS;
		boolean phase2 = boss && getHealth() < getMaxHealth() / 2;
		boolean close = d < kind.reach && Math.abs(t.getY() - getY()) < 5;
		if (close && hasLineOfSight(t)) {
			int around = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(kind.reach, 1, kind.reach), e -> e != this && !hasPassenger(e) && e.isAlive()).size();
			start(around > 1 || random.nextInt(3) == 0 ? A_STOMP : A_KICK, phase2);
			return;
		}
		if (boss && d < 26 && hasLineOfSight(t)) {
			List<Integer> pool = new ArrayList<>(List.of(A_POTION, A_POTION, A_POTION));
			if (d > 7 && d < 18)
				pool.add(A_LEAP);
			if (phase2) {
				pool.add(A_FIRE);
				pool.add(A_FIRE);
				if (d > 6)
					pool.add(A_CHARGE);
				if (d > 7 && d < 18)
					pool.add(A_LEAP);
			}
			start(pool.get(random.nextInt(pool.size())), phase2);
			return;
		}
		if (!boss && d > 5 && d < 12 && hasLineOfSight(t) && random.nextInt(kind == HutKind.SMALL ? 25 : 60) == 0)
			start(A_LEAP, false);
	}

	private void start(int a, boolean phase2) {
		attack = a;
		attackT = 0;
		int cd = switch (a) {
			case A_KICK -> 28;
			case A_STOMP -> 45;
			case A_LEAP -> 70;
			case A_POTION -> 40;
			case A_CHARGE -> 90;
			default -> 60;
		};
		attackCooldown = phase2 ? cd * 2 / 3 : cd;
		getNavigation().stop();
		switch (a) {
			case A_KICK -> {
				level().broadcastEntityEvent(this, EV_KICK);
				playSound(SoundEvents.CHICKEN_HURT, 2.0F, 0.4F);
			}
			case A_STOMP -> level().broadcastEntityEvent(this, EV_STOMP);
			case A_LEAP -> {
				level().broadcastEntityEvent(this, EV_LEAP);
				playSound(SoundEvents.CHICKEN_AMBIENT, 2.5F, 0.3F);
			}
			case A_POTION, A_FIRE -> level().broadcastEntityEvent(this, EV_TOSS);
			case A_CHARGE -> {
				chargeHit.clear();
				playSound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.6F);
			}
			default -> {
			}
		}
	}

	private void attackTick(ServerLevel sl) {
		if (attack == A_NONE)
			return;
		attackT++;
		LivingEntity t = getTarget();
		boolean phase2 = kind == HutKind.BOSS && getHealth() < getMaxHealth() / 2;
		switch (attack) {
			case A_KICK -> {
				if (attackT == 8 && t != null && t.isAlive() && distanceToSqr(t) < (kind.reach + 0.8) * (kind.reach + 0.8) && doHurtTarget(t)) {
					Vec3 push = t.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.6);
					t.push(push.x, 0.55, push.z);
					t.hurtMarked = true;
				}
				if (attackT > 18)
					attack = A_NONE;
			}
			case A_STOMP -> {
				if (attackT == 15)
					quake(sl, kind.reach + 0.6, 0.75F);
				if (attackT > 28)
					attack = A_NONE;
			}
			case A_LEAP -> {
				if (attackT == 8) {
					Vec3 to = t != null ? t.position().subtract(position()) : getLookAngle().scale(8);
					double d = Math.min(Math.sqrt(to.x * to.x + to.z * to.z), kind == HutKind.BOSS ? 16 : 10);
					Vec3 dir = new Vec3(to.x, 0, to.z).normalize().scale(d * 0.1);
					setDeltaMovement(dir.x, kind == HutKind.BOSS ? 1.1 : 0.8, dir.z);
					hasImpulse = true;
					airborne = false;
				}
				if (attackT > 10 && !onGround())
					airborne = true;
				if (airborne && onGround()) {
					airborne = false;
					quake(sl, kind.reach + 1.8, 1.1F);
					attack = A_NONE;
				}
				if (attackT > 80)
					attack = A_NONE;
			}
			case A_POTION -> {
				if (t != null && (attackT == 10 || phase2 && (attackT == 16 || attackT == 22)))
					throwPotion(sl, t, phase2);
				if (attackT > 30)
					attack = A_NONE;
			}
			case A_FIRE -> {
				if (t != null && (attackT == 8 || attackT == 14 || attackT == 20))
					fireball(sl, t);
				if (attackT > 26)
					attack = A_NONE;
			}
			case A_CHARGE -> {
				if (t != null && attackT % 5 == 1)
					getNavigation().moveTo(t, 2.2);
				for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.8), e -> e != this && !hasPassenger(e) && e.isAlive())) {
					if (!chargeHit.add(e.getId()) || e instanceof Player p && isFriend(p) && mode != BOSS)
						continue;
					if (e.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) {
						Vec3 push = e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(2.0);
						e.push(push.x, 0.8, push.z);
						e.hurtMarked = true;
						playSound(SoundEvents.ANVIL_LAND, 1.0F, 0.6F);
					}
				}
				if (attackT > 50 || t == null) {
					getNavigation().stop();
					attack = A_NONE;
				}
			}
			default -> attack = A_NONE;
		}
	}

	/** Гуп! — земля здригається, все довкола підкидає. */
	private void quake(ServerLevel sl, double radius, float mult) {
		float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult;
		for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(getX() - radius, getY() - 1, getZ() - radius, getX() + radius, getY() + 3, getZ() + radius))) {
			if (e == this || hasPassenger(e) || e instanceof Player p && isFriend(p) && mode != BOSS || e.distanceToSqr(this) > radius * radius)
				continue;
			if (e.hurt(damageSources().mobAttack(this), dmg)) {
				Vec3 push = e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.9);
				e.push(push.x, 0.75, push.z);
				e.hurtMarked = true;
			}
		}
		sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState()), getX(), getY() + 0.1, getZ(), (int) (radius * 18), radius / 2, 0.1, radius / 2, 0.2);
		playSound(SoundEvents.ANVIL_LAND, 1.4F, 0.45F);
	}

	private static final Potion[] POTIONS = {Potions.POISON, Potions.SLOWNESS, Potions.WEAKNESS, Potions.HARMING};

	/** Зілля летить із дверей хати. */
	private void throwPotion(ServerLevel sl, LivingEntity t, boolean phase2) {
		int[] door = HutShapes.DOOR[kind.ordinal()];
		Vec3 from = localToWorld(door[0] + random.nextGaussian() * 0.3, kind.legHeight() + 1.6, door[2] + 0.2);
		Potion potion = POTIONS[random.nextInt(POTIONS.length)];
		ItemStack stack = PotionUtils.setPotion(new ItemStack(phase2 && random.nextInt(3) == 0 ? Items.LINGERING_POTION : Items.SPLASH_POTION), potion);
		ThrownPotion tp = new ThrownPotion(sl, this);
		tp.setItem(stack);
		tp.setPos(from.x, from.y, from.z);
		double dx = t.getX() + t.getDeltaMovement().x * 8 - from.x, dy = t.getY() - from.y, dz = t.getZ() + t.getDeltaMovement().z * 8 - from.z;
		double dist = Math.sqrt(dx * dx + dz * dz);
		tp.shoot(dx, dy + dist * 0.25, dz, (float) Mth.clamp(0.5 + dist * 0.035, 0.6, 1.4), 5F);
		sl.addFreshEntity(tp);
		sl.playSound(null, from.x, from.y, from.z, SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.5F, 0.6F);
	}

	/** Вогонь із комина. */
	private void fireball(ServerLevel sl, LivingEntity t) {
		int[] c = HutShapes.CHIMNEY[kind.ordinal()];
		Vec3 from = localToWorld(c[0], kind.legHeight() + c[1] + 0.6, c[2]);
		double dx = t.getX() - from.x + random.nextGaussian() * 1.5, dy = t.getY(0.5) - from.y, dz = t.getZ() - from.z + random.nextGaussian() * 1.5;
		SmallFireball fb = new SmallFireball(sl, this, dx, dy, dz);
		fb.setPos(from.x, from.y, from.z);
		sl.addFreshEntity(fb);
		sl.playSound(null, from.x, from.y, from.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.5F, 0.6F);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 10, 0.2, 0.2, 0.2, 0.02);
	}

	@Override
	public void handleEntityEvent(byte id) {
		switch (id) {
			case EV_KICK -> kickState.start(tickCount);
			case EV_STOMP -> stompState.start(tickCount);
			case EV_LEAP -> leapState.start(tickCount);
			case EV_TOSS -> tossState.start(tickCount);
			case EV_HOP -> hopState.start(tickCount);
			default -> super.handleEntityEvent(id);
		}
	}

	/** Біжить до цілі, з ближньої відстані б'є ногою або гупає; болотяна ще й кидає зілля, стрибає, палить. */
	static class HutAttackGoal extends Goal {
		private final HutEntity hut;
		private int repath;

		HutAttackGoal(HutEntity hut) {
			this.hut = hut;
			setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity t = hut.getTarget();
			return hut.isActiveState() && (hut.mode == WANDER || hut.mode == ANGRY || hut.mode == BOSS) && t != null && t.isAlive();
		}

		@Override
		public void stop() {
			hut.getNavigation().stop();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity t = hut.getTarget();
			if (t == null)
				return;
			double dx = t.getX() - hut.getX(), dz = t.getZ() - hut.getZ();
			double d = Math.sqrt(dx * dx + dz * dz);
			if (hut.attack == A_CHARGE) {
				// біжить напролом — кермує атака
			} else if (hut.isAttacking()) {
				hut.getNavigation().stop();
			} else if (d > hut.kind.reach - 1.2) {
				if (--repath <= 0) {
					repath = 10;
					hut.getNavigation().moveTo(t, 1.1);
				}
			} else {
				hut.getNavigation().stop();
			}
			// хата не має голови — повертається вся
			float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
			if (d < 10 || hut.isAttacking())
				hut.setYRot(hut.getYRot() + Mth.clamp(Mth.wrapDegrees(want - hut.getYRot()), -10F, 10F));
			if (hut.attackCooldown <= 0 && !hut.isAttacking())
				hut.chooseAttack(t, d);
		}
	}

	// ================================================================== поведінка «будинку»
	@Override
	protected float tickHeadTurn(float yRot, float animStep) {
		yBodyRot = getYRot();
		yHeadRot = getYRot();
		return animStep;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.DROWN) || source.is(DamageTypeTags.IS_FALL))
			return false;
		boolean force = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		if (!force && (!isActiveState() || mode == TAME))
			return false;
		if (source.getEntity() == this)
			return false; // власне зілля
		if (level().isClientSide)
			return super.hurt(source, amount);
		if (kind == HutKind.BOSS && mode == BOSS && source.getEntity() instanceof Player cp && cp.isCreative()) {
			// для перевірки: у креативі один удар — і болотяна переможена
			super.hurt(source, Math.max(0, getHealth() - 1));
			defeat();
			return true;
		}
		if (source.getEntity() instanceof Player p && !p.isCreative() && (mode == RELOCATE || mode == WANDER || mode == STALK || mode == LEAD)) {
			mode = ANGRY;
			who = p.getUUID();
		}
		if (!force && amount >= getHealth()) {
			if (kind == HutKind.BOSS && mode == BOSS) {
				super.hurt(source, Math.max(0, getHealth() - 1));
				defeat();
				return true;
			}
			// хату не вб'єш — знесилена, вона шкандибає додому й сідає
			amount = Math.max(0, getHealth() - 1);
			mode = RETREAT;
			playSound(SoundEvents.CHICKEN_DEATH, 2.5F, 0.35F);
		}
		boolean r = super.hurt(source, amount);
		if (mode == RETREAT)
			setTarget(null);
		return r;
	}

	@Override
	public void remove(RemovalReason reason) {
		// хату прибрали командою чи ще як — бабуся не губиться, лишається на місці
		if (!level().isClientSide && reason.shouldDestroy() && level() instanceof ServerLevel sl) {
			BlockPos at = blockPosition().above(isActiveState() ? kind.legBlocks() : 0);
			dropWitches(sl, at, Direction.fromYRot(getYRot()));
			if (!witches.isEmpty())
				restoreWitches(sl, at, Direction.fromYRot(getYRot()));
		}
		super.remove(reason);
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (kind == HutKind.BOSS && !defeated)
			bossEvent.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossEvent.removePlayer(player);
	}

	@Override
	public boolean causeFallDamage(float distance, float mult, DamageSource source) {
		return false;
	}

	@Override
	public boolean isImmobile() {
		return super.isImmobile() || getState() != ACTIVE;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		double r = Math.max(kind.maxX(), kind.maxZ()) + 1;
		return new AABB(getX() - r, getY() - 1, getZ() - r, getX() + r, getY() + kind.legHeight() + kind.sizeY() + 1, getZ() + r);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return isActiveState() ? SoundEvents.CHICKEN_AMBIENT : null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.CHICKEN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.CHICKEN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return (kind == HutKind.BOSS ? 0.25F : kind == HutKind.SMALL ? 0.55F : 0.35F) + random.nextFloat() * 0.1F;
	}

	@Override
	protected float getSoundVolume() {
		return kind == HutKind.BOSS ? 3.0F : 2.0F;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		if (kind != HutKind.SMALL)
			playSound(SoundEvents.RAVAGER_STEP, kind == HutKind.BOSS ? 1.4F : 0.9F, kind == HutKind.BOSS ? 0.5F : 0.7F);
	}

	// ================================================================== збереження й мережа
	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		ListTag list = new ListTag();
		for (Piece p : pieces) {
			CompoundTag c = new CompoundTag();
			c.putByte("x", (byte) p.x());
			c.putByte("y", (byte) p.y());
			c.putByte("z", (byte) p.z());
			c.put("state", NbtUtils.writeBlockState(p.state()));
			if (p.tag() != null)
				c.put("nbt", p.tag());
			list.add(c);
		}
		tag.put("Pieces", list);
		ListTag wl = new ListTag();
		wl.addAll(witches);
		tag.put("Witches", wl);
		tag.putByte("Kind", (byte) kind.ordinal());
		tag.putByte("LegColor", (byte) color);
		tag.putBoolean("Defeated", defeated);
		tag.put("Home", NbtUtils.writeBlockPos(home));
		tag.putByte("HomeFacing", (byte) homeFacing.get2DDataValue());
		tag.putByte("Mode", (byte) mode);
		tag.putBoolean("Away", away);
		tag.putByte("HutState", (byte) getState());
		tag.put("SitPos", NbtUtils.writeBlockPos(sitPos));
		tag.putByte("SitFacing", (byte) sitFacing.get2DDataValue());
		tag.put("PerchPos", NbtUtils.writeBlockPos(perchPos));
		tag.putByte("PerchFacing", (byte) perchFacing.get2DDataValue());
		if (who != null)
			tag.putUUID("Who", who);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		pieces = new ArrayList<>();
		for (Tag t : tag.getList("Pieces", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			pieces.add(new Piece(c.getByte("x"), c.getByte("y"), c.getByte("z"), NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), c.getCompound("state")),
					c.contains("nbt") ? c.getCompound("nbt") : null));
		}
		witches = new ArrayList<>();
		for (Tag t : tag.getList("Witches", Tag.TAG_COMPOUND))
			witches.add((CompoundTag) t);
		kind = HutKind.byId(tag.getByte("Kind"));
		color = tag.getByte("LegColor");
		defeated = tag.getBoolean("Defeated");
		refreshDimensions();
		home = NbtUtils.readBlockPos(tag.getCompound("Home"));
		homeFacing = Direction.from2DDataValue(tag.getByte("HomeFacing"));
		mode = tag.getByte("Mode");
		away = tag.getBoolean("Away");
		who = tag.hasUUID("Who") ? tag.getUUID("Who") : null;
		sitPos = NbtUtils.readBlockPos(tag.getCompound("SitPos"));
		sitFacing = Direction.from2DDataValue(tag.getByte("SitFacing"));
		perchPos = NbtUtils.readBlockPos(tag.getCompound("PerchPos"));
		perchFacing = Direction.from2DDataValue(tag.getByte("PerchFacing"));
		int s = tag.getByte("HutState");
		switch (s) {
			case SITTING -> { // недосіла — досідає одразу
				entityData.set(DATA_STATE, SITTING);
				stateTicks = 1000;
			}
			case FALLING, GETUP -> {
				entityData.set(DATA_STATE, GETUP);
				stateTicks = GETUP_TICKS;
			}
			case LADDER_DOWN, PERCHED, LADDER_UP -> {
				noPhysics = true;
				setNoGravity(true);
				entityData.set(DATA_STATE, s == PERCHED ? PERCHED : s);
				entityData.set(DATA_LADDER, s == LADDER_UP ? 0F : 1F);
				stateTicks = s == PERCHED ? 0 : LADDER_TICKS;
			}
			default -> entityData.set(DATA_STATE, ACTIVE);
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}

	@Override
	public void writeSpawnData(FriendlyByteBuf buf) {
		buf.writeByte(kind.ordinal());
		buf.writeByte(color);
		buf.writeVarInt(pieces.size());
		for (Piece p : pieces) {
			buf.writeByte(p.x());
			buf.writeByte(p.y());
			buf.writeByte(p.z());
			buf.writeVarInt(Block.getId(p.state()));
		}
	}

	@Override
	public void readSpawnData(FriendlyByteBuf buf) {
		kind = HutKind.byId(buf.readByte());
		color = buf.readByte();
		int n = buf.readVarInt();
		List<Piece> list = new ArrayList<>(n);
		for (int i = 0; i < n; i++)
			list.add(new Piece(buf.readByte(), buf.readByte(), buf.readByte(), Block.stateById(buf.readVarInt()), null));
		pieces = list;
		refreshDimensions();
	}
}
