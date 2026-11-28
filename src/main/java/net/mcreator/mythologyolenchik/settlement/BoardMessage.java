package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.network.NetworkEvent;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;

import java.util.function.Supplier;

/** Сервер → клієнт: відкрити (оновити) дошку оголошень селища. */
public record BoardMessage(CompoundTag data) {
	public static void encode(BoardMessage m, FriendlyByteBuf buf) {
		buf.writeNbt(m.data);
	}

	public static BoardMessage decode(FriendlyByteBuf buf) {
		CompoundTag t = buf.readNbt();
		return new BoardMessage(t == null ? new CompoundTag() : t);
	}

	public static void handle(BoardMessage m, Supplier<NetworkEvent.Context> ctx) {
		ctx.get().enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
				() -> () -> net.mcreator.mythologyolenchik.client.gui.NoticeBoardScreen.open(m.data)));
		ctx.get().setPacketHandled(true);
	}
}
