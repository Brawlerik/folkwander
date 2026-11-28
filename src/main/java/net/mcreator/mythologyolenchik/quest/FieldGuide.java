package net.mcreator.mythologyolenchik.quest;

import java.util.ArrayList;
import java.util.List;
import net.mcreator.mythologyolenchik.hut.HutEntity;
import net.mcreator.mythologyolenchik.hut.HutWitchEntity;
import net.mcreator.mythologyolenchik.settlement.Culture;
import net.mcreator.mythologyolenchik.settlement.FairHostEntity;
import net.mcreator.mythologyolenchik.settlement.MillGuestEntity;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.registries.ForgeRegistries;

public final class FieldGuide {
    public static final String MOD = "mythology_olenchik";

    public record Entry(String id, String title, String family, String range, String note, String type, int variant) {
        public ResourceLocation entityType() { return new ResourceLocation(MOD, type); }
    }

    public record People(Culture culture, String name, String land, String building, String note) {
        public String id() { return "people." + culture.id; }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    public static final Entry MOUSE = add("mouse", "Хатня миша", "Звірі", "Людські оселі",
            "Шурхотить за стіною й виходить із нори, коли в хаті тихо. Кіт у домі — перша допомога від мишачої метушні.", "mouse", 0);
    public static final Entry OX = add("ox", "Чумацький віл", "Звірі", "Шляхи й чумацькі табори",
            "Міцний парнокопитний із широким лобом. У парі тягне чумацький віз із крамом. На підйомі добре видно, як пара бере вагу на себе.", "ox", 0);
    public static final Entry STORK = add("stork", "Білий лелека", "Птахи", "Луки, береги, дахи сільських хат",
            "Ходить лугом поважним кроком, вистежує жаб і мишей, клекоче дзьобом. Гніздо мостить на даху чи стовпі й повертається до нього щовесни. Лелека на хаті — щастя в хаті.", "stork", 0);
    public static final Entry TUR = add("tur", "Тур", "Звірі", "Луки, узлісся, річкові долини",
            "Дикий бик, більший за вола. Бик темний зі світлою смугою по хребту, корова рудувата, теля світле. Стадо пильнує телят: спершу дивиться, далі пирхає й гребе ногою, а хто не відступить — того відкине рогами. Не приручається.", "tur", 0);
    public static final Entry POST = add("post_horse", "Поштовий кінь", "Звірі", "Поштові станції",
            "Упізнається за легкою збруєю. Зв’язує села дорогами, якими везуть звістки й доручення.", "post_horse", 0);
    public static final Entry TRAVEL = add("traveler_horse", "Кінь подорожнього", "Звірі", "Гості́нці й околиці сіл",
            "Верховий кінь мандрівника. У дорозі його можна побачити поряд із вершником або біля тимчасової стоянки.", "traveler_horse", 0);

    public static final Entry DOMOVYK = add("domovyk", "Домовик", "Духи", "Вогнище людської хати",
            "Тихий господар оселі. Після нічного пригощення може показатися людині. Цінує лад у хаті, добру страву й подаровану люльку.", "domovyk", 0);
    public static final Entry GHOST = add("restless_soul", "Неупокоєна душа", "Духи", "Село, де жив померлий",
            "Бліда постать пливе знайомими місцями й проходить крізь стіни. Іноді зустріч із душею веде до справи, яку людина залишила незавершеною.", "settler", -1);
    public static final Entry FIERY = add("perelesnyk", "Перелесник", "Духи", "Нічне небо й людські оселі",
            "Вогненний змій із довгим хвостом летить до людського житла. Біля печі може прибрати подобу близької людини. Вогняне сяйво видає гостя.", "perelesnyk", 0);

    private static final Entry[] HUTS = {
        add("hut_one", "Одноніжка", "Живі хатини", "Галявини та узлісся", "Невеличка хатина підстрибує на одній курячій нозі. Її найпростіше впізнати за короткими, нерівними стрибками.", "chicken_hut", 0),
        add("hut_two", "Двонога хатина", "Живі хатини", "Лісові галявини", "Дві лапи несуть будівлю й ґанок. Хатина переминається на місці, а рушаючи, розгойдує весь дах.", "chicken_hut", 1),
        add("hut_four", "Чотирилапа хатина", "Живі хатини", "Відлюдні лісові місця", "Велику будівлю тримають чотири лапи. При ході вона по черзі переносить вагу з ноги на ногу.", "chicken_hut", 2),
        add("hut_swamp", "Болотяна довгоніжка", "Живі хатини", "Болота", "Хатина Баби-Яги здіймається над болотом на високих цупких ногах. Спущена з ґанку драбина дістає аж до землі.", "chicken_hut", 3)
    };

