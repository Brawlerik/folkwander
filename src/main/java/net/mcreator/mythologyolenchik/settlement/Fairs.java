package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Великий ярмарок: ярмаркове поле посеред довгого шляху між двома селами. Стоїть постійно (брама з вивіскою, тин уздовж
 * шляху, вісім яток, жердина, кінський торг, столи під навісом), а раз на десять днів з самого ранку туди сходяться купці з
 * обох сіл (кожен — своє ремесло, у восьмій ятці — крамар із заморським крамом), покупці, музика й циган із кіньми. Над
 * ятками — смугасті полотнища, на прилавках — товар, на жердині — стрічки, на столах — димить мангал. Надвечір усі
 * розходяться шляхом по домівках, крам знімають.
 *
 * Локальні координати (z&lt;0 — бік шляху): поле x 0..22, z 0..18; брама x 9..13 на z=-1; ятки по 4 блоки: північний ряд
 * задом на z=1, прилавок на z=4; південний — прилавок на z=14, зад на z=17; прохід z 5..13, поперечний — x 10..12.
 */
final class Fairs {
	static final String KEY = "Fairs", NPC = "Fair", HORSE = "FairHorse";
	static final int PERIOD = 10, OPEN = 7, CLOSE = 17;
	static final int MERCHANT = 0, VISITOR = 1, MUSICIAN = 2, DEALER = 3, HOST=4;
	static final int BUY_HORSE = 134, HORSE_PRICE = 9;
	/** Оплатити гру в розмові: PLAY — звичайна плата, PLAY+1/+3/+5 — ставка в наперстки. */
	static final int PLAY = 160;
	private static final int[] STALL_X = {0, 5, 14, 19};
	private static final Profession[] WARES = {Profession.POTTER, Profession.COOPER, Profession.WEAVER, Profession.SMITH, Profession.BEEKEEPER, Profession.FARMER,
			Profession.FISHER, Profession.FARMER};
	private static final int VISITORS = 8;

	private Fairs() {
	}

	// ------------------------------------------------------------------ записи

	static boolean protects(SettlementData data, BlockPos pos) {
		for (var tag : data.global.getList(KEY, 10)) {
			int[] box = ((CompoundTag) tag).getIntArray("Box");
			if (box.length == 6 && pos.getX() >= box[0] && pos.getY() >= box[1] && pos.getZ() >= box[2] && pos.getX() <= box[3] && pos.getY() <= box[4]
					&& pos.getZ() <= box[5])
				return true;
		}
		return false;
	}

	@Nullable
	private static CompoundTag record(ServerLevel l, String id) {
		for (var tag : SettlementData.get(l).global.getList(KEY, 10))
			if (((CompoundTag) tag).getString("Id").equals(id))
				return (CompoundTag) tag;
		return null;
	}

	private static Builder builder(ServerLevel l, CompoundTag r) {
		return new Builder(l, BoundingBox.infinite(), BlockPos.of(r.getLong("Origin")), Direction.from2DDataValue(r.getInt("Facing")));
	}

	static boolean fairDay(CompoundTag r, long day) {
		return Math.floorMod(day + r.getInt("Shift"), PERIOD) == 0;
	}

	/** Ярмарок триває два дні: з 7:00 першого дня до 17:00 другого (уночі ятки стоять, горять ліхтарі). */
	static final int HOURS = 24 + CLOSE - OPEN;

	/** День, коли почався ярмарок, що йде зараз (чи почнеться сьогодні); -1 — нема. */
	static long start(ServerLevel l, CompoundTag r) {
		long day = Village.day(l);
		return fairDay(r, day) ? day : fairDay(r, day - 1) ? day - 1 : -1;
	}

	/** Найдовше, на скільки годин можна відкласти відлік, поки ставлять намети (потім ярмарок іде як є). */
	static final int SETUP_HOURS = 6;

	/** Години від ранку першого дня ярмарку за годинником (без поправки на ставлення наметів). */
	private static double rawHours(ServerLevel l, CompoundTag r) {
		long s = start(l, r);
		return s < 0 ? -99 : (l.getDayTime() - s * 24000L) / 1000.0 - (OPEN - 6);
	}

	/**
	 * Скільки годин іде ярмарок (до відкриття — від'ємне); -99 — ярмарку нема. Два дні ярмарку рахуються від миті, коли
	 * всі намети, загін і майдан уже стоять: поки ставлять — годинник ярмарку стоїть на нулі (але не довше SETUP_HOURS).
	 */
	static double hours(ServerLevel l, CompoundTag r) {
		double raw = rawHours(l, r);
		if (raw < 0 || !r.getBoolean("Tents"))
			return raw;
		double delay = r.contains("ReadyH") ? Math.max(0, r.getDouble("ReadyH")) : raw;
		return raw - Math.min(SETUP_HOURS, delay);
	}

	/** Чи вже всі, хто ставить (купці, конячник, музика, господарі шатер), поставили своє. */
	private static boolean allPitched(CompoundTag r) {
		int need = (r.getInt("Mask") & 0xff) | 1 << PEN | 1 << SQUARE | (r.contains("PMask") && r.getBoolean("Pavilions") ? (r.getInt("PMask") & 0x3f) << 10 : 0);
		return (r.getInt("BuiltMask") & need) == need;
	}

	static boolean open(ServerLevel l, CompoundTag r) {
		double t = hours(l, r);
		return t >= 0 && t < HOURS;
	}

	static boolean active(ServerLevel level,String id){CompoundTag fair=record(level,id);return fair!=null&&open(level,fair);}

	static boolean isFairgoer(SettlerEntity e) {
		return e.getPersistentData().contains(NPC, 10);
	}

	private static int role(SettlerEntity e) {
		return e.getPersistentData().getCompound(NPC).getInt("Role");
	}

	// ------------------------------------------------------------------ де ставити

	/** Раз на 10 секунд для кожного готового шляху. */
	static void consider(ServerLevel level, SettlementData data, CompoundTag road, List<int[]> points, int roadIndex) {
		consider(level, data, road, points, roadIndex, -1);
	}

