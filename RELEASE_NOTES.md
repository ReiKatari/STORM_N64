# STORM N64 1.3.14

## RU
- Единое оформление интерфейса на 12 языках по канону: убраны сокращения и лишние слова, приведены к единому стилю окна, меню и диалоги.
- Полностью устранены горизонтальные списки прокрутки для вкладок, фильтров и настроек (заменены на перенос рядов FlowRow и адаптивные панели).
- Добавлены проверки геометрии кнопок и отсутствия перекрытий на 6 типовых разрешениях экрана.
- Оптимизированы STORM COMPILER и STORM CORE: выравнивание кэш-линий alignas(64), выбор AVX2/SSSE3/SSE2 через CPUID, NEON vmaxvq_u32, кэш коэффициентов стереопанорамы DSP и флаги компоновщика Release (/Gy, /OPT:REF, /OPT:ICF).

## EN
- Unified 12-language UI nomenclature: removed Russian abbreviations and redundant wording with consistent dark dialogs and menus.
- Replaced horizontal scrolling chip, tab, filter, and option strips with wrapping FlowRow layouts and responsive vertical tab rails.
- Added deterministic overlay geometry unit tests verifying zero overlap and zero clipping across 6 canonical viewports.
- Optimized STORM COMPILER and STORM CORE: alignas(64) cache-line alignment, runtime x86_64 CPUID dispatch, ARM64 NEON vmaxvq_u32, non-atomic FastMemCache counters, cached stereo panorama DSP coefficients, and Release linker flags (/Gy, /OPT:REF, /OPT:ICF).

## DE
- Vereinheitlichte 12-Sprachen-UI, FlowRow statt horizontalem Scrollen, pruefbare Overlay-Geometrie ohne Ueberlappung sowie CPUID/NEON-SIMD- und DSP-Optimierungen in Release-Version 1.3.14.

## FR
- Interface unifiee en 12 langues, dispositions FlowRow sans defilement horizontal, tests geometriques sans chevauchement et optimisations SIMD CPUID/NEON et DSP pour 1.3.14.

## ES
- Interfaz unificada en 12 idiomas, paneles FlowRow sin desplazamiento horizontal, pruebas de geometria sin solapamientos y optimizaciones SIMD CPUID/NEON y DSP en 1.3.14.

## IT
- Interfaccia unificata in 12 lingue, layout FlowRow senza scorrimento orizzontale, test geometrici senza sovrapposizioni e ottimizzazioni SIMD CPUID/NEON e DSP per 1.3.14.

## PT-BR
- Interface unificada em 12 idiomas, layouts FlowRow sem rolagem horizontal, testes de geometria sem sobreposicao e otimizacoes SIMD CPUID/NEON e DSP em 1.3.14.

## JA
- 12言語UIの統一、水平スクロールを廃止したFlowRowレイアウト、6解像度での重なりゼロ検証、CPUID/NEON SIMDとDSP係数のキャッシュ最適化を1.3.14で実装しました。

## ZH
- 1.3.14 统一12种语言界面规范,使用 FlowRow 替代横向滚动条,新增6种分辨率无重叠几何测试,并优化 CPUID/NEON SIMD 与立体声 DSP 系数缓存。

## KO
- 1.3.14에서 12개 언어 UI 통일, 가로 스크롤을 FlowRow로 전환, 6개 해상도 겹침 없음 테스트 및 CPUID/NEON SIMD와 DSP 계수 캐시 최적화를 적용했습니다.

## HI
- 1.3.14 में 12 भाषाओं का एकीकृत UI, क्षैतिज स्क्रॉल की जगह FlowRow लेआउट, 6 रिज़ॉल्यूशन पर शून्य ओवरलैप परीक्षण और CPUID/NEON SIMD व DSP ऑप्टिमाइज़ेशन जोड़े गए हैं।

## ID
- 1.3.14 menyatukan UI 12 bahasa, mengganti gulir horizontal dengan FlowRow, menambahkan uji geometri tanpa tumpang tindih pada 6 resolusi, serta optimasi SIMD CPUID/NEON dan cache koefisien DSP.
