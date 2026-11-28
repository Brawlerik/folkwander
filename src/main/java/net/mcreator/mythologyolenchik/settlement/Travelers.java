package net.mcreator.mythologyolenchik.settlement;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/** Подорожні йдуть готовим шляхом, гостюють у селі, а за наявності місця — оселяються. */
public final class Travelers {
	static final String KEY="RoadJourney";
	private static final int ROAD=0,VISIT=1,RETURN=2,PARK=3;
	private static final int KIN=0,PILGRIM=1,MARKET=2,SETTLE=3,POST=4;
	private Travelers() {}

	static boolean isTraveler(SettlerEntity e) { return e.getPersistentData().contains(KEY,10); }
	static boolean onRoad(SettlerEntity e) {
		return isTraveler(e)&&e.getPersistentData().getCompound(KEY).getInt("Phase")!=VISIT;
	}

	/** Раз на десять секунд; не вантажить і не генерує чанків заради появи людини. */
	static void tickWorld(ServerLevel level) {
		if(level.getGameTime()%200!=0)return;
		SettlementData data=SettlementData.get(level);
		CompoundTag seen=data.global.getCompound("TravelersSeen");
		for(ServerPlayer player:level.players()) {
			String id=player.getUUID().toString();
			if(player.isSpectator()||seen.contains(id)&&level.getGameTime()-seen.getLong(id)<1800||level.random.nextInt(3)!=0)continue;
			if(spawn(level,player,-1)!=null) {
				seen.putLong(id,level.getGameTime());data.global.put("TravelersSeen",seen);data.changed();
			}
		}
	}

