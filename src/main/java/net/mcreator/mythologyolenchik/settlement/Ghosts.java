package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Привид убитого жителя. Тіло лежить і його ховають, як завжди (Fate) — душа ж не знаходить спокою лише за певних умов:
 * людину вбили вночі чи на свято (вбивця — людина), або тіло так і не поховали за чотири дні. Тоді ночами (21:00–4:00)
 * душа виходить: напівпрозора, бліда, та сама людина — блукає між місцем смерті, могилою й рідною хатою, голосить; хто
 * не спить — лякається. Вбивцю впізнає: іде слідом, шепоче, від неї темніє в очах. Не б'ється й не вмирає — рука
 * проходить крізь неї. Вигнати: попросити попа (свічка й 3 смар.) — уночі прийде, засвітить свічку, відчитає й покропить;
 * або самому — запалити свічку біля душі й покропити свяченою водою (воду святить піп із пляшки води). Як тіло все ж
 * поховали — неупокоєна через непоховання душа спочиває сама. Ніхто з живих не з'являється на очах; душа — з'являється й
 * тане, бо вона душа.
 */
final class Ghosts {
	static final String KEY = "Ghosts", REST = "GhostRest", TAG = "Ghost", PRIEST_TAG = "GhostRite";
	static final int NIGHT_MURDER = 1, FEAST_MURDER = 2, UNBURIED = 3;
	static final int RITUAL = 136, HOLY = 137;
	static final int RITUAL_PRICE = 3, HOLY_PRICE = 1;

	private Ghosts() {
	}

	// ------------------------------------------------------------------ записи

	private static ListTag list(Settlement s) {
		return s.extra.getList(KEY, Tag.TAG_COMPOUND);
	}

	@Nullable
	private static CompoundTag record(Settlement s, UUID u) {
		for (Tag t : list(s))
			if (t instanceof CompoundTag c && c.hasUUID("U") && c.getUUID("U").equals(u))
				return c;
		return null;
	}

	private static boolean rested(Settlement s, UUID u) {
		for (Tag t : s.extra.getList(REST, Tag.TAG_STRING))
			if (t.getAsString().equals(u.toString()))
				return true;
		return false;
	}

	private static void remove(Settlement s, UUID u, SettlementData data) {
		ListTag l = list(s);
		l.removeIf(t -> t instanceof CompoundTag c && c.hasUUID("U") && c.getUUID("U").equals(u));
		s.extra.put(KEY, l);
		ListTag r = s.extra.getList(REST, Tag.TAG_STRING);
		r.add(StringTag.valueOf(u.toString()));
		while (r.size() > 40)
			r.remove(0);
		s.extra.put(REST, r);
		data.changed();
	}

	private static CompoundTag make(ServerLevel l, Settlement s, UUID u, String name, Culture c, Profession p, boolean female, boolean child, boolean old, int variant,
			int home, BlockPos at, int why, @Nullable Entity killer) {
		CompoundTag g = new CompoundTag();
		g.putUUID("U", u);
		g.putString("N", name);
		g.putInt("Cu", c.ordinal());
		g.putInt("P", p.ordinal());
		g.putBoolean("F", female);
		g.putBoolean("C", child);
		g.putBoolean("O", old);
		g.putInt("V", variant);
		g.putInt("H", home);
		g.putLong("Pos", at.asLong());
		g.putInt("Why", why);
		g.putLong("At", l.getGameTime());
		if (killer instanceof Player pk) {
			g.putUUID("K", pk.getUUID());
			g.putString("KN", pk.getName().getString());
		}
		ListTag li = list(s);
		li.add(g);
		s.extra.put(KEY, li);
		SettlementData.get(l).changed();
		return g;
	}

	/** Житель загинув (тіло лишається, похорон — як завжди). Чи стане душа неупокоєною? */
	static void died(ServerLevel l, SettlerEntity e, DamageSource src) {
		Settlement s = SettlementData.get(l).byId(e.settlementId());
		Entity killer = src.getEntity();
		if (s == null || killer == null || killer == e || !(killer instanceof Player || killer instanceof SettlerEntity) || record(s, e.getUUID()) != null)
			return;
		int why = Mystery.night(l) ? NIGHT_MURDER : Festivals.today(l, s.culture) != null ? FEAST_MURDER : 0;
		if (why == 0)
			return;
		make(l, s, e.getUUID(), e.personName(), e.culture(), e.profession(), e.female(), e.child(), e.elder(), e.variant(), e.homeIndex(), e.blockPosition(), why, killer);
	}