    private static final Entry[] WITCHES = {
        add("horpyna", "Горпина", "Знахарки й відьми", "Лісові хатини", "Горпина може зустріти подорожнього як звичайна господиня. За сварки показує відьомську подобу. Обидва вигляди записані на одній сторінці.", "hut_witch", 0),
        add("motria", "Мотря", "Знахарки й відьми", "Лісові хатини", "Відлюдна господиня хатини на курячих лапах. У спокої готова до торгу. У відьомській подобі гостя зустрічає вже зовсім інакше.", "hut_witch", 1),
        add("paraska", "Травниця Параска", "Знахарки й відьми", "Лісові хатини", "Знахарка, що мешкає осторонь сільських доріг. Варто запам’ятати її обличчя в обох подобах, бо хатину легко прийняти за порожню.", "hut_witch", 2),
        add("yaga", "Баба-Яга Кістяна Нога", "Знахарки й відьми", "Болотяна хатина", "Господиня найдовгоногішої хатини. Після перемоги над хатою погоджується говорити про духів оселі й може дати свій сувій.", "hut_witch", 3)
    };

    private static final Entry[] MILL = {
        mill("boot_devil", "Чоботар", 0, "Гість невисокий, зате чоботи чути здалеку. У польових записах отримав ім’я за важкі кроки й чоботи, більші за його самого."),
        mill("straw_sentinel", "Солом’яник", 1, "Здалеку його легко прийняти за опудало на городі. На нічному млині солом’яна постать має звичку рухатися тоді, коли її ніхто не чекає."),
        mill("mill_crow", "Млиновий крук", 2, "Темний птах із кола нічних гостей. Найлегше пізнати за дзьобом і широким розмахом крил, коли він відривається від землі."),
        mill("mill_witch", "Відьма з млинової ватаги", 3, "У млиновому гурті бувають відьми в різному вбранні. Краще придивитися до обличчя й постави, коли завмирає танець."),
        mill("flying_broom", "Помелиця", 4, "Жвава мітла, що сама пускається в рух. За нічного освітлення її силует легко сплутати зі спорядженням відьми."),
        mill("one_eyed_devil", "Одноок Сторож", 5, "Велике око й широка постава відрізняють його від решти чортів. На млиновій гулянці цього гостя видно навіть за спинами інших."),
        mill("piglet_devil", "Рилько", 6, "Дрібний поросячий чорт. Короткі ноги й рухливе рило добре видно, коли він припиняє метушитися біля млина."),
        mill("boar_devil", "Кувич", 7, "Присадкуватий свиноподібний гість, більший за Рилька. За важким силуетом його легко впізнати навіть у сутінках."),
        mill("soot_devil", "Сажовик", 8, "Чорний чорт, якого важко відділити від тіні. Під світлом ліхтаря видно роги й контур морди."),
        mill("shaggy_devil", "Кудлай", 9, "Кошлатий чорт із розпатланою шерстю. Для впізнання варто порівняти його широкий силует із гладким силуетом Сажовика."),
        mill("mill_keeper", "Млиновий ґазда", 10, "Господар нічної компанії. Гурт збирається біля млина, де можна застати гостей за розмовою й розвагами."),
        mill("dulia_devil", "Дулько", 11, "Дрібний капосник із млинового гурту. Прізвисько пішло від його глузливої подоби й неспокійних витівок."),
        mill("round_devil", "Кругляк", 12, "Округлий чорт на коротких ногах. У гурті вирізняється широким тулубом і поросячим голосом."),
        mill("trickster_devil", "Чорт-наперсточник", 13, "Спритний гість, що порається біля бочки з кухлями. Коли починається гра, варто стежити за кухлем від самого початку.")
    };

    public static final Entry ELDER = add("elder", "Мудрий старець", "Люди", "Села",
            "Знає, до кого йти, коли в хаті коїться лихо. Під час розмови передає мандрівникові записник і підказує, з чого починати пошуки.", "elder", 0);
    private static final Entry[] FAIR = {
        fair("fortune_teller", "Ярмаркова ворожка", 0, "Запрошує до шатра й показує видіння у скляній кулі. Закарбоване в пам’яті видіння іноді підказує, де шукати наступну пригоду."),
        fair("strongman", "Ярмарковий силач", 1, "Приймає охочих випробувати удар молотом. Вчасний удар піднімає покажчик і може принести винагороду."),
        fair("cups_host", "Ярмарковий наперсточник", 2, "Ховає предмет під одним із трьох кухлів і міняє їх місцями. За більшої ставки доводиться стежити уважніше."),
        fair("wheel_host", "Господар колеса фортуни", 3, "Крутить дерев’яне колесо із секторами. Випадкова зупинка визначає, що дістанеться учасникові."),
        fair("charm_merchant", "Крамар оберегів", 4, "Приїздить на ярмарок із книжками й оберегами. Його шатро відрізняється товаром, який можна роздивитися зблизька."),
        fair("confectioner", "Кондитерка", 5, "Торгує ярмарковими ласощами. За солодким крамом до неї заходять і подорожні, і місцеві.")
    };

