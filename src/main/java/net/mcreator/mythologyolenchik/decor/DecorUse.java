package net.mcreator.mythologyolenchik.decor;

import net.minecraftforge.registries.ForgeRegistries;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.BowlFoodItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.home.TowelBlock;

import java.util.Map;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.ArrayList;

/**
 * Що вміє хатнє начиння. Блоки з {@link WorkBlock#STAGE} мають стадії (і моделі для них):
 * <pre>
 * stil            0 голий · 1..5 рушник (колір) · 6 хліб-сіль на червоному рушнику · 7 обід
 * stupa_dereviana 0 порожня · 1 зерно · 2 товкач унизу (кадр) · 3 борошно
 * makitra         0 · 1 мак · 2 макогін (кадр) · 3 тертий мак
 * horshchyky      0 · 1 сирий борщ · 2 кипить · 3 готовий · 4 сирий куліш · 5 кипить · 6 готовий
 * hlechyk         0 · 1 молоко · 2 сир (у теплі — 3 ряжанка)
 * balia           0 · 1 чиста вода · 2 брудна
 * pryadka         0 · 1 кужіль · 2,3 колесо крутиться (кадри)
 * krosna          0 · 1..3 тче килим · 4..6 тче синій килим
 * kolyska         0 · 1,2 гойдається (кадри)
 * sushylka        0 · 1..3 сира риба · 4..6 в'ялена
 * mangal          0 · 1 сирий шашлик · 2 готовий
 * midnyi_posud    0 · 1 кава вариться · 2 готова
 * sofra           0 · 1 хліб · 2 кава
 * stih            0 повний · 1 · 2 — смикаєш сіно
 * </pre>
 */
public final class DecorUse {
	private static final Map<Block, String> IDS = new IdentityHashMap<>();
	private static final String NS = "mythology_olenchik";

	private DecorUse() {
	}

	public static String id(Block b) {
		return IDS.computeIfAbsent(b, k -> {
			ResourceLocation r = ForgeRegistries.BLOCKS.getKey(k);
			return r == null ? "" : r.getPath();
		});
	}

	static Item item(String id) {
		Item i = ForgeRegistries.ITEMS.getValue(id.contains(":") ? new ResourceLocation(id) : new ResourceLocation(NS, id));
		return i == null ? Items.AIR : i;
	}

	static ItemStack stack(String id, int n) {
		return new ItemStack(item(id), n);
	}

	// ============================================================ взаємодія
	public static InteractionResult use(Block block, BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
		ItemStack held = p.getItemInHand(hand);
		String id = id(block);
		int stage = st.hasProperty(WorkBlock.STAGE) ? st.getValue(WorkBlock.STAGE) : 0;
		Ctx c = new Ctx(level, pos, st, p, hand, held, stage);
		boolean done = switch (id) {
			case "stil" -> stil(c);
			case "stupa_dereviana" -> stupa(c);
			case "makitra" -> makitra(c);
			case "horshchyky" -> horshchyky(c);
			case "hlechyk" -> hlechyk(c);
			case "balia" -> balia(c);
			case "pryadka" -> pryadka(c);
			case "krosna" -> krosna(c);
			case "kolyska" -> kolyska(c);
			case "plug" -> plug(c);
			case "sani" -> Sleds.board(c, false);
			case "velyki_sani" -> Sleds.board(c, true);
			case "sushylka" -> sushylka(c);
			case "mangal" -> mangal(c);
			case "midnyi_posud" -> posud(c);
			case "sofra" -> sofra(c);
			case "stih" -> stih(c);
			case "zhuravel" -> zhuravel(c);
			case "windmill_sails" -> mill(c);
			case "leleche_hnizdo" -> nest(c);
			case "khrest" -> pray(c, "khrest");
			case "holy_icon" -> pray(c, "ikona");
			case "kamiana_baba" -> baba(c);
			case "sito" -> sito(c);
			case "rih" -> rih(c);
			case "shchyt" -> shchyt(c);
			case "vyalena_ryba" -> ryba(c);
			default -> false;
		};
		return done ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
	}

	/** Усе, що треба одній взаємодії. На клієнті методи лише відповідають «так/ні», зміни — на сервері. */
	record Ctx(Level level, BlockPos pos, BlockState st, Player p, InteractionHand hand, ItemStack held, int stage) {
		boolean server() {
			return !level.isClientSide;
		}

		boolean empty() {
			return held.isEmpty();
		}

		boolean is(Item i) {
			return held.is(i);
		}

		void set(int s) {
			if (server())
				level.setBlock(pos, st.setValue(WorkBlock.STAGE, s), 3);
		}

		void schedule(int ticks) {
			if (server())
				level.scheduleTick(pos, st.getBlock(), ticks);
		}

		boolean take(int n) {
			if (held.getCount() < n && !p.getAbilities().instabuild) {
				say("§7Треба " + n + " шт.");
				return false;
			}
			if (server() && !p.getAbilities().instabuild)
				held.shrink(n);
			return true;
		}

