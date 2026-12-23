import SwiftUI
import UIKit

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
    static let defaultValue: LWPalette = .light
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

// MARK: - Bundled Fonts (Alexandria, Cairo, Chakra Petch, Barlow Condensed, JetBrains Mono)

enum LWFont {
    private static func safe(_ name: String, size: CGFloat, weight: Font.Weight) -> Font {
        if UIFont(name: name, size: size) != nil {
            return .custom(name, size: size)
        }
        return .system(size: size, weight: weight)
    }

    static func alexandria(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        safe("Alexandria-Regular", size: size, weight: weight)
    }

    static func cairo(_ size: CGFloat, weight: Font.Weight = .regular) -> Font {
        safe("Cairo-Regular", size: size, weight: weight)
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
}

// MARK: - Tactical Shapes

struct ChamferedRectShape: Shape {
    var cut: CGFloat = 12
    var topLeading: Bool = true
    var topTrailing: Bool = true
    var bottomLeading: Bool = true
    var bottomTrailing: Bool = true

    func path(in rect: CGRect) -> Path {
        let c = min(cut, min(rect.width, rect.height) * 0.35)
        var p = Path()
        p.move(to: CGPoint(x: topLeading ? c : 0, y: 0))
        p.addLine(to: CGPoint(x: rect.width - (topTrailing ? c : 0), y: 0))
        if topTrailing {
            p.addLine(to: CGPoint(x: rect.width, y: c))
        }
        p.addLine(to: CGPoint(x: rect.width, y: rect.height - (bottomTrailing ? c : 0)))
        if bottomTrailing {
            p.addLine(to: CGPoint(x: rect.width - c, y: rect.height))
        }
        p.addLine(to: CGPoint(x: bottomLeading ? c : 0, y: rect.height))
        if bottomLeading {
            p.addLine(to: CGPoint(x: 0, y: rect.height - c))
        }
        p.addLine(to: CGPoint(x: 0, y: topLeading ? c : 0))
        p.closeSubpath()
        return p
    }
}

struct SlantedPlateShape: Shape {
    var skew: CGFloat = 10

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

// MARK: - Studio Backdrop with Real Bundled Artwork

struct LWStudioBackdrop: View {
    let imageName: String
    let opacity: Double
    @Environment(\.lwPalette) private var pal

    init(imageName: String = "img_studio_lobby_bg", opacity: Double = 0.28) {
        self.imageName = imageName
        self.opacity = opacity
    }

    var body: some View {
        ZStack {
            pal.studioBg.ignoresSafeArea()
            Image(imageName)
                .resizable()
                .scaledToFill()
                .ignoresSafeArea()
                .opacity(pal.isDark ? opacity : opacity * 0.65)
            LinearGradient(
                colors: [
                    pal.studioBg.opacity(pal.isDark ? 0.72 : 0.78),
                    pal.studioBg.opacity(pal.isDark ? 0.48 : 0.55),
                    pal.studioBg.opacity(pal.isDark ? 0.88 : 0.86)
                ],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()
        }
    }
}

// MARK: - Official 4-Color Google G Logo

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

            arc(from: -135, to: -40, color: Color(hex: 0xEA4335))   // Red
            arc(from: 140, to: 225, color: Color(hex: 0xFBBC05))   // Yellow
            arc(from: 42, to: 142, color: Color(hex: 0x34A853))    // Green
            arc(from: -12, to: 45, color: Color(hex: 0x4285F4))    // Blue

            let barRect = CGRect(x: center.x - stroke * 0.05, y: center.y - stroke * 0.5, width: radius + stroke * 0.48, height: stroke)
            ctx.fill(Path(barRect), with: .color(Color(hex: 0x4285F4)))
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

// MARK: - Shared Broadcast UI Controls

struct LWCard<Content: View>: View {
    var accent: Color? = nil
    var padding: CGFloat = 12
    @Environment(\.lwPalette) private var pal
    @ViewBuilder var content: () -> Content

    var body: some View {
        content()
            .padding(padding)
            .background(
                ChamferedRectShape(cut: 10)
                    .fill(pal.studioSurface.opacity(pal.isDark ? 0.94 : 0.96))
            )
            .overlay(
                ChamferedRectShape(cut: 10)
                    .stroke((accent ?? pal.studioBorder).opacity(accent == nil ? 0.9 : 0.75), lineWidth: accent == nil ? 1 : 1.5)
            )
    }
}

struct LWPrimaryButton: View {
    let title: String
    var subtitle: String? = nil
    var icon: String? = nil
    var color: Color? = nil
    var foreground: Color = .white
    var compact: Bool = false
    let action: () -> Void
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let bg = color ?? pal.broadcastRed
        Button(action: action) {
            HStack(spacing: 8) {
                if let icon = icon {
                    Image(systemName: icon)
                        .font(.system(size: compact ? 15 : 18, weight: .bold))
                        .foregroundColor(foreground)
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .font(LWFont.alexandria(compact ? 13 : 16, weight: .heavy))
                        .foregroundColor(foreground)
                        .lineLimit(1)
                    if let subtitle = subtitle {
                        Text(subtitle)
                            .font(LWFont.cairo(10, weight: .semibold))
                            .foregroundColor(foreground.opacity(0.85))
                            .lineLimit(1)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, compact ? 12 : 16)
            .padding(.vertical, compact ? 10 : 12)
            .frame(minHeight: 48)
            .background(
                ChamferedRectShape(cut: 10)
                    .fill(bg)
            )
            .overlay(
                ChamferedRectShape(cut: 10)
                    .stroke(Color.white.opacity(0.18), lineWidth: 1)
            )
        }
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
        Button(action: action) {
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
            .background(
                ChamferedRectShape(cut: 8)
                    .fill(pal.studioSurface.opacity(0.92))
            )
            .overlay(
                ChamferedRectShape(cut: 8)
                    .stroke(stroke, lineWidth: 1.2)
            )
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
        HStack(spacing: 10) {
            Button(action: onBack) {
                Image(systemName: "chevron.right")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(pal.studioInk)
                    .frame(width: 48, height: 48)
                    .background(ChamferedRectShape(cut: 8).fill(pal.studioSurface))
                    .overlay(ChamferedRectShape(cut: 8).stroke(pal.studioBorder, lineWidth: 1))
            }
            .accessibilityLabel("رجوع")

            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .font(LWFont.alexandria(17, weight: .heavy))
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
                Text(trailing)
                    .font(LWFont.chakra(12, weight: .bold))
                    .foregroundColor(pal.tungstenGold)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(ChamferedRectShape(cut: 6).fill(pal.studioSurface))
                    .overlay(ChamferedRectShape(cut: 6).stroke(pal.tungstenGold.opacity(0.5), lineWidth: 1))
            }
        }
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
                    .font(LWFont.chakra(11, weight: .bold))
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
