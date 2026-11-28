package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.CrossBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Престол і мозаїчна підлога; єдиний іконостас будується разом зі стінами храму. */
final class ChurchInterior {
	static void decorate(Builder b, Culture c, int width, int depth) {
		if (c.shrine == Culture.Shrine.MOSQUE) return;
		// Поліська церква має окрему дзвіницю у своїй ширині; вісь нави не дорівнює width/2.
		int[] priestX = {4,3,6,4,3,6,4};
		int center = priestX[c.shrine.ordinal()];
		int[] priestZ = {13,10,10,13,9,10,10};
		int pz = priestZ[c.shrine.ordinal()];
		// Престол за вратами, біле покриття, свічки й напрестольний хрест.
		int altar = depth-2;
		for(int x=center-1;x<=center+1;x++) {
			if(x==center && altar==pz)continue;
			if(!b.inChunk(x,1,altar)||!b.get(x,1,altar).isAir())continue;
			b.set(x,1,altar,Builder.slab(Blocks.QUARTZ_SLAB.defaultBlockState(),true));
			if(b.get(x,2,altar).isAir())
				b.set(x,2,altar,x==(altar==pz?center-1:center)?DecorBlocks.ZOLOTYI_KHREST.defaultBlockState().setValue(CrossBlock.LOW,false)
						:Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES,2).setValue(CandleBlock.LIT,true));
		}
		boolean stone=c.shrine==Culture.Shrine.BAROQUE||c.shrine==Culture.Shrine.STONE||c.shrine==Culture.Shrine.SMALL;
		if(stone)for(int x=1;x<width-1;x++)for(int z=1;z<depth-1;z++) {
			if(!b.inChunk(x,0,z)||!b.get(x,0,z).is(Blocks.POLISHED_ANDESITE))continue;
			BlockState floor=(Math.abs(x-center)==1 || z%4==0)?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.CALCITE.defaultBlockState();
			b.set(x,0,z,floor);
		}
	}
}