	/** Поява тільки за 48+ блоків від кожного гравця й на вже намальованій сухій дорозі. */
	@Nullable static SettlerEntity spawn(ServerLevel level,ServerPlayer player,int requestedStyle) {
		if(level.getEntitiesOfClass(SettlerEntity.class,player.getBoundingBox().inflate(160),Travelers::isTraveler).size()>=4)return null;
		SettlementData data=SettlementData.get(level);
		for(Roads.Connection connection:Roads.connections(data)) {
			List<int[]> points=connection.points();
			int closest=JourneyPath.nearest(points,player.getX(),player.getZ());
			int[] near=points.get(closest);
			if(Math.hypot(near[0]-player.getX(),near[1]-player.getZ())>40)continue;
			int first=level.random.nextBoolean()?1:-1;
			for(int direction:new int[]{first,-first})for(int offset:new int[]{76,96,60}) {
				int index=closest-direction*offset;
				if(index<8||index>=points.size()-8)continue;
				int[] point=points.get(index);
				BlockPos column=new BlockPos(point[0],point[2]+1,point[1]);
				if(point[3]!=0||!level.isPositionEntityTicking(column)||level.getNearestPlayer(column.getX()+0.5,column.getY(),column.getZ()+0.5,48,false)!=null)continue;
				CompoundTag road=Roads.road(data,connection.index());
				boolean painted=false;
				for(long chunk:road.getLongArray("Done"))if(chunk==new ChunkPos(column).toLong()){painted=true;break;}
				if(!painted)continue;
				BlockPos feet=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
				var floor=level.getBlockState(feet.below());
				if(Math.abs(feet.getY()-column.getY())>2||!floor.getFluidState().isEmpty()
						||!floor.is(Blocks.DIRT_PATH)&&!floor.is(Blocks.COARSE_DIRT)&&!floor.is(Blocks.GRAVEL))continue;
				int[] end=points.get(direction>0?points.size()-1:0);
				Settlement target=distance(end,connection.from().center)<distance(end,connection.to().center)?connection.from():connection.to();
				Settlement source=target==connection.from()?connection.to():connection.from();
				if(feet.closerThan(target.center,target.radius+16)||feet.closerThan(source.center,source.radius+16))continue;
				SettlerEntity traveler=SettlementContent.settler.create(level);
				if(traveler==null)return null;
				int[] styles={1,4,4,2,3};
				// листоноша: верхи, з торбою листів і ріжком; так само їде шляхом від села до села
				boolean post=requestedStyle==5||requestedStyle<0&&level.random.nextInt(6)==0;
				int style=post?3:requestedStyle<0?styles[level.random.nextInt(styles.length)]:Math.max(1,Math.min(4,requestedStyle));
				boolean female=!post&&level.random.nextBoolean();
				String name=PeopleNames.full(source.culture,PeopleNames.first(source.culture,female,level.random),PeopleNames.family(source.culture,level.random),female);
				Profession profession=style==2||style==4?Profession.WEAVER:Profession.FARMER;
				traveler.setupTraveler(target,source.culture,profession,female,name,style);
				traveler.moveTo(feet.getX()+0.5,feet.getY(),feet.getZ()+0.5,0,0);
				if(!level.noCollision(traveler))continue;
				CompoundTag journey=new CompoundTag();
				journey.putInt("From",source.id);journey.putInt("To",target.id);journey.putString("Source",source.name);
				journey.putInt("Road",connection.index());journey.putInt("Index",index);journey.putInt("Dir",direction);
				journey.putInt("Style",style);journey.putInt("Purpose",post?POST:level.random.nextInt(4));
				journey.putLong("Born",level.getGameTime());
				selectHost(journey,target,traveler.getUUID().hashCode());
				traveler.getPersistentData().put(KEY,journey);
				TravelerHorseEntity horse=null;
				if(style==3) {
					horse=SettlementContent.travelerHorse.create(level);
					if(horse==null)return null;
					horse.moveTo(traveler.getX(),traveler.getY(),traveler.getZ(),0,0);
					horse.setTamed(true);horse.setAge(0);horse.setOwnerUUID(traveler.getUUID());horse.equipSaddle(null);
					horse.setVariant(Variant.values()[level.random.nextInt(Variant.values().length)]);
					horse.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(post?0.31+level.random.nextDouble()*0.03:0.26);
					if(!level.noCollision(horse)||!level.getBlockState(feet.above(2)).getCollisionShape(level,feet.above(2)).isEmpty()
							||!level.getBlockState(feet.above(3)).getCollisionShape(level,feet.above(3)).isEmpty())continue;
					journey.putUUID("Horse",horse.getUUID());
					if(!level.addFreshEntity(horse))continue;
				}
				// на торг пішки — часто з ручним візком, повним краму; візок їде позаду, вздовж шляху
				HandCartEntity cart=null;
				if(style!=3&&journey.getInt("Purpose")==MARKET&&level.random.nextInt(5)<3) {
					int[] back=points.get(index-direction*2);
					double bx=back[0]-point[0],bz=back[1]-point[1],bl=Math.max(0.01,Math.hypot(bx,bz));
					cart=SettlementContent.handCart.create(level);
					if(cart!=null) {
						double cx=feet.getX()+0.5+bx/bl*HandCartEntity.REACH,cz=feet.getZ()+0.5+bz/bl*HandCartEntity.REACH;
						float yaw=(float)(Math.atan2(-bz,-bx)*180/Math.PI)-90F;
						cart.moveTo(cx,feet.getY(),cz,yaw,0);cart.yBodyRot=yaw;cart.yHeadRot=yaw;
						if(!level.noCollision(cart))cart=null;
						else {cart.setOwner(traveler.getUUID());cart.load(goods(level.random,null));journey.putUUID("Cart",cart.getUUID());}
					}
				}
				if(!level.addFreshEntity(traveler)){if(horse!=null)horse.discard();return null;}
				if(horse!=null)traveler.startRiding(horse,true);
				if(cart!=null&&level.addFreshEntity(cart))cart.attach(traveler);
				else journey.remove("Cart");
				return traveler;
			}
		}
		return null;
	}

