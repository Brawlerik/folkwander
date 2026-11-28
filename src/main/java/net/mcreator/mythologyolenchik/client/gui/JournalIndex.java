package net.mcreator.mythologyolenchik.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

import net.mcreator.mythologyolenchik.quest.ClientQuests;
import net.mcreator.mythologyolenchik.quest.FieldGuide;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.settlement.VillageNet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

final class JournalIndex {
    record Row(String id, String title, String subtitle, Object value) {}
    record Side(String source, List<String> steps, boolean done, boolean ready) {}
    record Chronicle(String source, String result, String reward) {}
    record Path() {}

    /** «Розвиток персонажа»: шлях мандрівника, а під ним — наявна хроніка (той самий вміст, що й раніше). */
    static List<Row> growth() {
        List<Row> result = new ArrayList<>();
        int level = net.mcreator.mythologyolenchik.quest.Adventurer.levelFor(net.mcreator.mythologyolenchik.quest.Adventurer.client().getLong("Xp"));
        result.add(new Row("growth.path", "Шлях мандрівника", "Рівень " + level + " / " + net.mcreator.mythologyolenchik.quest.Adventurer.MAX, new Path()));
        List<Row> log = chronicle();
        result.add(new Row(null, "Хроніка", "", null));
        result.addAll(log);
        return result;
    }

    static List<Row> spells() {
        List<Row> result = new ArrayList<>();
        var data = net.mcreator.mythologyolenchik.quest.Adventurer.client();
        for (var spell : net.mcreator.mythologyolenchik.quest.Adventurer.Spell.values()) {
            int tier = net.mcreator.mythologyolenchik.quest.Adventurer.tier(data, spell);
            result.add(new Row("spell." + spell.id, spell.title, tier == 0 ? "Ще не вивчено" : "Ступінь " + net.mcreator.mythologyolenchik.quest.Adventurer.roman(tier), spell));
        }
        return result;
    }

    private JournalIndex() {}

    static List<Row> villages() {
        List<Row> villages = new ArrayList<>();
        ListTag tags = VillageNet.ClientVillages.data.getList("V", Tag.TAG_COMPOUND);
        for (int i = 0; i < tags.size(); i++) {
            CompoundTag v = tags.getCompound(i);
            villages.add(new Row("village." + v.getInt("Id"), v.getString("Name"), v.getInt("Dist") + " бл.", v));
        }
        villages.sort(Comparator.comparingInt(row -> ((CompoundTag) row.value).getInt("Dist")));
        return villages;
    }

    static List<Row> quests() {
        List<Row> current = new ArrayList<>(), extra = new ArrayList<>(), finished = new ArrayList<>();
        for (Quest quest : Quest.values()) {
            CompoundTag state = ClientQuests.data.getCompound(quest.id);
            if (state.getInt("S") == Quests.ACTIVE) current.add(new Row(quest.id, quest.titleText().getString(), "", quest));
            else if (state.getInt("S") == Quests.DONE) finished.add(new Row(quest.id, quest.titleText().getString(), "", quest));
        }
        current.sort(Comparator.<Row>comparingLong(row -> ClientQuests.data.getCompound(row.id).getLong("T")).reversed());

        for (Row village : villages()) {
            CompoundTag v = (CompoundTag) village.value;
            ListTag board = v.getList("Quests", Tag.TAG_COMPOUND);
            for (int i = 0; i < board.size(); i++) {
                CompoundTag item = board.getCompound(i);
                String title = item.getString("T");
                extra.add(new Row(village.id + ".board." + title, title, item.getBoolean("R") ? "Можна здати" : "",
                        new Side("Дошка оголошень · " + village.title, List.of(item.getString("X")), false, item.getBoolean("R"))));
            }
            ListTag requests = v.getList("Requests", Tag.TAG_COMPOUND);
            for (int i = 0; i < requests.size(); i++) {
                CompoundTag item = requests.getCompound(i);
                String title = item.getString("T");
                extra.add(new Row(village.id + ".help." + title, "Прохання · " + title, "",
                        new Side(village.title, List.of(item.getString("X")), false, false)));
            }
            if (v.contains("MTitle")) {
                boolean solved = v.getBoolean("MSolved");
                var mystery = new Side("Чутки · " + village.title + (v.getBoolean("MHero") ? " · розгадав ти" : ""),
                        mysterySteps(v), solved, false);
                (solved ? finished : extra).add(new Row(village.id + ".mystery", v.getString("MTitle"), "Таємниця", mystery));
            }
        }
        List<Row> result = new ArrayList<>();
        group(result, "Основні завдання", current);
        group(result, "Місцеві справи", extra);
        group(result, "Завершені", finished);
        return result;
    }

    static List<Row> chronicle() {
        List<Row> result = new ArrayList<>();
        ListTag log = VillageNet.ClientVillages.data.getList("Chronicle", Tag.TAG_COMPOUND);
        for (int i = log.size() - 1; i >= 0; i--) {
            CompoundTag entry = log.getCompound(i);
            result.add(new Row("chronicle." + i, entry.getString("Title"), "День " + entry.getLong("Day"),
                    new Chronicle(entry.getString("Source"), entry.getString("Result"), entry.getString("Reward"))));
        }
        return result;
    }

    static List<Row> creatures(CompoundTag discoveries, boolean creative) {
        List<Row> result = new ArrayList<>();
        var groups = new LinkedHashMap<String, List<Row>>();
        for (var entry : FieldGuide.entries()) {
            if (!creative && !discoveries.contains(entry.id())) continue;
            groups.computeIfAbsent(entry.family(), key -> new ArrayList<>()).add(new Row(entry.id(), entry.title(), "", entry));
        }
        groups.forEach((name, members) -> group(result, name, members));
        return result;
    }

    static List<Row> peoples() {
        return FieldGuide.PEOPLES.stream()
                .map(people -> new Row(people.id(), people.name(), "", people)).toList();
    }

    private static void group(List<Row> into, String title, List<Row> list) {
        if (list.isEmpty()) return;
        into.add(new Row(null, title, "", null));
        into.addAll(list);
    }

    static List<String> mysterySteps(CompoundTag v) {
        ListTag steps = v.getList("MSteps", Tag.TAG_STRING);
        if (steps.isEmpty()) return List.of(v.getString("MText"));
        List<String> result = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) result.add(steps.getString(i));
        return result;
    }
}
