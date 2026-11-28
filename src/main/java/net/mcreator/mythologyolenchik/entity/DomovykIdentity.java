package net.mcreator.mythologyolenchik.entity;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.util.RandomSource;
import net.minecraft.nbt.CompoundTag;

import net.mcreator.mythologyolenchik.home.HomeContent;

/**
 * Хто саме цей Домовик: ім'я, вдача, що любить і чого не любить їсти, яка вишивка на сорочці.
 * Кожен домовик інший. Сироту з пустки визначає місце пустки (seed), тож той самий дід лишається тим самим.
 */
public final class DomovykIdentity {
	public static final String[] NAMES = {"Панас", "Охрім", "Явтух", "Свирид", "Мусій", "Тарас", "Остап", "Лука", "Харитон", "Омелько", "Гнат", "Терешко", "Пилип", "Хома",
			"Прокіп", "Ничипір"};

	/** Вдача впливає на те, чим дід любить займатися і як говорить. */
	public enum Character {
		GRUMPY("Бурчун", "бурчить на все, та серце має добре"), KIND("Добряк", "лагідний і щедрий"), TIDY("Охайник", "не терпить пилу й безладу"),
		SLEEPY("Соня", "любить поспати на теплій печі"), JOKER("Жартівник", "любить пожартувати й побешкетувати"), MASTER("Майстер", "має золоті руки, усе лагодить");

		public final String title, desc;

		Character(String title, String desc) {
			this.title = title;
			this.desc = desc;
		}
	}

	/** Страви: назва в родовому відмінку («любить ...») і як перевірити предмет. */
	public enum Food {
		HONEY("мед", "меду"), MILK("молоко", "молока"), BREAD("хліб", "хліба"), PIE("гарбузовий пиріг", "гарбузового пирога"), BERRIES("ягоди", "ягід"),
		POTATO("печена картопля", "печеної картоплі"), COOKIE("печиво", "печива"), APPLE("яблуко", "яблук"), BORSCH("борщ", "борщу"), FISH("риба", "риби");

		public final String name, genitive;

		Food(String name, String genitive) {
			this.name = name;
			this.genitive = genitive;
		}

		public boolean matches(ItemStack s) {
			return switch (this) {
				case HONEY -> s.is(Items.HONEY_BOTTLE) || s.is(Items.HONEYCOMB);
				case MILK -> s.is(Items.MILK_BUCKET);
				case BREAD -> s.is(Items.BREAD);
				case PIE -> s.is(Items.PUMPKIN_PIE);
				case BERRIES -> s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES);
				case POTATO -> s.is(Items.BAKED_POTATO);
				case COOKIE -> s.is(Items.COOKIE);
				case APPLE -> s.is(Items.APPLE) || s.is(Items.GOLDEN_APPLE);
				case BORSCH -> s.is(Items.BEETROOT_SOUP);
				case FISH -> s.is(Items.COOKED_COD) || s.is(Items.COOKED_SALMON);
			};
		}

		public static Food of(ItemStack s) {
			for (Food f : values())
				if (f.matches(s))
					return f;
			return null;
		}
	}

	/** Вишивка на сорочці (і рушнику): червона, чорна, синя, зелена, золота. */
	public static final String[] SHIRTS = {"червона", "чорна", "синя", "зелена", "золота"};
	public static final String[] SHIRTS_INSTR = {"червоною", "чорною", "синьою", "зеленою", "золотою"};

	public final int name;
	public final Character character;
	public final Food likes, dislikes;
	public final int shirt;

	public DomovykIdentity(int name, Character character, Food likes, Food dislikes, int shirt) {
		this.name = Math.floorMod(name, NAMES.length);
		this.character = character;
		this.likes = likes;
		this.dislikes = dislikes == likes ? Food.values()[(likes.ordinal() + 3) % Food.values().length] : dislikes;
		this.shirt = Math.floorMod(shirt, SHIRTS.length);
	}

	public static DomovykIdentity random(RandomSource r) {
		Food[] foods = Food.values();
		Character[] chars = Character.values();
		Food likes = foods[r.nextInt(foods.length)];
		Food dislikes = foods[r.nextInt(foods.length)];
		return new DomovykIdentity(r.nextInt(NAMES.length), chars[r.nextInt(chars.length)], likes, dislikes, r.nextInt(SHIRTS.length));
	}

	/** Те саме зерно — той самий дід (для сироти з пустки). */
	public static DomovykIdentity fromSeed(long seed) {
		return random(RandomSource.create(seed * 0x9E3779B97F4A7C15L + 12345L));
	}

	public String name() {
		return NAMES[name];
	}

	// ------------------------------------------------------------------ пакування (синхронізація з клієнтом в одному int)

	public int pack() {
		return name | (character.ordinal() << 5) | (likes.ordinal() << 9) | (dislikes.ordinal() << 13) | (shirt << 17);
	}

	public static DomovykIdentity unpack(int v) {
		Character[] chars = Character.values();
		Food[] foods = Food.values();
		return new DomovykIdentity(v & 31, chars[Math.min(chars.length - 1, (v >> 5) & 15)], foods[Math.min(foods.length - 1, (v >> 9) & 15)],
				foods[Math.min(foods.length - 1, (v >> 13) & 15)], (v >> 17) & 7);
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("Packed", pack());
		return t;
	}

	public static DomovykIdentity load(CompoundTag t) {
		return unpack(t.getInt("Packed"));
	}

	// ------------------------------------------------------------------ прихильність

	public static final int AFFECTION_MAX = 100;
	public static final String[] LEVELS = {"Чужий", "Терпить", "Приязний", "Свій", "Родина"};

	public static int level(int affection) {
		return Math.max(0, Math.min(LEVELS.length - 1, affection / 20));
	}

	public static String levelName(int affection) {
		return LEVELS[level(affection)];
	}

	/** Чи це той рушник, вишивка якого як на сорочці. */
	public boolean matchesTowel(int towelColor) {
		return towelColor == shirt;
	}

	/** Чи це страва взагалі (для пригощання). */
	public static boolean isTreat(ItemStack s) {
		Item it = s.getItem();
		return Food.of(s) != null || it == HomeContent.sourMilk || it == HomeContent.moldyBread || s.isEdible();
	}
}
