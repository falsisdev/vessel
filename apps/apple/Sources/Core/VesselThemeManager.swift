import SwiftUI

/// Color hex parser for Vessel's shared `ThemeSpec` palettes.
extension Color {
    init(vesselHex hex: String) {
        let cleaned = hex.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "#", with: "")
        var int: UInt64 = 0
        Scanner(string: cleaned).scanHexInt64(&int)
        let r, g, b, a: UInt64
        switch cleaned.count {
        case 6:
            (r, g, b, a) = ((int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF, 255)
        case 8:
            (r, g, b, a) = ((int >> 24) & 0xFF, (int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF)
        default:
            (r, g, b, a) = (203, 166, 247, 255)
        }
        self.init(
            .sRGB,
            red: Double(r) / 255.0,
            green: Double(g) / 255.0,
            blue: Double(b) / 255.0,
            opacity: Double(a) / 255.0
        )
    }
}

struct VesselPalette {
    let spec: ThemeSpec

    var bgBase: Color { Color(vesselHex: spec.colors.bgBase) }
    var bgSurface: Color { Color(vesselHex: spec.colors.bgSurface) }
    var bgElevated: Color { Color(vesselHex: spec.colors.bgElevated) }
    var textPrimary: Color { Color(vesselHex: spec.colors.textPrimary) }
    var textMuted: Color { Color(vesselHex: spec.colors.textMuted) }
    var accent: Color { Color(vesselHex: spec.colors.accent) }
    var accentSecondary: Color { Color(vesselHex: spec.colors.accentSecondary) }
    var border: Color { Color(vesselHex: spec.colors.border) }
    var success: Color { Color(vesselHex: spec.colors.success) }
    var warning: Color { Color(vesselHex: spec.colors.warning) }
    var danger: Color { Color(vesselHex: spec.colors.danger) }
    var colorScheme: ColorScheme { spec.isDark ? .dark : .light }
}

/// Manages the 11 unified built-in Vessel themes (matching `crates/vessel-domain/src/ui.rs`)
/// plus user-imported `.theme.vessel` themes.
@MainActor
final class VesselThemeManager: ObservableObject {
    @Published var availableThemes: [ThemeSpec] = VesselThemeManager.builtinThemes
    @Published var activeTheme: ThemeSpec = VesselThemeManager.builtinThemes[0]

    var palette: VesselPalette { VesselPalette(spec: activeTheme) }

    func selectTheme(id: String) {
        if let match = availableThemes.first(where: { $0.id == id }) {
            activeTheme = match
        }
    }

    func mergeRemoteThemes(_ themes: [ThemeSpec]) {
        guard !themes.isEmpty else { return }
        var seen = Set<String>()
        var merged: [ThemeSpec] = []
        for t in themes + Self.builtinThemes {
            if seen.insert(t.id).inserted {
                merged.append(t)
            }
        }
        availableThemes = merged
        if let current = merged.first(where: { $0.id == activeTheme.id }) {
            activeTheme = current
        }
    }

