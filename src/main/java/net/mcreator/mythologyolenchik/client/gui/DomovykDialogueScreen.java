package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;

import net.mcreator.mythologyolenchik.world.inventory.DomovykDialogueMenu;
import net.mcreator.mythologyolenchik.network.MythologyOlenchikModVariables;
import net.mcreator.mythologyolenchik.network.MythologyOlenchikModMessages;
import net.mcreator.mythologyolenchik.network.DomovykDialogueButtonMessage;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;

/** Розмова з домовиком — субтитрами, як і всі інші; рецепти (люлька, обереги) — картинкою над субтитром. */
public class DomovykDialogueScreen extends AbstractContainerScreen<DomovykDialogueMenu> implements Subtitles.Conversation {
	private static final ResourceLocation texture = new ResourceLocation("mythology_olenchik:textures/screens/domovyk_dialogue.png");

	private final Level world;
	private final Player entity;
	private double lastStep = -1;
	private int lastStage = -1;
	private int questVersion = -1;
	private DomovykEntity domovyk;
	/** Субтитр: що зараз каже дід, скільки тіків від початку репліки, скільки «думав». */
	private String said = "";
	private int ticks, dots, open;
	private boolean first = true, shownChoices;

	@Override
	public int speakerId() {
		return domovyk != null ? domovyk.getId() : -1;
	}

	private boolean revealed() {
		return ticks >= dots && (ticks - dots) * Subtitles.CPS >= said.length();
	}

	@Override
	protected void containerTick() {
		open++;
		ticks++;
		String now = net.minecraft.ChatFormatting.stripFormatting(dialogueText());
		if (!now.equals(said)) {
			said = now;
			ticks = 0;
			dots = first ? 18 : 7;
			first = false;
			Subtitles.speak(speakerId(), said, dots);
		}
		if (revealed() != shownChoices)
			this.init(this.minecraft, this.width, this.height);
	}

	@Override
	public boolean mouseClicked(double x, double y, int b) {
		if (!revealed()) {
			ticks = dots + (int) Math.ceil(said.length() / Subtitles.CPS) + 1;
			Subtitles.silence();
			this.init(this.minecraft, this.width, this.height);
			return true;
		}
		return super.mouseClicked(x, y, b);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (revealed() && key >= org.lwjgl.glfw.GLFW.GLFW_KEY_1 && key <= org.lwjgl.glfw.GLFW.GLFW_KEY_2) {
			for (var w : children())
				if (w instanceof Subtitles.Choice c && c.index == key - org.lwjgl.glfw.GLFW.GLFW_KEY_1) {
					c.onClick(0, 0);
					return true;
				}
		}
		if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_E)
			return true; // клавіша інвентаря не закриває розмову посеред слова
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public void removed() {
		Subtitles.closed(speakerId());
		super.removed();
	}

	public DomovykDialogueScreen(DomovykDialogueMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		this.world = container.world;
		this.entity = container.entity;
		this.imageWidth = 240;
		this.imageHeight = 180;
	}

