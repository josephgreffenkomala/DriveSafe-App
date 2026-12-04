import SwiftUI
import DriveSafeShared

@main
struct DriveSafeApp: App {
    var body: some Scene {
        WindowGroup { DriveSafeView().ignoresSafeArea() }
    }
}

private struct DriveSafeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