	// ------------------------------------------------------------------ селище (раз на секунду, поки гравець поруч)

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		long now = l.getGameTime(), day = Village.day(l);
		// не поховали за чотири дні — душа не спочине
		if (now / 20 % 10 == 3)
			for (Resident r : s.residents)
				if (r.dead && !r.buried && r.diedDay >= 0 && day - r.diedDay > 4 && day - r.diedDay < 40 && record(s, r.uuid) == null && !rested(s, r.uuid)) {
					BlockPos at = l.getEntity(r.uuid) instanceof SettlerEntity body ? body.blockPosition() : s.square();
					int v = l.getEntity(r.uuid) instanceof SettlerEntity body ? body.variant() : Math.floorMod(r.uuid.hashCode(), SettlerEntity.FACE_VARIANTS);
					make(l, s, r.uuid, r.name, s.culture, r.profession, r.female, r.child, r.elder, v, r.home, at, UNBURIED, null);
				}
		ListTag li = list(s);
		if (li.isEmpty())
			return;
		boolean night = Mystery.night(l);
		for (Tag t : li.copy()) {
			if (!(t instanceof CompoundTag g))
				continue;
			UUID u = g.getUUID("U");
			Resident r = s.resident(u);
			SettlerEntity ghost = g.hasUUID("G") && l.getEntity(g.getUUID("G")) instanceof SettlerEntity ge && ge.isAlive() ? ge : null;
			// поховали все-таки — спочив
			if (g.getInt("Why") == UNBURIED && r != null && r.buried) {
				if (ghost != null)
					fade(ghost);
				remove(s, u, data);
				Growth.announce(l, s, "§7" + g.getString("N") + " нарешті лежить у землі по-людськи. Душа спочила.");
				continue;
			}
			boolean active = (night || g.getBoolean("Force")) && now - g.getLong("At") > 2400 && now >= g.getLong("Away");
			if (!active) {
				if (ghost != null)
					fade(ghost);
				continue;
			}
			if (ghost == null || ghost.getPersistentData().getCompound(TAG).getBoolean("Fade")) {
				ghost = appear(l, s, g);
				if (ghost == null)
					continue;
				if (!g.getBoolean("Seen")) {
					g.putBoolean("Seen", true);
					Growth.announce(l, s, "§8У селищі " + s.name + " ночами ходить душа покійн" + (g.getBoolean("F") ? "ої " : "ого ") + g.getString("N") + ". Люди бояться виходити з хат.");
				}
				data.changed();
			}
			if (g.hasUUID("Rite") && now / 20 % 3 == 0)
				callPriest(l, s, g, ghost);
		}
	}

	/** Біля місця, куди душу тягне (не з-під землі й не з неба): поява з легким маревом. */
	@Nullable
	private static SettlerEntity appear(ServerLevel l, Settlement s, CompoundTag g) {
		List<BlockPos> a = anchors(l, s, g);
		BlockPos p = a.get(l.random.nextInt(a.size()));
		if (!l.isPositionEntityTicking(p) || l.getNearestPlayer(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 72, false) == null)
			return null;
		SettlerEntity e = SettlementContent.settler.create(l);
		if (e == null)
			return null;
		Culture c = Culture.values()[Math.floorMod(g.getInt("Cu"), Culture.values().length)];
		Profession pr = Profession.values()[Math.floorMod(g.getInt("P"), Profession.values().length)];
		e.setupGhost(s, c, pr, g.getBoolean("F"), g.getBoolean("C"), g.getBoolean("O"), g.getInt("V"), g.getString("N"));
		CompoundTag j = new CompoundTag();
		j.putInt("S", s.id);
		j.putUUID("U", g.getUUID("U"));
		e.getPersistentData().put(TAG, j);
		e.moveTo(p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, l.random.nextFloat() * 360, 0);
		if (!l.addFreshEntity(e))
			return null;
		g.putUUID("G", e.getUUID());
		l.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 8, 0.3, 0.6, 0.3, 0.01);
		l.playSound(null, p, SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 1.2F, 0.6F);
		return e;
	}

	/** Куди душу тягне: де вбили, могила (як поховали), рідна хата. */
	private static List<BlockPos> anchors(ServerLevel l, Settlement s, CompoundTag g) {
		List<BlockPos> a = new ArrayList<>();
		a.add(BlockPos.of(g.getLong("Pos")));
		Resident r = s.resident(g.getUUID("U"));
		if (r != null && r.buried && r.grave != null)
			a.add(r.grave);
		Building b = s.building(g.getInt("H"));
		if (b != null)
			a.add(Village.inside(b, s.culture));
		return a;
	}

	private static void fade(SettlerEntity ghost) {
		ghost.getPersistentData().getCompound(TAG).putBoolean("Fade", true);
	}

	// ------------------------------------------------------------------ душа

	static boolean isGhost(SettlerEntity e) {
		return e.getPersistentData().contains(TAG, Tag.TAG_COMPOUND);
	}

	@Nullable
	private static CompoundTag recordOf(ServerLevel l, SettlerEntity e) {
		CompoundTag j = e.getPersistentData().getCompound(TAG);
		Settlement s = SettlementData.get(l).byId(j.getInt("S"));
		return s == null || !j.hasUUID("U") ? null : record(s, j.getUUID("U"));
	}

	/** Кожен тік душі (замість звичайного життя жителя). */
	static void tickGhost(SettlerEntity e) {
		if (!(e.level() instanceof ServerLevel l))
			return;
		e.keepGhost();
		CompoundTag j = e.getPersistentData().getCompound(TAG);
		if (j.getBoolean("Fade") || e.tickCount > 20 && e.tickCount % 20 == 0 && recordOf(l, e) == null) {
			// тане й підіймається
			j.putBoolean("Fade", true);
			int f = j.getInt("FadeT") + 1;
			j.putInt("FadeT", f);
			e.setPos(e.getX(), e.getY() + 0.035, e.getZ());
			if (f % 4 == 0)
				l.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 1, 0.25, 0.5, 0.25, 0.01);
			if (f > 50)
				e.discard();
			return;
		}
		Settlement s = SettlementData.get(l).byId(j.getInt("S"));
		CompoundTag g = s == null ? null : record(s, j.getUUID("U"));
		if (g == null || l.getNearestPlayer(e, 96) == null) {
			e.discard();
			return;
		}
		if (j.getBoolean("Calm")) {
			// поруч піп відчитує — стоїть тихо, голову схилила
			e.travelActivity(SettlerEntity.MOURN);
			bob(e, e.position());
			return;
		}
		// вбивця поруч — іде за ним
		Player killer = g.hasUUID("K") ? l.getPlayerByUUID(g.getUUID("K")) : null;
		if (killer != null && (killer.isSpectator() || killer.distanceToSqr(e) > 22 * 22))
			killer = null;
		Vec3 target;
		if (killer != null) {
			Vec3 to = killer.position().subtract(e.position());
			double d = to.horizontalDistance();
			target = d > 2.6 ? killer.position().subtract(to.normalize().scale(2.4)) : e.position();
			e.getLookControl().setLookAt(killer);
			lookAt(e, killer.getX(), killer.getZ());
			if (e.tickCount % 120 == 0 && l.random.nextInt(2) == 0)
				e.say(new String[] {"Це ти... Я тебе впізнав" + (g.getBoolean("F") ? "ла" : "") + "...", "Нащо ти мене?.. Що я тобі зробив" + (g.getBoolean("F") ? "ла" : "") + "?",
						"Не буде тобі спокою, " + killer.getName().getString() + "...", "Холодно мені... а тобі тепло?.."}[l.random.nextInt(4)]);
			if (e.tickCount % 200 == 0 && d < 10) {
				killer.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
				l.playSound(null, killer.blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.25F, 0.5F);
			}
			e.travelActivity(SettlerEntity.IDLE);
		} else {
			// блукає між місцями: де вбили, могила, хата
			if (!j.contains("Tx"))
				newTarget(l, s, g, e, j);
			if (e.distanceToSqr(j.getDouble("Tx"), e.getY(), j.getDouble("Tz")) < 1.2) {
				int w = j.getInt("Wait") + 1;
				j.putInt("Wait", w);
				if (w > 500 + l.random.nextInt(200))
					newTarget(l, s, g, e, j);
				e.travelActivity(SettlerEntity.MOURN);
			} else
				e.travelActivity(SettlerEntity.IDLE);
			target = new Vec3(j.getDouble("Tx"), j.getDouble("Ty"), j.getDouble("Tz"));
			if (e.tickCount % 160 == 0 && l.random.nextInt(3) == 0)
				e.say(lament(g, l));
		}
		Vec3 to = target.subtract(e.position());
		double hd = to.horizontalDistance();
		double sp = killer != null ? 0.11 : 0.045;
		Vec3 step = hd > sp ? new Vec3(to.x / hd * sp, 0, to.z / hd * sp) : new Vec3(to.x, 0, to.z);
		if (hd > 0.2 && killer == null)
			lookAt(e, target.x, target.z);
		bob(e, e.position().add(step.x, 0, step.z), target.y);
		// хто не спить поруч — лякається й тікає до хати
		if (e.tickCount % 40 == 0)
			for (SettlerEntity v : l.getEntitiesOfClass(SettlerEntity.class, e.getBoundingBox().inflate(10, 4, 10),
					v -> v != e && !isGhost(v) && !v.corpse() && !v.isSleeping() && !v.getPersistentData().contains(PRIEST_TAG)))
				v.scare(240);
		if (e.tickCount % 12 == 0)
			l.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 0.3, e.getZ(), 1, 0.2, 0.3, 0.2, 0.005);
		if (e.tickCount % 180 == 0)
			l.playSound(null, e.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 1F, 0.5F + l.random.nextFloat() * 0.2F);
	}

	private static void lookAt(SettlerEntity e, double x, double z) {
		float yaw = (float) (Math.atan2(z - e.getZ(), x - e.getX()) * 180 / Math.PI) - 90;
		e.setYRot(yaw);
		e.setYBodyRot(yaw);
		e.setYHeadRot(yaw);
	}

	private static void bob(SettlerEntity e, Vec3 at) {
		bob(e, at, e.getPersistentData().getCompound(TAG).getDouble("Ty"));
	}

	/** Пливе над землею, ледь гойдаючись (крізь стіни — душі стіни не перепона). */
	private static void bob(SettlerEntity e, Vec3 at, double groundY) {
		double base = groundY + 0.15 + Math.sin(e.tickCount * 0.06) * 0.08;
		double y = e.getY() + Math.max(-0.06, Math.min(0.06, base - e.getY()));
		e.setDeltaMovement(Vec3.ZERO);
		e.setPos(at.x, y, at.z);
	}

	private static void newTarget(ServerLevel l, Settlement s, CompoundTag g, SettlerEntity e, CompoundTag j) {
		List<BlockPos> a = anchors(l, s, g);
		BlockPos p = a.get(l.random.nextInt(a.size()));
		j.putDouble("Tx", p.getX() + 0.5 + (l.random.nextDouble() - 0.5) * 3);
		j.putDouble("Ty", p.getY());
		j.putDouble("Tz", p.getZ() + 0.5 + (l.random.nextDouble() - 0.5) * 3);
		j.putInt("Wait", 0);
	}

	private static String lament(CompoundTag g, ServerLevel l) {
		boolean f = g.getBoolean("F");
		String[] common = {"Холодно... темно...", "Ой, де ж моя хата... де ж мої люди...", f ? "Діточки мої... хто ж вас нагодує..." : "Хто ж тепер за господу подбає...",
				"За що?.. За що?.."};
		String why = switch (g.getInt("Why")) {
			case NIGHT_MURDER -> "Уночі... з-за спини... і нема мені спокою...";
			case FEAST_MURDER -> "Було ж свято... всі співали... а мене не стало...";
			default -> "Не поховали по-людськи... не відспівали... не можу піти...";
		};
		return l.random.nextInt(3) == 0 ? why : common[l.random.nextInt(common.length)];
	}

	/** Гравець торкнувся душі: свячена вода (і свічка поруч) — відпускає; інакше — порада. */
	static InteractionResult interact(SettlerEntity e, Player p) {
		if (!(p instanceof ServerPlayer sp) || !(e.level() instanceof ServerLevel l))
			return InteractionResult.SUCCESS;
		CompoundTag g = recordOf(l, e);
		if (g == null)
			return InteractionResult.CONSUME;
		ItemStack held = sp.getMainHandItem();
		if (held.is(SettlementContent.holyWater)) {
			if (!sp.getAbilities().instabuild)
				held.shrink(1);
			l.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 1.2, e.getZ(), 30, 0.4, 0.5, 0.4, 0.1);
			l.playSound(null, e.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.8F, 1.2F);
			if (litCandle(l, e.blockPosition(), 4)) {
				rest(l, e, g, sp);
			} else {
				e.say("Пече... та темно мені, не бачу дороги... світла б...");
				sp.displayClientMessage(Component.literal("§7Душа здригнулась і розтанула — та вернеться. Без запаленої свічки поруч вона не знайде дороги."), true);
				g.putLong("Away", l.getGameTime() + 1200);
				SettlementData.get(l).changed();
				fade(e);
			}
			return InteractionResult.CONSUME;
		}
		net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, e, false);
		sp.displayClientMessage(Component.literal("§7Рука проходить крізь холодне марево. Це душа покійн" + (g.getBoolean("F") ? "ої " : "ого ") + g.getString("N")
				+ " — не знаходить спокою. Кажуть, допоможе піп, або засвічена поруч свічка й свячена вода."), false);
		return InteractionResult.CONSUME;
	}

	private static boolean litCandle(ServerLevel l, BlockPos c, int r) {
		for (BlockPos q : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 2, r))) {
			BlockState st = l.getBlockState(q);
			if (st.getBlock() instanceof AbstractCandleBlock && st.hasProperty(BlockStateProperties.LIT) && st.getValue(BlockStateProperties.LIT))
				return true;
		}
		return false;
	}

	/** Душа спочила: подяка, світло вгору, запис зникає назавжди. */
	private static void rest(ServerLevel l, SettlerEntity e, CompoundTag g, @Nullable ServerPlayer helper) {
		CompoundTag j = e.getPersistentData().getCompound(TAG);
		Settlement s = SettlementData.get(l).byId(j.getInt("S"));
		e.say(g.hasUUID("K") && helper != null && helper.getUUID().equals(g.getUUID("K")) ? "Прощаю тобі... Тепер піду." : "Дякую тобі, добра душе... Тепер спочину.");
		l.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1, e.getZ(), 24, 0.3, 0.8, 0.3, 0.04);
		l.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 16, 0.3, 0.6, 0.3, 0.03);
		l.playSound(null, e.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 1F, 1.4F);
		fade(e);
		if (s == null)
			return;
		SettlementData data = SettlementData.get(l);
		remove(s, g.getUUID("U"), data);
		Growth.announce(l, s, "§fДуша " + g.getString("N") + " спочила з миром. У селищі " + s.name + " знову тихі ночі.");
		if (helper != null) {
			if (net.mcreator.mythologyolenchik.quest.Adventurer.count(helper, "ghost/") < 3)
				net.mcreator.mythologyolenchik.quest.Adventurer.award(helper, "ghost/" + g.getUUID("U"), 110);
			s.addRep(helper.getUUID(), 8);
			helper.displayClientMessage(Component.literal("§6Ти допоміг душі спочити. " + s.Kind() + " " + s.name + " вдячне. (+8 до шани)"), false);
		}
	}

	// ------------------------------------------------------------------ піп

	static boolean busy(SettlerEntity e) {
		return e.getPersistentData().contains(PRIEST_TAG, Tag.TAG_COMPOUND);
	}

	@Nullable
	private static SettlerEntity priest(ServerLevel l, Settlement s) {
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new AABB(s.center).inflate(s.radius + 32, 40, s.radius + 32),
				e -> e.settlementId() == s.id && !e.isWanderer() && e.profession() == Profession.PRIEST && e.isAlive() && !e.corpse() && !e.ill()))
			return e;
		return null;
	}

	private static void callPriest(ServerLevel l, Settlement s, CompoundTag g, SettlerEntity ghost) {
		SettlerEntity p = priest(l, s);
		if (p == null || busy(p))
			return;
		CompoundTag j = new CompoundTag();
		j.putInt("S", s.id);
		j.putUUID("U", g.getUUID("U"));
		p.getPersistentData().put(PRIEST_TAG, j);
		p.leaveSpot();
		p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CANDLE));
		p.say("Іду, іду... Господи, помилуй.");
	}

	private static void release(SettlerEntity p) {
		p.getPersistentData().remove(PRIEST_TAG);
		p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		p.travelActivity(SettlerEntity.IDLE);
		p.replanTravel();
	}

	/** Піп іде до душі, ставить свічку, читає молитву й кропить. */
	static void tickNpc(SettlerEntity p) {
		if (!busy(p) || p.tickCount % 10 != 0 || !(p.level() instanceof ServerLevel l))
			return;
		CompoundTag j = p.getPersistentData().getCompound(PRIEST_TAG);
		Settlement s = SettlementData.get(l).byId(j.getInt("S"));
		CompoundTag g = s == null ? null : record(s, j.getUUID("U"));
		SettlerEntity ghost = g != null && g.hasUUID("G") && l.getEntity(g.getUUID("G")) instanceof SettlerEntity ge && ge.isAlive()
				&& !ge.getPersistentData().getCompound(TAG).getBoolean("Fade") ? ge : null;
		if (ghost == null) {
			release(p);
			return;
		}
		double d = p.distanceToSqr(ghost.getX(), p.getY(), ghost.getZ());
		if (!j.getBoolean("There")) {
			if (d > 3.2 * 3.2) {
				var nav = p.getNavigation();
				if (nav.isDone() || p.tickCount % 40 == 0)
					nav.moveTo(ghost.getX(), ghost.getY(), ghost.getZ(), 0.6);
				p.travelActivity(SettlerEntity.IDLE);
				return;
			}
			j.putBoolean("There", true);
			p.getNavigation().stop();
			ghost.getPersistentData().getCompound(TAG).putBoolean("Calm", true);
			// свічка на землі біля душі — так і лишиться горіти
			BlockPos c = p.blockPosition().relative(p.getDirection());
			for (BlockPos q : new BlockPos[] {c, p.blockPosition().relative(p.getDirection().getClockWise()), p.blockPosition().relative(p.getDirection().getCounterClockWise())})
				if (l.getBlockState(q).isAir() && l.getBlockState(q.below()).isFaceSturdy(l, q.below(), net.minecraft.core.Direction.UP)) {
					l.setBlockAndUpdate(q, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
					l.playSound(null, q, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6F, 1F);
					break;
				}
			p.say("Упокой, Господи, душу раба Твого" + (g.getBoolean("F") ? ", рабу Твою " : " ") + g.getString("N") + "...");
		}
		p.getLookControl().setLookAt(ghost.getX(), ghost.getEyeY(), ghost.getZ());
		p.travelActivity(SettlerEntity.PRAY);
		int t = j.getInt("T") + 10;
		j.putInt("T", t);
		if (t % 100 == 0 && t < 300)
			p.say(new String[] {"Прости їй гріхи вольнії й невольнії...", "Іди з миром, душе, не тримайся землі...", "Вічная пам'ять..."}[t / 100 % 3]);
		if (t == 300) {
			p.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			l.sendParticles(ParticleTypes.SPLASH, ghost.getX(), ghost.getY() + 1.2, ghost.getZ(), 30, 0.4, 0.5, 0.4, 0.1);
		}
		if (t >= 340) {
			ServerPlayer helper = g.hasUUID("Rite") ? l.getServer().getPlayerList().getPlayer(g.getUUID("Rite")) : null;
			rest(l, ghost, g, helper);
			release(p);
		}
	}

	static void options(ServerPlayer sp, SettlerEntity e, Settlement s, ListTag opts) {
		if (e.profession() != Profession.PRIEST || e.isWanderer())
			return;
		for (Tag t : list(s))
			if (t instanceof CompoundTag g && !g.hasUUID("Rite")) {
				Services.opt(opts, "Відчитати душу " + g.getString("N") + " — свічка й " + Services.price(RITUAL_PRICE), RITUAL);
				break;
			}
		Services.opt(opts, "Освятити воду — пляшка води й " + Services.price(HOLY_PRICE), HOLY);
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(e.settlementId());
		if (s == null || e.profession() != Profession.PRIEST)
			return;
		if (a == HOLY) {
			int slot = -1;
			for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
				ItemStack st = sp.getInventory().getItem(i);
				if (st.is(Items.POTION) && PotionUtils.getPotion(st) == Potions.WATER) {
					slot = i;
					break;
				}
			}
			if (slot < 0) {
				Dialogue.open(sp, e, "Принеси пляшку чистої води — тоді й посвячу.");
				return;
			}
			if (!Services.pay(sp, HOLY_PRICE)) {
				Dialogue.open(sp, e, "Потрібна плата за освячення, дитино.");
				return;
			}
			sp.getInventory().getItem(slot).shrink(1);
			if (!sp.getInventory().add(new ItemStack(SettlementContent.holyWater)))
				sp.drop(new ItemStack(SettlementContent.holyWater), false);
			e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			Dialogue.open(sp, e, "Во ім'я Отця, і Сина, і Святого Духа... Тримай. Від усякої нечисті й від неспокійної душі.");
			return;
		}
		if (a != RITUAL)
			return;
		CompoundTag g = null;
		for (Tag t : list(s))
			if (t instanceof CompoundTag c && !c.hasUUID("Rite")) {
				g = c;
				break;
			}
		if (g == null) {
			Dialogue.open(sp, e, "Слава Богу, нема в нас нині неспокійних душ.");
			return;
		}
		int slot = -1;
		for (int i = 0; i < sp.getInventory().getContainerSize(); i++)
			if (sp.getInventory().getItem(i).is(ItemTags.CANDLES)) {
				slot = i;
				break;
			}
		if (slot < 0) {
			Dialogue.open(sp, e, "Без свічки душа дороги не знайде. Принеси свічку — і " + Services.price(RITUAL_PRICE) + " на церкву.");
			return;
		}
		if (!Services.pay(sp, RITUAL_PRICE)) {
			Dialogue.open(sp, e, "Свічку маєш, а на церкву — " + Services.price(RITUAL_PRICE) + " треба.");
			return;
		}
		sp.getInventory().getItem(slot).shrink(1);
		g.putUUID("Rite", sp.getUUID());
		data.changed();
		Dialogue.open(sp, e, "Відчитаю, як душа вийде — уночі. Хочеш — будь поруч, помолишся зі мною.");
	}

	// ------------------------------------------------------------------ розмови й перевірка

	@Nullable
	static String gossip(Settlement s, net.minecraft.util.RandomSource r) {
		ListTag li = list(s);
		if (li.isEmpty() || !(li.get(r.nextInt(li.size())) instanceof CompoundTag g) || !g.getBoolean("Seen"))
			return null;
		String n = g.getString("N");
		return switch (r.nextInt(3)) {
			case 0 -> "Ночами ходить покійн" + (g.getBoolean("F") ? "а " : "ий ") + n + "... Сама бачила біля хати. Моторошно. Батюшку б покликати.";
			case 1 -> g.getInt("Why") == UNBURIED ? "Не поховали " + n + " по-людськи — от душа й блукає." : "Кажуть, хто " + n + " занапастив, тому душа й спокою не дасть.";
			default -> "Свічку засвіти та свяченою водою покропи — так стара баба казала. Або піп відчитає.";
		};
	}

	static String debug(ServerPlayer sp, boolean now) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(sp.blockPosition(), 64);
		if (s == null)
			return "§7Стань у селищі чи біля нього.";
		if (now) {
			Resident dead = null;
			for (Resident r : s.residents)
				if (r.dead && record(s, r.uuid) == null && (dead == null || r.diedDay > dead.diedDay))
					dead = r;
			CompoundTag g;
			if (dead != null)
				g = make(l, s, dead.uuid, dead.name, s.culture, dead.profession, dead.female, dead.child, dead.elder, Math.floorMod(dead.uuid.hashCode(), SettlerEntity.FACE_VARIANTS),
						dead.home, sp.blockPosition(), NIGHT_MURDER, null);
			else
				g = make(l, s, UUID.randomUUID(), "Покійний " + PeopleNames.first(s.culture, false, l.random), s.culture, Profession.FARMER, false, false, false,
						l.random.nextInt(SettlerEntity.FACE_VARIANTS), -1, sp.blockPosition(), NIGHT_MURDER, null);
			g.putBoolean("Force", true);
			g.putLong("At", l.getGameTime() - 2400);
			data.changed();
			return "§aДуша " + g.getString("N") + " вийде тут за секунду-дві (і вдень теж — для перевірки).";
		}
		ListTag li = list(s);
		if (li.isEmpty())
			return "§6" + s.Kind() + " " + s.name + ": неспокійних душ нема. §7/olenchik pryvyd zaraz — випустити для перевірки.";
		StringBuilder b = new StringBuilder("§6" + s.Kind() + " " + s.name + ", неспокійні душі:");
		for (Tag t : li)
			if (t instanceof CompoundTag g)
				b.append("\n§7- ").append(g.getString("N")).append(switch (g.getInt("Why")) {
					case NIGHT_MURDER -> " (убито вночі";
					case FEAST_MURDER -> " (убито на свято";
					default -> " (не поховали";
				}).append(g.hasUUID("K") ? ", вбивця " + g.getString("KN") : "").append(g.hasUUID("Rite") ? ", піп обіцяв відчитати" : "").append(")");
		return b.toString();
	}
}
