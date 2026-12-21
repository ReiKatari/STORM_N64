# STORM N64 1.3.13

## Русский (RU)
- **Стабильность Android 13 и безопасный запрос доступа к файлам:** синхронный запуск системного экрана доступа к хранилищу при старте заменен на аккуратное отложенное окно с понятным описанием на 12 языках, флагом `.commit()` и безопасной обработкой `ActivityNotFoundException`.
- **Аутентичные ТВ-таблицы калибровки и живой фон:** обновлены классические таблицы (УЭИТ-0167, ТИТ-0249 бис, SMPTE RP 219, Philips PM5544, EBU, Telefunken FuBK, RCA Индеец с оригинальным растровым шаблоном и белый снежок CRT) без посторонних подписей, добавлен прозрачный живой фон в браузере, настройках и Windows x64.
- **Корректное состояние пустой библиотеки:** карточка первоначальной настройки больше не конфликтует со сканированием и отображается только при отсутствии настроенных папок; выровнены размеры кнопок и плашек накопителей.
- **Точное сопоставление версий и загрузок SGW:** объединены метаданные и контрольные суммы (`md5`, `crc`, `fileSizeBytes`, `chdSha1`) из обоих каналов каталога, добавлено чтение SHA-1 заголовка CHD v5, приоритет `/dl/<releaseId>`, проверка размера и защита от устаревших `.part`-файлов.
- **Двухступенчатая стереопанорама DSP на Android и Windows:** внедрен процессор расширения стереобазы с моно-бас якорем (~140 Гц), псевдостерео-декоррелятором (>220 Гц, задержка 12 отсчетов и 2 фазовых фильтра) и мягким лимитером, полная подпись "Выключено" и паритет в Windows x64.

## English (EN)
- **Android 13 Storage Safety:** replaced synchronous startup all-files access launch with a post-frame dismissible 12-locale dialog, `.commit()` guard, `FLAG_ACTIVITY_NO_HISTORY`, `ActivityNotFoundException` handling, and deferred immersive fullscreen.
- **Authentic TV Calibration Cards & Live Background:** updated UEIT-0167, TIT-0249 bis, SMPTE RP 219, Philips PM5544, EBU, Telefunken FuBK, authentic RCA Indian Head bitmap asset, and CRT white snow with zero fake labels; wired transparent live background across Library, Settings, SGW, and Windows x64.
- **Empty Library Scan Guard & Onboarding Layout:** guarded onboarding strictly with `!isScanning && !hasConfiguredFolders`, added centered scanning and empty-folder cards, guarded `pruneMissingCachedRoms()` during active scans, and aligned uniform `48.dp` buttons.
- **SGW Catalog Hash Merge & Download Integrity:** merged per-platform and overview translation feeds preserving `md5`, `crc`, `fileSizeBytes`, and `chdSha1`, added CHD v5 header SHA-1 reader, prioritized `/dl/<releaseId>`, added release-aware `.part` cleanup, and verified exact downloaded size.
- **Dual-Stage Stereo Panorama DSP (Android & Windows):** deployed 140 Hz mono-bass anchor M/S widener, >220 Hz 12-sample all-pass pseudo-stereo decorrelator, soft-knee limiter above 0.85, and full Windows x64 DSP + slider parity (`0..12`).

## Español (ES)
- **STORM N64 1.3.13:** Dialogo seguro de almacenamiento en Android 13 en 12 idiomas, cartas de ajuste de TV autenticas (incluida RCA Indian Head) con fondo vivo en Android y Windows x64, proteccion de escaneo en biblioteca vacia, fusion completa de hashes SGW (`md5`/`crc`/`chdSha1`) con prioridad `/dl/<releaseId>` y DSP estereo de doble etapa con paridad en Windows.

## Français (FR)
- **STORM N64 1.3.13:** Dialogue securise d'acces au stockage sur Android 13 (12 langues), mires TV authentiques (dont RCA Indian Head) en arriere-plan transparent sur Android et Windows x64, protection du scan pour bibliotheque vide, fusion complete des hashes SGW (`md5`/`crc`/`chdSha1`) avec priorite `/dl/<releaseId>` et DSP stereo double etage sur Windows.

