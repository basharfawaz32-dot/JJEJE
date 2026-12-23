import SwiftUI

struct Theme {
    static let bgDark = Color(hex: 0x090D16)
    static let panelDark = Color(hex: 0x111827, alpha: 0.90)
    static let panelBorder = Color(hex: 0x24324B)
    static let gold = Color(hex: 0xFFC83D)
    static let cyan = Color(hex: 0x00D4FF)
    static let crimson = Color(hex: 0xFF3B52)
    static let emerald = Color(hex: 0x22C574)
    static let violet = Color(hex: 0xA855F7)
    static let textPrimary = Color.white
    static let textMuted = Color(hex: 0x9BB0D4)
}

struct ChamferedShape: Shape {
    var cut: CGFloat = 10

    func path(in rect: CGRect) -> Path {
        let c = min(cut, min(rect.width, rect.height) * 0.25)
        var p = Path()
        p.move(to: CGPoint(x: rect.minX + c, y: rect.minY))
        p.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
        p.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - c))
        p.addLine(to: CGPoint(x: rect.maxX - c, y: rect.maxY))
        p.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
        p.addLine(to: CGPoint(x: rect.minX, y: rect.minY + c))
        p.closeSubpath()
        return p
    }
}

struct Radar360StripView: View {
    let blips: [RadarBlip]

    var body: some View {
        ZStack {
            ChamferedShape(cut: 6)
                .fill(Color.black.opacity(0.62))
                .overlay(
                    ChamferedShape(cut: 6)
                        .stroke(Theme.cyan.opacity(0.55), lineWidth: 1)
                )

            GeometryReader { geo in
                let w = geo.size.width
                let h = geo.size.height
                let midX = w * 0.5

                // Center tick
                Rectangle()
                    .fill(Theme.cyan.opacity(0.7))
                    .frame(width: 1.5, height: h - 6)
                    .position(x: midX, y: h * 0.5)

                ForEach(blips) { blip in
                    let norm = max(-1.0, min(1.0, Double(blip.relativeYaw / Float.pi)))
                    let x = midX + CGFloat(norm) * (w * 0.44)
                    Circle()
                        .fill(Color(hex: blip.colorHex))
                        .frame(width: blip.isBoss ? 11 : (blip.isDrop ? 7 : 8),
                               height: blip.isBoss ? 11 : (blip.isDrop ? 7 : 8))
                        .overlay(
                            Circle()
                                .stroke(Color.white.opacity(0.8), lineWidth: blip.isBoss ? 1.5 : 0)
                        )
                        .position(x: x, y: h * 0.5)
                }
            }
            .padding(.horizontal, 8)
        }
        .frame(width: 240, height: 28)
    }
}

struct CrosshairOverlay: View {
    let isLocked: Bool
    let isADS: Bool
    let hitMarkerAlpha: Double
    let hitMarkerIsCrit: Bool
    let accentColor: Color

    var body: some View {
        ZStack {
            // Outer reticle ring (tightens in ADS)
            Circle()
                .stroke(isLocked ? Theme.crimson : accentColor.opacity(0.85), lineWidth: isADS ? 2.0 : 1.5)
                .frame(width: isADS ? 24 : 38, height: isADS ? 24 : 38)
                .animation(.easeOut(duration: 0.14), value: isADS)

            // Crosshair ticks
            ForEach(0..<4, id: \.self) { idx in
                Rectangle()
                    .fill(isLocked ? Theme.crimson : Color.white.opacity(0.9))
                    .frame(width: 2, height: isADS ? 6 : 8)
                    .offset(y: isADS ? -15 : -24)
                    .rotationEffect(.degrees(Double(idx) * 90))
            }

            // Center dot
            Circle()
                .fill(isLocked ? Theme.crimson : Theme.gold)
                .frame(width: 4, height: 4)

            // Hit confirmation X marker
            if hitMarkerAlpha > 0.02 {
                ForEach([45.0, -45.0], id: \.self) { deg in
                    Rectangle()
                        .fill(hitMarkerIsCrit ? Theme.gold : Theme.cyan)
                        .frame(width: 24, height: 2.5)
                        .rotationEffect(.degrees(deg))
                        .opacity(hitMarkerAlpha)
                }
            }
        }
        .allowsHitTesting(false)
    }
}

