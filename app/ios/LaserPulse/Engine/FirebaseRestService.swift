import Foundation

// MARK: - Public Global Leaderboard Service (Read-Only, Zero Login, Zero API Keys)

final class FirebaseRestService {
    static let shared = FirebaseRestService()

    private let projectId = "gen-lang-client-0207534073"
    private let databaseId = "ai-studio-android-b62e26fe-5943-4ff3-947f-62c6db224f2a"

    private var docBasePrefix: String {
        "projects/\(projectId)/databases/\(databaseId)/documents"
    }

    private var firestoreBaseUrl: String {
        "https://firestore.googleapis.com/v1/\(docBasePrefix)"
    }

    // Read-only fetch of public non-PII leaderboard scores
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
        if let num = dict["integerValue"] as? NSNumber {
            return num.intValue
        }
        return nil
    }
}
