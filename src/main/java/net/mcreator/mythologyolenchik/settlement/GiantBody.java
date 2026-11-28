package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.minecraft.world.level.block.Blocks.*;

/**
 * Тіло сплячого велетня з блоків. Одне й те саме тіло — і пагорб, і ходячий велетень: кожна клітинка пагорба
 * належить частині тіла (тулуб, голова, щелепа, плечі/передпліччя, стегна/гомілки), а частини мають суглоби.
 * Пагорб — це тіло в «позі сну», складене з тих самих природних блоків, що й земля довкола (трава, земля, камінь,
 * пісок, сніг...), тож здалеку це просто горб. Обличчя — лише рельєф: очі світяться, тільки коли він прокидається.
 *
 * Пози сну: на спині, скручений на боці, на животі, на боці з рукою під головою, сидячи згорбившись —
 * і під будь-яким кутом до сторін світу. Статура теж різна: зріст, плечі, живіт, голова, довжина рук і ніг.
 *
 * Канонічна поза (до поворотів): лежить рівно, голова до −z, обличчя до +y, ноги до +z, руки вздовж тіла.
 */
public final class GiantBody {
	public static final int TORSO = 0, HEAD = 1, JAW = 2, R_UP = 3, R_FORE = 4, L_UP = 5, L_FORE = 6, R_THIGH = 7, R_SHIN = 8, L_THIGH = 9, L_SHIN = 10,
			EXTRA = 11, PARTS = 12;
	static final int[] PARENT = {-1, 0, 1, 0, 3, 0, 5, -1, 7, -1, 9, 0};
	private static final int[] PRIORITY = {HEAD, JAW, R_FORE, L_FORE, R_UP, L_UP, TORSO, R_SHIN, L_SHIN, R_THIGH, L_THIGH};
	public static final int PLAIN = 0, EYE = 1, BROW = 2, NOSE = 3, MOUTH = 4, HAIR = 5, BEARD = 6, EAR = 7;
	/** Ґрунт довкола лежбища — з нього складено пагорб. */
	public static final int GRASS = 0, SANDY = 1, SNOWY = 2, STONE_GROUND = 3, BADLANDS = 4, MUDDY = 5, PODZOL_GROUND = 6, MOSSY = 7, MYCELIUM_GROUND = 8;
	private static final float HIP_Y = 3.8F, HIP_Z = 7.2F;

	public final int variant, ground;
	public final float k;
	final float head, belly, arms, armLen, legs, legLen, shoulders, beard;
	final int nose;
	final boolean brows, ears;
	public final Pose sleep;
	final Vector3f[] pivot = new Vector3f[PARTS];
	private final Vector3f center;
	private final float wristZ, kneeZ, ankleZ, footZ;
	private float hipX, hipZ;

	public final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
	public final Map<BlockPos, Integer> part = new HashMap<>();
	public final Map<BlockPos, Integer> feature = new HashMap<>();

	public static final class Pose {
		public float torso, headTurn, headNod, jaw, lift, roll, heading, ox, oz;
		public final float[] armY = new float[2], armX = new float[2], armZ = new float[2], elbow = new float[2], legX = new float[2], legY = new float[2],
				knee = new float[2];

		public static Pose lerp(Pose a, Pose b, float t) {
			Pose p = new Pose();
			p.torso = Mth.lerp(t, a.torso, b.torso);
			p.headTurn = Mth.lerp(t, a.headTurn, b.headTurn);
			p.headNod = Mth.lerp(t, a.headNod, b.headNod);
			p.jaw = Mth.lerp(t, a.jaw, b.jaw);
			p.lift = Mth.lerp(t, a.lift, b.lift);
			p.roll = Mth.lerp(t, a.roll, b.roll);
			p.heading = Mth.lerp(t, a.heading, b.heading);
			p.ox = Mth.lerp(t, a.ox, b.ox);
			p.oz = Mth.lerp(t, a.oz, b.oz);
			for (int s = 0; s < 2; s++) {
				p.armY[s] = Mth.lerp(t, a.armY[s], b.armY[s]);
				p.armX[s] = Mth.lerp(t, a.armX[s], b.armX[s]);
				p.armZ[s] = Mth.lerp(t, a.armZ[s], b.armZ[s]);
				p.elbow[s] = Mth.lerp(t, a.elbow[s], b.elbow[s]);
				p.legX[s] = Mth.lerp(t, a.legX[s], b.legX[s]);
				p.legY[s] = Mth.lerp(t, a.legY[s], b.legY[s]);
				p.knee[s] = Mth.lerp(t, a.knee[s], b.knee[s]);
			}
			return p;
		}
	}

