import Foundation

@MainActor
protocol TaskRepository: AnyObject {
    func loadTasks() async throws -> [TodoTask]
    func save(_ task: TodoTask) async throws
    func delete(_ task: TodoTask) async throws
    func updateStatus(taskId: String, status: TaskStatus) async throws
}

