import IdentityLookup

/// iOS only calls this extension for SMS/MMS whose sender is NOT in the
/// user's Contacts (and that the user hasn't replied to). So every query
/// here is by definition "tin nhắn từ số lạ".
///
/// Returning `.junk` moves the message into Messages' "Junk" folder: no
/// notification, no badge, not shown in the main conversation list. The
/// message is not deleted -- it can still be found under Bộ lọc → Rác.
///
/// iMessage is never routed through this extension (Apple's rule); for that,
/// use the system toggle Settings → Messages → "Lọc người gửi không xác định".
final class MessageFilterHandler: ILMessageFilterExtension {}

extension MessageFilterHandler: ILMessageFilterQueryHandling {
    func handle(_ queryRequest: ILMessageFilterQueryRequest,
                context: ILMessageFilterExtensionContext,
                completion: @escaping (ILMessageFilterQueryResponse) -> Void) {
        let response = ILMessageFilterQueryResponse()
        let sender = queryRequest.sender ?? ""
        response.action = Self.action(forSender: sender)
        let decision: String
        switch response.action {
        case .junk: decision = "Rác"
        case .allow: decision = "Cho qua"
        case .none: decision = "Không lọc (đang tắt)"
        default: decision = "Khác (\(response.action.rawValue))"
        }
        MessageFilterDiagnostics.record(sender: sender, decision: decision)
        completion(response)
    }

    static func action(forSender sender: String) -> ILMessageFilterAction {
        guard MessageFilterSettings.filterUnknown else { return .none }
        if MessageFilterSettings.isBrandname(sender) {
            return MessageFilterSettings.isAllowedBrandname(sender) ? .allow : .junk
        }
        return .junk
    }
}
