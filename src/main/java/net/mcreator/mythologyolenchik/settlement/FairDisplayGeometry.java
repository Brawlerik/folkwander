package net.mcreator.mythologyolenchik.settlement;

import java.util.*;

/** The same real mesh is used by the game renderer and offline previews. Coordinates are in blocks, Y up. */
public final class FairDisplayGeometry {
    public record Face(float[][] vertices,int tile,int color,float alpha,boolean glow) {}
    private final List<Face> faces=new ArrayList<>();
    public static List<Face> scene(int kind,double elapsed,int phase,long seed,int stake,int ball,int score,int vision) {
        FairDisplayGeometry m=new FairDisplayGeometry();
        if(kind==1)m.striker(elapsed,phase,score);
        else if(kind==3)m.wheel(elapsed,phase,seed);
        else {m.table(kind==0);if(kind==0)m.crystal(elapsed,phase,vision);else m.cups(elapsed,phase,seed,stake,ball);}
        return m.faces;
    }
    private void face(float[][] p,int tile,int color,float alpha,boolean glow){faces.add(new Face(p,tile,color,alpha,glow));}
    private void box(double x,double y,double z,double w,double h,double d,int tile,int color) {
        float x0=(float)x,y0=(float)y,z0=(float)z,x1=(float)(x+w),y1=(float)(y+h),z1=(float)(z+d);
        face(new float[][]{{x0,y1,z1},{x1,y1,z1},{x1,y1,z0},{x0,y1,z0}},tile,color,1,false);
        face(new float[][]{{x0,y0,z0},{x1,y0,z0},{x1,y0,z1},{x0,y0,z1}},tile,color,1,false);
        face(new float[][]{{x1,y0,z0},{x0,y0,z0},{x0,y1,z0},{x1,y1,z0}},tile,color,1,false);
        face(new float[][]{{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}},tile,color,1,false);
        face(new float[][]{{x0,y0,z0},{x0,y0,z1},{x0,y1,z1},{x0,y1,z0}},tile,color,1,false);
        face(new float[][]{{x1,y0,z1},{x1,y0,z0},{x1,y1,z0},{x1,y1,z1}},tile,color,1,false);
    }
    private void table(boolean fortune) {
        for(double x:new double[]{-.48,.38})for(double z:new double[]{-.33,.23})box(x,0,z,.10,.87,.10,0,0xffffff);
        box(-.54,.78,-.39,1.08,.12,.78,0,0xffffff);box(-.50,.90,-.36,1,.05,.72,fortune?3:2,fortune?0x815ba8:0x386857);
        for(double x:new double[]{-.5,.43})box(x,.70,.30,.07,.14,.05,1,0xffffff);
    }
    private void crystal(double elapsed,int phase,int vision) {
        box(-.20,.95,-.20,.40,.06,.40,1,0xffe5a5);box(-.15,1.01,-.15,.30,.07,.30,2,0x4b345e);
        double glow=phase==1?Math.min(1,elapsed/40):phase==3?1:.2;
        if(glow>.4) {
            box(-.15,1.18,-.12,.30,.018,.24,2,0x639177);
            if(vision==1){box(-.10,1.20,-.07,.20,.13,.14,0,0xffe0a2);box(-.12,1.33,-.08,.24,.025,.16,2,0x685063);box(-.08,1.355,-.06,.16,.025,.12,2,0x685063);box(-.025,1.20,.07,.05,.10,.015,2,0x251c32);}
            else for(int i=0;i<3;i++){double x=-.11+i*.075,z=(i%2)*.06-.06;box(x,1.20,z,.065,.08,.07,0,0xffe4a6);box(x-.01,1.28,z-.01,.085,.02,.09,2,0x5d4875);}
            for(int i=0;i<7;i++){double a=elapsed*.025+i*Math.PI*2/7;box(Math.sin(a)*.16,1.27+Math.cos(a*2)*.06,Math.cos(a)*.16,.018,.018,.018,5,0xa5ffeb);}
        }
        // Vanilla glass is a pixel-textured cube, not a smooth sphere or an emissive shell.
        box(-.25,1.08,-.25,.50,.50,.50,4,0xffffff);
    }
    private void cups(double elapsed,int phase,long seed,int stake,int ball) {
        for(int identity=0;identity<3;identity++) {
            double[] p=FairGameRules.cupPose(seed,stake,identity,elapsed,phase);double x=p[0],y=.97+p[1],z=p[2],r=.095;
            box(x-r,y,z-r,r*2,.025,r*2,1,0xdfc487);
            box(x-r,y+.025,z-r,.018,.17,r*2,0,0xffffff);box(x+r-.018,y+.025,z-r,.018,.17,r*2,0,0xffffff);
            box(x-r,y+.025,z-r,r*2,.17,.018,0,0xffffff);box(x-r,y+.025,z+r-.018,r*2,.17,.018,0,0xffffff);
            box(x-r,y+.19,z-r,r*2,.025,r*2,0,0xffffff);
            box(x+r,y+.05,z-.038,.065,.018,.076,1,0xdfc487);box(x+r+.045,y+.05,z-.038,.02,.10,.076,1,0xdfc487);box(x+r,y+.132,z-.038,.065,.018,.076,1,0xdfc487);
            if(identity==ball&&(elapsed<45||phase==3))box(x-.025,.95,z-.025,.05,.05,.05,5,0x80c71f);
        }
    }
    private void striker(double elapsed,int phase,int score) {
        box(-.65,0,-.4,1.3,.14,1.1,0,0xffffff);box(.19,.14,-.2,.25,3.3,.20,0,0xffffff);
        box(.22,.35,.005,.19,2.9,.035,2,0x273f54);
        for(int i=0;i<10;i++)box(.24,.38+i*.29,.045,.15,.018,.018,1,i>=8?0xffdb75:0xffffff);
        box(.04,3.40,-.29,.55,.08,.38,0,0xffffff);box(.18,3.48,-.17,.27,.12,.18,1,0xe6c86c);box(.14,3.46,-.20,.35,.04,.24,1,0xffdf85);
        double raised=phase==3?score/100.0*Math.min(1,Math.max(0,elapsed)/12):0;
        box(.20,.38+raised*2.7,.04,.23,.08,.10,1,0xffc766);
        box(-.30,.14,.60,.35,.11,.32,2,0x484247);
        double power=phase==1?FairGameRules.power(elapsed):phase==3?score*Math.max(0,1-elapsed/6):0,angle=Math.toRadians(80-power*.8);
        int begin=faces.size();box(-.22,.15,.22,.055,.84,.055,0,0xffffff);box(-.35,.92,.10,.32,.22,.30,2,0xa6a5a1);
        for(int i=begin;i<faces.size();i++)for(float[] v:faces.get(i).vertices){double y=v[1]-.15,z=v[2]-.22;v[1]=(float)(.15+y*Math.cos(angle)-z*Math.sin(angle));v[2]=(float)(.22+y*Math.sin(angle)+z*Math.cos(angle));}
    }
    private static boolean wheelPixel(int x,int y){return x>=-8&&x<8&&y>=-8&&y<8&&Math.abs(x+.5)+Math.abs(y+.5)<=11.5;}
    private void wheel(double elapsed,int phase,long seed) {
        box(-.45,0,-.32,.90,.15,.64,0,0xffffff);box(-.09,.15,-.10,.18,1.65,.18,0,0xffffff);
        double rotation=Math.toRadians(phase==0?0:FairGameRules.wheelAngle(seed,phase==3?FairGameRules.WHEEL_TIME:elapsed));
        int[] colors={0x3c44aa,0xfed83d,0x8932b8,0xf9801d,0x5e7c16,0x3ab3da,0xb02e26,0x80c71f};
        int start=faces.size();
        // A 16-pixel wooden wheel: every edge is a square step, like Minecraft item sprites and grindstones.
        for(int y=-8;y<8;y++)for(int x=-8;x<8;) {
            if(!wheelPixel(x,y)){x++;continue;}
            boolean rim=!wheelPixel(x-1,y)||!wheelPixel(x+1,y)||!wheelPixel(x,y-1)||!wheelPixel(x,y+1);
            int sector=Math.floorMod((int)Math.floor(Math.atan2(x+.5,y+.5)/(Math.PI/4)),8),color=rim?0xffffff:colors[sector],tile=rim?0:3;
            int end=x+1;
            while(end<8&&wheelPixel(end,y)) {
                boolean edge=!wheelPixel(end-1,y)||!wheelPixel(end+1,y)||!wheelPixel(end,y-1)||!wheelPixel(end,y+1);
                int other=Math.floorMod((int)Math.floor(Math.atan2(end+.5,y+.5)/(Math.PI/4)),8);
                if(edge!=rim||!rim&&other!=sector)break;end++;
            }
            box(x*.105,1.63+y*.105,-.03,(end-x)*.105,.105,.16,tile,color);x=end;
        }
        // виграш сектора (число й іконку смарагду) малює FairAttractionRenderer.wheelLabels — разом з колесом
        for(int i=start;i<faces.size();i++)for(float[] v:faces.get(i).vertices){double x=v[0],y=v[1]-1.63;v[0]=(float)(x*Math.cos(rotation)+y*Math.sin(rotation));v[1]=(float)(1.63-x*Math.sin(rotation)+y*Math.cos(rotation));}
        box(-.08,1.55,.13,.16,.16,.05,2,0xd8d8d8);
        box(-.12,2.53,.14,.24,.10,.07,2,0xb02e26);box(-.075,2.46,.14,.15,.07,.07,2,0xb02e26);box(-.028,2.40,.14,.056,.06,.07,2,0xb02e26);
    }
}
