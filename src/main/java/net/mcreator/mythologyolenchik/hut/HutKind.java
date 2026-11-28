package net.mcreator.mythologyolenchik.hut;

import net.minecraft.util.StringRepresentable;

/**
 * Види хатинок: мала на одній нозі (скаче), звичайна на двох, велика на чотирьох і головна — болотяна на довжелезних ногах (бос).
 * Геометрія — в HutShapes (згенерована), тут — сила й поведінка.
 */
public enum HutKind implements StringRepresentable {
	SMALL("small", 2.0F, 4.0F, 70, 0.3, 6, 4, 4.0),
	MEDIUM("medium", 2.6F, 5.5F, 140, 0.28, 9, 8, 4.6),
	LARGE("large", 4.2F, 6.5F, 240, 0.24, 12, 12, 5.6),
	BOSS("boss", 3.0F, 11.0F, 300, 0.3, 12, 6, 6.2);

	public final String id;
	public final float width, height;
	public final double health, speed, damage, armor, reach;

	HutKind(String id, float width, float height, double health, double speed, double damage, double armor, double reach) {
		this.id = id;
		this.width = width;
		this.height = height;
		this.health = health;
		this.speed = speed;
		this.damage = damage;
		this.armor = armor;
		this.reach = reach;
	}

	@Override
	public String getSerializedName() {
		return id;
	}

	public int[] size() {
		return HutShapes.SIZE[ordinal()];
	}

	public int[] heart() {
		return HutShapes.HEART[ordinal()];
	}

	/** Межі шаблону відносно серця (локальні). */
	public int minX() {
		return -heart()[0];
	}

	public int maxX() {
		return size()[0] - 1 - heart()[0];
	}

	public int minZ() {
		return -heart()[1];
	}

	public int maxZ() {
		return size()[2] - 1 - heart()[1];
	}

	public int sizeY() {
		return size()[1];
	}

	/** Висота ніг у блоках (на такій висоті стоїть підлога, коли хата на ногах). */
	public int legBlocks() {
		return HutShapes.LEG_HEIGHT[ordinal()] / 16;
	}

	public float legHeight() {
		return HutShapes.LEG_HEIGHT[ordinal()] / 16F;
	}

	public int riseTicks() {
		return HutShapes.RISE_TICKS[ordinal()];
	}

	public String[] templates() {
		return HutShapes.TEMPLATES[ordinal()];
	}

	public static HutKind byId(int i) {
		HutKind[] v = values();
		return v[Math.floorMod(i, v.length)];
	}
}
