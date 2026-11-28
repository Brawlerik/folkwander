# Робота з проєктом

Для збірки потрібен JDK 17. Якщо встановлено кілька версій Java, спрямуй `JAVA_HOME` до JDK 17. У репозиторії є Gradle Wrapper і версія Diegesis, потрібна для збірки.

| Система | Зібрати JAR |
| --- | --- |
| Windows | `gradlew.bat build` |
| Linux і macOS | `./gradlew build` |

Готові JAR розміщуються в `build/libs/`. Для роботи з елементами MCreator відкрий `mythology_olenchik.mcreator`. Вихідні файли гри лежать у `src/main`, елементи MCreator — в `elements/`, вихідні моделі — в `blockbench/`.

Для бага генерації додай версію моду, seed і координати. Для бага квесту вкажи, на якому кроці він виник. Перед pull request збери мод і опиши, як перевірив зміну.
