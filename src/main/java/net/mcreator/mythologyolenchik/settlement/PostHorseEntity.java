package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;

/**
 * Кінь конюха — свій, з ім'ям, живе в загоні за шинком. Найняли конюха — він відчиняє ворота, кінь виходить на стежку,
 * конюх сідає, гість — позаду нього, і їдуть шляхом до іншого селища. Там конюх прив'язує коня до тину, іде до шинку
 * перехилити чарку, а тоді їде додому й заводить коня назад у загін.
 */
public class PostHorseEntity extends Horse {
	public static final int HOME = 0, WAIT = 1, RIDE = 2, REST = 3, BACK = 4, OUT = 5, IN = 6;
	static final String[] NAMES = {"Гнідко", "Сивко", "Вороний", "Буланко", "Ласка", "Зірка", "Вітер", "Каштан"};

	private int stage, homeId = -1, destId = -1, paid;
	private boolean paidInCopper;
	@Nullable
	private UUID hostler, guest;
	private int road = -1, roadPos, roadDir = 1;
	private long stageAt, guestOff;
	private int storyAt;
	/** Удвічі швидше за найпрудкішого коня в грі (0,3375). */
	static final double FAST = 0.3375, SPEED = 2.0;
	static final String[] STORIES = {"Оцей " + "мій кінь торік на ярмарку в Сорочинцях усіх обскакав — циган три дні ходив, торгувався!",
			"Як я ще парубком був, то пошту возив. Раз уночі під лісом — вогники. Я коня в галоп, а воно за нами... Аж до самого броду!",
			"Коня треба слухати. Хропе — значить, щось у кущах. Мій дід так від розбійників урятувався.",
			"Оце місце звуть Вовчою балкою. Колись тут чумаки валку загубили — самі вози стояли, а людей ані сліду.",
			"Підкова на дорозі — то на щастя. Я їх зо два десятки над дверима маю.",
			"У шинку в сусідньому селі горілка добра, а от шинкар — скнара. Побачиш сам.",
			"Тримайся міцніше, зараз спуск! Цей не спіткнеться, не бійся.",
			"Кажуть, на Купала коні розмовляють людським голосом. Я раз підслухав — та нічого путнього, все про овес."};
	@Nullable
	private Vec3 lastProgress;
	private int detour;

