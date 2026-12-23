import SwiftUI
import UIKit
import CoreText

// MARK: - App Identity Constants

enum LWBrand {
    static let appNameAr = "نبض الليزر"
    static let developerAr = "بشار فواز الهذلي"
    static let versionName = "4.0.1"
    static let buildCode = 9
}

// MARK: - Dual Theme Palette (Exact Match to Android Color.kt)

struct LWPalette {
    let isDark: Bool
    let studioBg: Color
    let studioSurface: Color
    let studioPanel: Color
    let studioWeaponPad: Color
    let studioBorder: Color
    let studioInk: Color
    let studioSlate: Color
    let studioMuted: Color
    let broadcastRed: Color
    let alphaBlue: Color
    let tungstenGold: Color
    let tacticalGreen: Color
    let epicViolet: Color
    let tacticalTeal: Color

    static let light = LWPalette(
        isDark: false,
        studioBg: Color(hex: 0xEFECE6),
        studioSurface: Color(hex: 0xFAF8F4),
        studioPanel: Color(hex: 0xE3DFD6),
        studioWeaponPad: Color(hex: 0xE8E4DC),
        studioBorder: Color(hex: 0xC8C2B6),
        studioInk: Color(hex: 0x14171D),
        studioSlate: Color(hex: 0x242934),
        studioMuted: Color(hex: 0x5A606D),
        broadcastRed: Color(hex: 0xD31F3C),
        alphaBlue: Color(hex: 0x0088FF),
        tungstenGold: Color(hex: 0xD99300),
        tacticalGreen: Color(hex: 0x16A35B),
        epicViolet: Color(hex: 0x6D28D9),
        tacticalTeal: Color(hex: 0x0E9AA7)
    )

    static let dark = LWPalette(
        isDark: true,
        studioBg: Color(hex: 0x0D1117),
        studioSurface: Color(hex: 0x151B24),
        studioPanel: Color(hex: 0x1E2633),
        studioWeaponPad: Color(hex: 0xD7D2C8),
        studioBorder: Color(hex: 0x333E52),
        studioInk: Color(hex: 0xECE8E1),
        studioSlate: Color(hex: 0x242E3E),
        studioMuted: Color(hex: 0x9BA5B6),
        broadcastRed: Color(hex: 0xFF3B52),
        alphaBlue: Color(hex: 0x29A0FF),
        tungstenGold: Color(hex: 0xF5B700),
        tacticalGreen: Color(hex: 0x22C574),
        epicViolet: Color(hex: 0xA78BFA),
        tacticalTeal: Color(hex: 0x1FD6C1)
    )

    static let tungstenGoldBright = Color(hex: 0xF5B700)
    static let hudInk = Color(hex: 0x101318)
    static let hudGlass = Color(hex: 0x171C24)
    static let broadcastWhite = Color(hex: 0xF5F3EE)
    static let laserPurple = Color(hex: 0x7B3FE4)

    static func forMode(_ isDark: Bool) -> LWPalette {
        isDark ? .dark : .light
    }
}

private struct LWPaletteKey: EnvironmentKey {
    static let defaultValue: LWPalette = .dark
}

extension EnvironmentValues {
    var lwPalette: LWPalette {
        get { self[LWPaletteKey.self] }
        set { self[LWPaletteKey.self] = newValue }
    }
}

// MARK: - Color Hex Helpers

extension Color {
    init(hex: UInt64, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }

    init(argbHex: Int64) {
        let u = UInt64(bitPattern: argbHex)
        let a = Double((u >> 24) & 0xFF) / 255.0
        let r = Double((u >> 16) & 0xFF) / 255.0
        let g = Double((u >> 8) & 0xFF) / 255.0
        let b = Double(u & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: a > 0 ? a : 1.0)
    }
}

extension UIColor {
    convenience init(hex: UInt64, alpha: CGFloat = 1.0) {
        let r = CGFloat((hex >> 16) & 0xFF) / 255.0
        let g = CGFloat((hex >> 8) & 0xFF) / 255.0
        let b = CGFloat(hex & 0xFF) / 255.0
        self.init(red: r, green: g, blue: b, alpha: alpha)
    }