	/**
	 * Шукає місце для поля вздовж шляху. around &lt; 0 — звичайний пошук довкола середини шляху; інакше — довкола цієї точки
	 * (команда /olenchik yarmarok tut: без вимог до довжини шляху, віддалі від інших ярмарків і гравців). Повертає, чи поставили.
	 */
	static boolean consider(ServerLevel level, SettlementData data, CompoundTag road, List<int[]> points, int roadIndex, int around) {
		boolean force = around >= 0;
		ListTag built = data.global.getList(KEY, 10);
		for (var tag : built)
			if (((CompoundTag) tag).getInt("Road") == roadIndex && !force)
				return false;
		if (points.size() < (force ? 19 : 130))
			return false;
		int middle = force ? around : points.size() / 2, edge = force ? 8 : 35;
		for (int k = 0; k < (force ? 17 : 15); k++) {
			int index = middle + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * (force ? 6 : 14);
			if (index < edge || index >= points.size() - edge)
				continue;
			int[] p = points.get(index), a = points.get(index - 8), b = points.get(index + 8);
			if ((p[3] != 0&&p[3]!=4) || (a[3] != 0&&a[3]!=4) || (b[3] != 0&&b[3]!=4))
				continue;
			BlockPos anchor = new BlockPos(p[0], p[2] + 1, p[1]);
			if (!level.isPositionEntityTicking(anchor) || data.near(anchor, force ? 30 : 45) != null || Waysides.protects(data, anchor) || PostStations.protects(data, anchor))
				continue;
			boolean crowded = false;
			for (var tag : built)
				if (BlockPos.of(((CompoundTag) tag).getLong("Anchor")).distSqr(anchor) < (force ? 60 * 60 : 400 * 400))
					crowded = true;
			for (String other : new String[] {"Waysides", PostStations.KEY})
				for (var tag : data.global.getList(other, 10))
					if (BlockPos.of(((CompoundTag) tag).getLong("Anchor")).distSqr(anchor) < 50 * 50)
						crowded = true;
			if (crowded) {
				if (force)
					continue;
				return false;
			}
			double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1, Math.hypot(dx, dz));
			// поле — кроків за дев'ять від шляху, а як там горбок чи дерева — трохи далі
			for (int off : new int[] {9, 12, 15, 20, 25})
			for (int side : new int[] {1, -1}) {
				BlockPos column = new BlockPos(p[0] + (int) Math.round(-dz / len * off * side), 0, p[1] + (int) Math.round(dx / len * off * side));
				Direction facing = Math.abs(dz) > Math.abs(dx) ? (dz * side > 0 ? Direction.EAST : Direction.WEST) : (dx * side > 0 ? Direction.NORTH : Direction.SOUTH);
				BlockPos site = column.atY(Trees.ground(level,column.getX(),column.getZ()));
				BlockPos origin = site.subtract(Builder.toWorld(BlockPos.ZERO, facing, 11, 0, 0));
				Builder bd = new Builder(level, BoundingBox.infinite(), origin, facing);
				if (!loaded(level, bd) || !force && level.getNearestPlayer(site.getX() + 0.5, site.getY(), site.getZ() + 0.5, 56, false) != null || !suitable(bd, force))
					continue;
				Settlement sa = nearest(data, points.get(0)), sb = nearest(data, points.get(points.size() - 1));
				if (sa == null || sb == null || sa == sb)
					return false;
				Culture culture = sa.center.distSqr(anchor) < sb.center.distSqr(anchor) ? sa.culture : sb.culture;
				// поле лишається звичайним лугом: намети, браму й загін ставлять самі люди в ярмарковий день
				// Survey first. The workers level only their individual pads.
				bd.finish();
				CompoundTag r = new CompoundTag();
				r.putBoolean("Tents", true);r.putBoolean("Pavilions",true);
				survey(bd,r);
				r.putString("Id", UUID.randomUUID().toString().substring(0, 8));
				r.putLong("Anchor", anchor.asLong());
				r.putLong("Origin", origin.asLong());
				r.putInt("Facing", facing.get2DDataValue());
				r.putInt("Road", roadIndex);
				r.putInt("Index", index);
				r.putString("Culture", culture.id);
				r.putInt("A", sa.id);
				r.putInt("B", sb.id);
				// перший ярмарок — за два-три дні, далі раз на десять
				r.putInt("Shift", Math.floorMod(-(int) (Village.day(level) + 2 + level.random.nextInt(2)), PERIOD));
				BoundingBox box = BoundingBox.fromCorners(bd.world(-13,-16,-5),bd.world(37,26,39));
				r.putIntArray("Box", new int[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
				built.add(r);
				data.global.put(KEY, built);
				data.changed();
				return true;
			}
		}
		return false;
	}

	@Nullable
	private static Settlement nearest(SettlementData data, int[] p) {
		Settlement best = null;
		double bd = Double.MAX_VALUE;
		for (Settlement s : data.all()) {
			double d = Math.hypot(s.center.getX() - p[0], s.center.getZ() - p[1]);
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		return best != null && bd < best.radius + 80 ? best : null;
	}

	private static boolean loaded(ServerLevel l, Builder b) {
		for (int[] c : new int[][] {{-13,-5},{37,-5},{-13,39},{37,39},{11,-10}}) {
			BlockPos w = b.world(c[0], 0, c[1]);
			if (!l.isLoaded(w) || !Trees.ready(l, new ChunkPos(w)))
				return false;
		}
		return true;
	}

	/**
	 * Звичайна природна ділянка: горбки й ямки до чотирьох блоків (їх зрівняють), дерева (їх зрубають), кілька калюж —
	 * можна; не можна — чужі будови, шлях, ставок чи крига.
	 */
	private static boolean suitable(Builder b, boolean force) {
		// Обмір як є; кожен намет і павільйон окремо: чи його майданчик на звичайній землі (до семи блоків горбка чи ями
		// зрівняють і зсиплють укоси). Не вийшло кілька — їх того дня просто не ставлять; поле не годиться лише тоді,
		// коли нема де стати майдану чи загону або наметів замало.
		CompoundTag plan=new CompoundTag();
		plan.putBoolean("Tents",true); plan.putBoolean("Pavilions",true);
		plan.putString("Culture",Culture.NADDNIPRO.id);plan.putString("Id","plan");
		layout(b,plan,0L);
		String square=blocked(b,plan,SQUARE),pen=blocked(b,plan,PEN);
		int[] ground=plan.getIntArray("Ground"),pads=plan.getIntArray("Pads");
		int tents=Integer.bitCount(plan.getInt("Mask")&0xff);
		int mid=FairGround.median(ground,9,7,13,12);
		if(square!=null)lastReason="майдан: "+square;
		else if(Math.abs(pads[SQUARE]-mid)>9)lastReason="майдан на урвищі";
		else if(pen!=null&&!force)lastReason="загін: "+pen;
		else if(tents<(force?1:2))lastReason="наметів стає лише "+tents+" з 8";
		else {lastReason="";return true;}
		LOG.info("[olenchik] ярмарок: місце біля {} не підходить — {}",b.world(11,0,9).toShortString(),lastReason);
		return false;
	}

	private static void survey(Builder b,CompoundTag r) {
		int[] terrain=new int[FairGround.WIDTH*FairGround.DEPTH];
		for(int z=FairGround.MIN_Z;z<FairGround.MIN_Z+FairGround.DEPTH;z++)for(int x=FairGround.MIN_X;x<FairGround.MIN_X+FairGround.WIDTH;x++)terrain[FairGround.index(x,z)]=soil(b,x,z);
		r.putIntArray("Ground",terrain);
	}

	/**
	 * Висота ґрунту в колонці поля. Колись обмір брав за «землю» дах торішнього шатра (полотно, жердини, килими), і нові
	 * майданчики виходили всі на одній висоті в повітрі, а ґрунт ніхто не підсипав — «земля ж уже тут». Тепер ідемо вниз
	 * крізь усе, що не є ґрунтом, до справжньої землі.
	 */
	private static int soil(Builder b,int x,int z) {
		int g=b.ground(x,z);
		for(int y=g;y>g-14;y--)if(soilLike(b.get(x,y,z)))return y;
		return g;
	}
	private static boolean soilLike(BlockState s) {
		return s.is(Blocks.DIRT_PATH)||s.is(Blocks.FARMLAND)||!s.isAir()&&!s.canBeReplaced()&&!Builder.tree(s)&&s.getFluidState().isEmpty()&&Builder.natural(s);
	}

	/** Чи стоїть майданчик групи на звичайній землі: під ним нема шляху, ставка, чужої будови чи посадженого дерева. */
	private static String blocked(Builder b,CompoundTag r,int g) {
		java.util.Map<Long,Integer> columns=new java.util.LinkedHashMap<>();
		for(Builder.Rec pc:pieces(b,r,g))columns.put(((long)pc.x()<<32)^(pc.z()&0xffffffffL),pad(r,g,pc.x(),pc.z()));
		for(var entry:columns.entrySet()) {
			int x=(int)(entry.getKey()>>32),z=(int)(long)entry.getKey(),target=entry.getValue(),ground=terrain(r,x,z);
			if(Math.abs(ground)>24)return "круча";
			BlockState top=b.get(x,ground,z);
			if(top.is(Blocks.DIRT_PATH)&&!trodden(r,x,z))return "шлях";
			if(!Builder.natural(top))return "будова ("+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(top.getBlock())+")";
			if(!b.get(x,ground+1,z).getFluidState().isEmpty()&&!b.get(x,ground+3,z).getFluidState().isEmpty())return "вода";
			for(int y=ground+1;y<=Math.max(ground,target)+6;y++) {
				BlockState st=b.get(x,y,z);
				if(st.getBlock() instanceof FairCanvasBlock||st.getBlock() instanceof FairAttractionBlock||fairLeftover(st))continue; // торішнє своє — приберуть
				if(st.hasBlockEntity()||!Builder.natural(st))
					return "будова ("+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock())+")";
				if(Trees.woody(st)&&Trees.built((ServerLevel)b.level,b.world(x,y,z),false))return "посаджене дерево";
			}
		}
		return null;
	}
	/** Те, що лишається від ярмарку (жердини, килими, ліхтарі, бочки…), — не чужа будова. */
	private static boolean fairLeftover(BlockState s) {
		Block k=s.getBlock();
		return k==Blocks.SPRUCE_FENCE||k==Blocks.SPRUCE_FENCE_GATE||k instanceof net.minecraft.world.level.block.CarpetBlock||k==Blocks.LANTERN||k==Blocks.BARREL||k==Blocks.HAY_BLOCK
				||k==Blocks.SPRUCE_SLAB||k==Blocks.CANDLE||k==Blocks.CAMPFIRE||k instanceof net.minecraft.world.level.block.BannerBlock||k instanceof net.minecraft.world.level.block.WallBannerBlock;
	}
	static boolean pavilion(CompoundTag r,int role) {return !r.contains("PMask")||(r.getInt("PMask")&(1<<role))!=0;}

	/** Чому останнє місце не підійшло — для /olenchik yarmarok tut і для журналу. */
	static String lastReason="";
	private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
	private static int count(CompoundTag r) {return r.contains("Mask")?Integer.bitCount(r.getInt("Mask")):8;}
	private static int activeSlot(CompoundTag r,int index) {
		int mask=r.contains("Mask")?r.getInt("Mask"):255;
		for(int i=0;i<8;i++)if((mask&(1<<i))!=0&&index--==0)return i;return 7;
	}
	private static int offset(CompoundTag r,String key,int slot) {int[] a=r.getIntArray(key);return slot<a.length?a[slot]:0;}
	private static int terrain(CompoundTag r,int x,int z) {return FairGround.at(r.getIntArray("Ground"),x,z);}
	private static int pad(CompoundTag r,int g,int x,int z) {
		int i=g>=10?g:g==SQUARE?(z<1?16:x>=14?17:SQUARE):g;
		return offset(r,"Pads",i);
	}
	/** Прямокутник клітинок поля. */
	private static java.util.Set<Long> rect(int x0,int z0,int x1,int z1) {
		java.util.Set<Long> out=new java.util.LinkedHashSet<>();
		for(int x=Math.min(x0,x1);x<=Math.max(x0,x1);x++)for(int z=Math.min(z0,z1);z<=Math.max(z0,z1);z++)out.add(FairGround.key(x,z));
		return out;
	}
	/** Клітинки, які займає майданчик (pad): шатро, загін, частини майдану, павільйон із піддашком. */
	private static java.util.Set<Long> padCells(CompoundTag r,int pad) {
		if(pad<PEN){int x=stallX(pad)+offset(r,"Dx",pad),z=(north(pad)?1:14)+offset(r,"Dz",pad);return rect(x,z,x+3,z+3);}
		if(pad==PEN)return rect(1,7,8,11);
		if(pad==SQUARE)return rect(9,7,13,12);
		if(pad==16)return rect(9,-1,13,0);
		if(pad==17)return rect(15,7,22,11);
		int[] a=FairPavilions.point(pad-10,0,-1),c=FairPavilions.point(pad-10,7,8);
		return rect(a[0],a[1],c[0],c[1]);
	}
	/** Вхід (клітинки перед майданчиком), звідки веде стежка; null — без стежки. */
	private static int[][] entrance(CompoundTag r,int pad) {
		if(pad<PEN){int x=stallX(pad)+offset(r,"Dx",pad),z=north(pad)?5+offset(r,"Dz",pad):13+offset(r,"Dz",pad);return new int[][]{{x+1,z},{x+2,z}};}
		if(pad==PEN)return new int[][]{{9,9},{9,10}};
		if(pad==17)return new int[][]{{14,9},{14,10}};
		if(pad>=10&&pad<16)return new int[][]{FairPavilions.point(pad-10,3,-2),FairPavilions.point(pad-10,4,-2)};
		return null;
	}
	/** Група, що прокладає стежку до майданчика. */
	private static int padGroup(int pad){return pad==16||pad==17?SQUARE:pad;}
	private static boolean active(int mask,int pmask,int p){return !(p<PEN&&(mask&(1<<p))==0||p>=10&&p<16&&(pmask&(1<<(p-10)))==0);}

	/**
	 * Розкладка поля на сьогодні. Кожен майданчик — на своїй висоті (медіана ґрунту під ним), але сусідні узгоджені:
	 * різниця не більша за відстань між ними, тож між шатрами — не урвище, а схил, яким можна пройти. Далі «сітка» висот
	 * для всього поля і стежки (у два блоки) від кожного входу до брами — по ній, крок не вище блока. Нічого не
	 * відкидається через горби: рівняють; пропускають лише те, що стоїть на воді, на шляху чи на чужій будові.
	 */
	private static void layout(Builder b,CompoundTag r,long seed) {
		// рельєф — щоразу живий: минулий ярмарок уже підрівняв інші майданчики
		survey(b,r);
		int[] ground=r.getIntArray("Ground"),dx=new int[8],dz=new int[8],pads=new int[18];
		java.util.Random random=new java.util.Random(seed);
		int mask=r.getString("Id").equals("plan")?255:FairGround.mask(seed);
		int northX=random.nextInt(2)-1,southX=random.nextInt(2),northZ=-random.nextInt(2),southZ=random.nextInt(2);
		for(int slot=0;slot<8;slot++){dx[slot]=north(slot)?northX:southX;dz[slot]=north(slot)?northZ:southZ;}
		r.putIntArray("Dx",dx);r.putIntArray("Dz",dz);
		int[] own=new int[18];
		for(int p:new int[]{0,1,2,3,4,5,6,7,PEN,SQUARE,10,11,12,13,14,15,16,17}) {
			java.util.Set<Long> cells=padCells(r,p);int[] h=new int[cells.size()];int n=0;
			for(long c:cells)h[n++]=terrain(r,FairGround.x(c),FairGround.z(c));
			java.util.Arrays.sort(h);pads[p]=own[p]=h[n/2];
		}
		r.putInt("Mask",mask);r.putIntArray("Pads",pads);r.putInt("LayoutVersion",3);r.putInt("Prepared",0);r.putInt("Felled",0);r.putInt("BuiltMask",0);r.remove("ReadyH");
		r.remove("PMask");r.remove("Paths");
		// що стоїть на воді, шляху, чужій будові — того сьогодні нема
		for(int slot=0;slot<8;slot++)if((mask&(1<<slot))!=0&&blocked(b,r,slot)!=null)mask&=~(1<<slot);
		if((mask&0xff)==0)mask=1<<7;
		int pmask=0;
		for(int role=0;role<6;role++)if(blocked(b,r,10+role)==null)pmask|=1<<role;
		r.putInt("Mask",mask);r.putInt("PMask",pmask);
		// узгодити висоти; майданчик, який довелося б підняти чи опустити більш ніж на 9 блоків від його землі, — пропустити
		for(int round=0;round<4;round++) {
			List<int[]> nodes=new ArrayList<>();List<java.util.Set<Long>> cells=new ArrayList<>();
			for(int p=0;p<18;p++)if(active(mask,pmask,p)){nodes.add(new int[]{p});cells.add(padCells(r,p));}
			System.arraycopy(own,0,pads,0,18);
			FairGround.agree(pads,nodes,cells);
			boolean dropped=false;
			for(int[] node:nodes){int p=node[0];
				if(Math.abs(pads[p]-own[p])<=9)continue;
				if(p<PEN&&Integer.bitCount(mask&0xff)>1){mask&=~(1<<p);dropped=true;}
				else if(p>=10&&p<16){pmask&=~(1<<(p-10));dropped=true;}
			}
			if(!dropped)break;
		}
		r.putInt("Mask",mask);r.putInt("PMask",pmask);r.putIntArray("Pads",pads);
		// «сітка» висот і стежки
		java.util.Map<Long,Integer> pinned=new java.util.HashMap<>();java.util.Set<Long> busy=new java.util.HashSet<>();
		List<Integer> order=new ArrayList<>();
		for(int p=0;p<18;p++) {
			if(!active(mask,pmask,p))continue;
			for(long c:padCells(r,p)){pinned.put(c,pads[p]);busy.add(c);}
			if(entrance(r,p)!=null)order.add(p);
		}
		for(int g=0;g<16;g++)for(Builder.Rec pc:pieces(b,r,g))busy.add(FairGround.key(pc.x(),pc.z()));
		int[] field=FairGround.field(FairGround.blur(ground,2),pinned);
		java.util.Set<Long> joined=new java.util.LinkedHashSet<>();java.util.Map<Long,Integer> owner=new java.util.LinkedHashMap<>();
		// від брами вглиб — головна вулиця до жердини
		for(int z=1;z<=6;z++)for(int x=10;x<=12;x++){long k=FairGround.key(x,z);if(!busy.contains(k)){joined.add(k);owner.put(k,SQUARE);}}
		order.sort(java.util.Comparator.comparingInt(p->{int[] e=entrance(r,p)[0];return Math.abs(e[0]-11)+Math.abs(e[1]-1);}));
		for(int p:order) {
			int[][] ent=entrance(r,p);long from=FairGround.key(ent[0][0],ent[0][1]);
			if(busy.contains(from)||!FairGround.inside(ent[0][0],ent[0][1]))continue;
			List<Long> way=FairGround.route(field,ground,busy,joined,from);
			List<Long> all=new ArrayList<>(way);
			for(int[] e:ent){long k=FairGround.key(e[0],e[1]);if(!busy.contains(k)&&FairGround.inside(e[0],e[1]))all.add(k);}
			// у два блоки: поруч із кожною клітинкою стежки — ще одна, поперек ходу
			for(int i=0;i<way.size();i++) {
				long c=way.get(i),n=i+1<way.size()?way.get(i+1):c,q=i>0?way.get(i-1):c;
				boolean alongX=FairGround.x(n)!=FairGround.x(c)||FairGround.x(q)!=FairGround.x(c);
				long side=alongX?FairGround.key(FairGround.x(c),FairGround.z(c)+1):FairGround.key(FairGround.x(c)+1,FairGround.z(c));
				if(!busy.contains(side)&&FairGround.inside(FairGround.x(side),FairGround.z(side)))all.add(side);
			}
			for(long c:all)if(joined.add(c))owner.put(c,padGroup(p));
		}
		int[] paths=new int[owner.size()*4];int i=0;
		for(var e:owner.entrySet()){int x=FairGround.x(e.getKey()),z=FairGround.z(e.getKey());paths[i++]=x;paths[i++]=z;paths[i++]=e.getValue();paths[i++]=field[FairGround.index(x,z)];}
		r.putIntArray("Paths",paths);
		// натоптане за всі ярмарки — своя стежка, а не чужий шлях
		java.util.Set<Long> trodden=new java.util.LinkedHashSet<>();int[] old=r.getIntArray("Trodden");
		for(int k=0;k+1<old.length;k+=2)trodden.add(FairGround.key(old[k],old[k+1]));
		trodden.addAll(owner.keySet());
		int[] keep=new int[Math.min(trodden.size(),1500)*2];i=0;
		for(long c:trodden){if(i>=keep.length)break;keep[i++]=FairGround.x(c);keep[i++]=FairGround.z(c);}
		r.putIntArray("Trodden",keep);
		FAILED.keySet().removeIf(k->k.startsWith(r.getString("Id")+":"));
	}
	private static boolean trodden(CompoundTag r,int x,int z) {
		int[] t=r.getIntArray("Trodden");
		for(int k=0;k+1<t.length;k+=2)if(t[k]==x&&t[k+1]==z)return true;
		return false;
	}
	private static BlockPos floor(Builder b,CompoundTag r,int x,int z) {return b.world(x,terrain(r,x,z)+1,z);}
	private static int[] merchantSpot(CompoundTag r,int slot) {
		return new int[]{stallX(slot)+2+offset(r,"Dx",slot),(north(slot)?3:15)+offset(r,"Dz",slot)};
	}

	private static void prepare(Builder b, boolean path) {
		ServerLevel l = (ServerLevel) b.level;
		for (int x = -1; x <= 23; x++)
			for (int z = -2; z <= 19; z++) {
				for (int y = 1; y <= 12; y++)
					if (Trees.woody(b.get(x, y, z)))
						Trees.fell(l, b.world(x, y, z));
				b.clearNatural(x, 1, 12, z);
				// калюжа — засипати
				for (int y = -3; y <= 0; y++)
					if (!b.get(x, y, z).getFluidState().isEmpty())
						b.set(x, y, z, Blocks.DIRT.defaultBlockState());
				b.foundation(x, -1, z, Blocks.DIRT.defaultBlockState());
				b.set(x, 0, z, (x * 7 + z * 13) % 5 == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
			}
		// стежка від брами до шляху, по землі як лежить
		for (int z = -3; path && z >= -14; z--) {
			int g = b.ground(11, z);
			BlockState top = b.get(11, g, z);
			if (top.is(Blocks.DIRT_PATH) || top.is(Blocks.GRAVEL) || top.is(Blocks.SPRUCE_PLANKS) || !top.getFluidState().isEmpty() || Math.abs(g) > 3)
				break;
			for (int x = 10; x <= 12; x++) {
				int gx = b.ground(x, z);
				if (Math.abs(gx - g) > 1 || !Builder.natural(b.get(x, gx, z)))
					continue;
				b.clearNatural(x, gx + 1, gx + 3, z);
				b.set(x, gx, z, x == 11 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
			}
		}
	}

	// ------------------------------------------------------------------ поле

	private static BlockState s(Block block) {
		return block.defaultBlockState();
	}

	private static boolean north(int slot) {
		return slot < 4;
	}

	private static int stallX(int slot) {
		return STALL_X[slot % 4];
	}

	/** Де стоїть купець (за прилавком), і куди дивиться (у прохід). */
	private static int[] merchantSpot(int slot) {
		return new int[] {stallX(slot) + 1 + slot % 2, north(slot) ? 3 : 15};
	}

	/** Постійна частина: брама, тин, ятки під дашками, жердина, загін, столи під навісом. */
	static void build(Builder b, Culture culture) {
		boolean tatar = culture == Culture.TATAR;
		Palette p = culture.palette().copy();
		BlockState post = Builder.axis(p.log, Direction.Axis.Y), beam = Builder.axis(p.log, Direction.Axis.X);
		// витоптані проходи
		for (int x = 0; x <= 22; x++)
			for (int z = 5; z <= 13; z++)
				if (z >= 6 && z <= 12 || (x * 3 + z) % 4 == 0)
					b.set(x, 0, z, z == 9 || x >= 10 && x <= 12 ? s(Blocks.DIRT_PATH) : s(Blocks.COARSE_DIRT));
		for (int z = -2; z <= 18; z++)
			for (int x = 10; x <= 12; x++)
				b.set(x, 0, z, x == 11 ? s(Blocks.DIRT_PATH) : s(Blocks.COARSE_DIRT));
		// брама з вивіскою й тин уздовж шляху
		for (int x : new int[] {9, 13})
			b.fill(x, 1, -1, x, 4, -1, post);
		b.fill(9, 5, -1, 13, 5, -1, beam);
		b.set(11, 5, -2, Builder.facing(s(Blocks.SPRUCE_WALL_SIGN), Direction.NORTH));
		b.set(10, 4, -1, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(12, 4, -1, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		for (int x = -1; x <= 23; x++)
			if (x < 9 || x > 13)
				b.set(x, 1, -1, x % 6 == 2 ? post : s(SettlementContent.wattle));
		// ятки
		for (int slot = 0; slot < 8; slot++) {
			int x0 = stallX(slot), back = north(slot) ? 1 : 17, front = north(slot) ? 4 : 14, out = north(slot) ? 5 : 13;
			for (int x : new int[] {x0, x0 + 3})
				for (int z : new int[] {back, front})
					b.fill(x, 1, z, x, 3, z, p.fence);
			for (int x = x0 + 1; x <= x0 + 2; x++)
				b.set(x, 1, front, Builder.slab(p.planksSlab, true));
			for (int x = x0; x <= x0 + 3; x++)
				for (int z = Math.min(back, out); z <= Math.max(back, out); z++)
					b.set(x, 4, z, Builder.slab(p.planksSlab, false));
			// задня стінка ятки — дошки по пояс
			for (int x = x0 + 1; x <= x0 + 2; x++)
				b.set(x, 1, back, Builder.slab(p.planksSlab, true));
		}
		// жердина посеред поля
		b.fill(11, 1, 9, 11, 7, 9, Builder.axis(s(Blocks.STRIPPED_BIRCH_LOG), Direction.Axis.Y));
		b.set(11, 8, 9, s(Blocks.LANTERN));
		// кінський торг: загін із тину й ворітьми, ясла й водопій
		for (int x = 1; x <= 7; x++)
			for (int z = 7; z <= 11; z++)
				if (x == 1 || x == 7 || z == 7 || z == 11)
					b.set(x, 1, z, p.fence);
		b.set(7, 1, 9, s(Blocks.SPRUCE_FENCE_GATE).setValue(FenceGateBlock.FACING, b.facing.getClockWise()).setValue(FenceGateBlock.OPEN, false));
		b.set(2, 1, 8, s(Blocks.HAY_BLOCK));
		b.set(2, 1, 10, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
		// столи під навісом
		for (int x : new int[] {15, 21})
			for (int z : new int[] {7, 11})
				b.fill(x, 1, z, x, 3, z, p.fence);
		for (int x = 15; x <= 21; x++)
			for (int z = 7; z <= 11; z++)
				b.set(x, 4, z, Builder.slab(p.roofSlab != null ? p.roofSlab : p.planksSlab, false));
		for (int x : new int[] {17, 20}) {
			b.set(x, 1, 9, Builder.facing(s(tatar ? DecorBlocks.SOFRA : DecorBlocks.STIL), Direction.NORTH));
			b.set(x, 1, 8, Builder.facing(s(DecorBlocks.LAVA), Direction.SOUTH));
			b.set(x, 1, 10, Builder.facing(s(DecorBlocks.LAVA), Direction.NORTH));
		}
		b.set(22, 1, 7, s(Blocks.BARREL));
		b.set(22, 1, 11, s(Blocks.BARREL));
		b.set(18, 3, 9, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(0, 1, 18, s(Blocks.HAY_BLOCK));
		b.set(22, 1, 18, s(Blocks.HAY_BLOCK));
	}

	private record Piece(int x, int y, int z, BlockState state) {
	}

	/** Те, що ставлять лише на ярмарковий день: полотнища над ятками, товар, стрічки на жердині, вогонь у мангалі. */
	private static List<Piece> dressing(Builder b, Culture culture) {
		List<Piece> out = new ArrayList<>();
		Block[][] cloth = {{Blocks.RED_CARPET, Blocks.WHITE_CARPET}, {Blocks.YELLOW_CARPET, Blocks.BLUE_CARPET}, {Blocks.GREEN_CARPET, Blocks.WHITE_CARPET},
				{Blocks.RED_CARPET, Blocks.YELLOW_CARPET}};
		for (int slot = 0; slot < 8; slot++) {
			int x0 = stallX(slot), back = north(slot) ? 1 : 17, front = north(slot) ? 4 : 14, out0 = north(slot) ? 5 : 13;
			Block[] c = cloth[(slot + slot / 4) % cloth.length];
			for (int x = x0; x <= x0 + 3; x++)
				for (int z = Math.min(back, out0); z <= Math.max(back, out0); z++)
					out.add(new Piece(x, 5, z, s(c[(x - x0) % 2])));
			Direction toAisle = north(slot) ? Direction.SOUTH : Direction.NORTH;
			BlockState[] goods = switch (WARES[slot]) {
				case POTTER -> new BlockState[] {VesselBlock.of(PotteryForm.POT), VesselBlock.of(PotteryForm.JUG), VesselBlock.of(PotteryForm.MAKITRA)};
				case COOPER -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.basket(), s(DecorBlocks.BALIA), s(Blocks.BARREL)};
				case WEAVER -> new BlockState[] {s(Blocks.WHITE_WOOL), s(Blocks.RED_WOOL), s(DecorBlocks.PRYADKA)};
				case SMITH -> new BlockState[] {s(DecorBlocks.MIDNYI_POSUD), s(Blocks.CHAIN), s(Blocks.ANVIL)};
				case BEEKEEPER -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.jug(), s(Blocks.HONEY_BLOCK), s(DecorBlocks.VULYK)};
				case FISHER -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.FISH, Direction.NORTH), s(Blocks.BARREL), s(DecorBlocks.RYBALSKA_SITKA)};
				default -> slot == 7 ? new BlockState[] {s(Blocks.CANDLE), s(Blocks.FLOWER_POT), s(DecorBlocks.SKRYNIA)} : new BlockState[] {s(Blocks.PUMPKIN), s(Blocks.MELON), s(Blocks.HAY_BLOCK)};
			};
			out.add(new Piece(x0 + 1, 2, front, Builder.facing(goods[0], toAisle)));
			out.add(new Piece(x0 + 2, 2, front, Builder.facing(goods[1], toAisle)));
			out.add(new Piece(x0 + 2 - slot % 2, 1, north(slot) ? 2 : 16, Builder.facing(goods[2], toAisle)));
		}
		// стрічки на жердині — прапори на всі боки
		Block[] flags = {Blocks.RED_WALL_BANNER, Blocks.YELLOW_WALL_BANNER, Blocks.BLUE_WALL_BANNER, Blocks.WHITE_WALL_BANNER};
		Direction[] around = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
		for (int i = 0; i < 4; i++) {
			int dx = around[i].getStepX(), dz = around[i].getStepZ();
			out.add(new Piece(11 + dx, 6, 9 + dz, Builder.facing(s(flags[i]), around[i])));
		}
		out.add(new Piece(18, 1, 11, s(Blocks.CAMPFIRE).setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, false)));
		for (int x : new int[] {16, 21})
			out.add(new Piece(x, 2, 9, s(Blocks.CANDLE).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true)));
		return out;
	}

	private static void dress(ServerLevel l, CompoundTag r, boolean on) {
		Builder b = builder(l, r);
		Culture c = Culture.byId(r.getString("Culture"));
		for (Piece pc : dressing(b, c)) {
			BlockPos w = b.world(pc.x, pc.y, pc.z);
			if (!l.isLoaded(w))
				continue;
			BlockState cur = l.getBlockState(w);
			if (on) {
				if (cur.isAir())
					b.set(pc.x, pc.y, pc.z, pc.state);
			} else if (cur.is(pc.state.getBlock()))
				l.setBlock(w, Blocks.AIR.defaultBlockState(), 3);
		}
		if (on)
			b.finish();
	}

	// ------------------------------------------------------------------ намети (ставлять і знімають люди)

	private static final Block[][] CLOTH = {{Blocks.RED_WOOL, Blocks.WHITE_WOOL}, {Blocks.YELLOW_WOOL, Blocks.BLUE_WOOL}, {Blocks.GREEN_WOOL, Blocks.WHITE_WOOL},
			{Blocks.RED_WOOL, Blocks.YELLOW_WOOL}, {Blocks.BLUE_WOOL, Blocks.WHITE_WOOL}, {Blocks.ORANGE_WOOL, Blocks.WHITE_WOOL}, {Blocks.PURPLE_WOOL, Blocks.YELLOW_WOOL},
			{Blocks.LIME_WOOL, Blocks.WHITE_WOOL}, {Blocks.CYAN_WOOL, Blocks.WHITE_WOOL}, {Blocks.MAGENTA_WOOL, Blocks.WHITE_WOOL}};
	private static final Block[] PENNANT = {Blocks.RED_BANNER, Blocks.YELLOW_BANNER, Blocks.GREEN_BANNER, Blocks.RED_BANNER, Blocks.BLUE_BANNER, Blocks.ORANGE_BANNER,
			Blocks.PURPLE_BANNER, Blocks.LIME_BANNER, Blocks.CYAN_BANNER, Blocks.MAGENTA_BANNER};
	static final int PEN = 8, SQUARE = 9;

	/** Хто що ставить: купець — свій намет (група = ятка 0..7), конячник — загін (8), музика — браму, жердину й столи під полотном (9). */
	private static int group(int role, int slot) {
		return switch (role) {
			case MERCHANT -> slot;
			case DEALER -> PEN;
			case MUSICIAN -> SQUARE;
			case HOST -> 10+slot;
			default -> -1;
		};
	}

	/** Блоки групи в тому порядку, в якому їх ставлять (знімають — навпаки). Кольори наметів — свої на кожен ярмарок. */
	private static List<Builder.Rec> pieces(Builder b, CompoundTag r, int group) {
		if(group>=10)return r.getBoolean("Pavilions")&&pavilion(r,group-10)?FairPavilions.pieces(b,r,group-10):List.of();
		List<Builder.Rec> out = new ArrayList<>();
		Builder rec = b.recorder(out);
		Culture culture = Culture.byId(r.getString("Culture"));
		long seed = r.getLong("Seed");
		if (group < PEN)
			tent(rec, group, seed);
		else if (group == PEN)
			pen(rec, culture);
		else
			square(rec, culture, seed);
		List<Builder.Rec> result=new ArrayList<>();
		if(group<PEN&&r.contains("Mask")&&(r.getInt("Mask")&(1<<group))==0)return result;
		for(Builder.Rec pc:out) {
			int x=pc.x()+(group<PEN?offset(r,"Dx",group):0),z=pc.z()+(group<PEN?offset(r,"Dz",group):0);
			result.add(new Builder.Rec(x,pc.y()+pad(r,group,x,z),z,pc.state()));
		}
		java.util.Map<BlockPos,Builder.Rec> unique=new java.util.LinkedHashMap<>();
		for(Builder.Rec pc:result)unique.put(new BlockPos(pc.x(),pc.y(),pc.z()),pc);
		return new ArrayList<>(unique.values());
	}

	private static BlockState canvas(Block cloth,int form,Direction direction) {
		String name=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(cloth).getPath().replace("_wool","");
		return SettlementContent.fairCanvas.defaultBlockState().setValue(FairCanvasBlock.COLOR,net.minecraft.world.item.DyeColor.byName(name,net.minecraft.world.item.DyeColor.WHITE)).setValue(FairCanvasBlock.FORM,form).setValue(FairCanvasBlock.FACING,direction);
	}

	/** Намет: чотири жердини, смугасті полотняні стінки з трьох боків, двосхилий верх із піддашком над проходом, прапорець, прилавок і крам. */
	private static void tent(Builder b, int slot, long seed) {
		int x0 = stallX(slot), back = north(slot) ? 1 : 17, front = north(slot) ? 4 : 14, out = north(slot) ? 5 : 13;
		int zb = Math.min(back, front), zf = Math.max(back, front);
		int ci = (int) Math.floorMod(seed * 31 + slot * 7L + slot / 4, CLOTH.length);
		BlockState a = s(CLOTH[ci][0]), c = s(CLOTH[ci][1]), pole = s(Blocks.SPRUCE_FENCE);
		// жердини до самого даху; дах — двосхилий (чи плаский піддашок), лежить на верхівках жердин; завіси — по осі жердин,
		// від землі до даху: полотно не висить окремо від жердин і не «левітує»
		for (int x : new int[] {x0, x0 + 3})
			for (int z : new int[] {back, front})
				b.fill(x, 1, z, x, 4, z, pole);
		int style=(int)Math.floorMod(seed+slot*13,3);
		int[] roof=new int[zf-zb+3];
		for(int z=zb-1;z<=zf+1;z++)roof[z-zb+1]=style==1?5:4+Math.min(z-(zb-1),(zf+1)-z);
		boolean gable=style!=1;
		for(int x=x0;x<=x0+3;x++) {
			Block cloth=CLOTH[ci][(x-x0)%2];
			boolean side=x==x0||x==x0+3;
			for(int z=zb-1;z<=zf+1;z++) {
				boolean low=z-(zb-1)<(zf+1)-z;
				int form=!side?FairCanvasBlock.SLOPE:z==zb||z==zf?FairCanvasBlock.POST_CAP:FairCanvasBlock.SLOPE;
				b.set(x,roof[z-zb+1],z,!gable?canvas(cloth,FairCanvasBlock.FLAT,Direction.NORTH):canvas(cloth,form,low?Direction.SOUTH:Direction.NORTH));
			}
		}
		// задня стінка з проходом: полотнища заходять до жердин, верхній ряд — під самий скат
		for(int x=x0+1;x<=x0+2;x++)for(int y=1;y<roof[back-zb+1];y++) {
			if(x==x0+2&&y<3)continue;
			boolean top=gable&&y==roof[back-zb+1]-1;
			b.set(x,y,back,canvas(CLOTH[ci][(x-x0)%2],top?FairCanvasBlock.PANEL_TALL_EXT:FairCanvasBlock.PANEL_EXT,x==x0+1?Direction.SOUTH:Direction.NORTH));
		}
		// бічні стінки — до жердин і під сам дах: верхній блок зрізаний по скату
		for(int x:new int[]{x0,x0+3})for(int z=zb+1;z<zf;z++)for(int y=1;y<roof[z-zb+1];y++) {
			Block cloth=CLOTH[ci][(z-zb)%2];boolean low=z-(zb-1)<(zf+1)-z;
			if(gable&&y==roof[z-zb+1]-1)b.set(x,y,z,canvas(cloth,z==zb+1||z==zf-1?FairCanvasBlock.GABLE_CUT_EXT:FairCanvasBlock.GABLE_CUT,low?Direction.SOUTH:Direction.NORTH));
			else if(z==zb+1||z==zf-1)b.set(x,y,z,canvas(cloth,FairCanvasBlock.PANEL_EXT,z==zb+1?Direction.WEST:Direction.EAST));
			else b.set(x,y,z,canvas(cloth,FairCanvasBlock.PANEL,Direction.WEST));
		}
		Direction toAisle = north(slot) ? Direction.SOUTH : Direction.NORTH;
		b.set(x0+1, 1, front, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
		BlockState[] goods = switch (WARES[slot]) {
			case POTTER -> new BlockState[] {VesselBlock.of(PotteryForm.POT), VesselBlock.of(PotteryForm.JUG), VesselBlock.of(PotteryForm.MAKITRA)};
			case COOPER -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.basket(), s(DecorBlocks.BALIA), s(Blocks.BARREL)};
			case WEAVER -> new BlockState[] {s(DecorBlocks.KYLYM), s(DecorBlocks.PRYADKA), s(DecorBlocks.KYLYM)};
			case SMITH -> new BlockState[] {s(DecorBlocks.MIDNYI_POSUD), s(Blocks.CHAIN), s(Blocks.ANVIL)};
			case BEEKEEPER -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.jug(), s(Blocks.HONEY_BLOCK), s(DecorBlocks.VULYK)};
			case FISHER -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.FISH, Direction.NORTH), s(Blocks.BARREL), s(Blocks.BARREL)};
			default -> slot == 7 ? new BlockState[] {s(Blocks.CANDLE), s(Blocks.FLOWER_POT), s(DecorBlocks.SKRYNIA)} : new BlockState[] {s(Blocks.PUMPKIN), s(Blocks.MELON), s(Blocks.HAY_BLOCK)};
		};
		b.set(x0 + 1, 2, front, Builder.facing(goods[0], toAisle));
		b.set(x0+1, 2, north(slot)?2:16, Builder.facing(goods[1],toAisle));
		b.set(x0+1, 1, north(slot)?2:16, Builder.facing(goods[2],toAisle));
		int aisle=north(slot)?front+1:front-1;
		b.set(x0,1,aisle,s(Blocks.BARREL));b.set(x0,2,aisle,s(Blocks.LANTERN));
		b.set(x0+2,1,front,s(slot%2==0?Blocks.RED_CARPET:Blocks.BLUE_CARPET));
		b.set(x0+3,1,north(slot)?back-1:back+1,s(slot%3==0?Blocks.HAY_BLOCK:Blocks.COMPOSTER));

	}

	/** Кінський загін: тин навколо, ворота (поки заводять коней — відчинені), ясла й водопій. */
	private static void pen(Builder b, Culture culture) {
		Palette p = culture.palette().copy();
		BlockState fence = p.fence.is(DecorBlocks.PALISADE) ? s(Blocks.SPRUCE_FENCE) : p.fence;
		for (int x = 1; x <= 7; x++)
			for (int z = 7; z <= 11; z++)
				if ((x == 1 || x == 7 || z == 7 || z == 11) && !(x == 7 && z == 9))
					b.set(x, 1, z, fence);
		b.gate(7, 1, 9, s(Blocks.SPRUCE_FENCE_GATE).setValue(FenceGateBlock.OPEN, true), Direction.EAST);
		b.set(2, 1, 8, s(Blocks.HAY_BLOCK));
		b.set(2, 1, 10, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
	}

	/** Брама з вивіскою при шляху, жердина зі стрічками посеред поля, столи під смугастим полотном, мангал. */
	private static void square(Builder b, Culture culture, long seed) {
		boolean tatar = culture == Culture.TATAR;
		Palette p = culture.palette().copy();
		BlockState post = Builder.axis(p.log, Direction.Axis.Y), beam = Builder.axis(p.log, Direction.Axis.X);
		for (int x : new int[] {9, 13})
			b.fill(x, 1, -1, x, 4, -1, post);
		b.fill(9, 5, -1, 13, 5, -1, beam);
		b.set(11, 5, -2, Builder.facing(s(Blocks.SPRUCE_WALL_SIGN), Direction.NORTH));
		b.set(10, 4, -1, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(12, 4, -1, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.fill(11, 1, 9, 11, 7, 9, Builder.axis(s(Blocks.STRIPPED_BIRCH_LOG), Direction.Axis.Y));
		b.set(11, 8, 9, s(Blocks.LANTERN));
		Block[] flags = {Blocks.RED_WALL_BANNER, Blocks.YELLOW_WALL_BANNER, Blocks.BLUE_WALL_BANNER, Blocks.WHITE_WALL_BANNER};
		Direction[] around = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
		for (int i = 0; i < 4; i++)
			b.set(11 + around[i].getStepX(), 6, 9 + around[i].getStepZ(), Builder.facing(s(flags[i]), around[i]));
		int ci = (int) Math.floorMod(seed * 17 + 3, CLOTH.length);
		for (int x : new int[] {15, 21})
			for (int z : new int[] {7, 11})
				b.fill(x, 1, z, x, 3, z, s(Blocks.SPRUCE_FENCE));
		for (int x = 15; x <= 21; x++)
			for (int z = 7; z <= 11; z++)
				b.set(x,4,z,canvas(CLOTH[ci][(x-15)%2],0,Direction.SOUTH));
		for (int x = 16; x <= 20; x++)
			b.set(x,4,9,canvas(CLOTH[ci][0],0,Direction.SOUTH));
		for (int x : new int[] {17, 20}) {
			b.set(x, 1, 9, Builder.facing(s(tatar ? DecorBlocks.SOFRA : DecorBlocks.STIL), Direction.NORTH));
			b.set(x, 1, 8, Builder.facing(s(DecorBlocks.LAVA), Direction.SOUTH));
			b.set(x, 1, 10, Builder.facing(s(DecorBlocks.LAVA), Direction.NORTH));
			b.set(x, 2, 9, s(Blocks.CANDLE).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		}
		b.set(18, 3, 9, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(22, 1, 7, s(Blocks.BARREL));
		b.set(22, 1, 11, s(Blocks.BARREL));
		b.set(18, 1, 11, s(Blocks.CAMPFIRE).setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, false));
		for(int x=9;x<=13;x++)if(x!=11)b.set(x,1,7,Builder.facing(s(DecorBlocks.LAVA),Direction.SOUTH));
		for(int z=7;z<=11;z++)if(z!=9)b.set(12,1,z,s(Blocks.RED_CARPET));
		for(int x:new int[]{10,12}){b.set(x,1,12,s(Blocks.BARREL));b.set(x,2,12,s(Blocks.LANTERN));}

	}

	/** Колонки майданчика групи з висотою, на яку його рівняють. */
	private static java.util.Map<Long,Integer> footprint(Builder b,CompoundTag r,int g,List<Builder.Rec> shape) {
		java.util.Map<Long,Integer> footprint=new java.util.LinkedHashMap<>();
		if(shape.isEmpty())return footprint;
		for(Builder.Rec pc:shape)footprint.put(FairGround.key(pc.x(),pc.z()),pad(r,g,pc.x(),pc.z()));
		if(g<PEN)for(long c:padCells(r,g))footprint.put(c,pad(r,g,FairGround.x(c),FairGround.z(c)));
		if(g>=10)for(long c:padCells(r,g))footprint.put(c,FairPavilions.height(r,g-10));
		if(g==PEN||g==SQUARE)for(int p:g==PEN?new int[]{PEN}:new int[]{SQUARE,16,17})for(long c:padCells(r,p))footprint.putIfAbsent(c,pad(r,g,FairGround.x(c),FairGround.z(c)));
		return footprint;
	}
	/** Стежки, які прокладає група: клітинка → висота. */
	private static java.util.Map<Long,Integer> walkway(CompoundTag r,int g) {
		java.util.Map<Long,Integer> out=new java.util.LinkedHashMap<>();int[] p=r.getIntArray("Paths");
		for(int i=0;i+3<p.length;i+=4)if(g<0||p[i+2]==g)out.put(FairGround.key(p[i],p[i+1]),p[i+3]);
		return out;
	}
	/** Усе, що вже має свою висоту (майданчики всіх груп і всі стежки), — укоси сусіда їх не чіпають. */
	private static final java.util.Map<String,java.util.Set<Long>> RESERVED=new java.util.HashMap<>();
	private static java.util.Set<Long> reserved(Builder b,CompoundTag r) {
		String key=r.getString("Id")+":"+r.getLong("Seed")+":"+r.getInt("Mask")+":"+r.getInt("PMask")+":"+r.getIntArray("Paths").length;
		java.util.Set<Long> got=RESERVED.get(key);if(got!=null)return got;
		java.util.Set<Long> out=new java.util.HashSet<>(walkway(r,-1).keySet());
		for(int g=0;g<16;g++)out.addAll(footprint(b,r,g,pieces(b,r,g)).keySet());
		if(RESERVED.size()>16)RESERVED.clear();
		RESERVED.put(key,out);return out;
	}

	/**
	 * Підготовка майданчика групи: укоси довкола (до чотирьох кроків, по блоку на крок — без стін і ям), сам майданчик
	 * рівно на своїй висоті, і стежки цієї групи — натоптана земля по «сітці» поля, крок не вище блока.
	 */
	private static List<Builder.Rec> construction(Builder b,CompoundTag r,int g) {
		List<Builder.Rec> shape=pieces(b,r,g),out=new ArrayList<>();
		java.util.Map<Long,Integer> footprint=footprint(b,r,g,shape),walk=walkway(r,g);
		if(footprint.isEmpty()&&walk.isEmpty())return out;
		java.util.Set<Long> reserved=reserved(b,r);
		java.util.Map<Long,Integer> ring=new java.util.LinkedHashMap<>(),all=new java.util.LinkedHashMap<>(walk);all.putAll(footprint);
		for(var entry:all.entrySet()) {
			int x=FairGround.x(entry.getKey()),z=FairGround.z(entry.getKey()),target=entry.getValue();
			for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++) {
				long key=FairGround.key(x+dx,z+dz);
				if(all.containsKey(key)||reserved.contains(key))continue;
				int k=Math.max(Math.abs(dx),Math.abs(dz)),natural=terrain(r,x+dx,z+dz);
				// за кожен крок від краю — блок до природної землі
				int slope=Math.max(target-k,Math.min(target+k,natural));
				if(slope==natural)continue;
				Integer had=ring.get(key);
				if(had==null||Math.abs(slope-natural)>Math.abs(had-natural))ring.put(key,slope);
			}
		}
		for(var entry:ring.entrySet()) {
			int x=FairGround.x(entry.getKey()),z=FairGround.z(entry.getKey()),target=entry.getValue(),natural=terrain(r,x,z);
			for(int y=natural+2;y>target;y--)out.add(new Builder.Rec(x,y,z,s(Blocks.AIR)));
			for(int y=natural+1;y<target;y++)out.add(new Builder.Rec(x,y,z,s(Blocks.DIRT)));
			if(target!=natural)out.add(new Builder.Rec(x,target,z,s(Blocks.GRASS_BLOCK)));
		}
		for(var entry:walk.entrySet()) {
			if(footprint.containsKey(entry.getKey()))continue;
			int x=FairGround.x(entry.getKey()),z=FairGround.z(entry.getKey()),target=entry.getValue(),natural=terrain(r,x,z);
			for(int y=Math.max(natural,target)+3;y>target;y--)out.add(new Builder.Rec(x,y,z,s(Blocks.AIR)));
			for(int y=natural;y<target;y++)out.add(new Builder.Rec(x,y,z,s(Blocks.DIRT)));
			out.add(new Builder.Rec(x,target,z,s(Blocks.DIRT_PATH)));
		}
		for(var entry:footprint.entrySet()) {
			int x=FairGround.x(entry.getKey()),z=FairGround.z(entry.getKey()),target=entry.getValue(),natural=terrain(r,x,z);
			for(int y=Math.max(natural,target)+6;y>target;y--)out.add(new Builder.Rec(x,y,z,s(Blocks.AIR)));
			for(int y=natural;y<target;y++)out.add(new Builder.Rec(x,y,z,s(Blocks.DIRT)));
			out.add(new Builder.Rec(x,target,z,s(Blocks.COARSE_DIRT)));
		}
		return out;
	}

	/**
	 * Дерево в межах роботи групи (майданчик, стежки, укоси і ще клітинка довкола) — стовбур, який треба зрубати цілком;
	 * листя без жодного стовбура просто обриває. null — дерев нема.
	 */
	private static BlockPos treeIn(ServerLevel l,Builder b,CompoundTag r,List<Builder.Rec> list,java.util.Map<Long,Integer> tries) {
		java.util.Set<Long> cols=new java.util.LinkedHashSet<>();
		for(Builder.Rec pc:list)for(int ddx=-1;ddx<=1;ddx++)for(int ddz=-1;ddz<=1;ddz++)cols.add(FairGround.key(pc.x()+ddx,pc.z()+ddz));
		for(long c:cols) {
			int x=FairGround.x(c),z=FairGround.z(c),g=terrain(r,x,z);
			for(int y=g-2;y<=g+18;y++) {
				BlockPos w=b.world(x,y,z);
				if(!l.isLoaded(w))break;
				BlockState st=l.getBlockState(w);
				if(Trees.woody(st)) {
					if(tries.getOrDefault(w.asLong()^0x5EEDL,0)<2&&!Trees.built(l,w,false))return w;
					continue;
				}
				if(y<=g+10&&Trees.crown(st)) {
					BlockPos o=Trees.owner(l,w);
					if(o==null){l.setBlock(w,s(Blocks.AIR),2);continue;}
					if(tries.getOrDefault(o.asLong()^0x5EEDL,0)<2&&!Trees.built(l,o,false))return o;
				}
			}
		}
		return null;
	}
	private static boolean earth(BlockState state) {return state.isAir()||state.is(Blocks.DIRT)||state.is(Blocks.COARSE_DIRT)||state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.DIRT_PATH);}

	/** Дерево на місці блока — зрубати все (а не виколупати колоду чи лист, лишивши крону висіти в повітрі). */
	private static boolean clearWood(ServerLevel l, BlockPos w, BlockState cur) {
		if (Trees.woody(cur))
			return Trees.fellOnFair(l, w) > 0;
		if (Trees.crown(cur)) {
			BlockPos o = Trees.owner(l, w);
			return o != null && Trees.fellOnFair(l, o) > 0;
		}
		return false;
	}

	/** Скільки разів уже ставили блок у цю клітинку (ярмарок:день → клітинка → спроби): що не тримається — після трьох спроб облишити. */
	private static final java.util.Map<String,java.util.Map<Long,Integer>> FAILED=new java.util.HashMap<>();

	/** Відступити з-під блока, який ставлять: на три кроки геть від нього, на рівну землю. */
	private static void stepAside(ServerLevel l,net.minecraft.world.entity.Mob m,BlockPos w) {
		double dx=m.getX()-(w.getX()+.5),dz=m.getZ()-(w.getZ()+.5),len=Math.sqrt(dx*dx+dz*dz);
		if(len<.2){double a=l.random.nextDouble()*Math.PI*2;dx=Math.cos(a);dz=Math.sin(a);len=1;}
		int x=(int)Math.floor(w.getX()+.5+dx/len*3.5),z=(int)Math.floor(w.getZ()+.5+dz/len*3.5);
		m.getNavigation().moveTo(x+.5,Trees.ground(l,x,z)+1,z+.5,.8);
	}

	private static BlockPos workSpot(ServerLevel l,SettlerEntity e,Builder b,CompoundTag r,List<Builder.Rec> shape,BlockPos target) {
		BlockPos best=null;double score=Double.MAX_VALUE;
		for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++) {
			if(Math.abs(dx)+Math.abs(dz)<2||dx*dx+dz*dz>20)continue;
			BlockPos column=target.offset(dx,0,dz);int y=Trees.ground(l,column.getX(),column.getZ())+1;
			BlockPos feet=column.atY(y);boolean future=false;
			for(Builder.Rec pc:shape)if(!pc.state().isAir()) {
				BlockPos w=b.world(pc.x(),pc.y(),pc.z());
				if(w.getX()==feet.getX()&&w.getZ()==feet.getZ()&&w.getY()>=y-1&&w.getY()<=y+2){future=true;break;}
			}
			// стати можна нижче за блок (високе — з драбини), але не на горбі над ним і не в ямі
			if(future||y>target.getY()+2||y<target.getY()-7||!l.getBlockState(feet.below()).isSolid()||!l.getFluidState(feet.below()).isEmpty())continue;
			if(!l.noCollision(e,e.getBoundingBox().move(feet.getX()+.5-e.getX(),y-e.getY(),feet.getZ()+.5-e.getZ())))continue;
			double d=e.distanceToSqr(feet.getX()+.5,y,feet.getZ()+.5);if(d<score){best=feet;score=d;}
		}return best;
	}

	/**
	 * Ставить (raise) або знімає наступний блок групи. Спершу ті самі люди, що ставитимуть шатро, розчищають і рівняють
	 * свій майданчик (дерева — цілком, горбки зрізати, ями засипати, укоси плавно), і лише тоді — жердини й полотно.
	 * На очах у гравця — по кілька блоків, підходячи до місця; коли ніхто не бачить — швидко. false — роботи не лишилось.
	 */
	private static boolean work(ServerLevel l,SettlerEntity e,Builder b,CompoundTag r,int g,boolean raise) {
		// поле ще не обміряне (чанки не довантажились) — чекаємо, а не ставимо навмання на одній висоті
		if(raise&&r.getInt("LayoutVersion")<3)return true;
		List<Builder.Rec> shape=pieces(b,r,g);
		boolean prep=raise&&r.getInt("LayoutVersion")>0&&(r.getInt("Prepared")&(1<<g))==0;
		List<Builder.Rec> list=prep?construction(b,r,g):shape;
		boolean seen=l.getNearestPlayer(e,48)!=null,pending=false;int budget=seen?(prep?6:4):96;
		java.util.Map<Long,Integer> tries=FAILED.computeIfAbsent(r.getString("Id")+":"+r.getLong("Seed"),k->new java.util.HashMap<>());
		CompoundTag j=e.getPersistentData().getCompound(NPC);
		// спершу — дерева на своєму майданчику, стежках і укосах: рубають цілком, зі стовбуром і кроною, а не пеньки
		if(prep&&(r.getInt("Felled")&(1<<g))==0) {
			BlockPos tree=treeIn(l,b,r,list,tries);
			if(tree==null){r.putInt("Felled",r.getInt("Felled")|(1<<g));SettlementData.get(l).changed();}
			else {
				double hx=tree.getX()+.5-e.getX(),hz=tree.getZ()+.5-e.getZ();
				if(seen&&hx*hx+hz*hz>16) {
					if(j.getLong("WorkAt")!=tree.asLong()){j.putLong("WorkAt",tree.asLong());j.putLong("WorkSince",l.getGameTime());}
					if(l.getGameTime()-j.getLong("WorkSince")<80){walk(e,tree.atY(Trees.ground(l,tree.getX(),tree.getZ())+1),.7);e.travelActivity(SettlerEntity.IDLE);return true;}
				}
				tries.merge(tree.asLong()^0x5EEDL,1,Integer::sum);
				if(Trees.fellOnFair(l,tree)>0&&seen)l.playSound(null,tree,SoundEvents.WOOD_BREAK,SoundSource.BLOCKS,.9F,.8F);
				e.getNavigation().stop();e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);e.travelActivity(SettlerEntity.BUILD);
				return true;
			}
		}
		for(int k=0;k<list.size();k++) {
			Builder.Rec pc=list.get(raise?k:list.size()-1-k);BlockPos w=b.world(pc.x(),pc.y(),pc.z());BlockState cur=l.getBlockState(w);
			if(raise&&tries.getOrDefault(w.asLong(),0)>=3)continue;
			boolean done=cur.is(pc.state().getBlock());
			if(done&&cur.getBlock() instanceof FairCanvasBlock)done=cur.equals(pc.state().rotate(Builder.rotationFor(b.facing)));if(raise?done:!done)continue;
			if(!l.isLoaded(w)){pending=true;continue;}
			if(raise&&earth(pc.state())&&clearWood(l,w,cur)){cur=l.getBlockState(w);if(cur.is(pc.state().getBlock()))continue;}
			// торішні жердини, килими, полотно на місці майданчика — теж прибирають (раніше на них рівняння зупинялось)
			boolean natural=Builder.natural(cur)||Roads.plant(cur)||prep&&(fairLeftover(cur)||cur.getBlock() instanceof FairCanvasBlock);
			// чуже (скриня гравця, чужа будова) на місці блока — цей блок пропускаємо, а не чекаємо вічно: шатро добудовується без нього
			if(raise&&!cur.isAir()&&!(cur.canBeReplaced()&&cur.getFluidState().isEmpty())&&!earth(pc.state())&&!natural)continue;
			if(raise&&earth(pc.state())&&!natural&&!cur.isAir())continue;
			// килим, ліхтар, свічка над порожнечею не втримаються (злетять і впадуть предметом) — поки не буде опори, не ставити
			if(raise&&!pc.state().isAir()&&!pc.state().canSurvive(l,w))continue;
			pending=true;
			boolean thin=pc.state().getBlock() instanceof FairCanvasBlock||pc.state().getBlock() instanceof net.minecraft.world.level.block.CarpetBlock
					||pc.state().getCollisionShape(l,w).isEmpty();
			if(raise&&!thin) {
				var inside=l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(w),en->en instanceof net.minecraft.world.entity.LivingEntity);
				if(!inside.isEmpty()) {
					// сам стоїть на місці блока — відходить; хтось інший (гравець, гість) — цей блок пізніше, решта — далі
					if(inside.contains(e)){BlockPos stand=workSpot(l,e,b,r,list,w);if(stand!=null){walk(e,stand,.65);e.travelActivity(SettlerEntity.IDLE);return true;}}
					// хтось інший стоїть на місці блока (гість, сусід-робітник, кінь) — попросити відступити, а блок — трохи згодом
					for(var en:inside)if(en!=e&&en instanceof net.minecraft.world.entity.Mob mob&&!mob.isPassenger())stepAside(l,mob,w);
					if(seen&&e.tickCount%60==0)e.say(new String[]{"Посуньтеся-но, люди добрі, тут рівнятимем!","Відійди, кумонько, бо засиплю!","Ану, вбік, вбік!"}[l.random.nextInt(3)]);
					continue;
				}
			}
			if(seen) {
				// дістає, коли блок за три-чотири кроки вбік і не вище п'яти над очима (верх шатра — з драбини чи жердиною)
				double hx=w.getX()+.5-e.getX(),hz=w.getZ()+.5-e.getZ(),dy=w.getY()+.5-e.getEyeY();
				boolean close=hx*hx+hz*hz<=20&&dy<=6&&dy>=-5;
				if(!close) {
					BlockPos stand=workSpot(l,e,b,r,list,w);
					BlockPos goal=stand!=null?stand:w.atY(Trees.ground(l,w.getX(),w.getZ())+1);
					// терпіння: як за шість секунд так і не підійшов до цього блока (не пускає горб, яр, натовп) — ставить як є
					if(j.getLong("WorkAt")!=w.asLong()){j.putLong("WorkAt",w.asLong());j.putLong("WorkSince",l.getGameTime());}
					if(l.getGameTime()-j.getLong("WorkSince")<60){walk(e,goal,.7);e.travelActivity(SettlerEntity.IDLE);return true;}
				}
			}
			if(raise){tries.merge(w.asLong(),1,Integer::sum);b.set(pc.x(),pc.y(),pc.z(),pc.state());if(l.getBlockEntity(w) instanceof FairAttractionEntity game){game.fair=r.getString("Id");game.changed();}}else l.setBlock(w,s(Blocks.AIR),3);
			e.getNavigation().stop();e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);e.travelActivity(SettlerEntity.BUILD);
			if(seen)l.playSound(null,w,pc.state().isAir()?SoundEvents.GRAVEL_BREAK:pc.state().getSoundType().getPlaceSound(),SoundSource.BLOCKS,.6F,1);
			if(--budget<=0){b.finish();return true;}
		}
		b.finish();
		if(prep&&!pending){r.putInt("Prepared",r.getInt("Prepared")|(1<<g));SettlementData.get(l).changed();return true;}
		return pending;
	}

	/** Після ярмарку, коли ніхто не бачить, — прибрати все, що лишилось (якщо хтось не встиг зібратися). */
	private static void clearAll(ServerLevel l, Builder b, CompoundTag r) {
		for (int g = 0; g < 16; g++)
			for (Builder.Rec pc : pieces(b, r, g)) {
				BlockPos w = b.world(pc.x(), pc.y(), pc.z());
				if (l.isLoaded(w) && l.getBlockState(w).is(pc.state().getBlock()))
					l.setBlock(w, Blocks.AIR.defaultBlockState(), 3);
			}
	}

	/** Будь-яке ярмаркове полотно й атракціони, що лишились на полі від минулих розкладань, — геть. */
	private static void sweep(ServerLevel l, Builder b) {
		for (int x = -13; x <= 37; x++)
			for (int z = -5; z <= 39; z++) {
				int g = b.ground(x, z);
				for (int y = g - 2; y <= g + 14; y++) {
					BlockPos w = b.world(x, y, z);
					Block k = l.getBlockState(w).getBlock();
					if (k instanceof FairCanvasBlock || k instanceof FairAttractionBlock)
						l.setBlock(w, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}

	/** Перші ярмарки стояли постійно — розібрати їх, поки ніхто не бачить, і повернути полю траву. */
	private static void convert(ServerLevel l, CompoundTag r) {
		Builder b = builder(l, r);
		Culture c = Culture.byId(r.getString("Culture"));
		dress(l, r, false);
		List<Builder.Rec> old = new ArrayList<>();
		build(b.recorder(old), c);
		for (int k = old.size() - 1; k >= 0; k--) {
			Builder.Rec pc = old.get(k);
			BlockPos w = b.world(pc.x(), pc.y(), pc.z());
			if (!l.isLoaded(w) || !l.getBlockState(w).is(pc.state().getBlock()))
				continue;
			if (pc.y() >= 1)
				l.setBlock(w, Blocks.AIR.defaultBlockState(), 3);
			else if (l.getBlockState(w.above()).isAir())
				l.setBlock(w, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
		}
		for (int x = -1; x <= 23; x++)
			for (int z = -2; z <= 19; z++) {
				BlockPos w = b.world(x, 0, z);
				BlockState st = l.getBlockState(w);
				if (l.isLoaded(w) && (st.is(Blocks.DIRT_PATH) || st.is(Blocks.COARSE_DIRT)) && l.getBlockState(w.above()).isAir())
					l.setBlock(w, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
			}
		r.putBoolean("Tents", true);
		r.putLong("Dressed", 0);
	}

	/** Конячник веде трьох коней на повідках — з'являються разом із ним, за обрієм. */
	private static void lead(ServerLevel l, SettlerEntity e) {
		for (int i = 0; i < 3; i++) {
			Horse h = EntityType.HORSE.create(l);
			if (h == null)
				return;
			h.moveTo(e.getX() + (i - 1) * 1.6, e.getY(), e.getZ() - 1.5, l.random.nextFloat() * 360, 0);
			if (!l.noCollision(h))
				h.moveTo(e.getX(), e.getY(), e.getZ(), 0, 0);
			h.setVariant(Variant.values()[l.random.nextInt(Variant.values().length)]);
			h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.24 + l.random.nextDouble() * 0.1);
			h.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.6 + l.random.nextDouble() * 0.25);
			h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20 + l.random.nextInt(11));
			h.setHealth(h.getMaxHealth());
			h.setPersistenceRequired();
			h.getPersistentData().putBoolean(HORSE, true);
			if (l.addFreshEntity(h))
				h.setLeashedTo(e, true);
		}
	}

	private static List<Horse> led(ServerLevel l, SettlerEntity e) {
		return l.getEntitiesOfClass(Horse.class, e.getBoundingBox().inflate(14, 6, 14), h -> h.getLeashHolder() == e);
	}

	/** Зникнути за обрієм — разом із кіньми на повідках. */
	private static void vanish(ServerLevel l, SettlerEntity e) {
		for (Horse h : led(l, e))
			h.discard();
		e.discard();
	}

	/** Місця коней у загоні (ясла — 2,8; водопій — 2,10). */
	private static final int[][] HORSE_SPOTS = {{4, 8}, {5, 10}, {4, 10}, {5, 8}, {3, 9}};

	/** Нутро загону (без тину), на будь-якій висоті майданчика. */
	private static AABB penInside(Builder b) {
		return new AABB(b.world(2, -12, 8)).minmax(new AABB(b.world(6, 16, 10)));
	}

	private static void gateOpen(ServerLevel l, Builder b, CompoundTag r, boolean open) {
		BlockPos w = b.world(7,pad(r,PEN,7,9)+1,9);
		BlockState gs = l.getBlockState(w);
		if (gs.getBlock() instanceof FenceGateBlock && gs.getValue(FenceGateBlock.OPEN) != open) {
			l.setBlock(w, gs.setValue(FenceGateBlock.OPEN, open), 3);
			l.playSound(null, w, open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 0.8F, 1F);
		}
	}

	/** Ярмаркова робота перед торгом: поставити своє; конячникові — ще й завести коней у загін і зачинити ворота. true — зайнятий. */
	private static boolean setUp(ServerLevel l, SettlerEntity e, CompoundTag j, Builder b, CompoundTag r) {
		int g = group(j.getInt("Role"), j.getInt("Slot"));
		if (g < 0)
			return false;
		if (!j.getBoolean("Built")) {
			if (work(l, e, b, r, g, true))
				return true;
			j.putBoolean("Built", true);
			r.putInt("BuiltMask", r.getInt("BuiltMask") | 1 << g);
			SettlementData.get(l).changed();
		}
		if (g == PEN && !j.getBoolean("Penned")) {
			List<Horse> horses = led(l, e);
			BlockPos in = b.world(4,pad(r,PEN,4,9)+1,9);
			if (!horses.isEmpty() && !e.blockPosition().closerThan(in, 1.6)) {
				gateOpen(l,b,r,true);
				walk(e, in, 0.5);
				e.travelActivity(SettlerEntity.IDLE);
				return true;
			}
			// конячник уже в загоні — коні мусять зайти слідом: кожному своє місце біля ясел; поки хоч один надворі — не відпускає
			AABB pen = penInside(b);
			long now = l.getGameTime();
			if (j.getLong("PenSince") == 0)
				j.putLong("PenSince", now);
			boolean out = false;
			for (int i = 0; i < horses.size(); i++) {
				Horse h = horses.get(i);
				if (pen.contains(h.position()))
					continue;
				out = true;
				int[] spot = HORSE_SPOTS[i % HORSE_SPOTS.length];
				BlockPos at = b.world(spot[0], pad(r, PEN, spot[0], spot[1]) + 1, spot[1]);
				h.getNavigation().moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 1.1);
				// довго не йде, а ніхто не бачить — зайшов (на очах — лише ногами)
				if (now - j.getLong("PenSince") > 300 && l.getNearestPlayer(h, 48) == null)
					h.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, h.getYRot(), 0);
			}
			if (out && now - j.getLong("PenSince") < 900) {
				e.getNavigation().stop();
				e.travelActivity(SettlerEntity.IDLE);
				if (l.random.nextInt(40) == 0)
					e.say(new String[] {"Но-о, заходь, заходь!", "Ну ж бо, гнідий, сюди!", "Цок-цок... до ясел, до сінця!"}[l.random.nextInt(3)]);
				return true;
			}
			for (Horse h : horses)
				h.dropLeash(true, false);
			j.putBoolean("Penned", true);
		}
		if (g == PEN && j.getBoolean("Penned") && !j.getBoolean("Shut")) {
			BlockPos out = floor(b,r,8,9);
			if (!e.blockPosition().closerThan(out, 1.3)) {
				walk(e, out, 0.5);
				return true;
			}
			gateOpen(l,b,r,false);
			j.putBoolean("Shut", true);
		}
		return false;
	}

	/** Надвечір: конячник забирає непроданих коней, усі розбирають своє. true — ще зайнятий. */
	private static boolean pack(ServerLevel l, SettlerEntity e, CompoundTag j, Builder b, CompoundTag r) {
		int g = group(j.getInt("Role"), j.getInt("Slot"));
		if (g < 0 || j.getBoolean("Packed"))
			return false;
		if (g == PEN && !j.getBoolean("Collected")) {
			AABB pen = penInside(b).inflate(2);
			List<Horse> left = l.getEntitiesOfClass(Horse.class, pen, h -> h.getPersistentData().getBoolean(HORSE) && !h.isTamed() && !h.isLeashed());
			BlockPos in = b.world(4,pad(r,PEN,4,9)+1,9);
			if (!left.isEmpty() && !e.blockPosition().closerThan(in, 1.6)) {
				gateOpen(l,b,r,true);
				walk(e, in, 0.5);
				e.travelActivity(SettlerEntity.IDLE);
				return true;
			}
			for (Horse h : left)
				h.setLeashedTo(e, true);
			j.putBoolean("Collected", true);
		}
		if (work(l, e, b, r, g, false))
			return true;
		j.putBoolean("Packed", true);
		return false;
	}

	// ------------------------------------------------------------------ день ярмарку

	/** Двічі на секунду для шляху з ярмарком: ранком прибрати поле, привести людей; увечері — прибрати крам. */
	static void tick(ServerLevel l, SettlementData data, int roadIndex, List<int[]> points) {
		for (var tag : data.global.getList(KEY, 10)) {
			CompoundTag r = (CompoundTag) tag;
			if (r.getInt("Road") != roadIndex)
				continue;
			Builder b = builder(l, r);
			BlockPos gate = floor(b,r,11,-2);
			if (!l.isPositionEntityTicking(gate))
				return;
			long day = Village.day(l);
			int h = Village.hour(l);
			boolean seen = l.getNearestPlayer(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5, 40, false) != null;
			// напередодні — чутка по обох селах
			if (fairDay(r, day + 1) && h >= 12 && r.getLong("Told") != day) {
				r.putLong("Told", day);
				data.changed();
				for (String k : new String[] {"A", "B"}) {
					Settlement s = data.byId(r.getInt(k));
					if (s != null)
						Growth.announce(l, s, "§6Завтра великий ярмарок при шляху між " + name(data, r, "A") + " і " + name(data, r, "B")
								+ "! Купці з обох сіл, кінський торг, музики.");
				}
			}
			double t = hours(l, r);
			long first = start(l, r);
			boolean today = t >= -1 && t < HOURS + 3;
			if (r.getBoolean("Tents")) {
				if (today && (r.getLong("Seed") != first || r.getInt("LayoutVersion") < 3) && loaded(l, b)) {
					// торішнє (якщо хтось не встиг зібратися) — прибрати до обміру, інакше дах старого шатра стає «землею»
					if (r.getLong("Dressed") != 0 || r.getInt("LayoutVersion") < 3)
						clearAll(l, b, r);
					sweep(l, b);
					r.putLong("Seed", first);
					layout(b,r,first*341873128712L+r.getString("Id").hashCode());
					r.putLong("Dressed", first);
					data.changed();
				} else if (!today && r.getLong("Dressed") != 0 && !seen) {
					clearAll(l, b, r);
					r.putLong("Dressed", 0);
					data.changed();
					clearHorses(l, b);
				}
			} else if (!seen && !today) {
				convert(l, r);
				data.changed();
				clearHorses(l, b);
			} else if (today && r.getLong("Dressed") != first && (!seen || t >= 1)) {
				dress(l, r, true);
				r.putLong("Dressed", first);
				data.changed();
			} else if (!today && r.getLong("Dressed") != 0 && (!seen || first < 0)) {
				dress(l, r, false);
				r.putLong("Dressed", 0);
				data.changed();
				clearHorses(l, b);
			}
			// намети стоять — відтепер ідуть два дні ярмарку (і про це чути по обох селах)
			double raw = rawHours(l, r);
			if (r.getBoolean("Tents") && raw >= 0 && first >= 0 && r.getLong("Seed") == first && r.getInt("LayoutVersion") >= 3 && !r.contains("ReadyH")
					&& (allPitched(r) || raw >= SETUP_HOURS)) {
				r.putDouble("ReadyH", raw);
				data.changed();
				for (String k : new String[] {"A", "B"}) {
					Settlement s = data.byId(r.getInt(k));
					if (s != null)
						Growth.announce(l, s, "§6Намети на ярмарку стоять — гуляємо два дні! Купці, ворожка, силач, музики.");
				}
			}
			if (open(l, r) && t < HOURS - 3)
				gather(l, data, r, b, points);
			return;
		}
	}

	private static String name(SettlementData data, CompoundTag r, String k) {
		Settlement s = data.byId(r.getInt(k));
		return s == null ? "селами" : s.name;
	}

	/** По одному сходяться шляхом з обох боків — з-за обрію, де ніхто не бачить. */
	private static void gather(ServerLevel l, SettlementData data, CompoundTag r, Builder b, List<int[]> points) {
		long day = start(l, r);
		if (day < 0 || r.getBoolean("Tents") && (r.getInt("LayoutVersion") < 3 || r.getLong("Seed") != day))
			return;
		if (r.getLong("SpDay") != day) {
			r.putLong("SpDay", day);
			r.putInt("SpN", 0);
		}
		int n = r.getInt("SpN");
		int merchants=count(r);
		int hosts=r.getBoolean("Pavilions")?6:0;
		int total = merchants+2+hosts+VISITORS;
		if (n >= total)
			return;
		int role, slot = 0;
		if (n < merchants) {
			role = MERCHANT;
			slot = activeSlot(r,n);
		} else if (n == merchants)
			role = DEALER;
		else if (n == merchants+1)
			role = MUSICIAN;
		else if(n<merchants+2+hosts){role=HOST;slot=n-merchants-2;if(!pavilion(r,slot)){r.putInt("SpN",n+1);return;}}
		else {role=VISITOR;slot=n-merchants-2-hosts;}
		int fi = r.getInt("Index");
		int first = (n + (int) day) % 2 == 0 ? 1 : -1;
		for (int side : new int[] {first, -first})
			for (int off : new int[] {70, 85, 60}) {
				int idx = fi + side * off;
				if (idx < 4 || idx >= points.size() - 4)
					continue;
				int[] pt = points.get(idx);
				BlockPos column = new BlockPos(pt[0], pt[2] + 1, pt[1]);
				if (pt[3] != 0 || !l.isPositionEntityTicking(column) || l.getNearestPlayer(column.getX() + 0.5, column.getY(), column.getZ() + 0.5, 40, false) != null)
					continue;
				BlockPos feet = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
				BlockState floor = l.getBlockState(feet.below());
				if (Math.abs(feet.getY() - column.getY()) > 2 || !floor.getFluidState().isEmpty())
					continue;
				Settlement home = data.byId(r.getInt(side < 0 ? "A" : "B"));
				if (home == null)
					home = data.byId(r.getInt(side < 0 ? "B" : "A"));
				if (home == null)
					return;
				SettlerEntity e = role==HOST?(slot==0?SettlementContent.fortuneTeller.create(l):SettlementContent.fairHost.create(l)):SettlementContent.settler.create(l);
				if(e instanceof FairHostEntity host)host.fairRole(slot);
				if (e == null)
					return;
				boolean female = role==HOST?(slot==0||slot==5):role == VISITOR ? l.random.nextBoolean() : role == MERCHANT && slot == 2 || role == MERCHANT && slot == 4 && l.random.nextBoolean();
				Profession prof = switch (role) {
					case MERCHANT -> WARES[slot];
					case MUSICIAN -> home.culture == Culture.TATAR || l.random.nextBoolean() ? Profession.LIRNYK : Profession.KOBZAR;
					case DEALER -> Profession.GYPSY;
					case HOST -> slot==0?Profession.HERBALIST:slot==5?Profession.FARMER:Profession.GYPSY;
					default -> new Profession[] {Profession.FARMER, Profession.WEAVER, Profession.SHEPHERD, Profession.MILLER}[l.random.nextInt(4)];
				};
				if (role == DEALER)
					female = false;
				String nm = PeopleNames.full(home.culture, PeopleNames.first(home.culture, female, l.random), PeopleNames.family(home.culture, l.random), female);
				e.setupTraveler(home, home.culture, prof, female, nm, role == VISITOR && l.random.nextInt(3) == 0 ? 4 : 0);
				CompoundTag j = new CompoundTag();
				j.putString("Id", r.getString("Id"));
				j.putInt("Role", role);
				j.putInt("Slot", slot);
				j.putInt("Idx", idx);
				j.putInt("Dir", -side);
				j.putLong("Born", l.getGameTime());
				e.getPersistentData().put(NPC, j);
				if (role == MERCHANT && slot == 7)e.overrideOffers(kramar());
				if(role==HOST&&slot>=4)e.overrideOffers(FairPavilions.offers(slot));
				e.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, l.random.nextFloat() * 360, 0);
				if (!l.noCollision(e) || !l.addFreshEntity(e))
					continue;
				r.putInt("SpN", n + 1);
				SettlementData.get(l).changed();
				if (role == DEALER) {
					if (r.getBoolean("Tents"))
						lead(l, e);
					else
						horses(l, b);
				}
				return;
			}
	}

	/** Крамар з далеких країв: те, чого в селі не зробиш. */
	private static MerchantOffers kramar() {
		MerchantOffers o = new MerchantOffers();
		Object[][] goods = {{Items.NAME_TAG, 1, 5}, {Items.SADDLE, 1, 6}, {Items.LEAD, 2, 2}, {Items.SPYGLASS, 1, 8}, {Items.BELL, 1, 9}, {Items.RED_DYE, 4, 1},
				{Items.BLUE_DYE, 4, 1}, {Items.CANDLE, 4, 1}, {Items.COOKIE, 8, 1}, {Items.CLOCK, 1, 7}, {Items.COMPASS, 1, 5}};
		for (Object[] g : goods)
			o.add(new MerchantOffer(new ItemStack(Items.EMERALD, (int) g[2]), new ItemStack((net.minecraft.world.item.Item) g[0], (int) g[1]), 6, 2, 0.05F));
		return o;
	}

	/** Три коні в загоні для торгу (з'являються з циганом, поки ніхто не дивиться). */
	private static void horses(ServerLevel l, Builder b) {
		AABB pen = new AABB(b.world(2, -12, 8)).minmax(new AABB(b.world(6, 16, 10)));
		int have = l.getEntitiesOfClass(Horse.class, pen.inflate(2), h -> h.getPersistentData().getBoolean(HORSE)).size();
		for (int i = have; i < 3; i++) {
			Horse h = EntityType.HORSE.create(l);
			if (h == null)
				return;
			// на висоті вирівняного загону (а не початку поля): загін буває вищий — тоді коні з'являлись у землі
			BlockPos col = b.world(3 + i, 0, 9);
			BlockPos at = new BlockPos(col.getX(), Trees.ground(l, col.getX(), col.getZ()) + 1, col.getZ());
			h.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
			h.setVariant(Variant.values()[l.random.nextInt(Variant.values().length)]);
			h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.24 + l.random.nextDouble() * 0.1);
			h.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.6 + l.random.nextDouble() * 0.25);
			h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20 + l.random.nextInt(11));
			h.setHealth(h.getMaxHealth());
			h.setPersistenceRequired();
			h.getPersistentData().putBoolean(HORSE, true);
			l.addFreshEntity(h);
		}
	}

	private static void clearHorses(ServerLevel l, Builder b) {
		AABB pen = new AABB(b.world(-4, -12, 2)).minmax(new AABB(b.world(12, 20, 16)));
		for (Horse h : l.getEntitiesOfClass(Horse.class, pen, h -> h.getPersistentData().getBoolean(HORSE) && !h.isTamed()))
			if (l.getNearestPlayer(h, 32) == null)
				h.discard();
	}

	// ------------------------------------------------------------------ люди на ярмарку

	/** Раз на пів секунди: іти шляхом до ярмарку, стати на своє місце, торгувати; надвечір — шляхом додому. Без телепортів. */
	static void tickNpc(SettlerEntity e) {
		if (!isFairgoer(e) || e.tickCount % 10 != 0 || !(e.level() instanceof ServerLevel l))
			return;
		CompoundTag j = e.getPersistentData().getCompound(NPC);
		CompoundTag r = record(l, j.getString("Id"));
		boolean watched = l.getNearestPlayer(e, 40) != null;
		// опинився в землі (під ним підсипали майданчик, чи з'явився на старій висоті) — виступити нагору, на ґрунт
		if (!e.isPassenger() && e.isInWall()) {
			int gy = Trees.ground(l, e.getBlockX(), e.getBlockZ()) + 1;
			if (gy > e.getY() && gy - e.getY() <= 4) {
				e.getNavigation().stop();
				e.setPos(e.getX(), gy, e.getZ());
			}
		}
		if (r == null || l.getNearestPlayer(e, 160) == null && l.getGameTime() - j.getLong("Born") > 400) {
			if (!watched)
				vanish(l, e);
			return;
		}
		if (e.travelPaused()) {
			e.getNavigation().stop();
			return;
		}
		SettlementData data = SettlementData.get(l);
		CompoundTag road = Roads.road(data, r.getInt("Road"));
		List<int[]> points = road == null ? null : Roads.points(data, road);
		if (points == null)
			return;
		Builder b = builder(l, r);
		BlockPos gate = floor(b,r,11,-2);
		unstick(l, e, j, watched);
		boolean going = open(l, r) && !j.getBoolean("Leave");
		if (!going && !j.getBoolean("Leave")) {
			j.putBoolean("Leave", true);
			j.putBoolean("In", true);
			j.putInt("Dir", -j.getInt("Dir"));
			e.say(role(e) == MERCHANT ? "Ну, на сьогодні все — збираймо крам." : "Пора й додому, поки видно.");
		}
		if (going) {
			if (!j.getBoolean("In")) {
				if (e.position().distanceToSqr(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5) < 9) {
					j.putBoolean("In", true);
					return;
				}
				int idx = JourneyPath.advance(points, j.getInt("Idx"), j.getInt("Dir"), e.getX(), e.getY(), e.getZ());
				j.putInt("Idx", idx);
				if (Math.abs(idx - r.getInt("Index")) <= 5 || !JourneyPath.valid(idx, points.size()) || e.blockPosition().closerThan(gate, 14))
					walk(e, gate, 0.6);
				else {
					int[] pt = points.get(Mth(idx + j.getInt("Dir") * 5, points.size()));
					walk(e, new BlockPos(pt[0], pt[2] + 1, pt[1]), 0.6);
				}
				e.travelActivity(SettlerEntity.IDLE);
				return;
			}
			atFair(l, e, j, b, r);
			return;
		}
		// додому: спершу зібрати своє, тоді до брами, далі шляхом, а за обрієм — зникнути
		if (j.getBoolean("In")) {
			if (r.getBoolean("Tents") && pack(l, e, j, b, r))
				return;
			if (e.blockPosition().closerThan(gate, 2.5))
				j.putBoolean("In", false);
			else {
				e.travelActivity(SettlerEntity.IDLE);
				walk(e, gate, 0.6);
			}
			return;
		}
		int idx = JourneyPath.advance(points, j.getInt("Idx"), j.getInt("Dir"), e.getX(), e.getY(), e.getZ());
		j.putInt("Idx", idx);
		if ((Math.abs(idx - r.getInt("Index")) > 45 || !JourneyPath.valid(idx, points.size())) && !watched) {
			vanish(l, e);
			return;
		}
		if (JourneyPath.valid(idx, points.size())) {
			int[] pt = points.get(Mth(idx + j.getInt("Dir") * 5, points.size()));
			walk(e, new BlockPos(pt[0], pt[2] + 1, pt[1]), 0.6);
		}
	}

	private static int Mth(int i, int size) {
		return Math.max(0, Math.min(size - 1, i));
	}

	/**
	 * Застряг (у ямі, під укосом, на шляху за возом): мета далеко, а він чотири секунди на тому самому блоці — навіть
	 * коли навігація вже й шляху не знаходить (саме тоді й стоять як укопані). Коли ніхто не бачить — переходить до мети;
	 * на очах — вибирається, як живий: у ямі підсипає собі сходинку землі й вилазить, перед уступом — підскакує й
	 * тягнеться вперед, а земляний горбик, що впирається в голову, зрізає лопатою.
	 */
	private static void unstick(ServerLevel l, SettlerEntity e, CompoundTag j, boolean watched) {
		BlockPos here = e.blockPosition();
		long now = l.getGameTime();
		if (!j.contains("Goal") || now - j.getLong("GoalAt") > 30 || e.isPassenger()) {
			j.remove("StuckPos");
			return;
		}
		BlockPos target = BlockPos.of(j.getLong("Goal"));
		if (target.distSqr(here) < 4) {
			j.remove("StuckPos");
			return;
		}
		if (j.getLong("StuckPos") != here.asLong() || !j.contains("StuckPos")) {
			j.putLong("StuckPos", here.asLong());
			j.putLong("StuckAt", now);
			return;
		}
		if (now - j.getLong("StuckAt") < 80)
			return;
		j.putLong("StuckAt", now - 40);
		if (!watched) {
			int y = Trees.ground(l, target.getX(), target.getZ()) + 1;
			e.getNavigation().stop();
			e.moveTo(target.getX() + 0.5, y, target.getZ() + 0.5, e.getYRot(), e.getXRot());
			j.remove("StuckPos");
			return;
		}
		// у ямі: довкола хоч з одного боку стіна вища за крок, а мета — не нижче за нас
		int wall = Integer.MIN_VALUE;
		for (Direction d : Direction.Plane.HORIZONTAL)
			wall = Math.max(wall, Trees.ground(l, here.getX() + d.getStepX(), here.getZ() + d.getStepZ()) + 1);
		boolean pit = wall - here.getY() >= 2 && target.getY() >= here.getY() || target.getY() > here.getY() + 1;
		boolean free = l.getBlockState(here.above(2)).getCollisionShape(l, here.above(2)).isEmpty();
		if (pit && free && l.getBlockState(here).canBeReplaced() && l.getBlockState(here).getFluidState().isEmpty()) {
			e.getNavigation().stop();
			e.setPos(e.getX(), here.getY() + 1.05, e.getZ());
			l.setBlock(here, s(Blocks.COARSE_DIRT), 3);
			l.playSound(null, here, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, .7F, 1);
			e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			if (l.random.nextInt(3) == 0)
				e.say(new String[] {"Ох і ями ж тут нарили...", "Зараз, зараз вилізу.", "Хто ж тут копав, бодай йому!"}[l.random.nextInt(3)]);
			return;
		}
		// перед уступом чи горбиком: що впирається в голову (земля, трава) — зрізати; тоді підскочити вперед
		double dx = target.getX() + 0.5 - e.getX(), dz = target.getZ() + 0.5 - e.getZ(), len = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
		Direction d = Direction.getNearest(dx, 0, dz);
		BlockPos front = here.relative(d);
		for (BlockPos q : new BlockPos[] {front.above(), front.above(2)}) {
			BlockState st = l.getBlockState(q);
			if (!st.isAir() && Builder.natural(st) && !Builder.tree(st) && st.getFluidState().isEmpty() && !st.getCollisionShape(l, q).isEmpty()) {
				l.destroyBlock(q, false, e);
				e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				break;
			}
		}
		e.getJumpControl().jump();
		e.setDeltaMovement(e.getDeltaMovement().add(dx / len * 0.18, 0, dz / len * 0.18));
		e.getNavigation().recomputePath();
	}

	private static void walk(SettlerEntity e, BlockPos goal, double speed) {
		CompoundTag j = e.getPersistentData().getCompound(NPC);
		j.putLong("Goal", goal.asLong());
		j.putLong("GoalAt", e.level().getGameTime());
		if (e.getNavigation().isDone() || e.getNavigation().getTargetPos() == null || !e.getNavigation().getTargetPos().closerThan(goal, 1.5))
			e.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, speed);
	}

	private static void atFair(ServerLevel l, SettlerEntity e, CompoundTag j, Builder b, CompoundTag r) {
		int role = j.getInt("Role"), slot = j.getInt("Slot");
		boolean tents = r.getBoolean("Tents");
		// музика й конячник спершу ставлять браму, жердину, столи й загін — ходять від місця до місця
		if (tents && setUp(l, e, j, b, r))
			return;
		long seed = e.getUUID().getLeastSignificantBits();
		int[] spot;
		int act;
		BlockPos look;
		switch (role) {
			case HOST -> {
				spot=FairPavilions.point(slot,4,5);act=slot>=4?SettlerEntity.SELL:SettlerEntity.TALK;look=FairPavilions.at(b,r,slot,3,2,3);
				if(slot<4){j.putLong("Station",FairPavilions.at(b,r,slot,3,1,3).asLong());}
			}
			case MERCHANT -> {
				spot = merchantSpot(r,slot);
				act = SettlerEntity.SELL;
				look = b.world(spot[0], 1, 9);
			}
			case MUSICIAN -> {
				spot = new int[] {10, 11};
				act = SettlerEntity.MUSIC;
				look = b.world(10, 1, 6);
			}
			case DEALER -> {
				spot = new int[] {8, 9};
				act = SettlerEntity.TALK;
				look = b.world(4, 1, 9);
			}
			default -> {
				// покупець ходить від ятки до ятки, присідає до столу, дивиться коней
				int choice=(int)Math.floorMod(l.getDayTime()/400+seed,count(r)+3);
				int k=choice<count(r)?activeSlot(r,choice):8+choice-count(r);
				if (k < 8) {
					int[] m = merchantSpot(r,k);
					spot = new int[] {m[0], (north(k)?6:12)+offset(r,"Dz",k)};
					act = SettlerEntity.TALK;
					look = b.world(m[0], 1, m[1]);
				} else if (k == 8) {
					spot = new int[] {8 + (int) Math.floorMod(seed, 2), 8 + 2 * (int) Math.floorMod(seed >> 3, 2)};
					act = SettlerEntity.TALK;
					look = b.world(4, 1, 9);
				} else {
					spot = new int[] {k == 9 ? 17 : 20, Math.floorMod(seed, 2) == 0 ? 8 : 10};
					act = SettlerEntity.EAT;
					look = b.world(spot[0], 1, 9);
				}
			}
		}
		BlockPos goal = role==HOST?FairPavilions.at(b,r,slot,4,1,5):role==MERCHANT?b.world(spot[0],pad(r,slot,spot[0],spot[1])+1,spot[1]):floor(b,r,spot[0],spot[1]);
		if (e.position().distanceToSqr(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5) > 1.2) {
			walk(e, goal, 0.55);
			if (e.activity() != SettlerEntity.IDLE)
				e.travelActivity(SettlerEntity.IDLE);
			return;
		}
		// купець ставить намет, стоячи на своєму місці за майбутнім прилавком
		if (tents && role == MERCHANT && setUp(l, e, j, b, r))
			return;
		e.getNavigation().stop();
		e.getLookControl().setLookAt(look.getX() + 0.5, look.getY() + 1.4, look.getZ() + 0.5);
		if (e.activity() != act)
			e.travelActivity(act);
		if (role == MERCHANT && l.random.nextInt(24) == 0 && l.getNearestPlayer(e, 10) != null)
			e.say(cry(slot, l.random.nextInt(3)));
		if (role == DEALER && l.random.nextInt(30) == 0 && l.getNearestPlayer(e, 10) != null)
			e.say(new String[] {"Коні — як вітер! Підходь, пане, глянь на зуби!", "Цей вороний — від самого султана, присягаюсь!",
					"Недорого віддам, бо добрій людині — не жаль."}[l.random.nextInt(3)]);
		if (role == MUSICIAN && l.random.nextInt(6) == 0)
			l.playSound(null, e.blockPosition(), e.profession() == Profession.LIRNYK ? SoundEvents.NOTE_BLOCK_DIDGERIDOO.value() : SoundEvents.NOTE_BLOCK_GUITAR.value(),
					SoundSource.NEUTRAL, 0.7F, 0.6F + l.random.nextInt(8) * 0.1F);
	}

	private static String cry(int slot, int k) {
		String[][] all = {{"Горщики, глечики, макітри — звенять, як дзвін!", "Глиняне — не битеє, бо з любов'ю ліплене!", "Купи глечик — молоко не скисне!"},
				{"Діжки, барильця, балії — дубові, на віки!", "Бочка — не протече, хоч сто літ!", "Відра й діжки — підходьте!"},
				{"Полотно біле, рушники шиті — на весілля й на свято!", "Хустки, плахти, крайки — для молодиці й для дівки!", "Тканина — хоч до неба!"},
				{"Сокири, серпи, підкови — гострі, міцні!", "Кований ніж — і хліб, і сало, і ворогові!", "Підкову — на щастя, на дорогу!"},
				{"Мед липовий, мед гречаний — солодкий, як поцілунок!", "Віск, свічки — і до церкви, і до хати!", "Медок — до чаю, до кутя!"},
				{"Хліб свіжий, пироги гарячі!", "Яйця, буряки, гарбузи — з городу просто!", "Їжте, люди, поки тепле!"},
				{"Тараня, лящ в'ялений — до пива!", "Риба — з Дніпра, свіжа, ще хвостом б'є!", "Сітки, вудки — для рибалки!"},
				{"Заморський крам — тільки сьогодні!", "Сідла, повідці, дзвоники — з самого Царгорода!", "Підходь, дивись, не пожалкуєш!"}};
		return all[slot][k];
	}

	static boolean dealer(SettlerEntity e) {
		return isFairgoer(e) && role(e) == DEALER;
	}

	/** Володар шатра з атракціоном (ворожка, силач, наперсточник, колесо). */
	static boolean gameHost(SettlerEntity e) {
		return isFairgoer(e) && role(e) == HOST && e.getPersistentData().getCompound(NPC).getInt("Slot") < 4;
	}

	static boolean dealsIn(SettlerEntity e) {
		return dealer(e) || gameHost(e);
	}

	static boolean playAction(int a) {
		return a >= PLAY && a <= PLAY + 5;
	}

	@javax.annotation.Nullable
	private static FairAttractionEntity attraction(SettlerEntity e) {
		CompoundTag job = e.getPersistentData().getCompound(NPC);
		if (!job.contains("Station"))
			return null;
		return e.level().getBlockEntity(BlockPos.of(job.getLong("Station"))) instanceof FairAttractionEntity g ? g : null;
	}

	static String title(SettlerEntity e) {
		return switch (role(e)) {
			case MERCHANT -> e.getPersistentData().getCompound(NPC).getInt("Slot") == 7 ? "Крамар" : "Купець на ярмарку";
			case MUSICIAN -> "Музика";
			case DEALER -> "Конячник";
			case HOST -> FairPavilions.TITLES[e.getPersistentData().getCompound(NPC).getInt("Slot")];
			default -> e.female() ? "Гостя ярмарку" : "Гість ярмарку";
		};
	}

	static String greeting(SettlerEntity e) {
		return switch (role(e)) {
			case MERCHANT -> "Ярмарок, пане! Дивіться, вибирайте — сьогодні ціна ярмаркова.";
			case MUSICIAN -> "Граю, поки люди слухають. Ярмарок без музики — що борщ без буряка.";
			case HOST -> gameHost(e) ? switch (e.getPersistentData().getCompound(NPC).getInt("Slot")) {
				case 0 -> "Дай руку, соколе... ні, краще в кулю глянь. За 15 мідяків скажу, що тебе чекає в дорозі.";
				case 1 -> "Хто дужий? Бери молот, бий, поки сила на піку! За удар 10 мідяків, а влучиш — медаль.";
				case 2 -> "Де горошина? Око швидше за руку? Ставка 5, 15 або 25 мідяків. Вгадаєш — подвою!";
				default -> "Колесо фортуни! Крути за срібняк. У секторі може випасти медаль або монети.";
			} : e.getPersistentData().getCompound(NPC).getInt("Slot")==4?"Книжки, амулети, заморські дрібниці! Ярмаркові медалі також приймаю — за чотири віддам іменну бирку.":"Печиво, мед і пироги! За дві ярмаркові медалі — святковий торт.";
			case DEALER -> "Коня? Маю трьох — один кращий за другого. " + Services.price(HORSE_PRICE) + " — і він твій, з сідлом.";
			default -> "Прийш" + (e.female() ? "ла" : "ов") + " на ярмарок — подивитися, купити, людей побачити.";
		};
	}

	static void options(ServerPlayer sp, SettlerEntity e, ListTag opts) {
		if (role(e) == DEALER && !penHorses(sp.serverLevel(), e).isEmpty())
			Services.opt(opts, "Купити коня — " + Services.price(HORSE_PRICE), BUY_HORSE);
		if (gameHost(e)) {
			FairAttractionEntity g = attraction(e);
			if (g == null)
				return;
			if (g.ownedBy(sp.getUUID()) && (g.phase == 1 || g.phase == 2)) {
				Services.opt(opts, "Повернутися до гри", PLAY);
				return;
			}
			switch (g.kind()) {
				case FairGameRules.FORTUNE -> Services.opt(opts, "Поворожити — 15 мідяків", PLAY);
				case FairGameRules.STRONGMAN -> Services.opt(opts, "Вдарити молотом — 1 срібняк", PLAY);
				case FairGameRules.CUPS -> {
					Services.opt(opts, "Зіграти на 5 мідяків (повільно)", PLAY + 1);
					Services.opt(opts, "Ставка 15 мідяків (швидше)", PLAY + 3);
					Services.opt(opts, "Ставка 25 мідяків (найшвидше)", PLAY + 5);
				}
				default -> Services.opt(opts, "Крутнути колесо — 1 срібняк", PLAY);
			}
		}
	}

	private static List<Horse> penHorses(ServerLevel l, SettlerEntity e) {
		return l.getEntitiesOfClass(Horse.class, e.getBoundingBox().inflate(10, 3, 10), h -> h.getPersistentData().getBoolean(HORSE) && !h.isTamed());
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		if (playAction(a) && gameHost(e)) {
			FairAttractionEntity g = attraction(e);
			if (g == null) {
				Dialogue.open(sp, e, "Спершу закінчу облаштовувати шатро — тоді й почнемо.");
				return;
			}
			String refusal = g.start(sp, a - PLAY);
			if (refusal != null) {
				Dialogue.open(sp, e, refusal);
				return;
			}
			// заплачено — розмова закривається, і камера одразу переходить до гри. Сцену відкриває сам клієнт (як при кліку
			// по атракціону): відкрита сервером сцена в Diegesis лишалась «напіввідкритою» — сервер вважав гравця в ній, а
			// камера не приходила, і наступний вхід зависав без відгуку («через раз»). Тож спершу скидаємо старий сеанс.
			e.stopTalking();
			sp.closeContainer();
			FairDiegesis.close(sp);
			VillageNet.play(sp, g.getBlockPos());
			return;
		}
		if (a != BUY_HORSE || role(e) != DEALER)
			return;
		List<Horse> list = penHorses(sp.serverLevel(), e);
		if (list.isEmpty()) {
			Dialogue.open(sp, e, "Усіх розібрали! Приходь на той ярмарок.");
			return;
		}
		if (!Services.pay(sp, HORSE_PRICE)) {
			Dialogue.open(sp, e, "Ой, пане, за такі гроші — хіба лоша на мотузку. " + Services.price(HORSE_PRICE) + "!");
			return;
		}
		Horse h = list.get(0);
		h.setTamed(true);
		h.setOwnerUUID(sp.getUUID());
		h.equipSaddle(null);
		h.getPersistentData().remove(HORSE);
		sp.serverLevel().playSound(null, h.blockPosition(), SoundEvents.HORSE_SADDLE, SoundSource.NEUTRAL, 0.8F, 1F);
		CompoundTag r = record(sp.serverLevel(), e.getPersistentData().getCompound(NPC).getString("Id"));
		if (r != null && r.getBoolean("Tents"))
			gateOpen(sp.serverLevel(),builder(sp.serverLevel(),r),r,true);
		Dialogue.open(sp, e, "По руках! Осідланий, ворота відчинені — веди. Хай везе тебе, як вітер!");
	}

	// ------------------------------------------------------------------ перевірка

	static String debug(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		ListTag all = SettlementData.get(l).global.getList(KEY, 10);
		CompoundTag best = null;
		double bd = Double.MAX_VALUE;
		for (var tag : all) {
			double d = BlockPos.of(((CompoundTag) tag).getLong("Anchor")).distSqr(sp.blockPosition());
			if (d < bd) {
				bd = d;
				best = (CompoundTag) tag;
			}
		}
		if (best == null)
			return "§7Ярмарків ще нема: поле стає посеред довгого шляху (130+ точок) між двома селами, коли там завантажено місцевість і поруч нікого. §7/olenchik yarmarok tut — поставити біля найближчого шляху.";
		long day = Village.day(l);
		int wait = Math.floorMod(-(int) (day + best.getInt("Shift")), PERIOD);
		BlockPos a = BlockPos.of(best.getLong("Origin"));
		return "§6Ярмарків: " + all.size() + ". Найближчий: " + a.getX() + " " + a.getY() + " " + a.getZ() + " (" + (int) Math.sqrt(bd) + " бл.), "
				+ (wait == 0 ? "сьогодні!" : "за " + wait + " дн.") + " §7/olenchik yarmarok zaraz — зробити сьогодні.";
	}

	/** Для перевірки: поставити ярмаркове поле біля найближчого шляху між селами (там, де стоїш). */
	static String here(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		ListTag rs = Roads.roadsTag(data);
		List<int[]> candidates = new ArrayList<>();
		for (int ri = 0; ri < rs.size(); ri++) {
			CompoundTag road = rs.getCompound(ri);
			if (road.getBoolean("Spur"))
				continue;
			List<int[]> pts = Roads.points(data, road);
			if (pts == null)
				continue;
			int bestI=-1; double bd=96*96;
			for (int i = 8; i < pts.size()-8; i++) {
				int[] q = pts.get(i);
				double dx = q[0] + 0.5 - sp.getX(), dz = q[1] + 0.5 - sp.getZ();
				if (dx * dx + dz * dz < bd) {
					bd = dx * dx + dz * dz;
					bestI = i;
				}
			}
			if(bestI>=0)candidates.add(new int[]{ri,bestI,(int)bd});
		}
		if (candidates.isEmpty())
			return "§cУ межах 96 блоків немає придатної дороги між селами. Підійди до такої дороги.";
		candidates.sort(java.util.Comparator.comparingInt(a -> a[2]));
		for(int n=0;n<Math.min(4,candidates.size());n++) {
			int[] candidate=candidates.get(n); CompoundTag road=rs.getCompound(candidate[0]);
			if(consider(l,data,road,Roads.points(data,road),candidate[0],candidate[1]))
				return "§aЯрмаркове поле поставлено біля шляху. " + debug(sp);
		}
		return "§cБіля дороги не знайдено місця під поле" + (lastReason.isEmpty() ? " (не завантажено місцевість, близько село чи інший ярмарок)" : ": " + lastReason)
				+ ". Пройди трохи вздовж дороги і спробуй знову.";
	}

	/** Operator preview: finish the exact worker blueprints now, without waiting through a whole building day. */
	static String ready(ServerPlayer player) {
		ServerLevel level=player.serverLevel();SettlementData data=SettlementData.get(level);CompoundTag nearest=null;double distance=128*128;
		for(var tag:data.global.getList(KEY,10)){CompoundTag r=(CompoundTag)tag;double d=BlockPos.of(r.getLong("Origin")).distSqr(player.blockPosition());if(d<distance){nearest=r;distance=d;}}
		if(nearest==null) {
			String result=here(player);
			for(var tag:data.global.getList(KEY,10)){CompoundTag r=(CompoundTag)tag;double d=BlockPos.of(r.getLong("Origin")).distSqr(player.blockPosition());if(d<distance){nearest=r;distance=d;}}
			if(nearest==null)return "§cПоле не створено. " + result;
		}
		Builder builder=builder(level,nearest);if(!loaded(level,builder))return "§7Спершу завантаж місцевість довкола ярмарку.";
		if(!nearest.getBoolean("Pavilions"))return "§7Це старе мале поле. Створи нове: /olenchik yarmarok tut.";
		long day=Village.day(level);
		if(nearest.contains("Pads"))clearAll(level,builder,nearest);
		sweep(level,builder);
		nearest.putLong("Seed",day);layout(builder,nearest,day*341873128712L+nearest.getString("Id").hashCode());
		for(int group=0;group<16;group++)
			for(Builder.Rec pc:construction(builder,nearest,group))if(Builder.natural(builder.get(pc.x(),pc.y(),pc.z())))builder.set(pc.x(),pc.y(),pc.z(),pc.state());
		builder.finish();
		for(int group=0;group<16;group++) {
			for(Builder.Rec pc:pieces(builder,nearest,group)) {
				BlockState current=builder.get(pc.x(),pc.y(),pc.z());
				if(!current.isAir()&&!Builder.natural(current)&&!current.is(pc.state().getBlock()))continue;
				builder.set(pc.x(),pc.y(),pc.z(),pc.state());BlockPos at=builder.world(pc.x(),pc.y(),pc.z());
				if(level.getBlockEntity(at) instanceof FairAttractionEntity game){game.fair=nearest.getString("Id");game.changed();}
			}
		}
		builder.finish();nearest.putInt("Prepared",65535);nearest.putInt("Felled",65535);nearest.putLong("Dressed",day);nearest.putInt("Shift",Math.floorMod(-(int)day,PERIOD));nearest.putLong("SpDay",-1);data.changed();
		return "§aШатра й атракціони зібрано. Ярмарок сьогодні; відвідувачі та господарі ще підходять дорогою.";
	}

	/** Для перевірки: ярмарок найближчого поля — сьогодні. */
	static String today(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag best = null;
		double bd = Double.MAX_VALUE;
		for (var tag : data.global.getList(KEY, 10)) {
			double d = BlockPos.of(((CompoundTag) tag).getLong("Anchor")).distSqr(sp.blockPosition());
			if (d < bd) {
				bd = d;
				best = (CompoundTag) tag;
			}
		}
		if (best == null)
			return "§7Нема ярмаркового поля. Спершу стань біля дороги й введи /olenchik yarmarok tut або /olenchik yarmarok hotovyi.";
		best.putInt("Shift", Math.floorMod(-(int) Village.day(l), PERIOD));
		best.putLong("SpDay", -1);
		data.changed();
		return "§aЯрмарок сьогодні й завтра (з " + OPEN + ":00 до " + CLOSE + ":00 наступного дня). Люди підходять шляхом з обох боків.";
	}
}