	private static final Map<Long, GiantBody> CACHE = new HashMap<>();

	/** Тіло для лежбища: вид велетня, брат (0/1 у близнюків), сід (позиція лежбища) і ґрунт довкола. */
	public static synchronized GiantBody of(int variant, int brother, long seed, int ground) {
		long key = (seed * 31 + variant * 7L + brother) * 17 + ground;
		var body = CACHE.get(key);
		if (body == null) {
			if (CACHE.size() > 32)
				CACHE.clear();
			CACHE.put(key, body = new GiantBody(variant, brother, seed, ground));
		}
		return body;
	}

	/** Який ґрунт під лежбищем (верхній блок у точці лежбища). */
	public static int groundOf(BlockState top) {
		if (top.is(SNOW) || top.is(SNOW_BLOCK) || top.is(POWDER_SNOW) || top.is(BlockTags.ICE))
			return SNOWY;
		if (top.is(BlockTags.SAND) && !top.is(RED_SAND) || top.is(SANDSTONE))
			return SANDY;
		if (top.is(RED_SAND) || top.is(BlockTags.TERRACOTTA) || top.is(RED_SANDSTONE))
			return BADLANDS;
		if (top.is(MUD) || top.is(MUDDY_MANGROVE_ROOTS) || top.is(CLAY))
			return MUDDY;
		if (top.is(PODZOL) || top.is(COARSE_DIRT) || top.is(ROOTED_DIRT))
			return PODZOL_GROUND;
		if (top.is(MOSS_BLOCK))
			return MOSSY;
		if (top.is(MYCELIUM))
			return MYCELIUM_GROUND;
		if (top.is(BlockTags.BASE_STONE_OVERWORLD) || top.is(GRAVEL) || top.is(CALCITE))
			return STONE_GROUND;
		return GRASS;
	}

	private GiantBody(int variant, int brother, long seed, int ground) {
		this.variant = variant;
		this.ground = ground;
		var r = RandomSource.create(seed ^ 0x6A1A7L);
		k = variant == 5 ? .55F + r.nextFloat() * .14F : .72F + r.nextFloat() * .33F;
		head = .8F + r.nextFloat() * .42F;
		belly = .5F + r.nextFloat() * 1.1F;
		arms = .8F + r.nextFloat() * .45F;
		armLen = .85F + r.nextFloat() * .4F;
		legs = .8F + r.nextFloat() * .45F;
		legLen = .8F + r.nextFloat() * .4F;
		shoulders = .85F + r.nextFloat() * .35F;
		nose = r.nextInt(3);
		brows = r.nextBoolean();
		ears = r.nextInt(3) > 0;
		beard = variant == 4 ? 5 + r.nextInt(3) : variant == 5 && brother == 1 ? 0 : r.nextInt(4) == 0 ? 0 : 1 + r.nextInt(5);
		wristZ = 1.0F + 6.4F * armLen;
		kneeZ = HIP_Z + 7.0F * legLen;
		ankleZ = kneeZ + 6.2F * legLen;
		footZ = ankleZ + 1.2F;
		float sx = 8.8F * shoulders;
		set(TORSO, 0, HIP_Y, HIP_Z);
		set(HEAD, 0, 4.2F, -9.8F);
		set(JAW, 0, 2.2F, -11.6F);
		set(EXTRA, 0, HIP_Y, HIP_Z);
		for (int s = 0; s < 2; s++) {
			float side = s == 0 ? -1 : 1;
			set(s == 0 ? R_UP : L_UP, side * sx, 4.4F, -6.4F);
			set(s == 0 ? R_FORE : L_FORE, side * (sx + .3F), 4.0F, 1.0F);
			set(s == 0 ? R_THIGH : L_THIGH, side * 3.3F, HIP_Y, HIP_Z);
			set(s == 0 ? R_SHIN : L_SHIN, side * 3.5F, 3.6F, kneeZ);
		}
		center = new Vector3f(0, 4 * k, 2.5F * k);
		sleep = sleepPose(r, brother);
		voxelize(seed);
	}

