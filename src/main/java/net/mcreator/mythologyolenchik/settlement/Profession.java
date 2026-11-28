package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;

/** Чим живе житель: де працює, що тримає в руках, що продає. */
public enum Profession {
	FARMER("Хлібороб", "Хліборобка"),
	SMITH("Коваль", "Ковалиха"),
	PRIEST("Священник", "Паніматка"),
	INNKEEPER("Шинкар", "Шинкарка"),
	MILLER("Мельник", "Мельничиха"),
	WEAVER("Ткач", "Вишивальниця"),
	POTTER("Гончар", "Гончарка"),
	BEEKEEPER("Пасічник", "Пасічниця"),
	HERBALIST("Знахар", "Знахарка"),
	SHEPHERD("Пастух", "Пастушка"),
	CHILD("Хлопчик", "Дівчинка"),
	CHUMAK("Чумак", "Чумачка"),
	FISHER("Рибалка", "Рибачка"),
	COOPER("Бондар", "Бондарка"),
	SHOEMAKER("Швець", "Шевчиха"),
	TEACHER("Дяк-учитель", "Учителька"),
	KOBZAR("Кобзар", "Кобзарка"),
	LIRNYK("Лірник", "Лірниця"),
	GYPSY("Циган-коваль", "Циганка-ворожка"),
	HOSTLER("Конюх", "Конюшка"),
	CARPENTER("Тесля", "Теслиха"),
	TAILOR("Кравець", "Кравчиня"),
	BASKETMAKER("Кошикар", "Кошикарка"),
	// міські
	BAKER("Пекар", "Пекарка"),
	BUTCHER("М'ясник", "М'ясничка"),
	GROCER("Крамар", "Крамарка"),
	SCRIBE("Писар", "Писарка"),
	STOREKEEPER("Комірник", "Комірниця"),
	BATHKEEPER("Лазник", "Лазниця"),
	FISHMONGER("Рибник", "Рибниця"),
	GREENGROCER("Зеленщик", "Перекупка"),
	CLOTHIER("Сукнар", "Сукнарка"),
	ARMORER("Зброяр", "Зброярка"),
	JEWELER("Золотар", "Золотарка"),
	SADDLER("Шорник", "Шорничка"),
	JUDGE("Суддя", "Суддя"),
	POSTMASTER("Поштар", "Поштарка"),
	DOCTOR("Лікар", "Лікарка"),
	LIBRARIAN("Книжник", "Книжниця"),
	MERCHANT("Купець", "Купчиха"),
	GRAVEDIGGER("Гробар", "Гробарка"),
	PUPPETEER("Лялькар", "Лялькарка"),
	GAMESMASTER("Господар гральні", "Господиня гральні"),
	// міські служби на вулицях (нові — лише в кінець: номер професії зберігається в сейвах)
	SWEEPER("Прибиральник", "Прибиральниця"),
	LAMPLIGHTER("Ліхтарник", "Ліхтарниця"),
	PORTER("Вантажник", "Вантажниця");

	private final String male, female;

	Profession(String male, String female) {
		this.male = male;
		this.female = female;
	}

	public String title(Culture c, boolean f) {
		if (this == PRIEST) {
			if (c == Culture.TATAR)
				return f ? "Абистай" : "Імам";
			if (c == Culture.NORD)
				return f ? "Жриця" : "Пастор";
		}
		if (this == INNKEEPER && c == Culture.TATAR)
			return f ? "Кав'ярниця" : "Кахведжі";
		if (this == TEACHER && c == Culture.TATAR)
			return f ? "Оджа-ханим" : "Оджа";
		if (this == TEACHER && c == Culture.NORD)
			return f ? "Учителька" : "Учитель";
		if (this == CHILD && c == Culture.NORD)
			return f ? "Дівчинка" : "Хлопчик";
		return f ? female : male;
	}

	public static Profession byName(String n) {
		try {
			return valueOf(n);
		} catch (IllegalArgumentException e) {
			return FARMER;
		}
	}

