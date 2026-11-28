package net.mcreator.mythologyolenchik.hut;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Difficulty;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import java.util.WeakHashMap;
import java.util.Set;
import java.util.Collections;

/**
 * Серце хатинки. Вночі, як підійде чужий, хата встає й іде блукати; удень інколи переїжджає на нове місце;
 * болотяна (бос) встає, щойно хтось підійде. Колір ніг живе тут і переїжджає разом із хатою.
 */
public class HutHeartBlockEntity extends BlockEntity {
	/** Усі серця, що зараз тікають, — щоб швидко знайти хату за зламаним блоком чи за закляттям. */
	public static final Set<HutHeartBlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

	/** Колір ніг (0..3), -1 — ще не вибрано. */
	public int color = -1;
	/** Хата стоїть на своїх ногах (переможена болотяна) — її сутність поруч, сама не встає. */
	public boolean perched;
	/** Хазяйку (бабусю-відьму) вже поселено. */
	public boolean witchSpawned;
	/** Перевірено, що хата не сидить у ямі (після генерації світу). */
	public boolean grounded;
	/** Життя хати: характер, господиня, пам'ять про гостей, сон, пригоди (див. HutLife). Їде разом із хатою. */
	public CompoundTag life = new CompoundTag();

	public HutHeartBlockEntity(BlockPos pos, BlockState state) {
		super(HutContent.heartEntity, pos, state);
	}

	public HutKind kind() {
		return getBlockState().getValue(HutHeartBlock.KIND);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, HutHeartBlockEntity be) {
		LOADED.add(be);
		if (be.color < 0) {
			be.color = level.random.nextInt(4);
			be.setChanged();
		}
		if (!be.grounded && level instanceof ServerLevel gsl) {
			be.grounded = true;
			be.setChanged();
			int sunk = sunkDepth(gsl, pos, state.getValue(HutHeartBlock.KIND), state.getValue(HutHeartBlock.FACING));
			if (sunk > 0) {
				HutEntity.lift(gsl, pos, sunk);
				return;
			}
			// біля села чи чумацького шляху хаті не місце — вона сама піде геть
			if (state.getValue(HutHeartBlock.KIND) != HutKind.BOSS && net.mcreator.mythologyolenchik.settlement.Roads.civilised(gsl, pos, 56)) {
				HutEntity.wake(gsl, pos, HutEntity.RELOCATE, null);
				return;
			}
		}
		if (!be.witchSpawned && level instanceof ServerLevel wsl) {
			be.witchSpawned = true;
			be.setChanged();
			HutWitchEntity.spawnIn(wsl, pos, state.getValue(HutHeartBlock.KIND), state.getValue(HutHeartBlock.FACING));
		}
		if (level instanceof ServerLevel lsl && !be.isRemoved()) {
			if (HutLife.tick(lsl, pos, be))
				return; // хата щойно встала чи переїхала
		}
		if (be.isRemoved() || be.perched || (level.getGameTime() + pos.asLong()) % 100 != 0 || !(level instanceof ServerLevel sl))
			return;
		if (HutLife.busy(be))
			return; // триває пригода — хата не блукає
		HutKind kind = state.getValue(HutHeartBlock.KIND);
		boolean peaceful = sl.getDifficulty() == Difficulty.PEACEFUL;
		Player near = null;
		double nearest = Double.MAX_VALUE;
		for (Player p : sl.players()) {
			if (p.isCreative() || p.isSpectator())
				continue;
			double d = p.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
			if (HutEntity.inHut(sl, pos, p.blockPosition()))
				return; // гість у хаті — хата не встане з ним усередині
			if (d < nearest) {
				nearest = d;
				near = p;
			}
		}
		if (kind == HutKind.BOSS) {
			if (!peaceful && near != null && nearest < 20 * 20)
				HutEntity.wake(sl, pos, HutEntity.BOSS, near);
			return;
		}
		if (sl.isNight()) {
			if (!peaceful && near != null && nearest < 20 * 20 && !HutEntity.isFriend(near) && sl.random.nextInt(5) == 0 && HutLife.mayRoam(sl, be, near, Math.sqrt(nearest)))
				HutEntity.wake(sl, pos, HutEntity.WANDER, null);
		} else if (near != null && nearest > 14 * 14 && nearest < 64 * 64 && sl.random.nextInt(90) == 0) {
			// удень, поки ніхто не стоїть поруч, — інколи переїжджає (видно здалеку)
			HutEntity.wake(sl, pos, HutEntity.RELOCATE, null);
		}
	}

	/**
	 * На скільки блоків підлога хати нижча за землю, на якій вона стоїть (медіана під хатою й на 6 блоків довкола).
	 * Землю беремо з генератора — таку, якою вона була до того, як світ підрізав схил під хату (інакше яма сама себе
	 * міряє й хата лишається вкопаною). 0 — стоїть як слід.
	 */
	private static int sunkDepth(ServerLevel level, BlockPos heart, HutKind kind, net.minecraft.core.Direction facing) {
		java.util.List<Integer> hs = new java.util.ArrayList<>();
		for (int lx = kind.minX() - 6; lx <= kind.maxX() + 6; lx += 2)
			for (int lz = kind.minZ() - 6; lz <= kind.maxZ() + 6; lz += 2) {
				BlockPos c = HutEntity.worldPos(heart, facing, lx, 0, lz);
				int g = HutEntity.natural(level, c.getX(), c.getZ());
				if (g == Integer.MIN_VALUE)
					continue;
				hs.add(g);
			}
		if (hs.size() < 8)
			return 0;
		java.util.Collections.sort(hs);
		int sunk = hs.get(hs.size() / 2) - heart.getY();
		return sunk >= 1 && sunk <= 24 ? sunk : 0;
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putInt("LegColor", color);
		tag.putBoolean("Perched", perched);
		tag.putBoolean("WitchSpawned", witchSpawned);
		tag.putBoolean("Grounded", grounded);
		tag.put("Life", life);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		color = tag.contains("LegColor") ? tag.getInt("LegColor") : -1;
		perched = tag.getBoolean("Perched");
		witchSpawned = tag.getBoolean("WitchSpawned");
		grounded = tag.getBoolean("Grounded");
		life = tag.getCompound("Life");
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		LOADED.remove(this);
	}
}
