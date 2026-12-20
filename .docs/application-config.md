# Настройка через `application.yaml`

Vanilla Dragon загружает пользовательские параметры из внешнего файла
`application.yaml`. Если файл отсутствует или содержит некорректный YAML, приложение
использует встроенные значения по умолчанию.

## Где найти файл

Расположение зависит от способа установки:

| Система | Расположение |
|---|---|
| Windows (MSI) | `resources\application.yaml` внутри каталога установки, обычно `C:\Program Files\Vanilla Dragon\resources\application.yaml` |
| Linux (DEB) | `resources/application.yaml` внутри каталога установки, обычно `/opt/vanilladragon/resources/application.yaml` |
| macOS (DMG) | `Vanilla Dragon.app/Contents/app/resources/application.yaml`, обычно внутри `/Applications` |
| Отдельный JAR | Рядом с JAR-файлом: `application.yaml`; также можно использовать каталог `resources` рядом с JAR |

Для установленных приложений сначала используется файл в каталоге `resources`.
При запуске отдельного JAR предпочтителен `resources/application.yaml`, если этот
каталог существует; иначе используется `application.yaml` рядом с JAR.

## Пользовательские параметры

### Интерфейс

| Параметр | По умолчанию | Описание |
|---|---:|---|
| `theme` | `system` | Тема интерфейса: `light`, `dark`, `system`, `blue`, `sepia`, `dracula`, `nord` или `amoled`. |

### Запись радио

| Параметр | По умолчанию | Описание |
|---|---:|---|
| `recording.directory` | `~/Music/Vanilla Dragon/Recordings` | Каталог для сохранения записей. |
| `recording.ffmpegPath` | `ffmpeg` | Путь к исполняемому файлу FFmpeg или имя команды из `PATH`. |
| `recording.format` | `flac` | Формат записи. В текущей версии поддерживается `flac`. |

Пример минимальной пользовательской конфигурации:

```yaml
theme: dark
recording:
  directory: "~/Music/Vanilla Dragon/Recordings"
  ffmpegPath: ffmpeg
  format: flac
```

## Дополнительные настройки для разработчика

Эти параметры предназначены для диагностики и тонкой настройки поведения вкладок.
Обычно их не требуется менять при обычном использовании приложения.

### `logging`

| Параметр | По умолчанию | Описание |
|---|---:|---|
| `logging.tabMovement` | `true` | Включает диагностический журнал перемещения вкладок. Журнал записывается в `~/Vanilla Dragon/tab-movement.log`. |

### `tabs`

| Параметр | По умолчанию | Описание |
|---|---:|---|
| `tabs.allowMoveLeft` | `true` | Разрешает предварительное перемещение вкладки влево. |
| `tabs.allowMoveRight` | `true` | Разрешает предварительное перемещение вкладки вправо. |
| `tabs.maxTabWidthDp` | `280` | Максимальная ширина вкладки в dp. |
| `tabs.leftCompensationPx` | `0` | Компенсация прокрутки при перемещении влево. |
| `tabs.rightCompensationPx` | `0` | Компенсация прокрутки при перемещении вправо. |
| `tabs.autoScrollEdgePx` | `48` | Расстояние от края окна, включающее автоматическую прокрутку. |
| `tabs.autoScrollHiddenThreshold` | `0.3` | Минимальная доля скрытой соседней вкладки для запуска прокрутки. |
| `tabs.reorderOverlapPx` | `10` | Требуемое перекрытие соседней вкладки для смены предпросмотра. |
| `tabs.placementAnimationDurationMillis` | `600` | Длительность анимации перестановки соседних вкладок в миллисекундах. |
| `tabs.reorderPause` | `1080` | Пауза между шагами предпросмотра и прокрутки в миллисекундах. |
| `tabs.scrollWheelStepPx` | `50` | Расстояние прокрутки строки вкладок за одно событие колеса мыши. |

Пример полной конфигурации дополнительных параметров:

```yaml
logging:
  tabMovement: false
tabs:
  allowMoveLeft: true
  allowMoveRight: true
  maxTabWidthDp: 280
  leftCompensationPx: 0
  rightCompensationPx: 0
  autoScrollEdgePx: 48
  autoScrollHiddenThreshold: 0.3
  reorderOverlapPx: 10
  placementAnimationDurationMillis: 600
  reorderPause: 1080
  scrollWheelStepPx: 50
```