	/** Що тримає в руці під час роботи. */
	public Item tool(Culture c) {
		return switch (this) {
			case FARMER -> Items.IRON_HOE;
			case SMITH -> SettlementContent.smithHammer;
			case PRIEST -> c == Culture.TATAR ? Items.AIR : Items.BOOK;
			case INNKEEPER -> c == Culture.TATAR ? Items.FLOWER_POT : Items.GLASS_BOTTLE;
			case MILLER -> Items.WHEAT;
			case WEAVER -> Items.STRING;
			case POTTER -> Items.CLAY_BALL;
			case BEEKEEPER -> Items.HONEYCOMB;
			case HERBALIST -> Items.SWEET_BERRIES;
			case SHEPHERD -> Items.STICK;
			case CHUMAK -> Items.STICK;
			case FISHER -> Items.FISHING_ROD;
			case COOPER -> Items.BARREL;
			case SHOEMAKER -> Items.LEATHER;
			case TEACHER -> Items.BOOK;
			case KOBZAR -> net.mcreator.mythologyolenchik.decor.DecorBlocks.KOBZA;
			case LIRNYK -> net.mcreator.mythologyolenchik.decor.DecorBlocks.LIRA;
			case GYPSY -> Items.IRON_INGOT;
			case HOSTLER -> Items.LEAD;
			case CARPENTER -> Items.IRON_AXE;
			case TAILOR -> Items.SHEARS;
			case BASKETMAKER -> Items.SUGAR_CANE;
			case BAKER -> Items.BREAD;
			case BUTCHER -> Items.IRON_AXE;
			case GROCER -> Items.PAPER;
			case SCRIBE -> Items.WRITABLE_BOOK;
			case STOREKEEPER -> Items.PAPER;
			case BATHKEEPER -> Items.BUCKET;
			case FISHMONGER -> Items.COD;
			case GREENGROCER -> Items.CARROT;
			case CLOTHIER -> Items.WHITE_WOOL;
			case ARMORER -> Items.IRON_SWORD;
			case JEWELER -> Items.GOLD_NUGGET;
			case SADDLER -> Items.LEATHER;
			case JUDGE -> Items.WRITABLE_BOOK;
			case POSTMASTER -> Items.PAPER;
			case DOCTOR -> Items.GLASS_BOTTLE;
			case LIBRARIAN -> Items.BOOK;
			case MERCHANT -> Items.EMERALD;
			case GRAVEDIGGER -> Items.IRON_SHOVEL;
			case PUPPETEER -> Items.STICK;
			case GAMESMASTER -> Items.PAPER;
			case SWEEPER -> net.mcreator.mythologyolenchik.home.HomeContent.broom;
			case LAMPLIGHTER -> Items.TORCH;
			case PORTER -> Items.BARREL;
			default -> Items.AIR;
		};
	}

	/** Будівля, де працює (або HOUSE — удома/на подвір'ї). */
	public BuildingType workplace() {
		return switch (this) {
			case SMITH -> BuildingType.SMITHY;
			case PRIEST -> BuildingType.SHRINE;
			case INNKEEPER, HOSTLER -> BuildingType.TAVERN;
			case MILLER -> BuildingType.MILL;
			case STOREKEEPER -> BuildingType.WAREHOUSE;
			case BATHKEEPER -> BuildingType.BATHHOUSE;
			case JUDGE -> BuildingType.COURTHOUSE;
			case POSTMASTER -> BuildingType.POST_OFFICE;
			case DOCTOR -> BuildingType.HOSPITAL;
			case LIBRARIAN -> BuildingType.LIBRARY;
			case MERCHANT -> BuildingType.TRADING_HOUSE;
			case GRAVEDIGGER -> BuildingType.CEMETERY;
			case PUPPETEER -> BuildingType.THEATRE;
			case GAMESMASTER -> BuildingType.GAMEHOUSE;
			default -> BuildingType.HOUSE;
		};
	}
}
