package net.mcreator.mythologyolenchik.settlement;

/** Види будівель селища. Розміри: ширина вздовж вулиці (w) і глибина від вулиці (d) — без подвір'я. */
public enum BuildingType {
	SQUARE("Майдан"),
	HOUSE("Хата"),
	RICH_HOUSE("Заможна хата"),
	ELDER("Хата старійшини"),
	PUSTKA("Пустка"),
	SHRINE("Святиня"),
	SMITHY("Кузня"),
	TAVERN("Шинок"),
	MILL("Вітряк"),
	BARN("Клуня"),
	SCHOOL("Школа"),
	BELFRY("Дзвіниця"),
	WELL("Криниця"),
	FAIR("Ярмаркові ряди"),
	BRIDGE("Міст"),
	// місто
	TOWNHOUSE("Міщанський дім"),
	SHOP("Крамниця"),
	BARRACKS("Казарма з в'язницею"),
	WAREHOUSE("Склад"),
	BATHHOUSE("Лазня"),
	STABLE("Міські стайні"),
	COURTHOUSE("Судова палата"),
	POST_OFFICE("Поштова станція"),
	INN("Заїжджий двір"),
	HOSPITAL("Шпиталь"),
	LIBRARY("Книгозбірня"),
	CEMETERY("Цвинтар із каплицею"),
	MAYOR_HOUSE("Дім війта"),
	TRADING_HOUSE("Торговий дім"),
	GAMEHOUSE("Дім ігор"),
	THEATRE("Ляльковий театр"),
	PARK("Міський сад"),
	CITY_WELL("Міська криниця"),
	GUILD_HALL("Цеховий дім"),
	GRANARY("Громадська комора"),
	BAKERY("Сільська пекарня"),
	WHEELWRIGHT("Майстерня колісника");

	public final String title;

	BuildingType(String title) {
		this.title = title;
	}

	public static BuildingType byName(String n) {
		try {
			return valueOf(n);
		} catch (IllegalArgumentException e) {
			return HOUSE;
		}
	}
}