    convenience init(argbHex: Int64) {
        let u = UInt64(bitPattern: argbHex)
        let a = CGFloat((u >> 24) & 0xFF) / 255.0
        let r = CGFloat((u >> 16) & 0xFF) / 255.0
        let g = CGFloat((u >> 8) & 0xFF) / 255.0
        let b = CGFloat(u & 0xFF) / 255.0
        self.init(red: r, green: g, blue: b, alpha: a > 0 ? a : 1.0)
    }
}

// MARK: - Bundled Fonts (Full Arabic+Latin Alexandria & Cairo, Barlow Condensed, Chakra Petch, JetBrains Mono)

enum LWFont {
    private static let wghtAxis = NSNumber(value: 0x77676874) // 'wght'

    private static func numericWeight(_ weight: Font.Weight) -> CGFloat {
        switch weight {
        case .ultraLight: return 200
        case .thin: return 300
        case .light: return 300
        case .regular: return 400
        case .medium: return 500
        case .semibold: return 600
        case .bold: return 700
        case .heavy: return 800
        case .black: return 900
        default: return 400
        }
    }

    private static func safe(_ name: String, size: CGFloat, weight: Font.Weight, variableWeight: Bool = false) -> Font {
        if variableWeight, let base = UIFont(name: name, size: size) {
            let varKey = UIFontDescriptor.AttributeName(rawValue: kCTFontVariationAttribute as String)
            let desc = base.fontDescriptor.addingAttributes([
                varKey: [wghtAxis: numericWeight(weight)]
            ])
            return Font(UIFont(descriptor: desc, size: size))
        }
        if let uiFont = UIFont(name: name, size: size) {
            return Font(uiFont)
        }
        return .system(size: size, weight: weight)
    }

    static func containsArabic(_ text: String) -> Bool {
        for scalar in text.unicodeScalars {
            let v = scalar.value
            if (0x0600...0x06FF).contains(v) ||
               (0x0750...0x077F).contains(v) ||
               (0x08A0...0x08FF).contains(v) ||
               (0xFB50...0xFDFF).contains(v) ||
               (0xFE70...0xFEFF).contains(v) {
                return true
            }
        }
        return false
    }

    static func alexandria(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        safe("Alexandria-Regular", size: size, weight: weight, variableWeight: true)
    }

    static func cairo(_ size: CGFloat, weight: Font.Weight = .regular) -> Font {
        safe("Cairo-Regular", size: size, weight: weight, variableWeight: true)
    }

    static func chakra(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        safe("ChakraPetch-Regular", size: size, weight: weight)
    }

    static func barlow(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        safe("BarlowCondensed-Regular", size: size, weight: weight)
    }

    static func mono(_ size: CGFloat, weight: Font.Weight = .medium) -> Font {
        safe("JetBrainsMono-Regular", size: size, weight: weight)
    }

    static func badgeValue(_ text: String, size: CGFloat, weight: Font.Weight = .black) -> Font {
        if containsArabic(text) {
            return alexandria(max(10, size - 2), weight: weight)
        }
        return barlow(size, weight: weight)
    }
}

// MARK: - Tactical Shapes (Matching Android TacticalShapes.kt)

struct ChamferedRectShape: Shape {
    var cut: CGFloat = 12
    var topLeading: Bool = false
    var topTrailing: Bool = true
    var bottomLeading: Bool = true
    var bottomTrailing: Bool = false

    init(
        cut: CGFloat = 12,
        topLeading: Bool = false,
        topTrailing: Bool = true,
        bottomLeading: Bool = true,
        bottomTrailing: Bool = false
    ) {
        self.cut = cut
        self.topLeading = topLeading
        self.topTrailing = topTrailing
        self.bottomLeading = bottomLeading
        self.bottomTrailing = bottomTrailing
    }

