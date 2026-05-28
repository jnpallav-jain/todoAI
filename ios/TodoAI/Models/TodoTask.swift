import Foundation

enum TaskStatus: String, Codable, CaseIterable, Identifiable {
    case open
    case done

    var id: String { rawValue }
}

enum TaskPriority: String, Codable, CaseIterable, Identifiable {
    case low
    case medium
    case high

    var id: String { rawValue }

    var rank: Int {
        switch self {
        case .high: return 3
        case .medium: return 2
        case .low: return 1
        }
    }
}

struct GeoPoint: Codable, Equatable {
    var latitude: Double
    var longitude: Double
}

struct TodoTask: Identifiable, Codable, Equatable {
    var id: String
    var userId: String
    var title: String
    var notes: String
    var status: TaskStatus
    var scheduledStart: Date?
    var scheduledEnd: Date?
    var estimatedMinutes: Int
    var priority: TaskPriority
    var locationText: String
    var placeId: String?
    var coordinates: GeoPoint?
    var aiReason: String
    var aiConfidence: Double
    var createdAt: Date
    var updatedAt: Date

    static func draft(from suggestion: AiTaskSuggestion, userId: String = "local-user") -> TodoTask {
        TodoTask(
            id: UUID().uuidString,
            userId: userId,
            title: suggestion.title,
            notes: suggestion.notes,
            status: .open,
            scheduledStart: suggestion.scheduledStart,
            scheduledEnd: suggestion.scheduledEnd,
            estimatedMinutes: suggestion.estimatedMinutes,
            priority: suggestion.priority,
            locationText: suggestion.locationText,
            placeId: suggestion.placeId,
            coordinates: suggestion.coordinates,
            aiReason: suggestion.aiReason,
            aiConfidence: suggestion.aiConfidence,
            createdAt: Date(),
            updatedAt: Date()
        )
    }
}

struct TaskSection: Identifiable {
    var id: String { title }
    let title: String
    let tasks: [TodoTask]
}

extension Array where Element == TodoTask {
    func groupedForTaskList(now: Date = Date(), calendar: Calendar = .current) -> [TaskSection] {
        let openTasks = filter { $0.status == .open }
            .sorted { lhs, rhs in
                switch (lhs.scheduledStart, rhs.scheduledStart) {
                case let (left?, right?):
                    if left == right {
                        return lhs.priority.rank > rhs.priority.rank
                    }
                    return left < right
                case (_?, nil):
                    return true
                case (nil, _?):
                    return false
                case (nil, nil):
                    return lhs.priority.rank > rhs.priority.rank
                }
            }

        let sections = [
            TaskSection(title: "Today", tasks: openTasks.filter { $0.scheduledStart.map(calendar.isDateInToday) ?? false }),
            TaskSection(title: "Tomorrow", tasks: openTasks.filter { $0.scheduledStart.map(calendar.isDateInTomorrow) ?? false }),
            TaskSection(title: "Upcoming", tasks: openTasks.filter { task in
                guard let start = task.scheduledStart else { return false }
                return !calendar.isDateInToday(start) && !calendar.isDateInTomorrow(start)
            }),
            TaskSection(title: "Unscheduled", tasks: openTasks.filter { $0.scheduledStart == nil })
        ]

        return sections.filter { !$0.tasks.isEmpty }
    }
}