	private void set(int p, float x, float y, float z) {
		pivot[p] = new Vector3f(x * k, y * k, z * k);
	}

	// ------------------------------------------------------------------ пози

	private Pose sleepPose(RandomSource r, int brother) {
		Pose p = new Pose();
		int roll = r.nextInt(100);
		int posture = variant == 4 ? 4 : roll < 30 ? 0 : roll < 55 ? 1 : roll < 75 ? 2 : roll < 90 ? 3 : 4;
		float flip = r.nextBoolean() ? 1 : -1;
		p.heading = (r.nextFloat() * 2 - 1) * Mth.PI;
		int one = r.nextInt(2);
		switch (posture) {
			case 1 -> { // скручений на боці, коліна до грудей
				p.roll = flip * Mth.HALF_PI;
				p.torso = .35F;
				p.headNod = .55F;
				for (int s = 0; s < 2; s++) {
					p.legX[s] = -1.35F + s * .25F;
					p.knee[s] = 2.1F;
					p.armX[s] = -1.0F;
					p.armZ[s] = (s == 0 ? -1 : 1) * .7F;
					p.elbow[s] = -1.5F;
				}
			}
			case 2 -> { // на животі, щокою до землі, рука під головою
				p.roll = Mth.PI;
				p.headTurn = flip * (.8F + r.nextFloat() * .3F);
				for (int s = 0; s < 2; s++) {
					float side = s == 0 ? -1 : 1;
					if (s == one) {
						p.armX[s] = -2.8F;
						p.elbow[s] = -1.3F;
						p.armZ[s] = -side * .5F;
					} else
						p.armY[s] = side * .1F;
					p.legY[s] = side * (s == one ? .35F : .08F);
					p.knee[s] = s == one ? 1.0F : 0;
				}
			}
			case 3 -> { // на боці, рука під головою, ноги трохи зігнуті
				p.roll = flip * Mth.HALF_PI;
				p.headNod = .2F;
				for (int s = 0; s < 2; s++) {
					float side = s == 0 ? -1 : 1;
					boolean under = (s == 0) == (flip > 0);
					p.armX[s] = under ? -2.9F : -.5F;
					p.elbow[s] = under ? -1.1F : -.7F;
					p.armZ[s] = under ? 0 : side * .6F;
					p.legX[s] = s == one ? -.8F : -.35F;
					p.knee[s] = s == one ? 1.4F : .7F;
				}
			}
			case 4 -> { // сидить згорбившись, голова на колінах, руки обіймають коліна
				p.torso = 1.05F;
				p.headNod = 1.0F;
				for (int s = 0; s < 2; s++) {
					float side = s == 0 ? -1 : 1;
					p.legX[s] = -1.0F;
					p.knee[s] = 2.0F;
					p.legY[s] = side * .1F;
					p.armX[s] = -1.1F;
					p.armZ[s] = side * .5F;
					p.elbow[s] = -.9F;
				}
			}
			default -> { // на спині: різні руки й ноги
				if (r.nextInt(3) == 0)
					p.headTurn = flip * (.25F + r.nextFloat() * .3F);
				int armPose = r.nextInt(5), legPose = r.nextInt(4);
				for (int s = 0; s < 2; s++) {
					float side = s == 0 ? -1 : 1;
					int pose = armPose == 3 ? s == one ? 3 : 1 : armPose == 4 ? s == one ? 1 : 0 : armPose;
					switch (pose) {
						case 1 -> {
							p.armZ[s] = side * 1.0F;
							p.armX[s] = -.15F;
							p.elbow[s] = -1.05F;
						}
						case 2 -> {
							p.armZ[s] = side * 1.2F;
							p.armX[s] = -.45F;
							p.elbow[s] = -2.1F;
						}
						case 3 -> {
							p.armX[s] = -2.85F;
							p.armY[s] = -side * .18F;
							p.armZ[s] = side * .6F;
							p.elbow[s] = -.9F;
						}
						default -> p.armY[s] = side * .06F;
					}
					switch (legPose) {
						case 1 -> {
							if (s == one) {
								p.legX[s] = -.85F;
								p.knee[s] = 1.9F;
							} else
								p.legY[s] = side * .07F;
						}
						case 2 -> {
							p.legY[s] = -side * .13F;
							p.legX[s] = s == one ? -.14F : 0;
						}
						case 3 -> {
							p.legX[s] = -.7F;
							p.knee[s] = 1.7F;
							p.legY[s] = side * .12F;
						}
						default -> p.legY[s] = side * .06F;
					}
				}
			}
		}
		if (variant == 5 && brother == 1)
			p.heading += .4F;
		return p;
	}

