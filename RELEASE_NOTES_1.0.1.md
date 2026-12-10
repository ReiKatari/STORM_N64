# STORM N64 1.0.1

## English (en)
- Fixed Android EGL / HW_RENDER crash on game launch (clear_current after loader init, deferred context_reset on emu thread, GLES 3.2 -> 3.1 -> 3.0 fallback, disabled ThreadedRenderer, dynamic FBO scaling).
- Fixed 64DD subsystem booting (retro_load_game_special with IPL.n64 + disk/cart), Aleck 64 .u3 extraction and byteswapping, Windows .zip/.7z ROM launching, and BIOS auto-staging.
- Completed N64 touch and controller layout: separate Left Analog Stick + D-Pad, 4 discrete circular C-Up/C-Down/C-Left/C-Right buttons (with optional C-Stick toggle), L, R, Z, START, full -32767..32767 analog range, and XInput Right Stick C-button mapping.
- Added "All" filter tab in STORM GAMES WORLD, compact "RA" badges, bundled Libretro N64 & 64DD boxart indices, and scrubbed all legacy strings.

## Русский (ru)
- Исправлен вылет Android EGL / HW_RENDER при запуске игр (освобождение EGL-контекста после загрузки, отложенный context_reset на потоке эмуляции, фоллбэк GLES 3.2 -> 3.1 -> 3.0, отключение ThreadedRenderer и динамический размер FBO).
- Исправлен запуск 64DD через подсистему (retro_load_game_special с IPL.n64), распаковка и byteswap ROM Aleck 64 (.u3), запуск .zip/.7z ROM на Windows и авто-распаковка BIOS.
- Завершён сенсорный и геймпадный ввод N64: раздельный левый аналоговый стик и D-Pad, 4 отдельные кнопки C-Up/C-Down/C-Left/C-Right (и опция C-Stick), L, R, Z, START, полный диапазон аналога -32767..32767 и маппинг правого стика XInput на C-кнопки.
- Добавлен первый фильтр "Все" в STORM GAMES WORLD, компактный бейдж "RA", встроенные индексы обложек N64 / 64DD и очищены все устаревшие строки.

## Español (es)
- Corregido el cierre en Android EGL / HW_RENDER al iniciar juegos (clear_current, context_reset diferido al hilo de emulacion, respaldo GLES 3.2 -> 3.1 -> 3.0 y escalado dinamico de FBO).
- Mejorado el arranque de 64DD por subsistema, extraccion Aleck 64 (.u3) y lanzamiento de archivos .zip/.7z en Windows.
- Controles tactiles y mando N64 completos: stick analogico izquierdo y cruceta, 4 botones C independientes, L, R, Z, START y rango analogico completo.
- Agregado filtro "Todo" en STORM GAMES WORLD, insignia compacta "RA" e indices de caratulas N64 / 64DD.

