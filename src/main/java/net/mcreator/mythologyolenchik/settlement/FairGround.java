package net.mcreator.mythologyolenchik.settlement;

import java.util.*;

/**
 * Рельєф поля ярмарку. Кожне шатро — на власному майданчику, але висоти майданчиків узгоджені між собою: сусідні
 * різняться не більше, ніж відстань між ними (крок — не вище блока), а між входами ведуть стежки по плавній «сітці»
 * висот. Тож хоч яка місцевість — від шатра до шатра можна пройти, ніхто не падає в яму, з якої не вилізти.
 */
final class FairGround {
    static final int WIDTH=49,DEPTH=43,MIN_X=-12,MIN_Z=-4;
    static int index(int x,int z){return (z-MIN_Z)*WIDTH+x-MIN_X;}
    static boolean inside(int x,int z){return x>=MIN_X&&x<MIN_X+WIDTH&&z>=MIN_Z&&z<MIN_Z+DEPTH;}
    static int at(int[] terrain,int x,int z) {
        if(terrain.length==550)return terrain[Math.max(0,Math.min(21,z+2))*25+Math.max(0,Math.min(24,x+1))];
        if(terrain.length!=WIDTH*DEPTH)return 0;
        return terrain[Math.max(0,Math.min(DEPTH-1,z-MIN_Z))*WIDTH+Math.max(0,Math.min(WIDTH-1,x-MIN_X))];
    }
    static int median(int[] terrain,int x0,int z0,int x1,int z1) {
        int[] samples=new int[(x1-x0+1)*(z1-z0+1)];int n=0;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)samples[n++]=at(terrain,x,z);
        Arrays.sort(samples);return samples[n/2];
    }
    static boolean terrace(int[] terrain,int x0,int z0,int x1,int z1,int height) {
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)if(Math.abs(at(terrain,x,z)-height)>7)return false;
        return true;
    }
    static int mask(long seed) {
        Random random=new Random(seed);List<Integer> slots=new ArrayList<>();for(int i=0;i<7;i++)slots.add(i);
        Collections.shuffle(slots,random);int count=5+random.nextInt(4),mask=1<<7;
        for(int i=0;i<count-1;i++)mask|=1<<slots.get(i);return mask;
    }

    /** Згладжений рельєф (середнє в квадраті 2r+1): окремий горбок чи ямка не тягнуть за собою майданчик. */
    static int[] blur(int[] terrain,int r) {
        int[] out=new int[WIDTH*DEPTH];
        for(int z=MIN_Z;z<MIN_Z+DEPTH;z++)for(int x=MIN_X;x<MIN_X+WIDTH;x++) {
            long sum=0;int n=0;
            for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)if(inside(x+dx,z+dz)){sum+=at(terrain,x+dx,z+dz);n++;}
            out[index(x,z)]=Math.round((float)sum/n);
        }
        return out;
    }

    /**
     * Узгодити висоти майданчиків: якщо два майданчики за d клітинок один від одного різняться більш ніж на d — обидва
     * підтягуються назустріч (сходинка між ними — не вище блока на клітинку).
     */
    static void agree(int[] pads,List<int[]> nodes,List<Set<Long>> cells) {
        int n=nodes.size();int[][] gap=new int[n][n];
        for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){gap[i][j]=gap[j][i]=distance(cells.get(i),cells.get(j));}
        for(int pass=0;pass<40;pass++) {
            boolean changed=false;
            for(int i=0;i<n;i++)for(int j=i+1;j<n;j++) {
                int a=nodes.get(i)[0],b=nodes.get(j)[0],limit=Math.max(1,gap[i][j]),diff=pads[a]-pads[b];
                if(Math.abs(diff)<=limit)continue;
                int excess=Math.abs(diff)-limit,down=(excess+1)/2,up=excess/2;
                if(diff>0){pads[a]-=down;pads[b]+=up;}else{pads[a]+=up;pads[b]-=down;}
                changed=true;
            }
            if(!changed)break;
        }
    }
    private static int distance(Set<Long> a,Set<Long> b) {
        int best=Integer.MAX_VALUE;
        for(long p:a)for(long q:b){int d=Math.max(Math.abs(x(p)-x(q)),Math.abs(z(p)-z(q)));if(d<best)best=d;}
        return best==Integer.MAX_VALUE?99:best;
    }
    static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    static int x(long key){return (int)(key>>32);}
    static int z(long key){return (int)key;}

    /**
     * «Сітка» висот поля: майданчики — на своїх висотах (закріплені), решта — якомога ближче до згладженого рельєфу, але
     * так, щоб між будь-якими сусідніми клітинками (і навскіс) був крок не вище блока.
     */
    static int[] field(int[] smooth,Map<Long,Integer> pinned) {
        int[] h=smooth.clone();boolean[] fixed=new boolean[h.length];
        for(var e:pinned.entrySet()){int x=x(e.getKey()),z=z(e.getKey());if(inside(x,z)){h[index(x,z)]=e.getValue();fixed[index(x,z)]=true;}}
        for(int pass=0;pass<80;pass++) {
            boolean changed=false;
            for(int dir=0;dir<2;dir++)
                for(int zi=0;zi<DEPTH;zi++)for(int xi=0;xi<WIDTH;xi++) {
                    int z=dir==0?MIN_Z+zi:MIN_Z+DEPTH-1-zi,x=dir==0?MIN_X+xi:MIN_X+WIDTH-1-xi,i=index(x,z);
                    if(fixed[i])continue;
                    int lo=Integer.MIN_VALUE,hi=Integer.MAX_VALUE;
                    for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if((dx!=0||dz!=0)&&inside(x+dx,z+dz)) {
                        int v=h[index(x+dx,z+dz)];lo=Math.max(lo,v-1);hi=Math.min(hi,v+1);
                    }
                    int v=h[i],next=lo>hi?(lo+hi)/2:Math.max(lo,Math.min(hi,v));
                    if(next!=v){h[i]=next;changed=true;}
                }
            if(!changed)break;
        }
        return h;
    }

    /**
     * Стежка від {@code from} до найближчої вже прокладеної (або до {@code hub}) обходом зайнятих клітинок; дешевше там,
     * де «сітка» ближча до справжньої землі (менше копати й сипати). Порожній список — не дійти.
     */
    static List<Long> route(int[] field,int[] terrain,Set<Long> busy,Set<Long> joined,long from) {
        Map<Long,Double> cost=new HashMap<>();Map<Long,Long> prev=new HashMap<>();
        PriorityQueue<long[]> open=new PriorityQueue<>(Comparator.comparingDouble(a->Double.longBitsToDouble(a[0])));
        cost.put(from,0D);open.add(new long[]{Double.doubleToLongBits(0),from});
        long goal=Long.MIN_VALUE;
        while(!open.isEmpty()) {
            long[] top=open.poll();long c=top[1];double here=Double.longBitsToDouble(top[0]);
            if(here>cost.getOrDefault(c,Double.MAX_VALUE))continue;
            if(joined.contains(c)&&c!=from){goal=c;break;}
            int x=x(c),z=z(c);
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                int nx=x+d[0],nz=z+d[1];long k=key(nx,nz);
                if(!inside(nx,nz)||busy.contains(k)&&!joined.contains(k))continue;
                int h=field[index(nx,nz)];
                double step=1+Math.abs(h-field[index(x,z)])*1.5+Math.min(6,Math.abs(h-at(terrain,nx,nz)))*.35;
                double next=here+step;
                if(next<cost.getOrDefault(k,Double.MAX_VALUE)){cost.put(k,next);prev.put(k,c);open.add(new long[]{Double.doubleToLongBits(next),k});}
            }
        }
        if(goal==Long.MIN_VALUE)return List.of();
        LinkedList<Long> out=new LinkedList<>();
        for(Long c=prev.get(goal);c!=null;c=prev.get(c))out.addFirst(c);
        return out;
    }
    private FairGround() {}
}