	/** Поза на ногах (без ходи): стоїть там, де в пагорбі був таз, обличчям на південь. */
	public Pose standing() {
		Pose p = new Pose();
		p.torso = 1.72F;
		p.headNod = -.12F;
		for (int s = 0; s < 2; s++) {
			float side = s == 0 ? -1 : 1;
			p.armX[s] = -.16F;
			p.armY[s] = side * .08F;
			p.elbow[s] = -.25F;
			p.legX[s] = Mth.HALF_PI;
			p.knee[s] = .08F;
		}
		p.ox = hipX - pivot[TORSO].x;
		p.oz = hipZ - pivot[TORSO].z;
		p.lift = lift(p);
		return p;
	}

	/** Наскільки підняти тіло, щоб підошви стоячого не пішли під землю. */
	public float lift(Pose p) {
		float sole = Math.max(Mth.sin(p.legX[0]), Mth.sin(p.legX[1])) * (footZ + 1.2F - HIP_Z) * k;
		return Math.max(0, sole - HIP_Y * k + .3F);
	}

	/** Клітинка (відносно центру лежбища), над якою стоїть ходячий велетень. */
	public BlockPos standCell() {
		return new BlockPos(Mth.floor(hipX), 1, Mth.floor(hipZ));
	}

	/** Клітинка землі біля голови сплячого (відносно центру лежбища), трохи далі від тіла. */
	public BlockPos besideHead() {
		var m = matrices(sleep);
		var h = m[HEAD].transformPosition(new Vector3f(0, 4.6F * k, -13.8F * k));
		float dx = h.x - hipX, dz = h.z - hipZ, len = Math.max(.01F, Mth.sqrt(dx * dx + dz * dz));
		for (int d = 0; d < 20; d++) {
			var pos = new BlockPos(Mth.floor(h.x + dx / len * d), 1, Mth.floor(h.z + dz / len * d));
			if (!blocks.containsKey(pos) && !blocks.containsKey(pos.above()))
				return pos;
		}
		return new BlockPos(Mth.floor(h.x), 1, Mth.floor(h.z) - 14);
	}

	/** Клітинка просто над найвищою точкою голови — туди лягає те, що притискає сплячого. */
	public BlockPos onHead() {
		BlockPos best = null;
		for (var e : part.entrySet())
			if (e.getValue() == HEAD && (best == null || e.getKey().getY() > best.getY()))
				best = e.getKey();
		if (best == null)
			return besideHead();
		var up = best.above();
		while (blocks.containsKey(up))
			up = up.above();
		return up;
	}

