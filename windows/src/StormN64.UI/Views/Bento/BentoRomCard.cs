// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Configuration;
using StormN64.Core.Library;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Subsystems;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Bento;

/// <summary>
/// 3D Boxart Cartridge / Game Card with spine shading, color-coded Platform badge,
/// Region badge, Hardware capability badges, and Libretro cover art display.
/// </summary>
public class BentoRomCard : AuroraGlassCard
{
    private readonly N64RomRecord _rom;
    private readonly Border _box3D;
    private readonly Image _coverImage;
    private readonly Border _fallbackArt;
    private readonly TextBlock _placeholderTitle;
    private readonly TextBlock _titleText;
    private readonly TextBlock _sizeText;
    private readonly Border _starButton;
    private readonly AuroraVectorIcon _starIcon;
    private readonly Border _selectionBorder;
    private readonly WrapPanel _hwRow;
    private readonly Border _raPill;
    private readonly Border _updatePill;
    private readonly TextBlock _updatePillText;

    public N64RomRecord Rom => _rom;

    public BentoRomCard(N64RomRecord rom)
    {
        _rom = rom;
        Width = 200;
        Height = 272;
        Margin = new Thickness(6);
        SpotlightEnabled = true;
        Cursor = new Cursor(StandardCursorType.Hand);

        var rootGrid = new Grid { RowDefinitions = new RowDefinitions("152,*,Auto") };

        // 1. 3D Boxart Frame with Spine Shading
        Color platColor = GetPlatformBadgeColor(rom.Platform);
        _box3D = new Border
        {
            Width = 148,
            Height = 140,
            CornerRadius = new CornerRadius(10),
            Margin = new Thickness(0, 10, 0, 0),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            ClipToBounds = true,
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, platColor.R, platColor.G, platColor.B)),
            BorderThickness = new Thickness(1.2)
        };

        var artLayer = new Grid();

        // Fallback procedural 3D cartridge emblem when boxart is not cached yet
        var placeholder = BuildProceduralBoxPlaceholder(rom, platColor, out _placeholderTitle);
        _fallbackArt = new Border
        {
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Stretch,
            Child = placeholder
        };
        artLayer.Children.Add(_fallbackArt);

        _coverImage = new Image
        {
            Stretch = Stretch.UniformToFill,
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Stretch
        };
        LoadCoverIfPresent();
        artLayer.Children.Add(_coverImage);

        // 3D Spine Highlight (left vertical 10px bevel shading)
        var spineShade = new Border
        {
            Width = 12,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Stretch,
            IsHitTestVisible = false,
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(1, 0, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(115, 0, 0, 0), 0.0),
                    new GradientStop(Color.FromArgb(65, 255, 255, 255), 0.35),
                    new GradientStop(Color.FromArgb(0, 0, 0, 0), 1.0)
                }
            }
        };
        artLayer.Children.Add(spineShade);

        // Top gloss bevel
        var topGloss = new Border
        {
            Height = 24,
            VerticalAlignment = VerticalAlignment.Top,
            IsHitTestVisible = false,
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(55, 255, 255, 255), 0.0),
                    new GradientStop(Color.FromArgb(0, 255, 255, 255), 1.0)
                }
            }
        };
        artLayer.Children.Add(topGloss);

        // Bottom-right RetroAchievements Trophy Badge (independent toggle)
        _raPill = CreateTagBadge("RA", Color.Parse("#F59E0B"), isSolid: true);
        _raPill.HorizontalAlignment = HorizontalAlignment.Right;
        _raPill.VerticalAlignment = VerticalAlignment.Bottom;
        _raPill.Margin = new Thickness(0, 0, 7, 7);
        artLayer.Children.Add(_raPill);

        // Bottom-left stack: SGW Update Badge + Cover MOD Badge (non-overlapping)
        var bottomLeftStack = new StackPanel
        {
            Orientation = Orientation.Vertical,
            Spacing = 3,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Bottom,
            Margin = new Thickness(8, 0, 0, 7)
        };

        _updatePillText = new TextBlock
        {
            Text = N64Loc.T("BadgeUpdatePrefix"),
            FontSize = 9,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White
        };
        _updatePill = new Border
        {
            IsVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(235, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(5),
            Padding = new Thickness(6, 1),
            HorizontalAlignment = HorizontalAlignment.Left,
            Child = _updatePillText
        };
        bottomLeftStack.Children.Add(_updatePill);

        string? modTag = RomModTagExtractor.PrimaryModTag(rom.FileName, rom.Title);
        if (!string.IsNullOrEmpty(modTag))
        {
            bool isRusMod = RomModTagExtractor.IsRussianModTag(modTag);
            var modBadge = new Border
            {
                Background = new SolidColorBrush(isRusMod ? Color.FromArgb(230, 4, 120, 87) : Color.FromArgb(230, 180, 83, 9)),
                BorderBrush = new SolidColorBrush(isRusMod ? Color.Parse("#34D399") : Color.Parse("#FBBF24")),
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(5),
                Padding = new Thickness(5, 1),
                HorizontalAlignment = HorizontalAlignment.Left,
                Child = new TextBlock
                {
                    Text = modTag,
                    FontSize = 8.5,
                    FontWeight = FontWeight.Bold,
                    Foreground = Brushes.White
                }
            };
            bottomLeftStack.Children.Add(modBadge);
        }

        artLayer.Children.Add(bottomLeftStack);

        // Top-right Favorite Star
        _starIcon = new AuroraVectorIcon
        {
            Kind = AuroraIconKind.StarFavorite,
            Size = 13,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        _starButton = new Border
        {
            Width = 26,
            Height = 26,
            CornerRadius = new CornerRadius(7),
            BorderThickness = new Thickness(1),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(0, 7, 7, 0),
            Child = _starIcon
        };
        _starButton.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            StormN64UiState.Instance.ToggleFavorite(_rom);
            UpdateFavoriteVisual();
        };
        artLayer.Children.Add(_starButton);

        _box3D.Child = artLayer;
        rootGrid.Children.Add(_box3D);

        // 2. Title & Hardware Badges
        var titleStack = new StackPanel
        {
            Margin = new Thickness(12, 6, 12, 4),
            Spacing = 4,
            VerticalAlignment = VerticalAlignment.Top
        };

        _titleText = new TextBlock
        {
            Text = rom.GetDisplayTitle(),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxLines = 2,
            TextWrapping = TextWrapping.Wrap
        };
        titleStack.Children.Add(_titleText);

        _hwRow = new WrapPanel { Orientation = Orientation.Horizontal };
        titleStack.Children.Add(_hwRow);

        rootGrid.Children.Add(titleStack);
        Grid.SetRow(titleStack, 1);

        // 3. Bottom Metadata Row
        var bottomRow = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            Margin = new Thickness(12, 0, 12, 8),
            VerticalAlignment = VerticalAlignment.Bottom
        };

        var codeText = new TextBlock
        {
            Text = string.IsNullOrWhiteSpace(rom.GameCode) ? rom.Crc32Hex : rom.GameCode,
            FontSize = 10,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(platColor),
            TextTrimming = TextTrimming.CharacterEllipsis,
            VerticalAlignment = VerticalAlignment.Center
        };
        bottomRow.Children.Add(codeText);

        _sizeText = new TextBlock
        {
            Text = FormatRomSize(rom.RomSize),
            FontSize = 10,
            Foreground = StormThemeBrushes.SecondaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        bottomRow.Children.Add(_sizeText);
        Grid.SetColumn(_sizeText, 1);

        rootGrid.Children.Add(bottomRow);
        Grid.SetRow(bottomRow, 2);

        _selectionBorder = new Border
        {
            CornerRadius = CornerRadius,
            BorderThickness = new Thickness(2),
            BorderBrush = Brushes.Transparent,
            IsHitTestVisible = false
        };
        rootGrid.Children.Add(_selectionBorder);
        Grid.SetRowSpan(_selectionBorder, 3);

        Content = rootGrid;

        PointerPressed += (_, e) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormN64UiState.Instance.SelectRom(_rom);
            if (e.GetCurrentPoint(this).Properties.IsRightButtonPressed)
            {
                e.Handled = true;
                ShowRomContextMenu(this, _rom, UpdateFavoriteVisual);
            }
        };
        DoubleTapped += (_, _) => StormN64UiState.Instance.StartEmulation(_rom);

        void OnCoverArtUpdated(N64RomRecord updated)
        {
            if (string.Equals(updated.FilePath, _rom.FilePath, StringComparison.OrdinalIgnoreCase))
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(LoadCoverIfPresent);
            }
        }
        void OnSettingsSaved() => Avalonia.Threading.Dispatcher.UIThread.Post(RefreshBadgesAndCover);
        void OnUpdatesChanged() => Avalonia.Threading.Dispatcher.UIThread.Post(RefreshUpdateBadge);
        void OnLanguageChanged(string _) => Avalonia.Threading.Dispatcher.UIThread.Post(() =>
        {
            _sizeText.Text = FormatRomSize(_rom.RomSize);
            RefreshUpdateBadge();
        });

        AttachedToVisualTree += (_, _) =>
        {
            StormN64UiState.Instance.Library.CoverArtUpdated -= OnCoverArtUpdated;
            StormN64UiState.Instance.Library.CoverArtUpdated += OnCoverArtUpdated;
            StormN64UiState.Instance.SettingsSaved -= OnSettingsSaved;
            StormN64UiState.Instance.SettingsSaved += OnSettingsSaved;
            StormN64UiState.Instance.RomUpdatesChanged -= OnUpdatesChanged;
            StormN64UiState.Instance.RomUpdatesChanged += OnUpdatesChanged;
            N64Loc.LanguageChanged -= OnLanguageChanged;
            N64Loc.LanguageChanged += OnLanguageChanged;
            _sizeText.Text = FormatRomSize(_rom.RomSize);
            RefreshUpdateBadge();
        };
        DetachedFromVisualTree += (_, _) =>
        {
            StormN64UiState.Instance.Library.CoverArtUpdated -= OnCoverArtUpdated;
            StormN64UiState.Instance.SettingsSaved -= OnSettingsSaved;
            StormN64UiState.Instance.RomUpdatesChanged -= OnUpdatesChanged;
            N64Loc.LanguageChanged -= OnLanguageChanged;
        };

        StormThemeBrushes.BindTheme(this, () =>
        {
            bool dark = StormThemeBrushes.IsDark;
            _box3D.Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(dark ? (byte)95 : (byte)55, platColor.R, platColor.G, platColor.B), 0.0),
                    new GradientStop(dark ? Color.FromArgb(180, 12, 16, 28) : Color.FromArgb(225, 241, 245, 249), 1.0)
                }
            };
            _box3D.BoxShadow = new BoxShadows(new BoxShadow
            {
                OffsetX = 3,
                OffsetY = 5,
                Blur = 10,
                Color = Color.FromArgb(dark ? (byte)140 : (byte)55, 0, 0, 0)
            });
            _placeholderTitle.Foreground = StormThemeBrushes.PrimaryText;
            _titleText.Foreground = StormThemeBrushes.PrimaryText;
            _sizeText.Foreground = StormThemeBrushes.SecondaryText;
            UpdateFavoriteVisual();
            UpdateSelectionVisual();
        });

        RefreshBadgesAndCover();
        RefreshUpdateBadge();
        UpdateFavoriteVisual();
        UpdateSelectionVisual();
    }

    private void RefreshUpdateBadge()
    {
        if (_rom.IsCloudSgw)
        {
            _updatePill.IsVisible = false;
            return;
        }
        var upd = StormN64UiState.Instance.GetUpdateForRom(_rom);
        if (upd == null || upd.Kind == Core.Subsystems.SgwUpdateKind.TranslationAvailable)
        {
            _updatePill.IsVisible = false;
            return;
        }
        _updatePillText.Text = $"{Core.Localization.N64Loc.T("BadgeUpdatePrefix")} {upd.RemoteVersion}";
        ToolTip.SetTip(_updatePill, Core.Localization.N64Loc.T("CatalogUpdateTooltip"));
        _updatePill.IsVisible = true;
    }

    private void RefreshBadgesAndCover()
    {
        var s = StormN64UiState.Instance.Settings;
        _raPill.IsVisible = s.ShowRaBadge;
        _hwRow.Children.Clear();
        if (_rom.IsCloudSgw)
        {
            _hwRow.Children.Add(CreateTagBadge(N64Loc.T("BadgeCloud"), Color.Parse("#06B6D4"), isSolid: true));
        }
        if (s.ShowRegionBadge)
        {
            _hwRow.Children.Add(CreateTagBadge(_rom.RegionBadgeCode, Color.Parse("#38BDF8"), isSolid: false));
        }
        bool isRus = (_rom.IsCloudSgw && (_rom.SgwIsStormTeam || !string.IsNullOrWhiteSpace(_rom.SgwTranslator) || string.Equals(_rom.Region, "RUS", StringComparison.OrdinalIgnoreCase))) ||
                     SgwCatalogService.HasRussianTranslationMarker(_rom) ||
                     (!_rom.IsCloudSgw && StormN64UiState.Instance.CatalogService.IsInstalledAsTranslated(_rom.FilePath, _rom.Md5));
        if (isRus)
        {
            _hwRow.Children.Add(CreateTagBadge("RUS", Color.Parse("#10B981"), isSolid: true));
        }
        if (s.ShowHardwareBadges)
        {
            AddHardwareBadges(_hwRow, _rom.HardwareFlags);
        }
        _hwRow.IsVisible = _hwRow.Children.Count > 0;
        LoadCoverIfPresent();
    }

    private void LoadCoverIfPresent()
    {
        var s = StormN64UiState.Instance.Settings;
        if (!s.ShowLibretroCovers && !s.ShowRaCovers)
        {
            _coverImage.Source = null;
            _fallbackArt.IsVisible = true;
            return;
        }
        var bmp = BitmapHelper.LoadBitmapCached(_rom.CoverLocalPath);
        _coverImage.Source = bmp;
        _fallbackArt.IsVisible = bmp == null;
        if (bmp == null && _rom.IsCloudSgw && string.IsNullOrWhiteSpace(_rom.CoverLocalPath) && !string.IsNullOrWhiteSpace(_rom.SgwCoverUrl))
        {
            _ = StormN64UiState.Instance.Library.EnsureCoverArtAsync(_rom, s);
        }
    }

    public static ContextMenu BuildRomContextMenu(N64RomRecord rom, Action? onFavoriteChanged = null)
    {
        var menu = new ContextMenu();
        var launchItem = new MenuItem { Header = N64Loc.T("LaunchGame") };
        launchItem.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormN64UiState.Instance.StartEmulation(rom);
        };
        menu.Items.Add(launchItem);

        var favItem = new MenuItem { Header = N64Loc.T("NavFavorites") + (rom.IsFavorite ? " *" : string.Empty) };
        favItem.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormN64UiState.Instance.ToggleFavorite(rom);
            onFavoriteChanged?.Invoke();
        };
        menu.Items.Add(favItem);

        if (!rom.IsCloudSgw && !rom.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase))
        {
            menu.Items.Add(new Separator());
            var openFolderItem = new MenuItem { Header = N64Loc.T("CtxOpenFolder") };
            openFolderItem.Click += (_, _) =>
            {
                try
                {
                    if (File.Exists(rom.FilePath))
                    {
                        System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo("explorer.exe", $"/select,\"{rom.FilePath}\"") { UseShellExecute = true });
                    }
                    else
                    {
                        string? dir = Path.GetDirectoryName(rom.FilePath);
                        if (!string.IsNullOrWhiteSpace(dir) && Directory.Exists(dir))
                        {
                            System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(dir) { UseShellExecute = true });
                        }
                    }
                }
                catch { }
            };
            menu.Items.Add(openFolderItem);

            var delItem = new MenuItem { Header = N64Loc.T("CtxDeleteGame") };
            delItem.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                StormN64UiState.Instance.RequestDeleteRom(rom);
            };
            menu.Items.Add(delItem);
        }

        return menu;
    }

    public static void ShowRomContextMenu(Control anchor, N64RomRecord rom, Action? onFavoriteChanged = null)
    {
        var menu = BuildRomContextMenu(rom, onFavoriteChanged);
        menu.Open(anchor);
    }

    private static StackPanel BuildProceduralBoxPlaceholder(N64RomRecord rom, Color platColor, out TextBlock titleBlock)
    {
        var s = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 6,
            Margin = new Thickness(14, 18, 10, 8)
        };
        s.Children.Add(new AuroraVectorIcon
        {
            Kind = AuroraIconKind.RomCartridge,
            Size = 36,
            CustomColorOverride = new SolidColorBrush(platColor),
            HorizontalAlignment = HorizontalAlignment.Center
        });
        titleBlock = new TextBlock
        {
            Text = string.IsNullOrWhiteSpace(rom.Title) ? rom.PlatformShortName : rom.Title,
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextAlignment = TextAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxWidth = 116
        };
        s.Children.Add(titleBlock);
        return s;
    }

    public static Color GetPlatformBadgeColor(StormPlatform platform) =>
        StormN64UiState.GetPlatformBadgeColor(platform);

    public static void AddHardwareBadges(WrapPanel host, StormHwFlags flags)
    {
        if (flags.HasFlag(StormHwFlags.Battery)) host.Children.Add(CreateTagBadge("EEPROM", Color.Parse("#10B981"), false));
        if (flags.HasFlag(StormHwFlags.RumblePak)) host.Children.Add(CreateTagBadge("RUMBLE", Color.Parse("#EC4899"), false));
        if (flags.HasFlag(StormHwFlags.TransferPak)) host.Children.Add(CreateTagBadge("TPAK", Color.Parse("#3B82F6"), false));
        if (flags.HasFlag(StormHwFlags.ExpansionPak)) host.Children.Add(CreateTagBadge("8MB", Color.Parse("#8B5CF6"), false));
        if (flags.HasFlag(StormHwFlags.Disk64DD)) host.Children.Add(CreateTagBadge("64DD", Color.Parse("#D97706"), false));
        if (flags.HasFlag(StormHwFlags.Aleck64)) host.Children.Add(CreateTagBadge("ALECK64", Color.Parse("#7C3AED"), false));
        if (flags.HasFlag(StormHwFlags.PalTiming)) host.Children.Add(CreateTagBadge("50Hz", Color.Parse("#F59E0B"), false));
    }

    public static Border CreateTagBadge(string text, Color color, bool isSolid)
    {
        Color textColor = isSolid || StormThemeBrushes.IsDark
            ? color
            : Color.FromRgb((byte)(color.R * 0.65), (byte)(color.G * 0.65), (byte)(color.B * 0.65));
        return new Border
        {
            Background = new SolidColorBrush(isSolid
                ? Color.FromArgb(225, color.R, color.G, color.B)
                : Color.FromArgb(StormThemeBrushes.IsDark ? (byte)35 : (byte)28, color.R, color.G, color.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(isSolid ? (byte)255 : (byte)155, color.R, color.G, color.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(5),
            Padding = new Thickness(6, 1),
            Margin = new Thickness(0, 0, 4, 2),
            Child = new TextBlock
            {
                Text = text,
                FontSize = 9,
                FontWeight = FontWeight.Bold,
                Foreground = isSolid ? Brushes.White : new SolidColorBrush(textColor)
            }
        };
    }

    public static string FormatRomSize(uint bytes)
    {
        if (bytes >= 1024 * 1024) return N64Loc.Format("SizeMbFmt", bytes / (1024.0 * 1024.0));
        return N64Loc.Format("SizeKbFmt", Math.Max(1, bytes / 1024.0));
    }

    private void UpdateFavoriteVisual()
    {
        bool fav = _rom.IsFavorite;
        _starButton.Background = fav
            ? new SolidColorBrush(Color.Parse("#F59E0B"))
            : new SolidColorBrush(StormThemeBrushes.IsDark ? Color.FromArgb(140, 15, 23, 42) : Color.FromArgb(220, 255, 255, 255));
        _starButton.BorderBrush = fav
            ? new SolidColorBrush(Color.Parse("#F59E0B"))
            : StormThemeBrushes.SubtleBorder;
        _starIcon.CustomColorOverride = fav ? Brushes.White : StormThemeBrushes.PrimaryText;
    }

    public void UpdateSelectedState(bool selected)
    {
        _selectionBorder.BorderBrush = selected
            ? new SolidColorBrush(StormThemeBrushes.AccentPrimaryColor)
            : Brushes.Transparent;
    }

    private void UpdateSelectionVisual()
    {
        bool isSel = string.Equals(StormN64UiState.Instance.SelectedRom?.FilePath, _rom.FilePath, StringComparison.OrdinalIgnoreCase);
        UpdateSelectedState(isSel);
    }
}
