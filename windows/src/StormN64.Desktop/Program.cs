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

        using var singleInstance = new AuroraSingleInstanceService("N64");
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

        // 2. Native storm_n64_core.dll P/Invoke verification + synthetic N64 frames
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

        bool n64Ok = TestSyntheticRom(emu, MakeSyntheticZ64Rom(), "smoke_n64.z64", StormCompilerMode.Auto, ref frameBuf, out int n64W, out int n64H);
        bool accOk = TestSyntheticRom(emu, MakeSyntheticZ64Rom(), "smoke_acc.z64", StormCompilerMode.Accuracy, ref frameBuf, out int accW, out int accH);

        Console.WriteLine($"[OK] Synthetic Frame Tests: N64({n64W}x{n64H})={n64Ok}, Accuracy({accW}x{accH})={accOk}");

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
          "n64Test": { "passed": {{n64Ok.ToString().ToLowerInvariant()}}, "width": {{n64W}}, "height": {{n64H}} },
          "accuracyTest": { "passed": {{accOk.ToString().ToLowerInvariant()}}, "width": {{accW}}, "height": {{accH}} },
          "timestampUtc": "{{DateTime.UtcNow:O}}"
        }
        """;
        File.WriteAllText(reportPath, jsonReport, Encoding.UTF8);
        Console.WriteLine($"[OK] Smoke Report written: {reportPath}");

        bool allPassed = windowCreated && coreAvail && n64Ok && accOk;
        mainWin.Close();
        Console.WriteLine(allPassed ? "=== ALL SMOKE TESTS PASSED (EXIT 0) ===" : "=== SMOKE TEST FAILED ===");
        return allPassed ? 0 : 1;
    }

    private static bool TestSyntheticRom(
        GbcaEmulatorSession emu,
        byte[] rom,
        string virtualName,
        StormCompilerMode mode,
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
        return copied > 0 && actualW >= 320 && actualH >= 240;
    }

    private static byte[] MakeSyntheticZ64Rom()
    {
        byte[] rom = new byte[128 * 1024];
        void PutBe32(int off, uint val)
        {
            rom[off + 0] = (byte)((val >> 24) & 0xFF);
            rom[off + 1] = (byte)((val >> 16) & 0xFF);
            rom[off + 2] = (byte)((val >> 8) & 0xFF);
            rom[off + 3] = (byte)(val & 0xFF);
        }
        PutBe32(0x00, 0x80371240u);
        PutBe32(0x04, 0x0000000Fu);
        PutBe32(0x08, 0x80000400u);
        PutBe32(0x0C, 0x00001444u);
        byte[] title = Encoding.ASCII.GetBytes("STORM N64 SMOKE     ");
        Array.Copy(title, 0, rom, 0x20, 20);
        rom[0x3B] = (byte)'N'; rom[0x3C] = (byte)'S'; rom[0x3D] = (byte)'T'; rom[0x3E] = (byte)'E';
        uint[] insns =
        [
            0x3C08A440u,
            0x34090032u, 0xAD090000u,
            0x34090140u, 0xAD090008u,
            0x3409020Du, 0xAD090018u,
            0x34090C15u, 0xAD09001Cu,
            0x34090200u, 0xAD090028u,
            0x3C098010u, 0xAD090004u,
            0x34090064u, 0xAD09000Cu,
            0x8D0C0010u,
            0x1000FFFEu, 0x00000000u,
        ];
        foreach (int b in new[] { 0x40, 0x1000 })
        {
            for (int i = 0; i < insns.Length; i++) PutBe32(b + i * 4, insns[i]);
        }
        return rom;
    }
}
