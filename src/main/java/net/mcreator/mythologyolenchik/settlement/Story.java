package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.mcreator.mythologyolenchik.quest.Adventurer;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Спільний каркас великих сюжетів (Квестова біблія, розділ 0): один екземпляр кожної сюжетної споруди на світ,
 * координати фіксуються один раз (якір), а сама споруда зводиться, коли гравець підходить і чанки вже завантажені —
 * без пошуку заново й без дублів. Споруди — локації WaysideSites родини TREASURE, тож у них працює спільний рушій
 * механізмів (Treasures: приймачі, кроки, замки скринь, захист кладки). Сюжетні NPC — живі SettlerEntity з роллю;
 * розмову веде кампанія за префіксом ролі. Розв'язаний механізм повідомляє кампанію через SOLVED.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Story {
	static final String DATA = "Stories", ACTOR = "StoryActor";

	public interface Talker {
		void talk(SettlerEntity actor, ServerPlayer p, String role);
	}

	public interface Solved {
		void solved(ServerLevel level, CompoundTag site, ServerPlayer p);
	}

	public interface Stepped {
		void stepped(ServerLevel level, CompoundTag site, int step, ServerPlayer p);
	}

	/** Пункт розмови зі звичайним селянином (ткаля, писар, суддя…): ids 300–399. */
	public interface Service {
		void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, net.minecraft.nbt.ListTag opts);

		boolean action(ServerPlayer sp, SettlerEntity e, int a);
	}

	static final List<Service> SERVICES = new ArrayList<>();

	static void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, net.minecraft.nbt.ListTag opts) {
		wire();
		if (e.isWanderer() || e.child())
			return;
		for (Service v : SERVICES)
			v.options(sp, e, s, opts);
	}

	static boolean action(ServerPlayer sp, SettlerEntity e, int a) {
		if (a < 300 || a >= 400)
			return false;
		wire();
		for (Service v : SERVICES)
			if (v.action(sp, e, a))
				return true;
		return true;
	}

	public interface Build {
		void build(Builder b, CompoundTag state);
	}

	static final Map<String, Talker> TALKERS = new HashMap<>();
	static final Map<String, Solved> SOLVED = new HashMap<>();
	static final Map<String, Build> BUILDERS = new HashMap<>();
	static final Map<String, Stepped> STEPPED = new HashMap<>();
	/** Що робити щосекунди з гравцем (сюжетні тригери біля місць, нічні сцени). */
	static final List<java.util.function.Consumer<ServerPlayer>> WATCHERS = new ArrayList<>();

	private static boolean wired;

	private Story() {
	}

	/** Реєстрація кампаній — ліниво, при першому тіку сервера (класи кампаній просто додають себе в мапи). */
	private static void wire() {
		if (wired)
			return;
		wired = true;
		SkyShip.wire();
		SkyWorld.wire();
		StoryTales.wire();
		HellCampaign.wire();
	}

	// ------------------------------------------------------------------ якорі

	static CompoundTag anchors(ServerLevel level) {
		var data = SettlementData.get(level);
		if (!data.global.contains(DATA))
			data.global.put(DATA, new CompoundTag());
		return data.global.getCompound(DATA);
	}

	static Holder<Biome> biomeAt(ServerLevel level, int x, int z) {
		var source = level.getChunkSource().getGenerator().getBiomeSource();
		return source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(70), QuartPos.fromBlock(z), level.getChunkSource().randomState().sampler());
	}

	/** Один раз вибирає місце для сюжетної споруди (у потрібному біомі, якщо знайдеться) і запам'ятовує. */
	public static BlockPos anchor(ServerLevel level, WaysideSites.Site site, BlockPos near, int min, int max, Predicate<Holder<Biome>> ok) {
		CompoundTag all = anchors(level);
		if (all.contains(site.id))
			return pos(level, site);
		RandomSource r = RandomSource.create(level.getSeed() ^ site.id.hashCode() * 7919L);
		BlockPos best = null;
		for (int i = 0; i < 160; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
			int x = near.getX() + (int) (Math.cos(a) * d), z = near.getZ() + (int) (Math.sin(a) * d);
			if (best == null)
				best = new BlockPos(x, 0, z);
			if (!ok.test(biomeAt(level, x, z)) || tooClose(level, x, z))
				continue;
			best = new BlockPos(x, 0, z);
			break;
		}
		return anchorAt(level, site, best);
	}

	private static boolean tooClose(ServerLevel level, int x, int z) {
		CompoundTag all = anchors(level);
		for (String k : all.getAllKeys()) {
			BlockPos o = BlockPos.of(all.getCompound(k).getLong("At"));
			if (Math.abs(o.getX() - x) < 90 && Math.abs(o.getZ() - z) < 90)
				return true;
		}
		var settlement = SettlementData.get(level);
		for (var s : settlement.all())
			if (s.center != null && Math.abs(s.center.getX() - x) < 140 && Math.abs(s.center.getZ() - z) < 140)
				return true;
		return false;
	}

	/** Якір у конкретному місці (споруда-прибудова поруч з іншою). */
	public static BlockPos anchorAt(ServerLevel level, WaysideSites.Site site, BlockPos at) {
		CompoundTag all = anchors(level);
		if (!all.contains(site.id)) {
			CompoundTag a = new CompoundTag();
			a.putLong("At", at.asLong());
			all.put(site.id, a);
			SettlementData.get(level).changed();
		}
		return pos(level, site);
	}

	public static boolean anchored(ServerLevel level, WaysideSites.Site site) {
		return anchors(level).contains(site.id);
	}

	/** Позиція споруди: справжня (з висотою), якщо вже зведена; інакше — якір (y=0). */
	public static BlockPos pos(ServerLevel level, WaysideSites.Site site) {
		CompoundTag a = anchors(level).getCompound(site.id);
		return BlockPos.of(a.contains("Pos") ? a.getLong("Pos") : a.getLong("At"));
	}

	/** Стан зведеної споруди (запис WaysideSites) або null. */
	public static CompoundTag state(ServerLevel level, WaysideSites.Site site) {
		CompoundTag a = anchors(level).getCompound(site.id);
		if (!a.getBoolean("Built"))
			return null;
		return WaysideSites.site(level, BlockPos.of(a.getLong("Pos")), site);
	}

	static boolean solvedId(ServerLevel level, String id) {
		WaysideSites.Site site = WaysideSites.Site.named(id);
		return site != null && solved(level, site);
	}

	/** «Quest» у стані локації: "id" або "id:крок" — механізм оживає лише для того, хто дійшов до цього кроку. */
	static boolean questOk(ServerPlayer p, String spec) {
		int c = spec.indexOf(':');
		Quest q = Quest.byId(c < 0 ? spec : spec.substring(0, c));
		if (q == null)
			return true;
		if (Quests.isDone(p, q))
			return true;
		return Quests.isActive(p, q) && (c < 0 || Quests.step(p, q) >= Integer.parseInt(spec.substring(c + 1)));
	}

	public static boolean solved(ServerLevel level, WaysideSites.Site site) {
		CompoundTag s = state(level, site);
		return s != null && s.getBoolean("Solved");
	}

	// ------------------------------------------------------------------ зведення

	static void build(Builder b, CompoundTag state, WaysideSites.Site site) {
		wire();
		Build fn = BUILDERS.get(site.id);
		if (fn != null)
			fn.build(b, state);
	}

	static void solved(ServerLevel level, CompoundTag site, ServerPlayer p) {
		wire();
		Solved fn = SOLVED.get(site.getString("Kind"));
		if (fn != null)
			fn.solved(level, site, p);
	}

	static void stepped(ServerLevel level, CompoundTag site, int step, ServerPlayer p) {
		wire();
		Stepped fn = STEPPED.get(site.getString("Kind"));
		if (fn != null)
			fn.stepped(level, site, step, p);
	}

	@SubscribeEvent
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 40 != 11)
			return;
		wire();
		ServerLevel level = event.getServer().overworld();
		CompoundTag all = anchors(level);
		for (String id : all.getAllKeys()) {
			CompoundTag a = all.getCompound(id);
			if (a.getBoolean("Built"))
				continue;
			WaysideSites.Site site = WaysideSites.Site.named(id);
			if (site == null)
				continue;
			BlockPos at = BlockPos.of(a.getLong("At"));
			boolean near = false;
			for (ServerPlayer p : level.players())
				if (Math.abs(p.getX() - at.getX()) < 112 && Math.abs(p.getZ() - at.getZ()) < 112)
					near = true;
			int r = site.radius + 2;
			if (!near || !level.hasChunksAt(at.getX() - r, at.getZ() - r, at.getX() + r, at.getZ() + r))
				continue;
			int y = Builder.realGround(level, at.getX(), at.getZ());
			BlockPos ground = new BlockPos(at.getX(), y, at.getZ());
			a.putBoolean("Built", true);
			a.putLong("Pos", ground.asLong());
			SettlementData.get(level).changed();
			WaysideSites.place(level, ground, site);
		}
	}

	@SubscribeEvent
	public static void watch(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 20 != 13 || p.isSpectator())
			return;
		wire();
		for (var w : WATCHERS)
			w.accept(p);
	}

	// ------------------------------------------------------------------ сюжетні NPC

	static SettlerEntity actor(Builder b, String role, String name, Profession prof, boolean female, boolean elder, int x, int y, int z) {
		if (!(b.level instanceof ServerLevel level))
			return null;
		return actor(level, role, name, prof, female, elder, b.world(x, y, z));
	}

	static SettlerEntity actor(ServerLevel level, String role, String name, Profession prof, boolean female, boolean elder, BlockPos home) {
		var actor = SettlementContent.settler.create(level);
		if (actor == null)
			return null;
		var identity = new SettlementData.Settlement(-1, name, Culture.POLISSIA, home, 6);
		actor.setup(identity, -1, prof, female, false, name, Math.floorMod(name.hashCode(), 5), 0);
		actor.setElder(elder);
		actor.moveTo(home, 180, 0);
		actor.setPersistenceRequired();
		CompoundTag tag = new CompoundTag();
		tag.putString("Role", role);
		tag.putLong("Home", home.asLong());
		actor.getPersistentData().put(ACTOR, tag);
		level.addFreshEntity(actor);
		return actor;
	}

	static boolean owns(SettlerEntity actor) {
		return actor.getPersistentData().contains(ACTOR);
	}

	static String role(SettlerEntity actor) {
		return actor.getPersistentData().getCompound(ACTOR).getString("Role");
	}

	static void setRole(SettlerEntity actor, String role) {
		actor.getPersistentData().getCompound(ACTOR).putString("Role", role);
	}

	static void setHome(SettlerEntity actor, BlockPos home) {
		actor.getPersistentData().getCompound(ACTOR).putLong("Home", home.asLong());
	}

	static void tick(SettlerEntity actor, ServerLevel level) {
		if (actor.tickCount % 60 != 9)
			return;
		BlockPos home = BlockPos.of(actor.getPersistentData().getCompound(ACTOR).getLong("Home"));
		if (!level.hasChunkAt(home))
			return;
		BlockPos target = home;
		if (home.closerToCenterThan(actor.position(), 3)) {
			int dx = actor.getRandom().nextInt(5) - 2, dz = actor.getRandom().nextInt(5) - 2;
			BlockPos step = home.offset(dx, 0, dz);
			if (level.getBlockState(step.below()).isSolid() && level.getBlockState(step).isAir() && level.getBlockState(step.above()).isAir())
				target = step;
		}
		actor.getNavigation().moveTo(target.getX() + .5, target.getY(), target.getZ() + .5, .7);
	}

	static void talk(SettlerEntity actor, ServerPlayer p) {
		wire();
		String role = role(actor);
		int cut = role.indexOf('_');
		Talker t = TALKERS.get(cut < 0 ? role : role.substring(0, cut));
		if (t != null)
			t.talk(actor, p, role);
		else
			say(p, actor, "Добридень.", List.of(ForestStory.bye("Бувай.")));
	}

	// ------------------------------------------------------------------ сюжетні речі (звичайні предмети з позначкою)

	static ItemStack token(String id, net.minecraft.world.item.Item base, String name, String lore) {
		ItemStack st = new ItemStack(base);
		st.getOrCreateTag().putString("MOStory", id);
		st.setHoverName(Component.literal("§e" + name).withStyle(s -> s.withItalic(false)));
		if (lore != null) {
			net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
			l.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal("§7" + lore).withStyle(s -> s.withItalic(false)))));
			st.getOrCreateTagElement("display").put("Lore", l);
		}
		return st;
	}

	static boolean isToken(ItemStack st, String id) {
		return !st.isEmpty() && st.hasTag() && id.equals(st.getTag().getString("MOStory"));
	}

	static boolean has(Player p, String id) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++)
			if (isToken(p.getInventory().getItem(i), id))
				return true;
		return false;
	}

	static boolean take(Player p, String id) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++)
			if (isToken(p.getInventory().getItem(i), id)) {
				p.getInventory().getItem(i).shrink(1);
				return true;
			}
		return false;
	}

	/** Табличка з написом (позначити важелі механізму). */
	static void sign(Builder b, int x, int y, int z, net.minecraft.core.Direction facing, String... lines) {
		b.set(x, y, z, net.minecraft.world.level.block.Blocks.SPRUCE_WALL_SIGN.defaultBlockState()
				.setValue(net.minecraft.world.level.block.WallSignBlock.FACING, facing));
		if (b.level.getBlockEntity(b.world(x, y, z)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
			var text = new net.minecraft.world.level.block.entity.SignText();
			for (int i = 0; i < lines.length && i < 4; i++)
				text = text.setMessage(i, Component.literal(lines[i]));
			sign.setText(text, true);
		}
	}

	// ------------------------------------------------------------------ дрібниці

	static void say(ServerPlayer p, SettlerEntity actor, String text, List<ForestStory.Opt> opts) {
		ForestStory.show(p, actor, actor == null ? "" : actor.getName().getString(), text, opts);
	}

	static ForestStory.Opt opt(String text, Runnable act) {
		return new ForestStory.Opt(text, act);
	}

	static ForestStory.Opt bye() {
		return ForestStory.bye("Бувай.");
	}

	static void give(ServerPlayer p, ItemStack stack) {
		if (!p.getInventory().add(stack))
			p.drop(stack, false);
	}

	static void note(ServerPlayer p, String text) {
		p.sendSystemMessage(Component.literal("§7" + text));
	}

	static void hint(ServerPlayer p, String text) {
		p.displayClientMessage(Component.literal("§7" + text), true);
	}

	/** Перейти на крок квесту (не назад) і вказати в записнику місце. */
	static void step(ServerPlayer p, Quest q, int step, BlockPos where) {
		if (!Quests.isStarted(p, q))
			Quests.start(p, q);
		if (Quests.isDone(p, q) || Quests.step(p, q) >= step && step > 0)
			return;
		if (step > 0)
			Quests.reach(p, q, step);
		if (where != null)
			Quests.setHome(p, q, where);
	}

	static void finish(ServerPlayer p, Quest q, String xpId, int xp, String result) {
		if (Quests.isDone(p, q))
			return;
		if (!Quests.isStarted(p, q))
			Quests.start(p, q);
		Quests.complete(p, q, q.giver, result, xp + " досвіду мандрівника");
		p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, .6F, 1F);
	}

	static CompoundTag data(Player p, String key) {
		CompoundTag root = Quests.persisted(p);
		if (!root.contains(key))
			root.put(key, new CompoundTag());
		return root.getCompound(key);
	}

	static boolean overworld(Player p) {
		return p.level().dimension() == Level.OVERWORLD;
	}

	static double hdist(Player p, BlockPos at) {
		double dx = p.getX() - at.getX() - .5, dz = p.getZ() - at.getZ() - .5;
		return Math.sqrt(dx * dx + dz * dz);
	}
}