    func path(in rect: CGRect) -> Path {
        let maxCut = min(rect.width, rect.height) * 0.42
        let tl = topLeading ? min(cut, maxCut) : 0
        let tr = topTrailing ? min(cut, maxCut) : 0
        let br = bottomTrailing ? min(cut, maxCut) : 0
        let bl = bottomLeading ? min(cut, maxCut) : 0

        var p = Path()
        p.move(to: CGPoint(x: tl, y: 0))
        p.addLine(to: CGPoint(x: rect.width - tr, y: 0))
        p.addLine(to: CGPoint(x: rect.width, y: tr))
        p.addLine(to: CGPoint(x: rect.width, y: rect.height - br))
        p.addLine(to: CGPoint(x: rect.width - br, y: rect.height))
        p.addLine(to: CGPoint(x: bl, y: rect.height))
        p.addLine(to: CGPoint(x: 0, y: rect.height - bl))
        p.addLine(to: CGPoint(x: 0, y: tl))
        p.closeSubpath()
        return p
    }
}

struct SlantedPlateShape: Shape {
    var skew: CGFloat = 8

    func path(in rect: CGRect) -> Path {
        let s = min(skew, rect.width * 0.25)
        var p = Path()
        p.move(to: CGPoint(x: s, y: 0))
        p.addLine(to: CGPoint(x: rect.width, y: 0))
        p.addLine(to: CGPoint(x: rect.width - s, y: rect.height))
        p.addLine(to: CGPoint(x: 0, y: rect.height))
        p.closeSubpath()
        return p
    }
}

// MARK: - Tactical Overlays (Corner Ticks & Diagonal Hatch)

struct TacticalCornerTicksOverlay: View {
    let color: Color
    var tickLength: CGFloat = 12
    var strokeWidth: CGFloat = 2.5
    var alpha: Double = 0.9

    var body: some View {
        GeometryReader { geo in
            let w = geo.size.width
            let h = geo.size.height
            let len = tickLength
            Path { p in
                // Top-left
                p.move(to: CGPoint(x: 0, y: len)); p.addLine(to: .zero); p.addLine(to: CGPoint(x: len, y: 0))
                // Top-right
                p.move(to: CGPoint(x: w - len, y: 0)); p.addLine(to: CGPoint(x: w, y: 0)); p.addLine(to: CGPoint(x: w, y: len))
                // Bottom-left
                p.move(to: CGPoint(x: 0, y: h - len)); p.addLine(to: CGPoint(x: 0, y: h)); p.addLine(to: CGPoint(x: len, y: h))
                // Bottom-right
                p.move(to: CGPoint(x: w - len, y: h)); p.addLine(to: CGPoint(x: w, y: h)); p.addLine(to: CGPoint(x: w, y: h - len))
            }
            .stroke(color.opacity(alpha), style: StrokeStyle(lineWidth: strokeWidth, lineCap: .square))
        }
        .allowsHitTesting(false)
    }
}

struct TacticalDiagonalHatchOverlay: View {
    let color: Color
    var alpha: Double = 0.03
    var step: CGFloat = 16

    var body: some View {
        Canvas { ctx, sz in
            var x = -sz.height
            while x < sz.width + sz.height {
                var p = Path()
                p.move(to: CGPoint(x: x, y: sz.height))
                p.addLine(to: CGPoint(x: x + sz.height, y: 0))
                ctx.stroke(p, with: .color(color.opacity(alpha)), lineWidth: 1)
                x += step
            }
        }
        .allowsHitTesting(false)
    }
}

// MARK: - Studio Backdrop with Dark/Light Image Swap (Matching Android TacticalChrome.kt)

struct LWStudioBackdrop: View {
    let imageName: String
    let opacity: Double
    @Environment(\.lwPalette) private var pal

    init(imageName: String = "img_armory_studio_bg", opacity: Double = 0.72) {
        self.imageName = imageName
        self.opacity = opacity
    }

    private var resolvedImageName: String {
        if pal.isDark && (
            imageName == "img_armory_studio_bg" ||
            imageName == "img_studio_lobby_bg" ||
            imageName == "img_gunsmith_bg" ||
            imageName == "img_season_pass_bg"
        ) {
            return "img_arena_bg"
        }
        return imageName
    }

