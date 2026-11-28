package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.RegisterCommandsEvent;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;

import com.mojang.brigadier.CommandDispatcher;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/** Команди для перевірки (потрібні чити): /olenchik mlyn — квест млина тут; /olenchik shliakhy — стан шляхів і корчем. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class DebugCommands {
	private DebugCommands() {
	}

	@SubscribeEvent
	public static void register(RegisterCommandsEvent event) {
		CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
		// /olenchik taiemnytsia — яка таємниця в цьому селищі й де; /olenchik taiemnytsia BLACK_CAT — загадати іншу з початку
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("taiemnytsia").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			Settlement s = nearest(sp);
			sp.displayClientMessage(Component.literal(s == null ? "§7Поруч нема селища." : Mystery.debugInfo(s)), false);
			return 1;
		}).then(Commands.argument("m", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> {
			for (Mystery m : Mystery.values())
				if (m != Mystery.NONE && !Mystery.retired(m))
					b.suggest(m.name());
			return b.buildFuture();
		}).executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			Settlement s = nearest(sp);
			Mystery m = Mystery.byName(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "m").toUpperCase(java.util.Locale.ROOT));
			if (s == null || m == Mystery.NONE || Mystery.retired(m)) {
				sp.displayClientMessage(Component.literal("§7Нема селища поруч або такої таємниці."), false);
				return 0;
			}
			sp.displayClientMessage(Component.literal(Mystery.debugSet(sp, s, m, SettlementData.get(sp.serverLevel()))), false);
			return 1;
		}))));
		d.register(Commands.literal("olenchik").requires(source -> source.hasPermission(2))
				.then(Commands.literal("viy").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					Settlement village = nearest(player);
					String result = village == null || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD
							? "Підійди до наддніпрянського села в Звичайному світі."
							: ViyStory.prepareDebug(player, village, SettlementData.get(player.serverLevel()));
					player.sendSystemMessage(Component.literal(result));
					return 1;
				})));
		// /olenchik podiia pyanychka|vidma|vidmy|chort|opudalo — подія в найближчому селі зараз
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("podiia")
				.then(Commands.argument("p", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> {
					for (String v : new String[] {"pyanychka", "vidma", "vidmy", "chort", "opudalo", "plitka", "pozhezha", "kradizhka", "vystava", "tryvoha", "gist"})
						b.suggest(v);
					return b.buildFuture();
				}).executes(c -> {
					ServerPlayer sp = c.getSource().getPlayerOrException();
					String what = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "p");
					String res = CityEvents.force(sp, nearest(sp), what);
					sp.displayClientMessage(Component.literal(res != null ? res : VillageEvents.force(sp, nearest(sp), what)), false);
					return 1;
				}))));
		// /misto — де найближче місто (без чітів: місто й так видно з шляхів)
		d.register(Commands.literal("misto").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			BlockPos p = Roads.findCity(sp.serverLevel(), sp.blockPosition());
			if (p == null) {
				sp.displayClientMessage(Component.literal("§7Поблизу міст нема (шукав на кілька тисяч блоків)."), false);
				return 0;
			}
			int dist = (int) Math.sqrt(p.distSqr(sp.blockPosition()));
			String tp = "/tp @s " + p.getX() + " " + (p.getY() + 2) + " " + p.getZ();
			sp.displayClientMessage(Component.literal("§eНайближче місто: " + p.getX() + " " + p.getY() + " " + p.getZ() + " §7(" + dist + " блоків). ")
					.append(Component.literal("§a[перенестись]").withStyle(st -> st.withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, tp)))), false);
			return 1;
		}));
		// /olenchik misto doma — перебудувати міщанські доми й крамниці найближчого міста за теперішнім кодом (у радіусі 128 блоків від гравця)
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("misto").then(Commands.literal("doma").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			Settlement s = nearest(sp);
			if (s == null || !CityLife.city(s)) {
				sp.displayClientMessage(Component.literal("§7Нема міста поруч."), false);
				return 0;
			}
			net.minecraft.server.level.ServerLevel l = sp.serverLevel();
			net.minecraft.world.level.levelgen.structure.BoundingBox all = new net.minecraft.world.level.levelgen.structure.BoundingBox(-30000000, -64, -30000000, 30000000, 320, 30000000);
			int n = 0;
			for (SettlementData.Building b : s.buildings) {
				if (!CityHouses.row(b.type()) || b.origin().distSqr(sp.blockPosition()) > 128 * 128 || !l.isLoaded(b.origin()))
					continue;
				// старі рамки й стійки з товаром прибрати — будова поставить нові
				for (net.minecraft.world.entity.Entity e : l.getEntities((net.minecraft.world.entity.Entity) null, net.minecraft.world.phys.AABB.of(b.box()).inflate(1),
						e -> e instanceof net.minecraft.world.entity.decoration.ItemFrame || e instanceof net.minecraft.world.entity.decoration.ArmorStand))
					e.discard();
				Builder bl = new Builder(l, all, b.origin(), b.facing());
				Buildings.plot(bl, s.culture, b.type(), b.w(), b.d(), b.h(), b.pw(), b.pd(), b.garden(), false, net.minecraft.util.RandomSource.create(b.seed()));
				bl.finish();
				n++;
			}
			// вулиці — бруківкою (лише там, де ще стежка, гравій чи трава)
			int[] st = s.extra.getIntArray("Streets");
			int paved = 0;
			BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
			for (int i = 0; i + 3 < st.length; i += 4) {
				int x0 = st[i], z0 = st[i + 1], x1 = st[i + 2], z1 = st[i + 3];
				boolean alongX = x1 - x0 >= z1 - z0;
				for (int x = x0; x <= x1; x++)
					for (int z = z0; z <= z1; z++) {
						q.set(x, 0, z);
						if (!l.isLoaded(q) || q.distSqr(new BlockPos(sp.getBlockX(), 0, sp.getBlockZ())) > 128 * 128)
							continue;
						q.setY(l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1);
						net.minecraft.world.level.block.state.BlockState cur = l.getBlockState(q);
						if (!(cur.is(net.minecraft.world.level.block.Blocks.DIRT_PATH) || cur.is(net.minecraft.world.level.block.Blocks.GRAVEL) || cur.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
								|| cur.is(net.minecraft.world.level.block.Blocks.COARSE_DIRT) || cur.is(net.minecraft.world.level.block.Blocks.DIRT) || cur.is(net.minecraft.world.level.block.Blocks.SAND)))
							continue;
						int lat = alongX ? z : x, l0 = alongX ? z0 : x0, l1 = alongX ? z1 : x1;
						l.setBlock(q, Buildings.street(s.culture, x, z, lat == l0 || lat == l1, l1 - l0 >= 4 && lat == (l0 + l1) / 2), 2);
						paved++;
					}
			}
			sp.displayClientMessage(Component.literal("§aПеребудовано домів: " + n + ", вимощено бруківкою блоків: " + paved + " (місто " + s.name + ")."), false);
			return 1;
		}))));
		// /olenchik tur stado|byk|bij|vovk|info — тури
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("tur")
				.then(Commands.argument("p", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> {
					for (String v : new String[] {"stado", "byk", "bij", "vovk", "info"})
						b.suggest(v);
					return b.buildFuture();
				}).executes(c -> {
					ServerPlayer sp = c.getSource().getPlayerOrException();
					sp.displayClientMessage(Component.literal(TurEntity.debug(sp.serverLevel(), sp, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "p"))), false);
					return 1;
				}))));
		// /olenchik pole zaraz|info|oraty|siyaty|zhnyva|viz|vtecha|skasuvaty — поля й воли найближчого села
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("pole")
				.then(Commands.argument("p", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> {
					for (String v : new String[] {"zaraz", "info", "oraty", "siyaty", "zhnyva", "viz", "vtecha", "skasuvaty"})
						b.suggest(v);
					return b.buildFuture();
				}).executes(c -> {
					ServerPlayer sp = c.getSource().getPlayerOrException();
					sp.displayClientMessage(Component.literal(Farms.debug(sp.serverLevel(), sp, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "p"))), false);
					return 1;
				}))));
		// /olenchik myshi zaraz|info|zaklasty — миші в найближчому селі
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("myshi")
				.then(Commands.argument("p", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> {
					for (String v : new String[] {"zaraz", "info", "zaklasty"})
						b.suggest(v);
					return b.buildFuture();
				}).executes(c -> {
					ServerPlayer sp = c.getSource().getPlayerOrException();
					sp.displayClientMessage(Component.literal(VillageMice.debug(sp.serverLevel(), sp, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "p"))), false);
					return 1;
				}))));
		// /olenchik leleky para|zgraia|povernennia|info — лелеки
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("leleky")
				.then(Commands.argument("p", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> {
					for (String v : new String[] {"para", "zgraia", "povernennia", "info"})
						b.suggest(v);
					return b.buildFuture();
				}).executes(c -> {
					ServerPlayer sp = c.getSource().getPlayerOrException();
					sp.displayClientMessage(Component.literal(Storks.debug(sp.serverLevel(), sp, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "p"))), false);
					return 1;
				}))));
		// /olenchik znakharka vidma|zvychaina|serednia|sud|bij|info — квест знахарки в найближчому селі
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("znakharka")
				.then(Commands.argument("p", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> {
					for (String v : new String[] {"vidma", "zvychaina", "serednia", "sud", "bij", "info"})
						b.suggest(v);
					return b.buildFuture();
				}).executes(c -> {
					ServerPlayer sp = c.getSource().getPlayerOrException();
					sp.displayClientMessage(Component.literal(WitchHunt.debug(sp, nearest(sp), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "p"))), false);
					return 1;
				}))));
		d.register(Commands.literal("olenchik").requires(s -> s.hasPermission(2)).then(Commands.literal("viz").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			var carts = sp.level().getEntitiesOfClass(CartEntity.class, sp.getBoundingBox().inflate(8));
			if (carts.isEmpty())
				sp.displayClientMessage(Component.literal("§7Нема воза поруч (8 блоків)."), false);
			else {
				carts.get(0).breakNow();
				sp.displayClientMessage(Component.literal("§eВіз зламано. Підкоти до кузні й поговори з ковалем."), false);
			}
			return 1;
		})).then(Commands.literal("poshta").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(PostStations.debug(sp)), false);
			return 1;
		})).then(Commands.literal("tabir").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Kibitky.debug(sp)), false);
			return 1;
		}).then(Commands.literal("tut").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Kibitky.spawnNear(sp)), false);
			return 1;
		})).then(Commands.literal("stan").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Kibitky.force(sp, true)), false);
			return 1;
		})).then(Commands.literal("rushai").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Kibitky.force(sp, false)), false);
			return 1;
		}))).then(Commands.literal("more").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Ships.debug(sp)), false);
			return 1;
		}).then(Commands.literal("port").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Ports.forceNear(sp)), false);
			return 1;
		})).then(Commands.literal("korabel").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Ships.bringTrader(sp)), false);
			return 1;
		})).then(Commands.literal("piraty").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Ships.bringPirates(sp)), false);
			return 1;
		})).then(Commands.literal("mandrivnyk").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Ships.bringWanderer(sp)), false);
			return 1;
		}))).then(Commands.literal("rozbiynyky").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Bandits.debug(sp, false)), false);
			return 1;
		}).then(Commands.literal("zaraz").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Bandits.debug(sp, true)), false);
			return 1;
		}))).then(Commands.literal("pryvyd").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Ghosts.debug(sp, false)), false);
			return 1;
		}).then(Commands.literal("zaraz").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Ghosts.debug(sp, true)), false);
			return 1;
		}))).then(Commands.literal("yarmarok").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Fairs.debug(sp)), false);
			return 1;
		}).then(Commands.literal("zaraz").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Fairs.today(sp)), false);
			return 1;
		})).then(Commands.literal("tut").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Fairs.here(sp)), false);
			return 1;
		})).then(Commands.literal("hotovyi").executes(c->{ServerPlayer sp=c.getSource().getPlayerOrException();sp.displayClientMessage(Component.literal(Fairs.ready(sp)),false);return 1;}))).then(Commands.literal("mlyn").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Mill.debugStart(sp)), false);
			return 1;
		})).then(Commands.literal("shliakhy").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Roads.debugStatus(SettlementData.get(sp.serverLevel()))), false);
			Settlement inn = null;
			for (Settlement o : SettlementData.get(sp.serverLevel()).inns())
				if (inn == null || o.center.distSqr(sp.blockPosition()) < inn.center.distSqr(sp.blockPosition()))
					inn = o;
			if (inn != null) {
				BlockPos p = inn.center;
				sp.displayClientMessage(Component.literal("§eНайближча корчма: " + inn.name + " — " + p.getX() + " " + p.getY() + " " + p.getZ()), false);
			} else
				sp.displayClientMessage(Component.literal("§7Корчем ще нема: стають при довгих шляхах, коли туди дійдеш до середини шляху."), false);
			return 1;
		}).then(Commands.literal("serpantyn").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Roads.debugSerpentine(SettlementData.get(sp.serverLevel()), sp.blockPosition())), false);
			return 1;
		})).then(Commands.literal("karta").executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Roads.debugMap(sp.serverLevel(), sp.blockPosition(), 160)), false);
			return 1;
		}).then(Commands.argument("r", com.mojang.brigadier.arguments.IntegerArgumentType.integer(32, 512)).executes(c -> {
			ServerPlayer sp = c.getSource().getPlayerOrException();
			sp.displayClientMessage(Component.literal(Roads.debugMap(sp.serverLevel(), sp.blockPosition(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "r"))), false);
			return 1;
		})))).then(Commands.literal("podorozhni").executes(c -> {
			ServerPlayer sp=c.getSource().getPlayerOrException();
			int routes=Roads.connections(SettlementData.get(sp.serverLevel())).size();
			int people=sp.serverLevel().getEntitiesOfClass(SettlerEntity.class,sp.getBoundingBox().inflate(160),Travelers::isTraveler).size();
			sp.displayClientMessage(Component.literal("§6Подорожні: "+people+" поруч; готових шляхів між відомими селами: "+routes+". §7Перевірка: /olenchik podorozhni pishky | mishok | riukzak | verkhy"),false);
			return 1;
		}).then(Commands.literal("pishky").executes(c->traveler(c.getSource().getPlayerOrException(),1)))
		.then(Commands.literal("torba").executes(c->traveler(c.getSource().getPlayerOrException(),2)))
		.then(Commands.literal("riukzak").executes(c->traveler(c.getSource().getPlayerOrException(),2)))
		.then(Commands.literal("mishok").executes(c->traveler(c.getSource().getPlayerOrException(),4)))
		.then(Commands.literal("verkhy").executes(c->traveler(c.getSource().getPlayerOrException(),3)))
		.then(Commands.literal("poshtar").executes(c->traveler(c.getSource().getPlayerOrException(),5)))));
	}
	private static int traveler(ServerPlayer player,int style) {
		SettlerEntity e=Travelers.spawn(player.serverLevel(),player,style);
		if(e==null) {
			player.displayClientMessage(Component.literal("§7Стань на готовому шляху між двома відомими селами. За 48+ блоків має бути завантажена вільна ділянка; поруч може бути не більше чотирьох подорожніх."),false);
			return 0;
		}
		player.displayClientMessage(Component.literal("§aПодорожній іде шляхом: "+e.personName()+" — "+e.getBlockX()+" "+e.getBlockY()+" "+e.getBlockZ()),false);
		return 1;
	}

	private static Settlement nearest(ServerPlayer sp) {
		Settlement best = null;
		for (Settlement o : SettlementData.get(sp.serverLevel()).all())
			if (o.center.distSqr(sp.blockPosition()) < 160 * 160 && (best == null || o.center.distSqr(sp.blockPosition()) < best.center.distSqr(sp.blockPosition())))
				best = o;
		return best;
	}
}
