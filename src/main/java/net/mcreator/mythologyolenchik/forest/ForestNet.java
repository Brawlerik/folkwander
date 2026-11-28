package net.mcreator.mythologyolenchik.forest;

import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** Мережа лісу: імла, тиша, живі стежки на карті та діалоги. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForestNet {
	private static final String PROTOCOL = "4";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("mythology_olenchik", "forest"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

	private ForestNet() {
	}

	@SubscribeEvent
	public static void init(FMLCommonSetupEvent e) {
		CHANNEL.messageBuilder(State.class, 0, net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT).encoder(State::encode).decoder(State::decode).consumerNetworkThread(State::handle).add();
		CHANNEL.messageBuilder(ForestTalk.Open.class, 1, net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT).encoder(ForestTalk.Open::encode).decoder(ForestTalk.Open::decode).consumerNetworkThread(ForestTalk.Open::handle).add();
		CHANNEL.messageBuilder(ForestTalk.Answer.class, 2, net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER).encoder(ForestTalk.Answer::encode).decoder(ForestTalk.Answer::decode).consumerNetworkThread(ForestTalk.Answer::handle).add();
		CHANNEL.messageBuilder(net.mcreator.mythologyolenchik.settlement.OldMap.View.class, 4, net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT).encoder(net.mcreator.mythologyolenchik.settlement.OldMap.View::encode).decoder(net.mcreator.mythologyolenchik.settlement.OldMap.View::decode).consumerNetworkThread(net.mcreator.mythologyolenchik.settlement.OldMap.View::handle).add();
		CHANNEL.messageBuilder(ForestMap.MapData.class, 3, net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT).encoder(ForestMap.MapData::encode).decoder(ForestMap.MapData::decode).consumerNetworkThread(ForestMap.MapData::handle).add();
	}

	static void sendMap(ServerPlayer p, ForestMap.MapData map) {
		if (p.connection != null) CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), map);
	}

	public static void send(ServerPlayer p, State s) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), s);
	}

	public record State(float illusion, float clear, boolean hush) {
		void encode(FriendlyByteBuf b) {
			b.writeFloat(illusion);
			b.writeFloat(clear);
			b.writeBoolean(hush);
		}

		static State decode(FriendlyByteBuf b) {
			return new State(b.readFloat(), b.readFloat(), b.readBoolean());
		}

		void handle(Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.ForestFog.apply(this)));
			ctx.get().setPacketHandled(true);
		}
	}
}