    var body: some View {
        ZStack {
            pal.studioBg.ignoresSafeArea()
            Image(resolvedImageName)
                .resizable()
                .scaledToFill()
                .ignoresSafeArea()
                .opacity(pal.isDark ? 0.36 : 0.62)
            LinearGradient(
                colors: [
                    pal.studioBg.opacity(pal.isDark ? 0.86 : opacity * 0.78),
                    pal.studioBg.opacity(pal.isDark ? 0.72 : opacity * 0.58),
                    pal.studioBg.opacity(pal.isDark ? 0.92 : opacity * 0.88)
                ],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()
            // Top broadcast accent line matching Android
            VStack(spacing: 0) {
                HStack(spacing: 0) {
                    Rectangle().fill(pal.broadcastRed).frame(width: 140, height: 3)
                    Rectangle().fill(pal.isDark ? pal.studioBorder : pal.studioInk).frame(height: 2)
                }
                Spacer()
            }
            .ignoresSafeArea(edges: .horizontal)
        }
    }
}

// MARK: - Brand & Badge Components

struct BroadcastTagPill: View {
    let text: String
    var backgroundColor: Color = LWPalette.hudInk
    var contentColor: Color = LWPalette.broadcastWhite

    var body: some View {
        Text(text)
            .font(LWFont.alexandria(10, weight: .black))
            .foregroundColor(contentColor)
            .lineLimit(1)
            .minimumScaleFactor(0.8)
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .background(SlantedPlateShape(skew: 6).fill(backgroundColor))
    }
}

struct DeveloperCreditBadge: View {
    var compact: Bool = false
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let shape = ChamferedRectShape(cut: 6)
        HStack(spacing: 6) {
            Image(systemName: "checkmark.seal.fill")
                .font(.system(size: 12))
                .foregroundColor(compact ? pal.broadcastRed : LWPalette.tungstenGoldBright)
            Text("تطوير: \(LWBrand.developerAr)")
                .font(LWFont.cairo(compact ? 10 : 11, weight: .black))
                .foregroundColor(compact ? pal.studioInk : LWPalette.broadcastWhite)
                .lineLimit(1)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(shape.fill(compact ? pal.studioPanel : LWPalette.hudInk))
        .overlay(shape.stroke((compact ? pal.broadcastRed : LWPalette.tungstenGoldBright).opacity(0.6), lineWidth: 1))
    }
}

struct GoogleLogoView: View {
    var size: CGFloat = 20

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let stroke = w * 0.19
            let radius = (min(w, h) - stroke) / 2.0
            let center = CGPoint(x: w / 2.0, y: h / 2.0)

            func arc(from: Double, to: Double, color: Color) {
                var p = Path()
                p.addArc(center: center, radius: radius, startAngle: .degrees(from), endAngle: .degrees(to), clockwise: false)
                ctx.stroke(p, with: .color(color), style: StrokeStyle(lineWidth: stroke, lineCap: .butt))
            }

            arc(from: -135, to: -40, color: Color(hex: 0xEA4335))
            arc(from: 140, to: 225, color: Color(hex: 0xFBBC05))
            arc(from: 42, to: 142, color: Color(hex: 0x34A853))
            arc(from: -12, to: 45, color: Color(hex: 0x4285F4))

            let barRect = CGRect(x: center.x - stroke * 0.05, y: center.y - stroke * 0.5, width: radius + stroke * 0.48, height: stroke)
            ctx.fill(Path(barRect), with: .color(Color(hex: 0x4285F4)))
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

struct TacticalSectionHeader: View {
    let title: String
    var subtitle: String? = nil
    var accent: Color = Color(hex: 0xD31F3C)
    @Environment(\.lwPalette) private var pal

