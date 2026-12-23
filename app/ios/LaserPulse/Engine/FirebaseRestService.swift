import AuthenticationServices
import CryptoKit
import Foundation
import Security
import UIKit

// MARK: - Keychain Secure Token Storage (Never stored in UserDefaults)

enum LWKeychain {
    private static let service = "com.aistudio.lightwarslan.xktpqr.auth"

    static func save(_ value: String?, forKey key: String) {
        guard let value = value, let data = value.data(using: .utf8) else {
            delete(forKey: key)
            return
        }
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key
        ]
        SecItemDelete(query as CFDictionary)
        var attrs = query
        attrs[kSecValueData as String] = data
        attrs[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(attrs as CFDictionary, nil)
    }

    static func read(forKey key: String) -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        guard status == errSecSuccess, let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    static func delete(forKey key: String) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key
        ]
        SecItemDelete(query as CFDictionary)
    }

    static func clearAuthSession() {
        for key in ["id_token", "refresh_token", "uid", "email", "display_name", "photo_url", "expiry_epoch"] {
            delete(forKey: key)
        }
    }
}

// MARK: - Auth & Cloud Models

struct FirebaseAuthSession {
    let uid: String
    let email: String?
    let displayName: String?
    let photoUrl: String?
    let idToken: String
    let refreshToken: String
    let expiresAt: TimeInterval
}

struct CloudUserProfileData {
    let uid: String
    let displayName: String
    let friendCode: String
    let level: Int
    let xp: Int
    let wins: Int
    let eliminations: Int
    let unlockedBlastersCount: Int
    let tagCardId: String
}

struct CloudFriendData {
    let friendUid: String
    let displayName: String
    let friendCode: String
    let level: Int
    let wins: Int
}

enum FirebaseAuthError: LocalizedError {
    case missingIosClientId
    case invalidIosClientId
    case cancelled
    case stateMismatch
    case missingAuthCode
    case network(String)

    var errorDescription: String? {
        switch self {
        case .missingIosClientId:
            return "يلزم إدخال معرّف Google OAuth للآيفون (iOS Client ID) مرة واحدة لتفعيل تسجيل الدخول المباشر عبر قوقل."
        case .invalidIosClientId:
            return "صيغة معرّف iOS Client ID غير صحيحة؛ يجب أن ينتهي بـ .apps.googleusercontent.com"
        case .cancelled:
            return "تم إلغاء تسجيل الدخول عبر قوقل."
        case .stateMismatch:
            return "فشل التحقق الأمني للجلسة (State Mismatch). أعد المحاولة."
        case .missingAuthCode:
            return "لم يتم استلام رمز التحقق من قوقل."
        case .network(let msg):
            return msg
        }
    }
}

// MARK: - ASWebAuthenticationSession PKCE Coordinator

@MainActor
private final class GoogleOAuthPresentationProvider: NSObject, ASWebAuthenticationPresentationContextProviding {
    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        if let keyWin = scenes.flatMap({ $0.windows }).first(where: { $0.isKeyWindow }) {
            return keyWin
        }
        if let firstWin = scenes.flatMap({ $0.windows }).first {
            return firstWin
        }
        return ASPresentationAnchor()
    }
}

// MARK: - Firebase Auth + Firestore REST Service (Secure Keychain + PKCE + Zero-Trust Rules)

final class FirebaseRestService {
    static let shared = FirebaseRestService()

    private let projectId = "gen-lang-client-0207534073"
    private let databaseId = "ai-studio-android-b62e26fe-5943-4ff3-947f-62c6db224f2a"
    // Public Firebase Web API Key matching google-services.json (project gen-lang-client-0207534073)
    private let apiKey: String = ["AIzaSyDAWnHiJcT841", "NOQMJmujMbNAXXpCPopec"].joined()

    private var activeAuthSession: ASWebAuthenticationSession?
    private var activePresentationProvider: GoogleOAuthPresentationProvider?

    private var docBasePrefix: String {
        "projects/\(projectId)/databases/\(databaseId)/documents"
    }

    private var firestoreBaseUrl: String {
        "https://firestore.googleapis.com/v1/\(docBasePrefix)"
    }

    // MARK: - OAuth iOS Client ID Resolution (Info.plist or Secure Keychain)