    public static final List<People> PEOPLES = List.of(
        new People(Culture.NADDNIPRO, "Наддніпрянці", "Рівнини й широкі поля", "Мазанки під чотирисхилим солом’яним дахом. Барокова церква над забудовою.", "Головні вулиці сходяться біля майдану. Двори, городи й господарські будівлі утворюють окремі садиби."),
        new People(Culture.POLISSIA, "Поліщуки", "Ліси та вологі низини", "Дерев’яні зруби, двосхилі дахи й невеликі дерев’яні святині.", "Серед дерев добре видно світлі лиштви й огорожі. Оселі тут часто стоять поруч із лісом, звідки йде дерево для будівництва."),
        new People(Culture.HUTSUL, "Гуцули", "Височини, крутосхили й хвойні ліси", "Стрімкі ґонтові дахи та хрещаті дерев’яні церкви.", "Села тримаються гірських терас. З нижньої вулиці зазвичай добре видно силуети гострих дахів."),
        new People(Culture.PODILLIA, "Подоляни", "Квітучі долини та сади", "Світлі стіни, покрівлі з черепиці й кам’яні святині.", "На тлі садів легко помітити низькі огорожі й ряди охайних подвір’їв. Камінь виділяє громадські будівлі серед житла."),
        new People(Culture.STEP, "Степовики", "Відкриті сухі рівнини", "Невисока забудова, чотирисхилі дахи й малі святині.", "Хутори видно здалеку. Широкі місця між дворами дають вихід із садиб на відкриті степові дороги."),
        new People(Culture.TATAR, "Кримські татари", "Теплі сухі землі та пісковикові уступи", "Пласкі дахи, пісковикові будівлі й мечеті.", "Вулиці проходять між світлими стінами й подвір’ями. Мечеть дає впізнаваний орієнтир серед рівних дахів."),
        new People(Culture.NORD, "Північани", "Холодні та засніжені землі", "Дерев’яні стіни, дернові дахи та високі дерев’яні святині.", "Дерновий дах насичено темніє після снігу. Над компактною забудовою вирізняється дерев’яний силует святині."),
        new People(Culture.PODUNAVYA, "Рибалки Подунав’я", "Річкові гирла, береги й заплави", "Очеретяні дахи, рибальські двори й малі святині.", "Селища тяжіють до води. Від двору до берега часто веде коротка стежка, а в господарстві видно рибальське спорядження.")
    );

    private FieldGuide() {}

    public static List<Entry> entries() { return List.copyOf(ENTRIES); }

    public static People people(Culture culture) { return PEOPLES.get(culture.ordinal()); }

    public static Entry identify(Entity entity) {
        if (entity instanceof MillGuestEntity guest)
            return guest.kind() >= 0 && guest.kind() < MILL.length ? MILL[guest.kind()] : null;
        if (entity instanceof HutEntity hut) return HUTS[hut.kind().ordinal()];
        if (entity instanceof HutWitchEntity witch) return WITCHES[witch.variant()];
        if (entity instanceof FairHostEntity host) return FAIR[host.fairRole()];
        if (entity instanceof SettlerEntity settler) {
            if (settler.ghost()) return GHOST;
            if (settler.fiery()) return FIERY;
            return null;
        }
        ResourceLocation type = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (type == null || !MOD.equals(type.getNamespace())) return null;
        return switch (type.getPath()) {
            case "mouse" -> MOUSE;
            case "ox" -> OX;
            case "stork" -> STORK;
            case "tur" -> TUR;
            case "post_horse" -> POST;
            case "traveler_horse" -> TRAVEL;
            case "domovyk" -> DOMOVYK;
            case "elder" -> ELDER;
            case "perelesnyk" -> FIERY;
            default -> null;
        };
    }

    private static Entry mill(String id, String name, int variant, String note) {
        String family = switch (variant) {
            case MillGuestEntity.SCARECROW, MillGuestEntity.CROW, MillGuestEntity.WITCH, MillGuestEntity.BROOM -> "Нічні гості";
            default -> "Чорти";
        };
        return add(id, name, family, "Нічні гуляння біля млина", note, "mill_guest", variant);
    }

    private static Entry fair(String id, String name, int role, String note) {
        return add(id, name, "Ярмаркові люди", "Мандрівні ярмарки", note, role == 0 ? "fortune_teller" : "fair_host", role);
    }

    private static Entry add(String id, String title, String family, String range, String note, String entity, int variant) {
        Entry entry = new Entry(id, title, family, range, note, entity, variant);
        ENTRIES.add(entry);
        return entry;
    }
}
