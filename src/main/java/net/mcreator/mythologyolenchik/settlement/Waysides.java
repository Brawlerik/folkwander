package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/** Малі святині й притулки біля шляху: мають сухий прохід, місце для молитви та відпочинку. */
final class Waysides {
	private static final String KEY="Waysides";
	private Waysides() {}

	static boolean protects(SettlementData data,BlockPos pos) {
		for(var tag:data.global.getList(KEY,10)) {
			int[] box=((CompoundTag)tag).getIntArray("Box");
			if(box.length==6&&pos.getX()>=box[0]&&pos.getY()>=box[1]&&pos.getZ()>=box[2]&&pos.getX()<=box[3]&&pos.getY()<=box[4]&&pos.getZ()<=box[5])return true;
		}
		return false;
	}

	/** Капличка стоїть у полі, на самоті: далеко від сіл, корчем, поштових станцій і ярмарків. */
	private static boolean crowded(SettlementData data,BlockPos at) {
		for(Settlement s:data.all())if(s.center.distSqr(at.atY(s.center.getY()))<Math.pow(s.radius+80,2))return true;
		for(Settlement s:data.inns())if(s.center.distSqr(at.atY(s.center.getY()))<90*90)return true;
		for(String k:new String[]{PostStations.KEY,Fairs.KEY})
			for(var t:data.global.getList(k,10)) {
				int[] b=((CompoundTag)t).getIntArray("Box");
				if(b.length==6&&Math.pow((b[0]+b[3])/2.0-at.getX(),2)+Math.pow((b[2]+b[5])/2.0-at.getZ(),2)<90*90)return true;
			}
		return false;
	}

