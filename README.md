<div align="center">
  <h1>Folkwander</h1>
  <p>Мод для Minecraft про українські перекази, сільське життя й нечисть.</p>
  <p>
    <img alt="Minecraft 1.20.1" src="https://img.shields.io/badge/Minecraft-1.20.1-5a803d">
    <img alt="Forge 47.2.0" src="https://img.shields.io/badge/Forge-47.2.0-33465b">
    <a href="https://github.com/Brawlerik/folkwander/actions/workflows/build.yml"><img alt="Статус збірки" src="https://github.com/Brawlerik/folkwander/actions/workflows/build.yml/badge.svg"></a>
    <img alt="Java 17" src="https://img.shields.io/badge/Java-17-b45c30">
  </p>
  <p><a href="README.en.md">English</a> · <a href="CHANGELOG.md">Історія змін</a> · <a href="https://github.com/Brawlerik/folkwander/issues">Повідомити про баг</a></p>
</div>

![Велика наддніпрянська церква, вигляд фасаду і збоку](.github/media/viy-church.png)

> **В активній розробці.** Публічний код може містити незавершені механіки та вильоти гри.

## Що є в моді

- **Поселення.** Українські села з регіональною забудовою, подвір’ями, польовими господарствами, корчмами та церквами.
- **Сюжетні квести.** Розпитуй мешканців, збирай докази й відкривай історії про Вія, домовика, старий млин та інших персонажів.
- **Зачаровані ліси.** Шукай сліди Лісовика, досліджуй стежки й лісові споруди.
- **Мандрівки за межами сіл.** Досліджуй придорожні криниці, мости, печери й інші споруди.
- **Побут.** Килими, ікони, вивіски, музичні інструменти, глиняний посуд і страви для облаштування власної хати.

## Галерея споруд

| Сільські будівлі | Споруди за межами сіл |
| --- | --- |
| ![Пекарня, лазня, комора й майстерня](.github/media/village-buildings.jpg) | ![Криниця, міст, печера й лісові споруди](.github/media/wayside-structures.jpg) |

## Встановлення та збірка

1. Встанови Minecraft **1.20.1**, Forge **47.2.0** і Java **17**.
2. Додай JAR моду та **Diegesis 1.0.0-beta.11** до теки `mods` того самого профілю. [Diegesis](https://github.com/Pocky-l/diegesis)
3. Для перевірки генерації поселень і споруд створи новий світ або досліди ще не згенеровані чанки.

Щоб зібрати мод із коду, запусти `./gradlew build` на Linux або macOS чи `gradlew.bat build` на Windows. JAR з’явиться в `build/libs/`. Перша збірка потребує інтернету для залежностей Forge і Gradle. [Як працювати з кодом і надсилати виправлення](CONTRIBUTING.md)

## Авторство

Автор моду — **brawlerik**. Проєкт використовує [MCreator](https://mcreator.net/). Збірка використовує Diegesis від Pocky за ліцензією MIT. [Ліцензія Diegesis](libs/DIEGESIS-LICENSE.txt)
