import Combine
import Foundation

@MainActor
final class AddTaskViewModel: ObservableObject {
    @Published var taskText = ""
    @Published var isLoading = false
    @Published var errorMessage: String?

    private let repository: TaskRepository

    init(repository: TaskRepository) {
        self.repository = repository
    }

    func save() async -> Bool {
        let title = taskText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty else { return false }

        isLoading = true
        defer { isLoading = false }

        let task = TodoTask(
            id: UUID().uuidString,
            userId: "local-user",
            title: title,
            notes: "",
            status: .open,
            scheduledStart: nil,
            scheduledEnd: nil,
            estimatedMinutes: 45,
            priority: .medium,
            locationText: "",
            placeId: nil,
            coordinates: nil,
            aiReason: "",
            aiConfidence: 0,
            createdAt: Date(),
            updatedAt: Date()
        )

        do {
            try await repository.save(task)
            reset()
            return true
        } catch {
            errorMessage = "Could not save this task."
            return false
        }
    }

    private func reset() {
        taskText = ""
    }
}
