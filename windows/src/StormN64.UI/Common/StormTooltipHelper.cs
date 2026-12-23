// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Controls;
using Avalonia.Input;

namespace StormN64.UI.Common;

/// <summary>
/// Standardized tooltip attachment helper (350 ms delay, top placement, optional keyboard/gamepad focus reveal).
/// </summary>
public static class StormTooltipHelper
{
    public static T Apply<T>(T control, string? tipText, bool revealOnFocus = false) where T : Control
    {
        if (string.IsNullOrWhiteSpace(tipText))
        {
            ToolTip.SetTip(control, null);
            return control;
        }

        ToolTip.SetTip(control, tipText);
        ToolTip.SetShowDelay(control, 350);
        ToolTip.SetPlacement(control, PlacementMode.Top);

        if (revealOnFocus)
        {
            control.GotFocus += (_, e) =>
            {
                if (e.NavigationMethod != NavigationMethod.Pointer &&
                    !string.IsNullOrWhiteSpace(ToolTip.GetTip(control) as string))
                {
                    ToolTip.SetIsOpen(control, true);
                }
            };
            control.LostFocus += (_, _) => ToolTip.SetIsOpen(control, false);
        }

        return control;
    }
}
