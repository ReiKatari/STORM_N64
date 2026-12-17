# STORM N64 1.3.3

## Русский (RU)
- **Иконки платформ в STORM GAMES WORLD:** на чипах и фильтрах платформ (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64) теперь отображаются фирменные значки систем на Android и Windows.
- **Безопасное удаление игр с подтверждением:** добавлен пункт «Удалить игру» в контекстное меню карточек и таблицы (Android и Windows) с диалогом подтверждения, физическим удалением файла с диска и обновлением библиотеки. Облачные игры STORM GAMES WORLD защищены от удаления.
- **Улучшенная поддержка microSD и USB OTG:** устранены проблемы с дисками без UUID и сбросом кеша томов на Android, добавлено сохранение кешированных ROM при временном отключении накопителя, а на Windows сканер игнорирует системные папки (`System Volume Information`) и распознает съемные накопители.
- **Прямой запуск из каталога STORM GAMES WORLD:** добавлен опциональный переключатель в настройках папок ROM (Android и Windows) для объединения облачных игр с библиотекой и их мгновенного запуска через внутренний LRU-кеш (`sgw_stream_cache`) без захламления пользовательских папок ROM.

## English (EN)
- **Platform Icons in STORM GAMES WORLD:** platform filter chips and tabs (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64) now display dedicated system icons on both Android and Windows.
- **Safe Game Deletion with Confirmation:** added a Delete Game action to card and table context menus on Android and Windows with a confirmation modal, physical file removal, and immediate library refresh. Cloud STORM GAMES WORLD entries are strictly read-only.
- **Full microSD & USB OTG External Storage Support:** fixed null-UUID USB OTG volume handling and stale cache invalidation on Android, preserved cached ROMs when external drives are temporarily disconnected, and updated Windows scanning with `EnumerationOptions` (`IgnoreInaccessible`, `System | Hidden`) plus removable drive detection.
- **Opt-In Direct Launch from STORM GAMES WORLD:** added a reactive toggle in ROM Folders settings (Android and Windows) to merge unmatched cloud catalog entries into the main library and stream-boot them on demand through an internal LRU cache (`sgw_stream_cache`) without modifying user ROM folders.

## Español (ES)
- **STORM N64 1.3.3:** iconos de plataforma dedicados en STORM GAMES WORLD (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64), eliminación segura de juegos desde el menú contextual con confirmación en Android y Windows, soporte completo de microSD / USB OTG con conservación de juegos desconectados, y lanzamiento directo opcional desde STORM GAMES WORLD mediante caché interno LRU (`sgw_stream_cache`).

## Français (FR)
- **STORM N64 1.3.3:** icônes de plateforme dédiées dans STORM GAMES WORLD (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64), suppression sécurisée des jeux via le menu contextuel avec confirmation sur Android et Windows, prise en charge complète microSD / USB OTG avec conservation des jeux déconnectés, et lancement direct optionnel depuis STORM GAMES WORLD via cache interne LRU (`sgw_stream_cache`).

## Deutsch (DE)
- **STORM N64 1.3.3:** eigene Plattform-Symbole in STORM GAMES WORLD (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64), sicheres Löschen von Spielen über das Kontextmenü mit Bestätigung unter Android und Windows, vollständige microSD- / USB-OTG-Unterstützung mit Erhalt getrennter Laufwerke sowie optionaler Direktstart aus STORM GAMES WORLD über den internen LRU-Cache (`sgw_stream_cache`).

## Italiano (IT)
- **STORM N64 1.3.3:** icone dedicate delle piattaforme in STORM GAMES WORLD (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64), eliminazione sicura dei giochi dal menu contestuale con conferma su Android e Windows, supporto completo microSD / USB OTG con conservazione dei titoli scollegati e avvio diretto opzionale da STORM GAMES WORLD tramite cache interna LRU (`sgw_stream_cache`).

## Português (PT-BR)
- **STORM N64 1.3.3:** ícones dedicados de plataforma no STORM GAMES WORLD (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64), exclusão segura de jogos pelo menu de contexto com confirmação no Android e Windows, suporte completo a microSD / USB OTG preservando ROMs desconectados e inicialização direta opcional do STORM GAMES WORLD via cache interno LRU (`sgw_stream_cache`).

## Bahasa Indonesia (ID)
- **STORM N64 1.3.3:** ikon platform khusus di STORM GAMES WORLD (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64), hapus game aman dari menu konteks dengan konfirmasi di Android dan Windows, dukungan penuh microSD / USB OTG yang menjaga daftar game saat drive dilepas, serta peluncuran langsung opsional dari STORM GAMES WORLD melalui cache internal LRU (`sgw_stream_cache`).

## 日本語 (JA)
- **STORM N64 1.3.3:** STORM GAMES WORLD に各プラットフォーム専用アイコン (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64) を表示、Android と Windows のコンテキストメニューに確認付きゲーム削除機能を追加、microSD / USB OTG の未接続ドライブ保持とスキャン安定性を強化、さらに内部 LRU キャッシュ (`sgw_stream_cache`) による STORM GAMES WORLD 直接起動オプションを搭載しました。

## 한국어 (KO)
- **STORM N64 1.3.3:** STORM GAMES WORLD 에 전용 플랫폼 아이콘 (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64) 적용, Android 및 Windows 컨텍스트 메뉴에 확인 창 포함 게임 삭제 기능 추가, microSD / USB OTG 연결 해제 시 캐시 보존 및 스캔 안정화, 내부 LRU 캐시 (`sgw_stream_cache`)를 통한 STORM GAMES WORLD 바로 실행 옵션을 추가했습니다.

## 中文 (ZH)
- **STORM N64 1.3.3:** 在 STORM GAMES WORLD 中为各平台筛选标签 (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64) 添加专属图标，在 Android 和 Windows 右键/长按菜单中新增带确认框的安全删除游戏功能，完善 microSD / USB OTG 外置存储支持与断连缓存保留，并新增通过内部 LRU 缓存 (`sgw_stream_cache`) 直接启动 STORM GAMES WORLD 云端游戏的选项。

## हिन्दी (HI)
- **STORM N64 1.3.3:** STORM GAMES WORLD में प्लेटफ़ॉर्म फ़िल्टर के लिए समर्पित आइकन (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64), Android और Windows कॉन्टेक्स्ट मेनू में पुष्टि के साथ सुरक्षित गेम हटाने की सुविधा, microSD / USB OTG बाहरी स्टोरेज का पूर्ण समर्थन, और आंतरिक LRU कैश (`sgw_stream_cache`) के माध्यम से STORM GAMES WORLD से सीधे गेम चलाने का वैकल्पिक टॉगल जोड़ा गया है।
