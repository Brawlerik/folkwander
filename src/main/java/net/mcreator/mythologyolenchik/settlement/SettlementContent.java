package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.item.EntityDisplayItem;
import net.mcreator.mythologyolenchik.item.EntityDisplayItem.Figure;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/** Блоки й світогенерація селищ: солом'яна стріха, тин, дошка оголошень, тип структури і частини. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SettlementContent {
	public static Block millShutter, cityGate, thatch, thatchStairs, thatchSlab, wattle, wattleGate, noticeBoard, lockDoor, signpost, fairCanvas, fairAttraction;
	public static BlockEntityType<FairAttractionEntity> fairAttractionEntity;
	public static EntityType<FairHostEntity> fairHost;
	public static EntityType<FortuneTellerEntity> fortuneTeller;
	public static Item smithHammer,fairMedal,seerCharm,flail,duckEgg,gooseEgg;
	public static EntityType<WaterfowlEntity> duck, goose;
	public static Item lockDoorItem, key, signpostItem;
	public static BlockEntityType<SignpostBlockEntity> signpostEntity;
	public static BlockEntityType<LockDoors.LockEntity> lockDoorEntity;
	public static Item thatchItem, thatchStairsItem, thatchSlabItem, wattleItem, wattleGateItem, noticeBoardItem;
	public static BlockEntityType<NoticeBoardBlockEntity> noticeBoardEntity;
	public static StructureType<SettlementStructure> structureType;
	public static StructurePieceType plotPiece, roadPiece, wallPiece;
	public static EntityType<SettlerEntity> settler;
	public static EntityType<CartEntity> cart;
	public static EntityType<HandCartEntity> handCart;
	public static EntityType<OxEntity> ox;
	public static EntityType<FarmTeamEntity> farmTeam;
	public static EntityType<StorkEntity> stork;
	public static EntityType<TurEntity> tur;
	public static Item turEgg;
	public static Item storkEgg;
	public static EntityType<PostHorseEntity> postHorse;
	public static EntityType<TravelerHorseEntity> travelerHorse;
	public static Item oxEgg, settlerEgg, fairHostEgg, fortuneTellerEgg, postHorseEgg, travelerHorseEgg, millGuestEgg;
	public static EntityType<SeatEntity> seat;
	public static EntityType<MillEntity> mill;
	public static EntityType<MillGuestEntity> millGuest;
	public static EntityType<ShipEntity> ship;
	public static Item salt, taranya, aspenStake, pitchfork, holyWater, wreath, letter, oldPlan, cartItem, oxItem, innKey, handCartItem;
	/** Димарі на комини, погашений ліхтар, свячений мак (від перелесника), вогняний змій. */
	public static Block chimney, chimneyBrick, darkLantern;
	public static Item chimneyItem, chimneyBrickItem, blessedPoppy;
	public static EntityType<PerelesnykEntity> perelesnyk;
	public static EntityType<ViyActorEntity> viyActor;

	private SettlementContent() {
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation("mythology_olenchik", path);
	}

	private static BlockBehaviour.Properties straw() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.GRASS).ignitedByLava();
	}

	private static BlockBehaviour.Properties twigs() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().forceSolidOn();
	}

	public static ScarecrowBlock scarecrow;
	public static BlockEntityType<ScarecrowBlock.Figure> scarecrowFigure;

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> {
			h.register(id("garden_scarecrow"), scarecrow = new ScarecrowBlock());
			h.register(id("fair_canvas"),fairCanvas=new FairCanvasBlock());
			h.register(id("fair_attraction"),fairAttraction=new FairAttractionBlock());
			h.register(id("thatch"), thatch = new Block(straw()) {
				@Override
				public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 60;
				}

				@Override
				public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 30;
				}
			});
			h.register(id("thatch_stairs"), thatchStairs = new StairBlock(() -> thatch.defaultBlockState(), straw()) {
				@Override
				public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 60;
				}

				@Override
				public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 30;
				}
			});
			h.register(id("thatch_slab"), thatchSlab = new SlabBlock(straw()) {
				@Override
				public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 60;
				}

				@Override
				public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 30;
				}
			});
			h.register(id("wattle_fence"), wattle = new FenceBlock(twigs()) {
				@Override
				public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 20;
				}

				@Override
				public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 5;
				}
			});
			h.register(id("wattle_gate"), wattleGate = new FenceGateBlock(twigs(), WoodType.OAK) {
				@Override
				public int getFlammability(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 20;
				}

				@Override
				public int getFireSpreadSpeed(BlockState s, BlockGetter l, BlockPos p, Direction d) {
					return 5;
				}
			});
			h.register(id("notice_board"), noticeBoard = new NoticeBoardBlock());
			h.register(id("lock_door"), lockDoor = new LockDoors.LockDoorBlock());
			h.register(id("city_gate"), cityGate = new CityGateBlock());
			// віконниця корчми: рукою не відчиняється (лише сама корчма, коли гуляє нечисть)
			h.register(id("mill_shutter"), millShutter = new net.minecraft.world.level.block.TrapDoorBlock(
					BlockBehaviour.Properties.copy(net.minecraft.world.level.block.Blocks.SPRUCE_TRAPDOOR).strength(-1.0F, 3600000.0F).noLootTable(), LockDoors.LOCKED));
			h.register(id("dorohovkaz"), signpost = new SignpostBlock());
			h.register(id("dymar"), chimney = new ChimneyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS).noOcclusion()));
			h.register(id("dymar_tsegla"), chimneyBrick = new ChimneyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2.0F, 6.0F).sound(SoundType.STONE).noOcclusion()));
			h.register(id("lampa_zgasla"), darkLantern = new DarkLanternBlock());
		});
		event.register(Registries.ITEM, h -> {
			h.register(id("fair_canvas"),new BlockItem(fairCanvas,new Item.Properties()) {
				@Override public net.minecraft.network.chat.Component getName(net.minecraft.world.item.ItemStack stack) {
					var tag = stack.getTagElement("BlockStateTag");
					return tag == null ? super.getName(stack) : super.getName(stack).copy().append(" · ")
							.append(net.minecraft.network.chat.Component.translatable("color.minecraft." + tag.getString("color")));
				}
			});
			h.register(id("fair_attraction"),new BlockItem(fairAttraction,new Item.Properties()) {
				// кожен атракціон — окремим предметом (ТЗ IV.47)
				@Override public net.minecraft.network.chat.Component getName(net.minecraft.world.item.ItemStack st) {
					var t = st.getTagElement("BlockStateTag");
					String k = t == null ? "0" : t.getString("kind");
					return net.minecraft.network.chat.Component.literal(switch (k) {
						case "1" -> "Ярмарок: випробування силача";
						case "2" -> "Ярмарок: «Де горошина?»";
						case "3" -> "Ярмарок: колесо фортуни";
						default -> "Ярмарок: видіння у скляній кулі";
					});
				}
			});
			h.register(id("flail"), flail = new Item(new Item.Properties().stacksTo(1)));
			h.register(id("duck_spawn_egg"), duckEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> duck, 0x8B735C, 0x3F6355, new Item.Properties()));
			h.register(id("goose_spawn_egg"), gooseEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> goose, 0xE9E4D5, 0xAE6530, new Item.Properties()));
			h.register(id("smith_hammer"),smithHammer=new net.minecraft.world.item.PickaxeItem(Tiers.IRON,2,-3.1F,new Item.Properties()));
			h.register(id("fair_medal"),fairMedal=new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
			h.register(id("seer_charm"),seerCharm=new SeerCharmItem());
			h.register(id("thatch"), thatchItem = new BlockItem(thatch, new Item.Properties()));
			h.register(id("thatch_stairs"), thatchStairsItem = new BlockItem(thatchStairs, new Item.Properties()));
			h.register(id("thatch_slab"), thatchSlabItem = new BlockItem(thatchSlab, new Item.Properties()));
			h.register(id("wattle_fence"), wattleItem = new BlockItem(wattle, new Item.Properties()));
			h.register(id("wattle_gate"), wattleGateItem = new BlockItem(wattleGate, new Item.Properties()));
			h.register(id("notice_board"), noticeBoardItem = new BlockItem(noticeBoard, new Item.Properties()));
			h.register(id("lock_door"), lockDoorItem = new net.minecraft.world.item.DoubleHighBlockItem(lockDoor, new Item.Properties()));
			h.register(id("dorohovkaz"), signpostItem = new BlockItem(signpost, new Item.Properties()));
			h.register(id("dymar"), chimneyItem = new BlockItem(chimney, new Item.Properties()));
			h.register(id("dymar_tsegla"), chimneyBrickItem = new BlockItem(chimneyBrick, new Item.Properties()));
			h.register(id("svyachenyi_mak"), blessedPoppy = new Item(new Item.Properties().stacksTo(64)) {
				@Override
				public boolean isFoil(net.minecraft.world.item.ItemStack st) {
					return true;
				}

				@Override
				public InteractionResult useOn(UseOnContext ctx) {
					if (ctx.getLevel().isClientSide)
						return InteractionResult.SUCCESS;
					return ctx.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp && Perelesnyk.sprinkle(sp, ctx.getClickedPos(), ctx.getItemInHand())
							? InteractionResult.CONSUME
							: InteractionResult.PASS;
				}

				@Override
				public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
						net.minecraft.world.InteractionHand hand) {
					net.minecraft.world.item.ItemStack st = player.getItemInHand(hand);
					// у повітря — сипле під ноги, на найближчий оберіг
					if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp && Perelesnyk.sprinkle(sp, sp.blockPosition(), st))
						return net.minecraft.world.InteractionResultHolder.consume(st);
					return net.minecraft.world.InteractionResultHolder.pass(st);
				}
			});
		});
		event.register(Registries.ITEM, h -> {
			h.register(id("copper_coin"), Economy.copper = new Item(new Item.Properties()));
			h.register(id("silver_coin"), Economy.silver = new Item(new Item.Properties()));
			h.register(id("gold_coin"), Economy.gold = new Item(new Item.Properties()));
			h.register(id("coin_purse"), Economy.purse = new Economy.PurseItem());
			h.register(id("salt"), salt = new Item(new Item.Properties()));
			h.register(id("taranya"), taranya = new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationMod(0.6F).build())));
			h.register(id("aspen_stake"), aspenStake = new SwordItem(Tiers.WOOD, 4, -2.6F, new Item.Properties().durability(16)));
			h.register(id("svyachena_voda"), holyWater = new Item(new Item.Properties().stacksTo(16)));
			h.register(id("vyla"), pitchfork = new SwordItem(Tiers.IRON, 2, -2.9F, new Item.Properties().durability(180)));
			h.register(id("wreath"), wreath = new Item(new Item.Properties().stacksTo(1)));
			h.register(id("letter"), letter = new Item(new Item.Properties().stacksTo(1)));
			h.register(id("old_plan"), oldPlan = new Item(new Item.Properties().stacksTo(1)));
			h.register(id("inn_key"), innKey = new Inns.KeyItem());
			h.register(id("key"), key = new Inns.KeyItem());
			h.register(id("cart"), cartItem = new EntityDisplayItem(new Item.Properties().stacksTo(1), Figure.CART) {
				@Override
				public InteractionResult useOn(UseOnContext ctx) {
					Level l = ctx.getLevel();
					if (l.isClientSide)
						return InteractionResult.SUCCESS;
					BlockPos p = ctx.getClickedPos().relative(ctx.getClickedFace());
					CartEntity c = cart.create(l);
					if (c == null)
						return InteractionResult.FAIL;
					float yaw = ctx.getPlayer() == null ? 0 : ctx.getPlayer().getYRot();
					c.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
					c.yBodyRot = yaw;
					c.yHeadRot = yaw;
					if (!l.noCollision(c))
						return InteractionResult.FAIL;
					l.addFreshEntity(c);
					ctx.getItemInHand().shrink(1);
					return InteractionResult.CONSUME;
				}
			});
			h.register(id("handcart"), handCartItem = new EntityDisplayItem(new Item.Properties().stacksTo(1), Figure.HANDCART) {
				@Override
				public InteractionResult useOn(UseOnContext ctx) {
					Level l = ctx.getLevel();
					if (l.isClientSide)
						return InteractionResult.SUCCESS;
					BlockPos p = ctx.getClickedPos().relative(ctx.getClickedFace());
					HandCartEntity c = handCart.create(l);
					if (c == null)
						return InteractionResult.FAIL;
					float yaw = ctx.getPlayer() == null ? 0 : ctx.getPlayer().getYRot() + 180F;
					c.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
					c.yBodyRot = yaw;
					c.yHeadRot = yaw;
					if (!l.noCollision(c))
						return InteractionResult.FAIL;
					l.addFreshEntity(c);
					c.playSound(net.minecraft.sounds.SoundEvents.WOOD_PLACE, 1F, 0.9F);
					ctx.getItemInHand().shrink(1);
					return InteractionResult.CONSUME;
				}
			});
			h.register(id("ox"), oxItem = new EntityDisplayItem(new Item.Properties().stacksTo(1), Figure.OX) {
				@Override
				public InteractionResult useOn(UseOnContext ctx) {
					Level l = ctx.getLevel();
					if (l.isClientSide)
						return InteractionResult.SUCCESS;
					BlockPos p = ctx.getClickedPos().relative(ctx.getClickedFace());
					OxEntity o = ox.create(l);
					if (o == null)
						return InteractionResult.FAIL;
					float yaw = ctx.getPlayer() == null ? 0 : ctx.getPlayer().getYRot() + 180;
					o.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
					o.yBodyRot = yaw;
					o.yHeadRot = yaw;
					o.setPersistenceRequired();
					l.addFreshEntity(o);
					ctx.getItemInHand().shrink(1);
					return InteractionResult.CONSUME;
				}
			});
			h.register(id("stork_spawn_egg"), storkEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> stork, 0xF2F0EA, 0xD8502A, new Item.Properties()));
			h.register(id("tur_spawn_egg"), turEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> tur, 0x3A2A20, 0xC9A27A, new Item.Properties()));
			h.register(id("ox_spawn_egg"), oxEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> ox, 0xC4C2BA, 0x55504A, new Item.Properties()));
			h.register(id("settler_spawn_egg"), settlerEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> settler, 0xE8DCC0, 0xB0302A, new Item.Properties()));
			h.register(id("fair_host_spawn_egg"), fairHostEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> fairHost, 0xC9A86A, 0x6B2E7A, new Item.Properties()));
			h.register(id("fortune_teller_spawn_egg"), fortuneTellerEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> fortuneTeller, 0x3A2A4A, 0xD8B040, new Item.Properties()));
			h.register(id("post_horse_spawn_egg"), postHorseEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> postHorse, 0x6A4A2E, 0x2E6AA8, new Item.Properties()));
			h.register(id("traveler_horse_spawn_egg"), travelerHorseEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> travelerHorse, 0x8A6A44, 0xD9C9A0, new Item.Properties()));
			h.register(id("mill_guest_spawn_egg"), millGuestEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> millGuest, 0x2A2A2A, 0x7AA03A, new Item.Properties()));
		});
		event.register(Registries.ENTITY_TYPE, h -> {
			h.register(id("fortune_teller"),fortuneTeller=EntityType.Builder.<FortuneTellerEntity>of(FortuneTellerEntity::new,MobCategory.CREATURE).sized(.6F,1.85F).clientTrackingRange(10).build("fortune_teller"));
			h.register(id("fair_host"),fairHost=EntityType.Builder.<FairHostEntity>of(FairHostEntity::new,MobCategory.CREATURE).sized(.65F,1.9F).clientTrackingRange(10).build("fair_host"));
			h.register(id("settler"), settler = EntityType.Builder.<SettlerEntity>of(SettlerEntity::new, MobCategory.MISC).sized(0.6F, 1.95F).clientTrackingRange(10).build("settler"));
			h.register(id("chumak_cart"), cart = EntityType.Builder.<CartEntity>of(CartEntity::new, MobCategory.MISC).sized(1.9F, 1.6F).clientTrackingRange(10).build("chumak_cart"));
			h.register(id("handcart"), handCart = EntityType.Builder.<HandCartEntity>of(HandCartEntity::new, MobCategory.MISC).sized(1.1F * HandCartEntity.SCALE, 0.9F * HandCartEntity.SCALE).clientTrackingRange(10).updateInterval(2).build("handcart"));
			h.register(id("duck"), duck = EntityType.Builder.of(WaterfowlEntity::new, MobCategory.CREATURE).sized(.55F, .58F).clientTrackingRange(8).build("duck"));
			h.register(id("goose"), goose = EntityType.Builder.of(WaterfowlEntity::new, MobCategory.CREATURE).sized(.7F, .89F).clientTrackingRange(8).build("goose"));
			h.register(id("stork"), stork = EntityType.Builder.<StorkEntity>of(StorkEntity::new, MobCategory.CREATURE).sized(0.7F, 1.45F).clientTrackingRange(12).updateInterval(2).build("stork"));
			h.register(id("tur"), tur = EntityType.Builder.<TurEntity>of(TurEntity::new, MobCategory.CREATURE).sized(1.7F, 2.1F).clientTrackingRange(10).build("tur"));
			h.register(id("ox"), ox = EntityType.Builder.<OxEntity>of(OxEntity::new, MobCategory.CREATURE).sized(1.5F, 1.9F).clientTrackingRange(10).build("ox"));
			h.register(id("farm_team"), farmTeam = EntityType.Builder.<FarmTeamEntity>of(FarmTeamEntity::new, MobCategory.MISC).sized(1.9F, 1.7F).clientTrackingRange(10).build("farm_team"));
			h.register(id("post_horse"), postHorse = EntityType.Builder.<PostHorseEntity>of(PostHorseEntity::new, MobCategory.CREATURE).sized(1.3964844F, 1.6F).clientTrackingRange(10)
					.build("post_horse"));
			h.register(id("traveler_horse"), travelerHorse = EntityType.Builder.<TravelerHorseEntity>of(TravelerHorseEntity::new,MobCategory.CREATURE).sized(1.3964844F,1.6F).clientTrackingRange(10).build("traveler_horse"));
			h.register(id("seat"), seat = EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.2F, 0.2F).clientTrackingRange(10).noSummon().build("seat"));
			h.register(id("mill"), mill = EntityType.Builder.<MillEntity>of(MillEntity::new, MobCategory.MISC).sized(1F, 1F).clientTrackingRange(16).noSummon().build("mill"));
			h.register(id("ship"), ship = EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC).sized(1F, 1F).clientTrackingRange(12).updateInterval(2).noSave()
					.noSummon().build("ship"));
			h.register(id("viy_actor"), viyActor = EntityType.Builder.<ViyActorEntity>of(ViyActorEntity::new, MobCategory.MISC)
					.sized(2.1F, 1.9F).clientTrackingRange(10).updateInterval(1).noSummon().noSave().build("viy_actor"));
			h.register(id("perelesnyk"), perelesnyk = EntityType.Builder.<PerelesnykEntity>of(PerelesnykEntity::new, MobCategory.MISC).sized(0.8F, 0.8F).clientTrackingRange(12)
					.updateInterval(1).fireImmune().noSave().build("perelesnyk"));
			h.register(id("mill_guest"), millGuest = EntityType.Builder.<MillGuestEntity>of(MillGuestEntity::new, MobCategory.MISC).sized(0.6F, 1.6F).clientTrackingRange(10)
					.updateInterval(2).build("mill_guest"));
		});
		event.register(Registries.BLOCK_ENTITY_TYPE,
				h -> {
					h.register(id("garden_scarecrow"), scarecrowFigure = BlockEntityType.Builder.of(ScarecrowBlock.Figure::new, scarecrow).build(null));
					h.register(id("fair_attraction"),fairAttractionEntity=BlockEntityType.Builder.of(FairAttractionEntity::new,fairAttraction).build(null));
				h.register(id("notice_board"), noticeBoardEntity = BlockEntityType.Builder.of(NoticeBoardBlockEntity::new, noticeBoard).build(null));
					h.register(id("lock_door"), lockDoorEntity = BlockEntityType.Builder.of(LockDoors.LockEntity::new, lockDoor).build(null));
					h.register(id("dorohovkaz"), signpostEntity = BlockEntityType.Builder.of(SignpostBlockEntity::new, signpost).build(null));
				});
		event.register(Registries.STRUCTURE_TYPE, h -> h.register(id("settlement"), structureType = () -> SettlementStructure.CODEC));
		event.register(Registries.STRUCTURE_PIECE, h -> {
			h.register(id("settlement_plot"), plotPiece = (StructurePieceType.ContextlessType) SettlementPieces.Plot::new);
			h.register(id("settlement_road"), roadPiece = (StructurePieceType.ContextlessType) SettlementPieces.Road::new);
			h.register(id("settlement_wall"), wallPiece = (StructurePieceType.ContextlessType) SettlementPieces.Wall::new);
		});
	}

	@SubscribeEvent
	public static void attributes(EntityAttributeCreationEvent event) {
		event.put(duck, WaterfowlEntity.attributes().build());
		event.put(goose, WaterfowlEntity.attributes().build());
		event.put(settler, SettlerEntity.createAttributes().build());
		event.put(fairHost,SettlerEntity.createAttributes().build());
		event.put(fortuneTeller,SettlerEntity.createAttributes().build());
		event.put(cart, CartEntity.createAttributes().build());
		event.put(handCart, HandCartEntity.createAttributes().build());
		event.put(ox, OxEntity.createAttributes().build());
		event.put(farmTeam, FarmTeamEntity.createAttributes().build());
		event.put(stork, StorkEntity.createAttributes().build());
		event.put(tur, TurEntity.createAttributes().build());
		event.put(travelerHorse,net.minecraft.world.entity.animal.horse.AbstractHorse.createBaseHorseAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,0.24).add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,24).build());
		event.put(millGuest, MillGuestEntity.createAttributes().build());
		event.put(perelesnyk, PerelesnykEntity.createAttributes().build());
		event.put(postHorse, net.minecraft.world.entity.animal.horse.AbstractHorse.createBaseHorseAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.3)
				.add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 30).build());
	}

	@SubscribeEvent
	public static void spawnPlacements(net.minecraftforge.event.entity.SpawnPlacementRegisterEvent event) {
		event.register(stork, net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				StorkEntity::canSpawn, net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
		event.register(tur, net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				TurEntity::canSpawn, net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
		event.register(duck, net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				WaterfowlEntity::canSpawn, net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
		event.register(goose, net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				WaterfowlEntity::canSpawn, net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
	}

	@SubscribeEvent
	public static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
			event.accept(chimneyItem);
			event.accept(chimneyBrickItem);
			event.accept(thatchItem);
			event.accept(thatchStairsItem);
			event.accept(thatchSlabItem);
			for (var dye : net.minecraft.world.item.DyeColor.values())
				event.accept(FairCanvasBlock.stack(dye));
			for (int k = 0; k < 4; k++) {
				var st = new net.minecraft.world.item.ItemStack(fairAttraction);
				st.getOrCreateTagElement("BlockStateTag").putString("kind", Integer.toString(k));
				event.accept(st);
			}
		}
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
			event.accept(wattleItem);
			event.accept(wattleGateItem);
			event.accept(noticeBoardItem);
			event.accept(lockDoorItem);
			event.accept(signpostItem);
		}
		if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
			event.accept(duckEgg);
			event.accept(gooseEgg);
			event.accept(oxEgg);
			event.accept(storkEgg);
			event.accept(turEgg);
			event.accept(settlerEgg);
			event.accept(fairHostEgg);
			event.accept(fortuneTellerEgg);
			event.accept(postHorseEgg);
			event.accept(travelerHorseEgg);
			event.accept(millGuestEgg);
			event.accept(net.mcreator.mythologyolenchik.hut.HutContent.witchEgg);
			event.accept(net.mcreator.mythologyolenchik.hut.HutContent.snakeEgg);
		}
		if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
			event.accept(cartItem);
			event.accept(handCartItem);
			event.accept(oxItem);
			event.accept(oxEgg);
			event.accept(oldPlan);
			event.accept(smithHammer);
			event.accept(flail);
			event.accept(seerCharm);
			event.accept(Economy.copper);
			event.accept(Economy.silver);
			event.accept(Economy.gold);
			event.accept(Economy.purse);
			event.accept(letter);
			event.accept(key);
		}
		if (event.getTabKey() == CreativeModeTabs.COMBAT) {
			event.accept(aspenStake);
			event.accept(pitchfork);
			event.accept(holyWater);
		}
		if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS)
			event.accept(taranya);
		if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
			event.accept(salt);
			event.accept(wreath);
			event.accept(blessedPoppy);
		}
	}
}
