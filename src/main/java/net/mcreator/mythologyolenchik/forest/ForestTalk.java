package net.mcreator.mythologyolenchik.forest;

import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** Розмова з лісовими мешканцями: сервер показує текст і варіанти, клієнт повертає вибір. */
public final class ForestTalk {
	private ForestTalk() {
	}

	static void open(ServerPlayer p, int entity, String speaker, String text, String[] options) {
		if (entity >= 0)
			net.mcreator.mythologyolenchik.talk.Talk.hold(p.serverLevel().getEntity(entity), p);
		ForestNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Open(entity, speaker, text, options));
	}

	/** Сервер → клієнт: відкрити розмову. Текст можна ділити на сторінки знаком «|». */
	public record Open(int entity, String speaker, String text, String[] options) {
		void encode(FriendlyByteBuf b) {
			b.writeInt(entity);
			b.writeUtf(speaker, 256);
			b.writeUtf(text, 8192);
			b.writeByte(options.length);
			for (String o : options)
				b.writeUtf(o, 512);
		}

		static Open decode(FriendlyByteBuf b) {
			int e = b.readInt();
			String s = b.readUtf(256), t = b.readUtf(8192);
			String[] o = new String[b.readByte()];
			for (int i = 0; i < o.length; i++)
				o[i] = b.readUtf(512);
			return new Open(e, s, t, o);
		}

		void handle(Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.gui.ForestTalkScreen.open(this)));
			ctx.get().setPacketHandled(true);
		}
	}

	/** Клієнт → сервер: вибраний варіант. */
	public record Answer(int entity, int index) {
		void encode(FriendlyByteBuf b) {
			b.writeInt(entity);
			b.writeByte(index);
		}

		static Answer decode(FriendlyByteBuf b) {
			return new Answer(b.readInt(), b.readByte());
		}

		void handle(Supplier<NetworkEvent.Context> ctx) {
			ServerPlayer p = ctx.get().getSender();
			ctx.get().enqueueWork(() -> {
				if (p != null)
					ForestStory.answer(p, entity, index);
			});
			ctx.get().setPacketHandled(true);
		}
	}
}
