package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

/** Чистий курсор маршруту: рухається лише вперед і не перескакує невідвідані повороти чи мости. */
final class JourneyPath {
	static boolean valid(int index,int size) { return index>=0&&index<size; }
	static int advance(List<int[]> points,int index,int direction,double x,double y,double z) {
		int step=direction<0?-1:1;
		while(valid(index,points.size())) {
			int[] p=points.get(index);
			double dx=p[0]+0.5-x,dz=p[1]+0.5-z;
			if(dx*dx+dz*dz>2.25||Math.abs(p[2]+1-y)>2.5)break;
			index+=step;
		}
		return index;
	}
	static int nearest(List<int[]> points,double x,double z) {
		int best=0;double distance=Double.MAX_VALUE;
		for(int i=0;i<points.size();i++) {
			int[] p=points.get(i);double dx=p[0]+0.5-x,dz=p[1]+0.5-z;
			if(dx*dx+dz*dz<distance){distance=dx*dx+dz*dz;best=i;}
		}
		return best;
	}
}
