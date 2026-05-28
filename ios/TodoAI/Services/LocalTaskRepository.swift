import Foundation

@MainActor
final class LocalTaskRepository: TaskRepository {
    private let storageKey = "todoai.tasks.v1"
    private let defaults: UserDefaults
    private var cachedTasks: [TodoTask] = []

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    func loadTasks() async throws -> [TodoTask] {
        guard let data = defaults.data(forKey: storageKey) else {
            cachedTasks = []
            return cachedTasks
        }

        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        cachedTasks = try decoder.decode([TodoTask].self, from: data)
        return cachedTasks
    }

    func save(_ task: TodoTask) async throws {
        var nextTask = task
        nextTask.updatedAt = Date()

        if let index = cachedTasks.firstIndex(where: { $0.id == task.id }) {
            cachedTasks[index] = nextTask
        } else {
            cachedTasks.append(nextTask)
        }

        try persist()
    }

    func delete(_ task: TodoTask) async throws {
        cachedTasks.removeAll { $0.id == task.id }
        try persist()
    }

    func updateStatus(taskId: String, status: TaskStatus) async throws {
        guard let index = cachedTasks.firstIndex(where: { $0.id == taskId }) else { return }
        cachedTasks[index].status = status
        cachedTasks[index].updatedAt = Date()
        try persist()
    }

    private func persist() throws {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        let data = try encoder.encode(cachedTasks)
        defaults.set(data, forKey: storageKey)
    }
}

