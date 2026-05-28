import Foundation

protocol AiTaskServicing {
    func suggestTaskDetails(taskText: String, userContext: [String: String]) async throws -> AiTaskSuggestion
    func rankTasksForFreeTime(window: AvailabilityWindow, tasks: [TodoTask], currentLocation: GeoPoint?) async throws -> [TaskRecommendation]
}

final class LocalAiTaskService: AiTaskServicing {
    func suggestTaskDetails(taskText: String, userContext: [String: String]) async throws -> AiTaskSuggestion {
        let normalized = taskText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !normalized.isEmpty else {
            throw AiTaskError.emptyTask
        }

        let lower = normalized.lowercased()
        let estimatedMinutes = lower.contains("quick") || lower.contains("call") ? 20 : 45
        let priority: TaskPriority = lower.contains("urgent") || lower.contains("today") ? .high : .medium
        let start = Self.inferStart(from: lower)
        let end = start.map { $0.addingTimeInterval(TimeInterval(estimatedMinutes * 60)) }
        let location = Self.inferLocation(from: normalized, context: userContext["locationContext"])

        return AiTaskSuggestion(
            title: Self.title(from: normalized),
            notes: normalized,
            scheduledStart: start,
            scheduledEnd: end,
            estimatedMinutes: estimatedMinutes,
            priority: priority,
            locationText: location,
            placeId: nil,
            coordinates: nil,
            aiReason: "Suggested from task wording, urgency, and available location context.",
            aiConfidence: 0.62
        )
    }

    func rankTasksForFreeTime(window: AvailabilityWindow, tasks: [TodoTask], currentLocation: GeoPoint?) async throws -> [TaskRecommendation] {
        tasks
            .filter { $0.status == .open }
            .compactMap { task -> TaskRecommendation? in
                let fitsDuration = task.estimatedMinutes <= window.durationMinutes || window.durationMinutes == 0
                let fitsDate = task.scheduledStart.map { $0 >= window.start && $0 <= window.end } ?? true
                guard fitsDuration || fitsDate else { return nil }

                let score = task.priority.rank * 25
                    + (fitsDuration ? 25 : -10)
                    + (fitsDate ? 20 : 0)
                    + (task.locationText.isEmpty ? 0 : 10)

                return TaskRecommendation(
                    taskId: task.id,
                    title: task.title,
                    scheduledStart: task.scheduledStart,
                    scheduledEnd: task.scheduledEnd,
                    estimatedMinutes: task.estimatedMinutes,
                    priority: task.priority,
                    locationText: task.locationText.isEmpty ? "Any suitable location" : task.locationText,
                    coordinates: task.coordinates,
                    score: score,
                    reason: "Recommended because it fits the selected time window and current task priority."
                )
            }
            .sorted { $0.score > $1.score }
    }

    private static func inferStart(from lower: String) -> Date? {
        var components = Calendar.current.dateComponents([.year, .month, .day], from: Date())

        if lower.contains("tomorrow") {
            let tomorrow = Calendar.current.date(byAdding: .day, value: 1, to: Date()) ?? Date()
            components = Calendar.current.dateComponents([.year, .month, .day], from: tomorrow)
        }

        if lower.contains("morning") {
            components.hour = 9
        } else if lower.contains("evening") {
            components.hour = 18
        } else {
            components.hour = min(Calendar.current.component(.hour, from: Date()) + 1, 20)
        }
        components.minute = 0
        return Calendar.current.date(from: components)
    }

    private static func title(from text: String) -> String {
        let first = text.split(whereSeparator: { ".!?".contains($0) }).first.map(String.init) ?? text
        return first.count > 70 ? String(first.prefix(67)) + "..." : first
    }

    private static func inferLocation(from text: String, context: String?) -> String {
        if let context, !context.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return context
        }
        if let range = text.range(of: " at ", options: .caseInsensitive) {
            return String(text[range.upperBound...]).split(separator: ",").first.map(String.init) ?? "Any suitable location"
        }
        return "Any suitable location"
    }
}

final class CloudFunctionAiTaskService: AiTaskServicing {
    private let baseURL: URL
    private let session: URLSession

    init(baseURL: URL, session: URLSession = .shared) {
        self.baseURL = baseURL
        self.session = session
    }

    func suggestTaskDetails(taskText: String, userContext: [String: String]) async throws -> AiTaskSuggestion {
        try await post(path: "suggestTaskDetails", body: SuggestDetailsRequest(taskText: taskText, userContext: userContext))
    }

    func rankTasksForFreeTime(window: AvailabilityWindow, tasks: [TodoTask], currentLocation: GeoPoint?) async throws -> [TaskRecommendation] {
        let response: RecommendationResponse = try await post(
            path: "rankTasksForFreeTime",
            body: RankTasksRequest(window: window, tasks: tasks, currentLocation: currentLocation)
        )
        return response.recommendations
    }

    private func post<Request: Encodable, Response: Decodable>(path: String, body: Request) async throws -> Response {
        let url = baseURL.appending(path: path)
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        request.httpBody = try encoder.encode(body)

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse, 200..<300 ~= httpResponse.statusCode else {
            throw AiTaskError.remoteFailure
        }

        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        return try decoder.decode(Response.self, from: data)
    }
}

enum AiTaskError: Error {
    case emptyTask
    case remoteFailure
}

private struct RecommendationResponse: Decodable {
    let recommendations: [TaskRecommendation]
}

private struct SuggestDetailsRequest: Encodable {
    let taskText: String
    let userContext: [String: String]
}

private struct RankTasksRequest: Encodable {
    let window: AvailabilityWindow
    let tasks: [TodoTask]
    let currentLocation: GeoPoint?
}
