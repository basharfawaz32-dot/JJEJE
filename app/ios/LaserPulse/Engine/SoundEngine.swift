import Foundation
import AudioToolbox
import UIKit

final class SoundEngine {
    static let shared = SoundEngine()
    var soundEnabled: Bool = true
    var hapticsEnabled: Bool = true

    private let lightImpact = UIImpactFeedbackGenerator(style: .light)
    private let mediumImpact = UIImpactFeedbackGenerator(style: .medium)
    private let heavyImpact = UIImpactFeedbackGenerator(style: .heavy)
    private let notifier = UINotificationFeedbackGenerator()

    private init() {
        lightImpact.prepare()
        mediumImpact.prepare()
        heavyImpact.prepare()
    }

    func playShot(heavy: Bool = false) {
        if soundEnabled {
            AudioServicesPlaySystemSound(heavy ? 1104 : 1103)
        }
        if hapticsEnabled {
            if heavy { heavyImpact.impactOccurred() } else { lightImpact.impactOccurred() }
        }
    }

    func playHitConfirm(shield: Bool = false) {
        if soundEnabled {
            AudioServicesPlaySystemSound(shield ? 1054 : 1057)
        }
        if hapticsEnabled {
            lightImpact.impactOccurred(intensity: 0.7)
        }
    }

    func playElimination() {
        if soundEnabled { AudioServicesPlaySystemSound(1055) }
        if hapticsEnabled { mediumImpact.impactOccurred() }
    }

    func playBossWarning() {
        if soundEnabled { AudioServicesPlaySystemSound(1005) }
        if hapticsEnabled { notifier.notificationOccurred(.warning) }
    }

    func playReload() {
        if soundEnabled { AudioServicesPlaySystemSound(1105) }
        if hapticsEnabled { lightImpact.impactOccurred(intensity: 0.5) }
    }

    func playPickup() {
        if soundEnabled { AudioServicesPlaySystemSound(1052) }
        if hapticsEnabled { notifier.notificationOccurred(.success) }
    }

    func playDamage() {
        if soundEnabled { AudioServicesPlaySystemSound(1073) }
        if hapticsEnabled { heavyImpact.impactOccurred() }
    }

    func playPowerUp() {
        if soundEnabled { AudioServicesPlaySystemSound(1025) }
        if hapticsEnabled { notifier.notificationOccurred(.success) }
    }
}
