package net.mcreator.mythologyolenchik.hut;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.living.LivingEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.InteractionResult;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.MillGuestEntity;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.forest.ForestStory.Opt;
import net.mcreator.mythologyolenchik.forest.ForestStory;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

import static net.mcreator.mythologyolenchik.hut.HutLife.*;

/**
 * Казки хатинки — менші пригоди поверх HutLife: ворон на стрісі, хвора нога, злодійкувата хата, знахідки з прогулянок,
 * замкнений нишпорка, частування (і піч з лопатою), завдання від бабусі, кума в гостях і сварка з сусідкою,
 * нічна суперниця, бабуся, що пішла з дому, і полонений. Стан — у be.life; кожна хата має свій набір (ключ "Evs2").
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HutTales {
	private HutTales() {
	}

	static final int RUNAWAY = 2, CAPTIVE = 4, LAME = 8, RIVAL = 16, QUARREL = 32, THIEF = 64, FIND = 128, FEED = 1024, OVEN = 2048, TRIAL = 4096, LOCK = 8192,
			RAVEN = 32768;
	static final String TALE = "HutTale";

	static int evs(ServerLevel sl, HutHeartBlockEntity be) {
		CompoundTag L = be.life;
		if (!L.contains("Evs2")) {
			int bits = 0;
			if (be.kind() != HutKind.BOSS) {
				RandomSource r = RandomSource.create(be.getBlockPos().asLong() * 0x9E3779B97F4A7C15L ^ sl.getSeed());
				for (int b : new int[] {RUNAWAY, CAPTIVE, LAME, RIVAL, QUARREL, THIEF, FIND, FEED, OVEN, TRIAL, LOCK, RAVEN})
					if (r.nextFloat() < (b == RAVEN || b == TRIAL || b == FEED ? 0.7F : 0.55F))
						bits |= b;
			}
			L.putInt("Evs2", bits);
			be.setChanged();
		}
		if (!L.contains("Evs3")) { // пригоди поза домом (HutOutings) — додані пізніше, тож окремим ключем
			int bits = 0;
			if (be.kind() != HutKind.BOSS) {
				RandomSource r = RandomSource.create(be.getBlockPos().asLong() * 0x2545F4914F6CDD1DL ^ sl.getSeed() ^ 0x5EED3L);
				for (int b : HutOutings.BITS)
					if (r.nextFloat() < (b == HutOutings.SNAKES ? 0.6F : 0.5F))
						bits |= b;
			}
			L.putInt("Evs3", bits);
			be.setChanged();
		}
		return L.getInt("Evs2") | L.getInt("Evs3");
	}

	static boolean has(ServerLevel sl, HutHeartBlockEntity be, int bit) {
		return (evs(sl, be) & bit) != 0;
	}

	static String name(HutWitchEntity w) {
		return w.getName().getString();
	}

	static BlockPos ground(ServerLevel sl, double x, double z) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		return new BlockPos(ix, sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ix, iz), iz);
	}

	/** Місце на ґанку: за перші двері назовні. */
	static Vec3 porch(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		Vec3 base = s.doors.isEmpty() ? center(be) : Vec3.atCenterOf(s.doors.get(0));
		Vec3 out = base.add(Vec3.atLowerCornerOf(facing(be).getNormal()).scale(s.doors.isEmpty() ? 5 : 2.5));
		return Vec3.atBottomCenterOf(ground(sl, out.x, out.z));
	}

	@Nullable
	static ServerPlayer insider(ServerLevel sl, HutHeartBlockEntity be) {
		List<ServerPlayer> in = playersInside(sl, be);
		return in.isEmpty() ? null : in.get(sl.random.nextInt(in.size()));
	}

	@Nullable
	static HutHeartBlockEntity heartAt(ServerLevel sl, long pos) {
		BlockPos p = BlockPos.of(pos);
		return sl.isLoaded(p) && sl.getBlockEntity(p) instanceof HutHeartBlockEntity be ? be : null;
	}

	// ================================================================== тік хати (раз на секунду, коли гість поруч)
	/** true — хата переїхала (тут такого не буває, але лишаємо на майбутнє). */
	public static boolean tick(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		if (be.kind() == HutKind.BOSS)
			return false;
		CompoundTag L = be.life;
		evs(sl, be);
		raven(sl, be, s, w);
		lame(sl, be, s, w);
		thief(sl, be, s);
		find(sl, be, s);
		lockTick(sl, be, s, w);
		runawayHut(sl, be, s);
		if (HutOutings.tick(sl, be, s, w))
			return true;
		if (L.contains("Go") || L.contains("Gone"))
			return false;
		if (!L.contains("Run") && sl.getGameTime() >= L.getLong("EvCd"))
			maybeStart(sl, be, s, w);
		return false;
	}

	static void maybeStart(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		if (w == null || w.isWitchForm() || L.contains("Runaway") || L.contains("Lock"))
			return;
		long t = sl.getDayTime() % 24000;
		RandomSource r = sl.random;
		int pr = profile(be), ch = character(be);
		ServerPlayer in = insider(sl, be);
		Vec3 c = center(be);
		Player near = sl.getNearestPlayer(c.x, c.y, c.z, 28, e -> !e.isSpectator());
		if (in != null && has(sl, be, FEED) && t > 1000 && t < 13000 && rec(mem(be, in.getUUID())) >= PEACEFUL && r.nextInt(150) == 0) {
			CompoundTag m = mem(be, in.getUUID());
			if (m.getLong("fdD") != day(sl)) {
				m.putLong("fdD", day(sl));
				L.putLong("EvCd", sl.getGameTime() + 6000);
				feed(in, w, be);
				return;
			}
		}
		if (in != null && has(sl, be, OVEN) && t > 12000 && t < 18000 && !s.stoves.isEmpty() && (pr == DANGEROUS || pr == CUNNING || ch == SLY)
				&& (mem(be, in.getUUID()).getInt("f") & F_YAGA) == 0 && rec(mem(be, in.getUUID())) < FRIEND && r.nextInt(120) == 0) {
			L.putLong("EvCd", sl.getGameTime() + 6000);
			oven(in, w, be);
			return;
		}
		if (in != null && has(sl, be, RIVAL) && sl.isNight() && t < 21000 && r.nextInt(200) == 0) {
			start(sl, be, "rival", in, "");
			return;
		}
		if (near != null && has(sl, be, RUNAWAY) && !sl.isNight() && t > 2000 && t < 9000 && r.nextInt(ch == CAPRICIOUS || ch == BRAWLER || pr == GRUMPY ? 300 : 700) == 0) {
			start(sl, be, "runaway", near instanceof ServerPlayer sp ? sp : null, "");
			return;
		}
		if (near != null && t > 2000 && t < 10500 && r.nextInt(300) == 0) {
			HutHeartBlockEntity other = neighbour(sl, be);
			if (other != null && has(sl, be, QUARREL)) {
				start(sl, be, "quarrel", near instanceof ServerPlayer sp ? sp : null, "");
				L.getCompound("Run").putLong("other", other.getBlockPos().asLong());
			} else if (has(sl, be, QUARREL | RIVAL))
				start(sl, be, "tea", near instanceof ServerPlayer sp ? sp : null, "");
		}
	}

	@Nullable
	static HutHeartBlockEntity neighbour(ServerLevel sl, HutHeartBlockEntity be) {
		for (HutHeartBlockEntity o : HutHeartBlockEntity.LOADED)
			if (o != be && !o.isRemoved() && o.getLevel() == sl && o.kind() != HutKind.BOSS && o.getBlockPos().distSqr(be.getBlockPos()) < 96 * 96
					&& o.getBlockPos().distSqr(be.getBlockPos()) > 12 * 12)
				return o;
		return null;
	}

	// ================================================================== пригоди з Run (крок раз на 5 тіків)
	public static int max(String id) {
		return switch (id) {
			case "tea" -> 2600;
			case "quarrel" -> 700;
			case "rival" -> 2600;
			case "runaway" -> 400;
			default -> 0;
		};
	}

	/** 0 — триває, 1 — скінчилась. */
	public static int step(ServerLevel sl, HutHeartBlockEntity be, CompoundTag ev, int t, Spots s, @Nullable HutWitchEntity w) {
		return switch (ev.getString("id")) {
			case "tea" -> tea(sl, be, ev, t, s, w);
			case "quarrel" -> quarrel(sl, be, ev, t, s, w);
			case "rival" -> rival(sl, be, ev, t, s, w);
			case "runaway" -> runaway(sl, be, ev, t, s, w);
			default -> 1;
		};
	}

	// ================================================================== ворон
	static void raven(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		if (!has(sl, be, RAVEN))
			return;
		CompoundTag L = be.life;
		MillGuestEntity bird = L.hasUUID("Raven") && sl.getEntity(L.getUUID("Raven")) instanceof MillGuestEntity g && g.isAlive() ? g : null;
		long t = sl.getDayTime() % 24000, now = sl.getGameTime();
		boolean day = t > 500 && t < 12500 && !sl.isThundering();
		if (bird == null) {
			if (!day || sl.random.nextInt(20) != 0)
				return;
			Vec3 perch = perch(sl, be, s);
			double a = sl.random.nextDouble() * Math.PI * 2;
			Vec3 from = perch.add(Math.cos(a) * 24, 12, Math.sin(a) * 24);
			bird = MillGuestEntity.tale(sl, MillGuestEntity.CROW, from, "raven");
			if (bird == null)
				return;
			bird.getPersistentData().putLong("Heart", be.getBlockPos().asLong());
			bird.taleSpeed(0.35F);
			bird.taleRoute(List.of(perch.add(Math.cos(a) * 6, 4, Math.sin(a) * 6), perch), MillGuestEntity.IDLE, center(be), true);
			L.putUUID("Raven", bird.getUUID());
			be.setChanged();
			return;
		}
		CompoundTag d = bird.getPersistentData();
		if (!day) {
			leave(bird, sl, 30, 14);
			return;
		}
		if (d.getBoolean("Leave") || d.getInt("rv") != 0 || !bird.taleArrived())
			return;
		// кракання на чужих і попередження господині
		for (ServerPlayer p : sl.players()) {
			if (p.isSpectator() || p.distanceToSqr(bird) > 16 * 16)
				continue;
			int r = recognise(be, p);
			if ((r == STRANGER || r >= OFF_WITCH) && now - L.getLong("RvC") > 200) {
				L.putLong("RvC", now);
				caw(sl, bird);
				tell(p, pick(sl.random, "Ворон на стрісі каркнув просто на тебе.", "Ворон нахилив голову й гучно каркнув: чужий!", "Чорний птах на хаті не зводить з тебе ока."));
				if (w != null && now - L.getLong("RvW") > 2400) {
					L.putLong("RvW", now);
					w.getLookControl().setLookAt(p, 30, 30);
					voice(sl, w, 16, pick(sl.random, "Що там, Каркуше? Хто йде?", "Чую, чую, Каркуше. Гості..."));
				}
			} else if (r >= KNOWN && L.getLong("RvD") != day(sl) && !inside(sl, be, p) && p.distanceToSqr(bird) < 12 * 12 && sl.random.nextInt(8) == 0) {
				// гостинець знайомому: злітає, кидає під ноги дрібничку, вертається
				L.putLong("RvD", day(sl));
				d.putInt("rv", 1);
				d.putUUID("rvP", p.getUUID());
				bird.taleSpeed(0.3F);
				bird.taleRoute(List.of(bird.position().add(0, 2, 0), p.position().add(0, 2.2, 0)), MillGuestEntity.IDLE, null, true);
				return;
			}
		}
		if (sl.random.nextInt(40) == 0)
			caw(sl, bird);
	}

	static void caw(ServerLevel sl, Entity bird) {
		sl.playSound(null, bird.getX(), bird.getY(), bird.getZ(), SoundEvents.PARROT_AMBIENT, SoundSource.NEUTRAL, 1.0F, 0.45F + sl.random.nextFloat() * 0.1F);
	}

	static Vec3 perch(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		if (s.chimney != null && sl.getBlockState(s.chimney.above()).isAir())
			return Vec3.atBottomCenterOf(s.chimney.above());
		AABB box = hutBox(be);
		Vec3 c = center(be);
		BlockPos p = BlockPos.containing(c.x, box.maxY + 1, c.z);
		for (int i = 0; i < 16 && sl.getBlockState(p.below()).isAir(); i++)
			p = p.below();
		return Vec3.atBottomCenterOf(p);
	}

	static final Item[] TRINKETS = {Items.GOLD_NUGGET, Items.IRON_NUGGET, Items.FEATHER, Items.AMETHYST_SHARD, Items.STRING, Items.FLINT, Items.GLASS_BOTTLE, Items.COPPER_INGOT,
			Items.EMERALD, Items.RABBIT_FOOT};

	static void leave(MillGuestEntity g, ServerLevel sl, double far, double up) {
		CompoundTag d = g.getPersistentData();
		if (d.getBoolean("Leave"))
			return;
		d.putBoolean("Leave", true);
		d.putLong("LeaveT", sl.getGameTime());
		double a = sl.random.nextDouble() * Math.PI * 2;
		boolean fly = g.kind() == MillGuestEntity.CROW;
		Vec3 to = g.position().add(Math.cos(a) * far, up, Math.sin(a) * far);
		if (!fly)
			to = Vec3.atBottomCenterOf(ground(sl, to.x, to.z));
		g.taleSpeed(0.35F);
		g.taleRoute(List.of(to), MillGuestEntity.IDLE, null, fly);
	}

	/** Гості казок (ворон, кума, суперниця): керування зі світу. */
	public static void guestTick(MillGuestEntity g, ServerLevel sl) {
		CompoundTag d = g.getPersistentData();
		String tale = d.getString(TALE);
		HutHeartBlockEntity be = heartAt(sl, d.getLong("Heart"));
		if (d.getBoolean("Leave")) {
			if (g.taleArrived() || sl.getGameTime() - d.getLong("LeaveT") > 500)
				g.talePoof();
			return;
		}
		if (be == null || !tale.equals("raven") && sl.getGameTime() - d.getLong("Born") > 6000) {
			leave(g, sl, 30, 12);
			return;
		}
		if (tale.equals("raven")) {
			int rv = d.getInt("rv");
			if (rv == 1 && g.taleArrived()) {
				Player p = d.hasUUID("rvP") ? sl.getPlayerByUUID(d.getUUID("rvP")) : null;
				ItemStack st = new ItemStack(TRINKETS[sl.random.nextInt(TRINKETS.length)]);
				ItemEntity it = new ItemEntity(sl, g.getX(), g.getY(), g.getZ(), st, 0, 0.1, 0);
				sl.addFreshEntity(it);
				caw(sl, g);
				if (p != null)
					tell(p, "Ворон скинув тобі під ноги " + st.getHoverName().getString().toLowerCase() + " — гостинець від хати.");
				d.putInt("rv", 2);
				g.taleRoute(List.of(g.position().add(0, 3, 0), perch(sl, be, spots(sl, be))), MillGuestEntity.IDLE, center(be), true);
			} else if (rv == 2 && g.taleArrived())
				d.putInt("rv", 0);
			return;
		}
		if (g.taleArrived() && g.tickCount % 10 == 0) {
			Player p = sl.getNearestPlayer(g, 8);
			Vec3 look = p != null ? p.position() : center(be);
			g.getLookControl().setLookAt(look.x, look.y + 1.5, look.z);
		}
	}

	public static void guestTalk(MillGuestEntity g, ServerPlayer sp) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag d = g.getPersistentData();
		HutHeartBlockEntity be = heartAt(sl, d.getLong("Heart"));
		String tale = d.getString(TALE);
		if (tale.equals("raven")) {
			caw(sl, g);
			tell(sp, "Ворон глянув на тебе одним оком і каркнув — наче щось сказав, та не тобі.");
			return;
		}
		if (be == null || d.getBoolean("Leave")) {
			tell(sp, "Їй уже не до тебе — вона збирається в дорогу.");
			return;
		}
		CompoundTag ev = be.life.getCompound("Run");
		if (tale.equals("kuma"))
			kumaTalk(sl, be, g, sp, ev);
		else if (tale.equals("rival"))
			rivalTalk(sl, be, g, sp, ev);
	}

	// ================================================================== хвора нога
	static final String[] LAME_SIGNS = {"", "Хата підгинає одну ногу й жалібно квокче — в п'яті щось стирчить, мов скалка.",
			"Хата чхає курним димом із комина й дрібно тремтить — застудилась.", "Хата накульгує: одна нога в неї розпухла, мабуть, підвернула.",
			"Хата раз у раз чухає ногу об ногу — щось її кусає під пір'ям."};
	static final String[] LAME_HINTS = {"", "Скалка в нозі, бачиш? Витягти б чимось гостреньким... ножицями, чи що. Тільки обережно — вона брикається.",
			"Застудилась, стара. Медку б їй — вона мед любить, аж квокче.", "Ногу підвернула, як через пень стрибала. Перев'язати б міцно, ниткою, двома мотками.",
			"Блохи завелись, тьху! Пучок трав би їй підкласти — полин усяку погань виганяє."};

	static void lame(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		long d = day(sl);
		if (!L.contains("Lame")) {
			if (has(sl, be, LAME) && L.getLong("LameChk") != d && sl.getDayTime() % 24000 > 1000) {
				L.putLong("LameChk", d);
				if (sl.random.nextInt(5) == 0) {
					L.putInt("Lame", 1 + sl.random.nextInt(4));
					L.putLong("LameD", d);
				}
			}
			return;
		}
		int k = L.getInt("Lame");
		if (d - L.getLong("LameD") >= 3) {
			L.remove("Lame");
			ambient(sl, center(be), 24, "Хата потупцювала й випросталась — сама очуняла, хоч і довго.");
			return;
		}
		if (sl.random.nextInt(10) == 0) {
			ambient(sl, center(be), 18, LAME_SIGNS[k]);
			if (k == 2)
				chimney(sl, s, ParticleTypes.LARGE_SMOKE, 12);
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 1.2F, 0.6F);
			if (k == 3 || k == 1)
				legsShift(sl, be);
		}
	}

	static boolean cureItem(int k, ItemStack st) {
		return switch (k) {
			case 1 -> st.is(Items.SHEARS);
			case 2 -> st.is(Items.HONEY_BOTTLE);
			case 3 -> st.is(Items.STRING) && st.getCount() >= 2;
			case 4 -> st.is(HomeContent.herbBundle);
			default -> false;
		};
	}

	static void cureLame(ServerLevel sl, HutHeartBlockEntity be, ServerPlayer p, ItemStack st) {
		int k = be.life.getInt("Lame");
		if (k == 1)
			st.hurtAndBreak(4, p, pl -> {
			});
		else
			st.shrink(k == 3 ? 2 : 1);
		if (k == 2)
			give(p, new ItemStack(Items.GLASS_BOTTLE));
		be.life.remove("Lame");
		CompoundTag m = mem(be, p.getUUID());
		add(m, "ht", 4);
		add(m, "wt", 2);
		Vec3 c = center(be);
		sl.sendParticles(ParticleTypes.HEART, c.x, c.y + 1, c.z, 8, 1.2, 0.6, 1.2, 0.02);
		sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 2F, 1.2F);
		legsShift(sl, be);
		ItemEntity egg = new ItemEntity(sl, c.x, c.y, c.z, new ItemStack(Items.EGG), 0, 0.2, 0);
		sl.addFreshEntity(egg);
		give(p, new ItemStack(Items.EMERALD, 2));
		tell(p, new String[] {"", "Ти вихопив скалку — хата аж підскочила й радісно закудкудакала. Під ноги викотилось яйце.",
				"Хата сьорбнула меду, чхнула востаннє — і задоволено настовбурчила стріху. Під ноги викотилось яйце.",
				"Ти туго перев'язав ногу — хата обережно ступила й вдячно квокнула. Під ноги викотилось яйце.",
				"Хата сіла на пучок трав і з полегкістю зітхнула всіма колодами. Під ноги викотилось яйце."}[k]);
		HutWitchEntity w = witch(sl, be);
		if (w != null)
			voice(sl, w, 16, "Ой, дякую тобі, дитино! Ось, візьми — за хату не шкода.");
		be.setChanged();
	}

	// ================================================================== злодійкувата хата
	static void thief(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		if (!has(sl, be, THIEF) || sl.random.nextInt(6) != 0 || !playersInside(sl, be).isEmpty())
			return;
		CompoundTag L = be.life;
		ListTag stash = L.getList("Stash", Tag.TAG_COMPOUND);
		if (stash.size() >= 27)
			return;
		for (ItemEntity it : sl.getEntitiesOfClass(ItemEntity.class, hutBox(be).inflate(5, 1, 5), i -> i.isAlive() && i.onGround() && i.getAge() > 200 && !i.getTags().contains("mythology_olenchik_hut_magic")
				&& !i.getPersistentData().getBoolean("HutThimble"))) {
			stash.add(it.getItem().save(new CompoundTag()));
			L.put("Stash", stash);
			sl.sendParticles(ParticleTypes.POOF, it.getX(), it.getY() + 0.2, it.getZ(), 6, 0.2, 0.1, 0.2, 0.02);
			sound(sl, it.blockPosition(), SoundEvents.CHICKEN_EGG, 1F, 0.6F);
			ambient(sl, it.position(), 20, "Хата нишком підгребла ногою " + it.getItem().getHoverName().getString().toLowerCase() + " — і сховала під себе.");
			it.discard();
			be.setChanged();
			return;
		}
	}

	static boolean giveBack(ServerLevel sl, HutHeartBlockEntity be, Player p, int n) {
		ListTag stash = be.life.getList("Stash", Tag.TAG_COMPOUND);
		if (stash.isEmpty())
			return false;
		Vec3 c = center(be);
		for (int i = 0; i < n && !stash.isEmpty(); i++) {
			ItemStack st = ItemStack.of(stash.getCompound(stash.size() - 1));
			stash.remove(stash.size() - 1);
			Vec3 v = p.position().subtract(c).multiply(1, 0, 1).normalize().scale(0.3);
			sl.addFreshEntity(new ItemEntity(sl, c.x, c.y + 0.5, c.z, st, v.x, 0.3, v.z));
		}
		be.life.put("Stash", stash);
		be.setChanged();
		return true;
	}

	// ================================================================== знахідки з нічних прогулянок
	static void find(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		CompoundTag L = be.life;
		if (!L.contains("Find") || s.doors.isEmpty())
			return;
		Vec3 out = Vec3.atCenterOf(s.doors.get(0)).add(Vec3.atLowerCornerOf(facing(be).getNormal()).scale(0.8));
		Player p = sl.getNearestPlayer(out.x, out.y, out.z, 10, e -> !e.isSpectator());
		if (p == null || inside(sl, be, p))
			return;
		int k = L.getInt("Find");
		L.remove("Find");
		ItemStack st;
		String text;
		switch (k) {
			case 0 -> {
				st = new ItemStack(Items.LEATHER_BOOTS);
				st.setDamageValue(st.getMaxDamage() - 6);
				st.setHoverName(Component.literal("Стоптаний чобіт"));
				text = "Хата закашлялась і виплюнула з дверей... старий стоптаний чобіт. Де вона його вночі взяла — краще не питати.";
			}
			case 1 -> {
				st = new ItemStack(Items.FLINT);
				st.setHoverName(Component.literal("Курячий бог"));
				text = "Хата обережно виклала на поріг камінчик з дірочкою — «курячого бога», що, кажуть, береже курники від нічниці.";
			}
			case 2 -> {
				st = sl.random.nextInt(4) == 0 ? new ItemStack(Items.DIAMOND) : new ItemStack(sl.random.nextBoolean() ? Items.GOLD_INGOT : Items.EMERALD, 2 + sl.random.nextInt(3));
				text = "Хата гордо випнула груди й виплюнула з дверей щось блискуче — нічна здобич!";
			}
			default -> {
				st = EnchantmentHelper.enchantItem(sl.random, new ItemStack(Items.BOOK), 12 + sl.random.nextInt(14), false);
				text = "З дверей випала обдерта книжечка з чужими знаками. Хата віддала її з явним полегшенням.";
			}
		}
		ItemEntity it = new ItemEntity(sl, out.x, out.y, out.z, st, 0, 0.25, 0);
		Vec3 v = Vec3.atLowerCornerOf(facing(be).getNormal()).scale(0.25);
		it.setDeltaMovement(v.x, 0.3, v.z);
		sl.addFreshEntity(it);
		sound(sl, s.doors.get(0), SoundEvents.CHICKEN_EGG, 1.5F, 0.5F);
		ambient(sl, out, 16, text);
		be.setChanged();
	}

	// ================================================================== замкнений нишпорка
	public static boolean lock(ServerLevel sl, HutHeartBlockEntity be, ServerPlayer p, HutWitchEntity w) {
		if (!has(sl, be, LOCK) || be.life.contains("Lock") || !inside(sl, be, p))
			return false;
		CompoundTag k = new CompoundTag();
		k.putUUID("P", p.getUUID());
		k.putLong("T", sl.getGameTime() + 1200);
		be.life.put("Lock", k);
		Spots s = spots(sl, be);
		doors(sl, s, false, null);
		shutters(sl, s, false);
		sound(sl, be.getBlockPos(), SoundEvents.IRON_DOOR_CLOSE, 1F, 0.6F);
		voice(sl, w, 12, "Нишпориш? То й посидиш тут, поки чемності не навчишся! Хатко — на засув!");
		tell(p, "Двері грюкнули й не відчиняються. Поговори з бабусею... або спробуй вирватися силою (Shift+ПКМ по дверях).");
		add(mem(be, p.getUUID()), "wt", -1);
		be.setChanged();
		return true;
	}

	static boolean locked(HutHeartBlockEntity be, Player p) {
		CompoundTag k = be.life.getCompound("Lock");
		return k.hasUUID("P") && k.getUUID("P").equals(p.getUUID());
	}

	static void unlock(ServerLevel sl, HutHeartBlockEntity be, @Nullable String line) {
		be.life.remove("Lock");
		Spots s = spots(sl, be);
		doors(sl, s, true, null);
		shutters(sl, s, true);
		HutWitchEntity w = witch(sl, be);
		if (w != null && line != null)
			voice(sl, w, 12, line);
		be.setChanged();
	}

	static void lockTick(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag k = be.life.getCompound("Lock");
		if (!k.hasUUID("P"))
			return;
		Player p = sl.getPlayerByUUID(k.getUUID("P"));
		if (p == null || !inside(sl, be, p) || sl.getGameTime() > k.getLong("T")) {
			unlock(sl, be, p != null && inside(sl, be, p) ? "Ну, йди вже. І щоб я більше не бачила твоїх рук у моїх скринях!" : null);
			return;
		}
		if (anyDoorOpen(sl, s))
			doors(sl, s, false, null);
	}

	// ================================================================== клацання по хаті
	/** Перехоплення ПКМ по блоках хати. true — оброблено (подію скасовано). */
	public static boolean click(PlayerInteractEvent.RightClickBlock e, ServerLevel sl, ServerPlayer p) {
		HutHeartBlockEntity be = heartFor(sl, e.getPos());
		if (be == null || be.kind() == HutKind.BOSS)
			return false;
		CompoundTag L = be.life;
		BlockState st = sl.getBlockState(e.getPos());
		ItemStack hand = p.getMainHandItem();
		if (locked(be, p)) {
			CompoundTag k = L.getCompound("Lock");
			if (st.getBlock() instanceof DoorBlock) {
				cancel(e);
				if (!p.isShiftKeyDown()) {
					tell(p, "Замкнено. Бабуся не випустить — хіба вибачишся, відкупишся чи відробиш. Або Shift+ПКМ — ламати.");
					return true;
				}
				int n = k.getInt("E") + 1;
				k.putInt("E", n);
				sound(sl, e.getPos(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1F, 0.8F + n * 0.1F);
				if (n >= 3) {
					add(mem(be, p.getUUID()), "wt", -2);
					unlock(sl, be, "Ах ти ж розбійнику! Двері мені виламав! Геть!");
					hopScare(sl, be, p);
				} else
					tell(p, n == 1 ? "Двері затріщали..." : "Ще трохи — і засув не витримає.");
				return true;
			}
			if (st.getBlock() instanceof AbstractCauldronBlock && k.getBoolean("W")) {
				cancel(e);
				int n = k.getInt("S") + 1;
				k.putInt("S", n);
				BlockPos c = e.getPos();
				sl.sendParticles(ParticleTypes.BUBBLE_POP, c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 8, 0.25, 0.1, 0.25, 0.02);
				sound(sl, c, SoundEvents.BREWING_STAND_BREW, 0.7F, 0.8F + n * 0.05F);
				if (n >= 6) {
					add(mem(be, p.getUUID()), "wt", 1);
					unlock(sl, be, "Ну от, і руки на щось придались. Іди вже, працьовитий.");
				} else
					tell(p, "Мішаєш густе вариво... (" + n + "/6)");
				return true;
			}
		}
		if (!p.isShiftKeyDown())
			return false;
		if (L.contains("Lame") && cureItem(L.getInt("Lame"), hand)) {
			cancel(e);
			cureLame(sl, be, p, hand);
			return true;
		}
		CompoundTag ra = L.getCompound("Runaway");
		if (L.contains("Runaway") && hand.is(Items.WHEAT_SEEDS) && !ra.getBoolean("fed")) {
			cancel(e);
			hand.shrink(1);
			ra.putBoolean("fed", true);
			ra.putInt("C", ra.getInt("C") + 1);
			tell(p, "Хата скубнула зернятко й тихенько квокнула — уже не так сердито. Може, тепер і бабуся пом'якшає.");
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.4F, 1.1F);
			be.setChanged();
			return true;
		}
		CompoundTag m = mem(be, p.getUUID());
		if (m.getInt("tr") == 3 && hand.is(Items.WHEAT_SEEDS) && hand.getCount() >= 16 && m.getInt("trOk") == 0) {
			cancel(e);
			hand.shrink(16);
			m.putInt("trOk", 1);
			tell(p, "Хата клює з долоні, аж стріха труситься. Тепер скажи бабусі, що завдання виконане.");
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 1.6F, 1.2F);
			return true;
		}
		if (!L.getList("Stash", Tag.TAG_COMPOUND).isEmpty() && (hand.is(Items.BREAD) || hand.is(Items.WHEAT_SEEDS))) {
			cancel(e);
			hand.shrink(1);
			giveBack(sl, be, p, 1);
			tell(p, "Хата поласувала — і неохоче виштовхнула ногою щось зі своєї схованки.");
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_EGG, 1.4F, 0.7F);
			return true;
		}
		return false;
	}

	static void cancel(PlayerInteractEvent.RightClickBlock e) {
		e.setCanceled(true);
		e.setCancellationResult(InteractionResult.FAIL);
	}

	// ================================================================== додаткові рядки в розмові з господинею
	public static void opts(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, List<Opt> o) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag L = be.life, m = mem(be, sp.getUUID());
		String n = name(w);
		if (locked(be, sp)) {
			o.add(new Opt("Пробачте, я більше не буду", () -> {
				int slot = findGift(sp);
				if (slot < 0) {
					ForestStory.show(sp, w, n, "«Не буду, не буду»... Усі так кажуть. Хоч би пиріжка якого приніс на перепрошення.", List.of(ForestStory.bye("...")));
					return;
				}
				ItemStack g = sp.getInventory().getItem(slot);
				String what = g.getHoverName().getString().toLowerCase();
				g.shrink(1);
				ForestStory.show(sp, w, n, "Ну... " + what + " — то вже розмова. Гаразд, іди. Але я пам'ятатиму.", List.of(ForestStory.bye("Дякую")));
				unlock(sl, be, null);
			}));
			o.add(new Opt("Відкуплюсь (2 смарагди)", () -> {
				if (count(sp, Items.EMERALD) < 2) {
					ForestStory.show(sp, w, n, "Чим? Повітрям? Порожні кишені в тебе, нишпорко.", List.of(ForestStory.bye("...")));
					return;
				}
				take(sp, Items.EMERALD, 2);
				ForestStory.show(sp, w, n, "Оце по-нашому. Двері відчинені — йди.", List.of(ForestStory.bye("Іду")));
				unlock(sl, be, null);
			}));
			o.add(new Opt("Я відроблю. Що робити?", () -> {
				L.getCompound("Lock").putBoolean("W", true);
				L.getCompound("Lock").putLong("T", sl.getGameTime() + 2400);
				ForestStory.show(sp, w, n, "Оце діло! Бери ополоника й мішай казан. Шість разів, та щоб не пригоріло!", List.of(ForestStory.bye("Мішаю")));
			}));
		}
		if (L.contains("Lame"))
			o.add(new Opt("Що це з вашою хатою?", () -> back(sp, w, be, LAME_HINTS[L.getInt("Lame")] + "|(Shift+ПКМ по хаті з потрібною річчю)")));
		if (!L.getList("Stash", Tag.TAG_COMPOUND).isEmpty() && L.getList("Stash", Tag.TAG_COMPOUND).size() > 0)
			o.add(new Opt("Ваша хата щось поцупила", () -> stash(sp, w, be)));
		if (L.hasUUID("Captive"))
			o.add(new Opt("Хто той чоловік у вас у хаті?", () -> captiveWitch(sp, w, be)));
		if (has(sl, be, TRIAL) && rec(m) >= PEACEFUL)
			trialOpts(sp, w, be, m, o);
	}

	static void stash(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		String n = name(w);
		int pr = profile(be), ch = character(be);
		int size = be.life.getList("Stash", Tag.TAG_COMPOUND).size();
		if (pr == HOSPITABLE || pr == HEALER || ch == KIND) {
			giveBack(sl, be, sp, size);
			ForestStory.show(sp, w, n, "Ой, сором який! Хатко, віддай! Віддай, кажу! ...Отак. Пробач їй, вона як сорока — що блищить, те й тягне.", List.of(ForestStory.bye("Дякую")));
		} else if (pr == GRUMPY) {
			ForestStory.show(sp, w, n, "Що з воза впало... Ну гаразд. Смарагд — і хата віддасть. За схов, так би мовити.", List.of(new Opt("Ось смарагд", () -> {
				if (count(sp, Items.EMERALD) < 1) {
					ForestStory.show(sp, w, n, "Нема? То й нема розмови.", List.of(ForestStory.bye("...")));
					return;
				}
				take(sp, Items.EMERALD, 1);
				giveBack(sl, be, sp, size);
				ForestStory.show(sp, w, n, "Хатко, віддай. Бачиш — чесна плата.", List.of(ForestStory.bye("Дякую")));
			}), ForestStory.bye("Ні вже")));
		} else if (pr == CUNNING) {
			giveBack(sl, be, sp, Math.max(1, size / 2));
			ForestStory.show(sp, w, n, "Хе-хе, ну віддасть, віддасть... Половину. Друга половина — то її праця, вона ж старалась, ногою гребла.", List.of(ForestStory.bye("Ну й хата...")));
		} else if (m.getInt("wt") >= 3) {
			giveBack(sl, be, sp, size);
			ForestStory.show(sp, w, n, "Тобі — віддасть. Іншому б не віддала.", List.of(ForestStory.bye("Дякую")));
		} else {
			add(m, "wt", -1);
			ForestStory.show(sp, w, n, "Що впало — те пропало. А під хату не лізь, бо ногу відкусить.|(Можна задобрити саму хату: Shift+ПКМ по ній з хлібом чи зерном)", List.of(ForestStory.bye("...")));
		}
	}

	// ================================================================== частування
	static void feed(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		String n = name(w);
		int v = sl.random.nextInt(4);
		w.getLookControl().setLookAt(sp, 30, 30);
		String[] offer = {"Сідай-но, гостю, борщику насиплю! Свіженький, з корінцем... особливим.", "Їж кашку, їж! Щоб гладенький був, щоб рум'яненький...",
				"Пиріжечків хочеш? З грибами! Ну, з грибником... хе-хе, жартую я, жартую.", "Узвару тобі налила — з яблучками, з грушками, ще й дечим лісовим."};
		String[] ask = {"Корінець? Та пастернак, дитино! А ти що подумав?", "А чого це я тебе так годую? Худий гість — сумний гість. А може, й не тільки... Хе. Їж, кажу.",
				"Та з печериць, з печериць! Злякався? Ото вже ці городяни.", "Дечим? Ой... ану дай-но гляну. Тьху ти, мухомор упав! Старі очі. Ось, виловила — пий тепер спокійно."};
		ForestStory.show(sp, w, n, offer[v], List.of(new Opt("З'їсти", () -> eat(sp, w, be, v, false)), new Opt("А що там усередині?", () -> {
			ForestStory.show(sp, w, n, ask[v], List.of(new Opt("З'їсти", () -> eat(sp, w, be, v, true)), new Opt("Дякую, я не голодний", () -> refuse(sp, w, be))));
		}), new Opt("Дякую, я не голодний", () -> refuse(sp, w, be))));
	}

	static void eat(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, int v, boolean asked) {
		sp.getFoodData().eat(7, 0.7F);
		sp.serverLevel().playSound(null, sp.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1F, 1F);
		add(mem(be, sp.getUUID()), "wt", 1);
		String n = name(w);
		String text;
		switch (v) {
			case 0 -> {
				sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
				if (profile(be) == CUNNING && !asked) {
					sp.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
					text = "Смачно? Ото ж бо... Корінець таки був не зовсім пастернак. Нічого, мине.";
				} else
					text = "Отак! Наваристий, га? Ніде такого не з'їси.";
			}
			case 1 -> {
				sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 0));
				sp.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 0));
				text = "Ох і наївся — аж ледве встаєш. Ну, нічого, до ранку відійдеш. Хе-хе.";
			}
			case 2 -> {
				sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 0));
				text = "Ну от, а боявся. Бери ще один на дорогу.";
				give(sp, new ItemStack(Items.BREAD));
			}
			default -> {
				if (asked) {
					sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200, 0));
					text = "Добрий узвар, правда? Очі аж прояснились.";
				} else {
					sp.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
					sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2400, 0));
					text = "Ой... а мухомор я ж так і не виловила. Ну, побачиш тепер те, чого звичайні люди не бачать. Сядь, посидь.";
				}
			}
		}
		ForestStory.show(sp, w, n, text, List.of(ForestStory.bye("Дякую за хліб-сіль")));
	}

	static void refuse(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		if (profile(be) == HOSPITABLE)
			add(mem(be, sp.getUUID()), "wt", -1);
		ForestStory.show(sp, w, name(w), profile(be) == HOSPITABLE ? "Не голодний? У моїй хаті?! Ну-ну..." : "Ну й не їж. Мені більше лишиться.", List.of(ForestStory.bye("...")));
	}

	// ================================================================== лопата й піч
	static void oven(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		String n = name(w);
		w.getLookControl().setLookAt(sp, 30, 30);
		ForestStory.show(sp, w, n, "Ох, змерз ти, бачу, гостю. А сідай-но на лопату — я тебе в піч... тобто на піч посаджу, погрієшся.",
				List.of(new Opt("Гаразд, сідаю", () -> ovenSit(sp, w, be)), new Opt("А покажіть, як треба сідати?", () -> ovenTrick(sp, w, be)),
						new Opt("Ні, дякую, я краще піду", () -> ovenRefuse(sp, w, be))));
	}

	static void ovenSit(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		flag(mem(be, sp.getUUID()), F_YAGA);
		w.laugh();
		Spots s = spots(sl, be);
		doors(sl, s, true, null);
		hopScare(sl, be, sp);
		ForestStory.show(sp, w, name(w), "@Ти сів на лопату — вона хитнулась, перекинулась, і ти гепнувся просто на поріг.|Ха-ха-ха! Ну й незграба! Навіть на лопату сісти не вміє! Іди вже, іди — у піч такого й не треба.",
				List.of(ForestStory.bye("...")));
	}

	static void ovenTrick(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		CompoundTag m = mem(be, sp.getUUID());
		flag(m, F_YAGA);
		add(m, "wt", profile(be) == CUNNING ? 2 : 0);
		Spots s = spots(sl, be);
		BlockPos oven = nearest(s.stoves, sp.position());
		w.flashTrueForm(40);
		w.rest = 300;
		chimney(sl, s, ParticleTypes.LARGE_SMOKE, 40);
		chimney(sl, s, ParticleTypes.SQUID_INK, 20);
		if (oven != null)
			sl.sendParticles(ParticleTypes.FLAME, oven.getX() + 0.5, oven.getY() + 0.8, oven.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.02);
		sound(sl, be.getBlockPos(), SoundEvents.WITCH_HURT, 1.2F, 0.8F);
		sound(sl, be.getBlockPos(), SoundEvents.FIRECHARGE_USE, 0.8F, 0.6F);
		give(sp, new ItemStack(Items.GOLD_NUGGET, 4 + sl.random.nextInt(5)));
		ForestStory.show(sp, w, name(w), "Та отак же, отак — сідаєш, ноги підбираєш...|@Ти легенько штовхнув лопату. Бабуся з вереском зникла в печі — і вилетіла комином, чорна, як галка.|"
				+ "Кхе-кхе! Ах ти ж... Ах ти ж хитрий! Ну, твоя взяла. Бери оте, що в печі знайшлось, — і щоб нікому ні слова!", List.of(ForestStory.bye("Ні слова")));
	}

	static void ovenRefuse(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		flag(mem(be, sp.getUUID()), F_YAGA);
		doors(sl, spots(sl, be), true, null);
		ForestStory.show(sp, w, name(w), "Ну й іди, недовірливий. Двері он — відчинені. Ніхто тебе силою не тримає... цього разу.", List.of(ForestStory.bye("Бувайте")));
	}

	// ================================================================== завдання від бабусі
	static final String[] FLOWER_NAMES = {"волошку", "мак", "ромашку", "конвалію"};
	static final Item[] FLOWERS = {Items.CORNFLOWER, Items.POPPY, Items.OXEYE_DAISY, Items.LILY_OF_THE_VALLEY};
	static final String[][] RIDDLES = {{"Без рук, без ніг, а ворота відчиняє. Що це?", "Вітер", "Кіт", "Сусід", "Злодій"},
			{"Сидить дід, у сто кожухів одягнений; хто його роздягає — той сльози проливає.", "Цибуля", "Капуста", "Кожум'яка", "Ведмідь"},
			{"Що найшвидше у світі?", "Думка", "Кінь", "Вітер", "Стріла"},
			{"Летить — пищить, сяде — мовчить; хто його вб'є — свою кров проллє.", "Комар", "Горобець", "Кажан", "Джміль"}};

	static void trialOpts(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, CompoundTag m, List<Opt> o) {
		ServerLevel sl = sp.serverLevel();
		int tr = m.getInt("tr");
		if (tr > 0 && day(sl) - m.getLong("trD") > 1) {
			m.remove("tr");
			m.remove("trOk");
			tr = 0;
		}
		if (tr == 0) {
			if (m.getLong("trDone") != day(sl))
				o.add(new Opt("Дайте мені якесь завдання", () -> giveTrial(sp, w, be, m, false)));
		} else
			o.add(new Opt("Я виконав ваше завдання", () -> checkTrial(sp, w, be, m)));
	}

	static void giveTrial(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, CompoundTag m, boolean forCaptive) {
		ServerLevel sl = sp.serverLevel();
		Spots s = spots(sl, be);
		String n = name(w);
		int k = 1 + sl.random.nextInt(7);
		if (k == 7 && s.candles.isEmpty())
			k = 6;
		m.putInt("tr", k);
		m.putLong("trD", day(sl));
		m.remove("trOk");
		if (forCaptive)
			m.putBoolean("trCap", true);
		switch (k) {
			case 1 -> {
				Vec3 c = center(be);
				for (int i = 0; i < 10; i++) {
					BlockPos at = s.floor.isEmpty() ? BlockPos.containing(c) : s.floor.get(sl.random.nextInt(s.floor.size()));
					ItemEntity it = new ItemEntity(sl, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, new ItemStack(i < 6 ? Items.WHEAT_SEEDS : Items.BEETROOT_SEEDS),
							(sl.random.nextDouble() - 0.5) * 0.3, 0.2, (sl.random.nextDouble() - 0.5) * 0.3);
					it.getPersistentData().putBoolean("HutThimble", true);
					sl.addFreshEntity(it);
				}
				ForestStory.show(sp, w, n, "Ой лишенько, розсипала я зерно — і пшеницю, і буряк, усе впереміш! Збери мені шість пшеничних і чотири бурякових. Очі вже не ті.",
						List.of(ForestStory.bye("Зберу")));
			}
			case 2 -> {
				int f = sl.random.nextInt(FLOWERS.length);
				m.putInt("trF", f);
				ForestStory.show(sp, w, n, "Принеси мені " + FLOWER_NAMES[f] + ". Одну квіточку. Для зілля треба — а ноги мої вже не ходять так далеко.", List.of(ForestStory.bye("Принесу")));
			}
			case 3 -> ForestStory.show(sp, w, n, "Хата моя голодна ходить, а в мене руки не доходять. Нагодуй її: шістнадцять зернин пшениці, з долоні.|(Shift+ПКМ по хаті з насінням пшениці)",
					List.of(ForestStory.bye("Нагодую")));
			case 4 -> ForestStory.show(sp, w, n, "Солоденького хочеться... Принеси мені пляшечку меду й чотири солодкі ягідки. Чаю зварю — і тобі наллю.", List.of(ForestStory.bye("Принесу")));
			case 5 -> {
				Vec3 c = center(be);
				double a = sl.random.nextDouble() * Math.PI * 2, r = 7 + sl.random.nextDouble() * 6;
				BlockPos g = ground(sl, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
				ItemStack st = new ItemStack(Items.GOLD_NUGGET);
				st.setHoverName(Component.literal("Бабусин наперсток"));
				ItemEntity it = new ItemEntity(sl, g.getX() + 0.5, g.getY() + 0.2, g.getZ() + 0.5, st, 0, 0, 0);
				it.lifespan = 48000;
				it.getPersistentData().putBoolean("HutThimble", true);
				sl.addFreshEntity(it);
				ForestStory.show(sp, w, n, "Наперсток мій золотий загубила! Десь біля хати, як курей годувала. Пошукай, дитино, — він блищить, побачиш.", List.of(ForestStory.bye("Пошукаю")));
			}
			case 6 -> {
				String[] r = RIDDLES[sl.random.nextInt(RIDDLES.length)];
				List<String> answers = new ArrayList<>(List.of(r[1], r[2], r[3], r[4]));
				java.util.Collections.shuffle(answers, new java.util.Random(sl.random.nextLong()));
				List<Opt> o = new ArrayList<>();
				for (String a : answers)
					o.add(new Opt(a, () -> riddleAnswer(sp, w, be, m, a.equals(r[1]))));
				ForestStory.show(sp, w, n, "Завдання тобі — для голови, не для рук. Відгадай-но загадку:|" + r[0], o);
			}
			default -> {
				candles(sl, s, false);
				ForestStory.show(sp, w, n, "Протяг усі свічки мені позагашував. Запали-но їх усі — а я старими руками вже не влучаю.", List.of(ForestStory.bye("Запалю")));
			}
		}
	}

	static void riddleAnswer(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, CompoundTag m, boolean right) {
		if (right) {
			reward(sp, w, be, m, "Ач який розумний! Ну, тримай — заслужив.");
		} else {
			m.remove("tr");
			m.putLong("trDone", day(sp.serverLevel()));
			ForestStory.show(sp, w, name(w), "Ге-ге, не вгадав! Завтра приходь — може, порозумнішаєш.", List.of(ForestStory.bye("Ех...")));
		}
	}

	static void checkTrial(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, CompoundTag m) {
		ServerLevel sl = sp.serverLevel();
		int k = m.getInt("tr");
		boolean ok = switch (k) {
			case 1 -> count(sp, Items.WHEAT_SEEDS) >= 6 && count(sp, Items.BEETROOT_SEEDS) >= 4;
			case 2 -> count(sp, FLOWERS[Math.floorMod(m.getInt("trF"), FLOWERS.length)]) >= 1;
			case 3 -> m.getInt("trOk") == 1;
			case 4 -> count(sp, Items.HONEY_BOTTLE) >= 1 && count(sp, Items.SWEET_BERRIES) >= 4;
			case 5 -> thimbleSlot(sp) >= 0;
			case 7 -> {
				Spots s = spots(sl, be);
				boolean all = !s.candles.isEmpty();
				for (BlockPos c : s.candles) {
					BlockState st = sl.getBlockState(c);
					all &= !st.hasProperty(CandleBlock.LIT) || st.getValue(CandleBlock.LIT);
				}
				yield all;
			}
			default -> false;
		};
		if (!ok) {
			back(sp, w, be, pick(sl.random, "Та де ж виконав? Я ж бачу — ні.", "Не бреши бабусі. Ще не все."));
			return;
		}
		switch (k) {
			case 1 -> {
				take(sp, Items.WHEAT_SEEDS, 6);
				take(sp, Items.BEETROOT_SEEDS, 4);
			}
			case 2 -> take(sp, FLOWERS[Math.floorMod(m.getInt("trF"), FLOWERS.length)], 1);
			case 4 -> {
				take(sp, Items.HONEY_BOTTLE, 1);
				take(sp, Items.SWEET_BERRIES, 4);
			}
			case 5 -> sp.getInventory().getItem(thimbleSlot(sp)).shrink(1);
			default -> {
			}
		}
		reward(sp, w, be, m, pick(sl.random, "Оце так поміч! Дякую, дитино. Тримай.", "Ну, руки в тебе не з лопати ростуть. Бери, заслужив."));
	}

	static int thimbleSlot(Player p) {
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			ItemStack st = p.getInventory().items.get(i);
			if (st.is(Items.GOLD_NUGGET) && st.hasCustomHoverName() && st.getHoverName().getString().equals("Бабусин наперсток"))
				return i;
		}
		return -1;
	}

	static void reward(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, CompoundTag m, String text) {
		ServerLevel sl = sp.serverLevel();
		boolean cap = m.getBoolean("trCap");
		m.remove("tr");
		m.remove("trOk");
		m.remove("trCap");
		m.putLong("trDone", day(sl));
		add(m, "wt", 2);
		give(sp, new ItemStack(Items.EMERALD, 2 + sl.random.nextInt(3)));
		if (sl.random.nextInt(3) == 0)
			give(sp, net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION), net.minecraft.world.item.alchemy.Potions.HEALING));
		if (cap && be.life.hasUUID("Captive")) {
			text += "|А полоненого твого — відпущу. Слово є слово.";
			freeCaptive(sl, be, null);
		}
		ForestStory.show(sp, w, name(w), text, List.of(ForestStory.bye("Дякую")));
	}

	// ================================================================== кума в гостях / сварка з сусідкою
	static final String[] GOSSIP = {"А чула, кумо, що в млині знову чорти гуляли? Мірошник уже й хрест на дверях намалював.",
			"А в селі, кажуть, дівка за перевертня заміж зібралась. Ну, сама винна.", "Лісовик цього року злий — двох грибників по колу водив до самого ранку.",
			"А хата сусідчина, кумо, — та, що з кривою ногою, — знову яйце знесла. Золоте, кажуть!", "Чумаки йдуть, сіль везуть. Треба б виміняти, бо в мене вже на дні.",
			"А в місті, кажуть, варта нікого вночі не пускає. Боягузи.", "Узвар у тебе, кумо, як завжди — як у раю. Або як у пеклі — то вже як хто п'є."};
	static final String[] OURS = {"Ой, кумо, не кажи!", "Та що ти!", "Отакої!", "Ото вже люди...", "Хе-хе, так їм і треба.", "Я ж казала!"};

	static int tea(ServerLevel sl, HutHeartBlockEntity be, CompoundTag ev, int t, Spots s, @Nullable HutWitchEntity w) {
		if (w == null)
			return 1;
		MillGuestEntity kuma = ev.hasUUID("g") && sl.getEntity(ev.getUUID("g")) instanceof MillGuestEntity g && g.isAlive() ? g : null;
		Vec3 porch = porch(sl, be, s);
		if (t == 5) {
			double a = sl.random.nextDouble() * Math.PI * 2;
			BlockPos from = ground(sl, porch.x + Math.cos(a) * 18, porch.z + Math.sin(a) * 18);
			kuma = MillGuestEntity.tale(sl, MillGuestEntity.WITCH, Vec3.atBottomCenterOf(from), "kuma");
			if (kuma == null)
				return 1;
			kuma.setCustomName(Component.literal(pick(sl.random, "Кума Явдоха", "Кума Параска", "Кума Мотря")));
			kuma.getPersistentData().putLong("Heart", be.getBlockPos().asLong());
			kuma.taleRoute(List.of(porch), MillGuestEntity.IDLE, center(be), false);
			ev.putUUID("g", kuma.getUUID());
			voice(sl, w, 20, pick(sl.random, "О, кума йде! Хатко, сідай рівно, не ганьби мене.", "Кого це несе? А, кумонька моя!"));
			return 0;
		}
		if (kuma == null)
			return t > 40 ? 1 : 0;
		String kn = kuma.getName().getString();
		int met = ev.getInt("met");
		if (met == 0) {
			if (kuma.distanceToSqr(porch) < 4 || t > 900) {
				ev.putInt("met", t);
				doors(sl, s, true, w);
				w.getNavigation().moveTo(porch.x, porch.y, porch.z, 0.6);
				say(sl, kuma, kn, pick(sl.random, "Добридень, кумо! Ставь узвар — я з новинами!", "Кумонько! Ледве дійшла, ноги геть не ті."));
			}
			return 0;
		}
		int since = t - met;
		if (since > 0 && since % 120 == 0 && since < 1000) {
			if ((since / 120) % 2 == 1)
				say(sl, kuma, kn, GOSSIP[sl.random.nextInt(GOSSIP.length)]);
			else
				voice(sl, w, 16, OURS[sl.random.nextInt(OURS.length)]);
			w.getLookControl().setLookAt(kuma, 30, 30);
			sl.sendParticles(ParticleTypes.CLOUD, porch.x, porch.y + 1.2, porch.z, 2, 0.2, 0.1, 0.2, 0.005);
		}
		if (since >= 1100) {
			say(sl, kuma, kn, "Ну, бувай, кумо! Піду, поки не стемніло.");
			leave(kuma, sl, 24, 0);
			return 1;
		}
		return 0;
	}

	static void say(ServerLevel sl, Entity who, String name, String text) {
		for (ServerPlayer p : sl.players())
			if (p.distanceToSqr(who) < 18 * 18)
				p.sendSystemMessage(Component.literal("§5" + name + "§7: «" + text + "»"));
		sl.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.WITCH_AMBIENT, SoundSource.NEUTRAL, 0.7F, 1.1F);
	}

	static void kumaTalk(ServerLevel sl, HutHeartBlockEntity be, MillGuestEntity g, ServerPlayer sp, CompoundTag ev) {
		String kn = g.getName().getString();
		HutWitchEntity w = witch(sl, be);
		List<Opt> o = new ArrayList<>();
		if (count(sp, Items.HONEY_BOTTLE) > 0 && !ev.getBoolean("honey"))
			o.add(new Opt("Пригостити кум медом", () -> {
				take(sp, Items.HONEY_BOTTLE, 1);
				ev.putBoolean("honey", true);
				CompoundTag m = mem(be, sp.getUUID());
				add(m, "wt", 2);
				give(sp, net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION), sl.random.nextBoolean() ? net.minecraft.world.item.alchemy.Potions.SWIFTNESS
						: net.minecraft.world.item.alchemy.Potions.NIGHT_VISION));
				if (w != null)
					voice(sl, w, 16, "Ач, який чемний! Медок до узвару — саме те.");
				ForestStory.show(sp, g, kn, "Ой, медок! Ну, гостю, тримай від мене — зіллячко, сама варила. Не бійся, не отруйне. Здебільшого.", List.of(ForestStory.bye("Дякую")));
			}));
		o.add(new Opt("Про що балакаєте?", () -> ForestStory.show(sp, g, kn, GOSSIP[sl.random.nextInt(GOSSIP.length)] + "|А тобі що — теж новин кортить? Сідай, послухай.",
				List.of(ForestStory.bye("Послухаю")))));
		o.add(ForestStory.bye("Не заважатиму"));
		ForestStory.show(sp, g, kn, pick(sl.random, "О, а це хто такий гарний? Кумо, то твій гість?", "Сідай з нами, гостю, узвару вистачить."), o);
	}

	static int quarrel(ServerLevel sl, HutHeartBlockEntity be, CompoundTag ev, int t, Spots s, @Nullable HutWitchEntity w) {
		HutHeartBlockEntity other = heartAt(sl, ev.getLong("other"));
		if (other == null)
			return 1;
		if (t % 60 == 0 && t < 600) {
			boolean ours = (t / 60) % 2 == 1;
			HutHeartBlockEntity by = ours ? be : other;
			sound(sl, by.getBlockPos(), SoundEvents.CHICKEN_HURT, 3F, 0.4F + sl.random.nextFloat() * 0.2F);
			sound(sl, by.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 3F, 0.4F);
			if (ours) {
				Spots os = spots(sl, be);
				slam(sl, be, os);
				ambient(sl, center(be), 40, pick(sl.random, "Хата сердито закудкудакала через увесь ліс.", "Хата грюкнула віконницями в бік сусідки.", "Хата тупнула ногою й наїжачила стріху."));
				if (w != null && sl.random.nextBoolean())
					voice(sl, w, 30, pick(sl.random, "Так їй, хатко! Хай знає, чиї кури на її межі!", "Чуєш, сусідко?! Сама ти стара кочерга!", "Ох, і не соромно вам обом..."));
			} else
				ambient(sl, center(other), 40, pick(sl.random, "Сусідня хата відповіла лютим «КО-КО-КО!»", "Десь за деревами сусідня хата загрюкала дверима."));
		}
		if (t >= 640) {
			ambient(sl, center(be), 40, "Хати нарешті вгамувались. Здається, хтось іде миритися...");
			ev.putString("id", "tea");
			ev.putInt("t", 0);
			return 0;
		}
		return 0;
	}

	// ================================================================== нічна суперниця
	static int rival(ServerLevel sl, HutHeartBlockEntity be, CompoundTag ev, int t, Spots s, @Nullable HutWitchEntity w) {
		if (w == null)
			return 1;
		MillGuestEntity rv = ev.hasUUID("g") && sl.getEntity(ev.getUUID("g")) instanceof MillGuestEntity g && g.isAlive() ? g : null;
		Vec3 porch = porch(sl, be, s);
		if (t == 5) {
			double a = sl.random.nextDouble() * Math.PI * 2;
			Vec3 from = porch.add(Math.cos(a) * 20, 10, Math.sin(a) * 20);
			rv = MillGuestEntity.tale(sl, MillGuestEntity.WITCH, from, "rival");
			if (rv == null)
				return 1;
			rv.setCustomName(Component.literal("Відьма Мокрина"));
			rv.getPersistentData().putLong("Heart", be.getBlockPos().asLong());
			rv.taleSpeed(0.4F);
			rv.taleRoute(List.of(porch.add(0, 3, 0), porch), MillGuestEntity.IDLE, center(be), true);
			ev.putUUID("g", rv.getUUID());
			w.rest = 2400;
			w.getNavigation().stop();
			for (ServerPlayer p : playersInside(sl, be))
				p.sendSystemMessage(Component.literal("§5" + name(w) + " §7(пошепки): «Тсс! То Мокрина летить — вона мені ступу не простила. Мене нема вдома, чуєш? Нема!»"));
			candles(sl, s, false);
			shutters(sl, s, false);
			return 0;
		}
		if (rv == null)
			return t > 40 ? end(w) : 0;
		if (rv.taleArrived() && !ev.getBoolean("landed")) {
			ev.putBoolean("landed", true);
			rv.taleLand();
			say(sl, rv, "Відьма Мокрина", "Агов, стара! Виходь! Я знаю, що ти тут — димом твоїм на всю околицю смердить!");
			sound(sl, s.doors.isEmpty() ? be.getBlockPos() : s.doors.get(0), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1F, 1.2F);
		}
		if (ev.getBoolean("landed") && !ev.getBoolean("done") && t % 300 == 0)
			say(sl, rv, "Відьма Мокрина", pick(sl.random, "Відчиняй! Бо хату твою на дрова пущу!", "Гей, хто там у неї в гостях? Вийди-но, поговоримо.", "Я тут до ранку стоятиму!"));
		if (ev.getBoolean("done") || t > 2400) {
			if (!ev.getBoolean("done"))
				say(sl, rv, "Відьма Мокрина", "Тьху на тебе! Іншим разом прилечу!");
			leave(rv, sl, 30, 14);
			return end(w);
		}
		return 0;
	}

	static int end(HutWitchEntity w) {
		w.rest = 0;
		return 1;
	}

	static void rivalTalk(ServerLevel sl, HutHeartBlockEntity be, MillGuestEntity g, ServerPlayer sp, CompoundTag ev) {
		HutWitchEntity w = witch(sl, be);
		String kn = "Відьма Мокрина";
		if (ev.getBoolean("done")) {
			ForestStory.show(sp, g, kn, "Ну, я вже йду. Не затримуй.", List.of(ForestStory.bye("...")));
			return;
		}
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Господині нема вдома", () -> {
			ev.putBoolean("done", true);
			if (w != null)
				add(mem(be, sp.getUUID()), "wt", 3);
			ForestStory.show(sp, g, kn, "Нема?.. Хм. Ну то скажи їй, як вернеться: Мокрина ступу свою назад хоче. І не дурить хай!|"
					+ (w != null ? "§8(Десь у темряві хати хтось вдячно зітхнув.)" : ""), List.of(ForestStory.bye("Скажу")));
		}));
		o.add(new Opt("Вона за піччю ховається", () -> {
			ev.putBoolean("done", true);
			give(sp, net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION), net.minecraft.world.item.alchemy.Potions.STRENGTH));
			if (w != null) {
				CompoundTag m = mem(be, sp.getUUID());
				add(m, "wt", -4);
				voice(sl, w, 24, "Ах ти ж зраднику! Мокрино, а ти ступу свою в болоті шукай!");
				w.flashTrueForm(60);
			}
			ForestStory.show(sp, g, kn, "Ха! Я так і знала! Тримай, гостю, за правду — а з нею я ще поговорю... іншим разом. Бо коли ж вона такою злою стає — краще не потрапляти під руку.",
					List.of(ForestStory.bye("...")));
		}));
		if (findGift(sp) >= 0)
			o.add(new Opt("Сідайте обидві до столу, ось частування", () -> {
				int slot = findGift(sp);
				if (slot < 0)
					return;
				sp.getInventory().getItem(slot).shrink(1);
				ev.putBoolean("done", true);
				add(mem(be, sp.getUUID()), "wt", 3);
				give(sp, new ItemStack(Items.EMERALD, 3 + sl.random.nextInt(3)));
				Spots s = spots(sl, be);
				candles(sl, s, true);
				shutters(sl, s, true);
				if (w != null) {
					w.rest = 0;
					voice(sl, w, 24, "Ну... раз гість просить. Заходь, Мокрино. Та й ступу ту я тобі віддам. Колись.");
				}
				ForestStory.show(sp, g, kn, "Хм. Розумний гість — рідкість. Ну, посидимо, кумо, згадаємо молодість... Тримай, гостю, за мир у лісі.", List.of(ForestStory.bye("На здоров'я")));
			}));
		o.add(ForestStory.bye("Мовчки зачинити віконце"));
		ForestStory.show(sp, g, kn, "А ти хто такий? Де стара? Кажи правду, бо в жабу оберну!", o);
	}

	// ================================================================== бабуся пішла з дому
	static int runaway(ServerLevel sl, HutHeartBlockEntity be, CompoundTag ev, int t, Spots s, @Nullable HutWitchEntity w) {
		if (w == null || w.isWitchForm())
			return 1;
		if (t == 5) {
			voice(sl, w, 24, pick(sl.random, "Ах ти ж стара курка! Знову мої черевики під себе закопала?!", "Хто з'їв моє тісто? Ти! Більше нікому! Ну все!"));
			sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 2F, 0.5F);
		}
		if (t == 60) {
			ambient(sl, center(be), 24, "Хата у відповідь обурено закудкудакала й тупнула ногою.");
			slam(sl, be, s);
		}
		if (t == 120) {
			voice(sl, w, 24, "Піду я від тебе! Живи сама, як така розумна!");
			doors(sl, s, true, w);
			Vec3 c = center(be);
			BlockPos spot = null;
			for (int i = 0; i < 12 && spot == null; i++) {
				double a = sl.random.nextDouble() * Math.PI * 2, r = 18 + sl.random.nextDouble() * 8;
				BlockPos g = ground(sl, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
				if (sl.getBlockState(g.below()).isSolid() && !sl.getBlockState(g.below()).liquid())
					spot = g;
			}
			if (spot == null)
				return 1;
			CompoundTag ra = new CompoundTag();
			ra.putLong("S", spot.asLong());
			ra.putLong("D", day(sl));
			ra.putUUID("W", w.getUUID());
			be.life.put("Runaway", ra);
			w.restrictTo(spot, 4);
			w.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.6);
			be.setChanged();
			return 1;
		}
		return 0;
	}

	/** Хата без господині: зачинена, сумна. */
	static void runawayHut(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		CompoundTag ra = be.life.getCompound("Runaway");
		if (!be.life.contains("Runaway"))
			return;
		if (day(sl) - ra.getLong("D") >= 2) {
			comeHome(sl, be, null);
			return;
		}
		if (sl.random.nextInt(25) == 0)
			ambient(sl, center(be), 20, pick(sl.random, "Хата сумно квокче й виглядає господиню у віконце.", "Хата сидить, понуривши стріху. Без бабусі їй самотньо.",
					"Хата раз у раз витягує шию — чи не йде бабуся стежкою?"));
	}

	static void comeHome(ServerLevel sl, HutHeartBlockEntity be, @Nullable ServerPlayer helper) {
		be.life.remove("Runaway");
		be.setChanged();
		Spots s = spots(sl, be);
		doors(sl, s, true, null);
		shutters(sl, s, true);
		for (HutWitchEntity w : sl.getEntitiesOfClass(HutWitchEntity.class, new AABB(be.getBlockPos()).inflate(48), x -> be.getBlockPos().equals(x.home()))) {
			w.setHome(be.getBlockPos());
			Vec3 c = center(be);
			w.getNavigation().moveTo(c.x, c.y, c.z, 0.6);
		}
		sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 2F, 1.3F);
		ambient(sl, center(be), 32, "Хата радісно заплескала віконницями — господиня вертається!");
		if (helper != null) {
			CompoundTag m = mem(be, helper.getUUID());
			add(m, "wt", 3);
			add(m, "ht", 2);
			give(helper, new ItemStack(Items.HONEY_BOTTLE));
			give(helper, new ItemStack(Items.EMERALD, 2 + sl.random.nextInt(2)));
		}
	}

	/** Господиня поза домом: сидить ображена на своєму місці. true — звичний тік не потрібен. */
	public static boolean witchHook(ServerLevel sl, HutWitchEntity w) {
		BlockPos home = w.home();
		if (home != null && sl.getBlockEntity(home) instanceof HutHeartBlockEntity ob && HutOutings.witchHook(sl, w, ob))
			return true;
		if (home == null || !(sl.getBlockEntity(home) instanceof HutHeartBlockEntity be) || !be.life.contains("Runaway"))
			return false;
		BlockPos spot = BlockPos.of(be.life.getCompound("Runaway").getLong("S"));
		if (w.distanceToSqr(Vec3.atBottomCenterOf(spot)) > 9) {
			if (!w.getNavigation().isInProgress())
				w.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.6);
		} else {
			w.getNavigation().stop();
			w.rest = 40;
			Player p = sl.getNearestPlayer(w, 10);
			if (p != null) {
				w.getLookControl().setLookAt(p, 30, 30);
				if (sl.random.nextInt(30) == 0)
					voice(sl, w, 10, pick(sl.random, "І не проси — не вернуся.", "Ось тут собі й житиму, під деревом. Не гірше.", "Хай тепер сама собі кашу варить, курка стара..."));
			}
		}
		return true;
	}

	public static boolean witchTalk(ServerPlayer sp, HutWitchEntity w) {
		ServerLevel sl = sp.serverLevel();
		BlockPos home = w.home();
		if (home == null || !(sl.getBlockEntity(home) instanceof HutHeartBlockEntity be) || !be.life.contains("Runaway"))
			return false;
		CompoundTag ra = be.life.getCompound("Runaway");
		String n = name(w), key = "p" + sp.getUUID().toString().substring(0, 8);
		int used = ra.getInt(key);
		if (ra.getInt("C") >= 2) {
			comeHome(sl, be, sp);
			ForestStory.show(sp, w, n, "Ну... ну гаразд. Умовив. Піду гляну, чи вона там без мене не здохла з голоду, дурна курка. Дякую тобі, дитино.",
					List.of(ForestStory.bye("Ходімо додому")));
			return true;
		}
		List<Opt> o = new ArrayList<>();
		if ((used & 1) == 0)
			o.add(new Opt("Хата за вами сумує, аж віконниці позачиняла", () -> {
				ra.putInt(key, ra.getInt(key) | 1);
				ra.putInt("C", ra.getInt("C") + 1);
				runawayReply(sp, w, be, "Сумує? ...Ото вже. Нехай посумує, їй корисно.");
			}));
		if ((used & 2) == 0)
			o.add(new Opt("Хто ж її годуватиме без вас?", () -> {
				ra.putInt(key, ra.getInt(key) | 2);
				int pr = profile(be), ch = character(be);
				boolean soft = pr == HOSPITABLE || pr == HEALER || ch == KIND || ch == OBEDIENT || ch == TIMID;
				if (soft)
					ra.putInt("C", ra.getInt("C") + 1);
				runawayReply(sp, w, be, soft ? "Ох... і правда. Вона ж сама й зерна не знайде, дурненька." : "Сама прогодується! Он які ноги — хай бігає.");
			}));
		if ((used & 4) == 0 && findGift(sp) >= 0)
			o.add(new Opt("Ось, підкріпіться з дороги", () -> {
				int slot = findGift(sp);
				if (slot >= 0)
					sp.getInventory().getItem(slot).shrink(1);
				ra.putInt(key, ra.getInt(key) | 4);
				ra.putInt("C", ra.getInt("C") + 1);
				runawayReply(sp, w, be, "Ой, дякую... Хоч хтось про бабу дбає.");
			}));
		o.add(ForestStory.bye("Не заважатиму"));
		ForestStory.show(sp, w, n, "Не вернуся я до неї! Черевики мої закопала, тісто з'їла, ще й квокче на мене! (Можна й саму хату задобрити: Shift+ПКМ по ній із зерном.)", o);
		return true;
	}

	static void runawayReply(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be, String text) {
		CompoundTag ra = be.life.getCompound("Runaway");
		if (ra.getInt("C") >= 2) {
			comeHome(sp.serverLevel(), be, sp);
			text += "|Ех... гаразд, твоя правда. Піду вже додому. Дякую, що помирив нас, дитино.";
		}
		ForestStory.show(sp, w, name(w), text, List.of(ForestStory.bye("...")));
	}

	// ================================================================== хата сіла після прогулянки: знахідка, полонений
	public static void settled(ServerLevel sl, BlockPos heart, int mode) {
		if (!(sl.getBlockEntity(heart) instanceof HutHeartBlockEntity be) || be.kind() == HutKind.BOSS || mode != HutEntity.WANDER)
			return;
		CompoundTag L = be.life;
		if (has(sl, be, FIND) && !L.contains("Find") && sl.random.nextInt(3) == 0)
			L.putInt("Find", sl.random.nextInt(4));
		int pr = profile(be), ch = character(be);
		if (has(sl, be, CAPTIVE) && !L.hasUUID("Captive") && (pr == DANGEROUS || pr == CUNNING || ch == SLY || ch == BRAWLER) && sl.random.nextInt(3) == 0) {
			Spots s = spots(sl, be);
			if (s.floor.isEmpty())
				return;
			BlockPos at = s.floor.get(sl.random.nextInt(s.floor.size()));
			Villager v = EntityType.VILLAGER.create(sl);
			if (v == null)
				return;
			v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, sl.random.nextFloat() * 360, 0);
			v.setNoAi(true);
			v.setPersistenceRequired();
			v.addTag("HutCaptive");
			int story = sl.random.nextInt(4);
			v.getPersistentData().putLong("Heart", heart.asLong());
			v.getPersistentData().putInt("Story", story);
			v.setCustomName(Component.literal(new String[] {"Степан", "Гнат", "Остап", "Олекса", "Панас", "Микита"}[sl.random.nextInt(6)] + " (полонений)"));
			sl.addFreshEntity(v);
			L.putUUID("Captive", v.getUUID());
			L.putLong("CapD", day(sl));
		}
		be.setChanged();
	}

	// ================================================================== полонений
	static final String[] CAPTIVE_STORY = {"Я лиш грибів збирав! А вона каже — по її стежці ходив, її гриби топтав. Звідки мені знати, де її стежка?",
			"Ну... взяв я в неї курку. Одну! Ну, дві. Голодний був. А хата мене як побачила — і в двері.", "Я заблукав, а хата сама мене вночі підхопила. Я й крикнути не встиг.",
			"Я... хотів її скриню обнести. Казали, там золото. Дурний був, признаю."};

	static boolean guilty(int story) {
		return story == 1 || story == 3;
	}

	@SubscribeEvent
	public static void onInteract(PlayerInteractEvent.EntityInteract e) {
		if (!(e.getTarget() instanceof Villager v) || !v.getTags().contains("HutCaptive") || !(e.getEntity() instanceof ServerPlayer sp) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND)
			return;
		e.setCanceled(true);
		e.setCancellationResult(InteractionResult.SUCCESS);
		ServerLevel sl = sp.serverLevel();
		HutHeartBlockEntity be = heartAt(sl, v.getPersistentData().getLong("Heart"));
		String n = v.getName().getString().replace(" (полонений)", "");
		int story = v.getPersistentData().getInt("Story");
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Тікай, поки вона не бачить", () -> {
			HutWitchEntity w = be == null ? null : witch(sl, be);
			if (w != null && !w.isWitchForm() && w.distanceTo(sp) < 14 && w.hasLineOfSight(sp) && w.rest <= 0) {
				add(mem(be, sp.getUUID()), "wt", -3);
				voice(sl, w, 16, "Куди?! Я все бачу! А ти, гостю, — не лізь у чужі справи!");
				ForestStory.show(sp, v, n, "Вона дивиться... Не вийде. Попроси її краще по-доброму.", List.of(ForestStory.bye("...")));
				return;
			}
			if (be != null)
				freeCaptive(sl, be, sp);
			ForestStory.show(sp, v, n, "Дякую, добра душе! Біжу — і не озираюсь!", List.of(ForestStory.bye("Біжи")));
		}));
		o.add(new Opt("Піду поговорю з господинею", () -> ForestStory.show(sp, v, n, "Поговори... Тільки обережно, бо й тебе тут залишить.", List.of(ForestStory.bye("Гаразд")))));
		ForestStory.show(sp, v, n, "Ой, людино добра! Визволи мене! " + CAPTIVE_STORY[story], o);
	}

	static void captiveWitch(ServerPlayer sp, HutWitchEntity w, HutHeartBlockEntity be) {
		ServerLevel sl = sp.serverLevel();
		Villager v = be.life.hasUUID("Captive") && sl.getEntity(be.life.getUUID("Captive")) instanceof Villager x ? x : null;
		if (v == null) {
			be.life.remove("Captive");
			back(sp, w, be, "Який ще чоловік? Нема тут нікого. Привиділось тобі.");
			return;
		}
		int story = v.getPersistentData().getInt("Story");
		CompoundTag m = mem(be, sp.getUUID());
		String n = name(w);
		List<Opt> o = new ArrayList<>();
		o.add(new Opt("Відпустіть його — ось викуп (3 смарагди)", () -> {
			if (count(sp, Items.EMERALD) < 3) {
				ForestStory.show(sp, w, n, "Викуп — то коли є чим платити.", List.of(ForestStory.bye("...")));
				return;
			}
			take(sp, Items.EMERALD, 3);
			freeCaptive(sl, be, sp);
			ForestStory.show(sp, w, n, "Ну, забирай свого гриба. Мені він однаково тільки їсти просить.", List.of(ForestStory.bye("Дякую")));
		}));
		o.add(new Opt("Я відроблю за нього", () -> giveTrial(sp, w, be, m, true)));
		o.add(new Opt("Він ні в чому не винен!", () -> {
			if (!guilty(story) && m.getInt("wt") >= 0) {
				freeCaptive(sl, be, sp);
				ForestStory.show(sp, w, n, "Не винен, кажеш? ...Може, й так. Хата його вночі сама притягла, а я й не розпитала. Хай іде.", List.of(ForestStory.bye("Дякую")));
			} else {
				add(m, "wt", -1);
				ForestStory.show(sp, w, n, guilty(story) ? "Не винен? А кури мої хто? А скриня? Мовчи вже, заступнику." : "Тобі я не вірю. Іди собі.", List.of(ForestStory.bye("...")));
			}
		}));
		if (guilty(story))
			o.add(new Opt("Він зізнався, що завинив. Може, досить з нього?", () -> {
				add(m, "wt", 1);
				be.life.putLong("CapD", day(sl) - 2);
				ForestStory.show(sp, w, n, "Ну хоч ти чесний. Гаразд — хай до ранку посидить, подумає, а тоді відпущу.", List.of(ForestStory.bye("Справедливо")));
			}));
		o.add(ForestStory.bye("Нічого"));
		ForestStory.show(sp, w, n, guilty(story) ? "Злодюжка це. Хай посидить, подумає над своєю поведінкою." : "Хата вночі притягла. Нехай посидить, поки я вирішу, що з ним робити.", o);
	}

	static void freeCaptive(ServerLevel sl, HutHeartBlockEntity be, @Nullable ServerPlayer helper) {
		Villager v = be.life.hasUUID("Captive") && sl.getEntity(be.life.getUUID("Captive")) instanceof Villager x ? x : null;
		be.life.remove("Captive");
		be.setChanged();
		if (v == null)
			return;
		release(sl, v, center(be));
		if (helper != null)
			helper.sendSystemMessage(Component.literal("§7Полонений вибрався з хати й щодуху побіг геть."));
	}

	static void release(ServerLevel sl, Villager v, Vec3 from) {
		v.removeTag("HutCaptive");
		v.addTag("HutFreed");
		v.setNoAi(false);
		v.setCustomName(Component.literal(v.getName().getString().replace(" (полонений)", "")));
		Vec3 d = v.position().subtract(from).multiply(1, 0, 1);
		d = d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize();
		Vec3 to = v.position().add(d.scale(30));
		v.getNavigation().moveTo(to.x, sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) to.x, (int) to.z), to.z, 0.7);
	}

	@SubscribeEvent
	public static void onLiving(LivingEvent.LivingTickEvent e) {
		if (!(e.getEntity() instanceof Villager v) || v.tickCount % 40 != 0 || !(v.level() instanceof ServerLevel sl) || v.getTags().isEmpty())
			return;
		if (v.getTags().contains("HutCaptive")) {
			HutHeartBlockEntity be = heartAt(sl, v.getPersistentData().getLong("Heart"));
			if (be == null && sl.isLoaded(BlockPos.of(v.getPersistentData().getLong("Heart"))))
				release(sl, v, v.position()); // хата пішла без нього
			else if (be != null && (day(sl) - be.life.getLong("CapD") >= 3 || !v.getUUID().equals(be.life.hasUUID("Captive") ? be.life.getUUID("Captive") : null))) {
				be.life.remove("Captive");
				release(sl, v, center(be));
			}
		} else if (v.getTags().contains("HutFreed")) {
			if (sl.getNearestPlayer(v, 28) == null)
				v.discard();
			else if (!v.getNavigation().isInProgress() && sl.random.nextInt(3) == 0) {
				Vec3 to = v.position().add((sl.random.nextDouble() - 0.5) * 30, 0, (sl.random.nextDouble() - 0.5) * 30);
				v.getNavigation().moveTo(to.x, v.getY(), to.z, 0.7);
			}
		}
	}
}
