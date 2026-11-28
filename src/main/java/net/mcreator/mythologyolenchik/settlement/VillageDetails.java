package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Спільні конструктивні деталі; не займають двері, робочі місця й проходи. */
final class VillageDetails {
	private static BlockState state(net.minecraft.world.level.block.Block block) { return block.defaultBlockState(); }
	private static void empty(Builder b,int x,int y,int z,BlockState state) {
		if(b.inChunk(x,y,z) && b.get(x,y,z).isAir()) b.set(x,y,z,state);
	}

	static void house(Builder b,Culture culture,Palette p,int w,int d,int h,int door) {
		// Кам'яний цоколь і підшивка звисів: дах має видиму товщину й опору.
		for(int x=0;x<w;x++) for(int z=0;z<d;z++)
			if(x==0||x==w-1||z==0||z==d-1) b.set(x,0,z,p.foundation);
		// лобова дошка під звисом — повний блок: кронштейн (верхня половина h-1) упирається в неї, вона — в дах (h+1)
		for(int x=0;x<w;x++) {
			empty(b,x,h,-1,p.planks);
			empty(b,x,h,d,p.planks);
		}
		for(int z=0;z<d;z++) {
			empty(b,-1,h,z,Builder.slab(p.planksSlab,true));
			empty(b,w,h,z,Builder.slab(p.planksSlab,true));
		}
		// кронштейни не ставимо перед вікном (ТЗ II.13): якщо там вікно — кронштейн іде на вугол
		for(int x:new int[]{1,w-2}) for(int z:new int[]{-1,d}) {
			int wz=z<0?0:d-1, bx=x;
			if(openingAt(b,p,x,h,wz)) bx=x==1?0:w-1;
			if(openingAt(b,p,bx,h,wz)) continue;
			empty(b,bx,h-1,z,Builder.stairs(p.planksStairs,z<0?Direction.SOUTH:Direction.NORTH,true));
		}
		// Між кронштейнами — суцільна підшивка верхніми півблоками (не порожнеча), крім місць над вікнами й дверима.
		for(int z:new int[]{-1,d}) {
			int wz=z<0?0:d-1;
			for(int x=2;x<=w-3;x++) {
				if(z<0 && x==door || !b.inChunk(x,h-1,wz)) continue;
				BlockState wall=b.get(x,h-1,wz);
				if(wall.isAir() || wall.is(p.window.getBlock()) || wall.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
						|| wall.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock || wall.is(Blocks.GLASS) || wall.is(Blocks.GLASS_PANE)) continue;
				empty(b,x,h-1,z,Builder.slab(p.planksSlab,true));
			}
		}
		// Координати вікон із плану хати: не читаємо стіну сусіднього, ще не збудованого чанка.
		boolean khata=culture.ukrainian && w>=10 && d>=6;
		for(int x=khata?6:door+2;x<=w-2;x+=3)sill(b,p,x,h,-1);
		if(!khata && door>=3)sill(b,p,door-2,h,-1);
		sill(b,p,khata?(5+w-1)/2:w/2+1,h,d);
		// Ліхтар при вході — під піддашшям, вище голови.
		if(h>=4)empty(b,door,h-1,-1,state(Blocks.LANTERN).setValue(LanternBlock.HANGING,true));
	}
	private static void sill(Builder b,Palette p,int x,int h,int z) {
		empty(b,x,1,z,Builder.slab(p.planksSlab,true));
		empty(b,x,Math.min(h,4),z,Builder.slab(p.planksSlab,false));
	}

	static void yard(Builder b,Culture c,Palette p,int pw,int pd,int by,boolean garden) {
		if(pd-by<3 || pw<10)return;
		// Два широкі проходи: навколо хати й до городу, без заступання робочих місць майстерень.
		for(int z=by;z<pd-1;z++)for(int x=pw/2;x<=pw/2+1;x++) b.set(x,0,z,p.path);
		if(garden)return;
		int z=by+1;
		// Дровітня з низьким похилим дахом, колоті дрова і справжня бочка для запасів.
		for (int x = 1; x <= 4; x++) {
			empty(b,x,3,by,Builder.slab(p.roofSlab,true));
			empty(b,x,3,z,Builder.slab(p.roofSlab,false));
		}
		for (int x : new int[] {1, 4})
			for (int y = 1; y <= 2; y++)
				empty(b,x,y,z,Builder.axis(p.log,Direction.Axis.Y));
		empty(b,2,1,z,Builder.axis(p.log,Direction.Axis.Z));
		empty(b,3,1,z,state(Blocks.BARREL));
		if(pd-by>=5) {
			empty(b,1,1,pd-2,state(Blocks.COMPOSTER));
			empty(b,2,1,pd-2,state(Blocks.POTTED_FERN));
		}
	}

	static void square(Builder b,Culture c,int radius) {
		if(radius<9)return;
		Palette p=c.palette();
		// Крамниці мають сухі мощені майданчики й спільну обхідну доріжку.
		for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++) {
			int edge=Math.max(Math.abs(x),Math.abs(z));
			boolean crossing=Math.abs(x)<=1||Math.abs(z)<=1;
			if(edge==radius-1 && !crossing)
				b.set(radius+x,0,radius+z,(x+z)%4==0?state(Blocks.MOSSY_COBBLESTONE):state(c==Culture.TATAR?Blocks.SMOOTH_SANDSTONE:Blocks.COBBLESTONE));
			if(Math.abs(x)>=4&&Math.abs(x)<=8&&Math.abs(z)>=5&&Math.abs(z)<=8)
				b.set(radius+x,0,radius+z,c==Culture.TATAR?state(Blocks.CUT_SANDSTONE):state(Blocks.PACKED_MUD));
		}
	}

	/** Чи є у стіні (x, wz) вікно/двері на висоті 1..h-1 (читаємо лише в межах чанка). */
	private static boolean openingAt(Builder b,Palette p,int x,int h,int wz) {
		for(int y=1;y<h;y++) {
			if(!b.inChunk(x,y,wz)) return false;
			BlockState wall=b.get(x,y,wz);
			if(wall.is(p.window.getBlock()) || wall.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
					|| wall.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock || wall.is(Blocks.GLASS) || wall.is(Blocks.GLASS_PANE)
					|| wall.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock) return true;
		}
		return false;
	}
}
