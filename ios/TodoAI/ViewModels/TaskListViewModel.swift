import Combine
import Foundation

@MainActor
final class TaskListViewModel: ObservableObject {
    @Published private(set) var sections: [TaskSection] = []
    @Published private(set) var isLoading = false
    @Published var errorMessage: String?

    private let repository: TaskRepository
    private let calendarService: CalendarService

    init(repository: TaskRepository, calendarService: CalendarService) {
        self.repository = repository
        self.calendarService = calendarService
    }

    func load() async {
        isLoading = true
        defer { isLoading = false }

        do {
            let tasks = try await repository.loadTasks()
            sections = tasks.groupedForTaskList()
        } catch {
            errorMessage = "Could not load tasks."
        }
    }

    func complete(_ task: TodoTask) async {
        do {
            try await repository.updateStatus(taskId: task.id, status: .done)
            await load()
        } catch {
            errorMessage = "Could not update the task."
        }
    }

    func addToCalendar(_ task: TodoTask) async {
        do {
            try await calendarService.createEvent(for: task)
        } catch {
            errorMessage = "Could not add this task to Calendar."
        }
    }

    func delete(_ task: TodoTask) async {
        do {
            try await repository.delete(task)
            await load()
        } catch {
            errorMessage = "Could not delete this task."
        }
    }
}
