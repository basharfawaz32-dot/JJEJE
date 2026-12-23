import AVFoundation
import Foundation
import UIKit

/// محرك مؤثرات صوتية حقيقي يعمل عبر AVAudioEngine بزمن استجابة منخفض جداً
/// مع تفعيل AVAudioSession (.playback + mixWithOthers) ليعمل الصوت على الآيفون حتى عند تفعيل وضع الصامت،
/// ومتوافق 100% مع كاميرا ARKit وتغييرات سماعات الرأس والبلوتوث.
final class SoundEngine {
    static let shared = SoundEngine()

    var soundEnabled: Bool = true
    var hapticsEnabled: Bool = true

    private let sampleRate: Double = 22_050
    private let audioFormat: AVAudioFormat
    private let engine = AVAudioEngine()
    private var players: [AVAudioPlayerNode] = []
    private var nextPlayerIndex: Int = 0
    private let audioQueue = DispatchQueue(label: "com.aistudio.laserpulse.soundengine", qos: .userInteractive)
    private var observersRegistered: Bool = false

    // Synthesized PCM Buffers (Zero External Audio Files Needed)
    private var pistolShot: AVAudioPCMBuffer?
    private var smgShot: AVAudioPCMBuffer?
    private var rifleShot: AVAudioPCMBuffer?
    private var shotgunShot: AVAudioPCMBuffer?
    private var sniperShot: AVAudioPCMBuffer?
    private var heavyShot: AVAudioPCMBuffer?
    private var rocketLaunch: AVAudioPCMBuffer?
    private var rocketExplosion: AVAudioPCMBuffer?

    private var reloadSound: AVAudioPCMBuffer?
    private var emptyClick: AVAudioPCMBuffer?
    private var hitConfirmSound: AVAudioPCMBuffer?
    private var eliminationSound: AVAudioPCMBuffer?
    private var takeDamageSound: AVAudioPCMBuffer?
    private var overheatSound: AVAudioPCMBuffer?
    private var cooldownSound: AVAudioPCMBuffer?
    private var flashBangSound: AVAudioPCMBuffer?
    private var countdownBeep: AVAudioPCMBuffer?
    private var countdownGo: AVAudioPCMBuffer?
    private var crateOpenSound: AVAudioPCMBuffer?
    private var matchWinSound: AVAudioPCMBuffer?
    private var matchLoseSound: AVAudioPCMBuffer?
    private var uiClicks: [AVAudioPCMBuffer] = []
    private var uiClickIdx: Int = 0
    private var uiConfirmSound: AVAudioPCMBuffer?
    private var uiDeniedSound: AVAudioPCMBuffer?
    private var physicalRoomBeaconSound: AVAudioPCMBuffer?

    // Main-thread Haptic Generators
    private let lightImpact = UIImpactFeedbackGenerator(style: .light)
    private let mediumImpact = UIImpactFeedbackGenerator(style: .medium)
    private let heavyImpact = UIImpactFeedbackGenerator(style: .heavy)
    private let notifier = UINotificationFeedbackGenerator()

    private init() {
        self.audioFormat = AVAudioFormat(standardFormatWithSampleRate: sampleRate, channels: 1)
            ?? AVAudioFormat(commonFormat: .pcmFormatFloat32, sampleRate: sampleRate, channels: 1, interleaved: false)!

        buildBuffers()
        setupAudioGraphAndNotifications()
        DispatchQueue.main.async { [weak self] in
            self?.lightImpact.prepare()
            self?.mediumImpact.prepare()
            self?.heavyImpact.prepare()
            self?.notifier.prepare()
        }
    }

    // MARK: - Public Audio API (Matches Android SoundEngine.kt)

    func warmUp() {
        audioQueue.async { [weak self] in
            self?.ensureEngineRunningLocked()
        }
    }

    func playShot(type: BlasterSoundType) {
        let buffer: AVAudioPCMBuffer?
        let style: UIImpactFeedbackGenerator.FeedbackStyle
        let intensity: CGFloat

        switch type {
        case .pistol:
            buffer = pistolShot; style = .light; intensity = 0.75
        case .smg:
            buffer = smgShot; style = .light; intensity = 0.55
        case .rifle:
            buffer = rifleShot; style = .medium; intensity = 0.75
        case .shotgun:
            buffer = shotgunShot; style = .heavy; intensity = 0.95
        case .sniper:
            buffer = sniperShot; style = .heavy; intensity = 1.0
        case .heavy:
            buffer = heavyShot; style = .heavy; intensity = 0.9
        case .rocket:
            buffer = rocketLaunch; style = .heavy; intensity = 1.0
        }

        playBuffer(buffer)
        triggerImpact(style, intensity: intensity)
    }