	static void consider(ServerLevel level,SettlementData data,CompoundTag road,List<int[]> points,int roadIndex) {
		if(points.size()<160)return;
		List<Integer> candidates=new ArrayList<>();
		for(int i=20;i<points.size()-32;i++)if(points.get(i)[3]==1&&points.get(i-1)[3]==0){candidates.add(Math.max(32,i-12));i+=24;}
		int middle=points.size()/2;candidates.add(middle);
		for(int d=320;d<points.size()/2;d+=320){if(middle-d>32)candidates.add(middle-d);if(middle+d<points.size()-32)candidates.add(middle+d);}
		ListTag built=data.global.getList(KEY,10);
		for(int index:candidates) {
			int[] p=points.get(index),a=points.get(Math.max(0,index-6)),b=points.get(Math.min(points.size()-1,index+6));
			if(p[3]!=0)continue;
			BlockPos anchor=new BlockPos(p[0],p[2]+1,p[1]);
			if(!level.isPositionEntityTicking(anchor)||crowded(data,anchor))continue;
			boolean nearby=false;
			for(var tag:built)if(BlockPos.of(((CompoundTag)tag).getLong("Anchor")).distSqr(anchor)<160*160){nearby=true;break;}
			if(nearby)continue;
			double dx=b[0]-a[0],dz=b[1]-a[1],length=Math.max(1,Math.hypot(dx,dz));
			Culture culture=nearestCulture(data,anchor);
			int style=Math.floorMod(Buildings.noise(p[0],p[1],137),3);
			for(int side:new int[]{1,-1})for(int shift:new int[]{0,8,-8}) {
				BlockPos column=new BlockPos(p[0]+(int)Math.round(-dz/length*8*side+dx/length*shift),0,p[1]+(int)Math.round(dx/length*8*side+dz/length*shift));
				if(!level.hasChunkAt(column)||!Trees.ready(level,new net.minecraft.world.level.ChunkPos(column)))continue;
				BlockPos site=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column).below();
				if(level.getNearestPlayer(site.getX()+0.5,site.getY()+1,site.getZ()+0.5,48,false)!=null)continue;
				Direction facing=Math.abs(dz)>Math.abs(dx)?(dz*side>0?Direction.EAST:Direction.WEST):(dx*side>0?Direction.NORTH:Direction.SOUTH);
				BlockPos offset=Builder.toWorld(BlockPos.ZERO,facing,2,0,0),origin=site.subtract(offset);
				Builder builder=new Builder(level,BoundingBox.infinite(),origin,facing);
				if(!suitable(builder))continue;
				prepare(builder);
				build(builder,culture,style);
				boolean signed=true; // дороговкази тепер окремі (RoadSigns), не при капличці
				BlockPos low=builder.world(-2,-3,-4),high=builder.world(5,9,5);
				BoundingBox box=BoundingBox.fromCorners(low,high);
				CompoundTag record=new CompoundTag();record.putLong("Anchor",anchor.asLong());record.putLong("Pray",builder.world(2,1,1).asLong());record.putString("Culture",culture.id);record.putInt("Style",style);
				record.putLong("Origin",origin.asLong());record.putInt("Facing",facing.get2DDataValue());record.putInt("Road",roadIndex);record.putInt("Index",index);record.putBoolean("Signed",signed);
				record.putIntArray("Box",new int[]{box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()});
				built.add(record);data.global.put(KEY,built);data.changed();builder.finish();return;
			}
		}
	}
	private static Culture nearestCulture(SettlementData data,BlockPos pos) {
		Settlement nearest=null;
		for(Settlement s:data.all())if(nearest==null||s.center.distSqr(pos)<nearest.center.distSqr(pos))nearest=s;
		return nearest==null?Culture.NADDNIPRO:nearest.culture;
	}
	private static boolean suitable(Builder b) {
		for(int x=-1;x<=5;x++)for(int z=-4;z<=5;z++) {
			if(z<0&&x!=2)continue;
			int ground=b.ground(x,z);
			if(Math.abs(ground)>1||!b.get(x,ground,z).getFluidState().isEmpty()||b.icyAt(x,ground,z)||!Builder.natural(b.get(x,ground,z)))return false;
			for(int y=1;y<=9;y++) {
				BlockState state=b.get(x,y,z);
				if(state.hasBlockEntity()||!state.getFluidState().isEmpty()||!Builder.natural(state))return false;
				if(Trees.woody(state)&&Trees.built((ServerLevel)b.level,b.world(x,y,z)))return false;
			}
		}
		return true;
	}
	private static void prepare(Builder b) {
		for(int x=-1;x<=5;x++)for(int z=-4;z<=5;z++) {
			if(z<0&&x!=2)continue;
			for(int y=1;y<=12;y++) {
				BlockPos pos=b.world(x,y,z);
				if(Trees.woody(b.get(x,y,z)))Trees.fell((ServerLevel)b.level,pos);
			}
			b.clearNatural(x,1,9,z);b.foundation(x,-1,z,Blocks.COBBLESTONE.defaultBlockState());
			b.set(x,0,z,z<0?Blocks.GRAVEL.defaultBlockState():Blocks.COARSE_DIRT.defaultBlockState());
		}
	}

	/**
	 * Геометрія відокремлена від пошуку місця для перевірки по чанках і рендера.
	 * 0 — капличка-зрубик під шатровим ґонтовим дахом із маківкою й хрестом; 1 — мурована «фігура»: білений стовп
	 * на підмурку, ікона в ніші під дашком, квітник і штахети; 2 — придорожній хрест в обгородці з квітами.
	 * Матеріал за краєм: Наддніпрянщина, степ і Подунав'я — білена мазанка, Поділля — тесаний камінь, Полісся, гори й північ — дерево.
	 */
	static void build(Builder b,Culture culture,int style) {
		boolean tatar=culture==Culture.TATAR;
		BlockState stone=(tatar?Blocks.CUT_SANDSTONE:DecorBlocks.FIELDSTONE).defaultBlockState();
		var palette=culture.palette().copy();
		BlockState log=Builder.axis(palette.log,Direction.Axis.Y);
		BlockState fence=palette.fence.is(DecorBlocks.PALISADE)?Blocks.SPRUCE_FENCE.defaultBlockState():palette.fence;
		BlockState wall=switch(culture){
			case TATAR->Blocks.SMOOTH_SANDSTONE.defaultBlockState();
			case NADDNIPRO,STEP,PODUNAVYA->DecorBlocks.MAZANKA.defaultBlockState();
			case PODILLIA->Blocks.STONE_BRICKS.defaultBlockState();
			default->palette.planks;
		};
		BlockState stairs=tatar?Blocks.SMOOTH_SANDSTONE_STAIRS.defaultBlockState():DecorBlocks.SHINGLES_STAIRS.defaultBlockState();
		BlockState slab=tatar?Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState():DecorBlocks.SHINGLES_SLAB.defaultBlockState();
		BlockState crown=tatar?Blocks.CHISELED_SANDSTONE.defaultBlockState():DecorBlocks.SHINGLES.defaultBlockState();
		BlockState candle=Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES,3).setValue(CandleBlock.LIT,true);
		BlockState[] flowers={Blocks.POPPY.defaultBlockState(),Blocks.CORNFLOWER.defaultBlockState(),Blocks.OXEYE_DAISY.defaultBlockState(),Blocks.DANDELION.defaultBlockState(),Blocks.AZURE_BLUET.defaultBlockState()};
		for(int x=0;x<=4;x++)for(int z=0;z<=4;z++)b.set(x,0,z,stone);
		if(style==0) {
			// зрубик 5×5 на камінному підмурку: кути — колоди, вхід аркою на дорогу, бічні віконця
			for(int y=1;y<=3;y++)for(int x=0;x<=4;x++)for(int z=0;z<=4;z++) {
				if(x>0&&x<4&&z>0&&z<4)continue;
				boolean corner=(x==0||x==4)&&(z==0||z==4);
				b.set(x,y,z,corner&&!tatar?log:wall);
			}
			b.air(2,1,0,2,2,0);
			b.set(2,3,0,Builder.slab(tatar?Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState():Blocks.SPRUCE_SLAB.defaultBlockState(),true));
			for(int x:new int[]{0,4})b.set(x,2,2,tatar?Blocks.SMOOTH_SANDSTONE.defaultBlockState():Blocks.GLASS_PANE.defaultBlockState());
			// вінець із брусів під дахом
			for(int x=0;x<=4;x++)for(int z=0;z<=4;z++)
				if(x==0||x==4||z==0||z==4)b.set(x,4,z,tatar?Blocks.CUT_SANDSTONE.defaultBlockState():Builder.axis(palette.log,(z==0||z==4)&&x>0&&x<4?Direction.Axis.X:x==0||x==4?Direction.Axis.Z:Direction.Axis.Y));
			Buildings.hip(b,stairs,slab,-1,-1,5,5,5,null);
			b.set(2,8,2,crown);
			b.set(2,9,2,tatar?Blocks.LANTERN.defaultBlockState():Builder.facing(DecorBlocks.ZOLOTYI_KHREST.defaultBlockState(),Direction.NORTH));
			// усередині — престіл з іконою, свічки, лампадка під стелею
			b.fill(1,1,3,3,1,3,Builder.slab(tatar?Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState():Blocks.SPRUCE_SLAB.defaultBlockState(),true));
			if(!tatar) {
				b.set(2,2,3,Builder.facing(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON.defaultBlockState(),Direction.NORTH));
				for(int x:new int[]{1,3})b.set(x,2,3,candle);
			} else b.set(2,2,3,Blocks.CHISELED_SANDSTONE.defaultBlockState());
			b.set(2,3,2,Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
			// лавки для подорожніх обабіч і квіти при вході
			b.set(-1,1,1,Builder.facing(DecorBlocks.LAVA.defaultBlockState(),Direction.EAST));
			b.set(5,1,1,Builder.facing(DecorBlocks.LAVA.defaultBlockState(),Direction.WEST));
			for(int z:new int[]{3,4}){b.set(-1,0,z,Blocks.GRASS_BLOCK.defaultBlockState());b.set(-1,1,z,flowers[z%flowers.length]);b.set(5,0,z,Blocks.GRASS_BLOCK.defaultBlockState());b.set(5,1,z,flowers[(z+2)%flowers.length]);}
		} else if(style==1) {
			// «фігура»: підмурок, стовп, ікона в ніші під дашком, хрест на шатрі
			b.fill(1,1,2,3,1,4,stone);
			b.set(2,1,1,Builder.stairs(tatar?Blocks.SANDSTONE_STAIRS.defaultBlockState():Blocks.STONE_BRICK_STAIRS.defaultBlockState(),Direction.SOUTH,false));
			BlockState pillar=tatar?Blocks.CUT_SANDSTONE.defaultBlockState():culture==Culture.PODILLIA?Blocks.STONE_BRICKS.defaultBlockState():DecorBlocks.MAZANKA.defaultBlockState();
			b.fill(2,2,3,2,6,3,pillar);
			if(!tatar) {
				b.set(2,4,2,Builder.facing(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON.defaultBlockState(),Direction.NORTH));
				b.set(2,5,2,Builder.stairs(stairs,Direction.SOUTH,false));
				for(int x:new int[]{1,3})b.set(x,2,2,candle);
			} else {
				b.set(2,4,3,Blocks.CHISELED_SANDSTONE.defaultBlockState());
				b.set(2,4,2,Blocks.LANTERN.defaultBlockState());
			}
			Buildings.hip(b,stairs,slab,1,2,3,4,7,null);
			b.set(2,7,3,pillar);
			b.set(2,8,3,crown);
			b.set(2,9,3,tatar?Blocks.LANTERN.defaultBlockState():Builder.facing(DecorBlocks.ZOLOTYI_KHREST.defaultBlockState(),Direction.NORTH));
			// квітник довкола підмурку й штахети, спереду вільно
			for(int x=0;x<=4;x++)for(int z=1;z<=5;z++) {
				boolean bed=(x==0||x==4)&&z>=2&&z<=4;
				if(bed){b.set(x,0,z,Blocks.GRASS_BLOCK.defaultBlockState());b.set(x,1,z,flowers[Math.floorMod(x*3+z,flowers.length)]);}
			}
			for(int z=1;z<=5;z++){b.set(-1,1,z,fence);b.set(5,1,z,fence);}
			for(int x=0;x<=4;x++)b.set(x,1,5,fence);
			b.set(0,1,0,Builder.facing(DecorBlocks.LAVA.defaultBlockState(),Direction.EAST));
			b.set(4,1,0,Builder.facing(DecorBlocks.LAVA.defaultBlockState(),Direction.WEST));
		} else {
			// хрест на камені в обгородці, всередині квіти й свічки; вхід — від дороги
			if(!tatar) {
				b.set(2,1,3,stone);
				b.set(2,2,3,Builder.facing(DecorBlocks.KHREST.defaultBlockState(),Direction.NORTH));
				// Модель KHREST уже має дашок і рушник, що звисає з поперечки.
			} else {
				b.set(2,1,3,stone);
				b.fill(2,2,3,2,3,3,Blocks.CHISELED_SANDSTONE.defaultBlockState());
				b.set(2,4,3,Builder.slab(Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState(),false));
			}
			for(int x=1;x<=3;x++)for(int z=2;z<=4;z++) {
				if(x==2&&z==3)continue;
				b.set(x,0,z,Blocks.GRASS_BLOCK.defaultBlockState());
				b.set(x,1,z,z==3?candle:flowers[Math.floorMod(x+z*2,flowers.length)]);
			}
			for(int x=0;x<=4;x++)for(int z=1;z<=5;z++)
				if((x==0||x==4||z==1||z==5)&&!(z==1&&x==2))b.set(x,1,z,fence);
			b.set(5,1,3,Builder.facing(DecorBlocks.LAVA.defaultBlockState(),Direction.WEST));
			b.set(5,1,5,fence);b.set(5,2,5,Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,false));
		}
	}

	/** Паломник сам заходить під дах і молиться, потім повертається до того самого курсора дороги. */
	static boolean prayerStop(ServerLevel level,SettlerEntity person,CompoundTag journey) {
		long now=level.getGameTime();
		if(journey.contains("WayGoal")) {
			BlockPos goal=BlockPos.of(journey.getLong("WayGoal"));
			if(journey.getLong("WayUntil")>0) {
				person.getNavigation().stop();person.travelActivity(SettlerEntity.PRAY);
				if(now>=journey.getLong("WayUntil")){journey.putLong("WaySeen",goal.asLong());journey.remove("WayGoal");journey.remove("WayUntil");}
				return true;
			}
			if(now-journey.getLong("WayStart")>600){journey.putLong("WaySeen",goal.asLong());journey.remove("WayGoal");return false;}
			if(person.blockPosition().closerThan(goal,2)){journey.putLong("WayUntil",now+120);person.getNavigation().stop();}
			else person.getNavigation().moveTo(goal.getX()+0.5,goal.getY(),goal.getZ()+0.5,0.8);
			return true;
		}
		for(var tag:SettlementData.get(level).global.getList(KEY,10)) {
			CompoundTag record=(CompoundTag)tag;BlockPos goal=BlockPos.of(record.getLong("Pray"));
			if(journey.contains("WaySeen")&&journey.getLong("WaySeen")==goal.asLong()||!person.blockPosition().closerThan(goal,12)||!level.isPositionEntityTicking(goal))continue;
			if((person.culture()==Culture.TATAR)!=(Culture.byId(record.getString("Culture"))==Culture.TATAR))continue;
			journey.putLong("WayGoal",goal.asLong());journey.putLong("WayStart",now);return true;
		}
		return false;
	}
}