		/** Віддає порожню тару (відро, миску) на місце взятого предмета. */
		void swap(ItemStack back) {
			if (!server())
				return;
			if (p.getAbilities().instabuild) {
				if (!p.getInventory().contains(back))
					give(back);
				return;
			}
			held.shrink(1);
			if (held.isEmpty())
				p.setItemInHand(hand, back);
			else
				give(back);
		}

		void give(ItemStack s) {
			if (server() && !s.isEmpty() && !p.getInventory().add(s))
				p.drop(s, false);
		}

		void say(String msg) {
			if (server())
				p.displayClientMessage(Component.literal(msg), true);
		}

		void sound(SoundEvent e, float vol, float pitch) {
			level.playSound(null, pos, e, SoundSource.BLOCKS, vol, pitch);
		}

		void puff(ParticleOptions o, double y, int n, double spread, double speed) {
			if (level instanceof ServerLevel sl)
				sl.sendParticles(o, pos.getX() + 0.5, pos.getY() + y, pos.getZ() + 0.5, n, spread, 0.05, spread, speed);
		}
	}

	// ----- стіл: рушник, хліб-сіль, обід
	private static boolean stil(Ctx c) {
		if (c.stage == 0 && c.held.getItem() instanceof BlockItem bi && bi.getBlock() instanceof TowelBlock tb) {
			if (c.take(1)) {
				c.set(1 + tb.color);
				c.sound(SoundEvents.WOOL_PLACE, 1, 1);
				c.say("§7Рушник постелено на стіл.");
			}
			return true;
		}
		if (c.is(Items.BREAD) && c.stage >= 1 && c.stage <= 5) {
			if (c.stage != 1) {
				c.say("§7Хліб-сіль подають на червоному рушнику.");
				return true;
			}
			if (c.take(1)) {
				c.set(6);
				c.sound(SoundEvents.WOOL_PLACE, 1, 0.8F);
				c.say("§6Хліб-сіль на столі — гостей тепер зустрічають як годиться.");
			}
			return true;
		}
		if (c.stage == 0 && c.held.getItem() instanceof BowlFoodItem) {
			c.swap(new ItemStack(Items.BOWL));
			c.set(7);
			c.sound(SoundEvents.WOOD_PLACE, 1, 1.2F);
			return true;
		}
		if (c.empty() && (c.stage == 6 || c.stage == 7)) {
			if (!c.p.canEat(false)) {
				c.say("§7Ти не голодний.");
				return true;
			}
			if (c.server()) {
				if (c.stage == 6) {
					c.p.getFoodData().eat(6, 0.8F);
					c.p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
					c.say("§6Скуштував хліба-солі.");
				} else {
					c.p.getFoodData().eat(9, 0.9F);
					c.say("§6Смачно пообідав за столом.");
				}
				c.sound(SoundEvents.GENERIC_EAT, 1, 1);
				c.set(c.stage == 6 ? 1 : 0);
			}
			return true;
		}
		if (c.empty() && c.p.isShiftKeyDown() && c.stage >= 1 && c.stage <= 5) {
			c.give(towel(c.stage - 1));
			c.set(0);
			return true;
		}
		return false;
	}

	private static ItemStack towel(int color) {
		return stack(TowelBlock.IDS[Math.max(0, Math.min(TowelBlock.IDS.length - 1, color))], 1);
	}

