package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.ArrayList;
import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.hut.HutEntity;
import net.mcreator.mythologyolenchik.hut.HutHeartBlock;
import net.mcreator.mythologyolenchik.hut.HutKind;
import net.mcreator.mythologyolenchik.hut.HutWitchEntity;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemExpireEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Містична кампанія (Квестова біблія M, W0, W1, T, H). M — у BurgoCase. W0: чотири сестри з різною вдачею, після першої-другої розмови —
 * п'ята сестра на болоті, чия хата вже тремтить. W1 «Перший жар»: нічна хода хатин (справжні хатини йдуть на галявину), Праматір
 * поглинає покинуту хату; дзвін (мотузка до дзвона й балки, важіль) — або розбити його (сумний фінал); три різні прибудови; Першопіч
 * (дверцята, попіл, цеглини, залізо, повітря); світлий або сумний фінал; дві мітки. T: плити, місток або карниз, шафа хибних ключів і
 * три засуви, дух із трьома питаннями (факти з журналу доказів), кована шафа з трьома замками й рукояттю, незнищуваний ключ. Ігрова версія.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HellCampaign {
	static final WaysideSites.Site VAULT = WaysideSites.Site.ARCHIVE_VAULT, SWAMP = WaysideSites.Site.SWAMP_HOUSE, PRAMATIR = WaysideSites.Site.PRAMATIR,
			TOWER = WaysideSites.Site.KEEPER_TOWER;
	static final String W = "MOWitch";
	static final int Y0 = 16;
	/** Справжні ключі вежі: сокіл, вовк, дуб — у порядку засувів. */
	static final String[] TRUE_KEYS = {"tower_key_falcon", "tower_key_wolf", "tower_key_oak"};

	private HellCampaign() {
	}

	static void wire() {
		BurgoCase.wire();
		Story.BUILDERS.put(VAULT.id, HellCampaign::vault);
		Story.BUILDERS.put(SWAMP.id, HellCampaign::swampHouse);
		Story.BUILDERS.put(PRAMATIR.id, HellCampaign::pramatir);
		Story.BUILDERS.put(TOWER.id, HellCampaign::tower);
		Story.TALKERS.put("swamp", HellCampaign::talkSwamp);
		Story.TALKERS.put("tower", HellCampaign::talkGhost);
		Story.STEPPED.put(PRAMATIR.id, HellCampaign::pramatirStep);
		Story.SOLVED.put(PRAMATIR.id, (l, s, p) -> brightFinale(p, l, s));
		Story.STEPPED.put(TOWER.id, (l, s, step, p) -> {
			if (step == 1) {
				Story.step(p, Quest.KEY_TOWER, 1, null);
				Story.hint(p, "Плити повернулися — під ногами відчинився люк, сходи ведуть під кладовище.");
			}
			if (step == 2)
				bridge(l, s);
			if (step == 3)
				Story.hint(p, "Засув клацнув — секцію містка закріплено.");
			if (step == 4) {
				Story.step(p, Quest.KEY_TOWER, 2, null);
				Story.hint(p, "Противага пішла вниз — ґрати на виході піднялися.");
			}
			if (step >= 5 && step <= 7 && (s.getInt("Got") & 0b11100000) == 0b11100000) {
				Story.step(p, Quest.KEY_TOWER, 3, null);
				Story.note(p, "Три засуви відступили — драбина нагору вільна. Нагорі, у залі обітниці, світиться залізна лампа.");
			}
		});
		Story.SOLVED.put(TOWER.id, HellCampaign::keyGiven);
		Story.WATCHERS.add(HellCampaign::watch);
	}

	static SettlementData.Settlement cityAt(ServerPlayer p) {
		for (SettlementData.Settlement s : SettlementData.get(p.serverLevel()).all())
			if (s.city() && s.center.distSqr(p.blockPosition()) < (long) (s.radius + 10) * (s.radius + 10))
				return s;
		return null;
	}

	static int st(ServerPlayer p, Quest q) {
		return Quests.isActive(p, q) ? Quests.step(p, q) : Quests.isDone(p, q) ? 99 : -1;
	}

	// ================================================================ M: архів під старою ратушею

	private static void vault(Builder b, CompoundTag state) {
		BlockState wall = MOSSY_STONE_BRICKS.defaultBlockState(), brick = STONE_BRICKS.defaultBlockState();
		for (int x = -8; x <= 8; x++)
			for (int z = -8; z <= 8; z++) {
				b.foundation(x, 0, z, COBBLESTONE.defaultBlockState());
				b.clearNatural(x, 1, 10, z);
				b.set(x, 0, z, (x * 3 + z) % 5 == 0 ? COBBLESTONE.defaultBlockState() : brick);
			}
		for (int x = -6; x <= 6; x++)
			for (int z = -6; z <= 6; z++)
				if (Math.abs(x) == 6 || Math.abs(z) == 6) {
					int h = 2 + Math.floorMod(x * 7 + z * 3, 4);
					for (int y = 1; y <= h; y++)
						b.set(x, y, z, (x + y + z) % 3 == 0 ? wall : brick);
				}
		for (int y = 1; y <= 9; y++)
			for (int x = 4; x <= 6; x++)
				for (int z = 4; z <= 6; z++)
					if (x == 4 || x == 6 || z == 4 || z == 6)
						b.set(x, y, z, y > 7 && (x + z) % 2 == 0 ? AIR.defaultBlockState() : brick);
		for (int i = 0; i < 7; i++) {
			b.air(-1, -i, -3 + i, 1, -i + 2, -3 + i);
			b.fill(-1, -i - 1, -3 + i, 1, -i - 1, -3 + i, Builder.stairs(STONE_BRICK_STAIRS.defaultBlockState(), Direction.SOUTH, false));
		}
		b.fill(-5, -10, 3, 5, -4, 10, brick);
		b.air(-4, -9, 4, 4, -6, 9);
		b.air(-1, -8, 3, 1, -6, 3);
		for (int x = -4; x <= 4; x += 2) {
			b.set(x, -9, 9, BOOKSHELF.defaultBlockState());
			b.set(x, -8, 9, BOOKSHELF.defaultBlockState());
		}
		// книга голосувань ради — з переправленою цифрою
		b.set(-4, -9, 6, LECTERN.defaultBlockState());
		state.putLong("Lectern", b.world(-4, -9, 6).asLong());
		b.set(-3, -7, 6, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		b.set(3, -7, 5, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// сейф: підсумковий аркуш із чужою печаткою
		b.set(0, -9, 8, CHEST.defaultBlockState());
		Treasures.chestAt(b, 0, -9, 8, Direction.SOUTH, Story.token("seal_sheet", Items.PAPER, "Підсумковий аркуш протоколу", "Скріплено не міською печаткою — чужий герб із підковою."),
				new ItemStack(Items.GOLD_INGOT, 3));
		b.fill(-1, -9, 7, 1, -8, 7, IRON_BLOCK.defaultBlockState());
		b.fill(-1, -10, 7, 1, -10, 7, POLISHED_ANDESITE.defaultBlockState());
		Story.sign(b, 0, -7, 7, Direction.SOUTH, "АРХІВ РАДИ", "без печатки", "не відмикати");
		for (int x = -1; x <= 1; x++)
			for (int y = -9; y <= -8; y++) {
				Treasures.recvAt(b, state, x, y, 7, 0, "shift2");
				Treasures.addTo(state, "Gates", b.world(x, y, 7));
			}
		state.putString("Quest", "burgomaster:3");
		state.putString("Msg", "Сейф відійшов. Усередині — аркуш протоколу з чужою печаткою.");
		state.putString("Hint", "Руїна старої ратуші. Внизу — сейф архіву (ключ служниці або сила, що зрушить дверцята) і книга голосувань.");
		Treasures.boxAt(b, state, -9, -11, -9, 9, 10, 11);
	}

	@SubscribeEvent
	public static void use(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p))
			return;
		ItemStack held = p.getMainHandItem();
		BlockPos at = event.getPos();
		ServerLevel level = p.serverLevel();
		if (Story.isToken(held, "archive_key") && Treasures.receive(p, at, "shift2")) {
			event.setCanceled(true);
			Story.take(p, "archive_key");
			return;
		}
		// вежа: ключі в замках засувів і кованої шафи
		CompoundTag t = Story.anchored(level, TOWER) ? Story.state(level, TOWER) : null;
		if (t != null && held.hasTag() && held.getTag().getString("MOStory").startsWith("tower_key"))
			for (int i = 0; i < 6; i++)
				if (t.contains("Lock" + i) && at.equals(BlockPos.of(t.getLong("Lock" + i)))) {
					event.setCanceled(true);
					if (Story.isToken(held, TRUE_KEYS[i % 3])) {
						if (Treasures.receive(p, at, "keylock"))
							level.playSound(null, at, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1F, .6F);
					} else
						wrongKey(p, level, t);
					return;
				}
		// Праматір: розбити дзвін (простий, сумний фінал)
		CompoundTag pr = Story.anchored(level, PRAMATIR) ? Story.state(level, PRAMATIR) : null;
		int ws = st(p, Quest.FIRST_STOVE);
		if (pr != null && held.getItem() instanceof PickaxeItem && pr.contains("Bell") && at.equals(BlockPos.of(pr.getLong("Bell"))) && ws >= 4 && ws <= 6) {
			event.setCanceled(true);
			ForestStory.show(p, null, "Дзвін Праматері", "Розбити дзвін назавжди? Хатини звільняться, але Праматір без дзвона згасне й стане руїною. Порятунку тоді не буде.",
					List.of(new ForestStory.Opt("Розбити", () -> sadFinale(p, level, pr)), ForestStory.bye("Ні")));
		}
	}

	private static void wrongKey(ServerPlayer p, ServerLevel level, CompoundTag t) {
		Story.hint(p, "Ключ провернувся вхолосту — і за спиною з брязкотом упали ґрати. Насічки не ті.");
		level.playSound(null, p.blockPosition(), SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 1.5F, .5F);
		for (long l : t.getLongArray("Trap"))
			level.setBlock(BlockPos.of(l), IRON_BARS.defaultBlockState(), 3);
		StoryTales.later(level, 100, () -> {
			for (long l : t.getLongArray("Trap"))
				if (level.getBlockState(BlockPos.of(l)).is(IRON_BARS))
					level.setBlock(BlockPos.of(l), AIR.defaultBlockState(), 3);
		});
	}

	// ================================================================ W0: чотири сестри

	/** Розмова з відьмою ходячої хати (або Ягою). Кожна — своєї вдачі; після першої-другої розмови одна згадує п'яту сестру. */
	public static boolean witch(ServerPlayer p, HutWitchEntity w) {
		String name = w.getName().getString();
		int v = Math.floorMod(w.variant(), 4);
		if (Quests.isDone(p, Quest.FIRST_STOVE)) {
			boolean sad = Story.data(p, W).getBoolean("Sad");
			String[] after = sad ? new String[] {"Праматір мовчить, руїною стоїть. Ну що ж, зате наші хати цілі. Ха! А шкода її, стару.",
					"Дзвона більше нема. Хата моя вночі спить спокійно... а я — ні.", "Ти розбив дзвін. Може, і правильно. Тільки не чекай від мене подяки.",
					"Руїна Праматері — то тепер дорога річ: стара деревина, старий жар. Хочеш, продам тобі мапу до неї? Жартую."}
					: new String[] {"Чула-чула! Праматір тепер мала, як курча. Ха! І дзвонить так ніжно, що моя хата сама до неї бігає в гості.",
							"Сестра з болота розповіла. Дякую. Моя хата вперше за сто років не здригається від дзвону.",
							"Ну, ти й сміливець... Залізти в Праматір! Іди вже до ключника, поки я добра.",
							"Перший Жар знову горить — а це, голубе, дорожче за золото. Ти мені тепер нічого не винен."};
			ForestStory.show(p, w, name, after[v], List.of(ForestStory.bye("Бувай.")));
			return true;
		}
		if (!Quests.isActive(p, Quest.FOUR_SISTERS) && !Quests.isActive(p, Quest.FIRST_STOVE))
			return false;
		if (Quests.isActive(p, Quest.FIRST_STOVE)) {
			String[] confirm = {"П'ята наша? Явдоха? Ха, вона й мене колись жабою обізвала. Іди, іди, вона тебе чекає — тільки хату її не дратуй.",
					"Так, сестра на болоті. Ми не говоримо з нею вже років сорок. Кажуть, у неї човен із дуплистої верби.", "Не люблю я болото. І її не люблю. Але вона знає те, чого не знаємо ми.",
					"Хочеш дрібничку задарма? Її хата — найстаріша з нас усіх. Праматір таких любить найбільше. Поспішай."};
			ForestStory.show(p, w, name, confirm[v], List.of(ForestStory.bye("Дякую.")));
			return true;
		}
		String[] manner = {"Ключ від Пекельної брами? Ха! А може, тобі ще й місяць із неба в торбинку? Не знаю я, де той ключ, і знати не хочу.",
				"Ключ... Ні, не знаю. Ми, сестри, давно не мішаємося в справи брами.",
				"Не лізь туди, де пече. Не знаю я, де ключ, — а якби знала, то й тобі б не сказала, поки цілий.",
				"Інформація, голубе, коштує. Та цього разу й продати нема чого — місця ключа ніхто з нас не знає."};
		CompoundTag d = Story.data(p, W);
		boolean reveal = d.getInt("Asked") >= 1 || v == 1 || v == 3;
		ForestStory.show(p, w, name, manner[v], List.of(new ForestStory.Opt("А хто знає?", () -> {
			if (!reveal) {
				d.putInt("Asked", d.getInt("Asked") + 1);
				ForestStory.show(p, w, name, v == 0 ? "Хто знає? Спитай інших сестер, коли тобі мене мало. Хи-хи." : "Може, котрась із сестер. Я — ні. Іди.",
						List.of(ForestStory.bye("Бувай.")));
				return;
			}
			ServerLevel level = p.serverLevel();
			BlockPos at = Story.anchor(level, SWAMP, p.blockPosition(), 350, 900, b -> b.is(Biomes.SWAMP) || b.is(Biomes.MANGROVE_SWAMP));
			Story.anchorAt(level, PRAMATIR, at.offset(60, 0, 14));
			ForestStory.show(p, w, name, "Хіба що... п'ята сестра. Живе на далекому болоті, нас уникає. Колись лікувала старого ключника — то, певно, знає, куди він подівся. "
					+ "Тільки не ходи до неї з золотом — не візьме. І поспішай: щось її хата неспокійна останнім часом. Далеко — " + Math.round(Story.hdist(p, at)) + " кроків.",
					List.of(ForestStory.bye("Дякую.")));
			Story.finish(p, Quest.FOUR_SISTERS, "W0", 45, "Відьми не знають, де ключ, але згадали п'яту сестру на болоті.");
			Story.step(p, Quest.FIRST_STOVE, 0, at);
		}), ForestStory.bye("Бувай.")));
		return true;
	}

	// ================================================================ W1: болотяна хата

	private static void swampHouse(Builder b, CompoundTag state) {
		BlockState post = Builder.axis(MANGROVE_LOG.defaultBlockState(), Direction.Axis.Y), plank = MANGROVE_PLANKS.defaultBlockState();
		// драговина: темна вода, острівці, очерет; хиткі кладки зі згаслими вогниками
		for (int x = -16; x <= 16; x++)
			for (int z = -16; z <= 16; z++) {
				b.clearNatural(x, 1, 14, z);
				double d = Math.sqrt(x * x + z * z);
				if (d > 16)
					continue;
				boolean isle = Math.floorMod(x * 7 + z * 11, 23) < 3 || d < 5;
				b.set(x, 0, z, !isle && d < 14 ? WATER.defaultBlockState() : MUD.defaultBlockState());
				b.set(x, -1, z, MUD.defaultBlockState());
				if (isle && d >= 5 && (x + z & 1) == 0) {
					b.set(x, 1, z, SUGAR_CANE.defaultBlockState());
					b.set(x, 2, z, SUGAR_CANE.defaultBlockState());
				} else if (!isle && Math.floorMod(x * 5 + z * 3, 17) == 0)
					b.set(x, 1, z, LILY_PAD.defaultBlockState());
			}
		for (int[] c : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}})
			for (int y = -1; y <= 3; y++)
				b.set(c[0], y, c[1], post);
		b.fill(-4, 4, -4, 4, 4, 4, plank);
		for (int x = -3; x <= 3; x++)
			for (int z = -3; z <= 3; z++)
				for (int y = 5; y <= 7; y++)
					if (Math.abs(x) == 3 || Math.abs(z) == 3)
						b.set(x, y, z, Math.abs(x) == 3 && Math.abs(z) == 3 ? post : MANGROVE_PLANKS.defaultBlockState());
		for (int x = -4; x <= 4; x++)
			for (int z = -4; z <= 4; z++)
				b.set(x, 8 + Math.min(4 - Math.abs(x), 3) / 2, z, Math.abs(x) % 2 == 0 ? HAY_BLOCK.defaultBlockState() : MANGROVE_ROOTS.defaultBlockState());
		b.air(0, 5, 3, 0, 6, 3);
		b.set(-3, 6, 0, GLASS_PANE.defaultBlockState());
		b.set(3, 6, 0, GLASS_PANE.defaultBlockState());
		// віконниці зсередини — їх рве на поворотах ходи
		b.set(-2, 6, 0, SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.OPEN, true));
		b.set(2, 6, 0, SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.WEST).setValue(TrapDoorBlock.OPEN, true));
		state.putLongArray("Shutters", new long[] {b.world(-2, 6, 0).asLong(), b.world(2, 6, 0).asLong()});
		state.putLong("Inside", b.world(0, 5, 0).asLong());
		b.set(-2, 5, -2, BREWING_STAND.defaultBlockState());
		b.set(2, 5, -2, CAULDRON.defaultBlockState());
		b.set(0, 5, -2, BARREL.defaultBlockState());
		b.set(1, 7, 1, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		for (int x = -2; x <= 2; x += 2)
			b.set(x, 7, -1, HANGING_ROOTS.defaultBlockState());
		// звивиста кладка до сухого берега, де-не-де провалена; згаслі вогники на тичках
		int[][] path = {{0, 4}, {0, 5}, {1, 6}, {1, 7}, {2, 8}, {2, 9}, {1, 10}, {0, 11}, {-1, 12}, {-1, 13}, {-2, 14}, {-2, 15}};
		for (int i = 0; i < path.length; i++) {
			int x = path[i][0], z = path[i][1];
			if (i == 6)
				continue; // провалена дошка — перестрибнути
			b.set(x, i < 2 ? 4 - i : 1, z, MANGROVE_SLAB.defaultBlockState());
			if (i % 3 == 2) {
				b.set(x + 1, 1, z, MANGROVE_FENCE.defaultBlockState());
				b.set(x + 1, 2, z, CANDLE.defaultBlockState());
			}
		}
		b.set(0, 3, 4, MANGROVE_SLAB.defaultBlockState());
		b.fill(-9, 1, 2, -7, 1, 2, Builder.slab(MANGROVE_SLAB.defaultBlockState(), false));
		for (int x = 5; x <= 8; x++) {
			b.set(x, 1, -7, MANGROVE_FENCE.defaultBlockState());
			b.set(x, 1, -4, MANGROVE_FENCE.defaultBlockState());
		}
		for (int z = -6; z <= -5; z++) {
			b.set(5, 1, z, MANGROVE_FENCE.defaultBlockState());
			b.set(8, 1, z, MANGROVE_FENCE.defaultBlockState());
		}
		b.set(6, 0, -6, MUD.defaultBlockState());
		b.set(6, 1, -5, LILY_PAD.defaultBlockState());
		b.set(-6, 1, -6, CAULDRON.defaultBlockState());
		b.set(-6, 0, -6, MUD.defaultBlockState());
		b.set(-7, 1, -6, CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		b.set(-7, 0, -6, MUD.defaultBlockState());
		Story.actor(b, "swamp_witch", "Болотяна сестра Явдоха", Profession.HERBALIST, true, true, 0, 5, 0);
		state.putBoolean("Free", true);
		state.putString("Hint", "Хата на палях посеред драговини. Кладка хитка, на тичках — згаслі вогники.");
		Treasures.boxAt(b, state, -17, -2, -17, 17, 13, 17);
	}

	// ================================================================ W1: Праматір

	private static void pramatir(Builder b, CompoundTag state) {
		BlockState leg = Builder.axis(STRIPPED_DARK_OAK_LOG.defaultBlockState(), Direction.Axis.Y), wall = DARK_OAK_PLANKS.defaultBlockState(),
				old = SPRUCE_PLANKS.defaultBlockState(), beam = Builder.axis(DARK_OAK_LOG.defaultBlockState(), Direction.Axis.Y), brick = BRICKS.defaultBlockState();
		for (int x = -24; x <= 24; x++)
			for (int z = -24; z <= 24; z++) {
				if (x * x + z * z > 24 * 24)
					continue;
				b.foundation(x, 0, z, DIRT.defaultBlockState());
				b.clearNatural(x, 1, 44, z);
				b.set(x, 0, z, (x * 7 + z * 13 & 7) == 0 ? COARSE_DIRT.defaultBlockState() : GRASS_BLOCK.defaultBlockState());
			}
		// дві довгі курячі ноги з пальцями; коріння-сходи по лівій нозі
		for (int lx : new int[] {-4, 4}) {
			for (int y = 1; y < Y0; y++)
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++)
						if (Math.abs(dx) + Math.abs(dz) <= (y < 6 ? 1 : 2))
							b.set(lx + dx, y, dz, leg);
			for (int t = 1; t <= 4; t++) {
				b.set(lx, 1, -1 - t, Builder.axis(STRIPPED_DARK_OAK_LOG.defaultBlockState(), Direction.Axis.Z));
				b.set(lx - t, 1, 1 + t / 2, Builder.axis(STRIPPED_DARK_OAK_LOG.defaultBlockState(), Direction.Axis.X));
				b.set(lx + t, 1, 1 + t / 2, Builder.axis(STRIPPED_DARK_OAK_LOG.defaultBlockState(), Direction.Axis.X));
			}
		}
		for (int y = 1; y <= Y0; y++)
			b.set(-4, y, 2, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
		for (int y = 1; y <= 6; y++)
			b.set(-4 + (y & 1), y, 3, MANGROVE_ROOTS.defaultBlockState());
		// головне тіло 13×11 — ядро (первісна хатинка) |x|≤4, |z|≤4 зі старої ялини
		for (int x = -6; x <= 6; x++)
			for (int z = -5; z <= 5; z++) {
				b.set(x, Y0, z, wall);
				boolean core = Math.abs(x) <= 4 && Math.abs(z) <= 4;
				for (int y = Y0 + 1; y <= Y0 + 7; y++)
					b.set(x, y, z, Math.abs(x) == 6 || Math.abs(z) == 5 ? (Math.abs(x) == 6 && Math.abs(z) == 5 ? beam : (y + x) % 5 == 0 ? old : wall)
							: core && (Math.abs(x) == 4 || Math.abs(z) == 4) && y <= Y0 + 5 && (x + y) % 3 != 0 ? old : AIR.defaultBlockState());
			}
		b.air(-4, Y0, 2, -4, Y0, 2);
		b.air(-4, Y0 + 1, 3, -3, Y0 + 2, 4);
		b.air(0, Y0 + 1, 4, 0, Y0 + 2, 4);
		b.air(-4, Y0 + 1, 0, -4, Y0 + 2, 0);
		b.air(4, Y0 + 1, 0, 4, Y0 + 2, 0);
		for (int x = -7; x <= 7; x++)
			for (int z = -6; z <= 6; z++) {
				int h = Y0 + 8 + Math.min(6 - Math.abs(z), 5);
				b.set(x, h, z, DARK_OAK_PLANKS.defaultBlockState());
				if (Math.abs(z) < 6 && Math.abs(x) == 7)
					for (int y = Y0 + 8; y < h; y++)
						b.set(x, y, z, wall);
			}
		// дзвіниця на гребені: дзвін, балка, важіль натягу
		int ry = Y0 + 14;
		for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}})
			for (int y = ry; y <= ry + 3; y++)
				b.set(c[0], y, c[1], DARK_OAK_FENCE.defaultBlockState());
		b.fill(-1, ry + 4, -1, 1, ry + 4, 1, DARK_OAK_SLAB.defaultBlockState());
		b.set(0, ry + 3, 0, BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
		b.set(0, ry + 4, 0, DARK_OAK_PLANKS.defaultBlockState());
		state.putLong("Bell", b.world(0, ry + 3, 0).asLong());
		Treasures.recvAt(b, state, 0, ry + 3, 0, 0, "hold:lead");
		b.set(0, ry + 2, -1, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X));
		Treasures.recvGroup(b, state, 0, ry + 2, -1, 1, 1, "hold:lead");
		b.set(1, ry, 0, LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.EAST));
		Treasures.recvGroup(b, state, 1, ry, 0, 2, 2, "use|winch");
		Story.sign(b, -1, ry, 0, Direction.WEST, "мотузку — до", "дзвона й балки,", "тоді важіль");
		for (int y = Y0 + 1; y <= ry; y++)
			b.set(5, y, 0, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
		for (int y = Y0 + 8; y <= ry; y++)
			b.set(6, y, 0, wall);
		b.air(5, Y0 + 8, 0, 5, ry + 1, 0);
		for (int y = Y0 + 8; y <= ry; y++)
			b.set(5, y, 0, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
		// ---- прибудова 1 (захід): дерев'яна, три силові з'єднання під сокиру
		annexShell(b, state, 1, -14, -7, -3, 3, Y0, Y0 + 6, SPRUCE_PLANKS.defaultBlockState());
		b.air(-6, Y0 + 1, 0, -7, Y0 + 2, 0);
		int[][] joints = {{-7, Y0 + 3, -2}, {-7, Y0 + 5, 0}, {-7, Y0 + 3, 2}};
		for (int i = 0; i < 3; i++) {
			b.set(joints[i][0], joints[i][1], joints[i][2], Builder.axis(STRIPPED_DARK_OAK_LOG.defaultBlockState(), Direction.Axis.X));
			Treasures.recvGroup(b, state, joints[i][0], joints[i][1], joints[i][2], 3 + i, 3, "axe");
		}
		Story.sign(b, -8, Y0 + 2, -1, Direction.EAST, "Три зчіпки", "(світла деревина)", "— сокирою");
		b.set(-10, Y0 + 1, -2, FURNACE.defaultBlockState());
		stash(b, -10, Y0 + 1, 2, 6, 2);
		// ---- прибудова 2 (схід): пічна — дві заслінки, третя заклинена
		annexShell(b, state, 2, 7, 14, -3, 3, Y0, Y0 + 6, BIRCH_PLANKS.defaultBlockState());
		b.air(6, Y0 + 1, 0, 7, Y0 + 2, 0);
		b.fill(12, Y0 + 1, -2, 13, Y0 + 5, 2, brick);
		for (int i = 0; i < 2; i++) {
			b.set(11, Y0 + 1, -2 + i * 4, LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.WEST));
			Treasures.recvGroup(b, state, 11, Y0 + 1, -2 + i * 4, 6 + i, 3, "use");
		}
		b.set(11, Y0 + 3, 0, CRACKED_STONE_BRICKS.defaultBlockState());
		Treasures.recvGroup(b, state, 11, Y0 + 3, 0, 8, 3, "pick");
		b.set(11, Y0 + 2, 0, BLACKSTONE.defaultBlockState());
		Treasures.recvGroup(b, state, 11, Y0 + 2, 0, 9, 3, "hold:iron_ingot");
		state.putString("Put9", "minecraft:iron_bars");
		b.set(10, Y0 + 1, 0, LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.WEST));
		Treasures.recvGroup(b, state, 10, Y0 + 1, 0, 10, 3, "use");
		Story.sign(b, 10, Y0 + 3, -2, Direction.WEST, "Заслінки I, II —", "важелі. III заклинило:", "кирка, залізо, важіль");
		stash(b, 8, Y0 + 1, 2, 6, 2);
		// ---- прибудова 3 (південь): димохідна шахта з поривами жару
		annexShell(b, state, 3, -3, 3, 6, 12, Y0, Y0 + 16, OAK_PLANKS.defaultBlockState());
		b.air(0, Y0 + 1, 5, 0, Y0 + 2, 6);
		for (int y = Y0 + 1; y <= Y0 + 12; y++)
			b.set(-2, y, 11, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		b.fill(-2, Y0 + 12, 7, 2, Y0 + 12, 10, SPRUCE_SLAB.defaultBlockState());
		b.air(-2, Y0 + 12, 11, -2, Y0 + 12, 11);
		for (int i = 0; i < 2; i++) {
			b.set(-1 + i * 2, Y0 + 13, 8, LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.NORTH));
			Treasures.recvGroup(b, state, -1 + i * 2, Y0 + 13, 8, 11 + i, 3, "use");
		}
		b.set(2, Y0 + 14, 11, CRACKED_STONE_BRICKS.defaultBlockState());
		Treasures.recvGroup(b, state, 2, Y0 + 14, 11, 13, 3, "use|hold:cobblestone|hold:bricks");
		state.putString("Put13", "minecraft:bricks");
		Story.sign(b, 0, Y0 + 13, 10, Direction.NORTH, "Дві заслінки", "і розбитий", "відвід (ПКМ)");
		state.putIntArray("Shaft", new int[] {b.world(-3, Y0 + 1, 6).getX(), b.world(-3, Y0 + 1, 6).getY(), b.world(-3, Y0 + 1, 6).getZ(), b.world(3, Y0 + 12, 12).getX(),
				b.world(3, Y0 + 12, 12).getY(), b.world(3, Y0 + 12, 12).getZ()});
		// ---- Першопіч у ядрі
		b.fill(-2, Y0 + 1, -4, 2, Y0 + 3, -3, brick);
		b.set(0, Y0 + 1, -3, CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		b.set(0, Y0 + 2, -3, AIR.defaultBlockState());
		b.set(0, Y0 + 2, -2, SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.HALF, Half.TOP));
		Treasures.recvGroup(b, state, 0, Y0 + 2, -2, 14, 14, "use");
		Treasures.addTo(state, "Opens14", b.world(0, Y0 + 2, -2));
		int[][] ash = {{-1, -2}, {1, -2}, {0, -1}};
		for (int i = 0; i < 3; i++) {
			b.set(ash[i][0], Y0 + 1, ash[i][1], GRAY_CONCRETE_POWDER.defaultBlockState());
			Treasures.recvGroup(b, state, ash[i][0], Y0 + 1, ash[i][1], 15 + i, 15, "shovel|use");
		}
		for (int i = 0; i < 2; i++) {
			b.set(i == 0 ? -2 : 2, Y0 + 2, -3, CRACKED_STONE_BRICKS.defaultBlockState());
			Treasures.recvGroup(b, state, i == 0 ? -2 : 2, Y0 + 2, -3, 18 + i, 18, "pick");
		}
		int n = 0;
		for (int x : new int[] {-2, -1, 1, 2})
			for (int y : new int[] {Y0 + 1, Y0 + 3}) {
				b.set(x, y, -3, ORANGE_TERRACOTTA.defaultBlockState());
				Treasures.recvGroup(b, state, x, y, -3, 20 + n, 20, "hold:brick");
				state.putString("Put" + (20 + n), "minecraft:bricks");
				n++;
			}
		for (int i = 0; i < 2; i++) {
			b.set(i == 0 ? -1 : 1, Y0 + 4, -4, BLACKSTONE.defaultBlockState());
			Treasures.recvGroup(b, state, i == 0 ? -1 : 1, Y0 + 4, -4, 28 + i, 28, "hold:iron_ingot");
			state.putString("Put" + (28 + i), "minecraft:iron_bars");
		}
		b.fill(0, Y0 + 4, -4, 0, Y0 + 12, -4, brick);
		state.putLong("Chimney", b.world(0, Y0 + 6, -4).asLong());
		b.set(-3, Y0 + 1, -3, LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.SOUTH));
		Treasures.recvGroup(b, state, -3, Y0 + 1, -3, 30, 30, "use");
		Story.sign(b, 3, Y0 + 2, -3, Direction.SOUTH, "ПЕРШОПІЧ", "дверцята, попіл,", "цегла, залізо, повітря");
		state.putLong("Stove", b.world(0, Y0 + 1, -3).asLong());
		state.putLong("Body", b.world(0, Y0 + 1, 0).asLong());
		// покинута хата, яку Праматір поглине на очах
		for (int x = 12; x <= 16; x++)
			for (int z = -16; z <= -12; z++) {
				b.set(x, 0, z, COBBLESTONE.defaultBlockState());
				for (int y = 1; y <= 4; y++)
					if (x == 12 || x == 16 || z == -16 || z == -12)
						b.set(x, y, z, y == 4 ? OAK_SLAB.defaultBlockState() : (x + z + y) % 4 == 0 ? COBBLESTONE.defaultBlockState() : OAK_PLANKS.defaultBlockState());
				b.set(x, 5, z, OAK_SLAB.defaultBlockState());
			}
		b.air(14, 1, -12, 14, 2, -12);
		b.set(14, 1, -15, FURNACE.defaultBlockState());
		state.putIntArray("Prey", new int[] {b.world(12, 0, -16).getX(), b.world(12, 0, -16).getY(), b.world(12, 0, -16).getZ(), b.world(16, 5, -12).getX(),
				b.world(16, 5, -12).getY(), b.world(16, 5, -12).getZ()});
		// куди «приходить» хата болотяної сестри: та сама хатина на палях край галявини
		for (int[] c : new int[][] {{-20, 10}, {-16, 10}, {-20, 14}, {-16, 14}})
			for (int y = 1; y <= 4; y++)
				b.set(c[0], y, c[1], Builder.axis(MANGROVE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.fill(-21, 5, 9, -15, 5, 15, MANGROVE_PLANKS.defaultBlockState());
		for (int x = -20; x <= -16; x++)
			for (int z = 10; z <= 14; z++)
				for (int y = 6; y <= 8; y++)
					b.set(x, y, z, x == -20 || x == -16 || z == 10 || z == 14 ? MANGROVE_PLANKS.defaultBlockState() : AIR.defaultBlockState());
		b.fill(-21, 9, 9, -15, 9, 15, HAY_BLOCK.defaultBlockState());
		b.air(-18, 6, 10, -18, 7, 10);
		b.set(-20, 7, 12, GLASS_PANE.defaultBlockState());
		for (int y = 1; y <= 5; y++)
			b.set(-18, y, 9, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		state.putLong("Cabin", b.world(-18, 6, 12).asLong());
		state.putLong("Glade", b.world(0, 1, 16).asLong());
		state.putInt("Need", 31);
		state.putString("Quest", "first_stove:4");
		state.putString("Msg", "Першопіч ожила!");
		state.putString("Hint", "Праматір ходячих хатин: велетенська хата на двох курячих ногах, обліплена чужими прибудовами. На гребені — дзвін.");
		state.putBoolean("Free", true);
		Treasures.boxAt(b, state, -25, -2, -25, 25, 44, 25);
	}

	private static void annexShell(Builder b, CompoundTag state, int k, int x1, int x2, int z1, int z2, int y1, int y2, BlockState skin) {
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++)
				for (int y = y1; y <= y2; y++) {
					boolean shell = x == x1 || x == x2 || z == z1 || z == z2 || y == y1 || y == y2;
					b.set(x, y, z, shell ? skin : AIR.defaultBlockState());
					if (shell)
						Treasures.addTo(state, "Annex" + k, b.world(x, y, z));
				}
		int cx = (x1 + x2) / 2, cz = (z1 + z2) / 2;
		for (int y = 1; y < y1; y++) {
			b.set(cx, y, cz, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
			Treasures.addTo(state, "Annex" + k, b.world(cx, y, cz));
		}
		state.putIntArray("AnnexBox" + k, new int[] {b.world(x1, y1, z1).getX(), b.world(x1, y1, z1).getY(), b.world(x1, y1, z1).getZ(), b.world(x2, y2, z2).getX(),
				b.world(x2, y2, z2).getY(), b.world(x2, y2, z2).getZ()});
	}

	/** Бочка з поглинутої хатини: цегла й залізо, щоб гравець не застряг без матеріалу. */
	private static void stash(Builder b, int x, int y, int z, int bricks, int iron) {
		b.set(x, y, z, BARREL.defaultBlockState());
		if (b.level.getBlockEntity(b.world(x, y, z)) instanceof net.minecraft.world.Container c) {
			c.setItem(3, new ItemStack(Items.BRICK, bricks));
			c.setItem(5, new ItemStack(Items.IRON_INGOT, iron));
			c.setItem(7, new ItemStack(Items.COBBLESTONE, 4));
		}
	}

	private static boolean in(int[] box, BlockPos q) {
		return box.length == 6 && q.getX() >= box[0] && q.getY() >= box[1] && q.getZ() >= box[2] && q.getX() <= box[3] && q.getY() <= box[4] && q.getZ() <= box[5];
	}

	private static void pramatirStep(ServerLevel l, CompoundTag s, int step, ServerPlayer p) {
		int got = s.getInt("Got");
		if (step == 0 || step == 1)
			Story.hint(p, step == 0 ? "Мотузку обв'язано довкола дзвона. Тепер — до балки." : "Мотузка на балці. Натягни її важелем.");
		if (step == 2) {
			Story.step(p, Quest.FIRST_STOVE, 5, null);
			ForestStory.show(p, null, "Болотяна сестра (знизу)", "Замовк! Хатини на галявині здригнулися — чари попустили. Можна розбити дзвін зовсім — хатини втечуть, а Праматір "
					+ "згасне, і край. А можна лишити його прив'язаним і спуститися до серця: врятувати її здатні тільки стара Першопіч і звільнення від зайвого тіла.",
					List.of(new ForestStory.Opt("Спуститися до серця", () -> Story.note(p,
							"Три великі прибудови — три колишні хатини: дерев'яна на заході, пічна на сході, димохідна на півдні. Від'єднай кожну — тоді Першопіч у ядрі.")),
							new ForestStory.Opt("Розбити дзвін (кирка по дзвону)", () -> Story.hint(p, "Ударь дзвін киркою — і все скінчиться."))));
		}
		if (step >= 3 && step <= 5 && (got & 0b111000) == 0b111000)
			detach(l, s, p, 1, "Дерев'яна прибудова тріщить і кренеться — тікай назад у коридор!");
		if (step >= 6 && step <= 10 && (got & 0b11111000000) == 0b11111000000) {
			detach(l, s, p, 2, "Заслінку відремонтовано — червоне світло вернулося в головний димохід. Пічна прибудова відходить!");
			if (s.contains("Chimney"))
				l.setBlock(BlockPos.of(s.getLong("Chimney")), SHROOMLIGHT.defaultBlockState(), 3);
		}
		if (step >= 11 && step <= 13 && (got & 0b11100000000000) == 0b11100000000000)
			detach(l, s, p, 3, "Відвід закрито — тяга вщухла. Шахта відходить — спускайся!");
		if (step <= 13 && (got & 0x3FFF) == 0x3FFF) {
			Story.step(p, Quest.FIRST_STOVE, 6, BlockPos.of(s.getLong("Stove")));
			Story.note(p, "Усі три прибудови відпали. У ядрі — первісна маленька кімната й Першопіч: зламана кладка, засмічена топка, погнута заслінка.");
		}
		if (step == 30)
			l.setBlock(BlockPos.of(s.getLong("Stove")), CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
	}

	/** Від'єднання прибудови: за 5 секунд вона відходить і осідає на галявину. Хто не встиг — безпечно в коридор. */
	private static void detach(ServerLevel l, CompoundTag s, ServerPlayer p, int k, String msg) {
		if (s.getBoolean("Detached" + k))
			return;
		s.putBoolean("Detached" + k, true);
		Story.hint(p, msg);
		l.playSound(null, p.blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 2F, .5F);
		StoryTales.later(l, 100, () -> {
			int[] box = s.getIntArray("AnnexBox" + k);
			for (ServerPlayer q : l.players())
				if (in(box, q.blockPosition()) || box.length == 6 && q.getY() > box[1] - 1 && in(box, q.blockPosition().below())) {
					q.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
					BlockPos body = BlockPos.of(s.getLong("Body"));
					q.teleportTo(body.getX() + .5, body.getY(), body.getZ() + .5);
					Story.hint(q, "Підлога пішла з-під ніг — та ти вчепився за одвірок і видерся в коридор.");
				}
			long[] shell = s.getLongArray("Annex" + k);
			for (int i = 0; i < shell.length; i++) {
				BlockPos q = BlockPos.of(shell[i]);
				if (!l.getBlockState(q).isAir()) {
					if (i % 9 == 0)
						l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, l.getBlockState(q)), q.getX() + .5, q.getY() + .5, q.getZ() + .5, 4, .3, .3, .3, .1);
					l.setBlock(q, AIR.defaultBlockState(), 2);
				}
			}
			// уламки осідають на галявину
			if (box.length == 6) {
				int cx = (box[0] + box[3]) / 2, cz = (box[2] + box[5]) / 2;
				for (int i = 0; i < 14; i++) {
					int x = cx + l.random.nextInt(7) - 3, z = cz + l.random.nextInt(7) - 3;
					BlockPos g = new BlockPos(x, Builder.realGround(l, x, z) + 1, z);
					l.setBlock(g, i % 3 == 0 ? Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.X) : i % 3 == 1 ? OAK_PLANKS.defaultBlockState() : OAK_SLAB.defaultBlockState(), 3);
				}
			}
			l.playSound(null, p.blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 2F, .4F);
			SettlementData.get(l).changed();
		});
	}

	private static void watch(ServerPlayer p) {
		if (!Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		int ws = st(p, Quest.FIRST_STOVE);
		CompoundTag d = Story.data(p, W);
		CompoundTag h = Story.anchored(level, SWAMP) ? Story.state(level, SWAMP) : null;
		CompoundTag pr = Story.anchored(level, PRAMATIR) ? Story.state(level, PRAMATIR) : null;
		long t = level.getDayTime() % 24000;
		boolean night = t >= 13000 && t <= 23000;
		// W0→W1: хата болотяної сестри тремтить — наближається ніч Праматері
		if (ws == 0 && h != null && h.contains("At") && Story.hdist(p, BlockPos.of(h.getLong("At"))) < 24 && p.tickCount % 50 == 0) {
			BlockPos at = BlockPos.of(h.getLong("At"));
			level.playSound(null, at.above(4), SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 2F, .4F);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, MANGROVE_PLANKS.defaultBlockState()), at.getX() + .5, at.getY() + 3, at.getZ() + .5, 16, 3, .5, 3, .1);
			if (!d.getBoolean("Tremble")) {
				d.putBoolean("Tremble", true);
				Story.hint(p, "Хата на палях тремтить усіма балками, наче хоче встати й піти...");
			}
		}
		// акт 1: ніч у хатині — хода
		if (ws == 1 && night && h != null && h.contains("Inside")) {
			BlockPos in = BlockPos.of(h.getLong("Inside"));
			if (Story.hdist(p, in) < 3.2 && p.getY() >= in.getY() - .5 && p.getY() < in.getY() + 3) {
				d.putLong("Walk", level.getGameTime());
				d.putInt("Shut", 0);
				Story.step(p, Quest.FIRST_STOVE, 2, null);
				procession(level, in, pr);
				Story.note(p, "Гуп! Хата здригнулася, піднялася на палі — і пішла. Явдоха вчепилася в стіл: «Не я її веду! То Праматір кличе!» Тримай віконниці зачиненими.");
			}
		}
		if (ws == 2 && h != null)
			walk(p, level, d, h, pr);
		// акт 1: виліз нагору тіла
		if (ws == 3 && pr != null) {
			BlockPos body = BlockPos.of(pr.getLong("Body"));
			if (Story.hdist(p, body) < 7 && p.getY() >= body.getY() - 1) {
				Story.step(p, Quest.FIRST_STOVE, 4, pr.contains("Bell") ? BlockPos.of(pr.getLong("Bell")) : null);
				Story.note(p, "Ти всередині Праматері: скрипучі коридори з чужих кімнат, жар від стін. Угорі гуде дзвін — драбина біля східної стіни веде на гребінь. "
						+ "Прив'яжи відьмину мотузку до дзвона й до балки й натягни важелем.");
			}
		}
		// димохідна шахта: пориви гарячого повітря
		if (ws == 5 && pr != null && pr.contains("Shaft") && !pr.getBoolean("Detached3") && in(pr.getIntArray("Shaft"), p.blockPosition())) {
			int c = (int) (level.getGameTime() % 120);
			int[] box = pr.getIntArray("Shaft");
			if (c == 80)
				level.sendParticles(ParticleTypes.SMOKE, (box[0] + box[3]) / 2.0, box[1] + 1, (box[2] + box[5]) / 2.0, 40, 2, .5, 2, .02);
			if (c >= 100 && c < 115 && p.onClimbable()) {
				p.hurt(level.damageSources().hotFloor(), 1F);
				level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 8, .3, .5, .3, .05);
				if (c == 100)
					Story.hint(p, "Порив жару! Перечекай між поривами — дим попереджає.");
			}
		}
		// хата сестри повертається додому, коли все скінчено й ніхто не бачить
		if (ws == 99 && pr != null && pr.contains("Cabin") && !pr.getBoolean("CabinHome") && Story.hdist(p, BlockPos.of(pr.getLong("Cabin"))) > 64) {
			pr.putBoolean("CabinHome", true);
			BlockPos cab = BlockPos.of(pr.getLong("Cabin"));
			for (BlockPos q : BlockPos.betweenClosed(cab.offset(-3, -6, -3), cab.offset(3, 3, 3)))
				if (!level.getBlockState(q).isAir() && !level.getBlockState(q).is(GRASS_BLOCK) && !level.getBlockState(q).is(DIRT))
					level.setBlock(q, AIR.defaultBlockState(), 2);
			for (SettlerEntity x : level.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(cab).inflate(12),
					y -> Story.owns(y) && Story.role(y).equals("swamp_witch2")))
				x.discard();
			SettlementData.get(level).changed();
		}
		// вежа: карниз — обхідний шлях повз місток
		int ks = st(p, Quest.KEY_TOWER);
		CompoundTag tw = Story.anchored(level, TOWER) ? Story.state(level, TOWER) : null;
		if (ks == 1 && tw != null && tw.contains("North") && in(tw.getIntArray("North"), p.blockPosition())) {
			tw.putInt("Got", tw.getInt("Got") | 0b11100);
			Story.step(p, Quest.KEY_TOWER, 2, null);
			Story.hint(p, "Вузьким карнизом — і ти вже біля драбини. Обидва шляхи сходяться тут.");
			SettlementData.get(level).changed();
		}
	}

	/** Справжні хатини виходять із лісу й ідуть на галявину Праматері — видима хода. */
	private static void procession(ServerLevel level, BlockPos from, CompoundTag pr) {
		if (pr == null)
			return;
		BlockPos glade = BlockPos.of(pr.getLong("Glade"));
		HutKind[] kinds = {HutKind.SMALL, HutKind.MEDIUM, HutKind.LARGE};
		for (int i = 0; i < 3; i++) {
			int ox = from.getX() + (i - 1) * 14, oz = from.getZ() - 26 - i * 6;
			BlockPos heart = new BlockPos(ox, Builder.realGround(level, ox, oz) + 1, oz);
			HutKind k = kinds[i];
			String[] tpl = k.templates();
			if (tpl.length == 0 || !level.getFluidState(heart.below()).isEmpty())
				continue;
			if (!HutHeartBlock.build(level, heart, Direction.EAST, k, tpl[i % tpl.length]))
				continue;
			int fi = i;
			StoryTales.later(level, 40 + i * 30, () -> {
				HutEntity hut = HutEntity.wake(level, heart, HutEntity.RELOCATE, null, true);
				if (hut != null) {
					int gx = glade.getX() + (fi - 1) * 10, gz = glade.getZ() + 4;
					hut.guide(new BlockPos(gx, Builder.realGround(level, gx, gz) + 1, gz));
				}
			});
		}
	}

	private static void walk(ServerPlayer p, ServerLevel level, CompoundTag d, CompoundTag h, CompoundTag pr) {
		long t = level.getGameTime() - d.getLong("Walk");
		BlockPos in = BlockPos.of(h.getLong("Inside"));
		if (t % 20 == 0) {
			level.playSound(null, in, t % 40 == 0 ? SoundEvents.WOOD_STEP : SoundEvents.LADDER_STEP, SoundSource.BLOCKS, 1.8F, .5F);
			if (Story.hdist(p, in) < 5) {
				p.push((level.random.nextDouble() - .5) * .18, .05, (level.random.nextDouble() - .5) * .18);
				p.hurtMarked = true;
			}
		}
		long[] sh = h.getLongArray("Shutters");
		if (sh.length == 2 && (t == 240 || t == 560 || t == 880)) {
			BlockPos s = BlockPos.of(sh[(int) (t / 300) % 2]);
			BlockState bs = level.getBlockState(s);
			if (bs.hasProperty(TrapDoorBlock.OPEN)) {
				level.setBlock(s, bs.setValue(TrapDoorBlock.OPEN, false), 3);
				level.playSound(null, s, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 2F, .6F);
				Story.hint(p, "На повороті віконницю рвонуло! Закріпи її (ПКМ) — бо вітер повибиває скло.");
				d.putLong("Loose", s.asLong());
				d.putLong("LooseAt", t);
			}
		}
		if (d.contains("Loose")) {
			BlockPos s = BlockPos.of(d.getLong("Loose"));
			BlockState bs = level.getBlockState(s);
			if (bs.hasProperty(TrapDoorBlock.OPEN) && bs.getValue(TrapDoorBlock.OPEN)) {
				d.remove("Loose");
				d.putInt("Shut", d.getInt("Shut") + 1);
				Story.hint(p, "Віконницю закріплено. Крізь шибку видно: поруч чвалають інші хатини — одноногі, двоногі, штовхаються боками.");
			} else if (t - d.getLong("LooseAt") > 160) {
				d.remove("Loose");
				level.setBlock(s, bs.setValue(TrapDoorBlock.OPEN, true), 3);
				Story.hint(p, "Явдоха сама прибила віконницю: «Тримайся краще, ти ж обіцяв!»");
			}
		}
		if (t == 600)
			Story.hint(p, "За шибкою — інші відьми на своїх ганках: махають руками, кричать, та хатини їх не слухають.");
		if (t >= 1100 && pr != null && pr.contains("Cabin")) {
			BlockPos cab = BlockPos.of(pr.getLong("Cabin"));
			p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
			p.teleportTo(cab.getX() + .5, cab.getY(), cab.getZ() + .5);
			Story.actor(level, "swamp_witch2", "Болотяна сестра Явдоха", Profession.HERBALIST, true, true, cab.east());
			Story.step(p, Quest.FIRST_STOVE, 3, BlockPos.of(pr.getLong("Body")));
			Story.note(p, "Хата стала на краю круглої галявини. Посередині — Праматір: велетенська хата на двох курячих ногах, обліплена десятками чужих прибудов. "
					+ "Дзвін на її гребені гуде, і маленькі хатини завмирають довкола.");
			devour(level, pr, p);
		}
	}

	/** Праматір показово поглинає покинуту хату: дах, стіни, піч — шар за шаром до її тіла. */
	private static void devour(ServerLevel level, CompoundTag pr, ServerPlayer p) {
		int[] b = pr.getIntArray("Prey");
		if (b.length != 6 || pr.getBoolean("Devoured"))
			return;
		pr.putBoolean("Devoured", true);
		BlockPos body = BlockPos.of(pr.getLong("Body"));
		for (int y = b[4]; y >= b[1] + 1; y--) {
			int yy = y;
			StoryTales.later(level, 80 + (b[4] - y) * 30, () -> {
				for (int x = b[0]; x <= b[3]; x++)
					for (int z = b[2]; z <= b[5]; z++) {
						BlockPos q = new BlockPos(x, yy, z);
						BlockState bs = level.getBlockState(q);
						if (bs.isAir())
							continue;
						level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bs), x + .5, yy + .5, z + .5, 3, .2, .2, .2, .05);
						level.setBlock(q, AIR.defaultBlockState(), 2);
					}
				level.sendParticles(ParticleTypes.FLAME, body.getX() + .5, body.getY() + 2, body.getZ() + .5, 20, 3, 2, 3, .02);
				level.playSound(null, body, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 2.5F, .4F);
			});
		}
		StoryTales.later(level, 80 + 6 * 30, () -> {
			Story.note(p, "Праматір від'єднала дах покинутої хати, притягла стіни, приєднала її піч до своєї. Від хати лишився тільки фундамент. "
					+ "А тепер дзвін ударив знову — і хата Явдохи сама ступила до Праматері!");
			for (SettlerEntity x : level.getEntitiesOfClass(SettlerEntity.class, p.getBoundingBox().inflate(12), y -> Story.owns(y) && Story.role(y).equals("swamp_witch2")))
				x.say("Ні! Не дам! Я відведу її вбік — а ти лізь по корінню й по нозі всередину! Дзвін — на гребені!");
			Story.give(p, mittenRope());
		});
	}

	static ItemStack mittenRope() {
		ItemStack s = new ItemStack(Items.LEAD, 2);
		s.setHoverName(net.minecraft.network.chat.Component.literal("Відьмина мотузка"));
		return s;
	}

	private static void brightFinale(ServerPlayer p, ServerLevel l, CompoundTag s) {
		Story.step(p, Quest.FIRST_STOVE, 7, null);
		Story.note(p, "Першопіч загула рівним живим полум'ям. Знизу кричить Явдоха: «Виходь! Швидше!»");
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false));
		BlockPos body = BlockPos.of(s.getLong("Body"));
		BlockPos o = body.below(Y0 + 1);
		// зайве тіло осідає: зовнішні стіни й дах — геть, лишається ядро-хатинка
		for (int k = 0; k < 6; k++) {
			int kk = k;
			StoryTales.later(l, 200 + k * 25, () -> {
				for (int x = -7; x <= 7; x++)
					for (int z = -6; z <= 6; z++)
						for (int y = Y0 + 1 + kk * 3; y <= Y0 + 3 + kk * 3; y++) {
							boolean core = Math.abs(x) <= 4 && Math.abs(z) <= 4 && y <= Y0 + 6;
							BlockPos q = o.offset(x, y, z);
							if (core || l.getBlockState(q).isAir() || l.getBlockState(q).is(LADDER) || l.getBlockState(q).is(BELL))
								continue;
							if ((x + z + y) % 7 == 0)
								l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, l.getBlockState(q)), q.getX() + .5, q.getY() + .5, q.getZ() + .5, 3, .3, .3, .3, .05);
							l.setBlock(q, AIR.defaultBlockState(), 2);
						}
				l.playSound(null, body, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 2.5F, .5F);
			});
		}
		StoryTales.later(l, 380, () -> {
			// новий дах над ядром; дзвін — на землі
			for (int x = -5; x <= 5; x++)
				for (int z = -5; z <= 5; z++)
					l.setBlock(o.offset(x, Y0 + 7 + Math.min(5 - Math.abs(z), 3) / 2, z), SPRUCE_PLANKS.defaultBlockState(), 3);
			if (s.contains("Bell"))
				l.setBlock(BlockPos.of(s.getLong("Bell")), AIR.defaultBlockState(), 3);
			BlockPos g = BlockPos.of(s.getLong("Glade")).south(3);
			BlockPos gg = new BlockPos(g.getX(), Builder.realGround(l, g.getX(), g.getZ()) + 1, g.getZ());
			l.setBlock(gg, BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR), 3);
			l.playSound(null, gg, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.2F, 1.1F);
			for (int i = 0; i < 4; i++)
				StoryTales.later(l, i * 20, () -> l.playSound(null, body, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 3F, .4F));
			Story.note(p, "Праматір скинула зайві дахи, стіни й димарі — вони осіли на галявині. Лишилася мала стара хатина, жива. Вона зробила кілька обережних кроків, "
					+ "сама поклала дзвін на землю й легенько вдарила. І хатини підійшли до неї — самі, без чарів. Поговори з Явдохою.");
		});
	}

	private static void sadFinale(ServerPlayer p, ServerLevel l, CompoundTag s) {
		CompoundTag d = Story.data(p, W);
		d.putBoolean("Sad", true);
		BlockPos bell = BlockPos.of(s.getLong("Bell"));
		l.destroyBlock(bell, false);
		l.playSound(null, bell, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, 2F, .5F);
		s.putBoolean("Solved", true);
		s.putBoolean("Ruin", true);
		BlockPos body = BlockPos.of(s.getLong("Body"));
		if (s.contains("Stove"))
			l.setBlock(BlockPos.of(s.getLong("Stove")), CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), 3);
		for (int i = 0; i < 40; i++) {
			BlockPos q = body.offset(l.random.nextInt(13) - 6, l.random.nextInt(8), l.random.nextInt(11) - 5);
			if (l.getBlockState(q).isAir())
				l.setBlock(q, COBWEB.defaultBlockState(), 3);
		}
		Story.step(p, Quest.FIRST_STOVE, 7, null);
		SettlementData.get(l).changed();
		Story.note(p, "Дзвін розлетівся. Хатини на галявині кинулися врозтіч — вільні. Праматір хитнулася, завмерла... і більше не ворухнулась. Тепер вона — руїна. "
				+ "Хата Явдохи врятована. Поговори з нею.");
	}

	private static void talkSwamp(SettlerEntity w, ServerPlayer p, String role) {
		int st = st(p, Quest.FIRST_STOVE);
		CompoundTag d = Story.data(p, W);
		if (st == 0) {
			Story.say(p, w, "Від сестер? Знаю, чого прийшов — про ключника. Золота не візьму. Та бачиш — хата тремтить. Наближається ніч Праматері: вона кличе нас дзвоном "
					+ "і поїдає. Мою — найстарішу — давно хоче. Мене дзвін підкоряє, а тебе — ні. Допоможи моїй хатині пережити останній поклик — і я покажу тобі обидва місця.",
					List.of(Story.opt("Допоможу", () -> {
						Story.give(p, mittenRope());
						Story.step(p, Quest.FIRST_STOVE, 1, null);
						Story.note(p, "Явдоха дала мотузку. Лишайся в її хатині до ночі — всередині, біля столу.");
					}), Story.bye()));
			return;
		}
		if (st >= 1 && st <= 6) {
			String[] lines = {"", "Сиди тут, до ночі. Як піде — тримайся.", "Держи віконниці! Ох, моя бідна хатка...", "Лізь по корінню на ліву ногу — там драбина!",
					"Мотузку — до дзвона, тоді до балки, і важіль!",
					"Не розбивай її — від'єднай зайве. Дерев'яну рубай у трьох світлих зчіпках, пічну лагодь, у шахті перечікуй пориви.",
					"Першопіч механічна, не чарівна: дверцята, попіл, погані цеглини геть, нові — на місце, залізо на заслінку, тоді повітря. Цеглу й залізо знайдеш і в бочках прибудов."};
			Story.say(p, w, lines[st], List.of(Story.opt("Мотузки бракує", () -> Story.give(p, mittenRope())), Story.bye()));
			return;
		}
		if (st == 7) {
			boolean sad = d.getBoolean("Sad");
			Story.say(p, w, (sad ? "Вона мертва... Але моя хата жива, і всі інші теж. Ти зробив вибір — не мені тебе судити. "
					: "Бачила, бачила з помосту... Вона знову маленька. Стара, рипуча — та жива, і нікого більше не їсть. Дякую тобі. ")
					+ "А тепер — моя обіцянка. Останнього ключника я лікувала на своїй лаві. Він розповів про дві речі: свою вежу на кам'яному уступі, де сховав ключ, "
					+ "і лісове підземелля з брамою. Позначу тобі обидва — окремо.", List.of(Story.opt("Позначити", () -> {
						ServerLevel level = p.serverLevel();
						BlockPos tower = Story.anchor(level, TOWER, w.blockPosition(), 300, 800, b -> b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL));
						BlockPos gate = DeepGate.reveal(level);
						Story.finish(p, Quest.FIRST_STOVE, "W1", 250, sad ? "Дзвін розбито: хатини вільні, Праматір стала руїною." : "Праматір врятовано: Першопіч горить, зайве тіло відпало.");
						Story.step(p, Quest.KEY_TOWER, 0, tower);
						Story.data(p, BurgoCase.KEY).putLong("Gate", gate == null ? 0 : gate.asLong());
						Story.note(p, "Мітка 1 — «Вежа останнього ключника»: " + tower.getX() + " " + tower.getZ() + ". Ключ шукай там.");
						if (gate != null)
							Story.note(p, "Мітка 2 — «Пекельне підземелля»: у лісі, кілька поверхів і брама. " + gate.getX() + " " + gate.getZ() + ".");
					})));
			return;
		}
		Story.say(p, w, Quests.isDone(p, Quest.FIRST_STOVE) ? "Моя хата вдома. Чого ж іще?" : "Болото не любить чужих. Що треба?", List.of(Story.bye()));
	}

	// ================================================================ T: вежа ключника

	private static void tower(Builder b, CompoundTag state) {
		BlockState brick = STONE_BRICKS.defaultBlockState(), deep = DEEPSLATE_BRICKS.defaultBlockState(), floor = POLISHED_ANDESITE.defaultBlockState();
		for (int x = -13; x <= 13; x++)
			for (int z = -9; z <= 14; z++) {
				b.foundation(x, 0, z, STONE.defaultBlockState());
				b.clearNatural(x, 1, 44, z);
				b.set(x, 0, z, (x * 5 + z * 3 & 7) == 0 ? GRAVEL.defaultBlockState() : COARSE_DIRT.defaultBlockState());
			}
		// поховання хранителів і герби ключників
		for (int x = -11; x <= 11; x += 4)
			for (int z = 9; z <= 13; z += 4)
				if (Math.abs(x) > 2) {
					b.set(x, 1, z, COBBLESTONE_WALL.defaultBlockState());
					b.set(x, 2, z, COBBLESTONE_WALL.defaultBlockState());
					b.set(x, 0, z + 1, PODZOL.defaultBlockState());
				}
		b.set(-6, 1, 5, CHISELED_STONE_BRICKS.defaultBlockState());
		Story.sign(b, -6, 2, 5, Direction.SOUTH, "Герб ключників:", "ключ над ключем");
		b.fill(-1, 1, -6, 1, 3, -6, COBBLESTONE.defaultBlockState());
		Story.sign(b, 0, 2, -7, Direction.NORTH, "вхід замуровано");
		// дві поворотні плити: спершу «ключ над ключем» (I), тоді «ключ під ключем» (II)
		b.set(-3, 0, 8, CHISELED_STONE_BRICKS.defaultBlockState());
		b.set(3, 0, 8, CHISELED_STONE_BRICKS.defaultBlockState());
		Story.sign(b, -3, 1, 9, Direction.SOUTH, "Ключ над", "ключем");
		Story.sign(b, 3, 1, 9, Direction.SOUTH, "Ключ під", "ключем");
		Treasures.recvAt(b, state, -3, 0, 8, 0, "use|shift2");
		Treasures.recvAt(b, state, 3, 0, 8, 1, "use|shift2");
		state.putString("Fail", "Плита повернулася назад. Порядок — як на гербі.");
		b.fill(-1, 0, 5, 1, 0, 6, COBBLED_DEEPSLATE.defaultBlockState());
		for (int x = -1; x <= 1; x++)
			for (int z = 5; z <= 6; z++)
				Treasures.addTo(state, "Gates1", b.world(x, 0, z));
		for (int i = 0; i < 7; i++) {
			b.air(-1, -1 - i, 6 - i, 1, 1 - i, 6 - i);
			b.fill(-1, -2 - i, 6 - i, 1, -2 - i, 6 - i, Builder.stairs(STONE_BRICK_STAIRS.defaultBlockState(), Direction.NORTH, false));
		}
		// нижній зал підйомників: провал, лебідка, засув, противага; вузький карниз уздовж східної стіни
		b.fill(-6, -12, -6, 6, -2, 6, deep);
		b.air(-5, -8, -5, 5, -4, 5);
		b.fill(-5, -9, -5, 5, -9, 5, floor);
		b.air(-5, -11, -1, 5, -9, 1);
		b.fill(-5, -12, -1, 5, -12, 1, MAGMA_BLOCK.defaultBlockState());
		state.putLong("Bridge", b.world(0, -9, 0).asLong());
		b.set(-3, -8, 3, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(-3, -7, 3, Builder.axis(SPRUCE_LOG.defaultBlockState(), Direction.Axis.Y));
		b.set(-3, -7, 4, Treasures.leverAt(Direction.SOUTH));
		Story.sign(b, -3, -6, 4, Direction.SOUTH, "Лебідка", "містка");
		Treasures.recvAt(b, state, -3, -7, 4, 2, "use|winch");
		b.set(-1, -8, 3, LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.NORTH));
		Story.sign(b, -1, -7, 4, Direction.SOUTH, "Засув", "секції");
		Treasures.recvAt(b, state, -1, -8, 3, 3, "use|bind");
		b.set(3, -8, 3, IRON_BLOCK.defaultBlockState());
		b.set(3, -7, 3, CHAIN.defaultBlockState());
		b.set(2, -7, 4, Treasures.leverAt(Direction.SOUTH));
		b.set(2, -7, 3, deep);
		Story.sign(b, 3, -6, 4, Direction.SOUTH, "Противага");
		Treasures.recvAt(b, state, 3, -8, 3, 4, "shift2");
		Treasures.recvAt(b, state, 2, -7, 4, 4, "use");
		b.fill(-1, -8, -5, 1, -7, -5, IRON_BARS.defaultBlockState());
		for (int x = -1; x <= 1; x++)
			for (int y = -8; y <= -7; y++)
				Treasures.addTo(state, "Gates4", b.world(x, y, -5));
		// карниз: обвалений, через одну плиту — і щілина в північній стіні до драбини
		for (int z = -1; z <= 1; z++)
			if (z != 0)
				b.set(5, -9, z, STONE_BRICK_SLAB.defaultBlockState());
		b.set(5, -10, 0, AIR.defaultBlockState());
		b.air(4, -8, -6, 1, -7, -6);
		state.putIntArray("North", new int[] {b.world(1, -8, -6).getX(), b.world(1, -8, -6).getY(), b.world(1, -8, -6).getZ(), b.world(4, -7, -6).getX(),
				b.world(4, -7, -6).getY(), b.world(4, -7, -6).getZ()});
		// вежа 11×11
		for (int y = -2; y <= 34; y++)
			for (int x = -5; x <= 5; x++)
				for (int z = -5; z <= 5; z++) {
					boolean edge = Math.abs(x) == 5 || Math.abs(z) == 5;
					if (y < 0 && !edge)
						continue;
					boolean window = edge && y % 9 == 4 && (x == 0 || z == 0);
					b.set(x, y, z, edge ? (window ? GLASS_PANE.defaultBlockState() : (x + y + z) % 7 == 0 ? MOSSY_STONE_BRICKS.defaultBlockState() : brick)
							: y == 0 || y == 10 || y == 27 ? floor : AIR.defaultBlockState());
				}
		for (int x = -6; x <= 6; x++)
			for (int z = -6; z <= 6; z++) {
				int d = Math.max(Math.abs(x), Math.abs(z));
				b.set(x, 35 + (6 - d), z, DEEPSLATE_TILES.defaultBlockState());
			}
		b.air(0, -8, -6, 0, 10, -6);
		b.fill(-1, -8, -7, 1, 10, -7, deep);
		b.fill(-1, -6, -6, -1, 10, -6, deep);
		b.fill(1, -6, -6, 1, 10, -6, deep);
		for (int y = -8; y <= 10; y++)
			b.set(0, y, -6, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
		b.air(0, 11, -5, 0, 12, -5);
		state.putLongArray("Trap", new long[] {b.world(0, 11, -5).asLong(), b.world(0, 12, -5).asLong()});
		// середня зала: шафа хибних ключів, записи трьох хранителів, три засуви
		Story.sign(b, -4, 13, -4, Direction.SOUTH, "I хранитель:", "«Сокіл — крило", "вгору, зубці ▮▯▮▮»");
		Story.sign(b, 0, 13, -4, Direction.SOUTH, "II хранитель:", "«Вовк — пащею", "вліво, ▮▮▯▮»");
		Story.sign(b, 4, 13, -4, Direction.SOUTH, "III хранитель:", "«Дуб — три жолуді,", "▯▮▮▮»");
		int[][] locks = {{4, 12, 0}, {-4, 12, 0}, {0, 12, 4}};
		String[] crest = {"Сокіл", "Вовк", "Дуб"};
		for (int i = 0; i < 3; i++) {
			b.set(locks[i][0], locks[i][1], locks[i][2], CHISELED_DEEPSLATE.defaultBlockState());
			state.putLong("Lock" + i, b.world(locks[i][0], locks[i][1], locks[i][2]).asLong());
			Treasures.recvGroup(b, state, locks[i][0], locks[i][1], locks[i][2], 5 + i, 5, "keylock");
			Direction f = i == 0 ? Direction.WEST : i == 1 ? Direction.EAST : Direction.NORTH;
			b.set(locks[i][0] + f.getStepX(), 13, locks[i][2] + f.getStepZ(), AIR.defaultBlockState());
			Story.sign(b, locks[i][0], 13, locks[i][2], f, "Засув:", crest[i]);
		}
		b.set(3, 11, -3, CHEST.defaultBlockState());
		Treasures.chestAt(b, 3, 11, -3, Direction.WEST, towerKeys());
		Story.sign(b, 3, 12, -3, Direction.WEST, "Шафа ключів.", "Схожі всі —", "дивись насічки");
		for (int y = 11; y <= 27; y++)
			b.set(-3, y, -4, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
		for (int i = 0; i < 3; i++)
			for (int y = 11; y <= 12; y++) {
				b.set(-4 + i, y, -3, IRON_BARS.defaultBlockState());
				Treasures.addTo(state, "Gates" + (5 + i), b.world(-4 + i, y, -3));
			}
		// верхній зал обітниці: стіл із залізною лампою, дух, кована шафа з трьома замками й рукояттю
		b.set(0, 28, -2, SPRUCE_FENCE.defaultBlockState());
		b.set(0, 29, -2, SPRUCE_PRESSURE_PLATE.defaultBlockState());
		b.set(0, 30, -2, LANTERN.defaultBlockState());
		b.set(-1, 28, -3, SPRUCE_STAIRS.defaultBlockState());
		Story.actor(b, "tower_ghost", "Дух ключника Остафій", Profession.GRAVEDIGGER, false, true, 0, 28, -3);
		b.fill(-2, 28, 4, 2, 30, 4, IRON_BLOCK.defaultBlockState());
		for (int i = 0; i < 3; i++) {
			b.set(-1 + i, 29, 4, CHISELED_DEEPSLATE.defaultBlockState());
			state.putLong("Lock" + (3 + i), b.world(-1 + i, 29, 4).asLong());
			Treasures.recvGroup(b, state, -1 + i, 29, 4, 8 + i, 8, "keylock");
			state.putString("Quest" + (8 + i), "key_tower:4");
			state.putString("QuestMsg" + (8 + i), "Шафа не відмикається без дозволу хранителя.");
		}
		Story.sign(b, -1, 30, 3, Direction.NORTH, "Сокіл", "Вовк", "Дуб");
		b.set(2, 29, 3, Treasures.leverAt(Direction.NORTH));
		Treasures.recvGroup(b, state, 2, 29, 3, 11, 11, "use");
		state.putString("Quest11", "key_tower:4");
		state.putInt("Need", 12);
		state.putString("Quest", "key_tower:0");
		state.putBoolean("Free", true);
		state.putString("Msg", "Головна рукоять повернулася. Кована шафа відчинилася — у ній великий ключ з обпаленою рукояттю.");
		state.putString("Hint", "Вежа ключників: нижній вхід замуровано, а на кладовищі — дві плити з гербом.");
		Treasures.boxAt(b, state, -14, -13, -10, 14, 42, 15);
	}

	private static ItemStack[] towerKeys() {
		String[][] k = {{"tower_key_falcon", "Ключ із соколом", "Крило вгору. Насічки ▮▯▮▮"}, {"tower_key_false", "Ключ із соколом", "Крило вниз. Насічки ▮▯▮▮"},
				{"tower_key_false", "Ключ із соколом", "Крило вгору. Насічки ▮▮▯▮"}, {"tower_key_wolf", "Ключ із вовком", "Паща вліво. Насічки ▮▮▯▮"},
				{"tower_key_false", "Ключ із вовком", "Паща вправо. Насічки ▮▮▯▮"}, {"tower_key_false", "Ключ із вовком", "Паща вліво. Насічки ▯▮▮▮"},
				{"tower_key_oak", "Ключ із дубом", "Три жолуді. Насічки ▯▮▮▮"}, {"tower_key_false", "Ключ із дубом", "Два жолуді. Насічки ▯▮▮▮"},
				{"tower_key_false", "Ключ із дубом", "Три жолуді. Насічки ▮▯▮▮"}};
		ItemStack[] out = new ItemStack[k.length];
		for (int i = 0; i < k.length; i++)
			out[i] = Story.token(k[i][0], Items.TRIPWIRE_HOOK, k[i][1], k[i][2]);
		return out;
	}

	private static void bridge(ServerLevel level, CompoundTag s) {
		BlockPos c = BlockPos.of(s.getLong("Bridge"));
		for (int dz = -1; dz <= 1; dz++) {
			level.setBlock(c.offset(0, 0, dz), SPRUCE_PLANKS.defaultBlockState(), 3);
			level.setBlock(c.offset(1, 0, dz), SPRUCE_PLANKS.defaultBlockState(), 3);
		}
		level.playSound(null, c, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5F, .6F);
	}

	private static void talkGhost(SettlerEntity g, ServerPlayer p, String role) {
		int st = st(p, Quest.KEY_TOWER);
		if (st == 99) {
			Story.say(p, g, "Не відчиняй браму заради наживи або забави. І пам'ятай: ключ не поверне тебе додому сам — про шлях назад подумаєш там.", List.of(Story.bye()));
			return;
		}
		if (st < 3) {
			Story.say(p, g, st < 0 ? "Хто тут? Іди геть, смертний. Звичайна цікавість — не причина відмикати Пекло." : "Ти ще не пройшов усіх зал...", List.of(Story.bye()));
			return;
		}
		if (st == 3) {
			if (!BurgoCase.contractKnown(p)) {
				Story.say(p, g, "Навіщо тобі брама? Цікавість? Нажива? Покажи, що маєш справжню причину — я питатиму про факти, не про чутки.", List.of(Story.bye()));
				return;
			}
			Story.say(p, g, "Ти кажеш — договір бургомістра, і оригінал у Пеклі. Що ж, я спитаю тебе тричі. Відповідай із того, що знаєш.", List.of(Story.opt("Питай", () -> question(p, g, 0))));
			return;
		}
		Story.say(p, g, "Відімкни шафу трьома ключами, якими ти відкрив засуви, — і поверни рукоять.", List.of(Story.bye()));
	}

	private static void question(ServerPlayer p, SettlerEntity g, int n) {
		String[][] q = {{"Кого обдурили?", "Місто й справжнього переможця — бургомістра Ничипора", "Писаря, якому недоплатили", "Чорта: йому не віддали душу"},
				{"Як повернули бургомістрові посаду?", "Чорт — погрозами, підкупом і страхом", "Чесним перерахунком голосів", "Указом короля"},
				{"Чому земна справедливість не розірвала угоди?", "Підпис стоїть власноруч, а оригінал — у Пеклі", "Бо суддя куплений", "Бо угода справедлива"}};
		if (n >= 3) {
			Story.step(p, Quest.KEY_TOWER, 4, null);
			Story.say(p, g, "Ти знаєш правду, а не чутки. Відімкни ковану шафу — тими трьома ключами, що відкрили засуви, — і поверни головну рукоять.", List.of(Story.bye()));
			return;
		}
		List<ForestStory.Opt> o = new ArrayList<>();
		int shift = Math.floorMod(p.getUUID().hashCode() + n * 7, 3);
		for (int i = 0; i < 3; i++) {
			int idx = 1 + (i + shift) % 3;
			o.add(Story.opt(q[n][idx], () -> {
				if (idx == 1)
					question(p, g, n + 1);
				else
					Story.say(p, g, "Ні. Перечитай свій журнал доказів і повертайся. Я нікуди не поспішаю.", List.of(Story.opt("Спробувати ще", () -> question(p, g, n)), Story.bye()));
			}));
		}
		Story.say(p, g, q[n][0], o);
	}

	private static void keyGiven(ServerLevel level, CompoundTag site, ServerPlayer p) {
		if (DeepGate.key != null)
			Story.give(p, new ItemStack(DeepGate.key));
		Story.finish(p, Quest.KEY_TOWER, "T", 170, "Дух-ключник віддав ключ від Пекельної брами.");
		BlockPos gate = DeepGate.reveal(level);
		Story.step(p, Quest.HELL_ROAD, 0, gate);
		Story.note(p, "Дух: «Не відчиняй її заради наживи чи забави. І знай: ключ не поверне тебе додому сам — про шлях назад подумаєш там.» Мітку вежі закрито.");
		if (gate != null)
			Story.note(p, "Мітка «Пекельне підземелля» — " + gate.getX() + " " + gate.getZ() + ". Чотири поверхи вниз, а внизу — брама й вартові.");
	}

	// ================================================================ ключ брами — незнищуваний

	@SubscribeEvent
	public static void keyDropped(EntityJoinLevelEvent event) {
		if (event.getEntity() instanceof ItemEntity it && DeepGate.key != null && it.getItem().is(DeepGate.key)) {
			it.setInvulnerable(true);
			it.setUnlimitedLifetime();
		}
	}

	@SubscribeEvent
	public static void keyExpire(ItemExpireEvent event) {
		if (DeepGate.key != null && event.getEntity().getItem().is(DeepGate.key))
			event.setCanceled(true);
	}
}
