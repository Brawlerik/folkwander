package net.mcreator.mythologyolenchik.pottery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Що вміє гончарний посуд (перейняв від колишніх декоративних глечика, горщиків і макітри, ТЗ VI.6):
 * <pre>
 * макітра  0 · 1 мак · 2 макогін (кадр) · 3 тертий мак
 * горщик   0 · 1 сирий борщ · 2 кипить · 3 готовий · 4 сирий куліш · 5 кипить · 6 готовий   (треба вогонь під низом / піч поруч)
 * глечик   0 · 1 молоко · 2 сир (у холоді) · 3 ряжанка (у теплі)
 * </pre>
 * Вміст видно в посудині (VesselRenderer малює поверхню їжі).
 */
public final class VesselCooking {
	private VesselCooking() {}

	static boolean cooks(PotteryForm f) {
		return f == PotteryForm.MAKITRA || f == PotteryForm.POT || f == PotteryForm.JUG;
	}

	static Item item(String id) {
		Item i = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("mythology_olenchik", id));
		return i == null ? Items.AIR : i;
	}

	/** true — взаємодія відбулася (або на клієнті — відбудеться). */
	static boolean use(VesselEntity v, PotteryForm form, Level level, BlockPos pos, Player p, InteractionHand hand) {
		if (!cooks(form) || !v.decoration().isEmpty())
			return false;
		ItemStack held = p.getItemInHand(hand);
		int s = v.food();
		boolean server = !level.isClientSide;
		switch (form) {
			case MAKITRA -> {
				if (s == 0 && held.is(item("poppy_seeds"))) {
					if (!take(p, held, 2))
						return true;
					if (server) {
						v.food(1, 0);
						say(p, "§7Мак у макітрі. Тріть макогоном (порожня рука).");
						level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1, 1.2F);
					}
					return true;
				}
				if (held.isEmpty() && (s == 1 || s == 2)) {
					if (server) {
						v.food(level.random.nextFloat() < .2F ? 3 : 3 - s, 0);
						level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .4F, 1.4F + level.random.nextFloat() * .3F);
						if (level instanceof ServerLevel sl)
							sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(item("poppy_seeds"))), pos.getX() + .5, pos.getY() + .35,
									pos.getZ() + .5, 4, .12, .05, .12, .03);
					}
					return true;
				}
				if (held.isEmpty() && s == 3) {
					if (server) {
						give(p, new ItemStack(item("tertyi_mak")));
						v.food(0, 0);
					}
					return true;
				}
			}
			case POT -> {
				if (s == 0 && (held.is(Items.BEETROOT) || held.is(Items.WHEAT))) {
					boolean beet = held.is(Items.BEETROOT);
					if (!take(p, held, 2))
						return true;
					if (server) {
						v.food(beet ? 1 : 4, level.getGameTime() + 100);
						level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, .4F, 1.4F);
						say(p, heated(level, pos) ? "§7Вариться " + (beet ? "борщ" : "куліш") + "..."
								: "§7Горщик налитий. Постав його на піч або над вогнем — тоді звариться.");
					}
					return true;
				}
				if (s == 3 || s == 6) {
					if (!held.is(Items.BOWL)) {
						if (server)
							say(p, "§7Візьми миску, щоб насипати.");
						return true;
					}
					if (server) {
						swap(p, hand, held, new ItemStack(item(s == 3 ? "borshch" : "kulish")));
						v.food(0, 0);
						level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, .8F);
					}
					return true;
				}
				if (held.isEmpty() && s != 0) {
					if (server)
						say(p, heated(level, pos) ? "§7Ще вариться, зачекай." : "§7Холодне. Треба вогонь: піч, вогнище чи мангал під горщиком.");
					return true;
				}
			}
			case JUG -> {
				if (s == 0 && held.is(Items.MILK_BUCKET)) {
					if (server) {
						swap(p, hand, held, new ItemStack(Items.BUCKET));
						v.food(1, level.getGameTime() + 1200);
						level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, .8F, 1.2F);
						say(p, heated(level, pos) ? "§7Молоко томиться в теплі — буде ряжанка." : "§7Молоко скисатиме — буде сир. (У теплі печі — ряжанка.)");
					}
					return true;
				}
				if (s == 1 && held.is(Items.BUCKET)) {
					if (server) {
						swap(p, hand, held, new ItemStack(Items.MILK_BUCKET));
						v.food(0, 0);
					}
					return true;
				}
				if (s == 1 && held.isEmpty()) {
					if (server)
						say(p, "§7Молоко ще не готове.");
					return true;
				}
				if (s == 2 && held.isEmpty()) {
					if (server) {
						give(p, new ItemStack(item("syr"), 2));
						v.food(0, 0);
						level.playSound(null, pos, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.BLOCKS, .6F, 1.2F);
					}
					return true;
				}
				if (s == 3) {
					if (!held.is(Items.GLASS_BOTTLE)) {
						if (server)
							say(p, "§7Ряжанку наливають у пляшку.");
						return true;
					}
					if (server) {
						swap(p, hand, held, new ItemStack(item("ryazhanka")));
						v.food(0, 0);
						level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, .9F);
					}
					return true;
				}
			}
			default -> {
			}
		}
		return false;
	}

	/** Раз на секунду на сервері. */
	static void tick(VesselEntity v, PotteryForm form, ServerLevel level, BlockPos pos) {
		int s = v.food();
		if (s == 0 || level.getGameTime() < v.due())
			return;
		if (form == PotteryForm.POT && (s == 1 || s == 2 || s == 4 || s == 5)) {
			if (!heated(level, pos)) {
				v.food(s, level.getGameTime() + 100);
				return;
			}
			v.food(s + 1, s == 1 || s == 4 ? level.getGameTime() + 300 : 0);
			if (s == 2 || s == 5)
				level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 1, .8F);
		} else if (form == PotteryForm.JUG && s == 1)
			v.food(heated(level, pos) ? 3 : 2, 0);
	}

	/** Пара й бульки над тим, що вариться. */
	static void animate(VesselEntity v, PotteryForm form, Level level, BlockPos pos) {
		int s = v.food();
		var r = level.random;
		double x = pos.getX() + .5, y = pos.getY() + form.profile()[0] / 16, z = pos.getZ() + .5;
		if (form == PotteryForm.POT) {
			if ((s == 2 || s == 5) && r.nextInt(2) == 0)
				level.addParticle(ParticleTypes.BUBBLE_POP, x + r.nextGaussian() * .06, y - .05, z + r.nextGaussian() * .06, 0, .02, 0);
			if ((s == 2 || s == 3 || s == 5 || s == 6) && r.nextInt(s == 3 || s == 6 ? 6 : 3) == 0)
				level.addParticle(ParticleTypes.CLOUD, x + r.nextGaussian() * .05, y + .05, z + r.nextGaussian() * .05, 0, .03, 0);
		} else if (form == PotteryForm.JUG && s == 1 && r.nextInt(8) == 0 && heated(level, pos))
			level.addParticle(ParticleTypes.CLOUD, x, y + .05, z, 0, .02, 0);
	}

	/** Що лишилося всередині, коли посудину розбили. */
	static ItemStack spill(PotteryForm form, int s) {
		return switch (form) {
			case MAKITRA -> s == 3 ? new ItemStack(item("tertyi_mak")) : s > 0 ? new ItemStack(item("poppy_seeds"), 2) : ItemStack.EMPTY;
			case POT -> s == 1 || s == 2 ? new ItemStack(Items.BEETROOT, 2) : s == 4 || s == 5 ? new ItemStack(Items.WHEAT, 2) : ItemStack.EMPTY;
			case JUG -> s == 2 ? new ItemStack(item("syr"), 2) : ItemStack.EMPTY;
			default -> ItemStack.EMPTY;
		};
	}

	/** Колір поверхні вмісту (ARGB) і на якій висоті він стоїть (частка висоти посудини); 0 — порожньо. */
	static int color(PotteryForm form, int s) {
		return switch (form) {
			case MAKITRA -> s == 3 ? 0xFF6E6A70 : s > 0 ? 0xFF2C2A33 : 0;
			case POT -> switch (s) {
				case 1 -> 0xFF8E1F33;
				case 2, 3 -> 0xFFB02B3C;
				case 4 -> 0xFFD6C38E;
				case 5, 6 -> 0xFFE2C46E;
				default -> 0;
			};
			case JUG -> s == 1 ? 0xFFF4F1E6 : s == 2 ? 0xFFEDE5C8 : s == 3 ? 0xFFD9A878 : 0;
			default -> 0;
		};
	}

	static float level(PotteryForm form) {
		return switch (form) {
			case MAKITRA -> .78F;
			case POT -> .8F;
			default -> .88F;
		};
	}

	// ------------------------------------------------------------------ дрібниці
	/** Чи гріє щось посудину: вогонь/піч під нею або чело печі, мангал, вогнище поруч. */
	public static boolean heated(Level level, BlockPos pos) {
		if (hot(level.getBlockState(pos.below()), true))
			return true;
		for (Direction d : Direction.Plane.HORIZONTAL)
			if (hot(level.getBlockState(pos.relative(d)), false))
				return true;
		return false;
	}

	private static boolean hot(BlockState s, boolean below) {
		var key = ForgeRegistries.BLOCKS.getKey(s.getBlock());
		String id = key == null ? "" : key.getPath();
		if (id.equals("pich_chelo") || id.equals("mangal") && s.getValue(net.mcreator.mythologyolenchik.decor.WorkBlock.STAGE) > 0 || (below && id.equals("pich")))
			return true;
		if (CampfireBlock.isLitCampfire(s))
			return true;
		if (s.getBlock() instanceof AbstractFurnaceBlock && s.getValue(AbstractFurnaceBlock.LIT))
			return true;
		return below && (s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.LAVA));
	}

	private static boolean take(Player p, ItemStack held, int n) {
		if (p.getAbilities().instabuild)
			return true;
		if (held.getCount() < n) {
			say(p, "§7Треба " + n + " шт.");
			return false;
		}
		if (!p.level().isClientSide)
			held.shrink(n);
		return true;
	}

	private static void swap(Player p, InteractionHand hand, ItemStack held, ItemStack back) {
		if (p.getAbilities().instabuild) {
			if (!p.getInventory().contains(back))
				give(p, back);
			return;
		}
		held.shrink(1);
		if (held.isEmpty())
			p.setItemInHand(hand, back);
		else
			give(p, back);
	}

	private static void give(Player p, ItemStack s) {
		if (!s.isEmpty() && !p.getInventory().add(s))
			p.drop(s, false);
	}

	private static void say(Player p, String msg) {
		if (!p.level().isClientSide)
			p.displayClientMessage(Component.literal(msg), true);
	}

	static void pop(Level level, BlockPos pos, ItemStack s) {
		if (!s.isEmpty())
			Block.popResource(level, pos, s);
	}
}