	public PostHorseEntity(EntityType<? extends Horse> type, Level level) {
		super(type, level);
		setMaxUpStep(1.1F);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		// удома, у загоні — звичайний кінь: походжає, роззирається
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
			@Override
			public boolean canUse() {
				return stage == HOME && !isLeashed() && super.canUse();
			}
		});
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	/** Новий кінь у загоні при шинку. */
	void stable(Settlement home, int k) {
		homeId = home.id;
		stage = HOME;
		setVariant(Variant.values()[random.nextInt(Variant.values().length)]);
		setTamed(true);
		setAge(0);
		setCustomName(Component.literal(NAMES[Math.floorMod(home.id * 3 + k, NAMES.length)]));
		setPersistenceRequired();
		fast();
	}

	private void fast() {
		var a = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (a != null && a.getBaseValue() < FAST)
			a.setBaseValue(FAST);
	}

	/** Кінь не в загоні (чи стоїть у проході) — сам іде назад. */
	void checkHome() {
		if (stage == HOME && level() instanceof ServerLevel l && paddock(l) != null && !inPaddock(l) && !isLeashed())
			go(IN);
	}

	boolean home() {
		return stage == HOME;
	}

	int homeId() {
		return homeId;
	}

	/** Найняли: вивести коня з загону на стежку, де конюх сяде. */
	void setup(Settlement home, Settlement dest, SettlerEntity h, Player g, int price) {
		homeId = home.id;
		destId = dest.id;
		hostler = h.getUUID();
		guest = g.getUUID();
		paid = price;
		paidInCopper = true;
		setTamed(true);
		fast();
		if (!isSaddled())
			equipSaddle(null);
		setPersistenceRequired();
		if (isLeashed())
			dropLeash(true, false);
		go(paddock(level()) != null ? OUT : WAIT);
	}

	public int stage() {
		return stage;
	}

	@Nullable
	public UUID hostlerId() {
		return hostler;
	}

	// ------------------------------------------------------------------ загін

	/** Загін при новому шинку: {ворота, перед воротами (стежка), за воротами, середина}; null — загону нема. */
	@Nullable
	BlockPos[] paddock(Level l) {
		if (!(l instanceof ServerLevel sl))
			return null;
		Settlement s = SettlementData.get(sl).byId(homeId);
		if (s == null)
			return null;
		int ti = s.find(BuildingType.TAVERN);
		if (ti < 0)
			return null;
		Building b = s.buildings.get(ti);
		if (!Village.newTavern(b))
			return null;
		int z0 = Village.paddockZ0(b), z1 = b.pd() - 2, g = Village.PADDOCK_GATE;
		return new BlockPos[] {b.local(g, 1, z0), b.local(g, 1, z0 - 2), b.local(g, 1, z0 + 2), b.local(b.pw() / 2, 1, (z0 + z1) / 2), b.local(g + 1, 1, z0)};
	}

	/** Точка посередині подвійних воріт (між блоками x = 8 і 9) на рівні p. */
	private static Vec3 mid(BlockPos[] pd, BlockPos p) {
		return Vec3.atBottomCenterOf(p).add(Vec3.atLowerCornerOf(pd[4].subtract(pd[0])).scale(0.5));
	}

	/** Де конюх чекає/сідає: перед воротами загону, або (старий шинок) на вулиці перед шинком. */
	@Nullable
	BlockPos mountSpot(ServerLevel l) {
		BlockPos[] p = paddock(l);
		return p != null ? p[1] : tavernFront(l, homeId);
	}

	private void gate(ServerLevel l, boolean open) {
		BlockPos[] p = paddock(l);
		if (p == null)
			return;
		for (BlockPos q : new BlockPos[] {p[0], p[4]}) {
			BlockState st = l.getBlockState(q);
			if (st.getBlock() instanceof FenceGateBlock && st.getValue(FenceGateBlock.OPEN) != open) {
				l.setBlock(q, st.setValue(FenceGateBlock.OPEN, open), 10);
				l.playSound(null, q, open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 0.8F, 1F);
			}
		}
	}

	private boolean inPaddock(ServerLevel l) {
		Settlement s = SettlementData.get(l).byId(homeId);
		int ti = s == null ? -1 : s.find(BuildingType.TAVERN);
		if (ti < 0)
			return true;
		Building b = s.buildings.get(ti);
		if (!Village.newTavern(b))
			return true;
		BlockPos a = b.local(1, 0, Village.paddockZ0(b)), c = b.local(b.pw() - 2, 4, b.pd() - 2);
		AABB box = new AABB(Math.min(a.getX(), c.getX()), a.getY() - 2, Math.min(a.getZ(), c.getZ()), Math.max(a.getX(), c.getX()) + 1, a.getY() + 6, Math.max(a.getZ(), c.getZ()) + 1);
		return box.contains(position());
	}

	// ------------------------------------------------------------------ двоє верхи

	@Override
	protected boolean canAddPassenger(Entity e) {
		return stage != HOME && getPassengers().size() < 2;
	}

	@Nullable
	@Override
	public LivingEntity getControllingPassenger() {
		return null; // веде конюх (сервер), не гравець
	}

	@Override
	protected void positionRider(Entity p, Entity.MoveFunction f) {
		if (!hasPassenger(p))
			return;
		Vec3 fw = Vec3.directionFromRotation(0, yBodyRot);
		double o = p instanceof Player ? -0.62 : 0.02;
		double y = p instanceof Player ? p.getMyRidingOffset() + 0.08 : -0.42;
		f.accept(p, getX() + fw.x * o, getY() + getPassengersRidingOffset() + y, getZ() + fw.z * o);
		if (p instanceof LivingEntity le && !(p instanceof Player)) {
			le.yBodyRot = yBodyRot;
			le.setYRot(yBodyRot);
			le.setYHeadRot(yBodyRot);
		}
	}

	@Override
	public InteractionResult mobInteract(Player p, InteractionHand hand) {
		if (level().isClientSide)
			return InteractionResult.SUCCESS;
		if (stage != WAIT && stage != RIDE || !p.getUUID().equals(guest)) {
			p.displayClientMessage(Component.literal("§7" + (hasCustomName() ? getCustomName().getString() + " — кінь конюха." : "Це кінь конюха.")), true);
			return InteractionResult.CONSUME;
		}
		if (!hostlerAboard()) {
			p.displayClientMessage(Component.literal("§7Зачекай, хай конюх сяде першим."), true);
			return InteractionResult.CONSUME;
		}
		p.startRiding(this, true);
		guestOff = 0;
		if (stage == WAIT)
			go(RIDE);
		return InteractionResult.CONSUME;
	}

	/** Вдарили коня — конюх гостя не повезе: женуть додому щодуху. */
	@Override
	public boolean hurt(net.minecraft.world.damagesource.DamageSource src, float amount) {
		if (!level().isClientSide && stage != HOME && stage != IN && src.getEntity() instanceof ServerPlayer sp)
			flee(sp);
		return super.hurt(src, amount);
	}

	/** Гість підняв руку на коня чи конюха: скинути, образитися й тікати додому. */
	void flee(ServerPlayer by) {
		if (!(level() instanceof ServerLevel l))
			return;
		SettlerEntity h = hostler(l);
		if (by.getVehicle() == this)
			by.stopRiding();
		if (h != null) {
			h.getPersistentData().putUUID("MOOffender", by.getUUID());
			h.say("Ах ти ж!.. Ноги моєї коло тебе не буде! Вйо, " + (hasCustomName() ? getCustomName().getString() : "коню") + ", додому!");
			if (h.getVehicle() != this && h.distanceToSqr(this) < 12)
				h.startRiding(this, true);
		}
		paid = 0;
		guest = null;
		if (isLeashed())
			dropLeash(true, false);
		l.playSound(null, blockPosition(), SoundEvents.HORSE_ANGRY, SoundSource.NEUTRAL, 1F, 1F);
		if (stage != BACK)
			go(BACK);
	}

	@Override
	public boolean isPersistenceRequired() {
		return true;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	// ------------------------------------------------------------------ поїздка

	@Nullable
	private SettlerEntity hostler(ServerLevel l) {
		return hostler != null && l.getEntity(hostler) instanceof SettlerEntity s ? s : null;
	}

	private boolean hostlerAboard() {
		for (Entity e : getPassengers())
			if (e instanceof SettlerEntity)
				return true;
		return false;
	}

	@Nullable
	private ServerPlayer guestAboard() {
		for (Entity e : getPassengers())
			if (e instanceof ServerPlayer sp && sp.getUUID().equals(guest))
				return sp;
		return null;
	}

	private void go(int st) {
		stage = st;
		stageAt = level().getGameTime();
		detour = 0;
		if (!(level() instanceof ServerLevel l))
			return;
		SettlementData data = SettlementData.get(l);
		Settlement home = data.byId(homeId), dest = data.byId(destId);
		if (st == RIDE && home != null && dest != null)
			setRoad(Roads.roadBetween(data, home, dest, blockPosition()));
		if (st == BACK && home != null && dest != null)
			setRoad(Roads.roadBetween(data, dest, home, blockPosition()));
		if (st == OUT || st == IN)
			gate(l, true);
	}

	private void setRoad(@Nullable int[] rd) {
		road = rd == null ? -1 : rd[0];
		roadPos = rd == null ? 0 : rd[1];
		roadDir = rd == null ? 1 : rd[2];
	}

	/** Куди конюх іде пити, приїхавши. */
	@Nullable
	BlockPos restSpot(ServerLevel l) {
		Settlement dest = SettlementData.get(l).byId(destId);
		if (dest == null)
			return null;
		int ti = dest.find(BuildingType.TAVERN);
		if (ti < 0)
			return dest.square();
		Building b = dest.buildings.get(ti);
		return Village.newTavern(b) ? b.local(2 + 7, 1, 2 + 3) : Village.inside(b, dest.culture);
	}

	/** Біля якого шинку зупинитися (перед дверима). */
	@Nullable
	private BlockPos tavernFront(ServerLevel l, int id) {
		Settlement s = SettlementData.get(l).byId(id);
		if (s == null)
			return null;
		int ti = s.find(BuildingType.TAVERN);
		if (ti < 0)
			return s.square();
		Building b = s.buildings.get(ti);
		return b.local(b.pw() - 2, 1, 1);
	}

	/** Куди повертатися: до воріт загону (або, коли загону нема, до шинку). */
	@Nullable
	private BlockPos homeGoal(ServerLevel l) {
		return mountSpot(l);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel l) || tickCount % 2 != 0)
			return;
		SettlerEntity h = hostler(l);
		long now = l.getGameTime();
		switch (stage) {
			case HOME -> {
				// удома: тримається загону; відбився — сам іде до воріт
				BlockPos[] p = paddock(l);
				if (p != null) {
					restrictTo(p[3], 4);
					if (tickCount % 100 == 0 && !inPaddock(l) && !isLeashed())
						go(IN);
				}
			}
			case OUT -> {
				// виходить із загону на стежку перед воротами
				BlockPos[] p = paddock(l);
				if (p == null) {
					go(WAIT);
					return;
				}
				clearRestriction();
				Vec3 out = mid(p, p[1]);
				if (out.distanceToSqr(getX(), out.y, getZ()) < 2.2) {
					getNavigation().stop();
					gate(l, false);
					go(WAIT);
				} else if (tickCount % 20 == 0 || getNavigation().isDone()) {
					// спершу — до воріт зсередини, тоді крізь них
					Vec3 t = inPaddock(l) ? mid(p, p[0]).add(Vec3.atLowerCornerOf(p[0].subtract(p[1])).scale(0.5)) : out;
					if (inPaddock(l) && t.distanceToSqr(getX(), t.y, getZ()) < 1.5)
						t = out;
					getNavigation().moveTo(t.x, t.y, t.z, 0.9);
				}
				if (now - stageAt > 600) {
					gate(l, false);
					go(WAIT);
				}
			}
			case WAIT -> {
				// конюх підходить і сідає; гість — за ним
				getNavigation().stop();
				if (h != null && h.getVehicle() != this && h.distanceToSqr(this) < 6.5) {
					h.startRiding(this, true);
					if (tickCount % 6 == 0)
						h.sayTo(guest, "Сідай за мною, добродію, тримайся за пояс!");
				}
				Player gp = guest == null ? null : l.getPlayerByUUID(guest);
				if (h != null && (gp == null || gp.distanceToSqr(this) > 48 * 48)) {
					h.sayTo(guest, "Та біс із тобою! Казав чекати — а сам кудись подівся. Вертаюся додому.");
					if (gp != null && gp.distanceToSqr(this) < 160 * 160)
						gp.displayClientMessage(Component.literal("§7Конюх не дочекався й поїхав додому."), false);
					endTrip(l, h);
					return;
				}
				if (h == null || now - stageAt > 3000) {
					refund(l);
					endTrip(l, h);
				}
			}
			case RIDE -> {
				ServerPlayer g = guestAboard();
				if (g == null || !hostlerAboard()) {
					getNavigation().stop();
					if (!hostlerAboard()) {
						if (h != null && h.distanceToSqr(this) < 6.5)
							h.startRiding(this, true);
						if (h == null || now - stageAt > 2400)
							go(BACK);
						return;
					}
					Player gp = guest == null ? null : l.getPlayerByUUID(guest);
					if (guestOff == 0) {
						guestOff = now;
						if (h != null)
							h.sayTo(guest, "Що, ноги розім'яти? Чекатиму, та не довше п'яти хвилин — тоді поїду без тебе.");
					}
					if (now - guestOff > 6000 || gp == null || gp.distanceToSqr(this) > 64 * 64) {
						if (h != null)
							h.sayTo(guest, "Ну, як знаєш. Я вертаюся додому — бувай!");
						guest = null;
						go(BACK);
					}
					return;
				}
				guestOff = 0;
				stageAt = now;
				if (h != null && ++storyAt >= 360) {
					storyAt = l.random.nextInt(60);
					h.sayTo(guest, STORIES[l.random.nextInt(STORIES.length)]);
				}
				BlockPos front = tavernFront(l, destId);
				if (drive(l, front)) {
					// приїхали: злазимо, прив'язуємо коня
					g.stopRiding();
					if (h != null) {
						h.stopRiding();
						h.sayTo(guest, "Ось і шинок. Приїхали, добродію! Я коня прив'яжу та й перехилю чарчину з дороги.");
					}
					tie(l);
					go(REST);
				}
			}
			case REST -> {
				getNavigation().stop();
				if (now - stageAt > 1400)
					go(BACK);
			}
			case BACK -> {
				if (h == null) {
					endTrip(l, null);
					return;
				}
				if (!hostlerAboard()) {
					if (isLeashed())
						dropLeash(true, false);
					if (h.distanceToSqr(this) < 6.5)
						h.startRiding(this, true);
					if (now - stageAt > 2400)
						homeUnseen(l, h);
					return;
				}
				// ніхто не бачить — конюх із конем уже вдома (не тягнемо їх через пів світу без глядачів)
				if (l.getNearestPlayer(this, 128) == null) {
					homeUnseen(l, h);
					return;
				}
				if (drive(l, homeGoal(l))) {
					h.stopRiding();
					endTrip(l, h);
				}
			}
			case IN -> {
				// заходить у загін крізь відчинені ворота
				BlockPos[] p = paddock(l);
				if (p == null) {
					stage = HOME;
					return;
				}
				clearRestriction();
				if (inPaddock(l) && p[3].distToCenterSqr(getX(), p[3].getY() + 0.5, getZ()) < 9) {
					gate(l, false);
					stage = HOME;
					return;
				}
				Vec3 out = mid(p, p[1]);
				Vec3 t = inPaddock(l) || out.distanceToSqr(getX(), out.y, getZ()) < 3 ? Vec3.atBottomCenterOf(p[3]) : out;
				if (tickCount % 20 == 0 || getNavigation().isDone())
					getNavigation().moveTo(t.x, t.y, t.z, 0.8);
				if (now - stageAt > 1200) {
					// не вийшло зайти — коли ніхто не бачить, кінь уже в загоні
					if (l.getNearestPlayer(this, 48) == null)
						teleportTo(p[3].getX() + 0.5, p[3].getY(), p[3].getZ() + 0.5);
					gate(l, false);
					stage = HOME;
				}
			}
			default -> {
			}
		}
	}

	/** Рух: шляхом, а біля мети — вулицями. true — приїхали. */
	private boolean drive(ServerLevel l, @Nullable BlockPos goal) {
		if (goal == null)
			return true;
		if (tickCount % 60 == 0) {
			if (lastProgress != null && lastProgress.distanceToSqr(position()) < 0.5)
				detour = 50;
			lastProgress = position();
		}
		Vec3 rt = roadTarget(l, goal);
		if (rt != null) {
			if (detour > 0) {
				detour--;
				if (detour % 10 == 9 || getNavigation().isDone())
					getNavigation().moveTo(rt.x, rt.y, rt.z, SPEED * 0.6);
				return false;
			}
			getNavigation().stop();
			getMoveControl().setWantedPosition(rt.x, rt.y, rt.z, SPEED);
			return false;
		}
		double d = goal.distToCenterSqr(getX(), goal.getY() + 0.5, getZ());
		if (d < 6)
			return true;
		if (tickCount % 20 == 0 || getNavigation().isDone())
			getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, SPEED * 0.55);
		return false;
	}

	@Nullable
	private Vec3 roadTarget(ServerLevel l, BlockPos goal) {
		if (road < 0)
			return null;
		SettlementData data = SettlementData.get(l);
		var rt = Roads.road(data, road);
		List<int[]> pts = rt == null ? null : Roads.points(data, rt);
		if (pts == null) {
			road = -1;
			return null;
		}
		while (roadPos >= 0 && roadPos < pts.size()) {
			int[] p = pts.get(roadPos);
			double dx = p[0] + 0.5 - getX(), dz = p[1] + 0.5 - getZ();
			if (dx * dx + dz * dz > 6)
				break;
			roadPos += roadDir;
		}
		if (roadPos < 0 || roadPos >= pts.size()) {
			road = -1;
			return null;
		}
		int[] p = pts.get(roadPos);
		// близько до мети — далі вулицями
		double gx = p[0] - goal.getX(), gz = p[1] - goal.getZ();
		Settlement near = data.near(new BlockPos(p[0], (int) getY(), p[1]), 4);
		if (gx * gx + gz * gz < 40 * 40 && near != null && near.id == (stage == BACK ? homeId : destId)) {
			road = -1;
			return null;
		}
		return new Vec3(p[0] + 0.5, getY(), p[1] + 0.5);
	}

	/** Прив'язати коня до найближчого тину. */
	private void tie(ServerLevel l) {
		BlockPos me = blockPosition();
		BlockPos best = null;
		double bd = 40;
		for (BlockPos q : BlockPos.betweenClosed(me.offset(-5, -1, -5), me.offset(5, 2, 5)))
			if (l.getBlockState(q).getBlock() instanceof FenceBlock) {
				double d = q.distSqr(me);
				if (d < bd) {
					bd = d;
					best = q.immutable();
				}
			}
		if (best == null)
			return;
		LeashFenceKnotEntity knot = LeashFenceKnotEntity.getOrCreateKnot(l, best);
		setLeashedTo(knot, true);
		knot.playPlacementSound();
	}

	private void refund(ServerLevel l) {
		if (paid > 0 && guest != null) {
			if (paidInCopper)
				Economy.refund(l, guest, paid);
			else if (l.getPlayerByUUID(guest) instanceof ServerPlayer sp)
				BoardQuests.give(sp, new ItemStack(net.minecraft.world.item.Items.EMERALD, paid));
		}
		paid = 0;
	}

	private void homeUnseen(ServerLevel l, SettlerEntity h) {
		h.stopRiding();
		ejectPassengers();
		if (isLeashed())
			dropLeash(true, false);
		BlockPos at = homeGoal(l);
		if (at != null && l.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 96, false) == null) {
			h.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			BlockPos[] p = paddock(l);
			if (p != null)
				teleportTo(p[3].getX() + 0.5, p[3].getY(), p[3].getZ() + 0.5);
		}
		endTrip(l, h);
	}

	/** Кінець поїздки: конюх вільний, кінь — назад у загін (або, коли загону нема, кінь іде в стайню — зникає з очей). */
	private void endTrip(ServerLevel l, @Nullable SettlerEntity h) {
		if (h != null) {
			h.getPersistentData().remove("MOTrip");
			if (h.getVehicle() == this)
				h.stopRiding();
		}
		ejectPassengers();
		if (isLeashed())
			dropLeash(true, false);
		hostler = null;
		guest = null;
		destId = -1;
		road = -1;
		paid = 0;
		l.playSound(null, blockPosition(), SoundEvents.HORSE_AMBIENT, SoundSource.NEUTRAL, 0.8F, 1F);
		if (paddock(l) != null)
			go(IN);
		else
			discard();
	}

	// ------------------------------------------------------------------ збереження

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putInt("Stage", stage);
		t.putInt("Home", homeId);
		t.putInt("Dest", destId);
		t.putInt("Paid", paid);
		t.putBoolean("PaidInCopper", paidInCopper);
		if (hostler != null)
			t.putUUID("Hostler", hostler);
		if (guest != null)
			t.putUUID("Guest", guest);
		t.putInt("Road", road);
		t.putInt("RoadPos", roadPos);
		t.putInt("RoadDir", roadDir);
		t.putLong("StageAt", stageAt);
		t.putLong("GuestOff", guestOff);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		stage = t.getInt("Stage");
		homeId = t.contains("Home") ? t.getInt("Home") : -1;
		destId = t.contains("Dest") ? t.getInt("Dest") : -1;
		paid = t.getInt("Paid");
		paidInCopper = t.getBoolean("PaidInCopper");
		hostler = t.hasUUID("Hostler") ? t.getUUID("Hostler") : null;
		guest = t.hasUUID("Guest") ? t.getUUID("Guest") : null;
		road = t.contains("Road") ? t.getInt("Road") : -1;
		roadPos = t.getInt("RoadPos");
		roadDir = t.contains("RoadDir") ? t.getInt("RoadDir") : 1;
		stageAt = t.getLong("StageAt");
		guestOff = t.getLong("GuestOff");
	}
}
