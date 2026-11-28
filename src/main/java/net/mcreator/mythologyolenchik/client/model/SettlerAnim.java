package net.mcreator.mythologyolenchik.client.model;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/**
 * Те, що анімація жителя пам'ятає між кадрами (лише на клієнті): перехід між позами, інерція рук і корпусу,
 * згладжена швидкість (щоб відчувалися розгін і зупинка), поворот, ковадло поруч з ковалем і удари молота.
 */
public final class SettlerAnim {
	private static final Map<SettlerEntity, SettlerAnim> ALL = new WeakHashMap<>();

	public static SettlerAnim of(SettlerEntity e) {
		return ALL.computeIfAbsent(e, k -> new SettlerAnim());
	}

	/** Частини: root, upper, head, rightArm, leftArm, rightLeg, leftLeg, skirt, skirtFront, skirtBack. */
	final PoseBlend blend = new PoseBlend(10, 12);
	final float[] extras = new float[12];
	final float[] tmpA = new float[10 * 9 + 12], tmpB = new float[10 * 9 + 12];
	final PoseBlend.Spring armR = new PoseBlend.Spring(), armL = new PoseBlend.Spring(), lean = new PoseBlend.Spring(), turn = new PoseBlend.Spring();
	private float lastAge = -1e9F;
	/** Згладжена швидкість ходи і її зміна (за тік). */
	float speed, accel;
	float dt;

	// коваль
	public BlockPos anvil;
	public int anvilChecked = -1000;
	public int lastStrike = Integer.MIN_VALUE;

	private SettlerAnim() {
	}

	/** Скільки тіків минуло від попереднього кадру (0..6; більше — «щойно з'явився»). */
	float step(float age, float amount) {
		dt = age - lastAge;
		if (dt < 0 || dt > 6) {
			dt = 10;
			speed = amount;
			accel = 0;
		} else if (dt > 0) {
			float k = 1 - (float) Math.exp(-dt * 0.35F);
			float ns = speed + (amount - speed) * k;
			float a = (ns - speed) / dt;
			accel += (a - accel) * (1 - (float) Math.exp(-dt * 0.5F));
			speed = ns;
		}
		lastAge = age;
		return dt;
	}

	/** Молот: 0 — піднятий, 1 — удар об ковадло. Спершу коваль кладе заготовку (перші PLACE тіків). */
	public static final float PLACE = 22, HAMMER = 0.32F;

	public static float hammer(float a) {
		if (a < PLACE)
			return 0.25F * PoseBlend.smooth(a / PLACE);
		return Math.abs(Mth.sin((a - PLACE) * HAMMER + 0.2527F));
	}

	/** Номер удару (зростає щоразу, як молот б'є). */
	public static int strike(float a) {
		if (a < PLACE)
			return Integer.MIN_VALUE;
		return (int) Math.floor(((a - PLACE) * HAMMER + 0.2527F - Mth.HALF_PI) / Mth.PI);
	}
}
