# STORM N64 1.3.17

## RU
- Унифицированы фильтр платформ SGW («Все платформы» в строке 1 без вкладок «Переводы»/«Обновления», `E323`), меню паузы в стиле STORM DREAM без баннера фильтра и с нижним отступом (`E330`), а также многострочный ввод чит-кодов с кнопкой «Добавить к коду» на Android и Windows (`E331`).
- Унифицирован каталог STORM GAMES WORLD по стандарту STORM DREAM: удалены дубли «Переводы» и «Обновления» из списка платформ (`E323`).
- В диалог обновления добавлена нижняя кнопка Назад (`StormModalDialog`, `E326`), проверены запрос доступа к хранилищу (`E324`) и экран пустой библиотеки (`E325`).
- Перенесено потоковое копирование файлов (`E327`) и добавлена SIMD-векторизация (ARM64 NEON / x86_64 SSE2) конвертации RGB565 без делений (`E329`).
- Устранено схлопывание диалога обновления: оболочка карточки ограничена по высоте без внешнего `verticalScroll` (`E318`).
- Усилена двухэтапная стереопанорама DSP (`C++` и Windows `C#`): вогнутая кривая `pow(t, 0.68)`, буфер 512 сэмплов, двойной отвод Haas (86/211), мягкий лимитер без клиппинга и точный проход на уровне 0 (`E319`).
- Возвращён единый тёмный запрос доступа к хранилищу `/storage/emulated/0/STORM N64/` при первом запуске (после первого кадра, поддержка API 30+ и API < 30, автоперескан при выдаче прав, `E320`).
- Удалён перехват комбинации `START + SELECT` / `START + MODE` для открытия меню паузы: нажатие чисто передаётся в игру (`E321`).
- Убраны дубли скорости ускорения и перемотки из раздела «Система и BIOS»: настройки оставлены строго в «Управление и геймпады» (`E322`).

## EN
- Unified SGW platform filter (`All Platforms` on row 1 with no `Translations`/`Updates` tabs, `E323`), STORM DREAM-aligned Pause Menu without the filter banner and with safe bottom padding (`E330`), and multi-line cheat input with `Add to code` on Android and Windows (`E331`).
- Unified STORM GAMES WORLD to match STORM DREAM: removed duplicate Translations and Updates entries from the platform dropdown (`E323`).
- Added the unified bottom Back bar to the update dialog (`StormModalDialog`, `E326`) and verified storage prompt (`E324`) and empty-library startup (`E325`).
- Switched remaining reads/sidecar copies to 64 KB streaming (`E327`) and vectorized RGB565 pixel conversion with division-free ARM64 NEON / x86_64 SSE2 SIMD (`E329`).
- Fixed update dialog collapse by keeping the outer card shell bounded with zero nested `verticalScroll` (`E318`).
- Upgraded dual-stage Stereo Panorama DSP (`C++` and Windows `C#`): concave `pow(t, 0.68)` curve, 512-sample ring buffer, dual-tap Haas decorrelator (86/211), clip-free soft-knee limiter, and bit-exact L0 passthrough (`E319`).
- Restored the first-launch post-first-frame dark storage permission prompt for `/storage/emulated/0/STORM N64/` covering API 30+ and API < 30 with automatic rescan once granted (`E320`).
- Removed the `START + SELECT` / `START + MODE` quick-menu intercept so the combo passes cleanly to games (`E321`).
- Removed duplicate Fast-Forward and Rewind speed entries from System & BIOS, keeping them solely inside Controls & Gamepads (`E322`).

## DE
- SGW-Plattformfilter (`Alle Plattformen` in Zeile 1 ohne Tabs `Übersetzungen`/`Updates`, `E323`), einheitliches STORM DREAM-Pausenmenü ohne Filterbanner mit sicherem unteren Abstand (`E330`) und mehrzeilige Cheat-Eingabe mit `Zum Code hinzufügen` unter Android und Windows (`E331`).
- Update-Dialog ohne verschachteltes `verticalScroll` begrenzt (`E318`), zweistufiges Dual-Tap-Haas-Stereopanorama-DSP verbessert (`E319`), erster dunkler Speicherberechtigungs-Dialog für `/storage/emulated/0/STORM N64/` wiederhergestellt (`E320`), `START + SELECT`-Menükürzel entfernt (`E321`) und doppelte Vorspul-/Rückspul-Einträge bereinigt (`E322`).

## FR
- Filtre plateforme SGW unifié (`Toutes les plateformes` sur la ligne 1 sans onglets `Traductions`/`Mises à jour`, `E323`), menu pause unifié STORM DREAM sans bannière de filtre (`E330`) et saisie de codes triche multilignes avec `Ajouter au code` sur Android et Windows (`E331`).
- Fenêtre de mise à jour bornée sans `verticalScroll` imbriqué (`E318`), DSP stéréo panorama double prise Haas renforcé (`E319`), demande initiale d'accès à `/storage/emulated/0/STORM N64/` restaurée (`E320`), raccourci menu `START + SELECT` supprimé (`E321`) et doublons avance rapide/rembobinage retirés (`E322`).

## ES
- Filtro de plataformas SGW unificado (`Todas las plataformas` en fila 1 sin pestañas `Traducciones`/`Actualizaciones`, `E323`), menú de pausa unificado STORM DREAM sin banner de filtro (`E330`) y entrada de trucos multilínea con `Añadir al código` en Android y Windows (`E331`).
- Diálogo de actualización acotado sin `verticalScroll` anidado (`E318`), DSP de panorama estéreo Haas de doble toma mejorado (`E319`), aviso inicial de permisos para `/storage/emulated/0/STORM N64/` restaurado (`E320`), atajo `START + SELECT` eliminado (`E321`) y duplicados de avance/rebobinado quitados (`E322`).