	public Matrix4f[] matrices(Pose p) {
		var out = new Matrix4f[PARTS];
		for (int i = 0; i < PARTS; i++) {
			Matrix4f m;
			if (PARENT[i] < 0)
				m = new Matrix4f().translation(p.ox, p.lift, p.oz).translate(center).rotateY(p.heading).rotateZ(p.roll)
						.translate(-center.x, -center.y, -center.z);
			else
				m = new Matrix4f(out[PARENT[i]]);
			var v = pivot[i];
			m.translate(v.x, v.y, v.z);
			int s = i == L_UP || i == L_FORE || i == L_THIGH || i == L_SHIN ? 1 : 0;
			switch (i) {
				case TORSO -> m.rotateX(p.torso);
				case HEAD -> m.rotateZ(p.headTurn).rotateX(p.headNod);
				case JAW -> m.rotateX(p.jaw);
				case R_UP, L_UP -> m.rotateY(p.armY[s]).rotateX(p.armX[s]).rotateZ(p.armZ[s]);
				case R_FORE, L_FORE -> m.rotateX(p.elbow[s]);
				case R_THIGH, L_THIGH -> m.rotateY(p.legY[s]).rotateX(p.legX[s]);
				case R_SHIN, L_SHIN -> m.rotateX(p.knee[s]);
				default -> {}
			}
			m.translate(-v.x, -v.y, -v.z);
			out[i] = m;
		}
		return out;
	}

	// ------------------------------------------------------------------ форма (канонічні одиниці, до масштабу)

	private static float ell(float x, float y, float z, float cx, float cy, float cz, float rx, float ry, float rz, float e) {
		return (float) (Math.pow(Math.abs((x - cx) / rx), e) + Math.pow(Math.abs((y - cy) / ry), e) + Math.pow(Math.abs((z - cz) / rz), e));
	}