    nonisolated static let builtinThemes: [ThemeSpec] = [
        ThemeSpec(
            id: "catppuccin-mocha",
            name: "Catppuccin Mocha",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#1e1e2e", bgSurface: "#181825", bgElevated: "#313244",
                textPrimary: "#cdd6f4", textMuted: "#a6adc8",
                accent: "#cba6f7", accentSecondary: "#89b4fa", border: "#45475a",
                success: "#a6e3a1", warning: "#f9e2af", danger: "#f38ba8"
            )
        ),
        ThemeSpec(
            id: "catppuccin-latte",
            name: "Catppuccin Latte",
            isDark: false,
            colors: ThemeColors(
                bgBase: "#eff1f5", bgSurface: "#e6e9ef", bgElevated: "#ccd0da",
                textPrimary: "#4c4f69", textMuted: "#6c6f85",
                accent: "#8839ef", accentSecondary: "#1e66f5", border: "#bcc0cc",
                success: "#40a02b", warning: "#df8e1d", danger: "#d20f39"
            )
        ),
        ThemeSpec(
            id: "oled-black",
            name: "OLED Pitch Black",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#000000", bgSurface: "#0a0a0f", bgElevated: "#181822",
                textPrimary: "#e6e8f0", textMuted: "#9499ad",
                accent: "#cba6f7", accentSecondary: "#74c7ec", border: "#252636",
                success: "#a6e3a1", warning: "#f9e2af", danger: "#f38ba8"
            )
        ),
        ThemeSpec(
            id: "nord",
            name: "Nord",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#2e3440", bgSurface: "#272c36", bgElevated: "#3b4252",
                textPrimary: "#eceff4", textMuted: "#aeb7c8",
                accent: "#88c0d0", accentSecondary: "#81a1c1", border: "#4c566a",
                success: "#a3be8c", warning: "#ebcb8b", danger: "#bf616a"
            )
        ),
        ThemeSpec(
            id: "tokyo-night",
            name: "Tokyo Night",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#1a1b26", bgSurface: "#16161e", bgElevated: "#24283b",
                textPrimary: "#c0caf5", textMuted: "#787c99",
                accent: "#bb9af7", accentSecondary: "#7aa2f7", border: "#3b4261",
                success: "#9ece6a", warning: "#e0af68", danger: "#f7768e"
            )
        ),
        ThemeSpec(
            id: "obsidian-gold",
            name: "Obsidian Gold",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#0e0c09", bgSurface: "#16130e", bgElevated: "#241f16",
                textPrimary: "#f4ead5", textMuted: "#b4a58a",
                accent: "#eab308", accentSecondary: "#f59e0b", border: "#383022",
                success: "#86efac", warning: "#fde047", danger: "#fb7185"
            )
        ),
        ThemeSpec(
            id: "emerald-noir",
            name: "Emerald Noir",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#08100d", bgSurface: "#0e1915", bgElevated: "#172822",
                textPrimary: "#e3f5ec", textMuted: "#8db4a2",
                accent: "#10b981", accentSecondary: "#34d399", border: "#233d33",
                success: "#6ee7b7", warning: "#fcd34d", danger: "#fb7185"
            )
        ),
        ThemeSpec(
            id: "crimson-velvet",
            name: "Crimson Velvet",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#12090c", bgSurface: "#1c0f14", bgElevated: "#2c171f",
                textPrimary: "#f9e4ea", textMuted: "#be95a2",
                accent: "#f43f5e", accentSecondary: "#fb7185", border: "#44222e",
                success: "#86efac", warning: "#fcd34d", danger: "#fda4af"
            )
        ),
        ThemeSpec(
            id: "sapphire-midnight",
            name: "Sapphire Midnight",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#080d17", bgSurface: "#0f1726", bgElevated: "#1a263d",
                textPrimary: "#e4ecfb", textMuted: "#8ea3c7",
                accent: "#3b82f6", accentSecondary: "#60a5fa", border: "#283959",
                success: "#86efac", warning: "#fcd34d", danger: "#fb7185"
            )
        ),
        ThemeSpec(
            id: "amethyst-dusk",
            name: "Amethyst Dusk",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#0e0a16", bgSurface: "#171024", bgElevated: "#251b38",
                textPrimary: "#efe6fc", textMuted: "#a897c4",
                accent: "#a855f7", accentSecondary: "#c084fc", border: "#392a54",
                success: "#86efac", warning: "#fcd34d", danger: "#fb7185"
            )
        ),
        ThemeSpec(
            id: "rose-gold",
            name: "Rose Gold",
            isDark: true,
            colors: ThemeColors(
                bgBase: "#130c0e", bgSurface: "#1d1316", bgElevated: "#2d1e23",
                textPrimary: "#faecee", textMuted: "#c4a0a6",
                accent: "#e89ca8", accentSecondary: "#f3b8a2", border: "#462f36",
                success: "#86efac", warning: "#fde68a", danger: "#fb7185"
            )
        ),
    ]
}
