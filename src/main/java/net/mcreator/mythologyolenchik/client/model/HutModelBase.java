package net.mcreator.mythologyolenchik.client.model;

import java.util.WeakHashMap;
import java.util.Map;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.animation.AnimationDefinition;

import net.mcreator.mythologyolenchik.hut.HutEntity;

/**
 * Спільне для всіх ніг хатинок: хода (фази ніг задає згенерована модель), життя на місці, анімації станів.
 * Хату малює HutRenderer у кістці body — тож хата рухається разом з ногами.
 *
 * Хода куряча: опорна нога рівно тягнеться назад, ступня лежить пласко (не ковзає й не стирчить),
 * перенесена — підгинається, пальці підтискаються, перед постановкою розчепірюються. Тіло тримає висоту
 * за опорною ногою, переносить вагу на неї, хитається на поворотах. Стоячи — дихає, переступає з ноги на ногу,
 * роззирається, гребе землю, стукає пальцями, струшується. Усе плавно змішується (свій стан на кожну хату).
 */
public abstract class HutModelBase extends HierarchicalModel<HutEntity> {
	public record Anims(AnimationDefinition rise, AnimationDefinition sit, AnimationDefinition kick, AnimationDefinition stomp, AnimationDefinition leap,
			AnimationDefinition hop, AnimationDefinition toss, AnimationDefinition fall, AnimationDefinition getup) {
	}

	/** Що пам'ятає кожна хата між кадрами (лише на клієнті). */
	private static final class Motion {
		float age = -1, swing, phase, amount, turn, lean, idle = 1;
	}

	private static final Map<HutEntity, Motion> MOTION = new WeakHashMap<>();
	private static final float STANCE = 0.62F; // частка кроку, коли нога на землі

	private final ModelPart root, hut, body;
	private final ModelPart[] legs, shins, feet;
	private final ModelPart[][] toes; // m, o, i, b
	private final float[] phases, baseL, baseS, lenT, lenS, side, front, footZ, footY;
	private final float stride, amp, q, stroke, lift;

	protected HutModelBase(ModelPart root, String[] prefixes, float[] phases, float stride, float amp) {
		this.root = root;
		this.hut = root.getChild("hut");
		this.body = hut.getChild("body");
		int n = prefixes.length;
		this.legs = new ModelPart[n];
		this.shins = new ModelPart[n];
		this.feet = new ModelPart[n];
		this.toes = new ModelPart[n][4];
		this.baseL = new float[n];
		this.baseS = new float[n];
		this.lenT = new float[n];
		this.lenS = new float[n];
		this.side = new float[n];
		this.front = new float[n];
		this.footZ = new float[n];
		this.footY = new float[n];
		String[] tn = {"_toe_m", "_toe_o", "_toe_i", "_toe_b"};
		float maxZ = 0;
		for (int i = 0; i < n; i++) {
			legs[i] = body.getChild(prefixes[i] + "_leg");
			shins[i] = legs[i].getChild(prefixes[i] + "_shin");
			feet[i] = shins[i].getChild(prefixes[i] + "_foot");
			for (int t = 0; t < 4; t++)
				toes[i][t] = feet[i].hasChild(prefixes[i] + tn[t]) ? feet[i].getChild(prefixes[i] + tn[t]) : null;
			// щойно спечена модель стоїть у початковій позі — запам'ятовуємо кути й довжини
			baseL[i] = legs[i].xRot;
			baseS[i] = shins[i].xRot;
			lenT[i] = shins[i].y;
			lenS[i] = feet[i].y;
			// де ступня стоїть відносно стегна (z назад, y донизу)
			footZ[i] = lenT[i] * Mth.sin(baseL[i]) + lenS[i] * Mth.sin(baseL[i] + baseS[i]);
			footY[i] = lenT[i] * Mth.cos(baseL[i]) + lenS[i] * Mth.cos(baseL[i] + baseS[i]);
			side[i] = Math.signum(legs[i].x); // +x — ліва сторона хати
			maxZ = Math.max(maxZ, Math.abs(legs[i].z));
		}
		for (int i = 0; i < n; i++)
			front[i] = maxZ > 4 ? -Math.signum(legs[i].z) : 0; // +1 — передня нога (перед = −z)
		this.phases = phases;
		this.stride = stride;
		this.amp = amp;
		this.q = n > 0 ? lenT[0] / 22F : 1F;
		float restV = n > 0 ? footY[0] : 0;
		// довжина кроку така, щоб ступня не ковзала: за опорну фазу хата проходить STANCE частину циклу
		// (позиція ходи ≈ 4 на блок, цикл = 2π / stride), але не довше, ніж дозволяє нога
		float noSlip = stride > 0 ? 0.5F * STANCE * (Mth.TWO_PI / (4F * stride)) * 16F : 0;
		this.stroke = amp > 0 ? Math.min(noSlip, 0.34F * restV) : 0;
		this.lift = 0.2F * restV;
	}

