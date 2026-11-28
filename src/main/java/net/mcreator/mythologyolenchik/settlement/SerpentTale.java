package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestEdits;
import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Z. «Зміїв оброк». Не починається з бою: віддалене село, стовп із дощечками імен, новий жереб упав на вдову Марту. Розслідування
 * (родина, свідки, коваль, дошки жеребу проти записів у книзі, другий кошик у скрині старости) → публічне викриття підтасовки →
 * розвідка лігва (попіл, волочені сліди, обпалені дерева, кістки; побачити, як змій відлітає) → вибір підготовки: Кирило Кожум'яка
 * (спершу хоче знати, чи селяни самі готові) або самостійна пастка з сільськими майстрами → два якорі з гаками й упорами разом
 * із мешканцями → день оброку: потай звільнити Марту, подати сигнал, заманити змія → бій у три фази (сховатися від вогню й відвернути
 * дзвонами; ремені до якорів, поки Кирило тримає тулуб, — або сітка в самостійному шляху; перекрити проходи від вогню, уникати обвалів,
 * вирішальні удари — за гравцем) → доля змія: смерть або покута плугом (борозна-межа) → сільський епілог. Тіло змія — тимчасове.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class SerpentTale {
	static final WaysideSites.Site LAIR = WaysideSites.Site.SERPENT_LAIR;

	private SerpentTale() {
	}

	static void wire() {
		Story.BUILDERS.put(LAIR.id, SerpentTale::lair);
		Story.TALKERS.put("serpent", SerpentTale::talk);
		Story.SOLVED.put(LAIR.id, (l, s, p) -> {
			Story.step(p, Quest.SERPENT, 5, BlockPos.of(s.getLong("Pole")));
			Story.note(p, "Якорі стоять, гаки вбиті, упори підперті. Завтра — день оброку. Марту приведуть до стовпа біля ущелини. Будь там раніше за змія.");
		});
		Story.WATCHERS.add(SerpentTale::watch);
		Story.SERVICES.add(new Story.Service() {
			@Override
			public void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, ListTag opts) {
				if (e.child() || Quests.isStarted(sp, Quest.SERPENT) || s == null)
					return;
				Services.opt(opts, "Чи не чули про далеке село, де віддають людей змієві?", 334);
			}

			@Override
			public boolean action(ServerPlayer sp, SettlerEntity e, int a) {
				if (a != 334)
					return false;
				ServerLevel level = sp.serverLevel();
				SettlementData.Settlement far = village(level);
				if (far == null) {
					SettlementData.Settlement here = StoryTales.villageAt(sp, 30);
					double best = 1e18;
					for (SettlementData.Settlement v : SettlementData.get(level).all()) {
						if (v.city() || here != null && v.id == here.id)
							continue;
						double d = v.center.distSqr(sp.blockPosition());
						if (d > 250 * 250 && d < best) {
							best = d;
							far = v;
						}
					}
					if (far == null) {
						Dialogue.open(sp, e, "Кажуть, є десь таке... Та далеко, далі, ніж ми ходимо. Розпитай згодом, як світ більше пізнаєш.");
						return true;
					}
					SettlementData data = SettlementData.get(level);
					data.global.putInt("SerpentVillage", far.id);
					data.changed();
				}
				Story.step(sp, Quest.SERPENT, 0, far.square());
				Dialogue.open(sp, e, "Чули... Село " + far.name + ", " + Math.round(Story.hdist(sp, far.center)) + " кроків звідси. Там напрочуд тихо: щороку тягнуть жереб і віддають когось змієві, "
						+ "бо інакше спалить хати. Кажуть, цього разу жереб упав на вдову. Тільки не лізь одразу з мечем — там не все так просто.");
				return true;
			}
		});
	}

	static CompoundTag data(ServerPlayer p) {
		return Story.data(p, "MOSerpent");
	}

	static SettlementData.Settlement village(ServerLevel level) {
		CompoundTag g = SettlementData.get(level.getServer().overworld()).global;
		return g.contains("SerpentVillage") ? StoryTales.byId(level, g.getInt("SerpentVillage")) : null;
	}

	static int st(ServerPlayer p) {
		return Quests.isActive(p, Quest.SERPENT) ? Quests.step(p, Quest.SERPENT) : Quests.isDone(p, Quest.SERPENT) ? 99 : -1;
	}

	static BlockPos ground(ServerLevel level, BlockPos q) {
		return new BlockPos(q.getX(), Builder.realGround(level, q.getX(), q.getZ()) + 1, q.getZ());
	}

	// ================================================================ село: стовп жеребу, книга, скриня, люди

	private static void setupVillage(ServerPlayer p, ServerLevel level, SettlementData.Settlement v) {
		SettlementData data = SettlementData.get(level);
		if (data.global.getBoolean("SerpentSetup"))
			return;
		data.global.putBoolean("SerpentSetup", true);
		BlockPos sq = ground(level, v.square().offset(2, 0, 2));
		for (int y = 0; y < 4; y++)
			level.setBlock(sq.above(y), y == 3 ? SPRUCE_FENCE.defaultBlockState() : STRIPPED_SPRUCE_LOG.defaultBlockState(), 3);
		for (Direction d : Direction.Plane.HORIZONTAL)
			level.setBlock(sq.above(1).relative(d), SPRUCE_TRAPDOOR.defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, d)
					.setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true), 3);
		data.global.putLong("SerpentPole", sq.asLong());
		BlockPos book = ground(level, sq.offset(-3, 0, 0));
		level.setBlock(book, LECTERN.defaultBlockState(), 3);
		data.global.putLong("SerpentBook", book.asLong());
		BlockPos elderHome = ground(level, v.square().offset(-6, 0, 5));
		BlockPos chest = ground(level, elderHome.offset(1, 0, 1));
		level.setBlock(chest, BARREL.defaultBlockState(), 3);
		data.global.putLong("SerpentChest", chest.asLong());
		Story.actor(level, "serpent_elder", "Староста Гордій", Profession.JUDGE, false, true, elderHome);
		Story.actor(level, "serpent_marta", "Вдова Марта", Profession.WEAVER, true, false, ground(level, v.square().offset(5, 0, -4)));
		Story.actor(level, "serpent_mother", "Стара Ганна, Мартина мати", Profession.WEAVER, true, true, ground(level, v.square().offset(6, 0, -5)));
		Story.actor(level, "serpent_smith", "Коваль Остап", Profession.SMITH, false, false, ground(level, v.square().offset(-4, 0, -6)));
		Story.actor(level, "serpent_witness", "Дід Панас", Profession.BEEKEEPER, false, true, ground(level, v.square().offset(4, 0, 6)));
		Story.actor(level, "serpent_witness2", "Бабця Явдоха", Profession.GREENGROCER, true, true, ground(level, v.square().offset(-2, 0, 7)));
		data.changed();
		Story.note(p, "У селі " + v.name + " тихо, як на похороні. На майдані — стовп із дощечками імен. Люди не дивляться в очі.");
	}

	static void clue(ServerPlayer p, int bit, String what) {
		if (st(p) != 0)
			return;
		CompoundTag d = data(p);
		if ((d.getInt("Clues") & bit) != 0)
			return;
		d.putInt("Clues", d.getInt("Clues") | bit);
		int c = Integer.bitCount(d.getInt("Clues") & 31);
		Story.note(p, "Записник: " + what + " (" + c + "/5" + ((d.getInt("Clues") & 32) != 0 ? ", є доказ" : "") + ").");
		if (c >= 3 && (d.getInt("Clues") & 32) == 0 && bit != 32)
			Story.note(p, "Імена на дощечках — самі бідні родини, а в книзі старостина рідня «вибула». Десь має бути другий кошик жеребів. Скриня старости?");
		if (c >= 3 && (d.getInt("Clues") & 32) != 0)
			Story.note(p, "Доказ підтасовки в руках. Покажи його громаді — при старості.");
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void use(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag g = SettlementData.get(level).global;
		BlockPos at = event.getPos();
		int st = st(p);
		if (g.contains("SerpentPole") && at.distSqr(BlockPos.of(g.getLong("SerpentPole"))) <= 4 && st >= 0) {
			event.setCanceled(true);
			if (g.getBoolean("SerpentPoleGone"))
				return;
			Story.hint(p, "Дощечки: Кравчук, вдова Марта, сироти Бондаренки, Мельникова наймичка... Самі бідняки. Ні одного з багатих дворів.");
			clue(p, 8, "дощечки жеребу — лише бідні родини");
			return;
		}
		if (g.contains("SerpentBook") && at.equals(BlockPos.of(g.getLong("SerpentBook"))) && st == 0) {
			event.setCanceled(true);
			Story.hint(p, "Книга громади: «Гордієві: син, зять, племінниця — вибули з жеребу за хворобою». Того ж року, і того ж, і того...");
			clue(p, 16, "книга: старостина рідня щороку «вибуває за хворобою»");
			return;
		}
		if (g.contains("SerpentChest") && at.equals(BlockPos.of(g.getLong("SerpentChest"))) && st == 0) {
			event.setCanceled(true);
			if (Integer.bitCount(data(p).getInt("Clues") & 31) < 3) {
				Story.hint(p, "Скриня старости. Без підстав у чужу скриню не лізуть — збери спершу, що кажуть люди й книга.");
				return;
			}
			if (!Story.has(p, "rigged_lots"))
				Story.give(p, Story.token("rigged_lots", Items.BOOK, "Другий кошик жеребів", "Дощечки з іменами старостиної рідні — ніколи не кидані в жереб"));
			clue(p, 32, "у скрині старости — другий кошик із дощечками його рідні");
			return;
		}
		CompoundTag s = Story.anchored(level, LAIR) ? Story.state(level, LAIR) : null;
		if (s == null)
			return;
		// розвідка лігва: попіл, сліди, обпалені дерева, кістки
		if (st == 2) {
			String[] keys = {"Ash", "Drag", "Burnt", "Bones"};
			String[] what = {"попіл — ще теплий, наче вчорашній", "волочені сліди — тягли щось важке від стовпа до печери", "обпалені дерева на краю ущелини — горіли згори",
					"великі кістки — коров'ячі, і не тільки"};
			for (int i = 0; i < 4; i++)
				if (at.distSqr(BlockPos.of(s.getLong(keys[i]))) <= 3) {
					event.setCanceled(true);
					CompoundTag d = data(p);
					if ((d.getInt("Lair") & 1 << i) == 0) {
						d.putInt("Lair", d.getInt("Lair") | 1 << i);
						Story.note(p, "Ущелина: " + what[i] + " (" + Integer.bitCount(d.getInt("Lair")) + "/4).");
					}
					return;
				}
		}
		CompoundTag f = s.getCompound("Fight");
		// дзвони — відвернути увагу змія
		for (int i = 0; i < 2; i++)
			if (at.equals(BlockPos.of(s.getLong("Bell" + i)))) {
				if (f.getInt("Phase") == 1 && f.getUUID("For").equals(p.getUUID())) {
					f.putLong("Lure", BlockPos.of(s.getLong("Bell" + i)).asLong());
					f.putInt("LureT", 80);
					if (f.getInt("LastBell") != i + 1) {
						f.putInt("Lures", f.getInt("Lures") + 1);
						f.putInt("LastBell", i + 1);
					}
					Story.hint(p, "Дзвін! Змій повернув усі три голови на звук...");
				} else if (st == 5 && !s.getBoolean("Signal")) {
					s.putBoolean("Signal", true);
					Story.hint(p, "Дзвін почули в селі: на краю ущелини з'являються люди з смолоскипами.");
					mobilize(level, s);
				}
				return;
			}
		// ремені до якорів у другій фазі
		if (f.getInt("Phase") == 2 && p.getMainHandItem().is(Items.LEATHER))
			for (int i = 0; i < 2; i++)
				if (at.distSqr(BlockPos.of(s.getLong("Anchor" + i))) <= 2) {
					event.setCanceled(true);
					if (s.getBoolean("Solo") && !f.getBoolean("Net")) {
						Story.hint(p, "Він не стоїть на місці! Спершу накинь сітку (важіль посередині).");
						return;
					}
					if ((f.getInt("Straps") & 1 << i) == 0) {
						f.putInt("Straps", f.getInt("Straps") | 1 << i);
						level.playSound(null, at, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 1.5F, .6F);
						Story.hint(p, f.getInt("Straps") == 3 ? "Обидва ремені затягнуто!" : "Один ремінь затягнуто. Тепер другий якір!");
					}
					return;
				}
		if (f.getInt("Phase") == 2 && s.getBoolean("Solo") && at.equals(BlockPos.of(s.getLong("Net")))) {
			f.putBoolean("Net", true);
			f.putInt("NetT", 360);
			level.playSound(null, at, SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 2F, .6F);
			Story.hint(p, "Сітка впала на змія! Вона довго не втримає — ремені, швидко!");
			return;
		}
		// третя фаза: перекрити проходи, куди тягне вогонь
		if (f.getInt("Phase") == 3)
			for (int i = 0; i < 3; i++)
				if (at.equals(BlockPos.of(s.getLong("Vent" + i))) && (f.getInt("Vents") & 1 << i) == 0) {
					event.setCanceled(true);
					f.putInt("Vents", f.getInt("Vents") | 1 << i);
					BlockPos gate = BlockPos.of(s.getLong("VentGate" + i));
					for (int y = 0; y < 3; y++)
						for (int k = -1; k <= 1; k++)
							level.setBlock(gate.above(y).relative(Direction.NORTH, k), COBBLESTONE_WALL.defaultBlockState(), 3);
					level.playSound(null, gate, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 2F, .5F);
					Story.hint(p, Integer.bitCount(f.getInt("Vents")) == 3 ? "Усі проходи перекрито — вогонь б'є йому ж у пащу! Тепер — вирішальні удари по голові!"
							: "Прохід перекрито. Вогонь шукає іншого шляху...");
					return;
				}
		// день оброку: потай розв'язати Марту
		if (st == 5 && s.hasUUID("MartaAt") && at.distSqr(BlockPos.of(s.getLong("Pole"))) <= 3 && !s.getBoolean("Freed")) {
			event.setCanceled(true);
			freeMarta(p, level, s, true);
		}
	}

	// ================================================================ ущелина

	private static void lair(Builder b, CompoundTag state) {
		BlockState rock = STONE.defaultBlockState(), burnt = BLACKSTONE.defaultBlockState();
		for (int x = -18; x <= 18; x++)
			for (int z = -13; z <= 13; z++) {
				b.foundation(x, 0, z, rock);
				b.clearNatural(x, 1, 18, z);
				boolean wall = Math.abs(z) >= 9;
				int h = wall ? 9 + Math.floorMod(x * 7 + z * 3, 6) : 0;
				for (int y = 1; y <= h; y++)
					b.set(x, y, z, (x + y + z) % 5 == 0 ? burnt : rock);
				if (!wall)
					b.set(x, 0, z, (x * 3 + z * 5 & 3) == 0 ? BASALT.defaultBlockState() : (x + z & 1) == 0 ? GRAVEL.defaultBlockState() : COARSE_DIRT.defaultBlockState());
			}
		// печера змія з гніздом
		for (int x = 11; x <= 18; x++)
			for (int z = -7; z <= 7; z++)
				for (int y = 1; y <= 11; y++)
					b.set(x, y, z, sq((x - 18) / 7.5) + sq(z / 7.0) + sq((y - 1) / 10.0) <= 1 ? AIR.defaultBlockState() : rock);
		for (int i = 0; i < 6; i++)
			b.set(15 + i % 2, 1, -2 + i, i % 2 == 0 ? BONE_BLOCK.defaultBlockState() : GRAY_CONCRETE_POWDER.defaultBlockState());
		state.putLong("Nest", b.world(15, 3, 0).asLong());
		// попіл, волочені сліди, обпалені дерева, кістки — сліди для розвідки
		for (int x = 6; x <= 9; x++)
			b.set(x, 1, -2, (x & 1) == 0 ? GRAY_CONCRETE_POWDER.defaultBlockState() : LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState());
		state.putLong("Ash", b.world(7, 1, -2).asLong());
		for (int x = -14; x <= 10; x += 2)
			b.set(x, 0, 1, ROOTED_DIRT.defaultBlockState());
		state.putLong("Drag", b.world(-2, 0, 1).asLong());
		for (int i = 0; i < 4; i++) {
			int x = -17 + i * 2, z = 10 + i % 2;
			for (int y = 1; y <= 5; y++)
				b.set(x, y + 8, z, Builder.axis(DARK_OAK_LOG.defaultBlockState(), Direction.Axis.Y));
		}
		state.putLong("Burnt", b.world(-15, 11, 10).asLong());
		b.set(0, 1, -5, BONE_BLOCK.defaultBlockState());
		b.set(1, 1, -5, Builder.axis(BONE_BLOCK.defaultBlockState(), Direction.Axis.X));
		b.set(2, 1, -5, Builder.axis(BONE_BLOCK.defaultBlockState(), Direction.Axis.X));
		b.set(1, 2, -5, BONE_BLOCK.defaultBlockState());
		state.putLong("Bones", b.world(1, 1, -5).asLong());
		// скелі-укриття від вогню
		int[][] rocks = {{-10, -4}, {-6, 4}, {-1, -3}, {3, 5}, {7, 3}};
		for (int[] r : rocks)
			for (int dx = 0; dx <= 1; dx++)
				for (int y = 1; y <= 3; y++)
					b.set(r[0] + dx, y, r[1], ANDESITE.defaultBlockState());
		// стовп передачі біля входу
		for (int y = 1; y <= 3; y++)
			b.set(-16, y, 0, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(-15, 2, 0, CHAIN.defaultBlockState());
		state.putLong("Pole", b.world(-16, 2, 0).asLong());
		state.putLong("Rim", b.world(-17, 1, -6).asLong());
		// дзвони на двох кінцях
		b.set(-12, 1, -7, SPRUCE_FENCE.defaultBlockState());
		b.set(-12, 2, -7, BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR));
		state.putLong("Bell0", b.world(-12, 2, -7).asLong());
		b.set(6, 1, 7, SPRUCE_FENCE.defaultBlockState());
		b.set(6, 2, 7, BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR));
		state.putLong("Bell1", b.world(6, 2, 7).asLong());
		// два якорі: товсті стовпи; гаки (залізні) й упори (камінням — з людьми)
		int[][] posts = {{-4, -7}, {-4, 7}};
		for (int i = 0; i < 2; i++) {
			int x = posts[i][0], z = posts[i][1];
			for (int y = 1; y <= 4; y++)
				b.set(x, y, z, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
			int inward = z < 0 ? 1 : -1;
			b.set(x, 3, z + inward, SPRUCE_PLANKS.defaultBlockState());
			state.putLong("Anchor" + i, b.world(x, 3, z + inward).asLong());
			Treasures.recvAt(b, state, x, 3, z + inward, i, "hold:tripwire_hook");
			state.putString("Put" + i, "minecraft:chain");
			b.set(x + 1, 1, z, COBBLESTONE.defaultBlockState());
			Treasures.recvAt(b, state, x + 1, 1, z, 2 + i, "use|shift2|wedge|pick");
			Story.sign(b, x - 1, 2, z, Direction.WEST, "Якір", "гак — угорі", "упор — унизу");
		}
		state.putBoolean("AnyOrder", true);
		state.putInt("Need", 4);
		state.putString("Quest", "serpent:4");
		// сітка (самостійна пастка) і три проходи для вогню
		b.set(-4, 1, 0, LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		state.putLong("Net", b.world(-4, 1, 0).asLong());
		state.putLong("Center", b.world(-4, 1, 0).asLong());
		int[][] vents = {{-8, -8}, {2, -8}, {2, 8}};
		for (int i = 0; i < 3; i++) {
			int x = vents[i][0], z = vents[i][1];
			int side = z < 0 ? -1 : 1;
			for (int d = 0; d <= 3; d++)
				for (int y = 1; y <= 3; y++)
					for (int k = -1; k <= 1; k++)
						b.set(x + k, y, z + side * d, AIR.defaultBlockState());
			state.putLong("VentGate" + i, b.world(x, 1, z).asLong());
			b.set(x + 2, 2, z - side, LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
			b.set(x + 2, 1, z - side, ANDESITE.defaultBlockState());
			state.putLong("Vent" + i, b.world(x + 2, 2, z - side).asLong());
		}
		state.putBoolean("Free", true);
		state.putString("Hint", "Ущелина змія: попіл, обпалений камінь, кістки. Два старі стовпи — наче для якорів.");
		Treasures.boxAt(b, state, -19, -1, -14, 19, 20, 14);
	}

	private static double sq(double v) {
		return v * v;
	}

	// ================================================================ розмови

	private static void talk(SettlerEntity e, ServerPlayer p, String role) {
		ServerLevel level = p.serverLevel();
		int st = st(p);
		CompoundTag d = data(p);
		CompoundTag s = Story.anchored(level, LAIR) ? Story.state(level, LAIR) : null;
		switch (role) {
			case "serpent_mother" -> {
				if (st == 0) {
					Story.say(p, e, "Марта моя... Удова, двоє діток. Жереб, кажуть, чесний. А чого це завжди на нас, на бідних? Гордієві ж ні разу не випало, ні йому, ні рідні.",
							List.of(Story.opt("Я з'ясую, хто тягне ваш жереб", () -> clue(p, 1, "Мартина мати: на багаті двори жереб не падає ніколи"))));
					return;
				}
				if (st == 3 && !d.getBoolean("PledgeMother")) {
					Story.say(p, e, "Кирило питає, чи ми самі станемо? Я стану. Стара, а смолоскип удержу. І сусідок підніму.",
							List.of(Story.opt("Дякую, Ганно", () -> pledge(p, d, "PledgeMother"))));
					return;
				}
				Story.say(p, e, st == 99 ? "Марта вдома, діти при ній. Дай тобі Боже здоров'я." : "Молюся...", List.of(Story.bye()));
			}
			case "serpent_marta" -> Story.say(p, e, st == 99 ? "Стовпа вже нема. Я тепер ходжу через майдан і не боюся." : st >= 5 ? "Мене поведуть до ущелини... Я не плачу. Діти дивляться."
					: "Жереб — то жереб. Що ж тепер.", List.of(Story.bye()));
			case "serpent_witness" -> Story.say(p, e, "Не спиться мені, старому. Того року перед жеребом бачив, як Гордій уночі ніс кошик до своєї хати — і з хати теж кошик. Два кошики, чуєш?",
					List.of(Story.opt("Два кошики...", () -> clue(p, 2, "дід Панас: уночі перед жеребом староста носив два кошики"))));
			case "serpent_witness2" -> {
				if (st == 3) {
					Story.say(p, e, "Сильного майстра шукаєш? Кирило Кожум'яка, на хуторі за селом. Дванадцять шкір разом мне — рве їх, як папір. Та з громадою посварений.",
							List.of(Story.opt("Де той хутір?", () -> kyrylo(p, level))));
					return;
				}
				Story.say(p, e, "Тихо в нас. Навіть пси не гавкають — бояться, — говорить бабця й озирається на старостину хату.", List.of(Story.bye()));
			}
			case "serpent_smith" -> {
				if (st == 0) {
					Story.say(p, e, "Я дощечки для жеребу сам вирізаю. І щороку Гордій бере їх у мене — а кидати приносить менше. Я не дурний, рахую.",
							List.of(Story.opt("Скільки менше?", () -> clue(p, 4, "коваль: дощечок у жереб щороку приносять менше, ніж він вирізав"))));
					return;
				}
				if (st == 3) {
					Story.say(p, e, "До змія? Залізні гаки скую — вбити в якорі, щоб ремені тримали. А як Кирило не піде — зробимо пастку самі: сітку з ланцюгів і лебідку. Тяжче, але можна.",
							List.of(Story.opt("Шукатиму Кирила", () -> {
								pledge(p, d, "PledgeSmith");
								Story.give(p, named(Items.TRIPWIRE_HOOK, 2, "Залізний гак"));
								kyrylo(p, level);
							}), Story.opt("Робімо пастку самі", () -> {
								pledge(p, d, "PledgeSmith");
								Story.give(p, named(Items.TRIPWIRE_HOOK, 2, "Залізний гак"));
								Story.give(p, named(Items.LEATHER, 2, "Ремінь"));
								solo(p, level);
							})));
					return;
				}
				Story.say(p, e, st == 99 ? "Гаки ті я тепер на стіні тримаю. Внукам показуватиму." : "Кую, кую...", List.of(Story.bye()));
			}
			case "serpent_elder" -> {
				if (st == 0 && Story.has(p, "rigged_lots") && Integer.bitCount(d.getInt("Clues") & 31) >= 3) {
					Story.say(p, e, "Що ти там тримаєш? Звідки... Віддай!", List.of(Story.opt("Покажу громаді — тут, на майдані", () -> expose(p, level, e)),
							Story.opt("Візьми гроші й мовчи? Ні.", () -> expose(p, level, e))));
					return;
				}
				if (st == 0) {
					Story.say(p, e, "Такий звичай: раз на рік — одна людина, і змій не палить села. Жереб чесний, усі бачили. Цього разу — на вдову Марту. Ідіть собі.", List.of(Story.bye()));
					return;
				}
				Story.say(p, e, "Я більше не староста. І жереб тягнути вже не буду. Не дивіться на мене так.", List.of(Story.bye()));
			}
			case "serpent_kyrylo" -> {
				if (st == 3) {
					boolean ready = d.getBoolean("PledgeMother") && d.getBoolean("PledgeSmith");
					if (!ready) {
						Story.say(p, e, "Піти вбити? Ні. Уб'ю одного — а за рік вони приведуть до стовпа нову Марту, бо так звикли. Хай спершу самі скажуть, що не віддадуть більше нікого "
								+ "й що стануть поруч. Спитай Мартину матір. Спитай коваля.", List.of(Story.bye()));
						return;
					}
					Story.say(p, e, "Ганна з смолоскипом, коваль із гаками... Отак би й одразу. Тримай ремені — з дванадцяти шкір кожен. Якорі в ущелині укріпіть із людьми, гаки вбийте. "
							+ "А в день оброку я його триматиму за тулуб — а ти пристебнеш.", List.of(Story.opt("Домовились", () -> {
								Story.give(p, named(Items.LEATHER, 2, "Ремінь Кожум'яки"));
								d.putBoolean("Kyrylo", true);
								prepare(p, level);
							})));
					return;
				}
				if (st == 7 && s != null && s.getCompound("Fight").getBoolean("Down")) {
					fate(p, level, s, e);
					return;
				}
				if (st == 99) {
					Story.say(p, e, "Богатир, кажуть? Та який я богатир. Кожум'яка я: шкіри мну, дублю, ремені ріжу. Руки сильні від роботи, не від чарів. "
							+ "А з громадою — помирились. Перші чоботи з моєї шкіри шиють тепер Мартиним дітям.", List.of(Story.bye()));
					return;
				}
				Story.say(p, e, st >= 5 ? "Як зашипить — я біля якорів." : "Чого треба? Шкіри мну.", List.of(Story.bye()));
			}
			default -> Story.say(p, e, "...", List.of(Story.bye()));
		}
	}

	static ItemStack named(net.minecraft.world.item.Item item, int n, String name) {
		ItemStack st = new ItemStack(item, n);
		st.setHoverName(Component.literal(name));
		return st;
	}

	private static void pledge(ServerPlayer p, CompoundTag d, String key) {
		if (!d.getBoolean(key)) {
			d.putBoolean(key, true);
			Story.hint(p, "Ще одна людина з села готова стати поруч.");
		}
	}

	private static void expose(ServerPlayer p, ServerLevel level, SettlerEntity elder) {
		Story.take(p, "rigged_lots");
		Story.role(elder);
		Story.setRole(elder, "serpent_exelder");
		elder.say("Люди... То не моє. ...Моє. Роками я підкладав чужі імена, щоб уберегти своїх.");
		SettlementData.Settlement v = village(level);
		if (v != null)
			for (SettlerEntity x : level.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(v.square()).inflate(30), y -> !y.child() && y != elder)) {
				x.getNavigation().moveTo(v.square().getX() + .5, v.square().getY(), v.square().getZ() + .5, .8);
				if (x.getRandom().nextInt(3) == 0)
					x.say(x.getRandom().nextBoolean() ? "Отакої! Свої — в рідні, а Марту — змієві?!" : "Геть від жеребу, Гордію!");
			}
		Story.step(p, Quest.SERPENT, 1, null);
		Story.note(p, "Громада бачила другий кошик. Гордія відсторонили від обряду. Люди дивляться інакше: «А може, й не віддавати більше нікого?» "
				+ "Та змій прилетить у день оброку будь-що. Треба знати, з чим маємо справу — розвідай його лігво.");
		SettlementData.Settlement vv = village(level);
		BlockPos lair = Story.anchor(level, LAIR, vv == null ? p.blockPosition() : vv.center, 160, 400, b -> b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL));
		Story.step(p, Quest.SERPENT, 2, lair);
		Story.note(p, "Стежка до скелястої ущелини — " + Math.round(Story.hdist(p, lair)) + " кроків. Шукай попіл, сліди, кістки. І подивись на нього самого — здалеку.");
	}

	private static void kyrylo(ServerPlayer p, ServerLevel level) {
		SettlementData.Settlement v = village(level);
		if (v == null || !level.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(v.center).inflate(v.radius + 60),
				x -> Story.owns(x) && Story.role(x).equals("serpent_kyrylo")).isEmpty())
			return;
		BlockPos home = ground(level, v.center.offset(v.radius + 10, 0, 6));
		Story.actor(level, "serpent_kyrylo", "Кирило Кожум'яка", Profession.SADDLER, false, false, home);
		Quests.setHome(p, Quest.SERPENT, home);
		Story.note(p, "Кирило Кожум'яка — на хуторі за селом, " + Math.round(Story.hdist(p, home)) + " кроків. Кажуть, сердитий на громаду.");
	}

	private static void solo(ServerPlayer p, ServerLevel level) {
		CompoundTag s = Story.state(level, LAIR);
		if (s == null)
			return;
		s.putBoolean("Solo", true);
		// додатковий крок: лебідка, що натягує сітку
		ListTag recv = s.getList("Recv", net.minecraft.nbt.Tag.TAG_COMPOUND);
		CompoundTag r = new CompoundTag();
		r.putLong("P", s.getLong("Net"));
		r.putString("T", "winch|line|use");
		r.putInt("S", 4);
		recv.add(r);
		s.put("Recv", recv);
		s.putInt("Need", 5);
		SettlementData.get(level).changed();
		prepare(p, level);
		Story.note(p, "Самі то й самі: коваль кує гаки, люди тягнуть ланцюгову сітку. Без Кирила тулуб ніхто не втримає — сітка втримає недовго. Тож у ущелині ще й налаштуй лебідку сітки.");
	}

	private static void prepare(ServerPlayer p, ServerLevel level) {
		CompoundTag s = Story.state(level, LAIR);
		Story.step(p, Quest.SERPENT, 4, s == null ? null : BlockPos.of(s.getLong("Center")));
		if (s != null) {
			BlockPos rim = BlockPos.of(s.getLong("Rim"));
			Story.actor(level, "serpent_helper", "Селянин Микола", Profession.FARMER, false, false, rim);
			Story.actor(level, "serpent_helper", "Селянка Параска", Profession.FARMER, true, false, rim.east(2));
		}
		Story.note(p, "Укріпи два якорі в ущелині: угорі — залізний гак, унизу — упор каменем (люди допоможуть).");
	}

	// ================================================================ сцени: розвідка, день оброку, бій

	static Ghast serpent(ServerLevel level, CompoundTag s) {
		return s.hasUUID("Body") && level.getEntity(s.getUUID("Body")) instanceof Ghast g && g.isAlive() ? g : null;
	}

	static Ghast spawnSerpent(ServerLevel level, CompoundTag s, Vec3 at) {
		Ghast g = serpent(level, s);
		if (g != null)
			return g;
		g = StoryTales.spawnTale(level, EntityType.GHAST, "serpent", "Змій-Триголов", at);
		if (g == null)
			return null;
		g.setNoAi(true);
		g.setCustomNameVisible(true);
		s.putUUID("Body", g.getUUID());
		SettlementData.get(level).changed();
		return g;
	}

	@SubscribeEvent
	public static void noTarget(LivingChangeTargetEvent event) {
		if (StoryTales.isTale(event.getEntity(), "serpent"))
			event.setCanceled(true);
	}

	/** Удари рахуються лише в третій фазі, коли проходи перекрито: вирішальні дії — за гравцем. */
	@SubscribeEvent
	public static void hurt(LivingHurtEvent event) {
		if (!StoryTales.isTale(event.getEntity(), "serpent"))
			return;
		event.setCanceled(true);
		if (!(event.getSource().getEntity() instanceof ServerPlayer p))
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag s = Story.state(level, LAIR);
		if (s == null)
			return;
		CompoundTag f = s.getCompound("Fight");
		if (f.getInt("Phase") != 3 || Integer.bitCount(f.getInt("Vents")) < 3) {
			Story.hint(p, "Луска, як залізо. Поки він вільний чи дихає вогнем — так його не взяти.");
			return;
		}
		if (!(p.getMainHandItem().getItem() instanceof SwordItem) && !(p.getMainHandItem().getItem() instanceof AxeItem))
			return;
		f.putInt("Hits", f.getInt("Hits") + 1);
		level.playSound(null, event.getEntity().blockPosition(), SoundEvents.GHAST_HURT, SoundSource.HOSTILE, 2F, .5F);
		if (f.getInt("Hits") >= 3) {
			f.putInt("Phase", 4);
			f.putBoolean("Down", true);
			Story.step(p, Quest.SERPENT, 7, null);
			level.playSound(null, event.getEntity().blockPosition(), SoundEvents.GHAST_DEATH, SoundSource.HOSTILE, 2F, .4F);
			Story.note(p, "Змій звалився на камінь, усі три голови впали. Він живий — і безсилий. Що з ним буде — вирішуй" + (s.getBoolean("Solo") ? "." : " з Кирилом."));
			if (s.getBoolean("Solo"))
				fate(p, level, s, null);
		} else
			Story.hint(p, "Удар! Ще " + (3 - f.getInt("Hits")) + ".");
	}

	private static void watch(ServerPlayer p) {
		if (!Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		int st = st(p);
		if (st < 0)
			return;
		SettlementData.Settlement v = village(level);
		if (st == 0 && v != null && v.center.distSqr(p.blockPosition()) < (long) (v.radius + 10) * (v.radius + 10))
			setupVillage(p, level, v);
		CompoundTag s = Story.anchored(level, LAIR) ? Story.state(level, LAIR) : null;
		if (s == null)
			return;
		BlockPos nest = BlockPos.of(s.getLong("Nest"));
		// крок 2: подивитися, як змій відлітає
		if (st == 2 && Story.hdist(p, nest) < 40) {
			CompoundTag d = data(p);
			Ghast g = serpent(level, s);
			if (g == null && Integer.bitCount(d.getInt("Lair")) >= 3 && !d.getBoolean("SawFly"))
				g = spawnSerpent(level, s, Vec3.atCenterOf(nest));
			if (g != null && !d.getBoolean("SawFly")) {
				if (StoryTales.seen(p, g.position().add(0, 2, 0)))
					d.putInt("Seen", d.getInt("Seen") + 1);
				if (d.getInt("Seen") > 3) {
					d.putBoolean("SawFly", true);
					level.playSound(null, nest, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 2F, .6F);
					Story.hint(p, "Змій розплющив шість очей... і, не помітивши тебе, злетів угору.");
					Ghast fly = g;
					for (int t = 0; t < 200; t += 4) {
						int k = t;
						StoryTales.later(level, t, () -> fly.setPos(fly.getX() - k * .04, fly.getY() + .35, fly.getZ()));
					}
					StoryTales.later(level, 210, () -> {
						fly.discard();
						s.remove("Body");
						Story.step(p, Quest.SERPENT, 3, v == null ? null : v.square());
						Story.note(p, "Змій відлітає опівдні й вертається надвечір; повз стовп при вході — через ущелину — до печери. Сам на сам із ним не впоратися. "
								+ "У селі шукай сильного майстра (розпитай людей) — або домовляйся з ковалем про пастку.");
					});
				}
			}
		}
		// день оброку: Марту ведуть до стовпа
		if (st == 5) {
			BlockPos pole = BlockPos.of(s.getLong("Pole"));
			if (Story.hdist(p, pole) < 48 && !s.hasUUID("MartaAt")) {
				SettlerEntity m = Story.actor(level, "serpent_marta", "Вдова Марта", Profession.WEAVER, true, false, pole.east());
				if (m != null) {
					s.putUUID("MartaAt", m.getUUID());
					s.putLong("TributeAt", level.getGameTime());
					Story.hint(p, "Марту прив'язали до стовпа біля входу в ущелину. Люди відійшли. Розв'яжи її потай (ПКМ по стовпу), подай сигнал дзвоном — і чекай змія.");
				}
			}
			long t = level.getGameTime() - s.getLong("TributeAt");
			if (s.hasUUID("MartaAt") && t > 900 && !s.getCompound("Fight").contains("Phase"))
				startFight(p, level, s);
		}
		CompoundTag f = s.getCompound("Fight");
		if (f.contains("Phase") && f.hasUUID("For") && f.getUUID("For").equals(p.getUUID()))
			fight(p, level, s, f);
	}

	private static void mobilize(ServerLevel level, CompoundTag s) {
		BlockPos rim = BlockPos.of(s.getLong("Rim"));
		for (int i = 0; i < 3; i++) {
			SettlerEntity x = Story.actor(level, "serpent_helper", i == 0 ? "Селянин зі смолоскипом" : i == 1 ? "Селянка зі смолоскипом" : "Парубок зі смолоскипом", Profession.FARMER, i == 1,
					false, rim.offset(i * 2, 0, -1));
			if (x != null)
				x.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
		}
	}

	private static void freeMarta(ServerPlayer p, ServerLevel level, CompoundTag s, boolean quiet) {
		s.putBoolean("Freed", true);
		if (level.getEntity(s.getUUID("MartaAt")) instanceof SettlerEntity m) {
			SettlementData.Settlement v = village(level);
			Story.setHome(m, v == null ? BlockPos.of(s.getLong("Rim")) : v.square());
			m.say(quiet ? "Тихо... Дякую! Біжу!" : "Кирило! Ой, людоньки!");
		}
		if (quiet)
			Story.hint(p, "Ти розв'язав Марту — вона тихо втекла до села. Тепер змій прилетить до порожнього стовпа.");
	}

	private static void startFight(ServerPlayer p, ServerLevel level, CompoundTag s) {
		if (!s.getBoolean("Freed")) {
			// запасний план: ніхто не зникає безповоротно
			freeMarta(p, level, s, false);
			Story.note(p, "Змій уже над ущелиною, а Марта ще біля стовпа! " + (s.getBoolean("Solo") ? "Коваль Остап" : "Кирило") + " вискочив із-за скелі й вихопив її з-під самого вогню. Пронесло...");
		}
		Ghast g = spawnSerpent(level, s, Vec3.atCenterOf(BlockPos.of(s.getLong("Nest"))).add(0, 14, 0));
		CompoundTag f = new CompoundTag();
		f.putInt("Phase", 1);
		f.putUUID("For", p.getUUID());
		s.put("Fight", f);
		Story.step(p, Quest.SERPENT, 6, BlockPos.of(s.getLong("Center")));
		level.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2F, .6F);
		Story.note(p, "Змій-Триголов над ущелиною! Фаза перша: ховайся від вогню за скелями, дзвонами відвертай його увагу — заманюй до якорів (дзвони на обох кінцях, по черзі).");
		if (s.getBoolean("Solo"))
			return;
		for (SettlerEntity k : level.getEntitiesOfClass(SettlerEntity.class, p.getBoundingBox().inflate(400), x -> Story.owns(x) && Story.role(x).equals("serpent_kyrylo")))
			Story.setHome(k, BlockPos.of(s.getLong("Rim")).east(4));
		if (g == null)
			return;
	}

	/** Бій у три фази. Без спаму атаками: подих раз на кілька секунд, з попередженням. */
	private static void fight(ServerPlayer p, ServerLevel level, CompoundTag s, CompoundTag f) {
		Ghast g = serpent(level, s);
		if (g == null) {
			if (f.getInt("Phase") < 4)
				g = spawnSerpent(level, s, Vec3.atCenterOf(BlockPos.of(s.getLong("Nest"))).add(0, 10, 0));
			if (g == null)
				return;
		}
		int phase = f.getInt("Phase");
		int t = f.getInt("T") + 1;
		f.putInt("T", t);
		BlockPos center = BlockPos.of(s.getLong("Center"));
		Vec3 eye = g.position().add(0, 2, 0);
		g.getLookControl().setLookAt(p);
		if (phase == 1) {
			// кружляє над ущелиною; на дзвін — повертає голови; на другий різний дзвін — сідає між якорями
			int lureT = f.getInt("LureT");
			Vec3 goal;
			if (lureT > 0) {
				f.putInt("LureT", lureT - 1);
				goal = Vec3.atCenterOf(BlockPos.of(f.getLong("Lure"))).add(0, 6, 0);
			} else
				goal = Vec3.atCenterOf(center).add(Math.cos(t / 40.0) * 12, 12, Math.sin(t / 40.0) * 6);
			glide(g, goal, .35);
			if (lureT <= 0 && t % 120 == 60)
				breathe(p, level, g, 22, 5);
			if (f.getInt("Lures") >= 2 && lureT <= 0) {
				f.putInt("Phase", 2);
				f.putInt("T", 0);
				Story.note(p, "Змій кинувся на дзвін — і сів між якорями! Фаза друга: " + (s.getBoolean("Solo") ? "накинь сітку (важіль посередині) і пристебни ремені до обох якорів (ПКМ шкірою)."
						: "Кирило вчепився в тулуб — пристебни ремені до обох якорів (ПКМ шкірою по гаку)!"));
				for (SettlerEntity k : level.getEntitiesOfClass(SettlerEntity.class, p.getBoundingBox().inflate(120), x -> Story.owns(x) && Story.role(x).equals("serpent_kyrylo"))) {
					Story.setHome(k, center.east(2));
					k.say("Тримаю гада! Швидше!");
				}
			}
			return;
		}
		if (phase == 2) {
			// тулуб на землі, б'ється й тягне: втрата рівноваги при натягу
			Vec3 sit = Vec3.atBottomCenterOf(center).add(0, .2, 0);
			boolean held = !s.getBoolean("Solo") || f.getBoolean("Net");
			double sway = held ? .25 : .9;
			glide(g, sit.add(Math.sin(t / 6.0) * sway, Math.abs(Math.sin(t / 9.0)) * (held ? .3 : 1.5), Math.cos(t / 7.0) * sway), .5);
			g.setYRot(g.getYRot() + (float) Math.sin(t / 5.0) * 8);
			if (t % 40 == 0)
				level.playSound(null, center, SoundEvents.CHAIN_STEP, SoundSource.HOSTILE, 1.5F, .5F);
			if (f.getBoolean("Net")) {
				f.putInt("NetT", f.getInt("NetT") - 1);
				if (f.getInt("NetT") <= 0) {
					f.remove("Net");
					Story.hint(p, "Сітка тріснула! Накинь знову.");
				}
			}
			if (Integer.bitCount(f.getInt("Straps")) == 2) {
				f.putInt("Phase", 3);
				f.putInt("T", 0);
				Story.note(p, "Ремені тримають — змій уже не злетить! Але всі три голови дихають вогнем у бічні проходи ущелини. Фаза третя: перекривай проходи (важелі біля кожного), "
						+ "стережися обвалів — а тоді бий по головах.");
				return;
			}
			if (t > (s.getBoolean("Solo") ? 900 : 700)) {
				f.putInt("Phase", 1);
				f.putInt("T", 0);
				f.putInt("Lures", 0);
				f.putInt("Straps", 0);
				f.remove("LastBell");
				Story.hint(p, "Змій вирвався й злетів! Знову дзвонами — і швидше з ременями.");
			}
			if (t % 160 == 80)
				breathe(p, level, g, 10, 4);
			return;
		}
		if (phase == 3) {
			Vec3 sit = Vec3.atBottomCenterOf(center).add(0, .2, 0);
			glide(g, sit.add(Math.sin(t / 4.0) * .3, 0, 0), .5);
			int vents = Integer.bitCount(f.getInt("Vents"));
			// вогонь у проходи — і з проходів на гравця, поки їх не перекрито
			if (vents < 3 && t % 100 == 40)
				breathe(p, level, g, 18, 4);
			// обвали: попередження пилом, тоді падає камінь
			if (t % 140 == 0) {
				BlockPos above = p.blockPosition().above(9);
				if (level.getBlockState(above).isAir()) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, GRAVEL.defaultBlockState()), p.getX(), p.getY() + 6, p.getZ(), 40, .6, .3, .6, 0);
					level.playSound(null, above, SoundEvents.GRAVEL_FALL, SoundSource.BLOCKS, 1.5F, .5F);
					StoryTales.later(level, 30, () -> {
						if (level.getBlockState(above).isAir()) {
							FallingBlockEntity rock = FallingBlockEntity.fall(level, above, GRAVEL.defaultBlockState());
							rock.setHurtsEntities(2F, 8);
						}
					});
				}
			}
			if (vents >= 3 && t % 60 == 0)
				level.sendParticles(ParticleTypes.LARGE_SMOKE, g.getX(), g.getY() + 2, g.getZ(), 40, 1.5, 1, 1.5, .02);
		}
	}

	private static void glide(Ghast g, Vec3 goal, double speed) {
		Vec3 d = goal.subtract(g.position());
		if (d.length() > speed)
			d = d.normalize().scale(speed);
		g.setPos(g.getX() + d.x, g.getY() + d.y, g.getZ() + d.z);
		if (d.horizontalDistanceSqr() > .001)
			g.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
	}

	/** Вогняний подих: видимий конус, тимчасовий вогонь на землі; скеля між змієм і гравцем — захищає. */
	private static void breathe(ServerPlayer p, ServerLevel level, Ghast g, double reach, float dmg) {
		Vec3 from = g.position().add(0, 1.5, 0), to = p.position().add(0, 1, 0);
		Vec3 dir = to.subtract(from);
		double len = Math.min(reach, dir.length());
		dir = dir.normalize();
		level.playSound(null, g.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2F, .5F);
		for (double k = 0; k < len; k += .8) {
			Vec3 q = from.add(dir.scale(k));
			level.sendParticles(ParticleTypes.FLAME, q.x, q.y, q.z, 6, .3 + k * .05, .3 + k * .05, .3 + k * .05, .02);
		}
		Vec3 end = from.add(dir.scale(len));
		BlockPos floor = BlockPos.containing(end);
		for (int i = 0; i < 4; i++) {
			BlockPos q = floor.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2);
			for (int dy = 2; dy >= -3; dy--) {
				BlockPos c = q.above(dy);
				if (level.getBlockState(c).isAir() && level.getBlockState(c.below()).isSolid()) {
					ForestEdits.set(level, c, FIRE.defaultBlockState(), 100);
					break;
				}
			}
		}
		HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, g));
		boolean covered = hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceTo(from) < from.distanceTo(to) - 1;
		if (!covered && from.distanceTo(to) <= reach) {
			p.setSecondsOnFire(4);
			p.hurt(level.damageSources().inFire(), dmg);
		} else if (covered)
			Story.hint(p, "Вогонь розбився об скелю над тобою.");
	}

	// ================================================================ доля змія й епілог

	private static void fate(ServerPlayer p, ServerLevel level, CompoundTag s, SettlerEntity kyrylo) {
		String text = kyrylo != null ? "Тримаю! Що з ним робити? Добити — чи запрягти в плуг, хай проведе борозну, за яку йому вовік не ступати? Покута, а не помста. Тобі вирішувати."
				: "Змій лежить, усі три голови на камені. Добити його — чи запрягти в плуг і провести борозну-межу, яку йому заборонено перетинати?";
		List<ForestStory.Opt> opts = List.of(new ForestStory.Opt("Запрягти в плуг — покута", () -> plough(p, level, s)), new ForestStory.Opt("Добити", () -> {
			Ghast g = serpent(level, s);
			if (g != null) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, g.getX(), g.getY() + 1, g.getZ(), 80, 2, 1, 2, .05);
				level.playSound(null, g.blockPosition(), SoundEvents.GHAST_DEATH, SoundSource.HOSTILE, 2F, .3F);
				g.spawnAtLocation(new ItemStack(Items.BONE, 12));
				g.discard();
			}
			s.remove("Body");
			epilogue(p, level, s, "Змія переможено; жереб скасовано, село більше не платить оброку.");
		}));
		ForestStory.show(p, kyrylo, kyrylo != null ? "Кирило Кожум'яка" : "Ущелина", text, opts);
	}

	/** Покута: змій тягне надзвичайно важкий плуг і проорює борозну від ущелини — межу, за яку йому не можна. */
	private static void plough(ServerPlayer p, ServerLevel level, CompoundTag s) {
		Ghast g = serpent(level, s);
		BlockPos start = BlockPos.of(s.getLong("Pole")).west(4);
		Story.note(p, "Кирило накинув ярмо з тих самих ременів. Змій, хрипучи, потягнув плуг — і поволі пішов від ущелини, лишаючи глибоку борозну...");
		for (int i = 0; i < 60; i++) {
			int k = i;
			StoryTales.later(level, i * 6, () -> {
				BlockPos q = ground(level, start.west(k));
				for (int w = -1; w <= 1; w++) {
					BlockPos c = q.below().north(w);
					if (!level.getBlockState(c).isAir() && level.getFluidState(c).isEmpty())
						level.setBlock(c, w == 0 ? ROOTED_DIRT.defaultBlockState() : COARSE_DIRT.defaultBlockState(), 3);
				}
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, DIRT.defaultBlockState()), q.getX() + .5, q.getY(), q.getZ() + .5, 10, .6, .2, .6, .1);
				if (g != null && g.isAlive())
					g.setPos(q.getX() + .5 - 3, q.getY() + .5, q.getZ() + .5);
				if (k == 59) {
					if (g != null)
						g.discard();
					s.remove("Body");
					SettlementData data = SettlementData.get(level);
					data.global.putLong("SerpentFurrow", q.asLong());
					epilogue(p, level, s, "Змія запряжено в плуг: він проорав межу, яку йому не можна перетинати; жереб скасовано.");
					Story.note(p, "Борозна лягла від ущелини аж за пагорб. Змій перелетів за неї — і вже не вернеться: межу йому заказано навіки.");
				}
			});
		}
	}

	private static void epilogue(ServerPlayer p, ServerLevel level, CompoundTag s, String result) {
		SettlementData data = SettlementData.get(level);
		data.global.putBoolean("SerpentDone", true);
		data.global.putBoolean("SerpentPoleGone", true);
		if (data.global.contains("SerpentPole")) {
			BlockPos pole = BlockPos.of(data.global.getLong("SerpentPole"));
			for (BlockPos q : BlockPos.betweenClosed(pole.offset(-1, 0, -1), pole.offset(1, 3, 1)))
				if (!level.getBlockState(q).isAir())
					level.setBlock(q, AIR.defaultBlockState(), 3);
		}
		s.getCompound("Fight").putInt("Phase", 5);
		data.changed();
		Story.finish(p, Quest.SERPENT, "Z", 250, result);
		Story.note(p, "Стовп жеребу на майдані повалили й спалили. Мартина родина чекає тебе з подякою, а Кирило — з розмовою. Село більше не кидає жеребу.");
	}
}
