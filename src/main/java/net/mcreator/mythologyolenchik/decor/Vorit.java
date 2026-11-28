package net.mcreator.mythologyolenchik.decor;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Підйомний воріт (ТЗ V.6) — універсальний механізм, не лише реквізит «Вія». Барабан на двох опорах із хрестовим
 * руків'ям; «заслона» — те, чим він керує: дерев'яна ґрата з залізом ({@link #ZASLONA_ID}), залізні ґрати, а також
 * плита-підйомник із тих самих блоків. Заслона шукається поруч (до 3 блоків убік, до 8 униз) і рухається вся разом —
 * по ряду за раз, поки барабан накручує ланцюг, зі скрипом; не стрибає. Над заслоною має бути порожній паз, куди
 * вона йде вгору.
 * <ul>
 * <li>справний — ПКМ порожньою рукою: піднімати / опускати; ПКМ під час руху — зупинити (собачка тримає);</li>
 * <li>поламаний — не крутиться; ремонт — залізний зливок;</li>
 * <li>заблокований — у барабані клин: Shift+ПКМ паличкою вставити або вийняти.</li>
 * </ul>
 */
public class Vorit {
	public static final String ZASLONA_ID = "zaslona";
	public static final int OK = 0, BROKEN = 1, LOCKED = 2;
	public static final IntegerProperty STATE = IntegerProperty.create("state", 0, 2), TURN = IntegerProperty.create("turn", 0, 3),
			MOTION = IntegerProperty.create("motion", 0, 2);
	public static final BooleanProperty RAISED = BooleanProperty.create("raised");
	/** Тиків на крок барабана (заслона — ряд за два кроки); найдалі, куди може піти. */
	static final int TICKS = 5, MAX_ROWS = 10;

	public static class WinchBlock extends DecorBlock {
		public WinchBlock(BlockBehaviour.Properties props) {
			super(props, 0, 0, new double[][] {{0, 0, 5, 16, 13, 11}});
			registerDefaultState(defaultBlockState().setValue(STATE, OK).setValue(TURN, 0).setValue(MOTION, 0).setValue(RAISED, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			super.createBlockStateDefinition(b);
			b.add(STATE, TURN, MOTION, RAISED);
		}

		@Override
		public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
			ItemStack held = p.getItemInHand(hand);
			int s = st.getValue(STATE);
			if (held.is(Items.STICK) && p.isShiftKeyDown() && s != BROKEN) {
				if (!level.isClientSide) {
					boolean lock = s == OK;
					level.setBlock(pos, st.setValue(STATE, lock ? LOCKED : OK).setValue(MOTION, 0), 3);
					level.playSound(null, pos, lock ? SoundEvents.WOOD_PLACE : SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, .8F, .8F);
					say(p, lock ? "§7Клин у барабані — воріт застопорено." : "§7Клин вийнято — воріт знову крутиться.");
				}
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
			if (s == BROKEN) {
				if (held.is(Items.IRON_INGOT)) {
					if (!level.isClientSide) {
						if (!p.getAbilities().instabuild)
							held.shrink(1);
						level.setBlock(pos, st.setValue(STATE, OK), 3);
						level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .5F, 1.3F);
						say(p, "§7Нову собачку вклепано — воріт справний.");
					}
				} else if (!level.isClientSide)
					say(p, "§7Воріт поламаний: тріснула собачка на храповику. Полагодити — залізним зливком.");
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
			if (s == LOCKED) {
				if (!level.isClientSide)
					say(p, "§7Барабан застопорено клином. Shift+ПКМ паличкою — вийняти.");
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
			if (!held.isEmpty())
				return InteractionResult.PASS;
			if (!level.isClientSide) {
				if (st.getValue(MOTION) != 0) {
					level.setBlock(pos, st.setValue(MOTION, 0), 3);
					level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .9F, .6F);
					return InteractionResult.SUCCESS;
				}
				Set<BlockPos> gate = gate(level, pos);
				if (gate.isEmpty()) {
					say(p, "§7Воротові нема чого піднімати: постав поруч заслону (ґрату) чи залізні ґрати.");
					return InteractionResult.SUCCESS;
				}
				boolean up = !st.getValue(RAISED);
				if (!canMove(level, gate, up)) {
					up = !up; // уже до краю — крутимо назад
					if (!canMove(level, gate, up)) {
						say(p, "§7Заслона не зрушить: над нею має бути порожній паз, а під нею — місце, куди опуститись.");
						return InteractionResult.SUCCESS;
					}
				}
				level.setBlock(pos, st.setValue(MOTION, up ? 1 : 2).setValue(RAISED, up), 3);
				level.scheduleTick(pos, this, TICKS);
				level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, .8F, .7F);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}

		@Override
		public void tick(BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
			int m = st.getValue(MOTION);
			if (m == 0 || st.getValue(STATE) != OK)
				return;
			int turn = (st.getValue(TURN) + (m == 1 ? 1 : 3)) % 4;
			BlockState next = st.setValue(TURN, turn);
			level.playSound(null, pos, r.nextBoolean() ? SoundEvents.CHAIN_STEP : SoundEvents.WOOD_HIT, SoundSource.BLOCKS, .5F, .55F + r.nextFloat() * .15F);
			// на кожен другий крок барабана — заслона на ряд
			if (turn % 2 == 0) {
				Set<BlockPos> gate = gate(level, pos);
				boolean up = m == 1;
				if (gate.isEmpty() || !canMove(level, gate, up) || rowsMoved(level, pos, gate, up)) {
					level.setBlock(pos, next.setValue(MOTION, 0), 3);
					level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1F, .5F);
					return;
				}
				move(level, gate, up);
				level.playSound(null, gate.iterator().next(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, .35F, .5F);
			}
			level.setBlock(pos, next, 3);
			level.scheduleTick(pos, this, TICKS);
		}

		/** Запобіжник: заслона не їде вище за воріт + MAX_ROWS чи нижче за воріт − MAX_ROWS. */
		private static boolean rowsMoved(Level level, BlockPos winch, Set<BlockPos> gate, boolean up) {
			int top = Integer.MIN_VALUE, bottom = Integer.MAX_VALUE;
			for (BlockPos g : gate) {
				top = Math.max(top, g.getY());
				bottom = Math.min(bottom, g.getY());
			}
			return up ? bottom > winch.getY() + 4 || top >= winch.getY() + MAX_ROWS : bottom <= winch.getY() - MAX_ROWS;
		}
	}

	static void say(Player p, String s) {
		p.displayClientMessage(Component.literal(s), true);
	}

	/** Чи блок — частина заслони. */
	public static boolean isGate(BlockState s) {
		return s.is(Blocks.IRON_BARS) || s.getBlock() == RuralProps.zaslona;
	}

	/** Найближча заслона біля воротa (одна зв'язна група, до 64 блоків). */
	static Set<BlockPos> gate(Level level, BlockPos winch) {
		BlockPos start = null;
		double best = Double.MAX_VALUE;
		for (BlockPos q : BlockPos.betweenClosed(winch.offset(-3, -8, -3), winch.offset(3, 3, 3)))
			if (isGate(level.getBlockState(q)) && q.distSqr(winch) < best) {
				best = q.distSqr(winch);
				start = q.immutable();
			}
		Set<BlockPos> out = new HashSet<>();
		if (start == null)
			return out;
		Block kind = level.getBlockState(start).getBlock();
		ArrayDeque<BlockPos> todo = new ArrayDeque<>();
		todo.add(start);
		out.add(start);
		while (!todo.isEmpty() && out.size() < 64) {
			BlockPos c = todo.poll();
			for (Direction d : Direction.values()) {
				BlockPos n = c.relative(d);
				if (!out.contains(n) && level.getBlockState(n).getBlock() == kind) {
					out.add(n);
					todo.add(n);
				}
			}
		}
		return out;
	}

	/** Верх і низ кожного стовпчика заслони. */
	private static Map<Long, int[]> columns(Set<BlockPos> gate) {
		Map<Long, int[]> cols = new HashMap<>();
		for (BlockPos g : gate) {
			long k = BlockPos.asLong(g.getX(), 0, g.getZ());
			int[] c = cols.computeIfAbsent(k, x -> new int[] {Integer.MAX_VALUE, Integer.MIN_VALUE});
			c[0] = Math.min(c[0], g.getY());
			c[1] = Math.max(c[1], g.getY());
		}
		return cols;
	}

	static boolean canMove(Level level, Set<BlockPos> gate, boolean up) {
		for (var e : columns(gate).entrySet()) {
			BlockPos b = BlockPos.of(e.getKey());
			BlockPos to = new BlockPos(b.getX(), up ? e.getValue()[1] + 1 : e.getValue()[0] - 1, b.getZ());
			BlockState s = level.getBlockState(to);
			if (!(s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty()))
				return false;
		}
		return true;
	}

	/** Зсунути всю заслону на ряд: новий ряд з'являється з одного боку, з іншого — звільняється; що стоїть зверху — їде з нею. */
	static void move(Level level, Set<BlockPos> gate, boolean up) {
		Map<Long, int[]> cols = columns(gate);
		if (up) {
			AABB top = null;
			for (var e : cols.entrySet()) {
				BlockPos b = BlockPos.of(e.getKey());
				AABB a = new AABB(b.getX(), e.getValue()[1] + 1, b.getZ(), b.getX() + 1, e.getValue()[1] + 2.5, b.getZ() + 1);
				top = top == null ? a : top.minmax(a);
			}
			if (top != null)
				for (Entity en : level.getEntities((Entity) null, top, en -> en.onGround()))
					en.setPos(en.getX(), en.getY() + 1.0, en.getZ());
		}
		List<BlockPos> placed = new java.util.ArrayList<>();
		for (var e : cols.entrySet()) {
			BlockPos b = BlockPos.of(e.getKey());
			BlockPos topP = new BlockPos(b.getX(), e.getValue()[1], b.getZ()), botP = new BlockPos(b.getX(), e.getValue()[0], b.getZ());
			BlockState st = level.getBlockState(up ? botP : topP);
			BlockPos to = up ? topP.above() : botP.below(), from = up ? botP : topP;
			level.setBlock(to, st, 2);
			level.setBlock(from, Blocks.AIR.defaultBlockState(), 3);
			placed.add(to);
		}
		// ґрати з'єднуються з сусідами вже на новому місці
		for (BlockPos q : placed)
			level.setBlock(q, Block.updateFromNeighbourShapes(level.getBlockState(q), level, q), 3);
	}
}