	// ----- ступа: зерно → борошно
	private static boolean stupa(Ctx c) {
		if (c.stage == 0 && (c.is(Items.WHEAT) || c.is(item("corn")))) {
			if (c.take(2)) {
				c.set(1);
				c.sound(SoundEvents.CROP_PLANTED, 1, 0.8F);
				c.say("§7Зерно в ступі. Товчи порожньою рукою.");
			}
			return true;
		}
		if (c.empty() && c.stage == 1) {
			c.set(2);
			c.schedule(5);
			c.sound(SoundEvents.WOOD_HIT, 1, 0.6F + c.level.random.nextFloat() * 0.2F);
			c.puff(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.WHEAT)), 0.75, 6, 0.12, 0.05);
			return true;
		}
		if (c.stage == 2)
			return true;
		if (c.empty() && c.stage == 3) {
			c.give(stack("boroshno", 1));
			c.set(0);
			c.sound(SoundEvents.SAND_BREAK, 0.6F, 1.2F);
			return true;
		}
		return false;
	}

	// ----- макітра: мак + макогін → тертий мак
	private static boolean makitra(Ctx c) {
		if (c.stage == 0 && c.is(item("poppy_seeds"))) {
			if (c.take(2)) {
				c.set(1);
				c.sound(SoundEvents.CROP_PLANTED, 1, 1.2F);
				c.say("§7Мак у макітрі. Тріть макогоном (порожня рука).");
			}
			return true;
		}
		if (c.empty() && (c.stage == 1 || c.stage == 2)) {
			c.set(c.level.random.nextFloat() < 0.2F ? 3 : 3 - c.stage);
			c.sound(SoundEvents.GRINDSTONE_USE, 0.4F, 1.4F + c.level.random.nextFloat() * 0.3F);
			c.puff(new ItemParticleOption(ParticleTypes.ITEM, stack("poppy_seeds", 1)), 0.45, 4, 0.15, 0.03);
			return true;
		}
		if (c.empty() && c.stage == 3) {
			c.give(stack("tertyi_mak", 1));
			c.set(0);
			return true;
		}
		return false;
	}

	// ----- горщики: борщ і куліш (треба вогонь під низом або піч поруч)
	private static boolean horshchyky(Ctx c) {
		if (c.stage == 0 && (c.is(Items.BEETROOT) || c.is(Items.WHEAT))) {
			boolean beet = c.is(Items.BEETROOT);
			if (c.take(2)) {
				c.set(beet ? 1 : 4);
				c.schedule(100);
				c.sound(SoundEvents.GENERIC_SPLASH, 0.4F, 1.4F);
				c.say(heated(c.level, c.pos) ? "§7Вариться " + (beet ? "борщ" : "куліш") + "..."
						: "§7Горщик налитий. Постав його на піч або над вогнем — тоді звариться.");
			}
			return true;
		}
		if (c.stage == 3 || c.stage == 6) {
			if (!c.is(Items.BOWL)) {
				c.say("§7Візьми миску, щоб насипати.");
				return true;
			}
			c.swap(stack(c.stage == 3 ? "borshch" : "kulish", 1));
			c.set(0);
			c.sound(SoundEvents.BOTTLE_FILL, 1, 0.8F);
			return true;
		}
		if (c.empty() && c.stage != 0) {
			c.say(heated(c.level, c.pos) ? "§7Ще вариться, зачекай." : "§7Холодне. Треба вогонь: піч, вогнище чи мангал під горщиками.");
			return true;
		}
		return false;
	}

	/** Чи гріє щось горщик: вогонь/піч під ним або чело печі, мангал, вогнище поруч. */
	static boolean heated(Level level, BlockPos pos) {
		if (hot(level.getBlockState(pos.below()), true))
			return true;
		for (Direction d : Direction.Plane.HORIZONTAL)
			if (hot(level.getBlockState(pos.relative(d)), false))
				return true;
		return false;
	}

	private static boolean hot(BlockState s, boolean below) {
		String id = id(s.getBlock());
		if (id.equals("pich_chelo") || id.equals("mangal") && s.getValue(WorkBlock.STAGE) > 0 || (below && id.equals("pich")))
			return true;
		if (CampfireBlock.isLitCampfire(s))
			return true;
		if (s.getBlock() instanceof AbstractFurnaceBlock && s.getValue(AbstractFurnaceBlock.LIT))
			return true;
		return below && (s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.LAVA));
	}

	// ----- глечик: молоко → сир (у холоді) або ряжанка (у печі)
	private static boolean hlechyk(Ctx c) {
		if (c.stage == 0 && c.is(Items.MILK_BUCKET)) {
			c.swap(new ItemStack(Items.BUCKET));
			c.set(1);
			c.schedule(1200);
			c.sound(SoundEvents.BUCKET_EMPTY, 0.8F, 1.2F);
			c.say(heated(c.level, c.pos) ? "§7Молоко томиться в теплі — буде ряжанка." : "§7Молоко скисатиме — буде сир. (У теплі печі — ряжанка.)");
			return true;
		}
		if (c.stage == 1 && c.is(Items.BUCKET)) {
			c.swap(new ItemStack(Items.MILK_BUCKET));
			c.set(0);
			return true;
		}
		if (c.stage == 1 && c.empty()) {
			c.say("§7Молоко ще не готове.");
			return true;
		}
		if (c.stage == 2 && c.empty()) {
			c.give(stack("syr", 2));
			c.set(0);
			c.sound(SoundEvents.HONEY_BLOCK_BREAK, 0.6F, 1.2F);
			return true;
		}
		if (c.stage == 3) {
			if (!c.is(Items.GLASS_BOTTLE)) {
				c.say("§7Ряжанку наливають у пляшку.");
				return true;
			}
			c.swap(stack("ryazhanka", 1));
			c.set(0);
			c.sound(SoundEvents.BOTTLE_FILL, 1, 0.9F);
			return true;
		}
		return false;
	}

	// ----- балія: вода, прання, умивання
	private static boolean balia(Ctx c) {
		if (c.stage == 0 && c.is(Items.WATER_BUCKET)) {
			c.swap(new ItemStack(Items.BUCKET));
			c.set(1);
			c.sound(SoundEvents.BUCKET_EMPTY, 1, 1);
			return true;
		}
		if (c.stage != 0 && c.is(Items.BUCKET)) {
			if (c.stage == 1)
				c.swap(new ItemStack(Items.WATER_BUCKET));
			else {
				c.say("§7Брудну воду вилито.");
				c.puff(ParticleTypes.SPLASH, 0.5, 20, 0.4, 0.2);
			}
			c.set(0);
			c.sound(SoundEvents.BUCKET_FILL, 1, 1);
			return true;
		}
		if (c.stage == 2 && !c.empty()) {
			c.say("§7Вода брудна — вилий її порожнім відром.");
			return true;
		}
		if (c.stage == 1) {
			ItemStack h = c.held;
			ItemStack washed = ItemStack.EMPTY;
			if (h.is(ItemTags.WOOL) && !h.is(Items.WHITE_WOOL))
				washed = new ItemStack(Items.WHITE_WOOL, h.getCount());
			else if (h.is(ItemTags.WOOL_CARPETS) && !h.is(Items.WHITE_CARPET))
				washed = new ItemStack(Items.WHITE_CARPET, h.getCount());
			else if (h.getItem() instanceof DyeableLeatherItem d && d.hasCustomColor(h)) {
				if (c.server())
					d.clearColor(h);
				washed = h;
			}
			if (!washed.isEmpty()) {
				if (c.server() && washed != h)
					c.p.setItemInHand(c.hand, washed);
				c.sound(SoundEvents.GENERIC_SPLASH, 0.5F, 1.2F);
				c.puff(ParticleTypes.SPLASH, 0.5, 16, 0.3, 0.1);
				c.say("§7Випрано.");
				if (c.level.random.nextFloat() < 0.35F)
					c.set(2);
				return true;
			}
			if (c.empty()) {
				if (c.server()) {
					for (MobEffect e : new MobEffect[]{MobEffects.CONFUSION, MobEffects.BLINDNESS, MobEffects.HUNGER, MobEffects.WEAKNESS, MobEffects.POISON,
							MobEffects.DIG_SLOWDOWN, MobEffects.MOVEMENT_SLOWDOWN})
						c.p.removeEffect(e);
					c.p.clearFire();
					c.p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 0));
				}
				c.sound(SoundEvents.GENERIC_SPLASH, 0.6F, 1.4F);
				c.puff(ParticleTypes.SPLASH, 0.6, 24, 0.3, 0.2);
				c.say("§bУмився холодною водою — аж посвіжішало.");
				if (c.level.random.nextFloat() < 0.5F)
					c.set(2);
				return true;
			}
		}
		return false;
	}

	// ----- прядка: вовна → нитки
	private static boolean pryadka(Ctx c) {
		if (c.stage == 0 && c.held.is(ItemTags.WOOL)) {
			if (c.take(1)) {
				c.set(1);
				c.sound(SoundEvents.WOOL_PLACE, 1, 1);
			}
			return true;
		}
		if (c.empty() && c.stage == 1) {
			c.set(2);
			c.schedule(4);
			return true;
		}
		return c.stage >= 2;
	}

	// ----- кросна: вовна → килим, нитки → натяжне полотно (stage 7)
	private static boolean krosna(Ctx c) {
		if (c.stage == 0 && c.is(Items.STRING)) {
			if (c.take(4)) {
				c.set(7);
				c.sound(SoundEvents.WOOL_PLACE, 1, 1.2F);
			}
			return true;
		}
		if (c.empty() && c.stage == 7) {
			c.sound(SoundEvents.UI_LOOM_TAKE_RESULT, 1, 1);
			if (c.level.random.nextFloat() < 0.5F) {
				c.give(new ItemStack(net.mcreator.mythologyolenchik.settlement.SettlementContent.fairCanvas));
				c.set(0);
			}
			return true;
		}
		if (c.stage == 0 && c.held.is(ItemTags.WOOL)) {
			boolean blue = c.is(Items.BLUE_WOOL) || c.is(Items.LIGHT_BLUE_WOOL) || c.is(Items.CYAN_WOOL);
			if (c.take(1)) {
				c.set(blue ? 4 : 1);
				c.sound(SoundEvents.WOOL_PLACE, 1, 1);
			}
			return true;
		}
		if (c.empty() && c.stage > 0) {
			c.sound(SoundEvents.UI_LOOM_SELECT_PATTERN, 0.8F, 0.9F + c.level.random.nextFloat() * 0.2F);
			if (c.stage == 3 || c.stage == 6) {
				c.give(stack(c.stage == 3 ? "kylym" : "kylym_blue", 1));
				c.set(0);
				c.sound(SoundEvents.UI_LOOM_TAKE_RESULT, 1, 1);
			} else if (c.level.random.nextFloat() < 0.6F)
				c.set(c.stage + 1);
			return true;
		}
		return false;
	}

	// ----- плуг (ТЗ V.7): поводом — запрягти пару волів чи коня, яких ведеш
	private static boolean plug(Ctx c) {
		if (!c.is(Items.LEAD))
			return false;
		if (c.level instanceof ServerLevel sl && !net.mcreator.mythologyolenchik.settlement.FarmTeamEntity.hitchByPlayer(sl, c.p, c.pos))
			c.say("§7Підведи на поводі пару волів або коня — тоді ПКМ поводом по плугу.");
		return true;
	}

	// ----- колиска: гойдається, малеча поруч росте швидше
	private static boolean kolyska(Ctx c) {
		if (!c.empty())
			return false;
		if (c.stage == 0) {
			c.set(1);
			c.schedule(8);
			if (c.server()) {
				c.sound(SoundEvents.WOOD_HIT, 0.3F, 0.6F); // тихий рип без нотного «дзеленчання» (воно вискакувало субтитром)
				for (AgeableMob m : c.level.getEntitiesOfClass(AgeableMob.class, new AABB(c.pos).inflate(8), AgeableMob::isBaby))
					m.ageUp(60);
			}
		}
		return true;
	}

	// ----- сушарка: риба в'ялиться на сонці
	private static boolean sushylka(Ctx c) {
		if (c.stage < 3 && (c.is(Items.COD) || c.is(Items.SALMON))) {
			if (c.take(1)) {
				c.set(c.stage + 1);
				c.schedule(2400);
				c.sound(SoundEvents.WOOL_PLACE, 0.6F, 1.3F);
				if (c.stage == 0)
					c.say("§7Риба в'ялитиметься на сонці (близько двох хвилин, у дощ — довше).");
			}
			return true;
		}
		if (c.empty() && c.stage >= 4) {
			c.give(stack("taranya", c.stage - 3));
			c.set(0);
			return true;
		}
		if (c.empty() && c.stage > 0) {
			c.say("§7Риба ще сохне.");
			return true;
		}
		return false;
	}

	// ----- мангал: шашлик
	private static boolean mangal(Ctx c) {
		if (c.stage == 0 && (c.is(Items.BEEF) || c.is(Items.PORKCHOP) || c.is(Items.MUTTON) || c.is(Items.CHICKEN) || c.is(Items.RABBIT))) {
			if (c.take(1)) {
				c.set(1);
				c.schedule(300);
				c.sound(SoundEvents.CAMPFIRE_CRACKLE, 1, 1);
			}
			return true;
		}
		if (c.empty() && c.stage == 2) {
			c.give(stack("shashlyk", 1));
			c.set(0);
			return true;
		}
		return c.stage == 1;
	}

	// ----- мідний посуд: кава
	private static boolean posud(Ctx c) {
		return c.level.getBlockEntity(c.pos) instanceof CopperPot pot && pot.use(c.p, c.hand, c.held);
	}

	// ----- софра: частування
	private static boolean sofra(Ctx c) {
		if (c.stage == 0 && (c.is(Items.BREAD) || c.is(item("kava")))) {
			boolean bread = c.is(Items.BREAD);
			if (bread ? c.take(1) : true) {
				if (!bread)
					c.swap(new ItemStack(Items.GLASS_BOTTLE));
				c.set(bread ? 1 : 2);
				c.sound(SoundEvents.WOOD_PLACE, 1, 1.2F);
			}
			return true;
		}
		if (c.empty() && c.stage > 0) {
			if (c.server()) {
				if (c.stage == 1)
					c.p.getFoodData().eat(6, 0.7F);
				else
					c.p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 2400, 0));
				c.sound(c.stage == 1 ? SoundEvents.GENERIC_EAT : SoundEvents.GENERIC_DRINK, 1, 1);
				c.set(0);
			}
			return true;
		}
		return false;
	}

	// ----- стіг: смикаєш сіно. Вигляд: stage 0..2 — круглий стіг на тичці, 3..5 — стіг на підпорах із шапкою,
	// 6..7 — низька довга скирта. Кожне смикання — менший кадр того самого вигляду.
	private static boolean stih(Ctx c) {
		if (!c.empty())
			return false;
		c.give(new ItemStack(Items.WHEAT, 6));
		c.sound(SoundEvents.GRASS_BREAK, 1, 0.8F);
		if (c.server()) {
			if (c.stage % 3 == 2 || c.stage == 7)
				c.level.removeBlock(c.pos, false);
			else
				c.set(c.stage + 1);
		}
		return true;
	}

	/** Стіг одного з трьох виглядів — за місцем (для генерації й коли ставить гравець). */
	public static BlockState stih(BlockPos p) {
		int h = (int) Math.floorMod(p.asLong() * 0x9E3779B97F4A7C15L >>> 40, 3L);
		return DecorBlocks.STIH.defaultBlockState().setValue(WorkBlock.STAGE, h * 3);
	}

	// ----- чело печі: пече й варить
	private static boolean pich(Ctx c) {
		if (c.empty())
			return false;
		SimpleContainer in = new SimpleContainer(c.held.copyWithCount(1));
		var ra = c.level.registryAccess();
		ItemStack out = c.level.getRecipeManager().getRecipeFor(RecipeType.SMOKING, in, c.level).map(x -> x.getResultItem(ra).copy()).orElse(ItemStack.EMPTY);
		if (out.isEmpty())
			out = c.level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, in, c.level).map(x -> x.getResultItem(ra).copy()).filter(ItemStack::isEdible)
					.orElse(ItemStack.EMPTY);
		if (out.isEmpty() && c.is(item("boroshno")))
			out = new ItemStack(Items.BREAD);
		if (out.isEmpty())
			return false;
		if (c.p.getCooldowns().isOnCooldown(c.held.getItem()))
			return true;
		if (c.take(1)) {
			c.give(out);
			c.p.getCooldowns().addCooldown(c.held.getItem(), 30);
			c.sound(SoundEvents.FURNACE_FIRE_CRACKLE, 1, 1);
			c.puff(ParticleTypes.FLAME, 0.4, 6, 0.2, 0.01);
		}
		return true;
	}

	// ----- журавель: вода з криниці
	private static boolean zhuravel(Ctx c) {
		// ТЗ IV.54: журавель рухається, лише коли ним набирають — і гравцем теж
		if ((c.is(Items.BUCKET) || c.is(Items.GLASS_BOTTLE) || c.is(WoodenBucket.EMPTY)) && c.level.getBlockEntity(c.pos) instanceof RotorBlockEntity be) {
			long now = c.level.getGameTime();
			if (be.busy(now)) {
				c.say("§7Журавель уже тягнуть — зачекай.");
				return true;
			}
			if (c.server())
				be.draw(now);
		}
		if (c.is(WoodenBucket.EMPTY)) {
			c.swap(new ItemStack(WoodenBucket.WATER));
			c.sound(SoundEvents.BUCKET_FILL, 1, 0.85F);
			return true;
		}
		if (c.is(Items.BUCKET)) {
			c.swap(new ItemStack(Items.WATER_BUCKET));
			c.sound(SoundEvents.BUCKET_FILL, 1, 0.9F);
			return true;
		}
		if (c.is(Items.GLASS_BOTTLE)) {
			c.swap(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
			c.sound(SoundEvents.BOTTLE_FILL, 1, 1);
			return true;
		}
		return false;
	}

	// ----- вітряк: зерно → борошно
	private static boolean mill(Ctx c) {
		if (!(c.is(Items.WHEAT) || c.is(item("corn"))))
			return false;
		int n = c.p.getAbilities().instabuild ? 16 : c.held.getCount();
		if (c.server()) {
			if (!c.p.getAbilities().instabuild)
				c.held.shrink(n);
			c.give(stack("boroshno", n));
		}
		c.sound(SoundEvents.GRINDSTONE_USE, 1, 0.7F);
		c.say("§7Змолото " + n + " борошна.");
		return true;
	}

	// ----- лелече гніздо, хрест, ікона, кам'яна баба: раз на день — благословення
	private static boolean once(Ctx c, String key) {
		long day = c.level.getDayTime() / 24000L;
		String k = "olenchik_bless_" + key;
		if (c.p.getPersistentData().getLong(k) == day + 1) {
			c.say("§7Сьогодні вже було.");
			return false;
		}
		if (c.server())
			c.p.getPersistentData().putLong(k, day + 1);
		return true;
	}

	private static boolean nest(Ctx c) {
		if (!c.empty())
			return false;
		c.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1, 0.6F);
		c.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1, 0.8F);
		if (once(c, "nest") && c.server()) {
			c.p.addEffect(new MobEffectInstance(MobEffects.LUCK, 12000, 0));
			c.say("§6Лелека заклекотів — на щастя й достаток у хаті.");
		}
		return true;
	}

	private static boolean pray(Ctx c, String key) {
		if (!c.empty())
			return false;
		if (once(c, key) && c.server()) {
			if (key.equals("ikona")) {
				c.p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 0));
				c.p.removeEffect(MobEffects.BAD_OMEN);
				c.say("§6Помолився на покуті. На душі спокійно.");
			} else {
				c.p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2400, 0));
				c.say("§6Перехрестився біля хреста — легкої дороги.");
			}
			c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.8F);
			c.puff(ParticleTypes.END_ROD, 0.8, 6, 0.25, 0.01);
		}
		return true;
	}

	private static boolean baba(Ctx c) {
		if (!c.held.isEdible())
			return false;
		if (!once(c, "baba"))
			return true;
		if (c.take(1) && c.server()) {
			c.p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 2400, 0));
			c.p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2400, 0));
			c.say("§6Кам'яна баба прийняла дар. Степ тепер на твоєму боці.");
			c.sound(SoundEvents.SCULK_CLICKING, 1, 0.6F);
			c.puff(ParticleTypes.SOUL, 1.2, 8, 0.3, 0.02);
		}
		return true;
	}

	// ----- сито: просіює гравій, землю, пісок
	private static boolean sito(Ctx c) {
		List<ItemStack> out = new ArrayList<>();
		RandomSource r = c.level.random;
		SoundEvent snd;
		BlockState dust;
		if (c.is(Items.GRAVEL)) {
			out.add(new ItemStack(Items.FLINT));
			if (r.nextFloat() < 0.15F)
				out.add(new ItemStack(Items.IRON_NUGGET, 1 + r.nextInt(2)));
			if (r.nextFloat() < 0.05F)
				out.add(new ItemStack(Items.GOLD_NUGGET));
			snd = SoundEvents.GRAVEL_HIT;
			dust = Blocks.GRAVEL.defaultBlockState();
		} else if (c.is(Items.DIRT) || c.is(Items.COARSE_DIRT) || c.is(Items.ROOTED_DIRT)) {
			Item[] seeds = {Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.PUMPKIN_SEEDS, Items.MELON_SEEDS, item("poppy_seeds"), item("sunflower_seeds"),
					item("corn"), Items.POTATO, Items.CARROT};
			if (r.nextFloat() < 0.5F)
				out.add(new ItemStack(seeds[r.nextInt(seeds.length)]));
			if (r.nextFloat() < 0.2F)
				out.add(new ItemStack(Items.BONE_MEAL));
			snd = SoundEvents.GRAVEL_HIT;
			dust = Blocks.DIRT.defaultBlockState();
		} else if (c.is(Items.SAND)) {
			if (r.nextFloat() < 0.4F)
				out.add(new ItemStack(Items.CLAY_BALL));
			if (r.nextFloat() < 0.08F)
				out.add(new ItemStack(Items.GOLD_NUGGET));
			snd = SoundEvents.SAND_HIT;
			dust = Blocks.SAND.defaultBlockState();
		} else
			return false;
		if (c.p.getCooldowns().isOnCooldown(c.held.getItem()))
			return true;
		if (c.take(1)) {
			for (ItemStack s : out)
				c.give(s);
			c.p.getCooldowns().addCooldown(c.held.getItem(), 10);
			c.sound(snd, 1, 1.2F);
			c.puff(new BlockParticleOption(ParticleTypes.BLOCK, dust), 0.3, 12, 0.25, 0.05);
		}
		return true;
	}

	// ----- роги: медовуха
	private static boolean rih(Ctx c) {
		if (!c.is(Items.HONEY_BOTTLE))
			return false;
		c.swap(stack("medovukha", 1));
		c.sound(SoundEvents.BOTTLE_FILL, 1, 0.7F);
		c.say("§6Мед, витриманий у розі, став медовухою.");
		return true;
	}

	// ----- щит: зняти зі стіни
	private static boolean shchyt(Ctx c) {
		if (!c.empty() || !c.p.isShiftKeyDown())
			return false;
		if (c.server()) {
			c.level.removeBlock(c.pos, false);
			c.give(new ItemStack(Items.SHIELD));
		}
		c.sound(SoundEvents.ARMOR_EQUIP_IRON, 1, 1);
		return true;
	}

	// ----- в'ялена риба: зняти зв'язку
	private static boolean ryba(Ctx c) {
		if (!c.empty())
			return false;
		if (c.server()) {
			c.level.removeBlock(c.pos, false);
			c.give(stack("taranya", 3));
		}
		c.sound(SoundEvents.WOOL_BREAK, 1, 1.2F);
		return true;
	}

	// ============================================================ час
	public static void tick(Block block, BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
		int s = st.getValue(WorkBlock.STAGE);
		String id = id(block);
		switch (id) {
			case "stupa_dereviana" -> {
				if (s == 2)
					set(level, pos, st, r.nextFloat() < 0.3F ? 3 : 1);
			}
			case "horshchyky" -> {
				if (s == 1 || s == 2 || s == 4 || s == 5) {
					if (heated(level, pos)) {
						set(level, pos, st, s + 1);
						if (s == 2 || s == 5)
							level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 1, 0.8F);
						else
							level.scheduleTick(pos, block, 300);
					} else
						level.scheduleTick(pos, block, 100);
				}
			}
			case "hlechyk" -> {
				if (s == 1)
					set(level, pos, st, heated(level, pos) ? 3 : 2);
			}
			case "pryadka" -> {
				if (s >= 2) {
					if (r.nextInt(14) == 0) {
						set(level, pos, st, 0);
						pop(level, pos, new ItemStack(Items.STRING, 3));
						level.playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 1, 1.2F);
					} else {
						set(level, pos, st, s == 2 ? 3 : 2);
						level.scheduleTick(pos, block, 4);
						if (r.nextInt(3) == 0)
							level.playSound(null, pos, SoundEvents.WOOL_HIT, SoundSource.BLOCKS, 0.4F, 1.5F);
					}
				}
			}
			case "kolyska" -> {
				if (s > 0) {
					if (r.nextInt(10) == 0)
						set(level, pos, st, 0);
					else {
						set(level, pos, st, s == 1 ? 2 : 1);
						level.scheduleTick(pos, block, 8);
						level.playSound(null, pos, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 0.25F, 0.6F);
					}
				}
			}
			case "sushylka" -> {
				if (s >= 1 && s <= 3) {
					if (level.isRainingAt(pos.above()) || !level.isDay())
						level.scheduleTick(pos, block, 600);
					else
						set(level, pos, st, s + 3);
				}
			}
			case "mangal" -> {
				if (s == 1) {
					set(level, pos, st, 2);
					level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1, 1.2F);
				}
			}
			case "midnyi_posud" -> {
				if (level.getBlockEntity(pos) instanceof CopperPot pot)
					pot.done();
			}
			default -> {
			}
		}
	}

	public static void randomTick(Block block, BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
		if (!"rybalska_sitka".equals(id(block)) || r.nextInt(3) != 0)
			return;
		BlockPos water = null;
		for (BlockPos q : new BlockPos[]{pos.below(), pos.relative(st.getValue(BlockStateProperties.HORIZONTAL_FACING)), pos.below(2)})
			if (level.getFluidState(q).isSource()) {
				water = q;
				break;
			}
		if (water == null)
			return;
		if (level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).size() >= 6)
			return;
		Item fish = r.nextInt(4) == 0 ? Items.SALMON : Items.COD;
		pop(level, pos, new ItemStack(fish));
		level.sendParticles(ParticleTypes.SPLASH, water.getX() + 0.5, water.getY() + 1, water.getZ() + 0.5, 12, 0.3, 0.05, 0.3, 0.1);
	}

	private static void set(Level level, BlockPos pos, BlockState st, int s) {
		level.setBlock(pos, st.setValue(WorkBlock.STAGE, s), 3);
	}

	private static void pop(Level level, BlockPos pos, ItemStack s) {
		ItemEntity e = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, s);
		e.setDefaultPickUpDelay();
		level.addFreshEntity(e);
	}

	// ============================================================ що випадає, коли блок розбили
	public static void dropContents(Block block, BlockState st, Level level, BlockPos pos) {
		int s = st.getValue(WorkBlock.STAGE);
		if (s == 0)
			return;
		List<ItemStack> l = new ArrayList<>();
		switch (id(block)) {
			case "stil" -> {
				if (s <= 5)
					l.add(towel(s - 1));
				else if (s == 6) {
					l.add(towel(0));
					l.add(new ItemStack(Items.BREAD));
				}
			}
			case "stupa_dereviana" -> l.add(s == 3 ? stack("boroshno", 1) : new ItemStack(Items.WHEAT, 2));
			case "makitra" -> l.add(s == 3 ? stack("tertyi_mak", 1) : stack("poppy_seeds", 2));
			case "horshchyky" -> {
				if (s == 1 || s == 2)
					l.add(new ItemStack(Items.BEETROOT, 2));
				else if (s == 4 || s == 5)
					l.add(new ItemStack(Items.WHEAT, 2));
			}
			case "hlechyk" -> {
				if (s == 1)
					l.add(new ItemStack(Items.MILK_BUCKET));
				else if (s == 2)
					l.add(stack("syr", 2));
			}
			case "pryadka" -> l.add(new ItemStack(Items.WHITE_WOOL));
			case "krosna" -> l.add(s == 7 ? new ItemStack(Items.STRING, 4) : new ItemStack(s >= 4 ? Items.BLUE_WOOL : Items.RED_WOOL));
			case "sushylka" -> l.add(s <= 3 ? new ItemStack(Items.COD, s) : stack("taranya", s - 3));
			// мангал: вміст — у Holds.Grill
			case "midnyi_posud" -> {
				if (s == 1)
					l.add(new ItemStack(Items.COCOA_BEANS));
			}
			case "sofra" -> l.add(s == 1 ? new ItemStack(Items.BREAD) : stack("kava", 1));
			default -> {
			}
		}
		for (ItemStack i : l)
			Block.popResource(level, pos, i);
	}

	// ============================================================ частинки на клієнті
	public static void animate(Block block, BlockState st, Level level, BlockPos pos, RandomSource r) {
		int s = st.hasProperty(WorkBlock.STAGE) ? st.getValue(WorkBlock.STAGE) : 0;
		double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
		switch (id(block)) {
			case "horshchyky" -> {
				if ((s == 2 || s == 5) && r.nextInt(2) == 0)
					level.addParticle(ParticleTypes.BUBBLE_POP, x + 0.1 + r.nextGaussian() * 0.08, y + 0.52, z + 0.25 + r.nextGaussian() * 0.08, 0, 0.02, 0);
				if ((s == 2 || s == 3 || s == 5 || s == 6) && r.nextInt(3) == 0)
					level.addParticle(ParticleTypes.CLOUD, x + 0.1 + r.nextGaussian() * 0.05, y + 0.6, z + 0.25, 0, 0.03, 0);
			}
			case "hlechyk" -> {
				if (s == 1 && r.nextInt(6) == 0 && heated(level, pos))
					level.addParticle(ParticleTypes.CLOUD, x, y + 0.75, z, 0, 0.02, 0);
			}
			case "midnyi_posud" -> {
				// вариться — густа пара й тихе булькання; готове — ледь парує
				boolean brew = s == 1;
				if (s >= 1 && r.nextInt(brew ? 2 : 6) == 0)
					level.addParticle(ParticleTypes.CLOUD, x + r.nextGaussian() * .03, y + 0.5, z + r.nextGaussian() * .03, 0, brew ? 0.035 : 0.015, 0);
				if (brew && r.nextInt(10) == 0)
					level.playLocalSound(x, y, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.25F, 1.4F + r.nextFloat() * 0.3F, false);
			}
			case "mangal" -> {
				if (s >= 1 && r.nextInt(2) == 0)
					level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x + r.nextGaussian() * 0.15, y + 0.75, z + r.nextGaussian() * 0.1, 0, 0.02, 0);
			}
			case "balia" -> {
				if (s == 2 && r.nextInt(4) == 0)
					level.addParticle(ParticleTypes.BUBBLE_POP, x + r.nextGaussian() * 0.2, y + 0.45, z + r.nextGaussian() * 0.2, 0, 0, 0);
			}
			case "holy_icon" -> {
				if (r.nextInt(5) == 0) {
					Direction f = st.getValue(BlockStateProperties.HORIZONTAL_FACING);
					level.addParticle(ParticleTypes.SMALL_FLAME, x + f.getStepX() * 0.1, y + 0.12, z + f.getStepZ() * 0.1, 0, 0.003, 0);
				}
			}
			case "rybalska_sitka" -> {
			}
			default -> {
			}
		}
	}
}
