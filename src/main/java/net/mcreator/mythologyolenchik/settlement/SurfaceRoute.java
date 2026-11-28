package net.mcreator.mythologyolenchik.settlement;

import java.util.*;

/** A hillside road follows the surface. An impossible climb is never replaced by a trench or trestle. */
final class SurfaceRoute {
    interface Terrain { int[] at(int x,int z); }
    interface Obstacle { boolean at(int x,int z); }
    private record Visit(int state,double cost,double estimate) {}
    private static final int[][] MOVES={{1,0},{2,1},{1,1},{1,2},{0,1},{-1,2},{-1,1},{-2,1},{-1,0},{-2,-1},{-1,-1},{-1,-2},{0,-1},{1,-2},{1,-1},{2,-1}};
    private static final int DIRECTIONS=MOVES.length;
    private SurfaceRoute() {}

    /** Feasible height intervals; fixed bridge decks remain fixed. No height may escape its earthwork bounds. */
    static boolean fit(double[] target,int[] ground,boolean[] fixed) {
        int n=target.length;if(n==0)return false;
        double[] lo=new double[n],hi=new double[n];
        for(int i=0;i<n;i++){lo[i]=fixed[i]?target[i]:ground[i]-1;hi[i]=fixed[i]?target[i]:ground[i]+2;}
        return fit(target,lo,hi);
    }
    static boolean fit(double[] target,double[] lower,double[] upper) {
        int n=target.length;if(n==0)return false;
        double[] lo=lower.clone(),hi=upper.clone();
        for(int i=1;i<n;i++){lo[i]=Math.max(lo[i],lo[i-1]-.5);hi[i]=Math.min(hi[i],hi[i-1]+.5);if(lo[i]>hi[i]+1e-6)return false;}
        for(int i=n-2;i>=0;i--){lo[i]=Math.max(lo[i],lo[i+1]-.5);hi[i]=Math.min(hi[i],hi[i+1]+.5);if(lo[i]>hi[i]+1e-6)return false;}
        target[0]=Math.max(lo[0],Math.min(hi[0],target[0]));
        for(int i=1;i<n;i++)target[i]=Math.max(Math.max(lo[i],target[i-1]-.5),Math.min(Math.min(hi[i],target[i-1]+.5),target[i]));
        return true;
    }

