package net.mcreator.mythologyolenchik.settlement;

import java.util.function.IntUnaryOperator;

/** Незмінний профіль від майдану: не більш ніж три блоки підйому на вісім довжини (віз і воли беруть блок за крок). */
final class StreetGrade {
	/** Місто — уся вулична сітка на рівні майдану: без сходинок, обривів і бордюрів-«змій» на уступах. */
	static final int CITY_FLAT = 1 << 20;

	static int radius(boolean city, int village) {
		return city ? CITY_FLAT : village;
	}

	static int height(int axis,int anchor,int floor,int flatRadius,IntUnaryOperator terrain) {
		int offset=axis-anchor, direction=offset<0?-1:1, distance=Math.max(0,Math.abs(offset)-flatRadius);
		if(distance==0)return floor;
		int cell=distance/8, low=floor, high=floor;
		for(int i=1;i<=cell+1;i++) {
			int sampleDistance=i*8, natural=terrain.applyAsInt(anchor+direction*(flatRadius+sampleDistance));
			// вулиця йде за землею, але положисто (до 2 блоків на 8): рівна бруківка з рідкими сходинками, решту беруть
			// підпірні стінки й цоколі домів
			int limit=sampleDistance/4;
			int target=Math.max(floor-limit,Math.min(floor+limit,natural));
			int next=Math.max(high-2,Math.min(high+2,target));
			low=high; high=next;
		}
		return Math.round(low+(high-low)*(distance%8/8F));
	}
}
