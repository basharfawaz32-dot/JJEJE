import Foundation
import MultipeerConnectivity

struct LanPeerInfo: Identifiable, Equatable {
    let id: String
    let displayName: String
}

/// شبكة محلية حقيقية (بدون إنترنت) لأجهزة iPhone وiPad عبر MultipeerConnectivity
final class LanManager: NSObject, ObservableObject {
    private let serviceType = "laserpulse"
    private let myPeerID: MCPeerID
    private var session: MCSession
    private var advertiser: MCNearbyServiceAdvertiser?
    private var browser: MCNearbyServiceBrowser?
    private var peerMap: [String: MCPeerID] = [:]

    @Published var isHosting: Bool = false
    @Published var isBrowsing: Bool = false
    @Published var discoveredPeers: [LanPeerInfo] = []
    @Published var connectedPeers: [LanPeerInfo] = []
    @Published var statusMessage: String = "جاهز للشبكة المحلية"
    @Published var selectedMode: GameMode = .teams2v2

    init(playerName: String) {
        let safeName = String(playerName.prefix(20)).isEmpty ? "iPhonePlayer" : String(playerName.prefix(20))
        self.myPeerID = MCPeerID(displayName: safeName)
        self.session = MCSession(peer: self.myPeerID, securityIdentity: nil, encryptionPreference: .optional)
        super.init()
        self.session.delegate = self
    }

    func startHosting() {
        stopAll()
        let info = ["mode": selectedMode.rawValue]
        let adv = MCNearbyServiceAdvertiser(peer: myPeerID, discoveryInfo: info, serviceType: serviceType)
        adv.delegate = self
        adv.startAdvertisingPeer()
        advertiser = adv
        isHosting = true
        statusMessage = "جاري استضافة غرفة \(selectedMode.labelAr)..."
    }

    func startJoining() {
        stopAll()
        let br = MCNearbyServiceBrowser(peer: myPeerID, serviceType: serviceType)
        br.delegate = self
        br.startBrowsingForPeers()
        browser = br
        isBrowsing = true
        statusMessage = "جاري البحث عن غرف قريبة عبر Wi-Fi / Bluetooth..."
    }

    func invitePeer(_ info: LanPeerInfo) {
        guard let browser = browser,
              let peer = peerMap[info.id],
              !session.connectedPeers.contains(peer) else { return }
        browser.invitePeer(peer, to: session, withContext: nil, timeout: 15)
        statusMessage = "جاري الاتصال بـ \(info.displayName)..."
    }

    func sendEvent(_ text: String) {
        guard !session.connectedPeers.isEmpty, let data = text.data(using: .utf8) else { return }
        try? session.send(data, toPeers: session.connectedPeers, with: .reliable)
    }

    func stopAll() {
        advertiser?.stopAdvertisingPeer()
        advertiser = nil
        browser?.stopBrowsingForPeers()
        browser = nil
        session.disconnect()
        peerMap.removeAll()
        isHosting = false
        isBrowsing = false
        discoveredPeers = []
        connectedPeers = []
    }
}

extension LanManager: MCSessionDelegate {
    func session(_ session: MCSession, peer peerID: MCPeerID, didChange state: MCSessionState) {
        DispatchQueue.main.async {
            self.connectedPeers = session.connectedPeers.map { LanPeerInfo(id: $0.displayName, displayName: $0.displayName) }
            switch state {
            case .connected:
                self.statusMessage = "متصل مع \(peerID.displayName)"
            case .connecting:
                self.statusMessage = "جاري الربط..."
            case .notConnected:
                self.statusMessage = "تم فصل \(peerID.displayName)"
            @unknown default:
                break
            }
        }
    }

    func session(_ session: MCSession, didReceive data: Data, fromPeer peerID: MCPeerID) {
        if let msg = String(data: data, encoding: .utf8) {
            DispatchQueue.main.async {
                self.statusMessage = "رسالة من \(peerID.displayName): \(msg)"
            }
        }
    }

    func session(_ session: MCSession, didReceive stream: InputStream, withName streamName: String, fromPeer peerID: MCPeerID) {}
    func session(_ session: MCSession, didStartReceivingResourceWithName resourceName: String, fromPeer peerID: MCPeerID, with progress: Progress) {}
    func session(_ session: MCSession, didFinishReceivingResourceWithName resourceName: String, fromPeer peerID: MCPeerID, at localURL: URL?, withError error: Error?) {}
}

extension LanManager: MCNearbyServiceAdvertiserDelegate {
    func advertiser(_ advertiser: MCNearbyServiceAdvertiser, didReceiveInvitationFromPeer peerID: MCPeerID, withContext context: Data?, invitationHandler: @escaping (Bool, MCSession?) -> Void) {
        let allowed = session.connectedPeers.count < (selectedMode.maxPlayers - 1)
        invitationHandler(allowed, allowed ? session : nil)
    }
}

extension LanManager: MCNearbyServiceBrowserDelegate {
    func browser(_ browser: MCNearbyServiceBrowser, foundPeer peerID: MCPeerID, withDiscoveryInfo info: [String: String]?) {
        DispatchQueue.main.async {
            self.peerMap[peerID.displayName] = peerID
            if !self.discoveredPeers.contains(where: { $0.id == peerID.displayName }) {
                self.discoveredPeers.append(LanPeerInfo(id: peerID.displayName, displayName: peerID.displayName))
            }
        }
    }

    func browser(_ browser: MCNearbyServiceBrowser, lostPeer peerID: MCPeerID) {
        DispatchQueue.main.async {
            self.peerMap.removeValue(forKey: peerID.displayName)
            self.discoveredPeers.removeAll { $0.id == peerID.displayName }
        }
    }
}