## Deutsch (DE)
- **STORM N64 1.3.13:** Sicherer Android-13-Speicherdialog in 12 Sprachen, authentische TV-Testbilder (inklusive RCA Indian Head) als transparenter Live-Hintergrund unter Android und Windows x64, Scan-Schutz fuer leere Bibliotheken, vollstaendige SGW-Hash-Zusammenfuehrung (`md5`/`crc`/`chdSha1`) mit `/dl/<releaseId>`-Prioritaet und Dual-Stage-Stereopanorama-DSP auf Windows.

## Italiano (IT)
- **STORM N64 1.3.13:** Finestra sicura per i permessi di archiviazione su Android 13 in 12 lingue, monoscopi TV autentici (incluso RCA Indian Head) come sfondo trasparente su Android e Windows x64, protezione scansione libreria vuota, unione hash SGW (`md5`/`crc`/`chdSha1`) con priorita `/dl/<releaseId>` e DSP stereo a doppio stadio anche su Windows.

## Português (PT-BR)
- **STORM N64 1.3.13:** Dialogo seguro de armazenamento no Android 13 em 12 idiomas, padroes de TV autenticos (incluindo RCA Indian Head) como fundo vivo transparente no Android e Windows x64, protecao durante escaneamento de biblioteca vazia, mesclagem completa de hashes SGW (`md5`/`crc`/`chdSha1`) com prioridade `/dl/<releaseId>` e DSP estereo de estagio duplo no Windows.

## Bahasa Indonesia (ID)
- **STORM N64 1.3.13:** Dialog izin penyimpanan Android 13 yang aman dalam 12 bahasa, pola uji TV autentik (termasuk RCA Indian Head) sebagai latar langsung transparan di Android dan Windows x64, perlindungan pemindaian pustaka kosong, penggabungan hash SGW (`md5`/`crc`/`chdSha1`) dengan prioritas `/dl/<releaseId>`, serta DSP panorama stereo dua tahap di Windows.

## 日本語 (JA)
- **STORM N64 1.3.13:** Android 13向けの安全なストレージ許可ダイアログ(12言語)、RCA Indian Headを含む本物のTV調整パターンとAndroid/Windows x64透過ライブ背景、空ライブラリ時のスキャン保護、SGWハッシュ統合(`md5`/`crc`/`chdSha1`)および`/dl/<releaseId>`優先取得、Windows x64対応デュアルステージ・ステレオパノラマDSPを追加しました。

## 한국어 (KO)
- **STORM N64 1.3.13:** Android 13 안전 저장소 권한 대화상자(12개 언어), RCA Indian Head를 포함한 정통 TV 테스트 패턴 및 Android/Windows x64 투명 라이브 배경, 빈 라이브러리 스캔 보호, SGW 해시 병합(`md5`/`crc`/`chdSha1`) 및 `/dl/<releaseId>` 우선 다운로드, Windows x64 듀얼 스테이지 스테레오 파노라마 DSP를 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM N64 1.3.13:** 新增 Android 13 安全存储权限提示对话框(12种语言)，更新含 RCA Indian Head 的正版 TV 测试图并在 Android 与 Windows x64 支持透明动态背景，加固空库扫描状态保护，完整合并 SGW 哈希(`md5`/`crc`/`chdSha1`)并优先使用 `/dl/<releaseId>` 下载，同时部署双级立体声全景 DSP(含 Windows x64)。

## हिन्दी (HI)
- **STORM N64 1.3.13:** Android 13 सुरक्षित स्टोरेज अनुमति संवाद (12 भाषाएं), RCA Indian Head सहित प्रामाणिक TV टेस्ट कार्ड और Android व Windows x64 पर पारदर्शी लाइव पृष्ठभूमि, खाली लाइब्रेरी स्कैन सुरक्षा, SGW हैश मर्ज (`md5`/`crc`/`chdSha1`) व `/dl/<releaseId>` प्राथमिकता और Windows x64 में डुअल-स्टेज स्टीरियो पैनोरमा DSP जोड़ा गया।
