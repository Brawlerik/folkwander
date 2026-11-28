package net.mcreator.mythologyolenchik.quest;

import java.util.function.Supplier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class QuestPresentation {
	public static final int START = 0, CLUE = 1, FINISH = 2, ERRAND = 3, LEVEL = 4;
	private static final int HISTORY_LIMIT = 120;
	private static final String CHRONICLE = "MOChronicle";
	private static final ForgeConfigSpec SPEC;
	public static final ForgeConfigSpec.BooleanValue NOTICES, ANIMATION;
	public static final ForgeConfigSpec.DoubleValue VOLUME;

	static {
		ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
		NOTICES = builder.define("questNotices", true);
		ANIMATION = builder.define("animateQuestNotices", true);
		VOLUME = builder.defineInRange("questNoticeVolume", .6, 0, 1);
		SPEC = builder.build();
	}

	private QuestPresentation() {
	}

	public static void registerConfig() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SPEC, "mythology_olenchik-quest-ui.toml");
	}

	public static void register(SimpleChannel channel) {
		channel.messageBuilder(Notice.class, 10, NetworkDirection.PLAY_TO_CLIENT)
				.encoder(Notice::encode).decoder(Notice::decode).consumerMainThread(Notice::receive).add();
	}

	public static void show(ServerPlayer player, int kind, String title, String detail) {
		if (player.connection != null)
			Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Notice(kind, title, detail));
	}

	public static ListTag history(ServerPlayer player) {
		return Quests.persisted(player).getList(CHRONICLE, Tag.TAG_COMPOUND);
	}

	public static void record(ServerPlayer player, String source, String title, String result, String reward) {
		CompoundTag persisted = Quests.persisted(player);
		ListTag history = persisted.getList(CHRONICLE, Tag.TAG_COMPOUND);
		CompoundTag entry = new CompoundTag();
		entry.putString("Source", source);
		entry.putString("Title", title);
		entry.putString("Result", result);
		entry.putString("Reward", reward);
		entry.putLong("Day", player.level().getDayTime() / 24000 + 1);
		history.add(entry);
		while (history.size() > HISTORY_LIMIT)
			history.remove(0);
		persisted.put(CHRONICLE, history);
	}

	public record Notice(int kind, String title, String detail) {
		static void encode(Notice msg, FriendlyByteBuf buf) {
			buf.writeVarInt(msg.kind);
			buf.writeUtf(msg.title);
			buf.writeUtf(msg.detail);
		}

		static Notice decode(FriendlyByteBuf buf) {
			return new Notice(buf.readVarInt(), buf.readUtf(), buf.readUtf());
		}

		static void receive(Notice msg, Supplier<NetworkEvent.Context> ctx) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.gui.QuestBanner.receive(msg));
			ctx.get().setPacketHandled(true);
		}
	}
}
