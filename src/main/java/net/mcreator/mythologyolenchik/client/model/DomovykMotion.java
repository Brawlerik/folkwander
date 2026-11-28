package net.mcreator.mythologyolenchik.client.model;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

import net.mcreator.mythologyolenchik.entity.DomovykEntity;

/**
 * Жива пластика Домовика поверх ключових анімацій (DomovykAnimations): плавний перехід, коли анімація починається й
 * закінчується (а не стрибок у першу позу); у ході — перевалюється з боку на бік, плечі крутяться назустріч крокам,
 * руки теліпаються з запізненням, на розгоні нахиляється вперед; борода гойдається за головою з інерцією. Коли стоїть
 * без діла — то бороду почухає, то роззирається, то спину випростає, то ногою потупцює.
 */
public final class DomovykMotion {
	private DomovykMotion() {
	}

	private static final class State {
		final PoseBlend blend = new PoseBlend(9, 0);
		final PoseBlend.Spring armR = new PoseBlend.Spring(), armL = new PoseBlend.Spring(), lean = new PoseBlend.Spring(), beardX = new PoseBlend.Spring(),
				beardZ = new PoseBlend.Spring();
		float lastAge = -1e9F, speed;
	}

	private static final Map<DomovykEntity, State> STATES = new WeakHashMap<>();

	private static float win(float u, float len, float in) {
		if (u <= 0 || u >= len)
			return 0;
		return PoseBlend.smooth(Math.min(u, len - u) / in);
	}

	/** Які анімації зараз іде — бітами (для плавного переходу) і чи є хоч одна. */
	private static long playing(DomovykEntity e) {
		AnimationState[] fixed = {e.talkState, e.smokeState, e.rummageState, e.eatState, e.blowState, e.shoveState, e.swapState, e.sweepState, e.sitState, e.dozeState};
		long k = 0;
		int bit = 0;
		for (AnimationState s : fixed)
			k |= (s.isStarted() ? 1L : 0) << bit++;
		for (int i = 1; i < e.activityStates.length; i++)
			k |= (e.activityStates[i] != null && e.activityStates[i].isStarted() ? 1L : 0) << bit++;
		for (int i = 0; i < DomovykAnimations.EXTRA.length && bit < 62; i++)
			k |= (e.extraState(i).isStarted() ? 1L : 0) << bit++;
		return k;
	}

	public static void apply(DomovykEntity e, float limbSwing, float amount, float age, ModelPart body, ModelPart head, ModelPart beard, ModelPart rightArm,
			ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg, ModelPart pipe, ModelPart broom) {
		State st = STATES.computeIfAbsent(e, k -> new State());
		float dt = age - st.lastAge;
		st.lastAge = age;
		if (dt < 0 || dt > 6)
			dt = 7;
		amount = Math.min(1, amount);
		float accel = dt > 6 ? 0 : (amount - st.speed) / Math.max(dt, 0.2F);
		st.speed = amount;
		boolean seated = e.isSitting() || e.isSeatedActivity() || e.getActivity() == DomovykEntity.ACT_SLEEP;
		boolean teleport = e.teleportOutState.isStarted() || e.teleportInState.isStarted();
		long anims = playing(e);

		if (!seated && !teleport) {
			// хода: перевалюється, плечі назустріч крокам, руки з запізненням, на розгоні — вперед
			float walk = limbSwing * 0.9F;
			body.yRot += Mth.sin(walk) * 0.14F * amount;
			head.yRot -= Mth.sin(walk) * 0.09F * amount;
			body.zRot += Mth.cos(walk) * 0.05F * amount;
			head.zRot -= Mth.cos(walk) * 0.04F * amount;
			float swingR = Mth.cos(walk + Mth.PI) * 0.9F * amount, swingL = -swingR;
			rightArm.xRot += st.armR.update(swingR, dt, 0.9F, 0.35F) - swingR;
			leftArm.xRot += st.armL.update(swingL, dt, 0.9F, 0.35F) - swingL;
			rightArm.zRot += 0.12F * amount;
			leftArm.zRot -= 0.12F * amount;
			float lean = st.lean.update(0.12F * amount + Mth.clamp(Math.abs(accel) * 1.5F, 0, 0.2F), dt, 0.5F, 0.45F);
			body.xRot += lean;
			head.xRot -= lean * 0.6F;

			// стоїть без діла — дрібні звички
			float idle = (1 - PoseBlend.smooth(amount / 0.15F)) * (anims == 0 ? 1 : 0);
			if (idle > 0) {
				float u = (age + Math.floorMod(e.getId() * 137, 560)) % 560;
				float w = idle * win(u - 30, 80, 14);
				if (w > 0) { // чухає бороду
					rightArm.xRot += (-1.35F - rightArm.xRot) * w;
					rightArm.yRot += (-0.45F + 0.12F * Mth.sin(u * 0.7F) - rightArm.yRot) * w;
					rightArm.zRot += (0.1F - rightArm.zRot) * w;
					head.xRot -= 0.12F * w;
				}
				w = idle * win(u - 150, 90, 18);
				if (w > 0) // роззирається
					head.yRot += 0.7F * Mth.sin((u - 150) * 0.07F) * w;
				w = idle * win(u - 280, 60, 14);
				if (w > 0) { // випростовує спину, руки за спину
					body.xRot -= 0.32F * w;
					head.xRot += 0.2F * w;
					rightArm.xRot += (0.5F - rightArm.xRot) * w;
					leftArm.xRot += (0.5F - leftArm.xRot) * w;
				}
				w = idle * win(u - 400, 70, 10);
				if (w > 0) // тупцяє ногою
					rightLeg.xRot -= 0.3F * Math.max(0, Mth.sin((u - 400) * 0.55F)) * w;
				w = idle * win(u - 490, 50, 12);
				if (w > 0) { // позіхає: голова назад, руки трохи вгору
					head.xRot -= 0.35F * w;
					rightArm.zRot += 0.35F * w;
					leftArm.zRot -= 0.35F * w;
				}
			}
		}

		// борода — з інерцією за головою й тілом
		float lead = body.xRot + head.xRot, roll = body.zRot + head.zRot;
		beard.xRot += Mth.clamp((st.beardX.update(lead, dt, 0.7F, 0.3F) - lead) * 0.9F, -0.4F, 0.4F);
		beard.zRot += Mth.clamp((st.beardZ.update(roll, dt, 0.7F, 0.3F) - roll) * 0.9F, -0.3F, 0.3F);

		// плавний перехід між анімаціями; зникнення/поява — без затримки
		long key = anims | (seated ? 1L << 62 : 0);
		st.blend.apply(key, age, teleport ? 0.01F : 7, new ModelPart[] {body, head, beard, rightArm, leftArm, rightLeg, leftLeg, pipe, broom}, null);
	}
}
