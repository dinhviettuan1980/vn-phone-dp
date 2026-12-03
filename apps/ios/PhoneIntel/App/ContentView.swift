import SwiftUI

struct ContentView: View {
    @StateObject private var sync = SyncService()
    @State private var showingSettings = false
    @State private var filterUnknownSMS = MessageFilterSettings.filterUnknown
    @State private var lastFilterDecision: String?
    @State private var brandnameSummary = BrandnameSettingsView.summary()
    @State private var callFilterEnabled = CallFilterSettings.enabled
    @State private var callFilterError: String?

    private var lastSyncedText: String {
        guard let date = sync.lastSyncedAt else { return "Chưa đồng bộ lần nào" }
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        formatter.timeStyle = .short
        formatter.locale = Locale(identifier: "vi_VN")
        return formatter.string(from: date)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Tra Số VN")
                            .font(.largeTitle.bold())
                        Text("Hiện tên tổ chức khi có cuộc gọi đến từ số đã biết (ngân hàng, fintech...).")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text("Lần đồng bộ gần nhất")
                            Spacer()
                            Text(lastSyncedText)
                                .foregroundStyle(.secondary)
                        }
                        if let count = sync.lastEntryCount {
                            HStack {
                                Text("Số điện thoại đã nạp")
                                Spacer()
                                Text("\(count)")
                                    .foregroundStyle(.secondary)
                            }
                        }
                        if let error = sync.lastError {
                            Text(error)
                                .foregroundStyle(.red)
                                .font(.footnote)
                        }
                    }
                    .padding()
                    .background(Color(.secondarySystemBackground))
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                    Button {
                        Task { await sync.sync() }
                    } label: {
                        HStack {
                            if sync.isSyncing {
                                ProgressView()
                            }
                            Text(sync.isSyncing ? "Đang đồng bộ…" : "Đồng bộ dữ liệu ngay")
                        }
                        .frame(maxWidth: .infinity)
                        .padding()
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(sync.isSyncing)

                    NavigationLink {
                        DirectoryListView()
                    } label: {
                        HStack {
                            Text("Xem danh sách số đã nạp")
                            Spacer()
                            if let count = sync.lastEntryCount {
                                Text("\(count)")
                                    .foregroundStyle(.secondary)
                            }
                            Image(systemName: "chevron.right")
                        }
                        .padding()
                    }
                    .buttonStyle(.bordered)
                    .frame(maxWidth: .infinity)
                    .disabled(sync.lastEntryCount == nil)

                    Button {
                        showingSettings = true
                    } label: {
                        HStack {
                            Text("Tắt thông báo theo số")
                            Spacer()
                            Image(systemName: "chevron.right")
                        }
                        .padding()
                    }
                    .buttonStyle(.bordered)
                    .frame(maxWidth: .infinity)

                    VStack(alignment: .leading, spacing: 8) {
                        Text("Bật nhận diện cuộc gọi")
                            .font(.headline)
                        Text("1. Mở app **Cài đặt** (Settings)")
                        Text("2. Vào **Ứng dụng** → **Điện thoại** → **Chặn cuộc gọi & Nhận diện**")
                        Text("3. Bật công tắc **Tra Số VN**")
                        Text("Chỉ cần bật một lần. Sau đó mỗi lần đồng bộ trong app này sẽ tự cập nhật danh sách.")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    .padding()
                    .background(Color(.secondarySystemBackground))
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                    VStack(alignment: .leading, spacing: 10) {
                        Text("Số lạ (không có trong Danh bạ)")
                            .font(.headline)

                        Toggle(isOn: $filterUnknownSMS) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Lờ tin nhắn từ số lạ")
                                Text("SMS từ số lạ vào mục Rác, không thông báo.")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .onChange(of: filterUnknownSMS) { MessageFilterSettings.filterUnknown = $0 }

                        NavigationLink {
                            BrandnameSettingsView { brandnameSummary = BrandnameSettingsView.summary() }
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Tin brandname (OTP, ngân hàng...)")
                                        .foregroundStyle(.primary)
                                    Text(brandnameSummary)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .disabled(!filterUnknownSMS)

                        Text("Cần bật một lần: **Cài đặt → Ứng dụng → Tin nhắn → Không xác định & Spam → Lọc SMS → Tra Số VN**. Muốn lờ cả iMessage lạ thì bật thêm **Lọc người gửi không xác định** ở cùng màn đó.")
                            .font(.footnote)
                            .foregroundStyle(.secondary)

                        Text("Lần lọc gần nhất: \(lastFilterDecision ?? "chưa có — bộ lọc chưa được iOS gọi lần nào")")
                            .font(.caption.monospaced())
                            .foregroundStyle(.secondary)
                            .onAppear { lastFilterDecision = MessageFilterDiagnostics.last }
                            .onReceive(NotificationCenter.default.publisher(for: UIApplication.willEnterForegroundNotification)) { _ in
                                lastFilterDecision = MessageFilterDiagnostics.last
                            }

                        Divider()

                        Toggle(isOn: $callFilterEnabled) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Nhận diện / chặn cuộc gọi theo danh sách")
                                Text(callFilterEnabled
                                     ? "Đang dùng danh sách số đã đồng bộ: hiện tên tổ chức, chặn số lừa đảo nếu đã bật."
                                     : "Tắt: danh sách rỗng, mọi cuộc gọi đổ chuông như iPhone bình thường.")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .onChange(of: callFilterEnabled) { newValue in
                            CallFilterSettings.enabled = newValue
                            Task {
                                do { try await sync.reloadExtension(); callFilterError = nil }
                                catch { callFilterError = "Chưa nạp lại được. Kiểm tra đã bật Tra Số VN trong Cài đặt → Ứng dụng → Điện thoại → Chặn cuộc gọi & Nhận diện." }
                            }
                        }
                        if let callFilterError {
                            Text(callFilterError).font(.footnote).foregroundStyle(.red)
                        }
                    }
                    .padding()
                    .background(Color(.secondarySystemBackground))
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .padding()
            }
            .navigationBarHidden(true)
        }
        .sheet(isPresented: $showingSettings) {
            SettingsView()
        }
        .task {
            await sync.sync()
        }
    }
}

