package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import java.util.Random;

/**
 * Наперстки в корчмі «Млин»: біс-шулер на бочці ховає кульку під один із трьох ковпачків і ганяє їх. Ставка — смарагди
 * (1, 3 або 5 — скільки в руці), виграш — подвійна ставка. Біс шахрує (кулька «зникає» в рукаві), хіба що в гравця є
 * сіль — нечисть солі боїться і грає чесно.
 *
 * Уся хореографія — детермінована функція від (seed, ставка, час), тому сервер і клієнт бачать те саме: сервер знає, де
 * кулька, клієнт малює ковпачки й руки (MillGuestModel.shuffle, MillRenderers).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Thimbles {
	private Thimbles() {
	}

	public static final int IDLE = 0, SHUFFLE = 1, WAIT = 2, REVEAL = 3;
	/** Показ кульки, скільки чекає вибору, скільки триває відкриття (тіки). */
	public static final int SHOW = 40, WAIT_MAX = 600, REVEAL_LEN = 100, PAY_AT = 40;
	/** Відстань між ковпачками (блоки). */
	public static final float SPACING = 0.31F;

	public static int swaps(int stake) {
		return stake >= 5 ? 12 : stake >= 3 ? 9 : 6;
	}

	public static int swapLen(int stake) {
		return stake >= 5 ? 7 : stake >= 3 ? 10 : 14;
	}

	public static int shuffleLen(int stake) {
		return SHOW + swaps(stake) * swapLen(stake) + 10;
	}

	private static int[][] pairs(int seed, int stake) {
		Random r = new Random(seed);
		int n = swaps(stake);
		int[][] p = new int[n][2];
		for (int i = 0; i < n; i++) {
			int a = r.nextInt(3);
			p[i][0] = a;
			p[i][1] = (a + 1 + r.nextInt(2)) % 3;
		}
		return p;
	}

	/** Де який ковпачок (індекс гнізда 0..2) після k обмінів. Ковпачок 0 — з кулькою, спершу посередині. */
	private static int[] slotsAfter(int[][] p, int k) {
		int[] slot = {1, 0, 2};
		for (int i = 0; i < k && i < p.length; i++)
			for (int c = 0; c < 3; c++) {
				if (slot[c] == p[i][0])
					slot[c] = p[i][1];
				else if (slot[c] == p[i][1])
					slot[c] = p[i][0];
			}
		return slot;
	}

	public static int[] finalSlots(int seed, int stake) {
		int[][] p = pairs(seed, stake);
		return slotsAfter(p, p.length);
	}

	private static float smooth(float u) {
		u = Mth.clamp(u, 0, 1);
		return u * u * (3 - 2 * u);
	}

	private static float win(float t, float a, float b, float c, float d) {
		if (t <= a || t >= d)
			return 0;
		if (t < b)
			return smooth((t - a) / (b - a));
		if (t > c)
			return smooth((d - t) / (d - c));
		return 1;
	}

	/**
	 * Розклад ковпачків: out[cup*3] — позиція вздовж ряду (-1..1, + — праворуч від біса), out[cup*3+1] — зсув уперед/назад
	 * (у кроках ряду), out[cup*3+2] — підйом (блоки). Плюс out[9] — гніздо, де видно кульку (-1 — не видно).
	 */
	public static void cups(MillGuestEntity e, float t, float[] out) {
		int ph = e.gamePhase(), stake = Math.max(1, e.gameStake()), seed = e.gameSeed();
		int[][] p = pairs(seed, stake);
		out[9] = -1;
		if (ph == IDLE) {
			for (int c = 0; c < 3; c++) {
				out[c * 3] = new int[] {0, -1, 1}[c];
				out[c * 3 + 1] = 0;
				out[c * 3 + 2] = 0;
			}
			return;
		}
		if (ph == SHUFFLE) {
			if (t < SHOW) {
				int[] s = slotsAfter(p, 0);
				for (int c = 0; c < 3; c++) {
					out[c * 3] = s[c] - 1;
					out[c * 3 + 1] = 0;
					out[c * 3 + 2] = c == 0 ? win(t, 4, 10, 26, 34) * 0.3F : 0;
				}
				out[9] = 1;
				return;
			}
			float k = (t - SHOW) / swapLen(stake);
			int done = Math.min(p.length, (int) k);
			int[] s = slotsAfter(p, done);
			float u = done < p.length ? smooth(k - done) : 0;
			for (int c = 0; c < 3; c++) {
				float pos = s[c] - 1, z = 0;
				if (done < p.length) {
					int a = p[done][0], b = p[done][1];
					if (s[c] == a) {
						pos = Mth.lerp(u, a, b) - 1;
						z = Mth.sin(u * Mth.PI) * 0.8F;
					} else if (s[c] == b) {
						pos = Mth.lerp(u, b, a) - 1;
						z = -Mth.sin(u * Mth.PI) * 0.8F;
					}
				}
				out[c * 3] = pos;
				out[c * 3 + 1] = z;
				out[c * 3 + 2] = 0;
			}
			return;
		}
		int[] s = slotsAfter(p, p.length);
		int choice = e.gameChoice(), ball = e.gameBall();
		for (int c = 0; c < 3; c++) {
			out[c * 3] = s[c] - 1;
			out[c * 3 + 1] = 0;
			float lift = 0;
			if (ph == REVEAL) {
				if (s[c] == choice)
					lift = win(t, 0, 10, 75, 88) * 0.3F;
				else if (s[c] == ball)
					lift = win(t, 25, 35, 75, 88) * 0.3F;
			}
			out[c * 3 + 2] = lift;
		}
		if (ph == REVEAL)
			out[9] = ball;
	}

	/** Час від початку фази (тіки, з дробом кадру). */
	public static float phaseTime(MillGuestEntity e, float age) {
		long now = e.level().getGameTime();
		return (int) (now - e.gameStart()) + (age - Mth.floor(age));
	}

	/** Руки шулера: {права_позиція, права_підйом, ліва_позиція, ліва_підйом, нахил, манить}. */
	public static float[] hands(MillGuestEntity e, float age) {
		float[] h = {0.6F, 0, -0.6F, 0, 0, 0};
		int ph = e.gamePhase();
		float t = phaseTime(e, age);
		float[] c = new float[10];
		if (ph == IDLE) {
			h[5] = 1;
			return h;
		}
		cups(e, t, c);
		h[4] = 1;
		if (ph == SHUFFLE) {
			if (t < SHOW) {
				h[0] = c[0];
				h[1] = c[2] / 0.3F;
				return h;
			}
			// обидві руки на ковпачках, що зараз міняються; права — на тому, що праворуч
			int moving = 0;
			float hi = 0.6F, lo = -0.6F;
			for (int i = 0; i < 3; i++)
				if (Math.abs(c[i * 3 + 1]) > 0.01F) {
					if (moving == 0) {
						hi = c[i * 3];
						lo = c[i * 3];
					} else {
						hi = Math.max(hi, c[i * 3]);
						lo = Math.min(lo, c[i * 3]);
					}
					moving++;
				}
			h[0] = hi;
			h[2] = lo;
			return h;
		}
		if (ph == WAIT) {
			h[0] = 0.9F;
			h[2] = -0.9F;
			h[4] = 0.4F;
			h[5] = 0.35F;
			return h;
		}
		// відкриває: права рука — вибраний ковпачок, ліва — той, де кулька
		int choice = e.gameChoice(), ball = e.gameBall();
		h[0] = choice - 1;
		h[1] = win(t, 0, 10, 75, 88);
		if (ball != choice && ball >= 0) {
			h[2] = ball - 1;
			h[3] = win(t, 25, 35, 75, 88);
		}
		return h;
	}

	/** Вектор «праворуч від біса» (до нього росте позиція ковпачка) і центр верху бочки. */
	public static Vec3 right(MillGuestEntity e, BlockPos table) {
		Vec3 d = Vec3.atCenterOf(table).subtract(e.position());
		if (Math.abs(d.x) > Math.abs(d.z))
			d = new Vec3(Math.signum(d.x), 0, 0);
		else
			d = new Vec3(0, 0, Math.signum(d.z));
		return new Vec3(-d.z, 0, d.x);
	}

	public static Vec3 forward(MillGuestEntity e, BlockPos table) {
		Vec3 r = right(e, table);
		return new Vec3(r.z, 0, -r.x);
	}

	public static Vec3 top(BlockPos table) {
		return new Vec3(table.getX() + 0.5, table.getY() + 1.0, table.getZ() + 0.5);
	}

	// ================================================================= сервер

	private static void say(Player p, MillGuestEntity e, String s) {
		if (p instanceof ServerPlayer sp)
			sp.displayClientMessage(Component.literal("§5Шулер§7: §f" + s), true);
	}

	private static boolean hasSalt(Player p) {
		for (ItemStack s : p.getInventory().items)
			if (!s.isEmpty() && s.is(SettlementContent.salt))
				return true;
		return p.getOffhandItem().is(SettlementContent.salt);
	}

	/** Гравець клікнув біса або бочку (hit — куди саме на бочці, або null). */
	public static InteractionResult click(MillGuestEntity e, Player p, InteractionHand hand, Vec3 hit) {
		if (e.level().isClientSide)
			return InteractionResult.SUCCESS;
		BlockPos table = e.table();
		if (table == null)
			return InteractionResult.PASS;
		ServerLevel l = (ServerLevel) e.level();
		int ph = e.gamePhase();
		if (ph == IDLE) {
			ItemStack st = p.getItemInHand(hand);
			if (!st.is(Items.EMERALD)) {
				say(p, e, new String[] {"Ану, хто вгадає, де кулька? Смарагд на бочку — і грай!", "Один, три чи п'ять смарагдів — скільки в руці, стільки й ставка.",
						"Очі швидші за руки? Перевіримо!"}[l.random.nextInt(3)]);
				return InteractionResult.SUCCESS;
			}
			int stake = st.getCount() >= 5 ? 5 : st.getCount() >= 3 ? 3 : 1;
			if (!p.getAbilities().instabuild)
				st.shrink(stake);
			e.thimbleOwner = p.getUUID();
			e.thimbleCheat = !hasSalt(p) && l.random.nextFloat() < 0.35F;
			e.setGame(SHUFFLE, stake, -1, -1, l.random.nextInt(), (int) l.getGameTime());
			say(p, e, stake == 5 ? "О-о, багатий гість! Дивись пильно..." : "Дивись, де кулька... А тепер — раз, два, три!");
			l.playSound(null, table, SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.8F, 1.2F);
			return InteractionResult.SUCCESS;
		}
		if (ph == WAIT) {
			if (!p.getUUID().equals(e.thimbleOwner)) {
				say(p, e, "Не лізь, тут чужа гра!");
				return InteractionResult.SUCCESS;
			}
			Vec3 at = hit;
			if (at == null) {
				// куди дивиться гравець на рівні верху бочки
				Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
				double ty = top(table).y;
				if (Math.abs(look.y) < 1e-3)
					return InteractionResult.SUCCESS;
				double k = (ty - eye.y) / look.y;
				if (k <= 0 || k > 6) {
					say(p, e, "Ну? Котрий? Покажи на ковпачок!");
					return InteractionResult.SUCCESS;
				}
				at = eye.add(look.scale(k));
			}
			double s = at.subtract(top(table)).dot(right(e, table)) / SPACING;
			int slot = Mth.clamp((int) Math.round(s) + 1, 0, 2);
			int[] fin = finalSlots(e.gameSeed(), e.gameStake());
			boolean right = fin[0] == slot;
			boolean win = right && !e.thimbleCheat;
			int ball;
			if (win || !right)
				ball = fin[0];
			else
				ball = (slot + 1 + l.random.nextInt(2)) % 3; // кулька «перескочила» з рукава під інший
			e.thimbleWin = win;
			e.setGame(REVEAL, e.gameStake(), slot, ball, e.gameSeed(), (int) l.getGameTime());
			l.playSound(null, table, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.7F, 1.3F);
			return InteractionResult.SUCCESS;
		}
		say(p, e, "Тихо, тихо, руки геть від бочки!");
		return InteractionResult.SUCCESS;
	}

	/** Гра обірвалася (світанок, біс розвіявся): ставку — назад, а вгаданий, та ще не виплачений виграш — виплатити. */
	static void refund(MillGuestEntity e) {
		if (!(e.level() instanceof ServerLevel l) || e.thimbleOwner == null || e.gamePhase() == IDLE)
			return;
		Player owner = l.getPlayerByUUID(e.thimbleOwner);
		long t = l.getGameTime() - e.gameStart();
		int pay = e.gamePhase() == REVEAL ? (t < PAY_AT && e.thimbleWin ? e.gameStake() * 2 : 0) : e.gameStake();
		if (owner != null && pay > 0) {
			ItemStack st = new ItemStack(Items.EMERALD, pay);
			if (!owner.getInventory().add(st))
				owner.drop(st, false);
			owner.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Шулер розвіявся з димом — а смарагди лишилися на бочці. Ти їх забрав."), true);
		}
		e.thimbleOwner = null;
		e.setGame(IDLE, 0, -1, -1, 0, (int) l.getGameTime());
	}

	/** Щотіку на сервері. */
	public static void tick(MillGuestEntity e) {
		if (!(e.level() instanceof ServerLevel l) || e.table() == null)
			return;
		int ph = e.gamePhase();
		long t = l.getGameTime() - e.gameStart();
		Player owner = e.thimbleOwner == null ? null : l.getPlayerByUUID(e.thimbleOwner);
		if (ph == SHUFFLE) {
			if (t > SHOW && (t - SHOW) % swapLen(e.gameStake()) == 0 && t < shuffleLen(e.gameStake()) - 10)
				l.playSound(null, e.table(), SoundEvents.WOOD_STEP, SoundSource.NEUTRAL, 0.5F, 1.6F + l.random.nextFloat() * 0.3F);
			if (t >= shuffleLen(e.gameStake())) {
				e.setGame(WAIT, e.gameStake(), -1, -1, e.gameSeed(), (int) l.getGameTime());
				if (owner != null)
					say(owner, e, "Ну, де кулька? Тицяй у ковпачок!");
			}
		} else if (ph == WAIT) {
			if (t > WAIT_MAX || owner == null || owner.distanceToSqr(e) > 100) {
				if (owner != null)
					say(owner, e, "Задумався? Ставка моя! Ге-ге!");
				e.setGame(IDLE, 0, -1, -1, 0, (int) l.getGameTime());
				e.thimbleOwner = null;
			}
		} else if (ph == REVEAL) {
			if (t == PAY_AT && owner != null) {
				Vec3 c = top(e.table());
				if (e.thimbleWin) {
					ItemStack prize = new ItemStack(Items.EMERALD, e.gameStake() * 2);
					if (!owner.getInventory().add(prize))
						owner.drop(prize, false);
					say(owner, e, new String[] {"Тьху! Вгадав... Бери, бери, наступного разу не пощастить.", "Ох і око в тебе! Ну, на, на..."}[l.random.nextInt(2)]);
					l.playSound(null, e.table(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6F, 1.4F);
					l.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.x, c.y + 0.2, c.z, 10, 0.3, 0.2, 0.3, 0.01);
				} else {
					say(owner, e, new String[] {"Ой, не вгадав! Ге-ге-ге! Ще разок?", "Кулька тут була, їй-бо! Ще ставочку?", "Ех, майже! Майже не рахується!"}[l.random
							.nextInt(3)]);
					l.playSound(null, e.blockPosition(), SoundEvents.PIGLIN_CELEBRATE, SoundSource.NEUTRAL, 0.7F, 1.2F);
				}
			}
			if (t >= REVEAL_LEN) {
				e.setGame(IDLE, 0, -1, -1, 0, (int) l.getGameTime());
				e.thimbleOwner = null;
			}
		}
	}

	@SubscribeEvent
	public static void onBlockClick(PlayerInteractEvent.RightClickBlock ev) {
		Level lv = ev.getLevel();
		BlockPos pos = ev.getPos();
		for (MillGuestEntity e : lv.getEntitiesOfClass(MillGuestEntity.class, new AABB(pos).inflate(3))) {
			if (e.kind() != MillGuestEntity.SHULER || !pos.equals(e.table()))
				continue;
			// бочка — ігровий стіл: не відкривати, а грати
			ev.setCanceled(true);
			if (ev.getHand() != InteractionHand.MAIN_HAND) {
				ev.setCancellationResult(InteractionResult.SUCCESS);
				return;
			}
			ev.setCancellationResult(click(e, ev.getEntity(), ev.getHand(), ev.getHitVec().getLocation()));
			return;
		}
	}
}
