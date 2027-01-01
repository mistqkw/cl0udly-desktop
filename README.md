<p align="center">
  <img src="docs/readme/banner.webp" width="100%" alt="cl0udly, OpenCode on your phone and computer">
</p>

# cl0udly для ПК

cl0udly (раньше OpenCode mobile) на компьютере. Тот же клиент OpenCode, что на телефоне, в рамке
Claude desktop: заголовок с переключателем Chat / Code, сайдбар с чатами и проектами, колонка
ответа и поле ввода по замерам (см. [docs/measurements.md](docs/measurements.md)).

С телефона перенесено как есть: облачко-маскот со всеми реакциями, пиксельные облака фоном,
заставка cl0udly, индикатор работы, разбор API OpenCode и событий. Где на телефоне датчики,
здесь мышь: глаза следят за курсором, а если быстро повозить курсором по облачку, у него закружится голова.
На ноутбуке облачко замечает зарядку.

## Установить

Linux x64:

```bash
curl -fsSL https://raw.githubusercontent.com/mistqkw/cl0udly-desktop/main/get.sh | bash
```

Ставит последний релиз в `~/.local/share/cl0udly-app`, команду `cl0udly` и ярлык в меню.

Windows (`.msi` или `.zip`) и macOS (`.dmg`, Apple Silicon и Intel) — в [релизах](https://github.com/mistqkw/cl0udly-desktop/releases).
Сборки не подписаны, как их открыть — в описании релиза.
Телефонная версия: [cl0udly-mobile](https://github.com/mistqkw/cl0udly-mobile).

## Как это работает

При первом запуске cl0udly скачивает официальный OpenCode 1.x для своей системы в
`~/.local/share/cl0udly/opencode` (на Windows в `%LOCALAPPDATA%\cl0udly`, на macOS в `~/Library/Application Support/cl0udly`; контрольная сумма проверяется; дальше он обновляется сам внутри 1.x) и запускает `opencode serve` на
127.0.0.1 с паролем. Обычные чаты живут в `~/.local/share/cl0udly/chats`, для Code выбирается папка
проекта. У этого сервера свои настройки, ключи и история (`~/.local/share/cl0udly/opencode/{config,data}`),
OpenCode 2, если он стоит на ПК, их не делит. Можно подключиться и к чужому `opencode serve` (Настройки → Server).

Когда кончается бесплатный лимит OpenCode Zen (он считается по IP), чат сам переходит на GPT-OSS 20B
через Pollinations без аккаунта, как на телефоне. Текст тогда уходит на сторонний сервис.

## Виды

cl0udly, Warm, Graphite (цвета Claude desktop с этого ПК), Hairline, Notebook, OpenCode · Desktop,
OpenCode · Terminal. Рамка у всех одна, вид меняет цвета, шрифты и сообщения.

## Plan и Build, GitHub, копии

- **Plan / Build** — кнопка у поля ввода или Shift+Tab. В Plan агент только читает и предлагает план, в Build делает.
- **Вход в GitHub** — в окне Git: код показывают, вы вводите его на github.com/login/device, токен лежит в хранилище (vault) и подставляется git.
- **Keep / Undo** — в панели Changes у каждого изменённого файла: оставить или вернуть как было до агента.
- **Хранилище и копии** — вход в OpenCode, его настройки, правила и память лежат в vault вне папки OpenCode, поэтому обновление среды их не теряет. В Настройках → Аккаунт → Backup можно сохранить настройки, входы, память, правила, свои языки и навыки в zip в «Загрузки» и восстановить из него.
- **Навыки** — Настройки → Возможности → Skills: импорт из архива .zip или .skill, файла .md или папки с SKILL.md.
- **Свой язык** — Настройки → Язык → «Не нашли свой язык? Сделайте его сами» открывает чат, где агент переводит cl0udly; язык сам появляется в списке.

## Клавиши

Ctrl+N новый чат, Ctrl+O открыть проект, Ctrl+K поиск, Ctrl+Shift+Space быстрый ввод,
Ctrl+B сайдбар, Ctrl+, настройки, Shift+Tab сменить build и plan, Esc остановить ответ.

## Сборка

```bash
./dev.sh        # запуск на отдельных данных в /tmp/cl0udly-dev
./install.sh    # поставить: команда cl0udly и ярлык
```

Нужен JDK 21 (`JAVA_HOME`, по умолчанию `~/toolchain/jdk`).

## Поддержать

cl0udly бесплатный и таким останется. Если он тебе полезен, его можно поддержать на [GitHub Sponsors](https://github.com/sponsors/mistqkw).

## Лицензия

GNU GPL версии 3 или новее, текст в [LICENSE](LICENSE), подробности в [NOTICE.md](NOTICE.md). Код можно использовать, менять
и раздавать; если раздаёшь свою версию, её код должен быть открыт под той же лицензией. Имена cl0udly и almost, логотип
и маскот под лицензию не входят: форку нужны своё имя и свой значок.
