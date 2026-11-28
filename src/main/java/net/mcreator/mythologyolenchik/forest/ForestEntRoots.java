package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Енти, що вросли деревом. Кожне таке дерево пам'ятає свої колоди й листя: рубонеш будь-яку його колоду — і воно
 * прокидається знову, а не ламається як звичайне. Зберігається зі світом, тож переживає перезаходи; одне дерево —
 * один ент (запис знімається до того, як ент встає, тому двох з одного дерева не буває).
 */
public final class ForestEntRoots extends SavedData {
    private static final String NAME = "mythology_olenchik_ent_roots";

    static final class Sleeper {
        BlockPos base;
        int skin;
        boolean dream;
        /** Для «наснилих» дерев — коли ліс прибере їх сам (ForestEdits). */
        long until;
        final List<BlockPos> at = new ArrayList<>();
        final List<BlockState> states = new ArrayList<>();
    }

    private final List<Sleeper> all = new ArrayList<>();
    private final Map<Long, Sleeper> index = new HashMap<>();

    static ForestEntRoots get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(t -> load(level, t), ForestEntRoots::new, NAME);
    }

    void add(Sleeper s) {
        all.add(s);
        for (BlockPos p : s.at) index.put(p.asLong(), s);
        setDirty();
    }

    void remove(Sleeper s) {
        all.remove(s);
        for (BlockPos p : s.at) index.remove(p.asLong(), s);
        setDirty();
    }

    /** Чиє це дерево; застарілі (ліс уже прибрав «наснилі») відкидаються. */
    Sleeper find(ServerLevel level, BlockPos pos) {
        Sleeper s = index.get(pos.asLong());
        if (s == null) return null;
        if (s.dream && level.getGameTime() > s.until) {
            remove(s);
            return null;
        }
        return s;
    }

    List<Sleeper> near(ServerLevel level, BlockPos pos, double radius) {
        List<Sleeper> out = new ArrayList<>();
        for (Sleeper s : new ArrayList<>(all)) {
            if (s.dream && level.getGameTime() > s.until) {
                remove(s);
                continue;
            }
            if (s.base.closerThan(pos, radius)) out.add(s);
        }
        return out;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Sleeper s : all) {
            CompoundTag t = new CompoundTag();
            t.putLong("Base", s.base.asLong());
            t.putInt("Skin", s.skin);
            t.putBoolean("Dream", s.dream);
            t.putLong("Until", s.until);
            ListTag blocks = new ListTag();
            for (int i = 0; i < s.at.size(); i++) {
                CompoundTag b = new CompoundTag();
                b.putLong("P", s.at.get(i).asLong());
                b.put("S", NbtUtils.writeBlockState(s.states.get(i)));
                blocks.add(b);
            }
            t.put("Blocks", blocks);
            list.add(t);
        }
        tag.put("Sleepers", list);
        return tag;
    }

    private static ForestEntRoots load(ServerLevel level, CompoundTag tag) {
        ForestEntRoots r = new ForestEntRoots();
        for (Tag raw : tag.getList("Sleepers", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Sleeper s = new Sleeper();
            s.base = BlockPos.of(t.getLong("Base"));
            s.skin = t.getInt("Skin");
            s.dream = t.getBoolean("Dream");
            s.until = t.getLong("Until");
            for (Tag b : t.getList("Blocks", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) b;
                s.at.add(BlockPos.of(c.getLong("P")));
                s.states.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), c.getCompound("S")));
            }
            r.all.add(s);
            for (BlockPos p : s.at) r.index.put(p.asLong(), s);
        }
        return r;
    }
}
