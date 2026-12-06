# Blossom Client GUI, часть 1/3

Статус: **не собиралось с Minecraft и не запускалось в игре.** Чистые классы (`layout`, `nav`, `theme`, `i18n`, `config`) скомпилированы JDK 21 и проверены `GuiSelfTest` (96 проверок). Код, который трогает Minecraft (`ui`, `view`, `screen`, точка входа), прогнан компилятором только против моих заглушек API: это ловит опечатки, но не доказывает, что имена yarn 1.21.11 верны.

## Что сделано
- Окно: стекло (`Render2D.glass`) с тёмным тоном Background, тень, тонкая граница, скругление 9, вертикальный сайдбар слева, область контента справа. Окно чуть выше центра, пропорции 348:227 сохраняются при любом разрешении (масштаб `u` выводится из размера экрана).
- Логотип: буква `B` шрифтом Blacksword (цвет Highlight, просто глиф без украшений) и «Blossom Client» шрифтом Inter. Оба центрируются по геометрии глифов (`GlyphGeometry`).
- Шрифты: Inter (Regular и SemiBold в слоте Bold, OFL, лицензия лежит рядом) как семейство `default`, поэтому весь текст рендера уже идёт им. Blacksword только для `B`. Загрузчик `FontFamily` теперь понимает и `.otf`.
- Blossom Theme: пять цветов точно по ТЗ в `BlossomTheme`, остальные цвета выводятся из них в `Theme` (альфа, и один оттенок к белому для основного текста).
- Сайдбар: группы и вкладки, плавная плашка выбора, плавный hover, сохранение последней вкладки.
- Поиск: лупа, раскрывающееся поле, ввод, Backspace, Esc (очистить, затем закрыть), Ctrl+F. Запрос доступен через `SearchField.query()`.
- Локализация `ru` и `en` (`.properties`, UTF-8) и конфиг `config/blossom-gui.properties`.
- Подготовка к части 2: `TabPage`, `PageRegistry`, `ModuleDescriptor`, `ModuleSource`. Модулей и настроек нет.

## Как открыть
Команда `/blossom` (клавиша не добавлена: сигнатуры `KeyBinding` и `InputUtil.isKeyPressed` в 1.21.9+ я не сверял).

## Файлы
Новые: `src/main/java/dev/blossom/client/gui/**`, `src/test/java/dev/blossom/client/gui/GuiSelfTest.java`, `assets/blossom_render/fonts/*`, `assets/blossom_render/lang/*`.
Изменены: `render/mc/text/FontFamily.java` (поиск `.otf`), `render/mc/TextRenderer.java` (перегрузки `width`, `lineHeight`, `ascent` с именем семейства), `fabric.mod.json` (второй клиентский entrypoint), `build.gradle` (задача `guiSelfTest`).

## Допущения
1. Пакет `dev.blossom.client.gui` и размещение в том же Gradle-проекте: ваш реальный пакет клиента неизвестен.
2. Список вкладок скопирован с референса (там другой клиент). Правится в одном файле `nav/DefaultTabs.java` плюс ключи в `lang/*.properties`.
3. Референс показывает окно чуть НИЖЕ центра, ТЗ требует выше: сделано по ТЗ (`MenuLayout.CENTER_SHIFT_Y`).
4. Иконок вкладок и блока профиля нет: нет ассетов, профиль потребовал бы выдуманных данных.
5. Язык берётся из системной локали (`auto`), а не из языка Minecraft: нужный API не сверялся.
6. Основной текст получен подмешиванием белого к Light Accent (`Theme.textWhitening`): в палитре белого нет.

## Проверить первым делом (сборка)
1. `gradle selfTest guiSelfTest` (оба без Minecraft).
2. `gradle build`. Ожидаемые места правки, если Loom не найдёт имя:
   - `screen/BlossomMenuScreen.java`: пять методов INPUT (`Click`, `KeyInput`, `CharInput`, их пакеты и методы `x()`, `y()`, `button()`, `key()`, `scancode()`, `modifiers()`, `codepoint()`);
   - остальное из `docs/VERIFY.md` (yarn-имена рендера, версии в `gradle.properties`).

## Проверить в игре
- `/blossom` в мире: окно, стекло размывает мир, тень и граница без артефактов.
- Вертикальное выравнивание `B` и названия: константы в `GlyphGeometry` измерены по файлам, а не по картинке в игре.
- Кириллица в сайдбаре, метках групп (верхний регистр) и поиске.
- Размеры при GUI scale 1 / 2 / 3 / 4 и при смене размера окна.
- Появление: плавная прозрачность и сдвиг; пока идёт анимация, стекло заменено обычной полупрозрачной заливкой (Render2D не умеет затухание стекла), затем включается стекло.
- Поиск: ввод, Esc, Ctrl+F, Backspace. Вставка из буфера не реализована.
- Весомость Bold: слот Bold занят Inter SemiBold, а не Bold.
- CFF-шрифты (`.otf`) загружены через `Font.createFont` в OpenJDK 21 здесь; на встроенной Java Minecraft не проверялось.