struct BossBarView: View {
    let name: String
    let title: String
    let hp: Int
    let maxHp: Int
    let shield: Int
    let maxShield: Int

    var body: some View {
        VStack(spacing: 3) {
            HStack(spacing: 8) {
                Image(systemName: "flame.fill")
                    .foregroundColor(Theme.crimson)
                    .font(.caption)
                Text(name)
                    .font(.system(size: 13, weight: .black))
                    .foregroundColor(.white)
                Text("• \(title)")
                    .font(.system(size: 11, weight: .medium))
                    .foregroundColor(Theme.textMuted)
            }
            ZStack(alignment: .leading) {
                Capsule().fill(Color.black.opacity(0.75))
                Capsule()
                    .fill(LinearGradient(colors: [Theme.crimson, Color(hex: 0xFF7A00)], startPoint: .leading, endPoint: .trailing))
                    .frame(width: max(0, 260 * CGFloat(hp) / CGFloat(max(1, maxHp))))
            }
            .frame(width: 260, height: 10)
            .overlay(Capsule().stroke(Theme.crimson.opacity(0.7), lineWidth: 1))

            if maxShield > 0 && shield > 0 {
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.black.opacity(0.6))
                    Capsule()
                        .fill(Theme.cyan)
                        .frame(width: max(0, 260 * CGFloat(shield) / CGFloat(max(1, maxShield))))
                }
                .frame(width: 260, height: 5)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 6)
        .background(ChamferedShape(cut: 8).fill(Color.black.opacity(0.68)))
    }
}

struct BossCorePerkOverlayView: View {
    let choices: [BossCorePerk]
    let onSelect: (BossCorePerk) -> Void

    var body: some View {
        ZStack {
            Color.black.opacity(0.76).ignoresSafeArea()
            VStack(spacing: 16) {
                Text("⚡ نواة الزعيم — اختر تطويراً")
                    .font(.system(size: 22, weight: .black))
                    .foregroundColor(Theme.gold)
                Text("تم القضاء على الزعيم! اختر ميزة لمواصلة القتال داخل الغرفة")
                    .font(.subheadline)
                    .foregroundColor(Theme.textMuted)
                HStack(spacing: 14) {
                    ForEach(choices) { perk in
                        Button(action: { onSelect(perk) }) {
                            VStack(spacing: 8) {
                                Circle()
                                    .fill(Color(hex: perk.colorHex).opacity(0.22))
                                    .frame(width: 48, height: 48)
                                    .overlay(
                                        Image(systemName: iconName(for: perk))
                                            .font(.title3)
                                            .foregroundColor(Color(hex: perk.colorHex))
                                    )
                                Text(perk.titleAr)
                                    .font(.system(size: 14, weight: .black))
                                    .foregroundColor(.white)
                                    .multilineTextAlignment(.center)
                                Text(perk.descAr)
                                    .font(.system(size: 11))
                                    .foregroundColor(Theme.textMuted)
                                    .multilineTextAlignment(.center)
                            }
                            .padding(14)
                            .frame(width: 180, height: 156)
                            .background(ChamferedShape(cut: 12).fill(Theme.panelDark))
                            .overlay(ChamferedShape(cut: 12).stroke(Color(hex: perk.colorHex), lineWidth: 1.8))
                        }
                    }
                }
            }
            .padding(24)
        }
    }

    private func iconName(for perk: BossCorePerk) -> String {
        switch perk {
        case .firepower: return "flame.fill"
        case .visorShield: return "shield.fill"
        case .rapidCool: return "snowflake"
        case .companionDrone: return "cpu.fill"
        }
    }
}

struct HudStatPill: View {
    let icon: String
    let value: String
    let color: Color

    var body: some View {
        HStack(spacing: 6) {
            Image(systemName: icon).foregroundColor(color).font(.caption.bold())
            Text(value).font(.system(size: 13, weight: .black)).foregroundColor(.white)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(ChamferedShape(cut: 6).fill(Color.black.opacity(0.65)))
        .overlay(ChamferedShape(cut: 6).stroke(color.opacity(0.55), lineWidth: 1))
    }
}
