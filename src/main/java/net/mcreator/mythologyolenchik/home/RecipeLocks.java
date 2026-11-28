package net.mcreator.mythologyolenchik.home;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.RegistryAccess;

import net.mcreator.mythologyolenchik.item.DomovykNotesItem;

import javax.annotation.Nullable;

import java.util.function.Predicate;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;
import java.lang.reflect.Field;

/**
 * Рецепти, які треба спершу дізнатися:
 *  - ступа, люлька й набита люлька — їх показує Домовик у розмові;
 *  - пригощення (миска з кашею) — зі сувою відьми.
 * Поки гравець не знає рецепта, у верстаті він просто не складається (в комірці результату порожньо).
 * Самі json-рецепти не чіпаємо (їх генерує MCreator) — після завантаження підміняємо їх у RecipeManager
 * на такі самі, але з перевіркою гравця. Клієнтові вони йдуть як звичайні (той самий серіалізатор).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class RecipeLocks {
	public static final String KNOWS_PIPE_TAG = "mythology_olenchik_knows_pipe";
	private static final String NEXT_HINT_TAG = "mythology_olenchik_recipe_hint";

	private static final Map<ResourceLocation, Predicate<Player>> LOCKS = new HashMap<>();
	private static final Map<ResourceLocation, String> HINTS = new HashMap<>();

	private static void lock(String id, Predicate<Player> knows, String hint) {
		ResourceLocation rl = new ResourceLocation("mythology_olenchik", id);
		LOCKS.put(rl, knows);
		HINTS.put(rl, hint);
	}

	static {
		lock("stupka", RecipeLocks::knowsPipe, "Як зробити ступу, знає хіба що Домовик...");
		lock("lulka", RecipeLocks::knowsPipe, "Яку люльку треба — знає хіба що Домовик...");
		lock("zapravlena", RecipeLocks::knowsPipe, "Чим і як набити люльку — знає хіба що Домовик...");
		lock("ritual_offering", DomovykNotesItem::knowsRitual, "Ти не знаєш, що це за страва і для кого... Може, про це писано в якомусь старому сувої?");
		// обереги вчить Домовик (підкова, рушник) або мудрий старець (рушник, зілля — коли господаря в хаті нема)
		lock("horseshoe", p -> knows(p, "horseshoe"), "Навіщо гнути залізо в підкову без коня? Хіба хтось мудріший підкаже, що вона береже...");
		for (String towel : TowelBlock.IDS)
			lock(towel, p -> knows(p, "towel"), "Як вишити рушник-оберіг, знають старі люди... чи домовики.");
		lock("herb_bundle", p -> knows(p, "herb_bundle"), "Звичайні квіти й трава. Яке зілля від лиха — знає хіба старець у селищі.");
		// ремесла зі сувоїв рівня мандрівника: поки сувій не прочитано, у верстаті не складається
		for (String[] pool : new String[][] {net.mcreator.mythologyolenchik.quest.Adventurer.EARLY_IDS, net.mcreator.mythologyolenchik.quest.Adventurer.MID_IDS,
				net.mcreator.mythologyolenchik.quest.Adventurer.LATE_IDS})
			for (String id : pool) {
				ResourceLocation rl = new ResourceLocation("mythology_olenchik", id);
				lock(id, p -> p instanceof net.minecraft.server.level.ServerPlayer sp && sp.getRecipeBook().contains(rl),
						"Як це змайструвати, записано в сувоях рецептів — їх дають за новий рівень мандрівника.");
			}
	}

	private static final String KNOWN_TAG = "mythology_olenchik_known_recipes";

	/** Чи навчили гравця обереги: "horseshoe", "towel", "herb_bundle". */
	public static boolean knows(Player p, String what) {
		return persisted(p).getCompound(KNOWN_TAG).getBoolean(what);
	}

	/** Навчити оберега: рецепт відкривається у верстаті й з'являється в книзі рецептів. */
	public static void teach(Player p, String what) {
		CompoundTag known = persisted(p).getCompound(KNOWN_TAG);
		boolean first = !known.getBoolean(what);
		known.putBoolean(what, true);
		persisted(p).put(KNOWN_TAG, known);
		List<ResourceLocation> ids = new ArrayList<>();
		String label;
		if (what.equals("towel")) {
			for (String t : TowelBlock.IDS)
				ids.add(new ResourceLocation("mythology_olenchik", t));
			label = "Рушник-оберіг (5 кольорів вишивки)";
		} else {
			ids.add(new ResourceLocation("mythology_olenchik", what));
			label = what.equals("horseshoe") ? "Підкова" : "Пучок зілля";
		}
		if (p instanceof net.minecraft.server.level.ServerPlayer sp)
			sp.awardRecipesByKey(ids.toArray(new ResourceLocation[0]));
		if (first)
			p.sendSystemMessage(Component.literal("§a[Ви запам'ятали рецепт: " + label + "]"));
	}

	private RecipeLocks() {
	}

	private static CompoundTag persisted(Player p) {
		CompoundTag data = p.getPersistentData();
		if (!data.contains(Player.PERSISTED_NBT_TAG))
			data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
		return data.getCompound(Player.PERSISTED_NBT_TAG);
	}

	public static boolean knowsPipe(Player p) {
		return persisted(p).getBoolean(KNOWS_PIPE_TAG);
	}

	/** Домовик показав, як зробити ступу й люльку. Повертає true, якщо це вперше. */
	public static boolean learnPipe(Player p) {
		if (knowsPipe(p))
			return false;
		persisted(p).putBoolean(KNOWS_PIPE_TAG, true);
		p.sendSystemMessage(Component.literal("§a[Ви запам'ятали рецепти: Ступа, Люлька, Набита люлька]"));
		return true;
	}

	// ------------------------------------------------------------------ підміна рецептів

	@SubscribeEvent
	public static void onServerStarted(ServerStartedEvent event) {
		wrap(event.getServer());
	}

	@SubscribeEvent
	public static void onDatapackSync(OnDatapackSyncEvent event) {
		wrap(event.getPlayerList().getServer()); // після /reload рецепти завантажуються наново
	}

	private static void wrap(MinecraftServer server) {
		RecipeManager manager = server.getRecipeManager();
		RegistryAccess access = server.registryAccess();
		List<Recipe<?>> all = new ArrayList<>();
		boolean changed = false;
		for (Recipe<?> r : manager.getRecipes()) {
			Predicate<Player> lock = LOCKS.get(r.getId());
			if (lock != null && !(r instanceof Locked)) {
				if (r instanceof ShapedRecipe sr) {
					r = new LockedShaped(sr, access, lock);
					changed = true;
				} else if (r instanceof ShapelessRecipe sr) {
					r = new LockedShapeless(sr, access, lock);
					changed = true;
				}
			}
			all.add(r);
		}
		if (changed)
			manager.replaceRecipes(all);
	}

	private interface Locked {
	}

	/** Чи може цей гравець скласти рецепт (і підказка, якщо ні — не частіше разу на 3 с). */
	private static boolean allowed(ResourceLocation id, Predicate<Player> lock, CraftingContainer inv, Level level) {
		if (level.isClientSide())
			return true;
		Player player = crafter(inv);
		if (player == null || player.getAbilities().instabuild || lock.test(player))
			return true;
		long now = level.getGameTime();
		CompoundTag tag = persisted(player);
		if (now >= tag.getLong(NEXT_HINT_TAG)) {
			tag.putLong(NEXT_HINT_TAG, now + 60);
			player.displayClientMessage(Component.literal("§7" + HINTS.getOrDefault(id, "Ти не знаєш, як це змайструвати...")), true);
		}
		return false;
	}

	private static final class LockedShaped extends ShapedRecipe implements Locked {
		private final Predicate<Player> lock;

		LockedShaped(ShapedRecipe r, RegistryAccess access, Predicate<Player> lock) {
			super(r.getId(), r.getGroup(), r.category(), r.getWidth(), r.getHeight(), r.getIngredients(), r.getResultItem(access), r.showNotification());
			this.lock = lock;
		}

		@Override
		public boolean matches(CraftingContainer inv, Level level) {
			return super.matches(inv, level) && allowed(getId(), lock, inv, level);
		}
	}

	private static final class LockedShapeless extends ShapelessRecipe implements Locked {
		private final Predicate<Player> lock;

		LockedShapeless(ShapelessRecipe r, RegistryAccess access, Predicate<Player> lock) {
			super(r.getId(), r.getGroup(), r.category(), r.getResultItem(access), r.getIngredients());
			this.lock = lock;
		}

		@Override
		public boolean matches(CraftingContainer inv, Level level) {
			return super.matches(inv, level) && allowed(getId(), lock, inv, level);
		}
	}

	// ------------------------------------------------------------------ хто крафтить (через рефлексію: верстат і інвентар)

	@Nullable
	private static Field menuField;
	private static final Map<Class<?>, Field> PLAYER_FIELDS = new HashMap<>();

	@Nullable
	private static Player crafter(CraftingContainer inv) {
		try {
			if (!(inv instanceof TransientCraftingContainer))
				return null;
			if (menuField == null) {
				for (Field f : TransientCraftingContainer.class.getDeclaredFields())
					if (AbstractContainerMenu.class.isAssignableFrom(f.getType())) {
						f.setAccessible(true);
						menuField = f;
					}
				if (menuField == null)
					return null;
			}
			Object menu = menuField.get(inv);
			if (menu == null)
				return null;
			Field pf = PLAYER_FIELDS.computeIfAbsent(menu.getClass(), RecipeLocks::findPlayerField);
			return pf == null ? null : (Player) pf.get(menu);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	@Nullable
	private static Field findPlayerField(Class<?> cls) {
		for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass())
			for (Field f : c.getDeclaredFields())
				if (Player.class.isAssignableFrom(f.getType())) {
					f.setAccessible(true);
					return f;
				}
		return null;
	}
}
