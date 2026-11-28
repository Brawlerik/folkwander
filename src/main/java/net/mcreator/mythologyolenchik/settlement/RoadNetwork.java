package net.mcreator.mythologyolenchik.settlement;

import java.util.*;

/** Зливає паралельні коридори, зберігаючи точні координати та висоти спільного полотна й мосту. */
final class RoadNetwork {
 interface Connector { boolean safe(int[] a, int[] b); }
 private record Match(int i,int j,int endI,int endJ,int score) {}
 static int[] merge(int[] route,List<int[]> roads,Connector connector) {
  int[] result=route;
  for(int[] old:roads) {
   if(old.length<128||result.length<128)continue;
   Map<Long,List<Integer>> grid=new HashMap<>();
   for(int j=0;j<old.length/4;j+=4)grid.computeIfAbsent(key(old[j*4]>>5,old[j*4+1]>>5),k->new ArrayList<>()).add(j);
   Match best=null;int si=-1,sj=-1,li=-1,lj=-1,dir=0;
   for(int i=0;i<result.length/4;i+=4) {
    int x=result[i*4],z=result[i*4+1],near=-1;double distance=32*32;
    for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
     for(int j:grid.getOrDefault(key((x>>5)+dx,(z>>5)+dz),List.of())) {
      double d=Math.pow(x-old[j*4],2)+Math.pow(z-old[j*4+1],2);
      if(d<distance&&Math.abs(result[i*4+2]-old[j*4+2])<=4){distance=d;near=j;}
     }
    if(near<0){si=-1;dir=0;continue;}
    int delta=lj<0?0:near-lj;
    if(si<0||Math.abs(delta)>32||dir!=0&&delta*dir < -4){si=i;sj=near;dir=0;delta=0;}
    if(dir==0&&Math.abs(delta)>=4)dir=Integer.signum(delta);
    li=i;lj=near;
    int span=li-si,shared=Math.abs(lj-sj);
    if(span<32||shared<24||shared>span*1.5+16)continue;
    int[] a=point(result,si),b=point(old,sj),c=point(old,lj),d=point(result,li);
    // В'їзд і виїзд завжди на суші: не прокладаємо з'єднання поперек води.
    if(a[3]!=0||b[3]!=0||c[3]!=0||d[3]!=0)continue;
    int score=span-(int)(Math.hypot(a[0]-b[0],a[1]-b[1])+Math.hypot(c[0]-d[0],c[1]-d[1]));
    if(score>16&&(best==null||score>best.score)) {
     if(!connector.safe(a,b)){si=i;sj=near;dir=0;continue;}
     if(connector.safe(c,d))best=new Match(si,sj,li,lj,score);
    }
   }
   if(best==null)continue;
   List<int[]> joined=new ArrayList<>();
   for(int i=0;i<=best.i;i++)add(joined,point(result,i));
   connect(joined,point(old,best.j));
   int step=best.endJ>=best.j?1:-1;
   for(int j=best.j;j!=best.endJ+step;j+=step)add(joined,point(old,j));
   connect(joined,point(result,best.endI));
   for(int i=best.endI+1;i<result.length/4;i++)add(joined,point(result,i));
   result=new int[joined.size()*4];for(int i=0;i<joined.size();i++)System.arraycopy(joined.get(i),0,result,i*4,4);
  }
  return result;
 }
 private static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
 private static int[] point(int[] p,int i){return Arrays.copyOfRange(p,i*4,i*4+4);}
 private static void add(List<int[]> out,int[] p){if(out.isEmpty()||out.get(out.size()-1)[0]!=p[0]||out.get(out.size()-1)[1]!=p[1])out.add(p);}
 private static void connect(List<int[]> out,int[] to){
  int[] from=out.get(out.size()-1);int x=from[0],z=from[1];int total=Math.abs(to[0]-x)+Math.abs(to[1]-z),done=0;
  while(x!=to[0]||z!=to[1]){
   if(x!=to[0]&&(z==to[1]||Math.abs(to[0]-x)>=Math.abs(to[1]-z)))x+=Integer.signum(to[0]-x);else z+=Integer.signum(to[1]-z);
   done++;add(out,new int[]{x,z,(int)Math.round(from[2]+(to[2]-from[2])*done/(double)Math.max(1,total)),0});
  }
 }
}