/// Browses the caller-ID entries already synced to this phone (read from the
/// App Group snapshot, so it works offline). The full collected database,
/// including hotlines that aren't pushed to iOS, is on the web "Danh sách" tab.
struct DirectoryListView: View {
    @State private var entries: [DirectoryEntry] = []
    @State private var query = ""

    private var filtered: [DirectoryEntry] {
        let q = query.trimmingCharacters(in: .whitespaces)
        guard !q.isEmpty else { return entries }
        let digits = q.filter(\.isNumber)
        return entries.filter { e in
            e.label.localizedCaseInsensitiveContains(q)
                || (!digits.isEmpty && (e.phoneDigits.contains(digits) || Self.display(e.phoneDigits).contains(digits)))
        }
    }

    /// "84336128333" -> "0336128333" (how Vietnamese users read numbers).
    static func display(_ digits: String) -> String {
        digits.hasPrefix("84") ? "0" + digits.dropFirst(2) : digits
    }

    var body: some View {
        List {
            if entries.isEmpty {
                Text("Chưa có dữ liệu. Quay lại và bấm \"Đồng bộ dữ liệu ngay\".")
                    .foregroundStyle(.secondary)
            }
            ForEach(filtered) { entry in
                VStack(alignment: .leading, spacing: 2) {
                    Text(Self.display(entry.phoneDigits))
                        .font(.body.monospacedDigit().bold())
                    Text(entry.label)
                        .font(.subheadline)
                        .foregroundStyle(entry.label.hasPrefix("⚠️") ? .red : .secondary)
                }
                .contextMenu {
                    Button("Sao chép số") { UIPasteboard.general.string = Self.display(entry.phoneDigits) }
                }
            }
        }
        .navigationTitle("Danh sách (\(filtered.count))")
        .navigationBarTitleDisplayMode(.inline)
        .searchable(text: $query, prompt: "Tìm theo số hoặc tên")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Link(destination: URL(string: "https://vn-phone.tuandv.id.vn/#list")!) {
                    Image(systemName: "globe")
                }
            }
        }
        .onAppear {
            entries = (SharedDirectoryStore.load()?.entries ?? [])
                .sorted { $0.label.localizedCompare($1.label) == .orderedAscending }
        }
    }
}

#Preview {
    ContentView()
}