    func playShot(heavy: Bool = false) {
        playShot(type: heavy ? .heavy : .pistol)
    }

    func playExplosion() {
        playBuffer(rocketExplosion)
        triggerImpact(.heavy, intensity: 1.0)
    }

    func playReload() {
        playBuffer(reloadSound)
        triggerImpact(.light, intensity: 0.6)
    }

    func playEmptyClick() {
        playBuffer(emptyClick)
        triggerImpact(.light, intensity: 0.4)
    }

    func playHitConfirm(shield: Bool = false) {
        playBuffer(hitConfirmSound)
        triggerImpact(.light, intensity: shield ? 0.5 : 0.75)
    }

    func playElimination() {
        playBuffer(eliminationSound)
        triggerNotification(.success)
    }

    func playDamage() {
        playBuffer(takeDamageSound)
        triggerImpact(.heavy, intensity: 1.0)
    }

    func playOverheat() {
        playBuffer(overheatSound)
        triggerNotification(.warning)
    }

    func playCooldown() {
        playBuffer(cooldownSound)
        triggerImpact(.medium, intensity: 0.65)
    }

    func playFlashBang() {
        playBuffer(flashBangSound)
        triggerImpact(.heavy, intensity: 1.0)
    }

    func playPowerUp() {
        playCooldown()
    }

    func playPickup() {
        playUiConfirm()
    }

    func playCountdown(isGo: Bool) {
        playBuffer(isGo ? countdownGo : countdownBeep)
        triggerImpact(isGo ? .heavy : .light, intensity: isGo ? 0.9 : 0.55)
    }

    func playCrateOpen() {
        playBuffer(crateOpenSound)
        triggerNotification(.success)
    }

    func playMatchEnd(victory: Bool) {
        playBuffer(victory ? matchWinSound : matchLoseSound)
        triggerNotification(victory ? .success : .warning)
    }

    func playUiClick() {
        if !uiClicks.isEmpty {
            let idx = uiClickIdx % uiClicks.count
            uiClickIdx = (uiClickIdx + 1) & 0x7FFF
            playBuffer(uiClicks[idx])
        }
        triggerImpact(.light, intensity: 0.45)
    }

    func playUiConfirm() {
        playBuffer(uiConfirmSound)
        triggerNotification(.success)
    }

    func playUiDenied() {
        playBuffer(uiDeniedSound)
        triggerNotification(.error)
    }

    func playPhysicalRoomBeacon() {
        playBuffer(physicalRoomBeaconSound)
        triggerImpact(.heavy, intensity: 1.0)
    }

    // MARK: - AVAudioSession & Polyphonic AVAudioEngine Pipeline

    private func setupAudioGraphAndNotifications() {
        audioQueue.async { [weak self] in
            guard let self = self else { return }
            self.configureAudioSessionLocked()
            let mixer = self.engine.mainMixerNode
            for _ in 0..<8 {
                let player = AVAudioPlayerNode()
                self.engine.attach(player)
                self.engine.connect(player, to: mixer, format: self.audioFormat)
                self.players.append(player)
            }
            self.engine.prepare()
            self.ensureEngineRunningLocked()
        }

        guard !observersRegistered else { return }
        observersRegistered = true

        NotificationCenter.default.addObserver(
            forName: AVAudioSession.interruptionNotification,
            object: AVAudioSession.sharedInstance(),
            queue: nil
        ) { [weak self] notification in
            guard let info = notification.userInfo,
                  let rawType = info[AVAudioSessionInterruptionTypeKey] as? UInt,
                  let type = AVAudioSession.InterruptionType(rawValue: rawType) else { return }
            if type == .ended {
                self?.audioQueue.async {
                    self?.configureAudioSessionLocked()
                    self?.ensureEngineRunningLocked()
                }
            }
        }

        NotificationCenter.default.addObserver(
            forName: AVAudioSession.routeChangeNotification,
            object: AVAudioSession.sharedInstance(),
            queue: nil
        ) { [weak self] _ in
            self?.audioQueue.async {
                self?.configureAudioSessionLocked()
                self?.ensureEngineRunningLocked()
            }
        }

        NotificationCenter.default.addObserver(
            forName: .AVAudioEngineConfigurationChange,
            object: engine,
            queue: nil
        ) { [weak self] _ in
            self?.audioQueue.async {
                self?.configureAudioSessionLocked()
                self?.ensureEngineRunningLocked()
            }
        }

        NotificationCenter.default.addObserver(
            forName: UIApplication.didBecomeActiveNotification,
            object: nil,
            queue: nil
        ) { [weak self] _ in
            self?.audioQueue.async {
                self?.configureAudioSessionLocked()
                self?.ensureEngineRunningLocked()
            }
        }
    }