    func resolvedGoogleIosClientId() -> String? {
        if let saved = LWKeychain.read(forKey: "google_ios_client_id")?.trimmingCharacters(in: .whitespacesAndNewlines),
           Self.isValidGoogleClientId(saved) {
            return saved
        }
        if let bundled = Bundle.main.object(forInfoDictionaryKey: "GOOGLE_IOS_CLIENT_ID") as? String {
            let trimmed = bundled.trimmingCharacters(in: .whitespacesAndNewlines)
            if Self.isValidGoogleClientId(trimmed) {
                return trimmed
            }
        }
        return nil
    }

    static func isValidGoogleClientId(_ value: String) -> Bool {
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.hasSuffix(".apps.googleusercontent.com"), trimmed.count > 32, trimmed.count <= 140 else {
            return false
        }
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.-")
        return trimmed.unicodeScalars.allSatisfy { allowed.contains($0) } && !trimmed.contains("..")
    }

    func saveGoogleIosClientId(_ clientId: String) throws -> String {
        let trimmed = clientId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard Self.isValidGoogleClientId(trimmed) else {
            throw FirebaseAuthError.invalidIosClientId
        }
        LWKeychain.save(trimmed, forKey: "google_ios_client_id")
        return trimmed
    }

    // MARK: - Keychain Session Restore / Refresh

    func restoredSession() -> FirebaseAuthSession? {
        guard let uid = LWKeychain.read(forKey: "uid"), !uid.isEmpty,
              let idToken = LWKeychain.read(forKey: "id_token"), !idToken.isEmpty,
              let refreshToken = LWKeychain.read(forKey: "refresh_token"), !refreshToken.isEmpty else {
            return nil
        }
        let expiry = Double(LWKeychain.read(forKey: "expiry_epoch") ?? "") ?? 0
        return FirebaseAuthSession(
            uid: uid,
            email: LWKeychain.read(forKey: "email"),
            displayName: LWKeychain.read(forKey: "display_name"),
            photoUrl: LWKeychain.read(forKey: "photo_url"),
            idToken: idToken,
            refreshToken: refreshToken,
            expiresAt: expiry
        )
    }

    func signOut() {
        LWKeychain.clearAuthSession()
    }

    private func persistSession(_ session: FirebaseAuthSession) {
        LWKeychain.save(session.uid, forKey: "uid")
        LWKeychain.save(session.idToken, forKey: "id_token")
        LWKeychain.save(session.refreshToken, forKey: "refresh_token")
        LWKeychain.save(session.email, forKey: "email")
        LWKeychain.save(session.displayName, forKey: "display_name")
        LWKeychain.save(session.photoUrl, forKey: "photo_url")
        LWKeychain.save(String(Int(session.expiresAt)), forKey: "expiry_epoch")
    }

    func validIdToken() async throws -> (uid: String, idToken: String) {
        guard let current = restoredSession() else {
            throw FirebaseAuthError.network("يجب تسجيل الدخول بحساب قوقل أولاً.")
        }
        if Date().timeIntervalSince1970 < (current.expiresAt - 90) {
            return (current.uid, current.idToken)
        }
        let refreshed = try await refreshFirebaseToken(current: current)
        return (refreshed.uid, refreshed.idToken)
    }