## Français (fr)
- Correction du crash Android EGL / HW_RENDER au lancement (clear_current, context_reset differe sur le thread d'emulation, secours GLES 3.2 -> 3.1 -> 3.0 et FBO dynamique).
- Demarrage sous-systeme 64DD corrige, extraction Aleck 64 (.u3), lancement .zip/.7z sous Windows et deploiement BIOS automatique.
- Manette tactile N64 complete : stick analogique gauche + croix, 4 boutons C discrets, L, R, Z, START et plage analogique complete.
- Ajout du filtre "Tout" dans STORM GAMES WORLD, badge "RA" compact et index de jaquettes N64 / 64DD.

## Deutsch (de)
- Absturz bei Spielstart unter Android (EGL / HW_RENDER) behoben (clear_current, verzogerter context_reset im Emu-Thread, GLES 3.2 -> 3.1 -> 3.0 Fallback, dynamische FBO-Skalierung).
- 64DD-Subsystem-Start, Aleck 64 .u3-Extraktion, Windows .zip/.7z-Start und automatische BIOS-Bereitstellung korrigiert.
- Vollstandiges N64-Touch- und Gamepad-Layout: linker Analogstick + D-Pad, 4 einzelne C-Tasten, L, R, Z, START und voller Analogbereich.
- Filter "Alle" in STORM GAMES WORLD, kompaktes "RA"-Abzeichen sowie N64 / 64DD Cover-Indizes hinzugefugt.

## Italiano (it)
- Risolto il crash Android EGL / HW_RENDER all'avvio dei giochi (clear_current, context_reset differito sul thread di emulazione, fallback GLES 3.2 -> 3.1 -> 3.0 e FBO dinamico).
- Avvio sottosistema 64DD, estrazione Aleck 64 (.u3), avvio .zip/.7z su Windows e preparazione automatica BIOS migliorati.
- Controlli touch e pad N64 completi: stick analogico sinistro + D-Pad, 4 tasti C discreti, L, R, Z, START e gamma analogica completa.
- Aggiunto filtro "Tutti" in STORM GAMES WORLD, badge compatto "RA" e indici copertine N64 / 64DD.

## Português (pt)
- Corrigida falha Android EGL / HW_RENDER ao iniciar jogos (clear_current, context_reset adiado na thread de emulacao, fallback GLES 3.2 -> 3.1 -> 3.0 e FBO dinamico).
- Corrigido arranque 64DD por subsistema, extracao Aleck 64 (.u3), execucao .zip/.7z no Windows e BIOS automatico.
- Controle tatil N64 completo: analogico esquerdo + direcional, 4 botoes C discretos, L, R, Z, START e alcance analogico completo.
- Adicionado filtro "Todos" no STORM GAMES WORLD, selo compacto "RA" e indices de capas N64 / 64DD.

## Bahasa Indonesia (id)
- Perbaikan crash Android EGL / HW_RENDER saat memulai game (clear_current, context_reset pada thread emulasi, fallback GLES 3.2 -> 3.1 -> 3.0, FBO dinamis).
- Perbaikan boot subsistem 64DD, ekstraksi Aleck 64 (.u3), peluncuran .zip/.7z di Windows, dan penyiapan BIOS otomatis.
- Gamepad sentuh N64 lengkap: stik analog kiri + D-Pad, 4 tombol C terpisah, L, R, Z, START, dan rentang analog penuh.
- Menambahkan filter "Semua" di STORM GAMES WORLD, lencana ringkas "RA", dan indeks sampul N64 / 64DD.

## 日本語 (ja)
- Android 起動時の EGL / HW_RENDER クラッシュを修正しました (clear_current、エミュスレッドでの context_reset、GLES 3.2 -> 3.1 -> 3.0 フォールバック、動的 FBO)。
- 64DD サブシステム起動、Aleck 64 (.u3) 展開、Windows での .zip/.7z 起動、BIOS 自動配置を修正しました。
- N64 タッチおよびコントローラ入力を強化: 左アナログ + 十字キー、4つの独立 C ボタン、L / R / Z / START、完全アナログ範囲に対応。
- STORM GAMES WORLD に「すべて」フィルタ、コンパクトな「RA」バッジ、N64 / 64DD カバー索引を追加しました。

## 한국어 (ko)
- Android 게임 실행 시 EGL / HW_RENDER 충돌을 수정했습니다 (clear_current, 에뮬 스레드 context_reset 지연, GLES 3.2 -> 3.1 -> 3.0 폴백, 동적 FBO).
- 64DD 서브시스템 부팅, Aleck 64 (.u3) 추출, Windows .zip/.7z 실행 및 BIOS 자동 배치를 수정했습니다.
- N64 터치 및 게임패드 입력 완성: 왼쪽 아날로그 + 방향키, 4개 독립 C 버튼, L / R / Z / START 및 전체 아날로그 범위 지원.
- STORM GAMES WORLD "전체" 필터, 간결한 "RA" 배지 및 N64 / 64DD 커버 색인을 추가했습니다.

## 中文 (zh)
- 修复 Android 启动游戏时的 EGL / HW_RENDER 崩溃 (加载后 clear_current、模拟线程延迟 context_reset、GLES 3.2 -> 3.1 -> 3.0 回退与动态 FBO)。
- 修复 64DD 子系统启动、Aleck 64 (.u3) 解压与字节序转换、Windows 端 .zip/.7z 启动及 BIOS 自动部署。
- 完善 N64 触控与手柄布局: 独立左摇杆与十字键、4 个独立 C 键、L / R / Z / START 及完整模拟摇杆范围。
- 在 STORM GAMES WORLD 新增 "全部" 筛选、精简 "RA" 徽章与 N64 / 64DD 封面索引。

## हिन्दी (hi)
- गेम लॉन्च पर Android EGL / HW_RENDER क्रैश को ठीक किया गया (clear_current, एम्यू थ्रेड पर context_reset, GLES 3.2 -> 3.1 -> 3.0 फ़ॉलबैक, डायनामिक FBO)।
- 64DD सबसिस्टम बूटिंग, Aleck 64 (.u3) एक्सट्रैक्शन, Windows .zip/.7z लॉन्च और ऑटो BIOS स्टेजिंग ठीक किए गए।
- पूर्ण N64 टच और कंट्रोलर लेआउट: बायां एनालॉग स्टिक + D-Pad, 4 अलग C-बटन, L, R, Z, START और पूर्ण एनालॉग रेंज।
- STORM GAMES WORLD में "सभी" फ़िल्टर, कॉम्पैक्ट "RA" बैज और N64 / 64DD कवर इंडेक्स जोड़े गए।