    private func configureAudioSessionLocked() {
        let session = AVAudioSession.sharedInstance()
        do {
            // .playback bypasses the iPhone hardware Silent/Mute switch;
            // .mixWithOthers prevents conflict with ARKit or background audio.
            try session.setCategory(.playback, mode: .default, options: [.mixWithOthers])
            try session.setActive(true)
        } catch {
            try? session.setCategory(.ambient, options: [.mixWithOthers])
            try? session.setActive(true)
        }
    }

    private func ensureEngineRunningLocked() {
        guard !engine.isRunning else { return }
        configureAudioSessionLocked()
        do {
            engine.prepare()
            try engine.start()
        } catch {
            // Retry once cleanly after resetting session
            configureAudioSessionLocked()
            try? engine.start()
        }
    }

    private func playBuffer(_ buffer: AVAudioPCMBuffer?) {
        guard soundEnabled, let buffer = buffer else { return }
        audioQueue.async { [weak self] in
            guard let self = self, !self.players.isEmpty else { return }
            self.ensureEngineRunningLocked()
            guard self.engine.isRunning else { return }

            let player = self.players[self.nextPlayerIndex]
            self.nextPlayerIndex = (self.nextPlayerIndex + 1) % self.players.count
            player.scheduleBuffer(buffer, at: nil, options: .interrupts, completionHandler: nil)
            if !player.isPlaying {
                player.play()
            }
        }
    }

    // MARK: - Main-Thread Haptics