    var body: some View {
        HStack(spacing: 10) {
            SlantedPlateShape(skew: 2)
                .fill(accent)
                .frame(width: 6, height: subtitle == nil ? 22 : 34)
            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .font(LWFont.alexandria(14, weight: .black))
                    .foregroundColor(pal.studioInk)
                    .lineLimit(1)
                if let subtitle = subtitle {
                    Text(subtitle)
                        .font(LWFont.cairo(11))
                        .foregroundColor(pal.studioMuted)
                        .lineLimit(1)
                }
            }
        }
    }
}

struct TacticalStatBadge: View {
    let label: String
    let value: String
    let accent: Color
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let shape = ChamferedRectShape(cut: 7)
        let isArabic = LWFont.containsArabic(value)
        HStack(spacing: 8) {
            Rectangle().fill(accent).frame(width: 3.5, height: 26)
            VStack(alignment: .leading, spacing: 1) {
                Text(label)
                    .font(LWFont.cairo(9, weight: .bold))
                    .foregroundColor(pal.studioMuted)
                    .lineLimit(1)
                    .minimumScaleFactor(0.78)
                Text(value)
                    .font(LWFont.badgeValue(value, size: isArabic ? (value.count > 12 ? 12 : 14) : (value.count > 14 ? 11 : 16), weight: .black))
                    .foregroundColor(pal.studioInk)
                    .lineLimit(1)
                    .minimumScaleFactor(0.72)
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 7)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(shape.fill(pal.studioSurface))
        .overlay(shape.stroke(pal.studioInk.opacity(0.85), lineWidth: 1.2))
    }
}

// MARK: - Shared Broadcast UI Controls (Matching Android NeonGlassCard, NeonActionButton, SubScreenTopBar, TacticalMenuFrame)

struct LWCard<Content: View>: View {
    var accent: Color? = nil
    var background: Color? = nil
    var padding: CGFloat = 12
    @Environment(\.lwPalette) private var pal
    @ViewBuilder var content: () -> Content