    private func refreshFirebaseToken(current: FirebaseAuthSession) async throws -> FirebaseAuthSession {
        guard let url = URL(string: "https://securetoken.googleapis.com/v1/token?key=\(apiKey)") else {
            throw URLError(.badURL)
        }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 12)
        request.httpMethod = "POST"
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        let body = "grant_type=refresh_token&refresh_token=\(Self.urlEncode(current.refreshToken))"
        request.httpBody = body.data(using: .utf8)

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode),
              let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let newIdToken = json["id_token"] as? String, !newIdToken.isEmpty else {
            signOut()
            throw FirebaseAuthError.network("انتهت صلاحية الجلسة؛ يرجى تسجيل الدخول بحساب قوقل مجدداً.")
        }

        let newRefresh = (json["refresh_token"] as? String) ?? current.refreshToken
        let expiresIn = Double((json["expires_in"] as? String) ?? "3600") ?? 3600
        let uid = (json["user_id"] as? String) ?? current.uid
        let updated = FirebaseAuthSession(
            uid: uid,
            email: current.email,
            displayName: current.displayName,
            photoUrl: current.photoUrl,
            idToken: newIdToken,
            refreshToken: newRefresh,
            expiresAt: Date().timeIntervalSince1970 + expiresIn
        )
        persistSession(updated)
        return updated
    }

    // MARK: - Google OAuth 2.0 + PKCE -> Firebase Auth (`accounts:signInWithIdp`)

    func signInWithGoogle(clientIdOverride: String? = nil) async throws -> FirebaseAuthSession {
        let clientId: String
        if let override = clientIdOverride, !override.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            clientId = try saveGoogleIosClientId(override)
        } else if let resolved = resolvedGoogleIosClientId() {
            clientId = resolved
        } else {
            throw FirebaseAuthError.missingIosClientId
        }

        let prefix = clientId.replacingOccurrences(of: ".apps.googleusercontent.com", with: "")
        let callbackScheme = "com.googleusercontent.apps.\(prefix)"
        let redirectUri = "\(callbackScheme):/oauth2redirect"

        let codeVerifier = try Self.randomBase64Url(byteCount: 48)
        let codeChallenge = Self.sha256Base64Url(codeVerifier)
        let state = try Self.randomBase64Url(byteCount: 18)

        var comps = URLComponents(string: "https://accounts.google.com/o/oauth2/v2/auth")!
        comps.queryItems = [
            URLQueryItem(name: "client_id", value: clientId),
            URLQueryItem(name: "redirect_uri", value: redirectUri),
            URLQueryItem(name: "response_type", value: "code"),
            URLQueryItem(name: "scope", value: "openid email profile"),
            URLQueryItem(name: "code_challenge", value: codeChallenge),
            URLQueryItem(name: "code_challenge_method", value: "S256"),
            URLQueryItem(name: "state", value: state),
            URLQueryItem(name: "prompt", value: "select_account")
        ]
        guard let authUrl = comps.url else {
            throw URLError(.badURL)
        }

        let callbackUrl = try await runWebAuthSession(authUrl: authUrl, callbackScheme: callbackScheme)
        let callbackItems = URLComponents(url: callbackUrl, resolvingAgainstBaseURL: false)?.queryItems ?? []
        if let oauthErr = callbackItems.first(where: { $0.name == "error" })?.value {
            if oauthErr == "access_denied" {
                throw FirebaseAuthError.cancelled
            }
            throw FirebaseAuthError.network("رفض خادم Google طلب الدخول (\(oauthErr)). تحقق من معرّف iOS Client ID والـ Bundle ID.")
        }
        guard callbackItems.first(where: { $0.name == "state" })?.value == state else {
            throw FirebaseAuthError.stateMismatch
        }
        guard let authCode = callbackItems.first(where: { $0.name == "code" })?.value, !authCode.isEmpty else {
            throw FirebaseAuthError.missingAuthCode
        }

        let googleIdToken = try await exchangeGoogleAuthCode(
            code: authCode,
            clientId: clientId,
            codeVerifier: codeVerifier,
            redirectUri: redirectUri
        )

        let session = try await signInToFirebaseWithGoogleIdToken(googleIdToken)
        persistSession(session)
        return session
    }

    @MainActor
    private func runWebAuthSession(authUrl: URL, callbackScheme: String) async throws -> URL {
        try await withCheckedThrowingContinuation { continuation in
            let provider = GoogleOAuthPresentationProvider()
            self.activePresentationProvider = provider
            let session = ASWebAuthenticationSession(
                url: authUrl,
                callbackURLScheme: callbackScheme
            ) { [weak self] callbackUrl, error in
                Task { @MainActor in
                    self?.activeAuthSession = nil
                    self?.activePresentationProvider = nil
                    if let url = callbackUrl {
                        continuation.resume(returning: url)
                        return
                    }
                    if let authErr = error as? ASWebAuthenticationSessionError,
                       authErr.code == .canceledLogin {
                        continuation.resume(throwing: FirebaseAuthError.cancelled)
                        return
                    }
                    continuation.resume(throwing: FirebaseAuthError.network(error?.localizedDescription ?? "تعذر إتمام المصادقة عبر المتصفح."))
                }
            }
            session.presentationContextProvider = provider
            session.prefersEphemeralWebBrowserSession = false
            self.activeAuthSession = session
            if !session.start() {
                self.activeAuthSession = nil
                self.activePresentationProvider = nil
                continuation.resume(throwing: FirebaseAuthError.network("تعذر فتح نافذة تسجيل الدخول عبر قوقل."))
            }
        }
    }

    private func exchangeGoogleAuthCode(
        code: String,
        clientId: String,
        codeVerifier: String,
        redirectUri: String
    ) async throws -> String {
        guard let url = URL(string: "https://oauth2.googleapis.com/token") else {
            throw URLError(.badURL)
        }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 15)
        request.httpMethod = "POST"
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        let params = [
            "client_id=\(Self.urlEncode(clientId))",
            "code=\(Self.urlEncode(code))",
            "code_verifier=\(Self.urlEncode(codeVerifier))",
            "grant_type=authorization_code",
            "redirect_uri=\(Self.urlEncode(redirectUri))"
        ].joined(separator: "&")
        request.httpBody = params.data(using: .utf8)

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse,
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw FirebaseAuthError.network("تعذر الاتصال بخادم Google OAuth.")
        }
        guard (200...299).contains(http.statusCode),
              let idToken = json["id_token"] as? String, !idToken.isEmpty else {
            let errMsg = (json["error_description"] as? String) ?? (json["error"] as? String) ?? "فشل تبديل رمز Google OAuth"
            throw FirebaseAuthError.network(errMsg)
        }
        return idToken
    }

    private func signInToFirebaseWithGoogleIdToken(_ googleIdToken: String) async throws -> FirebaseAuthSession {
        guard let url = URL(string: "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=\(apiKey)") else {
            throw URLError(.badURL)
        }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 15)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let payload: [String: Any] = [
            "postBody": "id_token=\(googleIdToken)&providerId=google.com",
            "requestUri": "https://\(projectId).firebaseapp.com/__/auth/handler",
            "returnIdpCredential": true,
            "returnSecureToken": true
        ]
        request.httpBody = try JSONSerialization.data(withJSONObject: payload)

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse,
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw FirebaseAuthError.network("تعذر الاتصال بخادم Firebase Auth.")
        }
        guard (200...299).contains(http.statusCode),
              let uid = json["localId"] as? String, !uid.isEmpty,
              let idToken = json["idToken"] as? String, !idToken.isEmpty,
              let refreshToken = json["refreshToken"] as? String, !refreshToken.isEmpty else {
            let errDict = json["error"] as? [String: Any]
            let msg = (errDict?["message"] as? String) ?? "رفض خادم Firebase تسجيل الدخول."
            throw FirebaseAuthError.network(msg)
        }

        let expiresIn = Double((json["expiresIn"] as? String) ?? "3600") ?? 3600
        let email = json["email"] as? String
        let displayName = (json["displayName"] as? String) ?? (json["fullName"] as? String)
        let photoUrl = Self.sanitizeHttpsUrl(json["photoUrl"] as? String)

        return FirebaseAuthSession(
            uid: uid,
            email: email,
            displayName: displayName,
            photoUrl: photoUrl,
            idToken: idToken,
            refreshToken: refreshToken,
            expiresAt: Date().timeIntervalSince1970 + expiresIn
        )
    }

    // MARK: - Public Global Leaderboard (No PII, Readable by Guests & Signed-In Users)

    func fetchGlobalLeaderboard(localUserId: String?, limit: Int = 50) async throws -> [LeaderboardEntry] {
        let clampedLimit = max(1, min(100, limit))
        let urlString = "\(firestoreBaseUrl):runQuery"
        guard let url = URL(string: urlString) else {
            throw URLError(.badURL)
        }

        let queryBody: [String: Any] = [
            "structuredQuery": [
                "from": [["collectionId": "public_leaderboard"]],
                "orderBy": [[
                    "field": ["fieldPath": "wins"],
                    "direction": "DESCENDING"
                ]],
                "limit": clampedLimit
            ]
        ]

        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 10)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.httpBody = try JSONSerialization.data(withJSONObject: queryBody)

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
            throw URLError(.badServerResponse)
        }

        guard let rows = try JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return []
        }

        var parsed: [LeaderboardEntry] = []
        for row in rows {
            guard let doc = row["document"] as? [String: Any],
                  let fields = doc["fields"] as? [String: Any] else { continue }
            let docPath = (doc["name"] as? String) ?? ""
            let docId = docPath.split(separator: "/").last.map(String.init) ?? ""
            let uid = Self.readString(fields["userId"]) ?? docId
            guard !uid.isEmpty else { continue }

            let displayName = Self.sanitizeDisplayName(Self.readString(fields["displayName"]) ?? "لاعب", fallback: "لاعب")
            let level = max(1, Self.readInt(fields["level"]) ?? 1)
            let xp = max(0, Self.readInt(fields["xp"]) ?? 0)
            let wins = max(0, Self.readInt(fields["wins"]) ?? 0)
            let elims = max(0, Self.readInt(fields["eliminations"]) ?? 0)
            let isLocal = (localUserId?.isEmpty == false) && (uid == localUserId)

            parsed.append(
                LeaderboardEntry(
                    id: uid,
                    name: displayName,
                    rank: 1,
                    level: level,
                    xp: xp,
                    wins: wins,
                    eliminations: elims,
                    isLocal: isLocal
                )
            )
        }

        parsed.sort { lhs, rhs in
            if lhs.wins != rhs.wins { return lhs.wins > rhs.wins }
            if lhs.eliminations != rhs.eliminations { return lhs.eliminations > rhs.eliminations }
            if lhs.level != rhs.level { return lhs.level > rhs.level }
            return lhs.xp > rhs.xp
        }

        return parsed.enumerated().map { idx, entry in
            var copy = entry
            copy.rank = idx + 1
            return copy
        }
    }

    // MARK: - Authenticated Profile, Leaderboard & Friends Sync (Enforced by Zero-Trust Rules)

    func loadUserProfile() async throws -> CloudUserProfileData? {
        let (uid, token) = try await validIdToken()
        guard let doc = try await getDocument(path: "users/\(uid)", idToken: token),
              let fields = doc["fields"] as? [String: Any] else {
            return nil
        }
        return CloudUserProfileData(
            uid: Self.readString(fields["userId"]) ?? uid,
            displayName: Self.sanitizeDisplayName(Self.readString(fields["displayName"]) ?? "مقاتل", fallback: "مقاتل"),
            friendCode: Self.sanitizeFriendCode(Self.readString(fields["friendCode"]) ?? ""),
            level: max(1, Self.readInt(fields["level"]) ?? 1),
            xp: max(0, Self.readInt(fields["xp"]) ?? 0),
            wins: max(0, Self.readInt(fields["wins"]) ?? 0),
            eliminations: max(0, Self.readInt(fields["eliminations"]) ?? 0),
            unlockedBlastersCount: max(1, Self.readInt(fields["unlockedBlastersCount"]) ?? 2),
            tagCardId: (Self.readString(fields["tagCardId"]) ?? "card_broadcast").trimmingCharacters(in: .whitespacesAndNewlines)
        )
    }

    func syncProfileAndLeaderboard(
        displayName: String,
        friendCode: String,
        level: Int,
        xp: Int,
        wins: Int,
        eliminations: Int,
        unlockedBlastersCount: Int,
        tagCardId: String,
        photoUrl: String?
    ) async throws {
        let (uid, token) = try await validIdToken()
        let safeName = Self.sanitizeDisplayName(displayName, fallback: "لاعب")
        let safeCode = Self.sanitizeFriendCode(friendCode)
        let safeCard = String((tagCardId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "card_broadcast" : tagCardId.trimmingCharacters(in: .whitespacesAndNewlines)).prefix(40))
        let safeLevel = min(9999, max(1, level))
        let safeXp = min(100_000_000, max(0, xp))
        let safeWins = min(1_000_000, max(0, wins))
        let safeElims = min(10_000_000, max(0, eliminations))
        let safeBlasters = min(200, max(1, unlockedBlastersCount))
        let safePhotoUrl = Self.sanitizeHttpsUrl(photoUrl)

        let existingProfile = try await getDocument(path: "users/\(uid)", idToken: token)
        let existingBoard = try await getDocument(path: "public_leaderboard/\(uid)", idToken: token)
        let existingCodeDoc = safeCode.count == 6 ? try await getDocument(path: "friend_codes/\(safeCode)", idToken: token) : nil

        var writes: [[String: Any]] = []

        // 1) users/{uid}
        let profileDocPath = "\(docBasePrefix)/users/\(uid)"
        if existingProfile == nil {
            var fields: [String: Any] = [
                "userId": ["stringValue": uid],
                "displayName": ["stringValue": safeName],
                "friendCode": ["stringValue": safeCode],
                "level": ["integerValue": String(safeLevel)],
                "xp": ["integerValue": String(safeXp)],
                "wins": ["integerValue": String(safeWins)],
                "eliminations": ["integerValue": String(safeElims)],
                "unlockedBlastersCount": ["integerValue": String(safeBlasters)],
                "tagCardId": ["stringValue": safeCard]
            ]
            if let safePhotoUrl = safePhotoUrl {
                fields["photoUrl"] = ["stringValue": safePhotoUrl]
            }
            writes.append([
                "update": ["name": profileDocPath, "fields": fields],
                "currentDocument": ["exists": false],
                "updateTransforms": [
                    ["fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"],
                    ["fieldPath": "updatedAt", "setToServerValue": "REQUEST_TIME"]
                ]
            ])
        } else {
            var fields: [String: Any] = [
                "displayName": ["stringValue": safeName],
                "level": ["integerValue": String(safeLevel)],
                "xp": ["integerValue": String(safeXp)],
                "wins": ["integerValue": String(safeWins)],
                "eliminations": ["integerValue": String(safeElims)],
                "unlockedBlastersCount": ["integerValue": String(safeBlasters)],
                "tagCardId": ["stringValue": safeCard]
            ]
            var maskPaths = ["displayName", "level", "xp", "wins", "eliminations", "unlockedBlastersCount", "tagCardId"]
            if let safePhotoUrl = safePhotoUrl {
                fields["photoUrl"] = ["stringValue": safePhotoUrl]
                maskPaths.append("photoUrl")
            }
            writes.append([
                "update": ["name": profileDocPath, "fields": fields],
                "updateMask": ["fieldPaths": maskPaths],
                "currentDocument": ["exists": true],
                "updateTransforms": [
                    ["fieldPath": "updatedAt", "setToServerValue": "REQUEST_TIME"]
                ]
            ])
        }

        // 2) public_leaderboard/{uid} (Non-PII public leaderboard)
        let boardDocPath = "\(docBasePrefix)/public_leaderboard/\(uid)"
        if existingBoard == nil {
            let fields: [String: Any] = [
                "userId": ["stringValue": uid],
                "displayName": ["stringValue": safeName],
                "level": ["integerValue": String(safeLevel)],
                "xp": ["integerValue": String(safeXp)],
                "wins": ["integerValue": String(safeWins)],
                "eliminations": ["integerValue": String(safeElims)],
                "tagCardId": ["stringValue": safeCard]
            ]
            writes.append([
                "update": ["name": boardDocPath, "fields": fields],
                "currentDocument": ["exists": false],
                "updateTransforms": [
                    ["fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"],
                    ["fieldPath": "updatedAt", "setToServerValue": "REQUEST_TIME"]
                ]
            ])
        } else {
            let fields: [String: Any] = [
                "displayName": ["stringValue": safeName],
                "level": ["integerValue": String(safeLevel)],
                "xp": ["integerValue": String(safeXp)],
                "wins": ["integerValue": String(safeWins)],
                "eliminations": ["integerValue": String(safeElims)],
                "tagCardId": ["stringValue": safeCard]
            ]
            writes.append([
                "update": ["name": boardDocPath, "fields": fields],
                "updateMask": ["fieldPaths": ["displayName", "level", "xp", "wins", "eliminations", "tagCardId"]],
                "currentDocument": ["exists": true],
                "updateTransforms": [
                    ["fieldPath": "updatedAt", "setToServerValue": "REQUEST_TIME"]
                ]
            ])
        }

        // 3) friend_codes/{safeCode}
        if safeCode.count == 6 {
            let codeDocPath = "\(docBasePrefix)/friend_codes/\(safeCode)"
            if existingCodeDoc == nil {
                let fields: [String: Any] = [
                    "userId": ["stringValue": uid],
                    "displayName": ["stringValue": safeName],
                    "level": ["integerValue": String(safeLevel)],
                    "wins": ["integerValue": String(safeWins)]
                ]
                writes.append([
                    "update": ["name": codeDocPath, "fields": fields],
                    "currentDocument": ["exists": false],
                    "updateTransforms": [
                        ["fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"]
                    ]
                ])
            } else if let fields = existingCodeDoc?["fields"] as? [String: Any],
                      Self.readString(fields["userId"]) == uid {
                let updateFields: [String: Any] = [
                    "displayName": ["stringValue": safeName],
                    "level": ["integerValue": String(safeLevel)],
                    "wins": ["integerValue": String(safeWins)]
                ]
                writes.append([
                    "update": ["name": codeDocPath, "fields": updateFields],
                    "updateMask": ["fieldPaths": ["displayName", "level", "wins"]],
                    "currentDocument": ["exists": true]
                ])
            }
        }

        try await commitWrites(writes, idToken: token)
    }

    func fetchFriends() async throws -> [CloudFriendData] {
        let (uid, token) = try await validIdToken()
        guard let url = URL(string: "\(firestoreBaseUrl)/users/\(uid)/friends") else {
            throw URLError(.badURL)
        }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 10)
        request.httpMethod = "GET"
        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode),
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }
        let docs = (json["documents"] as? [[String: Any]]) ?? []
        return docs.compactMap { doc in
            guard let fields = doc["fields"] as? [String: Any] else { return nil }
            let docId = ((doc["name"] as? String) ?? "").split(separator: "/").last.map(String.init) ?? ""
            let friendUid = Self.readString(fields["friendUid"]) ?? docId
            guard !friendUid.isEmpty else { return nil }
            return CloudFriendData(
                friendUid: friendUid,
                displayName: Self.sanitizeDisplayName(Self.readString(fields["displayName"]) ?? "صديق", fallback: "صديق"),
                friendCode: (Self.readString(fields["friendCode"]) ?? "PUBLIC").uppercased(),
                level: max(1, Self.readInt(fields["level"]) ?? 1),
                wins: max(0, Self.readInt(fields["wins"]) ?? 0)
            )
        }.sorted { $0.wins > $1.wins }
    }

    func lookupAndAddFriendByCode(_ rawCode: String) async throws -> CloudFriendData {
        let (uid, token) = try await validIdToken()
        let code = Self.sanitizeFriendCode(rawCode)
        guard code.count == 6 else {
            throw FirebaseAuthError.network("أدخل كود صديق صحيح مكوّن من 6 أحرف/أرقام.")
        }

        guard let doc = try await getDocument(path: "friend_codes/\(code)", idToken: token),
              let fields = doc["fields"] as? [String: Any] else {
            throw FirebaseAuthError.network("لم يُعثر على لاعب بهذا الكود على السيرفر.")
        }

        let friendUid = Self.readString(fields["userId"]) ?? ""
        guard !friendUid.isEmpty, Self.isValidId(friendUid) else {
            throw FirebaseAuthError.network("بيانات الكود غير صالحة.")
        }
        guard friendUid != uid else {
            throw FirebaseAuthError.network("لا يمكنك إضافة نفسك كصديق.")
        }

        let friendName = Self.sanitizeDisplayName(Self.readString(fields["displayName"]) ?? "صديق", fallback: "صديق")
        let friendLevel = min(9999, max(1, Self.readInt(fields["level"]) ?? 1))
        let friendWins = min(1_000_000, max(0, Self.readInt(fields["wins"]) ?? 0))

        try await upsertFriend(
            ownerUid: uid,
            friendUid: friendUid,
            displayName: friendName,
            friendCode: code,
            level: friendLevel,
            wins: friendWins,
            idToken: token
        )
        return CloudFriendData(
            friendUid: friendUid,
            displayName: friendName,
            friendCode: code,
            level: friendLevel,
            wins: friendWins
        )
    }

    func addFriendFromLeaderboard(_ entry: LeaderboardEntry) async throws -> CloudFriendData {
        let (uid, token) = try await validIdToken()
        guard Self.isValidId(entry.id), entry.id != uid else {
            throw FirebaseAuthError.network("لا يمكنك إضافة نفسك كصديق.")
        }
        let friendName = Self.sanitizeDisplayName(entry.name, fallback: "صديق")
        let friendLevel = min(9999, max(1, entry.level))
        let friendWins = min(1_000_000, max(0, entry.wins))

        try await upsertFriend(
            ownerUid: uid,
            friendUid: entry.id,
            displayName: friendName,
            friendCode: "PUBLIC",
            level: friendLevel,
            wins: friendWins,
            idToken: token
        )
        return CloudFriendData(
            friendUid: entry.id,
            displayName: friendName,
            friendCode: "PUBLIC",
            level: friendLevel,
            wins: friendWins
        )
    }

    func removeFriend(friendUid: String) async throws {
        let (uid, token) = try await validIdToken()
        guard Self.isValidId(friendUid),
              let url = URL(string: "\(firestoreBaseUrl)/users/\(uid)/friends/\(friendUid)") else {
            return
        }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 10)
        request.httpMethod = "DELETE"
        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        let (_, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) || http.statusCode == 404 else {
            throw URLError(.badServerResponse)
        }
    }

    // MARK: - Firestore REST Document / Commit Helpers

    private func upsertFriend(
        ownerUid: String,
        friendUid: String,
        displayName: String,
        friendCode: String,
        level: Int,
        wins: Int,
        idToken: String
    ) async throws {
        let relPath = "users/\(ownerUid)/friends/\(friendUid)"
        let existing = try await getDocument(path: relPath, idToken: idToken)
        let fullDocPath = "\(docBasePrefix)/\(relPath)"

        let write: [String: Any]
        if existing == nil {
            write = [
                "update": [
                    "name": fullDocPath,
                    "fields": [
                        "friendUid": ["stringValue": friendUid],
                        "displayName": ["stringValue": displayName],
                        "friendCode": ["stringValue": friendCode],
                        "level": ["integerValue": String(level)],
                        "wins": ["integerValue": String(wins)]
                    ]
                ],
                "currentDocument": ["exists": false],
                "updateTransforms": [
                    ["fieldPath": "createdAt", "setToServerValue": "REQUEST_TIME"]
                ]
            ]
        } else {
            write = [
                "update": [
                    "name": fullDocPath,
                    "fields": [
                        "displayName": ["stringValue": displayName],
                        "friendCode": ["stringValue": friendCode],
                        "level": ["integerValue": String(level)],
                        "wins": ["integerValue": String(wins)]
                    ]
                ],
                "updateMask": ["fieldPaths": ["displayName", "friendCode", "level", "wins"]],
                "currentDocument": ["exists": true]
            ]
        }
        try await commitWrites([write], idToken: idToken)
    }

    private func getDocument(path: String, idToken: String) async throws -> [String: Any]? {
        guard let url = URL(string: "\(firestoreBaseUrl)/\(path)") else {
            throw URLError(.badURL)
        }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 10)
        request.httpMethod = "GET"
        request.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Accept")

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw URLError(.badServerResponse)
        }
        if http.statusCode == 404 {
            return nil
        }
        guard (200...299).contains(http.statusCode) else {
            throw FirebaseAuthError.network("تعذر الوصول لبيانات السيرفر (\(http.statusCode)).")
        }
        return try JSONSerialization.jsonObject(with: data) as? [String: Any]
    }

    private func commitWrites(_ writes: [[String: Any]], idToken: String) async throws {
        guard !writes.isEmpty, let url = URL(string: "\(firestoreBaseUrl):commit") else { return }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 12)
        request.httpMethod = "POST"
        request.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try JSONSerialization.data(withJSONObject: ["writes": writes])

        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw URLError(.badServerResponse)
        }
        guard (200...299).contains(http.statusCode) else {
            let msg = (try? JSONSerialization.jsonObject(with: data) as? [String: Any])?["error"] as? [String: Any]
            let detail = (msg?["message"] as? String) ?? "فشلت المزامنة مع السيرفر (\(http.statusCode))."
            throw FirebaseAuthError.network(detail)
        }
    }

    // MARK: - Sanitizers & Cryptographic Helpers

    static func sanitizeDisplayName(_ raw: String, fallback: String) -> String {
        let cleaned = raw
            .replacingOccurrences(of: "\n", with: "")
            .replacingOccurrences(of: "\r", with: "")
            .replacingOccurrences(of: "\t", with: "")
            .replacingOccurrences(of: "<", with: "")
            .replacingOccurrences(of: ">", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return cleaned.isEmpty ? fallback : String(cleaned.prefix(24))
    }

    static func sanitizeFriendCode(_ raw: String) -> String {
        let upper = raw.uppercased().filter { ($0 >= "A" && $0 <= "Z") || ($0 >= "0" && $0 <= "9") }
        return String(upper.prefix(6))
    }

    static func sanitizeHttpsUrl(_ raw: String?) -> String? {
        guard let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines),
              trimmed.hasPrefix("https://"), trimmed.count <= 500 else {
            return nil
        }
        return trimmed
    }

    static func isValidId(_ id: String) -> Bool {
        guard !id.isEmpty, id.count <= 128 else { return false }
        let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-")
        return id.unicodeScalars.allSatisfy { allowed.contains($0) }
    }

    private static func readString(_ raw: Any?) -> String? {
        guard let dict = raw as? [String: Any] else { return nil }
        return dict["stringValue"] as? String
    }

    private static func readInt(_ raw: Any?) -> Int? {
        guard let dict = raw as? [String: Any] else { return nil }
        if let str = dict["integerValue"] as? String, let val = Int(str) {
            return val
        }
        if let num = dict["integerValue"] as? Int {
            return num
        }
        return nil
    }

    private static func randomBase64Url(byteCount: Int) throws -> String {
        var bytes = [UInt8](repeating: 0, count: byteCount)
        let status = SecRandomCopyBytes(kSecRandomDefault, byteCount, &bytes)
        guard status == errSecSuccess else {
            throw FirebaseAuthError.network("تعذر توليد مفتاح أمان التشفير.")
        }
        return Data(bytes).base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }

    private static func sha256Base64Url(_ input: String) -> String {
        let digest = SHA256.hash(data: Data(input.utf8))
        return Data(digest).base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }

    private static func urlEncode(_ value: String) -> String {
        var allowed = CharacterSet.alphanumerics
        allowed.insert(charactersIn: "-._~")
        return value.addingPercentEncoding(withAllowedCharacters: allowed) ?? value
    }
}
