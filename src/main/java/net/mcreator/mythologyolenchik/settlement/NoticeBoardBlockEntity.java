package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.network.PacketDistributor;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.quest.Quests;

import javax.annotation.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * Серце селища. Генератор кладе сюди народ, зерно, радіус і перелік будівель; при першому тіку на сервері
 * селище реєструється в SettlementData й отримує назву. Далі дошка «живить» селище, поки її чанк завантажено:
 * заселяє будівлі, оновлює оголошення, б'є в дзвін на службу, кличе чумаків, рухає таємницю й будівництво.
 */
public class NoticeBoardBlockEntity extends BlockEntity {
	@Nullable
	private String culture;
	private long seed;
	private int radius = 48;
	private ListTag buildings = new ListTag();
	private int settlementId = -1;
	private int ticks;

	public NoticeBoardBlockEntity(BlockPos pos, BlockState state) {
		super(SettlementContent.noticeBoardEntity, pos, state);
	}

	void setup(Culture c, long seed, int radius, ListTag buildings) {
		this.culture = c.id;
		this.seed = seed;
		this.radius = Math.max(16, radius);
		this.buildings = buildings.copy();
		setChanged();
	}

	void serverTick() {
		if (!(level instanceof ServerLevel sl))
			return;
		if (settlementId < 0) {
			if (culture != null) {
				Settlement s = register(sl);
				if (s != null)
					VillageLife.populateAll(sl, s, SettlementData.get(sl));
			}
			return;
		}
		if (++ticks % 20 != 0)
			return;
		SettlementData data = SettlementData.get(sl);
		Settlement s = data.byId(settlementId);
		if (s == null) {
			settlementId = -1;
			return;
		}
		VillageLife.tick(sl, s, data, ticks / 20);
	}

	@Nullable
	Settlement settlement(ServerLevel sl) {
		return register(sl);
	}

	private Settlement register(ServerLevel sl) {
		SettlementData data = SettlementData.get(sl);
		if (settlementId >= 0) {
			Settlement s = data.byId(settlementId);
			if (s != null)
				return s;
		}
		if (culture == null) {
			Culture c = Culture.forBiome(sl.getBiome(worldPosition));
			culture = (c == null ? Culture.NADDNIPRO : c).id;
			seed = worldPosition.asLong();
		}
		Settlement s = data.register(worldPosition, Culture.byId(culture), seed, radius, SettlementData.Building.loadList(buildings));
		if (!s.extra.contains("Streets")) {
			int[] st = SettlementData.Building.streets(buildings);
			if (st.length > 0) {
				s.extra.putIntArray("Streets", st);
				data.changed();
			}
		}
		if (!s.extra.contains("City"))
			for (net.minecraft.nbt.Tag t : buildings)
				if (t instanceof net.minecraft.nbt.CompoundTag c && c.contains("City")) {
					s.extra.putBoolean("City", true);
					s.extra.putIntArray("Wall", c.getIntArray("City"));
					data.changed();
					CityWatch.forget();
				}
		settlementId = s.id;
		setChanged();
		return s;
	}

	void open(ServerPlayer sp) {
		ServerLevel sl = sp.serverLevel();
		Settlement s = register(sl);
		SettlementData data = SettlementData.get(sl);
		BoardQuests.refresh(sl, s, data);
		Community.notices(s, Village.day(sl), data);
		Map<BuildingType, Integer> counts = new EnumMap<>(BuildingType.class);
		for (SettlementData.Building b : s.buildings)
			if (!b.reserved())
				counts.merge(b.type(), 1, Integer::sum);
		StringBuilder sb = new StringBuilder();
		counts.forEach((t, n) -> {
			if (t == BuildingType.SQUARE)
				return;
			if (sb.length() > 0)
				sb.append(", ");
			sb.append(t.title).append(n > 1 ? " ×" + n : "");
		});
		if (sb.length() == 0)
			sb.append("лише ця дошка");
		int alive = 0;
		for (SettlementData.Resident r : s.residents)
			if (!r.dead)
				alive++;
		CompoundTag t = new CompoundTag();
		t.putLong("Pos", worldPosition.asLong());
		t.putString("Name", s.name);
		t.putString("Culture", s.culture.title);
		t.putInt("Rep", s.rep(sp.getUUID()));
		t.putInt("Prosperity", s.prosperity);
		t.putInt("People", alive);
		t.putString("Buildings", sb.toString());
		t.putString("Status", Growth.status(s) + " " + Community.facetsLine(s) + Community.projectLine(s));
		Caravans.parcels(sp, s, data);
		t.putString("Service", Village.serviceName(s.culture) + ". Сьогодні " + Village.DAYS[Village.weekday(sl)] + ".");
		t.putString("Festival", Festivals.next(sl, s.culture, false));
		ListTag ql = new ListTag(), news = new ListTag();
		for (BoardQuests.Quest q : s.quests) {
			if (q.type == BoardQuests.Type.NOTICE) {
				// оголошення — це новина громади, а не завдання: без нагороди й кнопок
				CompoundTag nt = new CompoundTag();
				nt.putString("T", q.targetName);
				nt.putString("X", BoardQuests.text(q));
				news.add(nt);
				continue;
			}
			CompoundTag qt = new CompoundTag();
			qt.putInt("Id", q.id);
			qt.putString("T", BoardQuests.title(q));
			qt.putString("X", BoardQuests.text(q));
			qt.putInt("R", BoardQuests.copperReward(q));
			int st = q.taker == null ? 0 : sp.getUUID().equals(q.taker) ? 1 : 2;
			if (st == 1 && (q.type == BoardQuests.Type.LETTER || BoardQuests.contactAvailable(s, q)))
				st = 3; // лист: здається в іншому селищі
			qt.putInt("S", st);
			ql.add(qt);
		}
		t.put("Quests", ql);
		t.put("News", news);
		if (s.visitors.add(sp.getUUID()))
			data.changed();
		Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new BoardMessage(t));
	}

	@Override
	public void load(CompoundTag t) {
		super.load(t);
		culture = t.contains("Culture") ? t.getString("Culture") : null;
		seed = t.getLong("Seed");
		radius = t.contains("Radius") ? t.getInt("Radius") : 48;
		buildings = t.getList("Buildings", Tag.TAG_COMPOUND);
		settlementId = t.contains("Settlement") ? t.getInt("Settlement") : -1;
	}

	@Override
	protected void saveAdditional(CompoundTag t) {
		super.saveAdditional(t);
		if (culture != null)
			t.putString("Culture", culture);
		t.putLong("Seed", seed);
		t.putInt("Radius", radius);
		if (settlementId < 0)
			t.put("Buildings", buildings);
		t.putInt("Settlement", settlementId);
	}
}
