package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import net.mcreator.mythologyolenchik.hut.HutKind;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraftforge.fml.ModList;

public final class HutCabinPreview {
    private HutCabinPreview() { }

    public static ListTag pieces(HutKind kind) {
        String template = kind.templates()[0];
        var file = ModList.get().getModFileById("mythology_olenchik").getFile();
        try (var in = Files.newInputStream(file.findResource("data", "mythology_olenchik", "structures", template + ".nbt"))) {
            return cabinPieces(kind, NbtIo.readCompressed(in));
        } catch (IOException ex) {
            LogUtils.getLogger().warn("Could not load hut preview for {}", template, ex);
            return new ListTag();
        }
    }

    static ListTag cabinPieces(HutKind kind, CompoundTag structure) {
        ListTag pieces = new ListTag();
        ListTag palette = structure.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = structure.getList("blocks", Tag.TAG_COMPOUND);
        // The structure's heart is on the floor, at local X=0, Y=0, Z=0.
        int minX = kind.minX();
        int minZ = kind.minZ();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            CompoundTag state = palette.getCompound(block.getInt("state"));
            String name = state.getString("Name");
            if (name.equals("minecraft:air") || name.equals("minecraft:structure_void") || name.equals("minecraft:jigsaw"))
                continue;
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            CompoundTag piece = new CompoundTag();
            piece.putByte("x", (byte) (pos.getInt(0) + minX));
            piece.putByte("y", (byte) pos.getInt(1));
            piece.putByte("z", (byte) (pos.getInt(2) + minZ));
            piece.put("state", state);
            pieces.add(piece);
        }
        return pieces;
    }
}
