// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Themes;
using StormN64.Core.Configuration;
using StormN64.Core.Engine;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Paths;
using StormN64.UI;
using StormN64.UI.Windows;

namespace StormN64.Desktop;

internal static class Program
{
    [STAThread]
    public static int Main(string[] args)
    {
        if (args.Contains("--smoke-test", StringComparer.OrdinalIgnoreCase))
        {
            return RunSmokeTest();
        }

        using var singleInstance = new AuroraSingleInstanceService("NES");
        bool isPrimary = singleInstance.TryAcquireOrNotifyExisting(() =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (Application.Current?.ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop &&
                    desktop.MainWindow != null)
                {
                    var win = desktop.MainWindow;
                    if (!win.IsVisible) win.Show();
                    if (win.WindowState == WindowState.Minimized) win.WindowState = WindowState.Normal;
                    win.Activate();
                }
            });
        });

        if (!isPrimary)
        {
            return 0;
        }

        return BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);
    }

    public static AppBuilder BuildAvaloniaApp()
    {
        int backendPref = 1;
        try { backendPref = GbcaSettingsStore.Load().GraphicsBackend; } catch { }
        Win32RenderingMode[] modes = backendPref == 0
            ? [
                Win32RenderingMode.AngleEgl,
                Win32RenderingMode.Wgl,
                Win32RenderingMode.Software
            ]
            : [
                Win32RenderingMode.Vulkan,
                Win32RenderingMode.AngleEgl,
                Win32RenderingMode.Wgl,
                Win32RenderingMode.Software
            ];

        var builder = AppBuilder.Configure<StormN64App>()
            .UsePlatformDetect()
            .With(new Win32PlatformOptions
            {
                RenderingMode = modes,
                CompositionMode =
                [
                    Win32CompositionMode.WinUIComposition,
                    Win32CompositionMode.DirectComposition,
                    Win32CompositionMode.RedirectionSurface
                ]
            });

        return AuroraGpuBootstrap.ConfigureAuroraGpu(builder);
    }

    private static int RunSmokeTest()
    {
        Console.WriteLine($"=== STORM N64 {GbcaLoc.AppVersion} SMOKE TEST ===");

        // 1. Initialize Avalonia framework & verify StormN64MainWindow instantiation
        var lifetime = new ClassicDesktopStyleApplicationLifetime();
        BuildAvaloniaApp().SetupWithLifetime(lifetime);
        AuroraIconCatalog.VerifyZeroDuplicates();
        int iconCount = Enum.GetValues<AuroraIconKind>().Length;
        int themeCount = AuroraThemeManager.Instance.GetAvailableThemes().Count;
        Console.WriteLine($"[OK] Avalonia initialized | Icons={iconCount} | Themes={themeCount}");

        var mainWin = lifetime.MainWindow as StormN64MainWindow ?? new StormN64MainWindow();
        bool windowCreated = !string.IsNullOrWhiteSpace(mainWin.Title);
        Console.WriteLine($"[OK] MainWindow instantiated: '{mainWin.Title}'");

        // 2. Native storm_n64_core.dll P/Invoke verification + synthetic NES / Famicom / FDS frames
        bool coreAvail = NativeCoreBindings.IsAvailable;
        string coreVer = coreAvail ? NativeCoreBindings.GetVersionString() : "MISSING";
        Console.WriteLine($"[OK] Native Core: Available={coreAvail}, Version={coreVer}");
        if (!coreAvail)
        {
            Console.Error.WriteLine("[FAIL] storm_n64_core.dll failed to load.");
            return 2;
        }

        using var emu = new GbcaEmulatorSession();
        byte[] frameBuf = [];

        bool nesOk = TestSyntheticRom(emu, MakeSyntheticNesRom(), "smoke_nes.nes", StormCompilerMode.Auto, 256, 240, ref frameBuf, out int nesW, out int nesH);
        bool accOk = TestSyntheticRom(emu, MakeSyntheticNesRom(), "smoke_acc.nes", StormCompilerMode.Accuracy, 256, 240, ref frameBuf, out int accW, out int accH);

        Console.WriteLine($"[OK] Synthetic Frame Tests: NES({nesW}x{nesH})={nesOk}, Accuracy({accW}x{accH})={accOk}");

        // 3. Write JSON smoke report
        StormN64Paths.EnsureDirectories();
        string reportPath = Path.Combine(StormN64Paths.LogsDirectory, "smoke_test_report.json");
        string jsonReport = $$"""
        {
          "app": "STORM N64",
          "version": "{{GbcaLoc.AppVersion}}",
          "avaloniaInitialized": true,
          "mainWindowTitle": "{{mainWin.Title}}",
          "nativeCoreAvailable": {{coreAvail.ToString().ToLowerInvariant()}},
          "nativeCoreVersion": "{{coreVer}}",
          "nesTest": { "passed": {{nesOk.ToString().ToLowerInvariant()}}, "width": {{nesW}}, "height": {{nesH}} },
          "accuracyTest": { "passed": {{accOk.ToString().ToLowerInvariant()}}, "width": {{accW}}, "height": {{accH}} },
          "timestampUtc": "{{DateTime.UtcNow:O}}"
        }
        """;
        File.WriteAllText(reportPath, jsonReport, Encoding.UTF8);
        Console.WriteLine($"[OK] Smoke Report written: {reportPath}");

        bool allPassed = windowCreated && coreAvail && nesOk && accOk;
        mainWin.Close();
        Console.WriteLine(allPassed ? "=== ALL SMOKE TESTS PASSED (EXIT 0) ===" : "=== SMOKE TEST FAILED ===");
        return allPassed ? 0 : 1;
    }

    private static bool TestSyntheticRom(
        GbcaEmulatorSession emu,
        byte[] rom,
        string virtualName,
        StormCompilerMode mode,
        int expectedW,
        int expectedH,
        ref byte[] frameBuf,
        out int actualW,
        out int actualH)
    {
        actualW = 0;
        actualH = 0;
        if (!emu.LoadRomBufferForTest(rom, virtualName, mode)) return false;
        for (int f = 0; f < 8; f++)
        {
            if (!emu.RunSingleFrameForTest(out actualW, out actualH)) return false;
        }
        int copied = emu.CopyCurrentFrameBgra(ref frameBuf, out actualW, out actualH);
        return copied > 0 && actualW == expectedW && actualH == expectedH;
    }

    private static byte[] MakeSyntheticNesRom()
    {
        byte[] rom = new byte[16 + 16384 + 8192];
        rom[0] = (byte)'N'; rom[1] = (byte)'E'; rom[2] = (byte)'S'; rom[3] = 0x1A;
        rom[4] = 1; // 1x 16KB PRG
        rom[5] = 1; // 1x 8KB CHR
        rom[6] = 0x01; // vertical mirroring
        int prgBase = 16;
        rom[prgBase + 0] = 0x4C; // JMP $8000
        rom[prgBase + 1] = 0x00;
        rom[prgBase + 2] = 0x80;
        rom[prgBase + 0x3FFC] = 0x00;
        rom[prgBase + 0x3FFD] = 0x80;
        return rom;
    }
}
