import Foundation

/// Settings shared between the main app (which shows the toggle) and the
/// Message Filter Extension (which iOS runs in its own sandboxed process when
/// an SMS arrives from a sender that is NOT in Contacts). Stored in the App
/// Group's UserDefaults so the extension can read them with no network.
enum MessageFilterSettings {
    private static let defaults = UserDefaults(suiteName: SharedDirectoryStore.appGroupId)
    private static let filterUnknownKey = "messageFilter.filterUnknown"

    /// Master switch: hide SMS from senders not in Contacts. Default ON.
    /// When OFF the extension lets everything through untouched.
    static var filterUnknown: Bool {
        get { defaults?.object(forKey: filterUnknownKey) as? Bool ?? true }
        set { defaults?.set(newValue, forKey: filterUnknownKey) }
    }

    // MARK: Brandname senders
    //
    // Brandname senders ("Vietcombank", "VIETTEL", "MoMo"...) are letters,
    // not phone numbers -- this is where bank OTP codes come from.

    enum BrandnameMode: String, CaseIterable, Identifiable {
        case all       // every brandname gets through (default: never lose an OTP)
        case selected  // only brandnames in `allowedBrandnames`
        case none      // brandnames are junked like any unknown number
        var id: String { rawValue }
    }

    private static let brandnameModeKey = "messageFilter.brandnameMode"
    private static let allowedBrandnamesKey = "messageFilter.allowedBrandnames"
    private static let customBrandnamesKey = "messageFilter.customBrandnames"

    static var brandnameMode: BrandnameMode {
        get { (defaults?.string(forKey: brandnameModeKey)).flatMap(BrandnameMode.init(rawValue:)) ?? .all }
        set { defaults?.set(newValue.rawValue, forKey: brandnameModeKey) }
    }

    /// Names as the user picked them (display form); matched via `normalize`.
    static var allowedBrandnames: [String] {
        get { defaults?.stringArray(forKey: allowedBrandnamesKey) ?? [] }
        set { defaults?.set(newValue, forKey: allowedBrandnamesKey) }
    }

    /// Names the user typed in themselves (shown alongside the presets).
    static var customBrandnames: [String] {
        get { defaults?.stringArray(forKey: customBrandnamesKey) ?? [] }
        set { defaults?.set(newValue, forKey: customBrandnamesKey) }
    }

    /// Common Vietnamese sender IDs. Best-effort spellings -- the real ID is
    /// whatever Messages shows as the sender; matching ignores case, spaces,
    /// dashes and diacritics, and the user can add any name not listed.
    static let presetBrandnames: [(group: String, names: [String])] = [
        ("Ngân hàng", ["Vietcombank", "VietinBank", "BIDV", "Agribank", "Techcombank", "MBBank",
                        "ACB", "VPBank", "TPBank", "Sacombank", "HDBank", "SHB", "VIB", "MSB",
                        "OCB", "SeABank", "LPBank", "Eximbank", "NamABank", "BacABank", "Cake"]),
        ("Ví & thanh toán", ["MoMo", "ZaloPay", "VNPAY", "ShopeePay", "ViettelMoney", "VNPTMoney"]),
        ("Nhà mạng", ["Viettel", "VinaPhone", "MobiFone", "Vietnamobile"]),
        ("Dịch vụ & cơ quan", ["Grab", "Shopee", "Lazada", "Zalo", "Google", "Apple",
                               "VNeID", "BHXH", "EVN", "GHN", "GHTK"]),
    ]

    /// "Viet-combank " / "VIETCOMBANK" / "Vietcombank" -> "VIETCOMBANK".
    static func normalize(_ name: String) -> String {
        name.replacingOccurrences(of: "đ", with: "d").replacingOccurrences(of: "Đ", with: "D")
            .folding(options: [.caseInsensitive, .diacriticInsensitive], locale: nil)
            .uppercased()
            .filter { $0.isLetter || $0.isNumber }
    }

    static func isAllowedBrandname(_ sender: String) -> Bool {
        switch brandnameMode {
        case .all: return true
        case .none: return false
        case .selected:
            let key = normalize(sender)
            return allowedBrandnames.contains { normalize($0) == key }
        }
    }

    /// True when the sender ID contains any letter, i.e. an alphanumeric
    /// brandname rather than a phone number / short code.
    static func isBrandname(_ sender: String) -> Bool {
        sender.unicodeScalars.contains { CharacterSet.letters.contains($0) }
    }
}

/// Incoming-call switch, shared with the Call Directory Extension. ON = the
/// extension hands iOS the synced list (caller-ID labels + opt-in blocked
/// numbers). OFF = it hands iOS an EMPTY list, so every call rings exactly
/// as stock iOS would. Default OFF.
enum CallFilterSettings {
    private static let defaults = UserDefaults(suiteName: SharedDirectoryStore.appGroupId)
    private static let enabledKey = "callFilter.enabled"

    static var enabled: Bool {
        get { defaults?.object(forKey: enabledKey) as? Bool ?? false }
        set { defaults?.set(newValue, forKey: enabledKey) }
    }
}

/// Last decision the Message Filter Extension made -- written by the
/// extension, shown in the app, purely so the owner can tell whether iOS is
/// actually invoking the filter (iMessage never reaches it, for example).
/// The extension's sandbox may forbid writing; then nothing is recorded.
enum MessageFilterDiagnostics {
    private static let defaults = UserDefaults(suiteName: SharedDirectoryStore.appGroupId)
    private static let key = "messageFilter.lastDecision"

    static func record(sender: String, decision: String) {
        let f = DateFormatter(); f.dateFormat = "HH:mm:ss dd/MM"
        defaults?.set("\(f.string(from: Date())) · \(sender.isEmpty ? "(không rõ)" : sender) → \(decision)", forKey: key)
    }

    static var last: String? { defaults?.string(forKey: key) }
}