	/** Крам на торг (old==null) або те, що везуть додому: трохи непроданого й покупки. */
	private static net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> goods(net.minecraft.util.RandomSource r,@Nullable HandCartEntity old) {
		net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> out=net.minecraft.core.NonNullList.create();
		Object[][] sell={{Items.WHEAT,16,48},{Items.POTATO,12,32},{Items.CARROT,12,32},{Items.PUMPKIN,2,6},{Items.WHITE_WOOL,4,12},{Items.EGG,6,16},
				{Items.HAY_BLOCK,2,5},{Items.APPLE,8,20},{Items.BEETROOT,8,20},{Items.HONEY_BOTTLE,2,4},{Items.MELON,1,3},{Items.BROWN_WOOL,3,8}};
		Object[][] buy={{Items.BREAD,4,10},{SettlementContent.salt,4,12},{Items.LEATHER,2,6},{Items.CANDLE,2,6},{Items.FLOWER_POT,1,3},{Items.IRON_NUGGET,4,12},
				{Items.STRING,4,10},{Items.SUGAR,4,10},{Items.BUCKET,1,1},{Items.SHEARS,1,1},{Items.DECORATED_POT,1,2}};
		Object[][] from=old==null?sell:buy;
		java.util.List<Object[]> pool=new java.util.ArrayList<>(java.util.Arrays.asList(from));
		java.util.Collections.shuffle(pool,new java.util.Random(r.nextLong()));
		if(old!=null)
			for(int i=0;i<9&&out.size()<2;i++) {
				net.minecraft.world.item.ItemStack s=old.cargo().getItem(i);
				if(!s.isEmpty()&&r.nextBoolean()) { s=s.copy();s.setCount(Math.max(1,s.getCount()/3));out.add(s); }
			}
		int n=(old==null?4:3)+r.nextInt(3)+(old==null?0:out.size());
		for(Object[] o:pool) {
			if(out.size()>=n)break;
			int lo=(Integer)o[1],hi=(Integer)o[2];
			out.add(new net.minecraft.world.item.ItemStack((Item)o[0],lo+r.nextInt(hi-lo+1)));
		}
		return out;
	}
	@Nullable private static HandCartEntity cart(ServerLevel level,CompoundTag j) {
		return j.hasUUID("Cart")&&level.getEntity(j.getUUID("Cart")) instanceof HandCartEntity c&&c.isAlive()?c:null;
	}

	private static double distance(int[] p,BlockPos pos) { return Math.hypot(p[0]-pos.getX(),p[1]-pos.getZ()); }
	private static java.util.Optional<TravelerHorseEntity> horse(ServerLevel level,CompoundTag j) {
		return j.hasUUID("Horse")&&level.getEntity(j.getUUID("Horse")) instanceof TravelerHorseEntity h&&h.isAlive()
				?java.util.Optional.of(h):java.util.Optional.empty();
	}



	private static void selectHost(CompoundTag journey,Settlement village,int seed) {
		List<Resident> hosts=village.residents.stream().filter(r->{
			Building home=village.building(r.home);
			return !r.dead&&home!=null&&Village.isHouse(home.type())&&home.type()!=BuildingType.PUSTKA;
		}).toList();
		if(!hosts.isEmpty()) {
			Resident host=hosts.get(Math.floorMod(seed,hosts.size()));
			journey.putInt("Host",host.home);journey.putString("HostName",host.name);
		}
	}

