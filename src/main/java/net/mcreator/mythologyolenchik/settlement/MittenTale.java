package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.ArrayList;
import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * R. «Рукавичка кам'яного велетня». Кам'яний велетень спить (здалеку — пагорб), поруч — велика вишита рукавиця. Миша із зерниною
 * показує вхід; усередині — казково-масштабований інтер'єр зі складок тканини (кишеня під галявиною). Мешканці з побутовими циклами
 * (виходять по їжу, сплять, сваряться за місце, прибирають); оберіг-шов глушить агресію. Тіснота: новий мешканець — шви рвуться, із
 * даху капає; зашити шви ниткою, залатати дах, пересунути ящик, підв'язати тканину мотузкою. Пробудження: камінь осипається, рука
 * ворушиться, звірі в паніці — вивести тих, хто хоче (миша й жаба не підуть). Велетень прокидається лише тепер і розповідає: рукавиця —
 * не від холоду, а подарунок і пам'ять про людей. Переконати не забирати дім: він переносить рукавицю на суху галявину на кам'яну
 * основу й засинає знову. Бонус — шкіра на робочу рукавицю для грубої роботи.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class MittenTale {
	static final WaysideSites.Site SITE = WaysideSites.Site.GIANT_MITTEN;
	static final int PY = -34;
	static final String[] KINDS = {"mouse", "frog", "hare", "fox", "wolf", "boar"};
	static final String[] NAMES = {"Мишка-шкряботушка", "Жабка-скрекотушка", "Зайчик-побігайчик", "Лисичка-сестричка", "Вовчик-братик", "Кабан-іклан"};
	/** Хто згоден вийти, коли велетень ворушиться (миша й жаба не кинуть оселі). */
	static final boolean[] WILLING = {false, false, true, true, true, true};

	private MittenTale() {
	}

	static void wire() {
		Story.BUILDERS.put(SITE.id, MittenTale::build);
		Story.STEPPED.put(SITE.id, (l, s, step, p) -> {
			if (step == 4) {
				// ящик пересунуто до стіни — звільнилося місце для кабана
				BlockPos from = BlockPos.of(s.getLong("Crate")), to = BlockPos.of(s.getLong("CrateTo"));
				l.setBlock(from, AIR.defaultBlockState(), 3);
				l.setBlock(to, BARREL.defaultBlockState(), 3);
				Story.hint(p, "Ящик посунуто до складки — кабанові є де лягти.");
			}
			if (step == 5) {
				BlockPos q = BlockPos.of(s.getLong("Rope"));
				for (int i = 1; i <= 3; i++)
					l.setBlock(q.above(i), CHAIN.defaultBlockState(), 3);
				Story.hint(p, "Тканину підв'язано мотузкою — стінка більше не випинається.");
			}
			if (step <= 3)
				Story.hint(p, step == 3 ? "Дірку в стелі залатано — більше не капає." : "Шов зашито.");
		});
		Story.SOLVED.put(SITE.id, MittenTale::stirs);
		Story.WATCHERS.add(MittenTale::watch);
		Story.SERVICES.add(new Story.Service() {
			@Override
			public void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, ListTag opts) {
				if (e.profession() == Profession.SHEPHERD && !Quests.isStarted(sp, Quest.MITTEN))
					Services.opt(opts, "Що дивного бачив на пасовиську?", 332);
			}

			@Override
			public boolean action(ServerPlayer sp, SettlerEntity e, int a) {
				if (a != 332)
					return false;
				BlockPos at = Story.anchor(sp.serverLevel(), SITE, sp.blockPosition(), 150, 500,
						b -> b.is(BiomeTags.IS_FOREST) || b.is(net.minecraft.world.level.biome.Biomes.PLAINS) || b.is(net.minecraft.world.level.biome.Biomes.MEADOW));
				Story.step(sp, Quest.MITTEN, 0, at);
				Dialogue.open(sp, e, "Там, де пагорб схожий на сплячого діда, лежить рукавиця — завбільшки з хату. Вишита, як на весілля! А з неї — голоси, писк, рохкання... "
						+ "Ось, " + Math.round(Story.hdist(sp, at)) + " кроків туди. Тільки не буди того пагорба.");
				return true;
			}
		});
	}

	// ================================================================ розміщення: локальні координати → світ (і в будівельнику, і потім)

	private interface Put {
		void at(int x, int y, int z, BlockState s);
	}

	static BlockPos local(CompoundTag s, int x, int y, int z) {
		BlockPos o = BlockPos.of(s.getLong("O")), ux = BlockPos.of(s.getLong("UX")), uz = BlockPos.of(s.getLong("UZ"));
		return o.offset(ux.getX() * x + uz.getX() * z, y, ux.getZ() * x + uz.getZ() * z);
	}

	private static Put live(ServerLevel level, CompoundTag s) {
		return (x, y, z, st) -> level.setBlock(local(s, x, y, z), st, 3);
	}

	// ================================================================ будова: галявина, велетень, рукавиця, нутро

	private static void build(Builder b, CompoundTag state) {
		BlockPos o = b.world(0, 0, 0);
		state.putLong("O", o.asLong());
		state.putLong("UX", b.world(1, 0, 0).subtract(o).asLong());
		state.putLong("UZ", b.world(0, 0, 1).subtract(o).asLong());
		for (int x = -20; x <= 18; x++)
			for (int z = -18; z <= 14; z++) {
				if (x * x / 400.0 + z * z / 324.0 > 1.1)
					continue;
				b.foundation(x, 0, z, (x * 7 + z * 3 & 7) == 0 ? MOSS_BLOCK.defaultBlockState() : GRASS_BLOCK.defaultBlockState());
				b.clearNatural(x, 1, 16, z);
			}
		Put put = b::set;
		giant(put, 0, 0);
		mitten(put, 10, 4, false);
		state.putInt("MX", 10);
		state.putInt("MZ", 4);
		interior(b, state);
		state.putBoolean("Free", true);
		state.putBoolean("AnyOrder", true);
		state.putString("Quest", "mitten:3");
		state.putString("Hint", "Тиха галявина. Пагорб поруч дивно схожий на людину, що лежить на боці... А біля його руки — вишита рукавиця завбільшки з хату.");
		Treasures.boxAt(b, state, -20, PY - 3, -18, 18, 16, 14);
	}

	static boolean giantBlock(BlockState s) {
		return s.is(STONE) || s.is(MOSSY_COBBLESTONE) || s.is(COBBLESTONE) || s.is(MOSS_BLOCK) || s.is(MOSS_CARPET) || s.is(CHISELED_STONE_BRICKS) || s.is(ANDESITE);
	}

	private static void blob(Put put, double cx, double cy, double cz, double rx, double ry, double rz, BlockState a, BlockState b) {
		for (int x = (int) Math.floor(cx - rx); x <= Math.ceil(cx + rx); x++)
			for (int y = Math.max(1, (int) Math.floor(cy - ry)); y <= Math.ceil(cy + ry); y++)
				for (int z = (int) Math.floor(cz - rz); z <= Math.ceil(cz + rz); z++) {
					double e = sq((x - cx) / rx) + sq((y - cy) / ry) + sq((z - cz) / rz);
					if (e <= 1)
						put.at(x, y, z, (x * 5 + y * 3 + z * 7 & 3) == 0 ? b : a);
				}
	}

	private static double sq(double v) {
		return v * v;
	}

	/** Пози велетня: 0 — спить (лежить на боці, порослий мохом), 1 — ворушиться (рука піднята), 2 — сидить, 3 — тягнеться до рукавиці. */
	private static void giant(Put put, int pose, int handTo) {
		BlockState st = STONE.defaultBlockState(), moss = MOSSY_COBBLESTONE.defaultBlockState(), eye = CHISELED_STONE_BRICKS.defaultBlockState(), and = ANDESITE.defaultBlockState();
		if (pose <= 1) {
			blob(put, -16, 2.5, -6, 2.6, 2.4, 2.6, st, moss); // голова
			put.at(-14, 3, -7, eye);
			put.at(-14, 3, -5, eye);
			put.at(-13, 2, -6, and); // ніс
			blob(put, -9, 2, -6, 5, 2.2, 3, st, moss); // тулуб
			blob(put, -1, 1.5, -8, 4, 1.4, 1.4, st, moss); // ноги
			blob(put, -1, 1.5, -4.5, 4, 1.4, 1.4, st, moss);
			// рука тягнеться до рукавиці; пальці
			blob(put, -8, 1.6, -1, 1.4, 1.3, 2.6, st, moss);
			int lift = pose == 1 ? 2 : 0;
			blob(put, -6, 1.5 + lift, 2.5, 1.8, 1.2, 1.6, st, moss);
			for (int f = 0; f < 4; f++)
				for (int i = 0; i < 2; i++)
					put.at(-4 + i, 1 + lift, 1 + f, st);
			put.at(-6, 1 + lift, 4, st);
			// мох і квіти зверху — щоб здалеку було схоже на пагорб
			for (int x = -18; x <= 3; x += 2)
				for (int z = -9; z <= -3; z += 2)
					put.at(x, pose == 0 ? 5 : 4, z, MOSS_CARPET.defaultBlockState());
			return;
		}
		// сидить: ноги вперед, тулуб угору, голова повернута до рукавиці
		blob(put, -3, 1.5, -8, 5, 1.4, 1.4, st, moss);
		blob(put, -3, 1.5, -4, 5, 1.4, 1.4, st, moss);
		blob(put, -9, 6, -6, 2.4, 4.5, 3, st, moss);
		blob(put, -9, 12, -6, 2.4, 2.4, 2.4, st, moss);
		put.at(-7, 12, -7, eye);
		put.at(-7, 12, -5, eye);
		put.at(-6, 11, -6, and);
		blob(put, -9, 6, -10, 1.3, 3.5, 1.3, st, moss); // ліва рука опущена
		if (pose == 3) {
			// права рука простягнута до рукавиці (handTo — локальний x рукавиці)
			for (int x = -8; x <= handTo - 5; x++)
				put.at(x, 7 - Math.max(0, (x + 8) / 4), -2, st);
			blob(put, handTo - 4, 3, -2, 1.6, 1.4, 1.6, st, moss);
		} else
			blob(put, -8, 4, -2, 1.3, 3, 1.3, st, moss);
	}

	private static void clearGiant(ServerLevel level, CompoundTag s) {
		for (int x = -20; x <= 12; x++)
			for (int y = 1; y <= 16; y++)
				for (int z = -12; z <= 6; z++) {
					BlockPos q = local(s, x, y, z);
					if (giantBlock(level.getBlockState(q)))
						level.setBlock(q, AIR.defaultBlockState(), 2);
				}
	}

	static void pose(ServerLevel level, CompoundTag s, int pose, int handTo) {
		clearGiant(level, s);
		giant(live(level, s), pose, handTo);
	}

	/** Рукавиця: шкіряно-повстяна, з вишитим орнаментом на манжеті; вхід — у манжеті із заходу. */
	private static void mitten(Put put, int cx, int cz, boolean base) {
		BlockState body = BROWN_WOOL.defaultBlockState(), felt = BROWN_TERRACOTTA.defaultBlockState(), red = RED_WOOL.defaultBlockState(), white = WHITE_WOOL.defaultBlockState(),
				black = BLACK_WOOL.defaultBlockState();
		if (base)
			for (int x = cx - 6; x <= cx + 6; x++)
				for (int z = cz - 5; z <= cz + 5; z++)
					put.at(x, 0, z, (x + z & 1) == 0 ? SMOOTH_STONE.defaultBlockState() : STONE_BRICKS.defaultBlockState());
		for (int x = cx - 3; x <= cx + 5; x++)
			for (int z = cz - 3; z <= cz + 3; z++)
				for (int y = 1; y <= 5; y++) {
					double e = sq((x - cx - 1) / 4.6) + sq((z - cz) / 3.4) + sq((y - 1.5) / 4.2);
					if (e <= 1)
						put.at(x, y, z, (x + y * 2 + z) % 7 == 0 ? felt : body);
				}
		// великий палець
		blob(put, cx + 1, 2, cz - 4, 1.5, 1.3, 1.2, body, felt);
		// манжета з вишивкою: червоний, чорний, білий ромби
		for (int z = cz - 3; z <= cz + 3; z++)
			for (int y = 1; y <= 4; y++)
				put.at(cx - 4, y, z, (y + z) % 3 == 0 ? white : (y & 1) == 0 ? red : black);
		// вхід
		put.at(cx - 4, 1, cz, AIR.defaultBlockState());
		put.at(cx - 4, 2, cz, AIR.defaultBlockState());
		put.at(cx - 3, 1, cz, AIR.defaultBlockState());
		put.at(cx - 3, 2, cz, AIR.defaultBlockState());
	}

	private static void clearMitten(ServerLevel level, CompoundTag s, int cx, int cz) {
		for (int x = cx - 5; x <= cx + 6; x++)
			for (int y = 1; y <= 6; y++)
				for (int z = cz - 6; z <= cz + 4; z++) {
					BlockPos q = local(s, x, y, z);
					BlockState st = level.getBlockState(q);
					if (st.is(BROWN_WOOL) || st.is(BROWN_TERRACOTTA) || st.is(RED_WOOL) || st.is(WHITE_WOOL) || st.is(BLACK_WOOL))
						level.setBlock(q, AIR.defaultBlockState(), 2);
				}
	}

	/** Нутро: складки тканини, кутки мешканців; шви, що рвуться; стеля, що протікає. */
	private static void interior(Builder b, CompoundTag state) {
		BlockState brown = BROWN_WOOL.defaultBlockState(), red = RED_WOOL.defaultBlockState(), white = WHITE_WOOL.defaultBlockState(), felt = BROWN_TERRACOTTA.defaultBlockState();
		int y0 = PY;
		for (int x = -11; x <= 11; x++)
			for (int z = -8; z <= 8; z++)
				for (int y = y0 - 1; y <= y0 + 9; y++) {
					double r = sq(x / 11.5) + sq(z / 8.5) + sq((y - y0 - 2) / 8.0);
					boolean shell = y == y0 - 1 || y == y0 || r >= .92 || Math.abs(x) == 11 || Math.abs(z) == 8;
					b.set(x, y, z, shell ? (y == y0 ? (x + z & 1) == 0 ? felt : brown : (x * 3 + y + z) % 9 == 0 ? red : brown) : AIR.defaultBlockState());
				}
		// вишиті смуги на стінах
		for (int x = -9; x <= 9; x += 3)
			b.set(x, y0 + 3, 7, red);
		// вхід/вихід — у манжеті
		state.putLong("InEntry", b.world(-8, y0 + 1, 0).asLong());
		state.putLong("InExit", b.world(-10, y0 + 1, 0).asLong());
		b.set(-11, y0 + 1, 0, AIR.defaultBlockState());
		b.set(-11, y0 + 2, 0, AIR.defaultBlockState());
		b.set(-12, y0 + 1, 0, white);
		b.set(-12, y0 + 2, 0, white);
		// кутки
		int[][] homes = {{-7, -6}, {-6, 6}, {-1, -6}, {4, 6}, {7, -5}, {8, 2}};
		for (int i = 0; i < 6; i++) {
			int x = homes[i][0], z = homes[i][1];
			state.putLong("Home" + i, b.world(x, y0 + 1, z).asLong());
			switch (i) {
				case 0 -> {
					b.set(x + 1, y0 + 1, z, HAY_BLOCK.defaultBlockState());
					b.set(x, y0 + 1, z + 1, BROWN_CARPET.defaultBlockState());
				}
				case 1 -> {
					b.set(x, y0, z, WATER.defaultBlockState());
					b.set(x + 1, y0, z, WATER.defaultBlockState());
					b.set(x, y0 + 1, z + 1, LILY_PAD.defaultBlockState());
				}
				case 2 -> b.set(x + 1, y0 + 1, z, HAY_BLOCK.defaultBlockState());
				case 3 -> {
					b.set(x, y0 + 1, z + 1, RED_CARPET.defaultBlockState());
					b.set(x + 1, y0 + 1, z + 1, RED_CARPET.defaultBlockState());
				}
				case 4 -> b.set(x + 1, y0 + 1, z, Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
				default -> b.set(x + 1, y0 + 1, z, COMPOSTER.defaultBlockState());
			}
		}
		b.set(0, y0 + 1, 0, CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
		b.set(0, y0 + 8, 0, LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
		b.set(0, y0 + 9, 0, CHAIN.defaultBlockState());
		b.set(-5, y0 + 1, -2, BARREL.defaultBlockState());
		// оберіг-шов: старий вишитий знак над входом
		Story.sign(b, -10, y0 + 3, -1, Direction.EAST, "старий шов-", "оберіг:", "тут ніхто", "нікого не скривдить");
		// ===== тіснота: три шви (нитка), дірка в стелі (латка), ящик (пересунути), стінка (мотузка)
		int[][] seams = {{-3, 7}, {6, -7}, {10, 0}};
		for (int i = 0; i < 3; i++) {
			int x = seams[i][0], z = seams[i][1];
			BlockPos w = b.world(x, y0 + 2, z);
			state.putLong("Seam" + i, w.asLong());
			b.set(x, y0 + 2, z, white);
			Treasures.recvAt(b, state, x, y0 + 2, z, i, "hold:string");
			state.putString("Put" + i, "minecraft:white_wool");
		}
		// провисла складка стелі — до неї можна дотягнутися
		for (int y = y0 + 6; y <= y0 + 9; y++)
			b.set(2, y, -1, brown);
		state.putLong("Roof", b.world(2, y0 + 5, -1).asLong());
		b.set(2, y0 + 5, -1, brown);
		Treasures.recvAt(b, state, 2, y0 + 5, -1, 3, "hold:string|hold:brown_wool|hold:white_wool|hold:leather");
		state.putString("Put3", "minecraft:brown_wool");
		b.set(6, y0 + 1, 3, BARREL.defaultBlockState());
		state.putLong("Crate", b.world(6, y0 + 1, 3).asLong());
		state.putLong("CrateTo", b.world(9, y0 + 1, 5).asLong());
		Treasures.recvAt(b, state, 6, y0 + 1, 3, 4, "use|shift2|wedge");
		b.set(-2, y0 + 1, -7, SPRUCE_FENCE.defaultBlockState());
		state.putLong("Rope", b.world(-2, y0 + 1, -7).asLong());
		Treasures.recvAt(b, state, -2, y0 + 1, -7, 5, "line|bind|use");
		state.putInt("Need", 6);
	}

	// ================================================================ мешканці: тіла, побут, оберіг

	static int kind(Entity e) {
		String k = StoryTales.tale(e).getString("Res");
		for (int i = 0; i < KINDS.length; i++)
			if (KINDS[i].equals(k))
				return i;
		return -1;
	}

	private static Mob spawnResident(ServerLevel level, CompoundTag s, int i, BlockPos at) {
		Vec3 v = Vec3.atBottomCenterOf(at);
		Mob m = switch (i) {
			case 0 -> {
				Rabbit r = StoryTales.spawnTale(level, EntityType.RABBIT, "mitten", NAMES[i], v);
				if (r != null) {
					r.setAge(-24000);
					r.setVariant(Rabbit.Variant.SALT);
				}
				yield r;
			}
			case 1 -> {
				Frog f = StoryTales.spawnTale(level, EntityType.FROG, "mitten", NAMES[i], v);
				if (f != null)
					f.setNoAi(true);
				yield f;
			}
			case 2 -> {
				Rabbit r = StoryTales.spawnTale(level, EntityType.RABBIT, "mitten", NAMES[i], v);
				if (r != null)
					r.setVariant(Rabbit.Variant.BROWN);
				yield r;
			}
			case 3 -> StoryTales.spawnTale(level, EntityType.FOX, "mitten", NAMES[i], v);
			case 4 -> StoryTales.spawnTale(level, EntityType.WOLF, "mitten", NAMES[i], v);
			default -> StoryTales.spawnTale(level, EntityType.PIG, "mitten", NAMES[i], v);
		};
		if (m == null)
			return null;
		m.setCustomNameVisible(true);
		StoryTales.tale(m).putString("Res", KINDS[i]);
		s.putUUID("R" + i, m.getUUID());
		SettlementData.get(level).changed();
		return m;
	}

	static Mob resident(ServerLevel level, CompoundTag s, int i) {
		return s.hasUUID("R" + i) && level.getEntity(s.getUUID("R" + i)) instanceof Mob m && m.isAlive() ? m : null;
	}

	/** Оберіг: усередині рукавиці ніхто нікого не кривдить; і тіла казки невразливі. */
	@SubscribeEvent
	public static void ward(LivingChangeTargetEvent event) {
		if (StoryTales.isTale(event.getEntity(), "mitten") || event.getNewTarget() != null && StoryTales.isTale(event.getNewTarget(), "mitten"))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void noHurt(LivingHurtEvent event) {
		if (StoryTales.isTale(event.getEntity(), "mitten"))
			event.setCanceled(true);
	}

	private static final String[][] QUARRELS = {{"Вовчик-братик", "Посунься, кабане! Твоє рило на моєму хвості!"}, {"Кабан-іклан", "Сам посунься — я тут з осені грію!"},
			{"Лисичка-сестричка", "Хто з'їв мою моркву? Зайчику?"}, {"Зайчик-побігайчик", "Не я! То миша! Вона все тягне в нірку!"},
			{"Мишка-шкряботушка", "Я не тягну — я прибираю!"}, {"Жабка-скрекотушка", "Ква! Тихіше, бо оберіг почує!"}};

	/** Побут: уночі сплять, удень по черзі виходять по їжу, прибирають, сваряться за місце. */
	private static void life(ServerLevel level, CompoundTag s, ServerPlayer near) {
		long now = level.getGameTime();
		if (now - s.getLong("Life") < 40)
			return;
		s.putLong("Life", now);
		boolean night = StoryTales.night(level);
		int st = Quests.isActive(near, Quest.MITTEN) ? Quests.step(near, Quest.MITTEN) : Quests.isDone(near, Quest.MITTEN) ? 99 : -1;
		boolean panic = st == 4;
		int count = s.getBoolean("Boar") ? 6 : 5;
		BlockPos cuff = cuffOut(s), inExit = BlockPos.of(s.getLong("InExit"));
		for (int i = 0; i < count; i++) {
			Mob m = resident(level, s, i);
			if (m == null)
				continue;
			if (i == 0)
				((Rabbit) m).setAge(-24000);
			CompoundTag t = StoryTales.tale(m);
			BlockPos home = BlockPos.of(s.getLong("Home" + i));
			if (t.getBoolean("Lead")) {
				lead(level, s, m, i, near);
				continue;
			}
			if (t.getBoolean("Rescued") && st == 4)
				continue;
			if (panic) {
				// паніка: кидаються по рукавиці
				if (level.random.nextInt(3) == 0)
					m.getNavigation().moveTo(home.getX() + level.random.nextInt(9) - 4, home.getY(), home.getZ() + level.random.nextInt(9) - 4, 1.4);
				if (level.random.nextInt(12) == 0)
					level.playSound(null, m.blockPosition(), i == 4 ? SoundEvents.WOLF_WHINE : i == 5 ? SoundEvents.PIG_HURT : SoundEvents.RABBIT_HURT, SoundSource.NEUTRAL, .6F, 1.2F);
				continue;
			}
			String act = t.getString("Act");
			long until = t.getLong("Until");
			if (now >= until || act.isEmpty()) {
				// вибір нового заняття
				int r = level.random.nextInt(10);
				act = night ? "sleep" : i != 1 && r < 3 && !anyoneOut(level, s, count) ? "food" : r < 5 ? "tidy" : r < 7 ? "quarrel" : "rest";
				t.putString("Act", act);
				t.putLong("Until", now + (act.equals("food") ? 1400 : 400 + level.random.nextInt(400)));
				t.remove("Phase");
			}
			sitting(m, act.equals("sleep") || act.equals("rest"));
			switch (act) {
				case "sleep", "rest" -> {
					if (m.blockPosition().distSqr(home) > 2 && !t.getBoolean("Out"))
						m.getNavigation().moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, .8);
				}
				case "tidy" -> {
					if (m.getNavigation().isDone()) {
						BlockPos q = home.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2);
						m.getNavigation().moveTo(q.getX() + .5, q.getY(), q.getZ() + .5, .7);
						if (level.random.nextInt(4) == 0)
							level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, HAY_BLOCK.defaultBlockState()), m.getX(), m.getY() + .3, m.getZ(), 3, .3, .1, .3, 0);
					}
				}
				case "quarrel" -> {
					Mob other = resident(level, s, (i + 1 + level.random.nextInt(count - 1)) % count);
					if (other != null && !StoryTales.tale(other).getBoolean("Out")) {
						if (m.distanceTo(other) > 2.5)
							m.getNavigation().moveTo(other, .9);
						else if (level.random.nextInt(4) == 0 && near != null && near.distanceTo(m) < 14) {
							String[] q = QUARRELS[level.random.nextInt(QUARRELS.length)];
							Story.hint(near, q[0] + ": «" + q[1] + "»");
						}
					}
				}
				case "food" -> food(level, s, m, t, home, cuff, inExit, now);
				default -> {
				}
			}
		}
	}

	private static void sitting(Mob m, boolean sit) {
		if (m instanceof Fox f)
			f.setSitting(sit);
		else if (m instanceof Wolf w)
			w.setInSittingPose(sit);
	}

	private static boolean anyoneOut(ServerLevel level, CompoundTag s, int count) {
		for (int i = 0; i < count; i++) {
			Mob m = resident(level, s, i);
			if (m != null && "food".equals(StoryTales.tale(m).getString("Act")))
				return true;
		}
		return false;
	}

	/** Вихід по їжу: до манжети, назовні (поза поглядом), походити галявиною, повернутися. */
	private static void food(ServerLevel level, CompoundTag s, Mob m, CompoundTag t, BlockPos home, BlockPos cuff, BlockPos inExit, long now) {
		int phase = t.getInt("Phase");
		switch (phase) {
			case 0 -> {
				m.getNavigation().moveTo(inExit.getX() + .5, inExit.getY(), inExit.getZ() + .5, .9);
				if (m.blockPosition().distSqr(inExit) < 3 && !StoryTales.seenByAnyone(level, Vec3.atBottomCenterOf(cuff))) {
					m.teleportTo(cuff.getX() + .5, cuff.getY(), cuff.getZ() + .5);
					t.putBoolean("Out", true);
					t.putInt("Phase", 1);
					t.putLong("PhaseAt", now);
				}
			}
			case 1 -> {
				if (m.getNavigation().isDone()) {
					BlockPos q = cuff.offset(level.random.nextInt(17) - 8, 0, level.random.nextInt(17) - 8);
					q = new BlockPos(q.getX(), Builder.realGround(level, q.getX(), q.getZ()) + 1, q.getZ());
					m.getNavigation().moveTo(q.getX() + .5, q.getY(), q.getZ() + .5, .8);
					if (level.random.nextInt(3) == 0)
						level.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + .5, m.getZ(), 3, .2, .2, .2, 0);
				}
				if (now - t.getLong("PhaseAt") > 700)
					t.putInt("Phase", 2);
			}
			default -> {
				m.getNavigation().moveTo(cuff.getX() + .5, cuff.getY(), cuff.getZ() + .5, .9);
				if (m.blockPosition().distSqr(cuff) < 3 && !StoryTales.seenByAnyone(level, Vec3.atBottomCenterOf(inExit))) {
					m.teleportTo(inExit.getX() + .5, inExit.getY(), inExit.getZ() + .5);
					t.remove("Out");
					t.putString("Act", "rest");
					t.putLong("Until", now + 300);
					if (!m.getMainHandItem().isEmpty() || level.random.nextBoolean())
						level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, HAY_BLOCK.defaultBlockState()), home.getX() + .5, home.getY() + .3, home.getZ() + .5, 6, .3, .1, .3, 0);
				}
			}
		}
	}

	static BlockPos cuffOut(CompoundTag s) {
		return local(s, s.getInt("MX") - 7, 1, s.getInt("MZ"));
	}

	static BlockPos cuffIn(CompoundTag s) {
		return local(s, s.getInt("MX") - 4, 1, s.getInt("MZ"));
	}

	// ================================================================ сюжет

	private static void watch(ServerPlayer p) {
		if (!Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag s = Story.anchored(level, SITE) ? Story.state(level, SITE) : null;
		if (s == null || !s.contains("O"))
			return;
		BlockPos center = local(s, 0, 0, 0);
		boolean in = "mitten".equals(StoryTales.pocket(p));
		if (!in && Story.hdist(p, center) > 60)
			return;
		int st = Quests.isActive(p, Quest.MITTEN) ? Quests.step(p, Quest.MITTEN) : Quests.isDone(p, Quest.MITTEN) ? 99 : -1;
		// мешканці з'являються, щойно рукавиця «ожила» для гравця
		if (st >= 1 && !s.getBoolean("Residents")) {
			s.putBoolean("Residents", true);
			for (int i = 0; i < 5; i++)
				spawnResident(level, s, i, BlockPos.of(s.getLong("Home" + i)));
		}
		if (s.getBoolean("Residents") && p.tickCount % 20 == 0)
			life(level, s, p);
		// крок 0: миша з зерниною йде до манжети
		if (st == 0 && Story.hdist(p, center) < 34 && !s.hasUUID("Mouse")) {
			BlockPos from = StoryTales.hiddenSpot(level, cuffOut(s), 10, 16, 1);
			if (from != null) {
				Rabbit mouse = StoryTales.spawnTale(level, EntityType.RABBIT, "mitten_scout", "Мишка-шкряботушка", Vec3.atBottomCenterOf(from));
				if (mouse != null) {
					mouse.setAge(-24000);
					mouse.setVariant(Rabbit.Variant.SALT);
					mouse.setCustomNameVisible(true);
					s.putUUID("Mouse", mouse.getUUID());
					Story.step(p, Quest.MITTEN, 1, cuffOut(s));
					Story.hint(p, "Повз тебе прошмигнула миша з зерниною в зубах. Простеж, куди вона біжить...");
				}
			}
		}
		if (s.hasUUID("Mouse") && level.getEntity(s.getUUID("Mouse")) instanceof Rabbit mouse) {
			BlockPos cuff = cuffIn(s);
			if (p.tickCount % 10 == 0)
				mouse.getNavigation().moveTo(cuff.getX() + .5, cuff.getY(), cuff.getZ() + .5, .6);
			if (mouse.tickCount % 30 == 0)
				level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, HAY_BLOCK.defaultBlockState()), mouse.getX(), mouse.getY() + .3, mouse.getZ(), 1, 0, 0, 0, 0);
			if (mouse.blockPosition().distSqr(cuff) < 3 || mouse.tickCount > 1200) {
				mouse.discard();
				s.remove("Mouse");
				Story.hint(p, "Миша пірнула в манжету рукавиці. Зсередини — писк, рохкання, сварка...");
			}
		}
		// вхід у рукавицю й вихід із неї
		if (!in && st >= 1 && st != 5 && p.blockPosition().distSqr(cuffIn(s)) <= 2 && p.tickCount - p.getPersistentData().getInt("MOMittenOut") > 40) {
			StoryTales.enter(p, "mitten", BlockPos.of(s.getLong("InEntry")), cuffOut(s));
			if (st == 1) {
				Story.step(p, Quest.MITTEN, 2, null);
				Story.note(p, "Усередині — простора світлиця зі складок тканини, тепла й обжита. Тут живуть звірі — і ніхто нікого не їсть. Познайомся з мешканцями (ПКМ).");
			}
		}
		if (in && p.blockPosition().distSqr(BlockPos.of(s.getLong("InExit"))) <= 1) {
			StoryTales.leave(p, cuffOut(s));
			p.getPersistentData().putInt("MOMittenOut", p.tickCount);
		}
		// крок 3: тіснота — дощ капає крізь дірку
		if (st == 3 && in && (s.getInt("Got") & 8) == 0 && p.tickCount % 10 == 0) {
			BlockPos roof = BlockPos.of(s.getLong("Roof"));
			level.sendParticles(ParticleTypes.DRIPPING_WATER, roof.getX() + .5, roof.getY() - .1, roof.getZ() + .5, 2, .2, 0, .2, 0);
			if (p.tickCount % 80 == 0)
				level.sendParticles(ParticleTypes.SPLASH, roof.getX() + .5, roof.getY() - 4, roof.getZ() + .5, 6, .3, 0, .3, 0);
		}
		// крок 4: пробудження — камінь осипається, рука ворушиться; вивести тих, хто згоден
		if (st == 4)
			stirring(p, level, s, in);
		// крок 5: велетень сидить і говорить
		if (st == 5 && !in && Story.hdist(p, local(s, -9, 0, -6)) < 16 && p.tickCount % 100 == 0 && !s.getBoolean("Talking"))
			speak(p, level, s, 0);
	}

	@SubscribeEvent
	public static void meet(PlayerInteractEvent.EntityInteract event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !StoryTales.isTale(event.getTarget(), "mitten"))
			return;
		event.setCanceled(true);
		ServerLevel level = p.serverLevel();
		CompoundTag s = Story.state(level, SITE);
		Entity e = event.getTarget();
		int i = kind(e);
		if (s == null || i < 0)
			return;
		int st = Quests.isActive(p, Quest.MITTEN) ? Quests.step(p, Quest.MITTEN) : Quests.isDone(p, Quest.MITTEN) ? 99 : -1;
		if (st == 4) {
			if (!WILLING[i]) {
				ForestStory.show(p, e, NAMES[i], i == 0 ? "Не піду! Тут моя нірка, мої зернятка. Хай хоч гори трясуться." : "Ква! Я з болота сюди ледве перебралася — нікуди не піду!",
						List.of(ForestStory.bye("Тримайтеся тоді")));
				return;
			}
			ForestStory.show(p, e, NAMES[i], "Земля трясеться! Велетень прокидається! Куди ж нам?", List.of(new ForestStory.Opt("За мною, до манжети!", () -> {
				StoryTales.tale(e).putBoolean("Lead", true);
				StoryTales.tale(e).putUUID("By", p.getUUID());
			}), ForestStory.bye("Чекай тут")));
			return;
		}
		String[] intro = {"Я — Мишка-шкряботушка, перша тут оселилася! Знайшла рукавичку в траві — а тут тепло, сухо... Прибираю, зернятка ношу.",
				"Ква! Я — Жабка-скрекотушка. Попросилася до мишки — пустила. У мене тут калюжка своя, бачиш?",
				"А я Зайчик-побігайчик! Бігав-бігав, змерз — і сюди. Тільки лисиці не кажи, що я її моркву... ой.",
				"Лисичка-сестричка я. Знаю-знаю, що ти думаєш. Та тут старий шов-оберіг: хто в рукавичці, той нікого не скривдить. Навіть я.",
				"Вовчик-братик. Не бійся. Тут я лише сусід. Надворі — інша розмова, а тут — шов.",
				"Рох! Кабан-іклан! Пустіть, кажу, бо дощ! Ну й що, що тісно, — я потихеньку..."};
		String text = intro[i];
		if (st == 99)
			text = i == 0 ? "Камінь під нами твердий, рукавичка суха. Велетень, кажуть, хропе — і нам не заважає." : NAMES[i] + " задоволено мружиться.";
		ForestStory.show(p, e, NAMES[i], text, List.of(ForestStory.bye("Приємно познайомитися")));
		if (st == 2) {
			CompoundTag d = Story.data(p, "MOMitten");
			d.putInt("Met", d.getInt("Met") | 1 << i);
			int met = Integer.bitCount(d.getInt("Met"));
			if (met >= 5)
				crowding(p, level, s);
			else
				Story.hint(p, "Знайомство з мешканцями: " + met + "/5");
		}
	}

	/** Прибуває кабан: рукавиця натягується, шви рвуться, дах протікає. */
	private static void crowding(ServerPlayer p, ServerLevel level, CompoundTag s) {
		Story.step(p, Quest.MITTEN, 3, null);
		if (!s.getBoolean("Boar")) {
			s.putBoolean("Boar", true);
			spawnResident(level, s, 5, BlockPos.of(s.getLong("InEntry")));
		}
		for (int i = 0; i < 3; i++)
			level.setBlock(BlockPos.of(s.getLong("Seam" + i)), COBWEB.defaultBlockState(), 3);
		level.setBlock(BlockPos.of(s.getLong("Roof")), COBWEB.defaultBlockState(), 3);
		level.playSound(null, p.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.5F, .5F);
		Story.note(p, "«Рох! Пустіть!» — у манжету протиснувся кабан. Рукавиця натяглася, як барабан: тріснули три шви, у стелі — дірка, крізь яку капає дощ. "
				+ "Ящик заважає кабанові лягти, а стінка випинається. Зашивай шви ниткою, залатай дірку, посунь ящик і підв'яжи тканину мотузкою.");
	}

	/** Усе полагоджено — і саме тоді земля здригається: велетень ворушиться. */
	private static void stirs(ServerLevel level, CompoundTag s, ServerPlayer p) {
		Story.step(p, Quest.MITTEN, 4, null);
		pose(level, s, 1, 0);
		Story.note(p, "Тиша, тепло... і раптом рукавиця гойднулася. Надворі сиплеться камінь — рука «пагорба» ворушиться! Звірі в паніці. Виведи тих, хто захоче піти (ПКМ по звіру).");
	}

	private static void stirring(ServerPlayer p, ServerLevel level, CompoundTag s, boolean in) {
		if (p.tickCount % 30 == 0) {
			BlockPos q = local(s, -16 + level.random.nextInt(20), 2 + level.random.nextInt(3), -8 + level.random.nextInt(7));
			if (giantBlock(level.getBlockState(q))) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(q)), q.getX() + .5, q.getY() + .5, q.getZ() + .5, 20, .5, .3, .5, .1);
				level.playSound(null, q, SoundEvents.GRAVEL_FALL, SoundSource.BLOCKS, 1.2F, .5F);
				if (level.getBlockState(q).is(MOSS_CARPET))
					level.setBlock(q, AIR.defaultBlockState(), 3);
			}
			if (in) {
				p.setDeltaMovement(p.getDeltaMovement().add((level.random.nextDouble() - .5) * .25, 0, (level.random.nextDouble() - .5) * .25));
				p.hurtMarked = true;
			}
		}
		if (p.tickCount % 240 == 0)
			pose(level, s, level.random.nextBoolean() ? 1 : 0, 0);
		// скільки вже виведено
		int out = 0;
		for (int i = 0; i < 6; i++) {
			Mob m = resident(level, s, i);
			if (m != null && WILLING[i] && StoryTales.tale(m).getBoolean("Rescued"))
				out++;
		}
		if (out >= 4 && !in && !s.getBoolean("Awake")) {
			s.putBoolean("Awake", true);
			Story.hint(p, "Камінь застогнав. Велетень повільно сідає...");
			level.playSound(null, local(s, -9, 4, -6), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5F, .4F);
			StoryTales.later(level, 40, () -> pose(level, s, 2, 0));
			StoryTales.later(level, 80, () -> {
				Story.step(p, Quest.MITTEN, 5, local(s, -9, 1, -6));
				speak(p, level, s, 0);
			});
		}
	}

	private static void lead(ServerLevel level, CompoundTag s, Mob m, int i, ServerPlayer near) {
		CompoundTag t = StoryTales.tale(m);
		ServerPlayer by = t.hasUUID("By") ? level.getServer().getPlayerList().getPlayer(t.getUUID("By")) : near;
		if (by == null)
			return;
		BlockPos inExit = BlockPos.of(s.getLong("InExit"));
		if (m.blockPosition().distSqr(inExit) < 4) {
			// вибирається назовні — поза поглядом гравця (він усередині)
			BlockPos safe = local(s, 2, 1, 12);
			safe = new BlockPos(safe.getX(), Builder.realGround(level, safe.getX(), safe.getZ()) + 1, safe.getZ());
			m.teleportTo(safe.getX() + .5 + i - 3, safe.getY(), safe.getZ() + .5);
			t.remove("Lead");
			t.putBoolean("Rescued", true);
			t.putBoolean("Out", true);
			Story.hint(by, NAMES[i] + " вибрався надвір, на безпечний край галявини.");
			return;
		}
		if (m.distanceTo(by) > 2.5)
			m.getNavigation().moveTo(by, 1.1);
	}

	// ------------------------------------------------------------------ велетень говорить

	private static void speak(ServerPlayer p, ServerLevel level, CompoundTag s, int node) {
		String who = "Кам'яний велетень";
		switch (node) {
			case 0 -> ForestStory.show(p, null, who, "Хто ворушиться біля моєї руки?.. Я спав сто зим. Колись я носив людям дерева й каміння — для хат, для греблі, для церкви. "
					+ "Та руки мої — камінь: торкнуся — і ламаю. Тож селяни сплели мені цю рукавицю, м'яку, щоб я міг тримати пташине гніздо, ягня, дитину. "
					+ "Це не від холоду. Це — пам'ять про них. Я заберу її.", List.of(new ForestStory.Opt("У ній тепер живуть звірі", () -> speak(p, level, s, 1)),
							new ForestStory.Opt("Твоя правда, вона твоя", () -> speak(p, level, s, 2)), new ForestStory.Opt("Зроби собі нову", () -> speak(p, level, s, 3))));
			case 1 -> ForestStory.show(p, null, who, "Звірі? У моїй рукавиці?..", List.of(new ForestStory.Opt("Подивись сам — тихо, обережно", () -> {
				// мешканці визирають із манжети й показуються велетневі
				BlockPos cuff = cuffOut(s);
				for (int i = 0; i < 6; i++) {
					Mob m = resident(level, s, i);
					if (m != null)
						m.getNavigation().moveTo(cuff.getX() + .5 + i % 3 - 1, cuff.getY(), cuff.getZ() + .5 + i / 3, .8);
				}
				level.sendParticles(ParticleTypes.HEART, cuff.getX() + .5, cuff.getY() + 2, cuff.getZ() + .5, 8, 1.5, .5, 1.5, 0);
				StoryTales.later(level, 60, () -> speak(p, level, s, 4));
			})));
			case 2 -> ForestStory.show(p, null, who, "Твоє серце легке, як пір'я... Та чую я — там хтось пищить. І хтось рохкає.",
					List.of(new ForestStory.Opt("Так. Там живуть звірі", () -> speak(p, level, s, 1))));
			case 3 -> ForestStory.show(p, null, who, "Нову? Я не вмію плести. Мої пальці рвуть нитку. Ту рукавицю плели сто рук.",
					List.of(new ForestStory.Opt("Тоді послухай, хто в ній живе", () -> speak(p, level, s, 1))));
			case 4 -> ForestStory.show(p, null, who, "Миша... жаба... зайчик, лисиця, вовк, кабан — і ніхто нікого не кривдить. Як тоді люди під моєю рукою. "
					+ "Ох... Не можу я забрати в них дім. Та й лишити пам'ять — не можу.", List.of(new ForestStory.Opt("Перенеси її на суху галявину, на камінь — і пам'ять твоя, і дім їхній", () -> carry(p, level, s))));
			default -> {
			}
		}
	}

	/** Розв'язка: велетень обережно переносить рукавицю на суху галявину й підкладає кам'яну основу; засинає знову. */
	private static void carry(ServerPlayer p, ServerLevel level, CompoundTag s) {
		int ox = s.getInt("MX"), oz = s.getInt("MZ");
		int nx = 8, nz = -13;
		s.putBoolean("Talking", true);
		pose(level, s, 3, ox);
		level.playSound(null, local(s, ox, 2, oz), SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 2F, .4F);
		Story.hint(p, "Велетень обережно, двома пальцями, підіймає рукавицю...");
		StoryTales.later(level, 50, () -> {
			clearMitten(level, s, ox, oz);
			BlockPos q = local(s, ox, 3, oz);
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, BROWN_WOOL.defaultBlockState()), q.getX(), q.getY(), q.getZ(), 80, 3, 2, 3, 0);
		});
		StoryTales.later(level, 110, () -> {
			mitten(live(level, s), nx, nz, true);
			s.putInt("MX", nx);
			s.putInt("MZ", nz);
			level.playSound(null, local(s, nx, 1, nz), SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 2F, .5F);
			// мешканці повертаються додому — уже в нову манжету
			for (int i = 0; i < 6; i++) {
				Mob m = resident(level, s, i);
				if (m != null) {
					CompoundTag t = StoryTales.tale(m);
					t.remove("Rescued");
					t.putString("Act", "food");
					t.putInt("Phase", 2);
					t.putBoolean("Out", true);
				}
			}
		});
		StoryTales.later(level, 170, () -> {
			pose(level, s, 0, 0);
			s.remove("Talking");
			SettlementData.get(level).changed();
			List<ForestStory.Opt> opts = new ArrayList<>();
			opts.add(ForestStory.bye("Спи спокійно, велетню"));
			if (p.getInventory().countItem(Items.LEATHER) >= 6)
				opts.add(0, new ForestStory.Opt("Ось шкіра — хай люди пошиють тобі робочу рукавицю для грубої роботи", () -> {
					take(p, Items.LEATHER, 6);
					BlockPos at = local(s, -4, 1, -1);
					level.setBlock(at, BROWN_TERRACOTTA.defaultBlockState(), 3);
					level.setBlock(at.above(), BROWN_TERRACOTTA.defaultBlockState(), 3);
					Story.note(p, "Велетень покрутив шкіру в пальцях і всміхнувся кам'яними губами: «Для грубої роботи — груба рукавиця. А м'яка хай лишається тим, хто в ній живе».");
					Adventure.bonus(p, 40);
				}));
			ForestStory.show(p, null, "Кам'яний велетень", "Тепер вона лежить на камені — сухо, тихо, і я її бачу, коли розплющую очі. Пам'ять і дім. Дякую тобі, малий... Я ще подрімаю.",
					opts);
			Story.finish(p, Quest.MITTEN, "R", 190, "Велетень переніс рукавичку на кам'яну основу; звірі мають дім, а він — пам'ять.");
			Story.note(p, "Велетень знову дрімає. Рукавичка на кам'яній основі лишається домом для звірів — вони виходять по їжу й повертаються.");
		});
	}

	private static void take(ServerPlayer p, net.minecraft.world.item.Item item, int n) {
		for (int i = 0; i < p.getInventory().getContainerSize() && n > 0; i++) {
			ItemStack st = p.getInventory().getItem(i);
			if (st.is(item)) {
				int k = Math.min(n, st.getCount());
				st.shrink(k);
				n -= k;
			}
		}
	}

	/** Невеликий бонус досвіду мандрівника за додаткову сцену. */
	private static final class Adventure {
		static void bonus(ServerPlayer p, int xp) {
			net.mcreator.mythologyolenchik.quest.Adventurer.award(p, "R_bonus", xp);
		}
	}
}