	private double currentStep() {
		return entity.getCapability(MythologyOlenchikModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(new MythologyOlenchikModVariables.PlayerVariables()).domovyk_chant_count;
	}

	private int currentStage() {
		return domovyk != null ? domovyk.getQuestStage() : 0;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		Subtitles.bars(guiGraphics, width, height, open + partialTicks);
		if (currentStep() != lastStep || currentStage() != lastStage || questVersion != net.mcreator.mythologyolenchik.quest.ClientQuests.version)
			this.init(this.minecraft, this.width, this.height); // оновлюємо кнопки під новий крок
		// субтитр знизу, над ним — відповіді гравця
		int n = shownChoices ? 2 : 0;
		int bottom = n > 0 ? height - Subtitles.BAR - 6 - n * 13 - 6 : height - Subtitles.BAR - 8;
		float t = ticks + partialTicks;
		int top = Subtitles.line(guiGraphics, font, width, bottom, speakerName(), said, false, Math.max(0, (t - dots) * Subtitles.CPS), t < dots, t);
		if (showsPipeRecipe()) {
			// картинка рецепта — аркушем над субтитром
			leftPos = (width - 290) / 2;
			topPos = Math.max(Subtitles.BAR + 2 - 40, top - 8 - 160);
			guiGraphics.fill(leftPos + 6, topPos + 38, leftPos + 284, topPos + 160, 0xE0E9DDBF);
		}
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		if (showsPipeRecipe())
			renderPipeRecipe(guiGraphics, mouseX, mouseY);
		QuestRecipes.Kind chore = choreRecipe();
		if (chore != null) {
			int x = (width - QuestRecipes.WIDTH) / 2, y = top - 14 - QuestRecipes.HEIGHT;
			guiGraphics.fill(x - 6, y - 6, x + QuestRecipes.WIDTH + 6, y + QuestRecipes.HEIGHT + 6, 0xD8E9DDBF);
			RecipeDraw d = new RecipeDraw(guiGraphics, font, RecipeDraw.VANILLA, mouseX, mouseY);
			QuestRecipes.draw(d, chore, x, y);
			d.renderHoverTooltip();
		}
	}

	/** Дід дав справу з оберегом, і гравець його ще не зробив — показуємо, як зробити. */
	@javax.annotation.Nullable
	private QuestRecipes.Kind choreRecipe() {
		if (lastStage != DomovykEntity.STAGE_APPEASED || entity == null)
			return null;
		net.mcreator.mythologyolenchik.quest.Quest q = DomovykEntity.activeChore(entity);
		if (q == null || net.mcreator.mythologyolenchik.quest.Quests.step(entity, q) != 0)
			return null;
		return q == net.mcreator.mythologyolenchik.quest.Quest.HORSESHOE ? QuestRecipes.Kind.HORSESHOE
				: q == net.mcreator.mythologyolenchik.quest.Quest.TOWEL ? QuestRecipes.Kind.TOWEL : null;
	}

	/** Домовик пояснює, як зробити люльку: на останньому кроці першої розмови і поки чекає на люльку. */
	private boolean showsPipeRecipe() {
		if (hasPipe())
			return false; // люлька вже є — рецепт не потрібен
		return lastStage == DomovykEntity.STAGE_QUEST || (lastStage == DomovykEntity.STAGE_SUMMONED && lastStep >= 2);
	}

	/** Картинка: 1) ступа  2) люлька  3) ступа + гриб -> порошок  4) люлька + порошок -> набита люлька. */
	private void renderPipeRecipe(GuiGraphics g, int mouseX, int mouseY) {
		RecipeDraw d = new RecipeDraw(g, font, RecipeDraw.VANILLA, mouseX, mouseY);
		int l = leftPos, t = topPos;
		ItemStack wood = new ItemStack(Items.OAK_WOOD), e = ItemStack.EMPTY;
		ItemStack bowl = net.mcreator.mythologyolenchik.pottery.PotteryContent.stack(
				net.mcreator.mythologyolenchik.pottery.PotteryForm.CUP, false, 1);
		ItemStack stupa = new ItemStack(MythologyOlenchikModItems.STUPA.get());
		ItemStack pipe = new ItemStack(MythologyOlenchikModItems.WOODEN_PIPE.get());
		ItemStack mushroom = new ItemStack(MythologyOlenchikModItems.FOREST_MUSHROOM.get());
		ItemStack powder = new ItemStack(MythologyOlenchikModItems.GROUND_MUSHROOM.get());
		ItemStack packed = new ItemStack(MythologyOlenchikModItems.PACKED_PIPE.get());

		// 1. ступа
		d.text("§l1.§r Ступа", l + 14, t + 44);
		d.grid(l + 14, t + 55, e, e, e, bowl, new ItemStack(Items.STICK), e, e, e, e);
		d.arrow(l + 73, t + 74);
		d.slot(l + 99, t + 73, stupa);
		// 2. люлька
		d.text("§l2.§r Люлька", l + 160, t + 44);
		d.grid(l + 160, t + 55, e, e, wood, wood, e, wood, wood, wood, e);
		d.arrow(l + 219, t + 74);
		d.slot(l + 245, t + 73, pipe);
		// 3. перетерти гриби
		d.text("§l3.§r Перетри гриб", l + 14, t + 116);
		d.slot(l + 14, t + 127, stupa);
		d.plus(l + 36, t + 131);
		d.slot(l + 49, t + 127, mushroom);
		d.arrow(l + 72, t + 128);
		d.slot(l + 99, t + 127, powder);
		g.drawString(font, "§8поклади гриб і крути товкач", l + 14, t + 148, 0xFF555555, false);
		// 4. набити люльку
		d.text("§l4.§r Набий люльку", l + 160, t + 116);
		d.slot(l + 160, t + 127, pipe);
		d.plus(l + 182, t + 131);
		d.slot(l + 195, t + 127, powder);
		d.arrow(l + 218, t + 128);
		d.slot(l + 245, t + 127, packed);
		g.drawString(font, "§8у верстаті", l + 160, t + 148, 0xFF555555, false);
		d.renderHoverTooltip();
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int gx, int gy) {
		// жодного вікна: лише субтитри
	}

	private boolean hasPipe() {
		return entity != null && DomovykEntity.hasPipeInInventory(entity);
	}

	/** Чи це той момент, коли гравець може віддати люльку просто з розмови. */
	private boolean canHandPipe() {
		return hasPipe() && (lastStage == DomovykEntity.STAGE_QUEST || (lastStage == DomovykEntity.STAGE_SUMMONED && lastStep >= 2));
	}

	private String dialogueText() {
		int stage = lastStage;
		if (hasPipe()) {
			if (stage == DomovykEntity.STAGE_QUEST)
				return "О! Чую, чую — тютюнцем грибним пахне! Таки приніс люльку? Ну то не тримай за пазухою, давай її сюди!";
			if (stage == DomovykEntity.STAGE_SUMMONED && lastStep == 0)
				return "Ти мене кашею приманив... Стривай-но. А чим це від тебе пахне? Чи не люлькою набитою?";
			if (stage == DomovykEntity.STAGE_SUMMONED && lastStep >= 2)
				return "Багато нас... Та історії без люльки не розповідаються. А в тебе, бачу, вже є набита! Хитрий який — знав, чим старого задобрити. Ану ж давай її сюди.";
		}
		if (stage == DomovykEntity.STAGE_QUEST)
			return "Ну? Де моя люлька? Дивись, як її зробити, — та не барись, бо в коморі щось пропаде...";
		if (stage == DomovykEntity.STAGE_APPEASED)
			return appeasedText();
		if (lastStep == 0)
			return "Ти мене кашею приманив... І що далі, шукачу пригод?";
		if (lastStep == 1)
			return "Я — пам'ять цих стін. Бережу вогнище від темряви. А як мене не шанують — то й шкоду чиню: то з'їм щось, то сховаю, то свічку задму.";
		return "Багато нас... Та історії без люльки не розповідаються. Зроби, як покажу, й принеси мені:";
	}

	/** Задобрений дід: чим допомогти, нагадування про справу, або просто тепле слово залежно від прихильності. */
	private String appeasedText() {
		net.mcreator.mythologyolenchik.quest.Quest chore = DomovykEntity.activeChore(entity);
		if (chore != null) {
			String s = switch (chore) {
				case CAT -> "Мишва замучила, сам не вправлюсь. Приведи-но в хату котика — приручи та й приведи. Коти нас бачать, ми з ними здавна дружимо: я його гладитиму, а він мишей ловитиме.";
				case HORSESHOE -> "Вночі під дверима хтось шкребеться... Скуй підкову та прибий над дверима, ріжками догори — щоб щастя в хаті трималося, а лихе через поріг не ступило.";
				case BREAD -> "Давно в хаті хлібом не пахло. Спечи хлібину та пригости мене — хліб на столі, то й лад у хаті.";
				case TOWEL -> "Хата без рушника — що двір без тину. Виший рушник та повісь на покуття, на стіну. Рушник — оберіг: він хату від лиха тримає, і мені на нього тепліше. А як вишиєш тим кольором, що в мене на сорочці, — то й зовсім рідний буде.";
				default -> "";
			};
			return lastStep >= 1 ? s : "Ну що, як там моє прохання? " + s;
		}
		int lvl = domovyk == null ? 0 : net.mcreator.mythologyolenchik.entity.DomovykIdentity.level(domovyk.getAffection());
		return switch (lvl) {
			case 0 -> "Хм. Живемо під одним дахом, та й годі. Шануй хату — то й я тебе шануватиму.";
			case 1 -> "Димок добрий... Стерегтиму хату, нечисть під порогом не сховається. Тільки не кривди мене.";
			case 2 -> "А, це ти! Сідай, погрійся. Піч я притримав, щоб не вистигла.";
			case 3 -> "Свій ти мені вже. Скриньки поскладав, свічки засвітив — усе як слід. Може, пригостиш старого?";
			default -> "Рідна душа... Поки я тут, жодне лихо цієї хати не торкнеться. Хай тобі щастить, дитино.";
		};
	}

	/** Ім'я діда в субтитрі: задобрений — своє ім'я, вдача й ставлення. */
	private String speakerName() {
		if (domovyk != null && lastStage == DomovykEntity.STAGE_APPEASED) {
			net.mcreator.mythologyolenchik.entity.DomovykIdentity id = domovyk.getIdentity();
			String like = domovyk.isLikeRevealed() ? " §8· любить: " + id.likes.name : "";
			return id.name() + " §7· " + id.character.title + " §8· " + net.mcreator.mythologyolenchik.entity.DomovykIdentity.levelName(domovyk.getAffection()) + like;
		}
		return "Домовик";
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (showsPipeRecipe())
			guiGraphics.drawString(this.font, Component.literal("§6Принеси набиту люльку — і заживемо в мирі."), 14, 150, -12829636, false);
	}

	@Override
	public void init() {
		if (domovyk == null || !domovyk.isAlive()) {
			domovyk = world.getNearestEntity(DomovykEntity.class, TargetingConditions.forNonCombat().ignoreLineOfSight(), entity, entity.getX(), entity.getY(), entity.getZ(),
					new AABB(entity.getX() - 8, entity.getY() - 8, entity.getZ() - 8, entity.getX() + 8, entity.getY() + 8, entity.getZ() + 8));
		}
		lastStep = currentStep();
		lastStage = currentStage();
		questVersion = net.mcreator.mythologyolenchik.quest.ClientQuests.version;
		// з картинкою рецепта вікно ширше
		this.imageWidth = showsPipeRecipe() ? 290 : 240;
		this.imageHeight = showsPipeRecipe() ? 214 : choreRecipe() != null ? 236 : 180;
		super.init();
		shownChoices = revealed();
		if (!shownChoices)
			return;
		int domovykID = domovyk != null ? domovyk.getId() : -1;

		String right, left;
		if (canHandPipe()) {
			right = "Тримай, діду";
			left = "Потім";
		} else if (lastStage == DomovykEntity.STAGE_QUEST) {
			right = "Вже несу!";
			left = "Закрити";
		} else if (lastStage == DomovykEntity.STAGE_APPEASED) {
			boolean canHelp = lastStep == 0 && domovyk != null && domovyk.nextChore(entity) != null;
			right = canHelp ? "Про завдання" : lastStep >= 1 ? "Зроблю, діду" : "Дякую, діду";
			left = "Закрити";
		} else {
			right = lastStep == 0 ? "Хто ти?" : lastStep == 1 ? "Чи багато вас?" : "Я все знайду";
			left = lastStep == 0 ? "Йди геть!" : "Закрити";
		}
		int widest = Math.max(font.width(right), font.width(left)) + font.width("▸ 9. ");
		int x = (width - widest) / 2, y = height - Subtitles.BAR - 6 - 2 * 13;
		Subtitles.Choice a = new Subtitles.Choice(0, right, () -> MythologyOlenchikModMessages.INSTANCE.sendToServer(new DomovykDialogueButtonMessage(1, domovykID)));
		Subtitles.Choice b = new Subtitles.Choice(1, left, () -> MythologyOlenchikModMessages.INSTANCE.sendToServer(new DomovykDialogueButtonMessage(0, domovykID)));
		a.setX(x);
		a.setY(y);
		a.setWidth(widest);
		b.setX(x);
		b.setY(y + 13);
		b.setWidth(widest);
		this.addRenderableWidget(a);
		this.addRenderableWidget(b);
	}
}
