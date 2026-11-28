package net.mcreator.mythologyolenchik.settlement;

import java.util.function.IntFunction;

/** The complete outward street is planned before any chunk paints it. A bridge needs two dry banks. */
final class StreetRun {
    record Tile(int height,boolean bridge) {}
    static Tile[] plan(int length,int floor,int flat,IntFunction<int[]> terrain) {
        Tile[] out=new Tile[length+1];int[] g=new int[length+1],water=new int[length+1],grade=new int[length+1];
        for(int i=0;i<=length;i++){int[] c=terrain.apply(i);g[i]=c[0];water[i]=c[1];}
        int[] dryProfile=g.clone();
        for(int i=0;i<=length;i++)if(water[i]>g[i]) {
            int left=i-1,right=i+1;while(left>=0&&water[left]>g[left])left--;while(right<=length&&water[right]>g[right])right++;
            dryProfile[i]=left>=0&&right<=length?(int)Math.round(g[left]+(g[right]-g[left])*(i-left)/(double)(right-left)):left>=0?g[left]:floor;
        }
        for(int i=0;i<=length;i++)grade[i]=StreetGrade.height(i,0,floor,flat,a->dryProfile[Math.max(0,Math.min(length,a))]);
        for(int i=0;i<=Math.min(flat,length);i++)out[i]=new Tile(floor,false);
        for(int i=flat+1;i<=length;) {
            if(water[i]>g[i]) {
                int end=i;while(end<=length&&water[end]>g[end])end++;
                if(end>length||end-i>48)break;
                int deck=Math.max(grade[i-1],grade[end]);
                for(int k=i;k<end;k++)deck=Math.max(deck,water[k]+1);
                if(deck-grade[i-1]>2||deck-grade[end]>2)break;
                boolean deep=false;for(int k=i;k<end;k++)if(deck-g[k]>20)deep=true;if(deep)break;
                // Include both abutments; every column uses this same span, independent of chunk order.
                out[i-1]=new Tile(deck,true);
                for(int k=i;k<=end;k++)out[k]=new Tile(deck,true);
                i=end+1;continue;
            }
            if(g[i]-grade[i]>2||grade[i]-g[i]>3)break;
            out[i]=new Tile(grade[i],false);i++;
        }
        return out;
    }
    private StreetRun() {}
}