	private static boolean capsule(float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float r) {
		float dx = bx - ax, dy = by - ay, dz = bz - az;
		float t = Mth.clamp(((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / (dx * dx + dy * dy + dz * dz), 0, 1);
		float px = ax + dx * t - x, py = ay + dy * t - y, pz = az + dz * t - z;
		return px * px + py * py + pz * pz <= r * r;
	}

	private static boolean in(float v, float a, float b) {
		return v >= a && v <= b;
	}

	private int inside(int p, float x, float y, float z) {
		float h = head;
		float top = 4.6F + 4.0F * h;
		switch (p) {
			case HEAD -> {
				if (ears && ell(Math.abs(x), y, z, 4.3F * h, 4.8F, -13.4F, .9F, 1.9F, 1.4F, 2) <= 1)
					return EAR;
				if (z > -10.6F)
					return -1;
				float nw = nose == 2 ? 1.6F : 1.1F;
				if (in(Math.abs(x), 0, nw) && in(z, -14.2F, -11.4F) && in(y, top - 1.4F, top + (nose == 1 ? 1.6F : 1.1F)))
					return NOSE;
				if (nose == 1 && Math.abs(x) <= 1.1F && in(z, -12.4F, -11.4F) && in(y, top, top + 2.3F))
					return NOSE;
				if (ell(x, y, z, 0, 4.6F, -13.8F, 4.2F * h, 4.0F * h, 4.6F * h, 2.6F) > 1) {
					if (Math.abs(x) <= 3.8F && in(z, -16.6F, -15.3F) && in(y, top - .6F, top + (brows ? 1.4F : .7F)))
						return BROW;
					return -1;
				}
				if (in(Math.abs(x), .9F, 3.3F) && in(z, -15.3F, -14.0F) && y > top - 1.7F)
					return EYE;
				if (Math.abs(x) <= 3.8F && in(z, -16.6F, -15.3F) && y > top - 1.0F)
					return BROW;
				if (Math.abs(x) <= 2.9F && in(z, -11.4F, -10.6F) && y > top - 2.8F)
					return MOUTH;
				if (z < -16.9F * Math.min(h, 1.05F) || z < -15.6F && y < top - 2.2F)
					return HAIR;
				return PLAIN;
			}
			case JAW -> {
				float top2 = top - .4F;
				if (beard > 0 && Math.abs(x) <= 3.0F * h && in(z, -10.6F, -10.6F + beard + 1) && in(y, top2 - 2.6F, top2 + .3F - Math.max(0, z + 10.6F) * .25F))
					return BEARD;
				return z > -10.6F && ell(x, y, z, 0, 4.4F, -13.0F, 4.0F * h, 3.8F * h, 4.4F * h, 2.4F) <= 1 ? PLAIN : -1;
			}
			case TORSO -> {
				float w = shoulders, xs = x / w;
				boolean on = ell(xs, y, z, 0, 4.2F, -1.4F, 7.0F, 3.6F, 8.0F, 2.4F) <= 1
						|| ell(xs, y, z, 0, 5.0F, -4.2F, 6.4F, 3.4F, 4.4F, 2.2F) <= 1
						|| ell(x, y, z, 0, 4.6F, 2.6F, 5.6F * Math.max(.9F, belly * .8F), 2.8F + 1.3F * belly, 4.2F, 2) <= 1
						|| ell(x, y, z, 0, 3.8F, 6.4F, 5.4F, 3.0F, 3.2F, 2.2F) <= 1
						|| ell(x, y, z, 0, 4.0F, -9.4F, 2.9F, 2.7F, 2.4F, 2) <= 1;
				return on ? PLAIN : -1;
			}
			case R_UP, L_UP -> {
				float s = p == R_UP ? -1 : 1, a = arms, sx = 8.8F * shoulders;
				return ell(x, y, z, s * sx, 4.4F, -6.4F, 2.6F * a, 2.4F * a, 2.6F * a, 2) <= 1
						|| capsule(x, y, z, s * sx, 4.4F, -6.4F, s * (sx + .3F), 4.0F, 1.0F, 2.1F * a) ? PLAIN : -1;
			}
			case R_FORE, L_FORE -> {
				float s = p == R_FORE ? -1 : 1, a = arms, ex = s * (8.8F * shoulders + .3F), hx = ex + s * .1F;
				if (capsule(x, y, z, ex, 4.0F, 1.0F, hx, 3.8F, wristZ, 1.85F * a))
					return PLAIN;
				float hz = wristZ + 1.6F;
				if (ell(x, y, z, hx, 3.6F, hz, 2.6F * a, 1.4F * a, 1.9F * a, 2.4F) <= 1)
					return PLAIN;
				for (int f = -1; f <= 1; f++)
					if (capsule(x, y, z, hx + f * 1.9F * a, 3.4F, hz + 1.0F, hx + f * 2.1F * a, 3.2F, hz + 3.4F + (f == 0 ? .6F : 0), .75F * a))
						return PLAIN;
				return capsule(x, y, z, hx - s * 2.2F * a, 3.9F, hz - .6F, hx - s * 3.2F * a, 4.6F, hz + 1.2F, .75F * a) ? PLAIN : -1;
			}
			case R_THIGH, L_THIGH -> {
				float s = p == R_THIGH ? -1 : 1;
				return capsule(x, y, z, s * 3.3F, HIP_Y, HIP_Z, s * 3.5F, 3.6F, kneeZ, 2.6F * legs) ? PLAIN : -1;
			}
			case R_SHIN, L_SHIN -> {
				float s = p == R_SHIN ? -1 : 1, fx = s * 3.6F;
				if (capsule(x, y, z, s * 3.5F, 3.6F, kneeZ, fx, 3.0F, ankleZ, 2.1F * legs))
					return PLAIN;
				if (ell(x, y, z, fx, 3.7F, footZ, 2.2F * legs, 3.3F, 1.5F, 3) <= 1)
					return PLAIN;
				for (int f = -1; f <= 1; f++)
					if (capsule(x, y, z, fx + f * 1.4F, 6.6F, footZ - .2F, fx + f * 1.4F, 7.6F, footZ + .3F, .7F))
						return PLAIN;
				return -1;
			}
			default -> {
				return -1;
			}
		}
	}

	// ------------------------------------------------------------------ пагорб

	private Map<BlockPos, int[]> label(Pose pose, int minY) {
		var m = matrices(pose);
		var inv = new Matrix4f[PARTS];
		for (int i = 0; i < PARTS; i++)
			inv[i] = new Matrix4f(m[i]).invert();
		var q = new Vector3f();
		var out = new HashMap<BlockPos, int[]>();
		for (int x = -25; x <= 25; x++)
			for (int z = -25; z <= 25; z++)
				for (int y = minY; y <= 34; y++)
					for (int p : PRIORITY) {
						inv[p].transformPosition(x + .5F, y + .5F, z + .5F, q);
						int f = inside(p, q.x / k, q.y / k, q.z / k);
						if (f >= 0) {
							out.put(new BlockPos(x, y, z), new int[] {p, f});
							break;
						}
					}
		return out;
	}

	private void voxelize(long seed) {
		// перший прохід — знайти найнижчу точку пози, щоб тіло лягло на землю (найнижчий шар іде в ґрунт)
		int low = Integer.MAX_VALUE;
		for (var pos : label(sleep, -16).keySet())
			low = Math.min(low, pos.getY());
		sleep.lift = low == Integer.MAX_VALUE ? 0 : -low;
		var hip = matrices(sleep)[TORSO].transformPosition(new Vector3f(pivot[TORSO]));
		hipX = hip.x;
		hipZ = hip.z;
		var all = label(sleep, 0);
		var label = new HashMap<BlockPos, int[]>();
		for (var e : all.entrySet())
			if (e.getKey().getY() >= 1)
				label.put(e.getKey(), e.getValue());
		var r = RandomSource.create(seed ^ 0x51EE9L);
		var pal = palette(ground);
		boolean rocky = variant == 1 || variant == 4;
		for (var e : label.entrySet()) {
			var pos = e.getKey();
			int p = e.getValue()[0], f = e.getValue()[1];
			boolean sky = !all.containsKey(pos.above());
			boolean edge = sky;
			for (Direction d : Direction.values())
				if (!all.containsKey(pos.relative(d)) && d != Direction.DOWN)
					edge = true;
			int roll = (int) Math.floorMod(Mth.getSeed(pos.getX(), pos.getY(), pos.getZ()) ^ seed, 100L);
			BlockState s;
			if (edge && roll < (rocky ? 24 : 9))
				s = roll % 3 == 0 ? pal[4] : pal[3]; // природні виходи каменю на схилі
			else if (sky)
				s = ground == SANDY && !all.containsKey(pos.below()) ? pal[1] : pal[0];
			else if (edge)
				s = pal[1];
			else
				s = deep(all, pos) ? pal[2] : pal[1];
			blocks.put(pos, s);
			part.put(pos, p);
			feature.put(pos, f);
		}
		decorate(r, label);
	}

	private static boolean deep(Map<BlockPos, int[]> all, BlockPos pos) {
		for (Direction d : Direction.values())
			if (!all.containsKey(pos.relative(d, 2)))
				return false;
		return true;
	}

	/** Поросль на спині сплячого: деревця, кущі, валуни — опадає, коли велетень устає, і відростає, коли лягає. */
	private void decorate(RandomSource r, Map<BlockPos, int[]> label) {
		List<BlockPos> tops = new ArrayList<>();
		for (var e : label.entrySet())
			if (!label.containsKey(e.getKey().above()) && e.getKey().getY() >= 3)
				tops.add(e.getKey());
		tops.sort((a, b) -> Long.compare(a.asLong(), b.asLong()));
		if (tops.isEmpty())
			return;
		boolean green = ground == GRASS || ground == PODZOL_GROUND || ground == MOSSY || ground == MUDDY;
		boolean shrubs = green || ground == SNOWY;
		int count = (variant == 0 ? 4 : 2) + r.nextInt(3);
		Block leafBlock = ground == SNOWY || ground == PODZOL_GROUND ? SPRUCE_LEAVES : ground == MUDDY ? MANGROVE_LEAVES
				: variant == 0 ? OAK_LEAVES : r.nextBoolean() ? BIRCH_LEAVES : AZALEA_LEAVES;
		Block log = ground == SNOWY || ground == PODZOL_GROUND ? SPRUCE_LOG : ground == MUDDY ? MANGROVE_LOG : OAK_LOG;
		var leaves = leafBlock.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
		var pal = palette(ground);
		for (int i = 0; i < count; i++) {
			var base = tops.get(r.nextInt(tops.size())).above();
			int kind = !shrubs ? 2 : green && i < (variant == 0 ? 2 : 1) ? 0 : r.nextInt(3) == 0 ? 2 : 1;
			if (kind == 0) {
				int hgt = 3 + r.nextInt(3);
				for (int y = 0; y < hgt; y++)
					extra(base.above(y), log.defaultBlockState());
				for (int dx = -2; dx <= 2; dx++)
					for (int dz = -2; dz <= 2; dz++)
						for (int dy = -1; dy <= 1; dy++)
							if (dx * dx + dz * dz + dy * dy * 2 <= 5 && r.nextInt(6) > 0)
								extra(base.offset(dx, hgt + dy, dz), leaves);
			} else if (kind == 1) {
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++)
						if (Math.abs(dx) + Math.abs(dz) < 2 || r.nextBoolean())
							extra(base.offset(dx, 0, dz), leaves);
				extra(base.above(), leaves);
			} else {
				var rock = r.nextBoolean() ? pal[3] : pal[4];
				extra(base, rock);
				extra(base.offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1), rock);
				if (r.nextBoolean())
					extra(base.above(), rock);
			}
		}
	}

