package net.mcreator.mythologyolenchik.settlement;

import java.util.Random;

/** Shared deterministic animation rules. Rewards and payments are decided only by the server. */
public final class FairGameRules {
    public static final int FORTUNE=0,STRONGMAN=1,CUPS=2,WHEEL=3;
    public static final int[] WHEEL_PRIZES={0,1,0,3,0,1,2,6};
    /** Скільки тиків крутиться колесо. Три оберти за десять секунд: сектори видно, а не мигтять кольорами. */
    public static final int WHEEL_TIME=200;
    public static double power(double elapsed) {return Math.max(0,Math.min(100,50-50*Math.cos(Math.max(0,elapsed-10)*Math.PI/30)));}
    public static int swapDuration(int stake){return stake<=1?18:stake<=3?12:7;}
    public static int swaps(int stake){return stake<=1?6:stake<=3?8:11;}
    public static int cupsEnd(int stake){return 45+swapDuration(stake)*swaps(stake);}
    public static int[] pair(long seed,int turn) {
        Random random=new Random(seed+turn*341873128712L);int a=random.nextInt(3),b=(a+1+random.nextInt(2))%3;return new int[]{a,b};
    }
    /** Identity -> position. The ball remains under the same physical cup throughout all swaps. */
    public static int[] order(long seed,int completed) {
        int[] position={0,1,2};
        for(int i=0;i<completed;i++){int[] pair=pair(seed,i);for(int k=0;k<3;k++)if(position[k]==pair[0])position[k]=pair[1];else if(position[k]==pair[1])position[k]=pair[0];}
        return position;
    }
    public static int ballPosition(long seed,int stake,int ball){return order(seed,swaps(stake))[ball];}
    public static double wheelAngle(long seed,double elapsed) {
        int sector=Math.floorMod(seed,8);double t=Math.max(0,Math.min(1,elapsed/WHEEL_TIME));
        return (360*3+(7-sector)*45+22.5)*(1-Math.pow(1-t,3));
    }
    public static int wheelSector(long seed){return Math.floorMod(seed,8);}
    public static double[] cupPose(long seed,int stake,int identity,double elapsed,int phase) {
        int turns=swaps(stake),duration=swapDuration(stake);
        if(phase==3)elapsed=cupsEnd(stake);
        double shuffle=Math.max(0,elapsed-45),part=Math.min(turns,shuffle/duration);int complete=(int)Math.floor(part);
        int[] order=order(seed,complete);double position=order[identity],depth=0,lift=elapsed<35?.28:elapsed<45?.28*(45-elapsed)/10:phase==3?.28:0;
        if(complete<turns&&elapsed>=45) {
            int[] pair=pair(seed,complete);double t=part-complete,ease=(1-Math.cos(t*Math.PI))*.5;
            if(position==pair[0]||position==pair[1]){boolean first=position==pair[0];position+=(first?pair[1]-pair[0]:pair[0]-pair[1])*ease;depth=(first?1:-1)*.12*Math.sin(t*Math.PI);lift+=.035*Math.sin(t*Math.PI);}
        }
        return new double[]{(position-1)*.31,lift,depth};
    }
    private FairGameRules() {}
}