## IT
- Filtro piattaforme SGW unificato (`Tutte le piattaforme` sulla riga 1 senza schede `Traduzioni`/`Aggiornamenti`, `E323`), menu di pausa unificato STORM DREAM senza banner filtro (`E330`) e inserimento trucchi multiriga con `Aggiungi al codice` su Android e Windows (`E331`).
- Finestra di aggiornamento limitata senza `verticalScroll` annidato (`E318`), DSP panorama stereo Haas a doppio tap potenziato (`E319`), richiesta iniziale per `/storage/emulated/0/STORM N64/` ripristinata (`E320`), scorciatoia `START + SELECT` rimossa (`E321`) e duplicati velocità rimossi (`E322`).

## PT-BR
- Filtro de plataformas SGW unificado (`Todas as plataformas` na linha 1 sem abas `Traduções`/`Atualizações`, `E323`), menu de pausa unificado STORM DREAM sem banner de filtro (`E330`) e entrada de códigos multilinha com `Adicionar ao código` no Android e Windows (`E331`).
- Diálogo de atualização limitado sem `verticalScroll` aninhado (`E318`), DSP de panorama estéreo Haas de duplo tap aprimorado (`E319`), pedido inicial de acesso para `/storage/emulated/0/STORM N64/` restaurado (`E320`), atalho `START + SELECT` removido (`E321`) e duplicatas de velocidade removidas (`E322`).

## JA
- SGWプラットフォームフィルタを「すべてのプラットフォーム」に統一 (`E323`)、フィルタバナーを除いたSTORM DREAM統一ポーズメニューと安全な下部余白 (`E330`)、Android/Windowsで「コードに追加」付き複数行チート入力に対応 (`E331`)。
- 更新ダイアログの入れ子スクロールを解消 (`E318`)、デュアルタップHaasステレオパノラマDSPを強化 (`E319`)、初回起動時の `/storage/emulated/0/STORM N64/` 権限確認を復元 (`E320`)、`START + SELECT` メニュー起動を削除 (`E321`)、重複していた早送り/巻き戻し速度設定を整理しました (`E322`)。

## ZH
- 统一SGW平台筛选为「全部平台」并移除翻译/更新标签 (`E323`)，统一STORM DREAM暂停菜单且移除滤镜横幅与底部裁切 (`E330`)，在Android与Windows上支持多行金手指输入及「添加到代码」按钮 (`E331`)。
- 修复更新弹窗嵌套滚动导致的折叠 (`E318`),升级双抽头 Haas 立体声全景 DSP (`E319`),恢复首次启动对 `/storage/emulated/0/STORM N64/` 的暗色存储权限提示 (`E320`),移除 `START + SELECT` 快捷菜单拦截 (`E321`),并删除系统与 BIOS 中重复的加速/倒带速度项 (`E322`)。

## KO
- SGW 플랫폼 필터를 `모든 플랫폼`으로 통일하고 번역/업데이트 탭을 제거했으며 (`E323`), 필터 배너 없는 STORM DREAM 통일 일시정지 메뉴 (`E330`), Android 및 Windows 멀티라인 치트 입력과 `코드에 추가` 버튼을 지원합니다 (`E331`).
- 업데이트 대화상자 중첩 스크롤 붕괴 수정 (`E318`), 듀얼 탭 Haas 스테레오 파노라마 DSP 강화 (`E319`), 첫 실행 `/storage/emulated/0/STORM N64/` 저장소 권한 프롬프트 복원 (`E320`), `START + SELECT` 퀵메뉴 단축키 제거 (`E321`), 시스템 및 BIOS의 중복 배속/되감기 설정을 정리했습니다 (`E322`).

## HI
- SGW प्लेटफ़ॉर्म फ़िल्टर को `सभी प्लेटफ़ॉर्म` के रूप में एकीकृत किया (`E323`), बिना फ़िल्टर बैनर के STORM DREAM पॉज़ मेनू (`E330`), तथा Android और Windows में `कोड में जोड़ें` बटन के साथ मल्टी-लाइन चीट इनपुट जोड़ा गया (`E331`)।
- अपडेट संवाद के नेस्टेड स्क्रॉल पतन को ठीक किया (`E318`), डुअल-टैप Haas स्टीरियो पैनोरमा DSP को अपग्रेड किया (`E319`), `/storage/emulated/0/STORM N64/` के लिए प्रथम लॉन्च स्टोरेज अनुमति संवाद बहाल किया (`E320`), `START + SELECT` मेनू शॉर्टकट हटाया (`E321`) और डुप्लीकेट स्पीड सेटिंग्स साफ कीं (`E322`).

## ID
- Menyatukan filter platform SGW menjadi `Semua Platform` tanpa tab Terjemahan/Pembaruan (`E323`), menu jeda terpadu STORM DREAM tanpa banner filter (`E330`), dan input cheat multi-baris dengan tombol `Tambah ke kode` di Android dan Windows (`E331`).
- Memperbaiki kolaps dialog pembaruan akibat scroll bersarang (`E318`), meningkatkan DSP panorama stereo Haas dual-tap (`E319`), memulihkan permintaan izin awal untuk `/storage/emulated/0/STORM N64/` (`E320`), menghapus pintasan menu `START + SELECT` (`E321`), dan menghapus duplikat pengaturan kecepatan (`E322`).