	static void tick(SettlerEntity e) {
		if(!isTraveler(e)||e.tickCount%10!=0||!(e.level() instanceof ServerLevel level))return;
		CompoundTag j=e.getPersistentData().getCompound(KEY);
		if(level.getGameTime()-j.getLong("Born")>600&&level.getNearestPlayer(e,128)==null) { removeUnseen(e,level,j);return; }
		if(e.travelPaused()) { e.getNavigation().stop();horse(level,j).ifPresent(h->h.getNavigation().stop());return; }
		SettlementData data=SettlementData.get(level);
		Settlement village=data.byId(j.getInt("To"));
		if(village==null) { if(level.getNearestPlayer(e,48)==null)removeUnseen(e,level,j);return; }
		if(j.getInt("Phase")==VISIT) {
			if(j.getInt("Purpose")==SETTLE&&e.blockPosition().closerThan(village.square(),24)&&settle(e,village,data,j))return;
			if(level.getGameTime()>=j.getLong("Leave")&&Village.hour(level)>=7&&Village.hour(level)<20)depart(e,village,data,j);
			return;
		}
		if(j.getInt("Phase")==PARK) { park(e,level,j);return; }
		if((j.getInt("Phase")==RETURN||j.getInt("Phase")==ROAD&&!j.contains("Park"))&&j.hasUUID("Horse")&&e.getVehicle()==null) {
			var horse=horse(level,j);
			if(horse.isPresent()) {
				Horse h=horse.get();
				if(e.distanceToSqr(h)>4){walk(e,h.blockPosition(),0.9);return;}
				if(!h.getPassengers().isEmpty()) { j.remove("Horse"); }
				else {e.startRiding(h,true);h.clearRestriction();}
			} else if(j.contains("Park")&&!level.hasChunkAt(BlockPos.of(j.getLong("Park"))))return;
			else j.remove("Horse");
		}
		CompoundTag road=Roads.road(data,j.getInt("Road"));
		List<int[]> points=road==null?null:Roads.points(data,road);
		if(points==null)return;
		Mob mover=e.getVehicle() instanceof TravelerHorseEntity h?h:e;
		// з візком: спершу стати між ручками (спереду візка) і взятися — тоді в дорогу
		HandCartEntity cart=mover==e?cart(level,j):null;
		if(cart==null&&mover==e&&j.hasUUID("Cart")&&e.tickCount>200)j.remove("Cart"); // візок пропав — далі налегці
		if(cart!=null&&!cart.pulledBy(e)) {
			float yr=cart.getYRot()*(float)Math.PI/180F;
			double fx=cart.getX()-Math.sin(yr)*HandCartEntity.REACH,fz=cart.getZ()+Math.cos(yr)*HandCartEntity.REACH;
			if(Math.hypot(e.getX()-fx,e.getZ()-fz)>1.1&&e.distanceTo(cart)>1.9) {
				e.travelActivity(SettlerEntity.IDLE);
				walk(e,BlockPos.containing(fx,cart.getY(),fz),0.9);
				return;
			}
			e.getNavigation().stop();
			cart.attach(e);
		}
		if(mover==e&&j.getInt("Purpose")==PILGRIM&&Waysides.prayerStop(level,e,j))return;
		if(j.getInt("Purpose")==POST&&mover!=e&&level.random.nextInt(50)==0&&level.getNearestPlayer(e,40)!=null)
			level.playSound(null,e.blockPosition(),net.minecraft.sounds.SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(),net.minecraft.sounds.SoundSource.NEUTRAL,1.4F,1.15F);
		int index=JourneyPath.advance(points,j.getInt("Index"),j.getInt("Dir"),mover.getX(),mover.getY(),mover.getZ());
		j.putInt("Index",index);
		e.travelActivity(cart!=null?SettlerEntity.PULL:SettlerEntity.IDLE);
		BlockPos goal;
		if(JourneyPath.valid(index,points.size())) {
			int[] point=points.get(index);goal=new BlockPos(point[0],point[2]+1,point[1]);
		} else {
			goal=village.square().north(3);
			if(mover instanceof TravelerHorseEntity h&&horizontal(h,goal)<40) {
				BlockPos spot=parkingSpot(level,h,goal);
				j.putLong("Park",spot.asLong());j.putInt("Phase",PARK);park(e,level,j);return;
			}
			if(horizontal(e,goal)<4&&Math.abs(e.getY()-goal.getY())<3) { arrive(e,level,j);return; }
		}
		// пішки — звичайним кроком (не плентаючись), верхи — риссю; пошта — на баскому коні
		walk(mover,goal,mover==e?(cart!=null?0.82:j.getInt("Style")==4?0.9:1.0):j.getInt("Purpose")==POST?1.0:1.2);
		// За видимої перешкоди пробує знову; не стрибає вперед і не телепортується.
		Vec3 last=new Vec3(j.getDouble("PX"),j.getDouble("PY"),j.getDouble("PZ"));
		int stuck=mover.position().distanceToSqr(last)<0.04?j.getInt("Stuck")+1:0;
		if(stuck>=2&&mover instanceof TravelerHorseEntity h&&horizontal(h,goal)<20) {
			h.getNavigation().stop();
			h.getMoveControl().setWantedPosition(goal.getX()+0.5,goal.getY(),goal.getZ()+0.5,1.25);
			if(h.horizontalCollision&&h.onGround())h.getJumpControl().jump();
		}
		j.putInt("Stuck",stuck);j.putDouble("PX",mover.getX());j.putDouble("PY",mover.getY());j.putDouble("PZ",mover.getZ());
		if(stuck>120&&level.getNearestPlayer(e,64)==null)removeUnseen(e,level,j);
	}


	private static double horizontal(net.minecraft.world.entity.Entity e,BlockPos pos) { return Math.hypot(e.getX()-pos.getX()-0.5,e.getZ()-pos.getZ()-0.5); }