	protected abstract Anims anims();

	@Override
	public ModelPart root() {
		return root;
	}

	public ModelPart hutPart() {
		return hut;
	}

	public ModelPart bodyPart() {
		return body;
	}

	/** Двокісткова IK у площині ноги: куди поставити ступню (z назад, y донизу від стегна) → {dL, dS}. */
	private void ik(int i, float z, float y, float[] out) {
		float T = lenT[i], S = lenS[i];
		float d = Mth.clamp(Mth.sqrt(z * z + y * y), Math.abs(T - S) + 0.01F, (T + S) * 0.998F);
		float phi = (float) Math.atan2(z, y);
		float alpha = (float) Math.acos(Mth.clamp((T * T + d * d - S * S) / (2 * T * d), -1, 1));
		float a1 = phi - alpha; // коліно вперед, як у курки
		float kz = T * Mth.sin(a1), ky = T * Mth.cos(a1);
		float a2 = (float) Math.atan2(z - kz, y - ky);
		out[0] = a1 - baseL[i];
		out[1] = (a2 - a1) - baseS[i];
	}

	private static boolean playing(AnimationState s, AnimationDefinition d) {
		return s.isStarted() && s.getAccumulatedTime() < d.lengthInSeconds() * 1000F + 150F;
	}

	/** Плавний «шум» з кількох синусів: −1..1, без різких стрибків. */
	private static float noise(float x, float seed) {
		return Mth.sin(x + seed) * 0.55F + Mth.sin(x * 2.17F + seed * 1.7F) * 0.3F + Mth.sin(x * 4.31F + seed * 0.6F) * 0.15F;
	}

	private static float bell(float u) { // 0 → 1 → 0 на відрізку 0..1
		return u <= 0 || u >= 1 ? 0 : Mth.sin(u * Mth.PI);
	}

	private static float ease(float u) {
		u = Mth.clamp(u, 0, 1);
		return u * u * (3 - 2 * u);
	}

	@Override
	public void setupAnim(HutEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		root().getAllParts().forEach(ModelPart::resetPose);
		Anims a = anims();
		int n = legs.length;
		boolean posing = playing(entity.riseState, a.rise()) || playing(entity.sitState, a.sit()) || playing(entity.fallState, a.fall())
				|| playing(entity.getupState, a.getup());
		boolean acting = playing(entity.kickState, a.kick()) || playing(entity.stompState, a.stomp()) || playing(entity.leapState, a.leap())
				|| playing(entity.hopState, a.hop()) || playing(entity.tossState, a.toss());
		boolean alive = entity.isWalkingState() && !posing;

		// ---------------------------------------------------------- пам'ять хати: фаза кроку, згладжені швидкість і поворот
		Motion mo = MOTION.computeIfAbsent(entity, e -> new Motion());
		float dt = mo.age < 0 ? 0 : Mth.clamp(ageInTicks - mo.age, 0, 3);
		if (mo.age < 0 || ageInTicks != mo.age) {
			float dSwing = mo.age < 0 || Math.abs(limbSwing - mo.swing) > 6 ? 0 : limbSwing - mo.swing;
			float turn = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO);
			mo.turn += (turn - mo.turn) * (1 - (float) Math.exp(-dt * 0.35F));
			float spin = Math.min(Math.abs(mo.turn) / 7F, 1F);
			float target = alive && phases.length > 0 ? Mth.clamp(Math.max(limbSwingAmount * 1.7F, spin * 0.8F), 0, 1) : 0;
			mo.amount += (target - mo.amount) * (1 - (float) Math.exp(-dt * 0.18F));
			// на повороті на місці теж переступає — фаза біжить і без руху вперед
			mo.phase += dSwing * stride + (dSwing < 0.02F ? spin * 0.14F * dt : 0);
			float leanT = alive ? Mth.clamp(-mo.turn * 0.012F, -0.1F, 0.1F) : 0;
			mo.lean += (leanT - mo.lean) * (1 - (float) Math.exp(-dt * 0.12F));
			float idleT = alive && !acting ? 1 : 0;
			mo.idle += (idleT - mo.idle) * (1 - (float) Math.exp(-dt * 0.1F));
			mo.swing = limbSwing;
			mo.age = ageInTicks;
		}
		float m = mo.amount;
		float idle = mo.idle * (1 - m);
		float id = entity.getId() * 0.731F;
		int idi = Math.abs(entity.getId());

