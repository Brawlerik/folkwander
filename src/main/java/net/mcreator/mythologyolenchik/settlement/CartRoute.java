package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

/** A long wagon can pass a waypoint outside the pedestrian radius. Never chase that point in circles. */
final class CartRoute {
    static int advance(List<int[]> points,int cursor,int direction,double x,double y,double z) {
        int index=JourneyPath.advance(points,cursor,direction,x,y,z),step=direction<0?-1:1;
        for(int k=0;k<8&&JourneyPath.valid(index,points.size())&&JourneyPath.valid(index-step,points.size());k++) {
            int[] p=points.get(index),previous=points.get(index-step);
            double dx=x-p[0]-.5,dz=z-p[1]-.5,vx=p[0]-previous[0],vz=p[1]-previous[1],len=vx*vx+vz*vz;
            if(len==0||dx*dx+dz*dz>25||Math.abs(y-p[2]-1)>2||dx*vx+dz*vz<0)break;
            double cross=dx*vz-dz*vx;if(cross*cross>len*6.25)break;
            index+=step;
        }
        return index;
    }
    private CartRoute() {}
}