    /** Four-block grid with heading, checked along every edge. Returns cardinal, contiguous block coordinates. */
    static List<int[]> find(int sx,int sz,int tx,int tz,Terrain terrain,Obstacle blocked,Runnable budget) {
        int rise=Math.abs(terrain.at(sx,sz)[0]-terrain.at(tx,tz)[0]);
        for(int pad:new int[]{Math.max(48,rise*2),Math.max(128,rise*4)}) {
            List<int[]> route=search(sx,sz,tx,tz,Math.min(320,pad),terrain,blocked,budget);
            if(route!=null)return route;
        }
        return null;
    }
    private static List<int[]> search(int sx,int sz,int tx,int tz,int pad,Terrain t,Obstacle blocked,Runnable budget) {
        final int step=4;
        int minX=Math.min(sx,tx)-pad,minZ=Math.min(sz,tz)-pad;
        int w=(Math.abs(tx-sx)+2*pad)/step+2,h=(Math.abs(tz-sz)+2*pad)/step+2;
        if((long)w*h>150_000)return null;
        int start=((sx-minX)/step)+((sz-minZ)/step)*w,goal=((tx-minX)/step)+((tz-minZ)/step)*w;
        int n=w*h*DIRECTIONS;double[] costs=new double[n];Arrays.fill(costs,Double.POSITIVE_INFINITY);
        int[] parents=new int[n];Arrays.fill(parents,-1);BitSet closed=new BitSet(n);
        PriorityQueue<Visit> open=new PriorityQueue<>(Comparator.comparingDouble(Visit::estimate));
        for(int d=0;d<DIRECTIONS;d++){costs[start*DIRECTIONS+d]=0;open.add(new Visit(start*DIRECTIONS+d,0,0));}
        Map<Long,Boolean> edges=new HashMap<>();int found=-1,expanded=0;
        while(!open.isEmpty()) {
            if((expanded&127)==0)budget.run();
            Visit visit=open.poll();int state=visit.state;if(closed.get(state))continue;closed.set(state);
            int cell=state/DIRECTIONS,dir=state%DIRECTIONS,cx=cell%w,cz=cell/w;
            if(cell==goal){found=state;break;}
            if(++expanded>240_000)return null;
            int x=cell==start?sx:minX+cx*step,z=cell==start?sz:minZ+cz*step;
            for(int d=0;d<DIRECTIONS;d++) {
                double angle=Math.atan2(MOVES[d][1],MOVES[d][0])-Math.atan2(MOVES[dir][1],MOVES[dir][0]);
                double turn=Math.abs(Math.atan2(Math.sin(angle),Math.cos(angle)));if(turn>.81)continue;
                int nx=cx+MOVES[d][0],nz=cz+MOVES[d][1];if(nx<0||nz<0||nx>=w||nz>=h)continue;
                int nc=nx+nz*w,ns=nc*DIRECTIONS+d;if(closed.get(ns))continue;
                int xx=nc==goal?tx:minX+nx*step,zz=nc==goal?tz:minZ+nz*step;
                long key=((long)Math.min(cell,nc)<<32)^(Math.max(cell,nc)&0xffffffffL);
                if(!edges.computeIfAbsent(key,k->safe(x,z,xx,zz,t,blocked)))continue;
                double length=Math.hypot(xx-x,zz-z),grade=Math.abs(t.at(xx,zz)[0]-t.at(x,z)[0])/Math.max(1,length);
                double next=visit.cost+length*(1+grade*2)+turn*1.4;
                if(next>=costs[ns])continue;costs[ns]=next;parents[ns]=state;
                double estimate=Math.max(Math.hypot(tx-xx,tz-zz),Math.abs(t.at(xx,zz)[0]-t.at(tx,tz)[0])*2);
                open.add(new Visit(ns,next,next+estimate));
            }
        }
        if(found<0)return null;
        List<int[]> nodes=new ArrayList<>();
        for(int s=found;s>=0;s=parents[s]){int c=s/DIRECTIONS;nodes.add(new int[]{c==start?sx:c==goal?tx:minX+(c%w)*step,c==start?sz:c==goal?tz:minZ+(c/w)*step});}
        Collections.reverse(nodes);
        // Only round a corner if the rounded path still fits the actual hillside.
        List<int[]> out=new ArrayList<>();
        for(int i=1;i<nodes.size();i++)append(out,nodes.get(i-1),nodes.get(i));
        return out;
    }
    static boolean safe(int x,int z,int xx,int zz,Terrain t,Obstacle blocked) {
        double length=Math.hypot(xx-x,zz-z);int a=t.at(x,z)[0],b=t.at(xx,zz)[0];
        if(Math.abs(b-a)>length*.5+0.01)return false;
        int steps=Math.max(1,(int)Math.ceil(length));
        for(int i=0;i<=steps;i++) {
            double f=i/(double)steps;int px=(int)Math.round(x+(xx-x)*f),pz=(int)Math.round(z+(zz-z)*f);double y=a+(b-a)*f;
            if(blocked.at(px,pz))return false;
            int[] c=t.at(px,pz);if(c[1]>c[0]||c[0]-y>1.5||y-c[0]>2.5)return false;
        }
        return true;
    }
    static void append(List<int[]> out,int[] a,int[] b) {
        int x=a[0],z=a[1];if(out.isEmpty())out.add(new int[]{x,z});
        while(x!=b[0]||z!=b[1]){if(x!=b[0]&&(z==b[1]||Math.abs(b[0]-x)>=Math.abs(b[1]-z)))x+=Integer.signum(b[0]-x);else z+=Integer.signum(b[1]-z);out.add(new int[]{x,z});}
    }
}
