import Combine
import Foundation

@MainActor
final class ProfileViewModel: ObservableObject {
    @Published private(set) var displayName = "User"
    @Published private(set) var email: String?
    @Published private(set) var activeTasks = 0
    @Published private(set) var completedTasks = 0
    @Published private(set) var completedPercentage = 0
    @Published private(set) var completedTaskList: [TodoTask] = []
    @Published var errorMessage: String?

    private let repository: TaskRepository
    private let authenticationService: AuthenticationServicing
    private let onSessionChanged: () -> Void

    init(
        repository: TaskRepository,
        authenticationService: AuthenticationServicing,
        onSessionChanged: @escaping () -> Void = {}
    ) {
        self.repository = repository
        self.authenticationService = authenticationService
        self.onSessionChanged = onSessionChanged
        applySession()
    }

    func load() async {
        applySession()

        do {
            let tasks = try await repository.loadTasks()
            let active = tasks.filter { $0.status == .open }
            let completed = tasks
                .filter { $0.status == .done }
                .sorted { $0.updatedAt > $1.updatedAt }
            let total = active.count + completed.count

            activeTasks = active.count
            completedTasks = completed.count
            completedTaskList = completed
            completedPercentage = total == 0 ? 0 : Int((Double(completed.count) / Double(total) * 100).rounded())
        } catch {
            errorMessage = "Could not load profile statistics."
        }
    }

    func signOut() {
        do {
            try authenticationService.signOut()
            applySession()
            onSessionChanged()
        } catch {
            errorMessage = "Could not sign out."
        }
    }

    private func applySession() {
        let session = authenticationService.currentSession
        displayName = session?.displayName?.nilIfBlank
            ?? session?.email?.split(separator: "@").first.map(String.init)
            ?? "User"
        email = session?.email
    }
}

private extension String {
    var nilIfBlank: String? {
        trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? nil : self
    }
}
