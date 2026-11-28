package net.mcreator.mythologyolenchik.network;

import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.mcreator.mythologyolenchik.MythologyOlenchikMod;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.function.BiConsumer;

@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD)
public class MythologyOlenchikModMessages {
	private static final String PROTOCOL_VERSION = "1";
	public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(new ResourceLocation(MythologyOlenchikMod.MODID, "messages"), () -> PROTOCOL_VERSION, PROTOCOL_VERSION::equals, PROTOCOL_VERSION::equals);
	private static int id = 0;

	public static <T> void addNetworkMessage(Class<T> messageType, BiConsumer<T, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, T> decoder, BiConsumer<T, Supplier<NetworkEvent.Context>> messageConsumer) {
		INSTANCE.registerMessage(id++, messageType, encoder, decoder, messageConsumer);
	}

	@SubscribeEvent
	public static void init(FMLCommonSetupEvent event) {
		addNetworkMessage(DomovykDialogueButtonMessage.class, DomovykDialogueButtonMessage::buffer, DomovykDialogueButtonMessage::new, DomovykDialogueButtonMessage::handler);
	}
}