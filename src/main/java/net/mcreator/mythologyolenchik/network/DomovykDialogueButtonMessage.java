package net.mcreator.mythologyolenchik.network;

import net.minecraftforge.network.NetworkEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.FriendlyByteBuf;
import net.mcreator.mythologyolenchik.procedures.DomovykDialogueButtonProcedure;
import java.util.function.Supplier;

public class DomovykDialogueButtonMessage {
	private final int buttonID, entityID;

	public DomovykDialogueButtonMessage(FriendlyByteBuf buffer) {
		this.buttonID = buffer.readInt();
		this.entityID = buffer.readInt();
	}

	public DomovykDialogueButtonMessage(int buttonID, int entityID) {
		this.buttonID = buttonID;
		this.entityID = entityID;
	}

	public static void buffer(DomovykDialogueButtonMessage message, FriendlyByteBuf buffer) {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.entityID);
	}

	public static void handler(DomovykDialogueButtonMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
		NetworkEvent.Context context = contextSupplier.get();
		context.enqueueWork(() -> {
			Player entity = context.getSender();
			if (entity != null) {
				Level world = entity.level();
				Entity domovyk = world.getEntity(message.entityID);
				DomovykDialogueButtonProcedure.execute(world, domovyk, entity, message.buttonID);
			}
		});
		context.setPacketHandled(true);
	}
}