    private func triggerImpact(_ style: UIImpactFeedbackGenerator.FeedbackStyle, intensity: CGFloat) {
        guard hapticsEnabled else { return }
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            let gen: UIImpactFeedbackGenerator
            switch style {
            case .light: gen = self.lightImpact
            case .medium: gen = self.mediumImpact
            default: gen = self.heavyImpact
            }
            gen.prepare()
            gen.impactOccurred(intensity: max(0.25, min(1.0, intensity)))
        }
    }

    private func triggerNotification(_ type: UINotificationFeedbackGenerator.FeedbackType) {
        guard hapticsEnabled else { return }
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            self.notifier.prepare()
            self.notifier.notificationOccurred(type)
        }
    }

    // MARK: - Ballistic & Tactical DSP Synthesis (Exact Parity with Android SoundEngine.kt)

    private func buildBuffers() {
        pistolShot = synthGunshot(durationSec: 0.14, crackBrightness: 0.72, bassFreq: 190, decay: 22.0, volume: 0.78)
        smgShot = synthGunshot(durationSec: 0.095, crackBrightness: 0.80, bassFreq: 240, decay: 28.0, volume: 0.68)
        rifleShot = synthGunshot(durationSec: 0.19, crackBrightness: 0.68, bassFreq: 155, decay: 16.5, volume: 0.84)
        shotgunShot = synthShotgunBoom()
        sniperShot = synthSniperCrack()
        heavyShot = synthGunshot(durationSec: 0.22, crackBrightness: 0.55, bassFreq: 120, decay: 14.0, volume: 0.88)
        rocketLaunch = synthRocketLaunch()
        rocketExplosion = synthExplosion()

        reloadSound = synthReloadClick()
        emptyClick = synthDryFire()
        hitConfirmSound = synthChirp(f1: 1250, f2: 1950, durationSec: 0.065, vol: 0.48)
        eliminationSound = synthKillChime()
        takeDamageSound = synthDamageThud()
        overheatSound = synthNoiseHiss(durationSec: 0.32, vol: 0.38)
        cooldownSound = synthChirp(f1: 340, f2: 980, durationSec: 0.20, vol: 0.44)
        flashBangSound = synthFlashBang()
        countdownBeep = synthTone(freq: 660, durationSec: 0.11, vol: 0.46)
        countdownGo = synthChirp(f1: 660, f2: 1320, durationSec: 0.28, vol: 0.56)
        crateOpenSound = synthFanfare(victory: true)
        matchWinSound = synthFanfare(victory: true)
        matchLoseSound = synthFanfare(victory: false)
        uiClicks = [
            synthMechanicalTick(freq: 2850, bodyFreq: 620, vol: 0.26),
            synthMechanicalTick(freq: 3040, bodyFreq: 680, vol: 0.25),
            synthMechanicalTick(freq: 2680, bodyFreq: 580, vol: 0.27)
        ].compactMap { $0 }
        uiConfirmSound = synthTacticalConfirm()
        uiDeniedSound = synthDeniedBuzz()
        physicalRoomBeaconSound = synthRoomHitBeacon()
    }

    private func makeBuffer(count: Int, fill: (UnsafeMutablePointer<Float>) -> Void) -> AVAudioPCMBuffer? {
        guard count > 0, let buf = AVAudioPCMBuffer(pcmFormat: audioFormat, frameCapacity: AVAudioFrameCount(count)) else {
            return nil
        }
        buf.frameLength = AVAudioFrameCount(count)
        guard let ptr = buf.floatChannelData?[0] else { return nil }
        fill(ptr)
        return buf
    }

    private func clampSample(_ v: Double) -> Float {
        Float(max(-0.98, min(0.98, v)))
    }

    private func synthGunshot(
        durationSec: Float,
        crackBrightness: Double,
        bassFreq: Double,
        decay: Double,
        volume: Double
    ) -> AVAudioPCMBuffer? {
        let count = Int(Float(sampleRate) * durationSec)
        return makeBuffer(count: count) { out in
            var lp = 0.0
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let raw = Double.random(in: -1.0...1.0)
                lp += (raw - lp) * (0.28 + crackBrightness * 0.45)
                let hpCrack = raw - lp * 0.55

                let freq = bassFreq * exp(-6.5 * t) + 45.0
                phase += 2.0 * .pi * freq / sampleRate
                let punch = sin(phase) * exp(-14.0 * t)

                let snapEnv = exp(-decay * t * 1.6)
                let bodyEnv = exp(-decay * t * 0.7)
                let sample = (hpCrack * snapEnv * 0.78 + lp * bodyEnv * 0.55 + punch * 0.75) * (1.0 - exp(-220.0 * t))
                out[i] = clampSample(sample * volume)
            }
        }
    }

    private func synthShotgunBoom() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.34)
        return makeBuffer(count: count) { out in
            var lp = 0.0
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let raw = Double.random(in: -1.0...1.0)
                lp += (raw - lp) * 0.36
                let freq = 180.0 * exp(-5.0 * t) + 38.0
                phase += 2.0 * .pi * freq / sampleRate
                let bass = sin(phase) * exp(-7.5 * t) * 0.85
                let blast = raw * exp(-11.0 * t) * 0.75 + lp * exp(-5.0 * t) * 0.65
                let tail = t > 0.45 ? sin(2.0 * .pi * 320.0 * t) * 0.05 * exp(-10.0 * (t - 0.45)) : 0.0
                out[i] = clampSample((bass + blast + tail) * 0.68)
            }
        }
    }

    private func synthSniperCrack() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.42)
        return makeBuffer(count: count) { out in
            var lp = 0.0
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let raw = Double.random(in: -1.0...1.0)
                lp += (raw - lp) * 0.25
                let freq = 260.0 * exp(-7.0 * t) + 42.0
                phase += 2.0 * .pi * freq / sampleRate
                let crack = raw * exp(-20.0 * t) * 0.95
                let boom = sin(phase) * exp(-6.0 * t) * 0.75
                let echo = lp * exp(-4.0 * t) * 0.55
                out[i] = clampSample((crack + boom + echo) * 0.74)
            }
        }
    }

    private func synthRocketLaunch() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.48)
        return makeBuffer(count: count) { out in
            var lp = 0.0
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let raw = Double.random(in: -1.0...1.0)
                lp += (raw - lp) * (0.15 + t * 0.25)
                let freq = 95.0 + 50.0 * (1.0 - t)
                phase += 2.0 * .pi * freq / sampleRate
                let env = (1.0 - exp(-18.0 * t)) * exp(-2.8 * t)
                let sample = (lp * 0.85 + sin(phase) * 0.55 + raw * 0.25) * env
                out[i] = clampSample(sample * 0.78)
            }
        }
    }

    private func synthExplosion() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.62)
        return makeBuffer(count: count) { out in
            var lp = 0.0
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let raw = Double.random(in: -1.0...1.0)
                lp += (raw - lp) * 0.14
                let freq = 110.0 * exp(-3.5 * t) + 28.0
                phase += 2.0 * .pi * freq / sampleRate
                let sample = (lp * 1.15 + sin(phase) * 0.85 + raw * 0.22 * exp(-8.0 * t)) * exp(-3.2 * t)
                out[i] = clampSample(sample * 0.86)
            }
        }
    }

    private func synthReloadClick() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.36)
        return makeBuffer(count: count) { out in
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let click1: Double
                if t >= 0.04 && t <= 0.10 {
                    let lt = (t - 0.04) / 0.06
                    click1 = Double.random(in: -1.0...1.0) * 0.45 * exp(-18.0 * lt)
                        + sin(2.0 * .pi * 1450.0 * t) * 0.4 * exp(-25.0 * lt)
                } else {
                    click1 = 0.0
                }
                let click2: Double
                if t >= 0.56 && t <= 0.72 {
                    let lt = (t - 0.56) / 0.16
                    click2 = Double.random(in: -1.0...1.0) * 0.55 * exp(-12.0 * lt)
                        + sin(2.0 * .pi * 980.0 * t) * 0.55 * exp(-16.0 * lt)
                } else {
                    click2 = 0.0
                }
                out[i] = clampSample((click1 + click2) * 0.72)
            }
        }
    }

    private func synthDryFire() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.06)
        return makeBuffer(count: count) { out in
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let s = Double.random(in: -1.0...1.0) * 0.4 + sin(2.0 * .pi * 2100.0 * t) * 0.4
                out[i] = clampSample(s * exp(-28.0 * t) * 0.56)
            }
        }
    }

    private func synthChirp(f1: Double, f2: Double, durationSec: Double, vol: Double) -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * durationSec)
        return makeBuffer(count: count) { out in
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let freq = f1 + (f2 - f1) * t
                phase += 2.0 * .pi * freq / sampleRate
                let env = sin(.pi * t)
                out[i] = clampSample(sin(phase) * env * vol)
            }
        }
    }

    private func synthTone(freq: Double, durationSec: Double, vol: Double) -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * durationSec)
        return makeBuffer(count: count) { out in
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let env = sin(.pi * t)
                let s = sin(2.0 * .pi * freq * Double(i) / sampleRate)
                out[i] = clampSample(s * env * vol)
            }
        }
    }

    private func synthKillChime() -> AVAudioPCMBuffer? {
        let notes: [Double] = [880.0, 1175.0, 1568.0]
        let noteLen = Int(sampleRate * 0.065)
        return makeBuffer(count: noteLen * notes.count) { out in
            for (idx, freq) in notes.enumerated() {
                for i in 0..<noteLen {
                    let t = Double(i) / Double(noteLen)
                    let env = exp(-2.8 * t)
                    let s = sin(2.0 * .pi * freq * Double(i) / sampleRate) * env * 0.52
                    out[idx * noteLen + i] = clampSample(s)
                }
            }
        }
    }

    private func synthDamageThud() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.22)
        return makeBuffer(count: count) { out in
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let freq = 180.0 * exp(-4.5 * t) + 45.0
                phase += 2.0 * .pi * freq / sampleRate
                let env = exp(-5.0 * t)
                let noise = Double.random(in: -1.0...1.0) * 0.25
                out[i] = clampSample((sin(phase) * 0.85 + noise) * env * 0.78)
            }
        }
    }

    private func synthNoiseHiss(durationSec: Double, vol: Double) -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * durationSec)
        return makeBuffer(count: count) { out in
            var prev = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let raw = Double.random(in: -1.0...1.0)
                let filtered = raw - 0.65 * prev
                prev = raw
                let env = (1.0 - t) * (1.0 - exp(-40.0 * t))
                out[i] = clampSample(filtered * env * vol)
            }
        }
    }

    private func synthFlashBang() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.65)
        return makeBuffer(count: count) { out in
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let ring = sin(2.0 * .pi * 3200.0 * Double(i) / sampleRate) * 0.35 * exp(-2.2 * t)
                let boom: Double
                if t < 0.25 {
                    boom = (Double.random(in: -1.0...1.0) * 0.65 + sin(2.0 * .pi * 90.0 * Double(i) / sampleRate) * 0.5) * exp(-8.0 * t)
                } else {
                    boom = 0.0
                }
                out[i] = clampSample((ring + boom) * 0.70)
            }
        }
    }

    private func synthFanfare(victory: Bool) -> AVAudioPCMBuffer? {
        let notes: [Double] = victory ? [523.25, 659.25, 783.99, 1046.5] : [440.0, 392.0, 329.63, 261.63]
        let noteLen = Int(sampleRate * 0.13)
        return makeBuffer(count: noteLen * notes.count) { out in
            for (idx, freq) in notes.enumerated() {
                for i in 0..<noteLen {
                    let t = Double(i) / Double(noteLen)
                    let env = (1.0 - exp(-20.0 * t)) * exp(-2.3 * t)
                    let s = 0.7 * sin(2.0 * .pi * freq * Double(i) / sampleRate)
                        + 0.3 * sin(4.0 * .pi * freq * Double(i) / sampleRate)
                    out[idx * noteLen + i] = clampSample(s * env * 0.50)
                }
            }
        }
    }

    private func synthMechanicalTick(freq: Double, bodyFreq: Double, vol: Double) -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.036)
        return makeBuffer(count: count) { out in
            var prev = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let raw = Double.random(in: -1.0...1.0)
                let hp = raw - 0.72 * prev
                prev = raw
                let snap = hp * exp(-42.0 * t) * 0.72
                let metal = sin(2.0 * .pi * freq * Double(i) / sampleRate) * exp(-36.0 * t) * 0.34
                let body = sin(2.0 * .pi * bodyFreq * Double(i) / sampleRate) * exp(-28.0 * t) * 0.30
                let env = 1.0 - exp(-260.0 * t)
                out[i] = clampSample((snap + metal + body) * env * vol)
            }
        }
    }

    private func synthTacticalConfirm() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.145)
        return makeBuffer(count: count) { out in
            var phase = 0.0
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let f = 135.0 * exp(-8.0 * t) + 68.0
                phase += 2.0 * .pi * f / sampleRate
                let thump = sin(phase) * exp(-12.0 * t) * 0.62
                let latch = t < 0.22 ? Double.random(in: -1.0...1.0) * exp(-28.0 * t) * 0.40 : 0.0
                let ring: Double
                if t >= 0.28 {
                    let lt = (t - 0.28) / 0.72
                    ring = (sin(2.0 * .pi * 1480.0 * Double(i) / sampleRate) * 0.35
                        + sin(2.0 * .pi * 2220.0 * Double(i) / sampleRate) * 0.18) * exp(-9.0 * lt)
                } else {
                    ring = 0.0
                }
                out[i] = clampSample((thump + latch + ring) * 0.62)
            }
        }
    }

    private func synthDeniedBuzz() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.16)
        return makeBuffer(count: count) { out in
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let gate = (t >= 0.0 && t <= 0.38) || (t >= 0.50 && t <= 0.95) ? 1.0 : 0.0
                let tone = sin(2.0 * .pi * 195.0 * Double(i) / sampleRate) * 0.55
                    + sin(2.0 * .pi * 148.0 * Double(i) / sampleRate) * 0.35
                out[i] = clampSample(tone * gate * exp(-3.5 * t) * 0.42)
            }
        }
    }

    private func synthRoomHitBeacon() -> AVAudioPCMBuffer? {
        let count = Int(sampleRate * 0.17)
        return makeBuffer(count: count) { out in
            for i in 0..<count {
                let t = Double(i) / Double(count)
                let s: Double
                if t < 0.34 {
                    let lt = t / 0.34
                    s = sin(2.0 * .pi * 2760.0 * Double(i) / sampleRate) * sin(.pi * lt)
                } else if t >= 0.44 && t <= 0.88 {
                    let lt = (t - 0.44) / 0.44
                    s = sin(2.0 * .pi * 3380.0 * Double(i) / sampleRate) * sin(.pi * lt)
                } else {
                    s = 0.0
                }
                out[i] = clampSample(s * 0.72)
            }
        }
    }
}