	private void extra(BlockPos pos, BlockState state) {
		if (pos.getY() < 1 || blocks.containsKey(pos))
			return;
		blocks.put(pos, state);
		part.put(pos, EXTRA);
		feature.put(pos, PLAIN);
	}

	/** {верх, під верхом, нутро, камінь, камінь-2} для ґрунту — пагорб з того ж, що й земля довкола. */
	static BlockState[] palette(int ground) {
		Block[] b = switch (ground) {
			case SANDY -> new Block[] {SAND, SANDSTONE, SANDSTONE, SANDSTONE, SMOOTH_SANDSTONE};
			case SNOWY -> new Block[] {SNOW_BLOCK, DIRT, STONE, STONE, COBBLESTONE};
			case STONE_GROUND -> new Block[] {STONE, STONE, ANDESITE, COBBLESTONE, ANDESITE};
			case BADLANDS -> new Block[] {TERRACOTTA, ORANGE_TERRACOTTA, RED_SANDSTONE, TERRACOTTA, YELLOW_TERRACOTTA};
			case MUDDY -> new Block[] {MUD, MUD, DIRT, PACKED_MUD, COBBLESTONE};
			case PODZOL_GROUND -> new Block[] {PODZOL, COARSE_DIRT, STONE, MOSSY_COBBLESTONE, STONE};
			case MOSSY -> new Block[] {MOSS_BLOCK, DIRT, STONE, MOSSY_COBBLESTONE, STONE};
			case MYCELIUM_GROUND -> new Block[] {MYCELIUM, DIRT, STONE, STONE, COBBLESTONE};
			default -> new Block[] {GRASS_BLOCK, DIRT, STONE, STONE, MOSSY_COBBLESTONE};
		};
		var out = new BlockState[b.length];
		for (int i = 0; i < b.length; i++)
			out[i] = b[i].defaultBlockState();
		return out;
	}
}
