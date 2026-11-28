package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.quest.Quests;

import java.util.function.Supplier;

/** Повідомлення селищ: розмова з жителем, дії гравця, дані для записника (вкладки «Селища» й «Таємниці»). */
public final class VillageNet {
	private VillageNet() {
	}

	public static final int BOARD_TAKE = 10, BOARD_TURN_IN = 11, BOARD_DROP = 12;

	public static void register(SimpleChannel ch, int first) {
		ch.registerMessage(first, TalkMessage.class, TalkMessage::encode, TalkMessage::decode, TalkMessage::handle);
		ch.registerMessage(first + 1, ActionMessage.class, ActionMessage::encode, ActionMessage::decode, ActionMessage::handle);
		ch.registerMessage(first + 2, JournalMessage.class, JournalMessage::encode, JournalMessage::decode, JournalMessage::handle);
		ch.registerMessage(first + 3, PlayMessage.class, PlayMessage::encode, PlayMessage::decode, PlayMessage::handle);
	}

	/** Сервер → клієнт: гру оплачено — клієнт сам заходить у сцену атракціону (так само, як при кліку по ньому). */
	public static void play(ServerPlayer sp, BlockPos pos) {
		Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new PlayMessage(pos.asLong()));
	}

	public record PlayMessage(long pos) {
		static void encode(PlayMessage m, FriendlyByteBuf b) {
			b.writeLong(m.pos);
		}

		static PlayMessage decode(FriendlyByteBuf b) {
			return new PlayMessage(b.readLong());
		}

		static void handle(PlayMessage m, Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.renderer.FairClient.enterGame(BlockPos.of(m.pos))));
			ctx.get().setPacketHandled(true);
		}
	}

	// ------------------------------------------------------------------ сервер → клієнт

	public record TalkMessage(CompoundTag data) {
		static void encode(TalkMessage m, FriendlyByteBuf b) {
			b.writeNbt(m.data);
		}

		static TalkMessage decode(FriendlyByteBuf b) {
			CompoundTag t = b.readNbt();
			return new TalkMessage(t == null ? new CompoundTag() : t);
		}

		static void handle(TalkMessage m, Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.gui.SettlerScreen.open(m.data)));
			ctx.get().setPacketHandled(true);
		}
	}

	public record JournalMessage(CompoundTag data) {
		static void encode(JournalMessage m, FriendlyByteBuf b) {
			b.writeNbt(m.data);
		}

		static JournalMessage decode(FriendlyByteBuf b) {
			CompoundTag t = b.readNbt();
			return new JournalMessage(t == null ? new CompoundTag() : t);
		}

		static void handle(JournalMessage m, Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> {
				ClientVillages.data = m.data;
				ClientVillages.version++;
			});
			ctx.get().setPacketHandled(true);
		}
	}

	/** Дані для записника (лише на клієнті). */
	public static final class ClientVillages {
		public static CompoundTag data = new CompoundTag();
		public static int version;

		private ClientVillages() {
		}
	}

	// ------------------------------------------------------------------ клієнт → сервер

	public record ActionMessage(int action, int entity, long pos, int arg) {
		static void encode(ActionMessage m, FriendlyByteBuf b) {
			b.writeVarInt(m.action);
			b.writeVarInt(m.entity);
			b.writeLong(m.pos);
			b.writeVarInt(m.arg);
		}

		static ActionMessage decode(FriendlyByteBuf b) {
			return new ActionMessage(b.readVarInt(), b.readVarInt(), b.readLong(), b.readVarInt());
		}

		static void handle(ActionMessage m, Supplier<NetworkEvent.Context> ctx) {
			ServerPlayer sp = ctx.get().getSender();
			ctx.get().enqueueWork(() -> {
				if (sp != null)
					m.run(sp);
			});
			ctx.get().setPacketHandled(true);
		}

		private void run(ServerPlayer sp) {
			if (action < 10 || action >= 100) {
				Entity e = sp.level().getEntity(entity);
				if (e instanceof SettlerEntity s && s.distanceToSqr(sp) < 100)
					Dialogue.action(sp, s, action, arg);
				return;
			}
			BlockPos p = BlockPos.of(pos);
			if (p.distSqr(sp.blockPosition()) > 100 || !(sp.level().getBlockEntity(p) instanceof NoticeBoardBlockEntity be))
				return;
			Settlement s = be.settlement(sp.serverLevel());
			if (s == null)
				return;
			SettlementData data = SettlementData.get(sp.serverLevel());
			switch (action) {
				case BOARD_TAKE -> BoardQuests.accept(sp, s, arg, data);
				case BOARD_TURN_IN -> BoardQuests.turnIn(sp, s, arg, data);
				case BOARD_DROP -> BoardQuests.abandon(sp, s, arg, data);
				default -> {
				}
			}
			be.open(sp);
		}
	}

	// ------------------------------------------------------------------ записник

	public static void syncJournal(ServerPlayer sp) {
		if (sp.connection == null)
			return;
		SettlementData data = SettlementData.get(sp.serverLevel());
		ListTag list = new ListTag();
		for (Settlement s : data.all()) {
			boolean mine = s.visitors.contains(sp.getUUID()) || s.mysteryKnown.contains(sp.getUUID());
			ListTag quests = new ListTag();
			for (BoardQuests.Quest q : s.quests)
				if (sp.getUUID().equals(q.taker)) {
					CompoundTag t = new CompoundTag();
					t.putString("T", BoardQuests.title(q));
					t.putString("X", BoardQuests.text(q));
					t.putBoolean("R", q.ready());
					quests.add(t);
				}
			ListTag reqs = new ListTag();
			ListTag people = new ListTag();
			for (Resident r : s.residents) {
				if (r.dead)
					continue;
				people.add(net.minecraft.nbt.StringTag.valueOf(r.name + " — " + r.profession.title(s.culture, r.female)));
				if (r.reqKind != 0 && sp.getUUID().equals(r.reqTaker)) {
					CompoundTag t = new CompoundTag();
					t.putString("T", r.name);
					t.putString("X", BoardQuests.requestText(r));
					reqs.add(t);
				}
			}
			mine |= !quests.isEmpty() || !reqs.isEmpty();
			if (!mine)
				continue;
			CompoundTag t = new CompoundTag();
			t.putInt("Id", s.id);
			t.putString("Name", s.name);
			t.putString("Culture", (s.city() ? "Місто · " : s.inn() ? "Корчма · " : "Село · ") + s.culture.title);
			t.putInt("Rep", s.rep(sp.getUUID()));
			t.put("TrustReasons", s.trustReasons(sp.getUUID()));
			t.putInt("Prosperity", s.prosperity);
			t.putString("Status", Growth.status(s));
			t.putString("Service", Village.serviceName(s.culture) + ". " + Festivals.next(sp.level(), s.culture));
			t.putInt("Dist", (int) Math.sqrt(s.center.distSqr(sp.blockPosition())));
			t.putInt("X", s.center.getX());
			t.putInt("Z", s.center.getZ());
			t.put("Quests", quests);
			t.put("Requests", reqs);
			t.put("People", people);
			if (s.mystery != Mystery.NONE && s.mysteryKnown.contains(sp.getUUID())) {
				t.putString("MTitle", s.mystery.title);
				t.putString("MText", Mystery.journal(s));
				t.put("MSteps", Mystery.steps(s, sp));
				t.putBoolean("MSolved", Mystery.solved(s));
				t.putBoolean("MHero", sp.getUUID().equals(s.mysteryHero));
			}
			list.add(t);
		}
		CompoundTag all = new CompoundTag();
		all.put("V", list);
		all.put("Chronicle", net.mcreator.mythologyolenchik.quest.QuestPresentation.history(sp));
		Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new JournalMessage(all));
	}

	public static ListTag list(CompoundTag t, String key) {
		return t.getList(key, Tag.TAG_COMPOUND);
	}
}