		if (alive) {
			// ------------------------------------------------------ хода
			// ступня опорної ноги їде землею прямою лінією назад, перенесена — дугою вперед (IK стегно+гомілка)
			float plant = 0;
			float sc = Mth.clamp(limbSwingAmount * 2F, 0.3F, 1F); // на повороті на місці — дрібні кроки
			float[] dd = new float[2];
			for (int i = 0; i < phases.length && i < n; i++) {
				float s = (mo.phase + phases[i]) / Mth.TWO_PI;
				s -= Mth.floor(s);
				float z, y, dF = 0, curl = 0, spread = 0, w = 0;
				if (s < STANCE) {
					float t = s / STANCE;
					z = footZ[i] + stroke * sc * (-1 + 2 * t);
					y = footY[i] - 0.03F * footY[i] * bell(t); // ледь присідає, приймаючи вагу
					w = bell(Math.min(1, t * 1.25F));
					if (t > 0.84F) { // відштовхується: п'ята догори, пальці ще на землі
						float p = (t - 0.84F) / 0.16F;
						dF = 0.4F * ease(p);
						curl = -0.25F * ease(p);
					}
					plant += Math.max(0, 1 - t / 0.12F);
				} else {
					float u = (s - STANCE) / (1 - STANCE);
					float e = ease(u);
					z = footZ[i] + stroke * sc * (1 - 2 * e);
					y = footY[i] - lift * sc * bell(Math.min(1, u * 1.08F)); // піднімає й несе вперед
					dF = 0.6F * bell(u) - 0.12F * ease((u - 0.8F) / 0.2F);
					curl = 0.8F * bell(Math.min(1, u * 1.3F));
					spread = 0.28F * ease((u - 0.7F) / 0.3F);
				}
				ik(i, z, y, dd);
				float dL = dd[0], dS = dd[1];
				legs[i].xRot += dL * m;
				shins[i].xRot += dS * m;
				feet[i].xRot += (-(dL + dS) + dF) * m; // ступня тримається рівно до землі
				toe(i, curl * m, spread * m);
				body.zRot += side[i] * w * 0.05F * m; // вага — на опорну ногу
				body.x += side[i] * w * 0.9F * q * m;
				body.xRot += front[i] * w * 0.025F * m;
				body.yRot += side[i] * -dL * 0.07F * m; // стегна крутяться за ногою
			}
			body.y += Math.min(plant, 1) * 0.8F * q * m; // щойно ступила — хата трохи осідає
			body.xRot += 0.05F * m;
			body.zRot += mo.lean;

			// ------------------------------------------------------ на місці
			if (idle > 0.01F) {
				float t = ageInTicks;
				// дихає
				body.y += Mth.sin(t * 0.06F) * 0.6F * q * idle;
				body.xRot += Mth.sin(t * 0.06F + 0.8F) * 0.008F * idle;
				// роззирається — хата повільно повертається то туди, то сюди
				body.yRot += noise(t * 0.0045F, id + 5) * 0.11F * idle;
				// переступає з ноги на ногу: вага на одну, друга розслаблена
				if (n >= 2) {
					float ws = Mth.clamp(noise(t * 0.006F, id) * 1.7F, -1, 1);
					body.x += ws * 1.1F * q * idle;
					body.zRot += ws * 0.03F * idle;
					body.y += Math.abs(ws) * 0.35F * q * idle;
					for (int i = 0; i < n; i++) {
						float rel = Math.max(0, -side[i] * ws) * idle;
						legs[i].xRot -= 0.07F * rel;
						shins[i].xRot += 0.16F * rel;
						feet[i].xRot -= 0.09F * rel;
					}
				} else {
					// одна нога: весь час ловить рівновагу, ступня й пальці підправляють
					float bz = noise(t * 0.05F, id) * 0.022F, bx = noise(t * 0.041F, id + 3) * 0.016F;
					body.zRot += bz * idle;
					body.xRot += bx * idle;
					feet[0].zRot -= bz * 0.9F * idle;
					feet[0].xRot -= bx * 0.9F * idle;
					shins[0].xRot += Math.abs(bx) * 2F * idle;
					if (toes[0][1] != null)
						toes[0][1].yRot -= bz * 3F * idle;
					if (toes[0][2] != null)
						toes[0][2].yRot -= bz * 3F * idle;
				}
				// гребе землю лапою (курка!) — двічі-тричі, нахилившись подивитись
				int canScratch = n >= 4 ? 2 : n >= 2 ? n : 0;
				if (canScratch > 0) {
					float cyc = 380F, len = 64F, c = (t + idi * 53) % cyc;
					if (c < len) {
						int leg = (int) ((t + idi * 53) / cyc) % canScratch;
						float u = c / len, env = ease(u / 0.15F) * ease((1 - u) / 0.15F);
						float p = u * 2.6F;
						p -= Mth.floor(p);
						float dL, dS, dig = 0;
						if (p < 0.4F) { // підняла й винесла вперед
							float r = p / 0.4F;
							dL = -0.35F * ease(r);
							dS = 0.55F * bell(r);
						} else { // шкрябнула назад по землі
							float r = (p - 0.4F) / 0.6F;
							dL = -0.35F + 0.7F * ease(r);
							dS = 0.08F * bell(r);
							dig = 0.35F * bell(r);
						}
						float e = env * idle;
						legs[leg].xRot += dL * e;
						shins[leg].xRot += dS * e;
						feet[leg].xRot += (-(dL + dS) + dig * 0.4F) * e;
						toe(leg, dig * e, 0.1F * e);
						body.xRot += 0.07F * e; // дивиться, що нагребла
						body.zRot -= side[leg] * 0.04F * e; // вага на іншу ногу
						body.x -= side[leg] * 1.2F * q * e;
					}
				}
				// стукає пальцями
				float tap = (t + idi * 31) % 230F;
				if (tap < 22) {
					float e = bell(tap / 22F) * Math.max(0, Mth.sin(tap * 0.9F)) * idle;
					int leg = (idi + (int) ((t + idi * 31) / 230F)) % Math.max(1, n);
					if (n > 0)
						toe(leg, -0.35F * e, 0.12F * e);
				}
				// струшується, як квочка, що настовбурчила пір'я
				float sh = (t + idi * 97) % 520F;
				if (sh < 26) {
					float e = (1 - sh / 26F) * ease(sh / 3F) * idle;
					body.zRot += Mth.sin(sh * 1.35F) * 0.04F * e;
					body.xRot += Mth.sin(sh * 1.1F + 1) * 0.015F * e;
					body.y -= e * 0.6F * q;
				}
			}
		}

		animate(entity.riseState, a.rise(), ageInTicks);
		animate(entity.sitState, a.sit(), ageInTicks);
		animate(entity.kickState, a.kick(), ageInTicks);
		animate(entity.stompState, a.stomp(), ageInTicks);
		animate(entity.leapState, a.leap(), ageInTicks);
		animate(entity.hopState, a.hop(), ageInTicks);
		animate(entity.tossState, a.toss(), ageInTicks);
		animate(entity.fallState, a.fall(), ageInTicks);
		animate(entity.getupState, a.getup(), ageInTicks);
	}

	/** Пальці: curl &gt; 0 — підігнуті донизу, &lt; 0 — задерті; spread — розчепірені. */
	private void toe(int i, float curl, float spread) {
		ModelPart[] t = toes[i];
		for (int k = 0; k < 3; k++)
			if (t[k] != null)
				t[k].xRot += curl;
		if (t[3] != null)
			t[3].xRot += curl * 0.6F;
		if (t[1] != null)
			t[1].yRot += spread * Math.signum(t[1].yRot == 0 ? 1 : t[1].yRot);
		if (t[2] != null)
			t[2].yRot += spread * Math.signum(t[2].yRot == 0 ? -1 : t[2].yRot);
	}
}