    var body: some View {
        let shape = ChamferedRectShape(cut: 14)
        let borderCol = accent ?? pal.studioBorder
        let topStripCol = (accent == nil || accent == pal.studioInk || accent == pal.studioBorder) ? pal.broadcastRed : borderCol
        ZStack(alignment: .topLeading) {
            content()
                .padding(padding)
            Rectangle()
                .fill(topStripCol)
                .frame(width: 68, height: 3)
        }
        .background(
            ZStack {
                shape.fill(background ?? pal.studioSurface.opacity(pal.isDark ? 0.96 : 0.97))
                TacticalDiagonalHatchOverlay(color: pal.isDark ? LWPalette.broadcastWhite : pal.studioInk, alpha: 0.025)
                    .clipShape(shape)
            }
        )
        .overlay(
            shape.stroke(borderCol.opacity(0.88), lineWidth: 1.5)
        )
        .shadow(color: LWPalette.hudInk.opacity(pal.isDark ? 0.42 : 0.16), radius: 0, x: 4, y: 4)
    }
}

struct LWPrimaryButton: View {
    let title: String
    var subtitle: String? = nil
    var icon: String? = nil
    var color: Color? = nil
    var foreground: Color? = nil
    var compact: Bool = false
    var enabled: Bool = true
    let action: () -> Void
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let bg = color ?? pal.broadcastRed
        let isBright = (color == pal.tungstenGold || color == LWPalette.tungstenGoldBright || color == LWPalette.broadcastWhite)
        let fg = foreground ?? (!enabled ? pal.studioMuted : (isBright ? LWPalette.hudInk : LWPalette.broadcastWhite))
        let shape = ChamferedRectShape(cut: 10)
        Button {
            SoundEngine.shared.playUiClick()
            action()
        } label: {
            HStack(spacing: 8) {
                if enabled {
                    Rectangle().fill(fg.opacity(0.55)).frame(width: 4, height: 20)
                }
                if let icon = icon {
                    Image(systemName: icon)
                        .font(.system(size: compact ? 15 : 18, weight: .bold))
                        .foregroundColor(fg)
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .font(LWFont.alexandria(compact ? 13 : 15, weight: .black))
                        .foregroundColor(fg)
                        .lineLimit(1)
                    if let subtitle = subtitle {
                        Text(subtitle)
                            .font(LWFont.cairo(10, weight: .semibold))
                            .foregroundColor(fg.opacity(0.85))
                            .lineLimit(1)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, compact ? 12 : 16)
            .frame(minHeight: 50)
            .background(shape.fill(enabled ? bg : pal.studioPanel))
            .overlay(
                shape.stroke(
                    enabled ? (pal.isDark ? LWPalette.broadcastWhite.opacity(0.28) : pal.studioInk) : pal.studioBorder,
                    lineWidth: 1.5
                )
            )
            .shadow(color: enabled ? LWPalette.hudInk.opacity(pal.isDark ? 0.45 : 0.24) : .clear, radius: 0, x: 3, y: 3)
        }
        .disabled(!enabled)
        .buttonStyle(.plain)
    }
}

struct LWSecondaryButton: View {
    let title: String
    var icon: String? = nil
    var accent: Color? = nil
    let action: () -> Void
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let stroke = accent ?? pal.studioBorder
        let shape = ChamferedRectShape(cut: 8)
        Button {
            SoundEngine.shared.playUiClick()
            action()
        } label: {
            HStack(spacing: 7) {
                if let icon = icon {
                    Image(systemName: icon)
                        .font(.system(size: 14, weight: .bold))
                        .foregroundColor(accent ?? pal.studioInk)
                }
                Text(title)
                    .font(LWFont.alexandria(12, weight: .bold))
                    .foregroundColor(pal.studioInk)
                    .lineLimit(1)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 9)
            .frame(minHeight: 48)
            .background(shape.fill(pal.studioSurface.opacity(0.92)))
            .overlay(shape.stroke(stroke, lineWidth: 1.3))
        }
        .buttonStyle(.plain)
    }
}

struct LWTopHeader: View {
    let title: String
    var subtitle: String? = nil
    var onBack: () -> Void
    var trailingText: String? = nil
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let backShape = ChamferedRectShape(cut: 8)
        VStack(spacing: 0) {
            HStack(spacing: 10) {
                Button(action: onBack) {
                    Image(systemName: "arrow.backward")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundColor(LWPalette.broadcastWhite)
                        .frame(width: 48, height: 48)
                        .background(backShape.fill(LWPalette.hudInk))
                        .overlay(backShape.stroke(pal.isDark ? pal.studioBorder : .clear, lineWidth: 1))
                }
                .accessibilityLabel("رجوع")

                SlantedPlateShape(skew: 2)
                    .fill(pal.broadcastRed)
                    .frame(width: 5, height: 24)

                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .font(LWFont.alexandria(18, weight: .black))
                        .foregroundColor(pal.studioInk)
                        .lineLimit(1)
                    if let subtitle = subtitle {
                        Text(subtitle)
                            .font(LWFont.cairo(11))
                            .foregroundColor(pal.studioMuted)
                            .lineLimit(1)
                    }
                }

                Spacer()

                if let trailing = trailingText {
                    HStack(spacing: 6) {
                        Image(systemName: "shippingbox.fill")
                            .font(.system(size: 13))
                            .foregroundColor(LWPalette.tungstenGoldBright)
                        Text(trailing)
                            .font(LWFont.barlow(14, weight: .black))
                            .foregroundColor(LWPalette.broadcastWhite)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(ChamferedRectShape(cut: 7).fill(LWPalette.hudInk))
                    .overlay(ChamferedRectShape(cut: 7).stroke(LWPalette.tungstenGoldBright.opacity(0.55), lineWidth: 1))
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .background(pal.studioSurface.opacity(0.94))

            HStack(spacing: 0) {
                Rectangle().fill(pal.broadcastRed).frame(width: 96, height: 3)
                Rectangle().fill(pal.isDark ? pal.studioBorder : pal.studioInk).frame(height: 2)
            }
        }
    }
}

struct TacticalMenuFrame<Content: View>: View {
    let currentScreen: GameScreen
    @ObservedObject var store: GameStore
    var backdropImage: String = "img_armory_studio_bg"
    @ViewBuilder var content: (_ isTablet: Bool) -> Content
    @Environment(\.lwPalette) private var pal

