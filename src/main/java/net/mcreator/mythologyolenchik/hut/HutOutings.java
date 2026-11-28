package net.mcreator.mythologyolenchik.hut;

import org.joml.Vector3f;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;

import net.mcreator.mythologyolenchik.forest.ForestStory.Opt;
import net.mcreator.mythologyolenchik.forest.ForestStory;

import javax.annotation.Nullable;

import java.util.List;
import java.util.ArrayList;

import static net.mcreator.mythologyolenchik.hut.HutLife.*;

/**
 * Хата поза домом — п'ять пригод поверх HutTales:
 * <ul>
 * <li>скрадається: гість пішов, а хата нишком іде за ним і завмирає, щойно він обернеться (гра в наздоганялки);</li>
 * <li>зникла бабуся: пішла по трави, поки нікого не було, і заплуталась у лісовому павутинні; від ґанку — сліди й
 * загублені квіти; знайди, визволи й відведи додому;</li>
 * <li>веде друга: знайомому чи другові хата показує свою лісову знахідку;</li>
 * <li>переїзд: засиділась — бабуся прощається, хата встає й іде на нове місце;</li>
 * <li>вужі: надвечір з-під хати виповзає хатній вуж; почастуй молоком.</li>
 * </ul>
 * Стан — у be.life: "Go" (хата встане, щойно бабуся зайде), "Gone" (бабусі нема вдома), дні останніх пригод.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HutOutings {
	private HutOutings() {
	}

	static final int STALK = 1, GONE = 256, FRIEND = 512, MOVE = 16384, SNAKES = 65536;
	static final int[] BITS = {STALK, GONE, FRIEND, MOVE, SNAKES};

	static boolean friendly(int rec) {
		return rec == PEACEFUL || rec == KNOWN || rec == FRIEND;
	}

	// ================================================================== тік (раз на секунду, коли гість поруч)
	/** true — хата встала (серця вже нема). */
	static boolean tick(ServerLevel sl, HutHeartBlockEntity be, Spots s, @Nullable HutWitchEntity w) {
		CompoundTag L = be.life;
		if (!L.contains("Since")) {
			L.putLong("Since", day(sl));
			be.setChanged();
		}
		if (L.contains("Go"))
			return goTick(sl, be, w);
		goneHut(sl, be, s);
		snakes(sl, be, s);
		if (L.contains("Run") || L.contains("Runaway") || L.contains("Lock") || L.contains("Gone") || L.hasUUID("Captive") || sl.getGameTime() < L.getLong("EvCd"))
			return false;
		if (stalk(sl, be))
			return true;
		lead(sl, be, w);
		move(sl, be, w);
		return goneStart(sl, be, w); // бабуся пішла — решта тіку її вже не бачить
	}

	/** Хата встане, щойно бабуся зайде в неї (щоб не лишилась надворі без дому). */
	static void goLater(HutHeartBlockEntity be, ServerLevel sl, int mode, @Nullable Player p, @Nullable BlockPos to) {
		CompoundTag go = new CompoundTag();
		go.putInt("M", mode);
		go.putLong("T", sl.getGameTime());
		if (p != null)
			go.putUUID("P", p.getUUID());
		if (to != null)
			go.putLong("S", to.asLong());
		be.life.put("Go", go);
		be.setChanged();
	}

	static boolean goTick(ServerLevel sl, HutHeartBlockEntity be, @Nullable HutWitchEntity w) {
		CompoundTag go = be.life.getCompound("Go");
		boolean late = sl.getGameTime() > go.getLong("T") + 400;
		if (w != null && !inside(sl, be, w) && !late)
			return false; // бабуся ще йде до хати (див. witchHook)
		be.life.remove("Go");
		be.setChanged();
		Player p = go.hasUUID("P") ? sl.getPlayerByUUID(go.getUUID("P")) : null;
		int mode = go.getInt("M");
		if (mode == HutEntity.LEAD && p == null)
			return false;
		HutEntity h = HutEntity.wake(sl, be.getBlockPos(), mode, p);
		if (h != null && go.contains("S"))
			h.guide(BlockPos.of(go.getLong("S")));
		return h != null;
	}

	@Nullable
	static BlockPos findSite(ServerLevel sl, Vec3 c, double min, double max) {
		for (int i = 0; i < 30; i++) {
			double a = sl.random.nextDouble() * Math.PI * 2, r = min + sl.random.nextDouble() * (max - min);
			BlockPos g = HutTales.ground(sl, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
			BlockState under = sl.getBlockState(g.below());
			if (!sl.isLoaded(g) || !under.isSolid() || !under.getFluidState().isEmpty() || !sl.getFluidState(g).isEmpty() || under.is(BlockTags.LEAVES))
				continue;
			if (Math.abs(g.getY() - c.y) > 14)
				continue;
			return g;
		}
		return null;
	}

	static void witchSay(ServerLevel sl, HutEntity hut, double r, String line) {
		List<HutWitchEntity> ws = hut.riders();
		if (ws.isEmpty())
			return;
		HutWitchEntity w = ws.get(0);
		for (ServerPlayer p : sl.players())
			if (p.distanceToSqr(hut) < r * r)
				p.sendSystemMessage(Component.literal("§5" + w.getName().getString() + " §7(з вікна): «" + line + "»"));
		w.laugh();
	}

	static void drop(ServerLevel sl, Vec3 at, ItemStack st) {
		ItemEntity it = new ItemEntity(sl, at.x, at.y + 0.3, at.z, st);
		it.setDeltaMovement((sl.random.nextDouble() - 0.5) * 0.15, 0.25, (sl.random.nextDouble() - 0.5) * 0.15);
		it.setDefaultPickUpDelay();
		sl.addFreshEntity(it);
	}

	// ================================================================== скрадається
	static boolean stalk(ServerLevel sl, HutHeartBlockEntity be) {
		if (!HutTales.has(sl, be, STALK) || sl.random.nextInt(240) != 0)
			return false;
		CompoundTag L = be.life;
		if (L.contains("StkD") && day(sl) - L.getLong("StkD") < 3)
			return false;
		int ch = character(be);
		if (ch == TIMID || ch == OBEDIENT)
			return false; // ці в наздоганялки не граються
		Vec3 c = center(be);
		for (ServerPlayer p : sl.players()) {
			if (p.isSpectator() || p.isCreative())
				continue;
			double d = Math.sqrt(p.distanceToSqr(c));
			if (d < 18 || d > 36)
				continue;
			Vec3 away = p.position().subtract(c).multiply(1, 0, 1).normalize();
			Vec3 look = p.getViewVector(1F);
			if (look.x * away.x + look.z * away.z < 0.6)
				continue; // має йти від хати, спиною до неї
			if (!friendly(rec(mem(be, p.getUUID()))))
				continue;
			L.putLong("StkD", day(sl));
			L.putLong("EvCd", sl.getGameTime() + 6000);
			be.setChanged();
			return HutEntity.wake(sl, be.getBlockPos(), HutEntity.STALK, p, true) != null;
		}
		return false;
	}

	public static void stalkCaught(ServerLevel sl, HutEntity hut, Player p, int n) {
		if (p instanceof ServerPlayer sp)
			sp.displayClientMessage(Component.literal("§7" + switch (n) {
				case 1 -> "Ви обернулися — хата завмерла посеред стежки, ніби завжди тут і стояла.";
				case 2 -> "Знову стоїть як укопана... і, здається, ближче, ніж була.";
				default -> "Хата присіла й винувато відвела віконниці: спіймана!";
			}), true);
		witchSay(sl, hut, 28, switch (n) {
			case 1 -> pick(sl.random, "Тихіше, хатко, тихіше... Ой, він дивиться!", "Цить! Стій і не дихай!");
			case 2 -> pick(sl.random, "Хі-хі! Ну, хатко, ще разок спробуй!", "Та не тупочи ж ти так, бо почує!");
			default -> "Знайшов, знайшов! Не гнівайся, дитино, — вона в нас наздоганялки любить. Ходім, хатко, додому.";
		});
	}

	public static void stalkEnd(ServerLevel sl, HutEntity hut, @Nullable Player p, int caught) {
		if (p instanceof ServerPlayer sp && sp.distanceToSqr(hut) < 48 * 48)
			sp.displayClientMessage(Component.literal(caught >= 3 ? "§7Хата задоволено квокнула й почимчикувала додому."
					: caught == 0 ? "§7Позаду щось рипнуло... Ви озирнулися — лише ліс та далекий стукіт пташиних ніг." : "§7Хата, видно, награлась — розвернулась і пішла додому."),
					true);
		if (caught >= 3) {
			drop(sl, hut.position().add(0, hut.kind().legHeight() * 0.5, 0), new ItemStack(Items.EGG)); // на радощах знесла яйце
			sl.playSound(null, hut.getX(), hut.getY(), hut.getZ(), SoundEvents.CHICKEN_EGG, SoundSource.NEUTRAL, 1.5F, 0.6F);
		}
	}

	// ================================================================== веде друга до знахідки
	static void lead(ServerLevel sl, HutHeartBlockEntity be, @Nullable HutWitchEntity w) {
		if (!HutTales.has(sl, be, FRIEND) || w == null || w.isWitchForm() || w.getTradingPlayer() != null || sl.isNight() || sl.random.nextInt(200) != 0)
			return;
		CompoundTag L = be.life;
		if (L.contains("LdD") && day(sl) - L.getLong("LdD") < 4)
			return;
		ServerPlayer p = null;
		for (ServerPlayer q : sl.players()) {
			int r = q.isSpectator() || q.distanceToSqr(w) > 64 ? -1 : rec(mem(be, q.getUUID()));
			if (r == FRIEND || r == KNOWN && sl.random.nextInt(3) == 0) {
				p = q;
				break;
			}
		}
		if (p == null)
			return;
		BlockPos site = findSite(sl, center(be), 32, 56);
		if (site == null)
			return;
		L.putLong("LdD", day(sl));
		L.putLong("EvCd", sl.getGameTime() + 3000);
		be.setChanged();
		ServerPlayer fp = p;
		BlockPos heart = be.getBlockPos();
		sound(sl, heart, SoundEvents.CHICKEN_AMBIENT, 2F, 0.7F);
		ForestStory.show(p, w, HutTales.name(w),
				"Глянь-но, дитино, хатка моя аж тупцює — щось надумала. Вона як знайде щось у лісі, то не заспокоїться, доки комусь не покаже."
						+ "|А тебе вона, бач, уподобала. Іди за нею, якщо хочеш, — тільки не відставай, бо вона в мене нетерпляча.",
				List.of(new Opt("Ходімо, подивимось", () -> {
					if (sl.getBlockEntity(heart) instanceof HutHeartBlockEntity b2 && !b2.life.contains("Run") && !b2.life.contains("Go"))
						goLater(b2, sl, HutEntity.LEAD, fp, site);
				}), ForestStory.bye("Іншим разом")));
	}

	public static void ledArrived(ServerLevel sl, HutEntity hut, Player p, BlockPos at) {
		BlockPos g = HutTales.ground(sl, at.getX() + 0.5, at.getZ() + 0.5);
		Vec3 v = Vec3.atBottomCenterOf(g);
		BlockState under = sl.getBlockState(g.below());
		sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under.isAir() ? Blocks.DIRT.defaultBlockState() : under), v.x, v.y + 0.1, v.z, 50, 0.8, 0.1, 0.8,
				0.15);
		sl.playSound(null, g, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.NEUTRAL, 1.6F, 0.8F);
		sl.playSound(null, g, SoundEvents.GRAVEL_BREAK, SoundSource.NEUTRAL, 1.2F, 0.7F);
		if (under.is(Blocks.GRASS_BLOCK) || under.is(Blocks.DIRT) || under.is(Blocks.PODZOL) || under.is(Blocks.MYCELIUM))
			sl.setBlock(g.below(), Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_ALL); // ямка, де гребла
		List<ItemStack> loot = new ArrayList<>();
		String text;
		switch (sl.random.nextInt(4)) {
			case 0 -> {
				text = "Хата вигребла з-під коріння старий глечик — а в ньому позеленілі монети й кілька смарагдів!";
				loot.add(new ItemStack(Items.EMERALD, 3 + sl.random.nextInt(3)));
				loot.add(new ItemStack(Items.GOLD_NUGGET, 4 + sl.random.nextInt(6)));
				loot.add(new ItemStack(Items.FLOWER_POT));
			}
			case 1 -> {
				text = "Під мохом — жменька аметистів, наче хтось колись сховав і забув.";
				loot.add(new ItemStack(Items.AMETHYST_SHARD, 3 + sl.random.nextInt(4)));
				loot.add(new ItemStack(Items.GLOW_BERRIES, 4));
			}
			case 2 -> {
				text = "Хата гордо тицяє ґанком у грибне місце — та ще й вигребла чиюсь іржаву сокиру.";
				loot.add(new ItemStack(Items.BROWN_MUSHROOM, 4 + sl.random.nextInt(4)));
				loot.add(new ItemStack(Items.RED_MUSHROOM, 2));
				ItemStack axe = new ItemStack(Items.IRON_AXE);
				axe.setDamageValue(axe.getMaxDamage() / 2 + sl.random.nextInt(axe.getMaxDamage() / 3));
				loot.add(axe);
			}
			default -> {
				text = "Під кущем — бабусин кошик, загублений ще торік! А в ньому мед і сушені ягоди.";
				loot.add(new ItemStack(Items.HONEY_BOTTLE, 2));
				loot.add(new ItemStack(Items.SWEET_BERRIES, 8));
				loot.add(new ItemStack(Items.EMERALD, 2));
			}
		}
		for (ItemStack st : loot)
			drop(sl, v, st);
		if (p instanceof ServerPlayer sp)
			sp.sendSystemMessage(Component.literal("§7" + text));
		witchSay(sl, hut, 28, pick(sl.random, "Ось воно! Бери, дитино, — то хатка тобі показала, бо любить.", "Бачиш? Казала ж — не дарма вона тупцювала!",
				"Ну, хатко, розумниця! А тепер — додому, бо в мене тісто підходить."));
		sl.playSound(null, hut.getX(), hut.getY(), hut.getZ(), SoundEvents.CHICKEN_AMBIENT, SoundSource.NEUTRAL, 2.0F, 0.8F);
	}

	// ================================================================== переїзд із прощанням
	static void move(ServerLevel sl, HutHeartBlockEntity be, @Nullable HutWitchEntity w) {
		if (!HutTales.has(sl, be, MOVE) || w == null || w.isWitchForm() || w.getTradingPlayer() != null || sl.isNight() || sl.random.nextInt(500) != 0)
			return;
		CompoundTag L = be.life;
		if (day(sl) - L.getLong("Since") < 7)
			return;
		ServerPlayer p = null;
		for (ServerPlayer q : sl.players()) {
			int r = q.isSpectator() || q.distanceToSqr(w) > 100 ? -1 : rec(mem(be, q.getUUID()));
			if (r == KNOWN || r == FRIEND) {
				p = q;
				break;
			}
		}
		if (p == null)
			return;
		L.putLong("EvCd", sl.getGameTime() + 6000);
		be.setChanged();
		BlockPos heart = be.getBlockPos();
		ServerPlayer fp = p;
		String why = pick(sl.random, "Земля тут під нею втомилась — каже, ноги мерзнуть.", "Кроти під нею завелися, лоскочуть — вона й спати не може.",
				"Ліс тут порідшав, сонце у вікна пече, а вона того не любить.", "Засиділась, каже. Хата ж на ногах для того, щоб ходити.");
		ForestStory.show(p, w, HutTales.name(w), "Ох, дитино, добре, що ти тут. Попрощатись хочу.|@Попрощатись? Чому?|" + why
				+ " Підемо ми звідси — недалеко, та на інше місце.|Не журись. Хата пам'ятає, хто до неї добрий: де б не сіла — знайдеш, і двері тобі відчинить.",
				List.of(new Opt("Щасливої дороги, бабусю", () -> farewell(fp, heart, false)), new Opt("А може, лишитесь?", () -> farewell(fp, heart, true))));
	}

	static void farewell(ServerPlayer sp, BlockPos heart, boolean ask) {
		ServerLevel sl = sp.serverLevel();
		if (!(sl.getBlockEntity(heart) instanceof HutHeartBlockEntity be) || be.life.contains("Run") || be.life.contains("Go"))
			return;
		HutWitchEntity w = witch(sl, be);
		CompoundTag m = mem(be, sp.getUUID());
		be.life.putLong("Since", day(sl));
		be.setChanged();
		if (ask && rec(m) == FRIEND && sl.random.nextBoolean()) {
			if (w != null)
				ForestStory.show(sp, w, HutTales.name(w), "Ну... хіба ще трохи поживемо. Заради тебе, дитино. Чуєш, хатко? Сиди вже.", List.of(ForestStory.bye("Дякую!")));
			ambient(sl, center(be), 20, "Хата невдоволено квокнула, але вмостилася назад.");
			return;
		}
		if (w != null)
			voice(sl, w, 20, ask ? "Ні, дитино, вирішено вже. Ось тобі на згадку — і бувай здоровий!" : "І тобі здоров'я. Ось, на згадку від баби.");
		give(sp, new ItemStack(Items.HONEY_BOTTLE));
		give(sp, new ItemStack(Items.BREAD, 2));
		add(m, "wt", 1);
		ambient(sl, center(be), 32, "Хата помахала віконницями на прощання. Бабуся зайшла до неї — зараз рушать.");
		goLater(be, sl, HutEntity.RELOCATE, null, null);
	}

	// ================================================================== зникла бабуся
	static boolean goneStart(ServerLevel sl, HutHeartBlockEntity be, @Nullable HutWitchEntity w) {
		if (!HutTales.has(sl, be, GONE) || w == null || w.isWitchForm() || w.getTradingPlayer() != null || !inside(sl, be, w) || sl.isNight()
				|| sl.random.nextInt(600) != 0)
			return false;
		CompoundTag L = be.life;
		if (L.contains("GnD") && day(sl) - L.getLong("GnD") < 6)
			return false;
		Vec3 c = center(be);
		if (sl.getNearestPlayer(c.x, c.y, c.z, 30, e -> !e.isSpectator()) != null)
			return false; // пішла, коли нікого не було поруч
		BlockPos site = findSite(sl, c, 40, 64);
		if (site == null)
			return false;
		CompoundTag g = new CompoundTag();
		CompoundTag wt = new CompoundTag();
		w.saveWithoutId(wt);
		g.put("W", wt);
		g.putLong("S", site.asLong());
		g.putLong("D", day(sl));
		L.put("Gone", g);
		L.putLong("GnD", day(sl));
		be.setChanged();
		w.discard(); // у хаті за стінами — ніхто не бачив, як пішла
		crumbs(sl, c, Vec3.atBottomCenterOf(site));
		return true;
	}

	/** Загублені з кошика квіти вздовж її дороги. */
	static void crumbs(ServerLevel sl, Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		double len = d.horizontalDistance();
		Block[] fl = {Blocks.CORNFLOWER, Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.DANDELION, Blocks.AZURE_BLUET};
		for (double t = 9; t < len - 4; t += 8 + sl.random.nextDouble() * 4) {
			Vec3 p = from.add(d.scale(t / len));
			BlockPos g = HutTales.ground(sl, p.x + sl.random.nextDouble() * 2 - 1, p.z + sl.random.nextDouble() * 2 - 1);
			BlockState under = sl.getBlockState(g.below());
			if ((sl.getBlockState(g).isAir() || sl.getBlockState(g).is(Blocks.GRASS)) && under.is(BlockTags.DIRT))
				sl.setBlock(g, fl[sl.random.nextInt(fl.length)].defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	/** Хата без бабусі: тривожиться, кличе шукати; задовго — бабуся вертається сама. */
	static void goneHut(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		CompoundTag L = be.life;
		if (!L.contains("Gone"))
			return;
		CompoundTag g = L.getCompound("Gone");
		Vec3 c = center(be);
		int st = g.getInt("St");
		if (st == 0)
			for (ServerPlayer sp : sl.players()) {
				if (sp.isSpectator() || sp.distanceToSqr(c) > 14 * 14)
					continue;
				String k = "a" + sp.getUUID().toString().substring(0, 8);
				if (!g.getBoolean(k)) {
					g.putBoolean(k, true);
					be.setChanged();
					doors(sl, s, true, null);
					sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_HURT, 2F, 0.5F);
					sp.sendSystemMessage(Component.literal(
							"§7Хата метушиться й тривожно квокче. Двері навстіж, у печі холодно — бабусі ніде нема. Від ґанку в ліс тягнуться ледь помітні сліди постолів..."));
				} else if (sl.random.nextInt(14) == 0)
					sp.displayClientMessage(Component.literal("§7" + pick(sl.random, "Хата витягує шию в бік лісу — туди, куди пішла господиня.",
							"Хата тупцює й квокче: шукай, мовляв, шукай!", "Хата раз у раз прислухається до лісу.")), true);
			}
		if (day(sl) - g.getLong("D") >= 3)
			goneGiveUp(sl, be, g, s);
	}

	/** Ніхто не знайшов — бабуся сама прибилась додому (непомітно: поки ніхто не дивиться). */
	static void goneGiveUp(ServerLevel sl, HutHeartBlockEntity be, CompoundTag g, Spots s) {
		Vec3 c = center(be);
		if (g.hasUUID("U")) {
			Entity old = sl.getEntity(g.getUUID("U"));
			if (old != null) {
				if (sl.getNearestPlayer(old, 32) != null)
					return;
				old.discard();
			}
		}
		if (sl.getNearestPlayer(c.x, c.y, c.z, 14, e -> !e.isSpectator()) != null || s.floor.isEmpty())
			return;
		BlockPos at = s.floor.get(sl.random.nextInt(s.floor.size()));
		HutWitchEntity w = respawn(sl, be, g.getCompound("W"), Vec3.atBottomCenterOf(at));
		be.life.remove("Gone");
		be.setChanged();
		if (w != null)
			w.rest = 600; // натомилась
	}

	@Nullable
	static HutWitchEntity respawn(ServerLevel sl, HutHeartBlockEntity be, CompoundTag wt, Vec3 at) {
		HutWitchEntity w = HutContent.witch.create(sl);
		if (w == null)
			return null;
		w.load(wt);
		w.moveTo(at.x, at.y, at.z, sl.random.nextFloat() * 360F, 0);
		w.setDeltaMovement(Vec3.ZERO);
		w.setHome(be.getBlockPos());
		sl.addFreshEntity(w);
		return w;
	}

	/** Сліди постолів від хати до бабусі — тільки тому, хто на сліді, і лише на кілька кроків уперед. */
	@SubscribeEvent
	public static void onPlayer(TickEvent.PlayerTickEvent e) {
		if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp) || sp.tickCount % 20 != 11 || sp.isSpectator())
			return;
		ServerLevel sl = sp.serverLevel();
		for (HutHeartBlockEntity be : new ArrayList<>(HutHeartBlockEntity.LOADED)) {
			if (be.isRemoved() || be.getLevel() != sl || !be.life.contains("Gone"))
				continue;
			CompoundTag g = be.life.getCompound("Gone");
			if (g.getInt("St") != 0)
				continue;
			Vec3 h = center(be), site = Vec3.atBottomCenterOf(BlockPos.of(g.getLong("S")));
			if (sp.distanceToSqr(h) > 110 * 110)
				continue;
			trail(sl, sp, be, g, h, site);
			findHer(sl, sp, be, g, site);
		}
	}

	static void trail(ServerLevel sl, ServerPlayer sp, HutHeartBlockEntity be, CompoundTag g, Vec3 h, Vec3 site) {
		Vec3 d = site.subtract(h).multiply(1, 0, 1);
		double len = d.length();
		if (len < 1)
			return;
		Vec3 dir = d.scale(1 / len), side = new Vec3(-dir.z, 0, dir.x);
		Vec3 rel = sp.position().subtract(h);
		double t = Mth.clamp(rel.x * dir.x + rel.z * dir.z, 0, len);
		double off = Math.abs(rel.x * side.x + rel.z * side.z);
		if (off > 12 || t > len - 2)
			return;
		String k = "t" + sp.getUUID().toString().substring(0, 8);
		if (!g.getBoolean(k) && t > 4) {
			g.putBoolean(k, true);
			be.setChanged();
			sp.displayClientMessage(Component.literal("§7На землі — сліди постолів і загублені квіти. Бабуся пішла цією дорогою."), true);
		}
		DustParticleOptions mud = new DustParticleOptions(new Vector3f(0.32F, 0.23F, 0.14F), 1.0F);
		long seed = be.getBlockPos().asLong();
		for (double u = Math.max(3, t - 2); u < Math.min(len - 1, t + 14); u += 1.4) {
			int step = (int) (u / 1.4);
			double wig = Math.sin(u * 0.21 + seed % 7) * 1.4 + Math.sin(u * 0.07 + seed % 5) * 2.0; // стежка петляє
			double lr = (step & 1) == 0 ? 0.22 : -0.22;
			double x = h.x + dir.x * u + side.x * (wig + lr), z = h.z + dir.z * u + side.z * (wig + lr);
			int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
			sl.sendParticles(sp, mud, false, x, y + 0.06, z, 2, 0.04, 0, 0.06, 0);
		}
	}

	static void findHer(ServerLevel sl, ServerPlayer sp, HutHeartBlockEntity be, CompoundTag g, Vec3 site) {
		double d = Math.sqrt(sp.distanceToSqr(site));
		if (d > 40)
			return;
		Vec3 eye = sp.getEyePosition(), to = site.add(0, 1, 0).subtract(eye);
		boolean looking = sp.getViewVector(1F).dot(to.normalize()) > 0.3;
		boolean hidden = sl.clip(new ClipContext(eye, site.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getType() != HitResult.Type.MISS;
		if (looking && !hidden && d > 6)
			return; // з'являтися просто на очах не будемо
		BlockPos at = BlockPos.containing(site);
		HutWitchEntity w = respawn(sl, be, g.getCompound("W"), site);
		if (w == null)
			return;
		w.restrictTo(at, 1);
		w.rest = 100;
		w.getPersistentData().putBoolean("HutGone", true);
		for (BlockPos p : new BlockPos[] {at, at.above()})
			if (sl.getBlockState(p).canBeReplaced())
				sl.setBlock(p, Blocks.COBWEB.defaultBlockState(), Block.UPDATE_ALL);
		g.putInt("St", 1);
		g.putUUID("U", w.getUUID());
		be.setChanged();
	}

	/** Бабуся поза хатою під час пригоди. true — звичний розпорядок не потрібен. */
	static boolean witchHook(ServerLevel sl, HutWitchEntity w, HutHeartBlockEntity be) {
		CompoundTag L = be.life;
		if (L.contains("Go")) { // хата зараз рушить — бабуся поспішає всередину
			Vec3 c = center(be);
			if (!inside(sl, be, w) && !w.getNavigation().isInProgress())
				w.getNavigation().moveTo(c.x, c.y, c.z, 0.7);
			w.rest = 30;
			return true;
		}
		if (!L.contains("Gone")) {
			w.getPersistentData().remove("HutGone");
			return false;
		}
		CompoundTag g = L.getCompound("Gone");
		if (!g.hasUUID("U") || !w.getUUID().equals(g.getUUID("U")))
			return false;
		BlockPos site = BlockPos.of(g.getLong("S"));
		int st = g.getInt("St");
		if (st == 1) {
			w.getNavigation().stop();
			w.restrictTo(site, 1);
			w.rest = 40;
			Player p = sl.getNearestPlayer(w, 24);
			boolean webbed = sl.getBlockState(site).is(Blocks.COBWEB) || sl.getBlockState(site.above()).is(Blocks.COBWEB);
			if (!webbed) {
				g.putInt("St", 2);
				if (p != null)
					g.putUUID("H", p.getUUID());
				be.setChanged();
				voice(sl, w, 16, "Ох... ох, дякую, дитино! Пішла я по трави, та й забрела, а тут павутиння — ні туди, ні сюди. Проведи бабу додому, бо очі вже не ті.");
				sl.playSound(null, w.getX(), w.getY(), w.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8F, 1.2F);
				return true;
			}
			if (p != null) {
				w.getLookControl().setLookAt(p, 30F, 30F);
				if (sl.random.nextInt(8) == 0)
					voice(sl, w, 24, pick(sl.random, "Ой, рятуйте! Хто там? Заплуталась я!", "Агов! Допоможіть бабі — павутиння, як мотузки!",
							"Ой, лишенько, і руки не підняти... Розріж його, дитино!"));
			} else if (sl.random.nextInt(20) == 0)
				sl.playSound(null, w.getX(), w.getY(), w.getZ(), SoundEvents.VILLAGER_HURT, SoundSource.NEUTRAL, 0.7F, 1.3F);
			return true;
		}
		if (st == 2) {
			Player h = g.hasUUID("H") ? sl.getPlayerByUUID(g.getUUID("H")) : null;
			if (h == null || h.distanceToSqr(w) > 48 * 48)
				h = sl.getNearestPlayer(w, 24);
			Vec3 c = center(be);
			if (w.distanceToSqr(c) < 10 * 10) {
				goneHome(sl, be, w, h instanceof ServerPlayer sp ? sp : null);
				return false;
			}
			w.rest = 40;
			if (h == null) {
				w.getNavigation().stop();
				if (sl.random.nextInt(30) == 0)
					voice(sl, w, 24, "Агов! Де ж ти, дитино? Сама я дороги не знайду...");
				return true;
			}
			w.restrictTo(h.blockPosition(), 6);
			double d = w.distanceToSqr(h);
			if (d > 3.5 * 3.5)
				w.getNavigation().moveTo(h, d > 12 * 12 ? 0.8 : 0.6);
			else {
				w.getNavigation().stop();
				w.getLookControl().setLookAt(h, 30F, 30F);
			}
			if (sl.random.nextInt(25) == 0)
				voice(sl, w, 12, pick(sl.random, "Не біжи так, дитино, баба за тобою не встигне.", "Ой, ноги мої, ноги...",
						"Оце ж я забрела! А хата, мабуть, уся вже знервувалась.", "Наступного разу по трави — тільки з тобою."));
			return true;
		}
		return false;
	}

	static void goneHome(ServerLevel sl, HutHeartBlockEntity be, HutWitchEntity w, @Nullable ServerPlayer sp) {
		be.life.remove("Gone");
		be.setChanged();
		w.setHome(be.getBlockPos());
		w.getPersistentData().remove("HutGone");
		Vec3 c = center(be);
		w.getNavigation().moveTo(c.x, c.y, c.z, 0.6);
		Spots s = spots(sl, be);
		doors(sl, s, true, null);
		shutters(sl, s, true);
		sound(sl, be.getBlockPos(), SoundEvents.CHICKEN_AMBIENT, 2F, 1.3F);
		ambient(sl, c, 32, "Хата аж підскочила й радісно закудкудакала — господиня вдома!");
		if (sp == null)
			return;
		CompoundTag m = mem(be, sp.getUUID());
		add(m, "wt", 4);
		add(m, "ht", 2);
		give(sp, new ItemStack(Items.EMERALD, 3 + sl.random.nextInt(3)));
		give(sp, new ItemStack(Items.HONEY_BOTTLE));
		ForestStory.show(sp, w, HutTales.name(w), "Ну от і вдома. Спасибі тобі, дитино, що не лишив стару в лісі.|Візьми ось — і знай: у цій хаті тобі завжди рада.",
				List.of(ForestStory.bye("На здоров'я, бабусю")));
	}

	// ================================================================== хатні вужі
	static void snakes(ServerLevel sl, HutHeartBlockEntity be, Spots s) {
		if (!HutTales.has(sl, be, SNAKES))
			return;
		long t = sl.getDayTime() % 24000;
		if (t < 11500 || t > 14500 || sl.isRaining() || sl.random.nextInt(40) != 0)
			return;
		CompoundTag L = be.life;
		if (L.getLong("SnD") == day(sl) + 1)
			return; // сьогодні вже виповзав
		if (!sl.getEntitiesOfClass(HutSnakeEntity.class, hutBox(be).inflate(24), x -> be.getBlockPos().equals(x.home())).isEmpty())
			return;
		Vec3 at = HutTales.porch(sl, be, s);
		for (ServerPlayer p : sl.players())
			if (p.distanceToSqr(at) < 24 * 24 && p.getViewVector(1F).dot(at.subtract(p.getEyePosition()).normalize()) > 0.5)
				return; // виповзе, коли ніхто не дивиться
		L.putLong("SnD", day(sl) + 1);
		be.setChanged();
		int n = sl.random.nextInt(3) == 0 ? 2 : 1;
		for (int i = 0; i < n; i++) {
			HutSnakeEntity sn = HutContent.snake.create(sl);
			if (sn == null)
				return;
			BlockPos g = HutTales.ground(sl, at.x + sl.random.nextDouble() * 3 - 1.5, at.z + sl.random.nextDouble() * 3 - 1.5);
			sn.moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, sl.random.nextFloat() * 360F, 0);
			sn.setHome(be.getBlockPos());
			sl.addFreshEntity(sn);
		}
	}

	@Nullable
	static HutHeartBlockEntity snakeHome(ServerLevel sl, HutSnakeEntity sn) {
		BlockPos h = sn.home();
		return h != null && sl.isLoaded(h) && sl.getBlockEntity(h) instanceof HutHeartBlockEntity be ? be : null;
	}

	public static void snakeFed(ServerLevel sl, HutSnakeEntity sn, ServerPlayer sp) {
		sp.addEffect(new MobEffectInstance(MobEffects.LUCK, 6000, 0));
		HutHeartBlockEntity be = snakeHome(sl, sn);
		if (be == null) {
			sp.displayClientMessage(Component.literal("§7Вуж неквапно напився молока й поблискує на вас оком."), true);
			return;
		}
		CompoundTag m = mem(be, sp.getUUID());
		if (m.getLong("snD") != day(sl) + 1) {
			m.putLong("snD", day(sl) + 1);
			add(m, "wt", 1);
			add(m, "ht", 1);
		}
		HutWitchEntity w = witch(sl, be);
		if (!m.getBoolean("sn") && w != null && !w.isWitchForm() && sp.distanceToSqr(w) < 24 * 24) {
			m.putBoolean("sn", true);
			ForestStory.show(sp, w, HutTales.name(w), "Ти диви — вужика молоком почастував! Отакого гостя я поважаю."
					+ "|Вужі в мене під хатою живуть, скільки себе пам'ятаю. Мишей ловлять, жаб'ят, а люди здавна кажуть, що вуж у дворі — то на щастя, і кривдити його не можна."
					+ "|А ти його, бач, пригостив. Хатка такого не забуде.", List.of(ForestStory.bye("Хай живе здоровий")));
		} else
			sp.displayClientMessage(Component.literal("§7Вуж неквапно напився молока, глянув на вас блискучим оком і поповз під хату."), true);
		be.setChanged();
	}

	public static void snakeHurt(ServerLevel sl, HutSnakeEntity sn, Player p, boolean killed) {
		HutHeartBlockEntity be = snakeHome(sl, sn);
		if (be == null || p.isCreative())
			return;
		CompoundTag m = mem(be, p.getUUID());
		HutWitchEntity w = witch(sl, be);
		if (!killed) {
			if (w != null && sl.random.nextInt(2) == 0)
				voice(sl, w, 24, pick(sl.random, "Гей! А ну не чіпай вужика! Він тут господар, а не ти!", "Руки геть від вужа, бо й сам поповзеш!"));
			add(m, "wt", -1);
			return;
		}
		add(m, "hos", 2);
		add(m, "wt", -4);
		flag(m, F_OFF_HUT);
		be.setChanged();
		p.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 12000, 0));
		if (w != null) {
			voice(sl, w, 32, "Ти що наробив?! Хатнього вужа вбив! Ой, біда тепер буде... Геть мені з очей!");
			w.flashTrueForm(60);
		}
		ambient(sl, center(be), 32, "Хата страшно закричала й рвонулася з місця!");
		if (!be.life.contains("Run") && !be.life.contains("Gone") && !be.life.contains("Go") && !be.perched)
			HutEntity.wake(sl, be.getBlockPos(), HutEntity.ANGRY, p);
	}
}
