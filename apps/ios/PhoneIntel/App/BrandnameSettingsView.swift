import SwiftUI

/// Pick which brandname senders still get through the unknown-sender SMS
/// filter. Edits are local until "Lưu" -- then written to the App Group,
/// where the Message Filter Extension reads them on the next incoming SMS.
struct BrandnameSettingsView: View {
    typealias Mode = MessageFilterSettings.BrandnameMode

    var onSaved: () -> Void = {}

    @Environment(\.dismiss) private var dismiss
    @State private var mode = MessageFilterSettings.brandnameMode
    @State private var allowed = Set(MessageFilterSettings.allowedBrandnames.map(MessageFilterSettings.normalize))
    @State private var custom = MessageFilterSettings.customBrandnames
    @State private var newName = ""
    @State private var query = ""

    static func summary() -> String {
        switch MessageFilterSettings.brandnameMode {
        case .all: return "Nhận tất cả brandname"
        case .none: return "Không nhận brandname nào"
        case .selected:
            let n = MessageFilterSettings.allowedBrandnames.count
            return n == 0 ? "Chỉ brandname đã chọn (chưa chọn cái nào)" : "Chỉ nhận \(n) brandname đã chọn"
        }
    }

    private static func label(_ mode: Mode) -> String {
        switch mode {
        case .all: return "Tất cả"
        case .selected: return "Đã chọn"
        case .none: return "Không"
        }
    }

    private func matches(_ name: String) -> Bool {
        let q = query.trimmingCharacters(in: .whitespaces)
        return q.isEmpty || MessageFilterSettings.normalize(name).contains(MessageFilterSettings.normalize(q))
    }

    private func binding(for name: String) -> Binding<Bool> {
        let key = MessageFilterSettings.normalize(name)
        return Binding(
            get: { allowed.contains(key) },
            set: { on in if on { allowed.insert(key) } else { allowed.remove(key) } }
        )
    }

    /// Every name shown in the list (presets + custom), deduped by normalized key.
    private var allNames: [String] {
        var seen = Set<String>(), out: [String] = []
        for name in MessageFilterSettings.presetBrandnames.flatMap(\.names) + custom
        where seen.insert(MessageFilterSettings.normalize(name)).inserted { out.append(name) }
        return out
    }

    private func addCustom() {
        let name = newName.trimmingCharacters(in: .whitespacesAndNewlines)
        let key = MessageFilterSettings.normalize(name)
        guard !key.isEmpty else { return }
        if !allNames.contains(where: { MessageFilterSettings.normalize($0) == key }) {
            custom.append(name)
        }
        allowed.insert(key)
        newName = ""
    }

    private func save() {
        MessageFilterSettings.brandnameMode = mode
        MessageFilterSettings.customBrandnames = custom
        MessageFilterSettings.allowedBrandnames = allNames.filter { allowed.contains(MessageFilterSettings.normalize($0)) }
        onSaved()
        dismiss()
    }

    var body: some View {
        List {
            Section {
                Picker("Chế độ", selection: $mode) {
                    ForEach(Mode.allCases) { Text(Self.label($0)).tag($0) }
                }
                .pickerStyle(.segmented)
            } footer: {
                switch mode {
                case .all: Text("Mọi tin từ brandname (tên chữ, không phải số) đều đến và có thông báo.")
                case .none: Text("Tin brandname cũng vào Rác như số lạ — kể cả OTP ngân hàng.")
                case .selected: Text("Chỉ brandname được tick bên dưới mới đến. Brandname khác vào Rác. Tên phải khớp với tên người gửi hiện trong app Tin nhắn (không phân biệt hoa/thường, dấu cách, gạch ngang).")
                }
            }

            if mode == .selected {
                Section("Thêm brandname khác") {
                    HStack {
                        TextField("VD: CGV, Highlands", text: $newName)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .onSubmit(addCustom)
                        Button("Thêm", action: addCustom)
                            .disabled(MessageFilterSettings.normalize(newName).isEmpty)
                    }
                }

                if !custom.isEmpty {
                    Section("Tự thêm") {
                        ForEach(custom.filter(matches), id: \.self) { name in
                            Toggle(name, isOn: binding(for: name))
                        }
                        .onDelete { offsets in
                            let shown = custom.filter(matches)
                            for i in offsets {
                                allowed.remove(MessageFilterSettings.normalize(shown[i]))
                                custom.removeAll { $0 == shown[i] }
                            }
                        }
                    }
                }

                ForEach(MessageFilterSettings.presetBrandnames, id: \.group) { group in
                    let names = group.names.filter(matches)
                    if !names.isEmpty {
                        Section(group.group) {
                            ForEach(names, id: \.self) { name in
                                Toggle(name, isOn: binding(for: name))
                            }
                        }
                    }
                }
            }
        }
        .navigationTitle("Tin brandname")
        .navigationBarTitleDisplayMode(.inline)
        .searchable(text: $query, prompt: "Tìm brandname")
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("Lưu", action: save).bold()
            }
        }
    }
}

#Preview {
    NavigationStack { BrandnameSettingsView() }
}