    var body: some View {
        GeometryReader { geo in
            let isTablet = geo.size.width >= 900 && geo.size.height >= 560
            ZStack {
                LWStudioBackdrop(imageName: backdropImage)
                HStack(spacing: 0) {
                    if isTablet {
                        tabletRail
                    }
                    content(isTablet)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
        }
    }

    private var tabletRail: some View {
        VStack(spacing: 0) {
            // Level Badge
            let badgeShape = ChamferedRectShape(cut: 9)
            VStack(spacing: 0) {
                Text("مستوى")
                    .font(LWFont.cairo(8, weight: .bold))
                    .foregroundColor(LWPalette.broadcastWhite.opacity(0.85))
                Text("\(store.level)")
                    .font(LWFont.barlow(20, weight: .black))
                    .foregroundColor(LWPalette.broadcastWhite)
            }
            .frame(width: 54, height: 54)
            .background(badgeShape.fill(pal.broadcastRed))

            Spacer()

            VStack(spacing: 7) {
                railBtn(.home, icon: "house.fill", label: "الرئيسية", accent: pal.broadcastRed)
                railBtn(.loadout, icon: "shield.lefthalf.filled", label: "الترسانة", accent: pal.alphaBlue)
                railBtn(.gunsmith, icon: "wrench.and.screwdriver.fill", label: "الورشة", accent: pal.tungstenGold)
                railBtn(.seasonPass, icon: "star.circle.fill", label: "الموسم", accent: pal.broadcastRed, badge: store.claimableSeasonCount > 0 ? "\(store.claimableSeasonCount)" : nil)
                let boxCount = store.pendingLootBoxes.count + (store.dailyLoginAvailable ? 1 : 0)
                railBtn(.lootBoxes, icon: "shippingbox.fill", label: "الصناديق", accent: pal.tungstenGold, badge: boxCount > 0 ? "\(boxCount)" : nil)
                railBtn(.friends, icon: "person.2.fill", label: "الأصدقاء", accent: pal.alphaBlue)
                railBtn(.leaderboard, icon: "chart.bar.fill", label: "الترتيب", accent: pal.broadcastRed)
            }

            Spacer()

            railBtn(.settings, icon: "gearshape.fill", label: "إعدادات", accent: LWPalette.broadcastWhite)
        }
        .padding(.vertical, 14)
        .frame(width: 84)
        .frame(maxHeight: .infinity)
        .background(LWPalette.hudInk)
        .overlay(
            Rectangle()
                .fill(pal.isDark ? pal.studioBorder : LWPalette.hudInk)
                .frame(width: 1),
            alignment: .trailing
        )
    }

    private func railBtn(_ target: GameScreen, icon: String, label: String, accent: Color, badge: String? = nil) -> some View {
        let selected = currentScreen == target
        let shape = ChamferedRectShape(cut: 7)
        return Button {
            if target == .leaderboard {
                store.syncLocalLeaderboard()
                store.fetchGlobalLeaderboard()
            }
            store.screen = target
        } label: {
            ZStack(alignment: .topLeading) {
                VStack(spacing: 2) {
                    Image(systemName: icon)
                        .font(.system(size: 18, weight: .bold))
                        .foregroundColor(selected ? LWPalette.broadcastWhite : LWPalette.broadcastWhite.opacity(0.68))
                    Text(label)
                        .font(LWFont.cairo(9, weight: selected ? .black : .semibold))
                        .foregroundColor(selected ? LWPalette.broadcastWhite : LWPalette.broadcastWhite.opacity(0.68))
                        .lineLimit(1)
                }
                .frame(width: 66, height: 48)
                .background(shape.fill(selected ? accent : Color.clear))
                .overlay(shape.stroke(selected ? Color.clear : LWPalette.broadcastWhite.opacity(0.14), lineWidth: 1))

                if let badge = badge {
                    Text(badge)
                        .font(LWFont.barlow(9, weight: .black))
                        .foregroundColor(LWPalette.hudInk)
                        .padding(.horizontal, 5)
                        .padding(.vertical, 1)
                        .background(SlantedPlateShape(skew: 3).fill(LWPalette.tungstenGoldBright))
                        .padding(3)
                }
            }
        }
        .buttonStyle(.plain)
    }
}

struct LWStatBar: View {
    let label: String
    let valueText: String
    let progress: Double
    let color: Color
    @Environment(\.lwPalette) private var pal

    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            HStack {
                Text(label)
                    .font(LWFont.cairo(10, weight: .bold))
                    .foregroundColor(pal.studioMuted)
                Spacer()
                Text(valueText)
                    .font(LWFont.barlow(13, weight: .black))
                    .foregroundColor(pal.studioInk)
            }
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 3)
                        .fill(pal.studioPanel)
                    RoundedRectangle(cornerRadius: 3)
                        .fill(color)
                        .frame(width: max(2, geo.size.width * min(1, max(0, progress))))
                }
            }
            .frame(height: 6)
        }
    }
}
