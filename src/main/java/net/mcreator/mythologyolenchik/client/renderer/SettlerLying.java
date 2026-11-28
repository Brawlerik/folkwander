package net.mcreator.mythologyolenchik.client.renderer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;

import net.mcreator.mythologyolenchik.client.model.PoseBlend;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/**
 * Як житель лягає й встає — поворот усього тіла (згинання ніг і рук — у моделі). Спершу сідає трохи позаду себе
 * (на ліжку — розвертається боком), потім відкидається на спину навколо стегон, і ноги лягають уздовж. Кінцева поза в
 * ліжку — точно та, що в грі (vanilla); на землі — на спині, головою туди, звідки прийшов. Вставання — навпаки.
 */
final class SettlerLying {
	private static final float DEG = Mth.DEG_TO_RAD;

	private SettlerLying() {
	}

	private static float bedYaw(Direction d) {
		return switch (d) {
			case SOUTH -> 90;
			case NORTH -> 270;
			case EAST -> 180;
			default -> 0;
		};
	}

	/** Чи малювати цим замість ванільного повороту. */
	static boolean handles(SettlerEntity e, float pt) {
		if (e.corpse())
			return false;
		boolean lying = e.getPose() == Pose.SLEEPING;
		float u = e.lieAmount(pt);
		if (lying)
			return u < 1 || e.getBedOrientation() == null;
		if (u <= 0)
			return false;
		// встає: треба знати, де лежав
		double x = Mth.lerp(pt, e.xo, e.getX()), z = Mth.lerp(pt, e.zo, e.getZ());
		return (e.lieX != 0 || e.lieZ != 0) && (e.lieX - x) * (e.lieX - x) + (e.lieZ - z) * (e.lieZ - z) < 16;
	}

	/** Запам'ятати, як лежить (щоб так само встати). */
	static void remember(SettlerEntity e, float yaw, float pt) {
		if (e.getPose() != Pose.SLEEPING)
			return;
		e.lieX = Mth.lerp(pt, e.xo, e.getX());
		e.lieY = Mth.lerp(pt, e.yo, e.getY());
		e.lieZ = Mth.lerp(pt, e.zo, e.getZ());
		e.lieDir = e.getBedOrientation();
		e.lieYaw = yaw;
	}

	static void apply(SettlerEntity e, PoseStack pose, float yaw, float pt, float sc) {
		boolean lying = e.getPose() == Pose.SLEEPING;
		float u = e.lieAmount(pt);
		Direction dir = lying ? e.getBedOrientation() : e.lieDir;
		float lyYaw = lying ? yaw : e.lieYaw;
		float f4 = e.getEyeHeight(Pose.STANDING) - 0.1F;
		Vector3f t1 = new Vector3f();
		Quaternionf q1;
		if (dir != null) {
			q1 = new Quaternionf().rotationY(bedYaw(dir) * DEG).rotateZ(90 * DEG).rotateY(270 * DEG);
			t1.set(-dir.getStepX() * f4, 0, -dir.getStepZ() * f4);
		} else {
			// на спину, голова — позаду того місця, де стояв (трохи підняти, щоб спина не входила в землю)
			q1 = new Quaternionf().rotationY((180 - lyYaw) * DEG).rotateX(90 * DEG);
			t1.set(0, 0.16F * sc, 0);
		}
		float seatBase = dir != null ? 0 : -0.16F * sc;
		if (lying) {
			if (dir != null) // ванільний рендер уже зсунув тіло на ліжко — повертаємо, зсув є в t1
				pose.translate(dir.getStepX() * f4, 0, dir.getStepZ() * f4);
		} else {
			double x = Mth.lerp(pt, e.xo, e.getX()), y = Mth.lerp(pt, e.yo, e.getY()), z = Mth.lerp(pt, e.zo, e.getZ());
			t1.add((float) (e.lieX - x), (float) (e.lieY - y), (float) (e.lieZ - z));
			seatBase += (float) (e.lieY - y);
		}
		Quaternionf q0 = new Quaternionf().rotationY((180 - yaw) * DEG);
		Vector3f hip = new Vector3f(0, 0.751F * sc, 0);
		Vector3f d = q1.transform(new Vector3f(0, 1, 0));
		Quaternionf qUp = new Quaternionf().rotationTo(d.x, d.y, d.z, 0, 1, 0).mul(q1);
		Vector3f h1 = q1.transform(new Vector3f(hip)).add(t1);
		float seat = seatBase + 0.17F * sc;
		Quaternionf q;
		float px, py, pz;
		if (u < 0.45F) {
			float a = PoseBlend.smooth(u / 0.45F);
			q = new Quaternionf(q0).slerp(qUp, a);
			px = h1.x * a;
			py = Mth.lerp(a, hip.y, seat);
			pz = h1.z * a;
		} else {
			float b = PoseBlend.smooth((u - 0.45F) / 0.55F);
			q = new Quaternionf(qUp).slerp(q1, b);
			px = h1.x;
			py = Mth.lerp(b, seat, h1.y);
			pz = h1.z;
		}
		pose.translate(px, py, pz);
		pose.mulPose(q);
		pose.translate(-hip.x, -hip.y, -hip.z);
	}
}
