import SwiftUI
import Shared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosEntryKt.MainViewController()
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

private func crashFileURL() -> URL? {
    FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first?
        .appendingPathComponent("last_crash.txt")
}

struct ContentView: View {
    @State private var report: String? = {
        guard let url = crashFileURL(), let text = try? String(contentsOf: url, encoding: .utf8), !text.isEmpty else { return nil }
        return text
    }()

    var body: some View {
        if let text = report {
            VStack(alignment: .leading, spacing: 12) {
                Text("Önceki çalışmada hata oluştu").font(.headline)
                ScrollView { Text(text).font(.system(size: 11, design: .monospaced)).textSelection(.enabled) }
                HStack {
                    Button("Kopyala") { UIPasteboard.general.string = text }
                    Spacer()
                    Button("Sil ve uygulamayı aç") {
                        if let url = crashFileURL() { try? FileManager.default.removeItem(at: url) }
                        report = nil
                    }
                }
            }
            .padding()
        } else {
            ComposeView().ignoresSafeArea(edges: .all)
        }
    }
}