	private static void walk(Mob mob,BlockPos goal,double speed) {
		if(!(mob.level() instanceof ServerLevel level)||!level.isPositionEntityTicking(goal)){mob.getNavigation().stop();return;}
		BlockPos next=goal;
		if(horizontal(mob,goal)>24) {
			Vec3 delta=Vec3.atBottomCenterOf(goal).subtract(mob.position()).normalize().scale(16);
			BlockPos column=BlockPos.containing(mob.position().add(delta));
			if(!level.isPositionEntityTicking(column))return;
			next=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
		}
		mob.getNavigation().moveTo(next.getX()+0.5,next.getY(),next.getZ()+0.5,speed);
		mob.getLookControl().setLookAt(next.getX()+0.5,next.getY()+1,next.getZ()+0.5);
	}
	private static BlockPos parkingSpot(ServerLevel level,TravelerHorseEntity horse,BlockPos goal) {
		double dx=goal.getX()-horse.getX(),dz=goal.getZ()-horse.getZ(),len=Math.max(1,Math.hypot(dx,dz));
		for(int side:new int[]{1,-1}) {
			BlockPos column=BlockPos.containing(horse.getX()-dz/len*3*side,horse.getY(),horse.getZ()+dx/len*3*side);
			if(!level.isPositionEntityTicking(column))continue;
			BlockPos p=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
			if(Math.abs(p.getY()-horse.getY())>2||!level.getFluidState(p.below()).isEmpty()||!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP))continue;
			if(level.noCollision(horse,horse.getBoundingBox().move(p.getX()+0.5-horse.getX(),p.getY()-horse.getY(),p.getZ()+0.5-horse.getZ())))return p;
		}
		return horse.blockPosition();
	}
	private static void park(SettlerEntity e,ServerLevel level,CompoundTag j) {
		var found=horse(level,j);
		if(found.isEmpty()){j.putInt("Phase",ROAD);return;}
		TravelerHorseEntity h=found.get();BlockPos goal=BlockPos.of(j.getLong("Park"));
		if(horizontal(h,goal)>1.5){walk(h,goal,0.8);return;}
		h.getNavigation().stop();h.restrictTo(goal,2);
		e.stopRiding();j.putInt("Phase",ROAD);
	}
	private static void arrive(SettlerEntity e,ServerLevel level,CompoundTag j) {
		e.getNavigation().stop();j.putInt("Phase",VISIT);j.putLong("Arrived",level.getGameTime());
		HandCartEntity cart=cart(level,j);
		if(cart!=null)cart.release(); // візок лишається на краю майдану, ручками на землі
		j.putLong("Leave",level.getGameTime()+6000+Math.floorMod(e.getUUID().hashCode(),6000));
		e.setTravelLook(j.getInt("Style")|8);e.replanTravel();
	}

	@Nullable static SettlerEntity.Plan visitPlan(SettlerEntity e,Settlement village,ServerLevel level) {
		CompoundTag j=e.getPersistentData().getCompound(KEY);
		int purpose=j.getInt("Purpose"),hour=Village.hour(level),seed=e.getUUID().hashCode();
		Building host=j.contains("Host")?village.building(j.getInt("Host")):null;
		if(hour>=22||hour<6) {
			BlockPos rest=host==null?Village.tavernSeat(village,seed):Village.inside(host,village.culture);
			return new SettlerEntity.Plan(rest==null?village.square().east(3):rest,SettlerEntity.SLEEP,0.8F,Items.AIR,false,true);
		}
		if(purpose==PILGRIM&&hour>=7&&hour<16&&village.find(BuildingType.SHRINE)>=0) {
			Building shrine=village.buildings.get(village.find(BuildingType.SHRINE));
			return new SettlerEntity.Plan(Village.congregation(shrine,village.culture,seed),SettlerEntity.PRAY,0.8F,Items.AIR,false,false);
		}
		long since=since(level,j);
		// листоноша: від хати до хати з листом у руці, а розніс — перепочити в шинку
		if(purpose==POST) {
			List<Building> doors=houses(village);
			int k=(int)(since/500);
			if(hour<18&&k<Math.min(5,doors.size()))
				return new SettlerEntity.Plan(Village.porch(doors.get(Math.floorMod(seed+k,doors.size())),village.culture),SettlerEntity.GIVE,0.9F,Items.PAPER,false,false);
			BlockPos seat=Village.tavernSeat(village,seed);
			if(seat!=null)return new SettlerEntity.Plan(seat,SettlerEntity.EAT,0.8F,Items.BREAD,true,false);
			return new SettlerEntity.Plan(Village.squareSpot(village,seed),SettlerEntity.TALK,0.85F,Items.AIR,false,false);
		}
		// до рідні: спершу гостинець на поріг, на обід і вечерю — за стіл у господарів, решту дня — балачки на ґанку
		if(purpose==KIN&&host!=null) {
			BlockPos porch=Village.porch(host,village.culture).relative(host.facing().getClockWise());
			if(since<900)return new SettlerEntity.Plan(porch,SettlerEntity.GIVE,0.9F,Items.CAKE,false,false);
			if(hour>=12&&hour<14||hour>=18)
				return new SettlerEntity.Plan(Village.inside(host,village.culture),SettlerEntity.EAT,0.8F,Items.BREAD,true,false);
			return new SettlerEntity.Plan(porch,SettlerEntity.TALK,0.8F,Items.AIR,false,false);
		}
		// переселенець: розпитати старосту, обійти пустки й вільні ділянки
		if(purpose==SETTLE&&hour<18) {
			int k=(int)(since/900);
			int el=village.find(BuildingType.ELDER);
			if(k==0&&el>=0)
				return new SettlerEntity.Plan(Village.porch(village.buildings.get(el),village.culture),SettlerEntity.TALK,0.85F,Items.AIR,false,false);
			List<Building> empty=new java.util.ArrayList<>();
			for(Building b:village.buildings)if(b.type()==BuildingType.PUSTKA||b.reserved()&&b.pw()>0)empty.add(b);
			if(!empty.isEmpty()&&k<=3)
				return new SettlerEntity.Plan(empty.get(Math.floorMod(seed+k,empty.size())).door(),SettlerEntity.IDLE,0.8F,Items.AIR,false,false);
			if(host!=null)
				return new SettlerEntity.Plan(Village.porch(host,village.culture).relative(host.facing().getClockWise()),SettlerEntity.TALK,0.8F,Items.AIR,false,false);
		}
		// торг: від ятки до ятки, у руках — що вже купив
		if(hour<18) {
			BlockPos[] stall=Village.stall(village,Math.floorMod(seed+hour/2,4));
			Item got=purpose==MARKET&&since>1200?new Item[]{Items.BREAD,Items.EGG,Items.APPLE,Items.CARROT}[Math.floorMod(seed+hour/2,4)]:Items.AIR;
			return new SettlerEntity.Plan(stall==null?Village.squareSpot(village,seed):stall[1],SettlerEntity.TALK,0.85F,got,false,false);
		}
		BlockPos table=Village.tavernSeat(village,seed);
		return new SettlerEntity.Plan(table==null?village.square().east(3):table,SettlerEntity.EAT,0.8F,Items.BREAD,table!=null,false);
	}

	private static long since(ServerLevel level,CompoundTag j) {
		return level.getGameTime()-(j.contains("Arrived")?j.getLong("Arrived"):j.getLong("Leave")-9000);
	}

	private static List<Building> houses(Settlement village) {
		List<Building> out=new java.util.ArrayList<>();
		for(int i=0;i<village.buildings.size();i++) {
			Building b=village.buildings.get(i);
			if(village.populated.contains(i)&&!b.reserved()&&Village.isHouse(b.type())&&b.type()!=BuildingType.PUSTKA)out.add(b);
		}
		return out;
	}

	/** «Чим займаєшся?» — подорожній каже, навіщо прийшов і що робить саме зараз. */
	static String doing(SettlerEntity e,ServerLevel level) {
		CompoundTag j=e.getPersistentData().getCompound(KEY);
		String src=j.getString("Source");boolean f=e.female();
		if(j.getInt("Phase")!=VISIT)return greeting(e);
		long since=since(level,j);
		return switch(j.getInt("Purpose")) {
			case POST->since<2500&&Village.hour(level)<18?"Розношу листи по хатах: кому від сина з війська, кому від свата з-за річки. Розкладу — й перепочину в шинку, а зранку назад, до "+src+"."
					:"Пошту розніс, тепер перепочиваю. Зранку — назад, до "+src+". Листи до сусідів беріть на поштовій станції при шляху.";
			case KIN->"Гостюю в рідні"+(j.contains("HostName")?" — у "+j.getString("HostName"):"")+": привез"+(f?"ла":"")+" гостинця, пообідаємо разом, наговоримося. День-другий — і додому, до "+src+".";
			case PILGRIM->"Ходжу на прощу. Тут помолюся до обіду, тоді перепочину — і далі в дорогу.";
			case MARKET->"Прийш"+(f?"ла":"ов")+" на торг: обходжу ятки, торгуюся, купую, чого вдома бракує. Під вечір — до шинку, а зранку — додому, до "+src+".";
			default->"Шукаю, де б осісти. Розпитав"+(f?"ла":"")+" старосту, обходжу пустки й вільні ділянки — може, знайдеться хата й для мене.";
		};
	}

	private static boolean settle(SettlerEntity e,Settlement village,SettlementData data,CompoundTag j) {
		Resident existing=village.resident(e.getUUID());
		if(existing!=null&&!existing.dead) {
			e.adoptHome(village,existing.home,0);e.getPersistentData().remove(KEY);e.setTravelLook(0);return true;
		}
		for(int i=0;i<village.buildings.size();i++) {
			Building b=village.buildings.get(i);
			if(!village.populated.contains(i)||b.reserved()||!Village.isHouse(b.type())||b.type()==BuildingType.PUSTKA)continue;
			int occupants=0;for(Resident r:village.residents)if(r.home==i)occupants++;
			if(occupants>=4||occupants>=Sleep.capacity((ServerLevel)e.level(),village,i))continue;
			Resident r=new Resident();r.uuid=e.getUUID();r.name=e.personName();r.profession=e.profession();r.female=e.female();r.home=i;r.reqDay=-10;
			village.residents.add(r);e.adoptHome(village,i,occupants);data.changed();
			e.getPersistentData().remove(KEY);e.setTravelLook(0);
			return true;
		}
		// Вільного місця нема: людина лишається гостем і пізніше йде далі.
		return false;
	}
	private static void depart(SettlerEntity e,Settlement village,SettlementData data,CompoundTag j) {
		Settlement source=data.byId(j.getInt("From"));
		if(source==null)return;
		int[] route=Roads.roadBetween(data,village,source,e.blockPosition());
		if(route==null)return;
		j.putInt("From",village.id);j.putString("Source",village.name);j.putInt("To",source.id);
		j.putInt("Road",route[0]);j.putInt("Index",route[1]);j.putInt("Dir",route[2]);j.putInt("Phase",RETURN);
		HandCartEntity cart=cart((ServerLevel)e.level(),j);
		if(cart!=null)cart.load(goods(e.level().random,cart)); // поторгував
		selectHost(j,source,e.getUUID().hashCode());e.travelDestination(source);e.setTravelLook(j.getInt("Style"));
		e.replanTravel();
	}
	private static void removeUnseen(SettlerEntity e,ServerLevel level,CompoundTag j) {
		if(level.getNearestPlayer(e,48)!=null)return;
		horse(level,j).filter(h->h.getPassengers().stream().allMatch(p->p==e)&&level.getNearestPlayer(h,48)==null).ifPresent(h->{e.stopRiding();h.discard();});
		HandCartEntity cart=cart(level,j);
		if(cart!=null&&level.getNearestPlayer(cart,48)==null)cart.discard();
		e.discard();
	}
	static String greeting(SettlerEntity e) {
		CompoundTag j=e.getPersistentData().getCompound(KEY);Settlement village=e.settlement();
		String destination=village==null?"сусіднього села":village.name;
		String purpose=switch(j.getInt("Purpose")) {
			case KIN->"провідати рідню"+(j.contains("HostName")?" — "+j.getString("HostName"):"");
			case PILGRIM->village!=null&&village.culture==Culture.TATAR?"помолитися в мечеті":"помолитися в храмі";
			case MARKET->j.hasUUID("Cart")?(j.getInt("Phase")==RETURN?"поторгував"+(e.female()?"ла":"")+" — везу покупки":"продати крам із візка та й скупитися"):"скупитися на ринку";
			case POST->"везу пошту: листи, вісті, пакунки";
			default->"знайти вільне місце й оселитися";
		};
		if(j.getInt("Purpose")==POST)
			return j.getInt("Phase")==VISIT?"Пошту розвіз — тепер перепочину й назад, до "+j.getString("Source")+". Листи до сусідів беріть на поштовій станції при шляху."
					:"Пошта! Везу листи з "+j.getString("Source")+" до "+destination+". Звиняйте, поспішаю — коні на станції чекають.";
		return j.getInt("Phase")==VISIT?"Прийш"+(e.female()?"ла":"ов")+" із "+j.getString("Source")+" до "+destination+": "+purpose+". Добре тут перепочити."
				:"Доброго шляху! "+(j.getInt("Style")==3?"Їду":"Іду")+" з "+j.getString("Source")+" до "+destination+" — "+purpose+".";
	}
}
