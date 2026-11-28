package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Верх великого старого дерева над житлом: стовбур, що звужується, 5–6 товстих гілок навсібіч і широка крона
 * (видно здалеку). Листя ставиться лише в повітря — нічого не перетирає.
 */
final class GreatTree {
	static final int BROAD = 0, CONIFER = 1, DEAD = 2;

	private GreatTree() {}

	static void crown(Builder b, BlockState bark, BlockState leaves, int from, int top, long seed, int reach, int style) {
		var r = RandomSource.create(seed);
		for (int y = from; y <= top; y++) {
			int rr = y < top - 4 ? 2 : 1;
			for (int x = -rr; x <= rr; x++)
				for (int z = -rr; z <= rr; z++)
					if (x * x + z * z <= rr * rr + 1)
						b.set(x, y, z, bark);
		}
		if (style == CONIFER) {
			// ялиця: стовбур угору ще на 7, ярусами конус лап
			b.fill(0, top + 1, 0, 0, top + 7, 0, bark);
			for (int y = from + 1; y <= top + 8; y++) {
				int tier = (top + 9 - y);
				double rad = Math.min(reach, tier * .6 + (y % 2 == 0 ? 1.2 : 0));
				blob(b, 0, y, 0, rad, .6, leaves, r, .85);
			}
			return;
		}
		int limbs = 5 + r.nextInt(2);
		double a0 = r.nextDouble() * Math.PI * 2;
		for (int i = 0; i < limbs; i++) {
			double angle = a0 + i * Math.PI * 2 / limbs + (r.nextDouble() - .5) * .6;
			int start = from + 1 + r.nextInt(Math.max(1, top - from - 2));
			int len = reach - 2 + r.nextInt(3);
			double x = 0, z = 0, y = start, cos = Math.cos(angle), sin = Math.sin(angle);
			var axis = Math.abs(cos) > Math.abs(sin) ? Direction.Axis.X : Direction.Axis.Z;
			for (int s = 1; s <= len; s++) {
				x += cos;
				z += sin;
				if (s % 2 == 0)
					y += 1;
				b.set((int) Math.round(x), (int) Math.round(y), (int) Math.round(z), Builder.axis(bark, axis));
				if (s == len / 2 && style != DEAD) {
					// бічна гілка вгору з власним кущем листя
					double sa = angle + (r.nextBoolean() ? .9 : -.9);
					double bx = x, bz = z, by = y;
					for (int k = 0; k < 3; k++) {
						bx += Math.cos(sa);
						bz += Math.sin(sa);
						by += 1;
						b.set((int) Math.round(bx), (int) Math.round(by), (int) Math.round(bz), Builder.axis(bark, Direction.Axis.Y));
					}
					blob(b, (int) Math.round(bx), (int) Math.round(by) + 1, (int) Math.round(bz), 3.2, 2.2, leaves, r, .8);
				}
			}
			int ex = (int) Math.round(x), ey = (int) Math.round(y), ez = (int) Math.round(z);
			if (style == DEAD)
				blob(b, ex, ey + 1, ez, 2.2, 1.5, leaves, r, .3);
			else
				blob(b, ex, ey + 1, ez, 3.6 + r.nextDouble(), 2.6, leaves, r, .78);
		}
		if (style != DEAD) {
			// суцільний дах крони, щоб окремі кулі злилися в одне велике дерево
			blob(b, 0, top + 2, 0, reach + .5, 3.4, leaves, r, .7);
			blob(b, 0, top + 4, 0, reach * .6, 2.6, leaves, r, .85);
		}
	}

	/** Листяна брила з рваним краєм: ядро щільне, край розріджений. */
	static void blob(Builder b, int cx, int cy, int cz, double rx, double ry, BlockState leaves, RandomSource r, double density) {
		int ix = (int) Math.ceil(rx), iy = (int) Math.ceil(ry);
		for (int dx = -ix; dx <= ix; dx++)
			for (int dz = -ix; dz <= ix; dz++)
				for (int dy = -iy; dy <= iy; dy++) {
					double d = (dx * dx + dz * dz) / (rx * rx) + dy * dy / (ry * ry);
					if (d > 1 || d > .55 && r.nextDouble() > density)
						continue;
					if (b.get(cx + dx, cy + dy, cz + dz).isAir())
						b.set(cx + dx, cy + dy, cz + dz, leaves);
				}
	}
}
