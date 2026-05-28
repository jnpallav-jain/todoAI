import Combine
import Foundation
import UIKit

@MainActor
final class LoginViewModel: ObservableObject {
    @Published var email = ""
    @Published var password = ""
    @Published private(set) var isLoading = false
    @Published var errorMessage: String?

    private let authenticationService: AuthenticationServicing
    private let onSessionChanged: () -> Void

    init(authenticationService: AuthenticationServicing, onSessionChanged: @escaping () -> Void) {
        self.authenticationService = authenticationService
        self.onSessionChanged = onSessionChanged
    }

    var canSignIn: Bool {
        !email.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            && !password.isEmpty
            && !isLoading
    }

    func signIn() async {
        let trimmedEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedEmail.isEmpty, !password.isEmpty else { return }
        await runSignIn(email: trimmedEmail, password: password)
    }

    func signInWithGoogle(presenting viewController: UIViewController) async {
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        do {
            try await authenticationService.signInWithGoogle(presenting: viewController)
            onSessionChanged()
        } catch {
            errorMessage = error.localizedDescription.isEmpty
                ? "Could not sign in with Google."
                : error.localizedDescription
        }
    }

    private func runSignIn(email: String, password: String) async {
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        do {
            try await authenticationService.signIn(email: email, password: password)
            onSessionChanged()
        } catch {
            errorMessage = error.localizedDescription.isEmpty
                ? "Could not sign in."
                : error.localizedDescription
        }
    }
}
