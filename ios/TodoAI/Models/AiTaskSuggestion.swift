import Foundation

struct AiTaskSuggestion: Codable, Equatable {
    var title: String
    var notes: String
    var scheduledStart: Date?
    var scheduledEnd: Date?
    var estimatedMinutes: Int
    var priority: TaskPriority
    var locationText: String
    var placeId: String?
    var coordinates: GeoPoint?
    var aiReason: String
    var aiConfidence: Double
}

struct TaskRecommendation: Identifiable, Codable, Equatable {
    var id: String { taskId }
    var taskId: String
    var title: String
    var scheduledStart: Date?
    var scheduledEnd: Date?
    var estimatedMinutes: Int
    var priority: TaskPriority
    var locationText: String
    var coordinates: GeoPoint?
    var score: Int
    var reason: String
}

