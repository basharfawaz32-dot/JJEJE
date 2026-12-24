import SwiftUI

@main
struct LaserPulseApp: App {
    @StateObject private var store = GameStore()
    @StateObject private var lan = LanManager()

    var body: some Scene {
        WindowGroup {
            RootContainerView(store: store, lan: lan)
                .environment(\.layoutDirection, .rightToLeft)
                .environment(\.lwPalette, LWPalette.forMode(store.isDarkMode))
                .preferredColorScheme(store.isDarkMode ? .dark : .light)
                .statusBarHidden(true)
        }
    }
}

private struct RootContainerView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager

    var body: some View {
        ZStack {
            switch store.screen {
            case .home:
                HomeView(store: store, lan: lan)
            case .hostLobby:
                HostLobbyView(store: store, lan: lan)
            case .joinLobby:
                JoinLobbyView(store: store, lan: lan)
            case .lanBattle:
                LanBattleView(store: store, lan: lan)
            case .matchResult:
                MatchResultView(store: store, lan: lan)
            case .loadout:
                LoadoutView(store: store)
            case .gunsmith:
                GunsmithView(store: store)
            case .seasonPass:
                SeasonPassView(store: store)
            case .lootBoxes:
                CratesView(store: store)
            case .leaderboard:
                LeaderboardView(store: store)
            case .friends:
                FriendsView(store: store)
            case .settings:
                SettingsView(store: store)
            }

            if store.showIdentityScanner {
                PlayerIdentityCaptureModalView(store: store, lan: lan)
                    .transition(.opacity)
            }

            // Toast Overlay
            if let toast = store.toastMessage {
                VStack {
                    Spacer()
                    Text(toast)
                        .font(LWFont.cairo(12, weight: .bold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(Color.black.opacity(0.84))
                        .clipShape(Capsule())
                        .padding(.bottom, 18)
                }
                .allowsHitTesting(false)
                .transition(.opacity)
            }
        }
        .onAppear {
            SoundEngine.shared.soundEnabled = store.soundEnabled
            SoundEngine.shared.hapticsEnabled = store.hapticsEnabled
            SoundEngine.shared.warmUp()
            lan.attach(store: store)
            bindLanCallbacks()
        }
    }

    private func bindLanCallbacks() {
        lan.onMatchStart = { countdown in
            SoundEngine.shared.warmUp()
            store.killFeed.removeAll()
            store.flashCharges = 2
            store.cooldownCharges = 2
            store.ammoInMag = store.selectedBlaster.magazineSize
            store.personSight = PersonSightResult()
            store.aimedLanEnemyId = nil
            store.aimedLanSlotNumber = 0
            store.countdownValue = countdown
            store.screen = .lanBattle
            if countdown > 0 {
                SoundEngine.shared.playCountdown(isGo: false)
                for step in 1...countdown {
                    DispatchQueue.main.asyncAfter(deadline: .now() + Double(step)) {
                        let remaining = max(0, countdown - step)
                        store.countdownValue = remaining
                        SoundEngine.shared.playCountdown(isGo: remaining == 0)
                    }
                }
            }
        }

        lan.onCombatEvent = { evt in
            let rawKind = ((evt["event"] as? String) ?? (evt["kind"] as? String) ?? "").uppercased()
            let isFlash = rawKind == "FLASH" || (rawKind == "POWERUP" && (evt["powerUp"] as? String) == PowerUpType.flashBang.rawValue)
            let isElim = rawKind == "ELIM" || rawKind == "KILL"
            let isHit = rawKind == "HIT"
            if isFlash {
                let senderId = evt["senderId"] as? String ?? ""
                let senderName = evt["senderName"] as? String ?? "خصم"
                if senderId != store.playerId {
                    SoundEngine.shared.playFlashBang()
                    store.flashedByEnemyAlpha = 0.95
                    store.pushKillFeed("\(senderName) استخدم قنبلة صاعقة!", color: .white)
                    withAnimation(.easeOut(duration: 2.1)) {
                        store.flashedByEnemyAlpha = 0
                    }
                }
            } else if isHit || isElim {
                let targetId = evt["targetId"] as? String ?? ""
                let shooterId = evt["shooterId"] as? String ?? ""
                let shooterName = evt["shooterName"] as? String ?? "لاعب"
                let targetName = evt["targetName"] as? String ?? "هدف"
                if targetId == store.playerId {
                    SoundEngine.shared.playDamage()
                    SoundEngine.shared.playPhysicalRoomBeacon()
                    store.damageFlashAlpha = 0.9
                    withAnimation(.easeOut(duration: 0.35)) { store.damageFlashAlpha = 0 }
                }
                if shooterId == store.playerId {
                    if isElim {
                        SoundEngine.shared.playElimination()
                    } else {
                        SoundEngine.shared.playHitConfirm()
                    }
                }
                if isElim {
                    store.pushKillFeed("\(shooterName) أقصى \(targetName)!", color: Color(hex: 0xF5B700))
                }
            }
        }

        lan.onMatchEnd = { winnerLabel in
            let me = lan.players.first { $0.id == store.playerId }
            let myTeam = me?.team ?? .none
            let victory: Bool
            if lan.config.mode.isTeamMode {
                let alpha = lan.players.filter { $0.team == .alpha }.reduce(0) { $0 + $1.eliminations }
                let bravo = lan.players.filter { $0.team == .bravo }.reduce(0) { $0 + $1.eliminations }
                victory = (myTeam == .alpha && alpha >= bravo) || (myTeam == .bravo && bravo >= alpha)
            } else {
                let topId = lan.players.max(by: { $0.eliminations < $1.eliminations })?.id
                victory = (topId == store.playerId)
            }
            let xpEarned = victory ? 180 : 95
            let leveledUp = store.addXp(xpEarned)
            if victory { store.totalWins += 1 }
            store.totalEliminations += me?.eliminations ?? 0
            let box: LootRarity? = victory ? .rare : (Bool.random() ? .common : nil)
            if let b = box { store.pendingLootBoxes.append(b) }
            store.save()
            SoundEngine.shared.playMatchEnd(victory: victory)

            let sorted = lan.players.sorted { $0.eliminations > $1.eliminations }
            store.lastMatchResult = MatchResultSummary(
                mode: lan.config.mode,
                victory: victory,
                winningLabelAr: winnerLabel,
                players: sorted,
                localPlayerId: store.playerId,
                xpEarned: xpEarned,
                lootBoxRarity: box,
                leveledUp: leveledUp
            )
            store.screen = .matchResult
        }

        lan.onDisconnected = {
            if store.screen == .lanBattle {
                store.showToast("انقطع الاتصال بالمضيف")
                store.screen = .home
            }
        }
    }
}
