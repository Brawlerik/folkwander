package net.mcreator.mythologyolenchik.quest;

import net.minecraft.nbt.CompoundTag;

/** Квести цього гравця на клієнті (останнє, що надіслав сервер). version росте з кожним оновленням — щоб екрани знали, коли перемалюватися. */
public final class ClientQuests {
	public static CompoundTag data = new CompoundTag();
	public static int version = 0;

	private ClientQuests() {
	}
}
