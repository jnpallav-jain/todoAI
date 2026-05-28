import Combine
import Foundation

@MainActor
final class FreeTimeAssistantViewModel: ObservableObject {
    @Published var prompt = ""
    @Published var manualStart = Date()
    @Published var manualEnd = Date().addingTimeInterval(60 * 60)
    @Published private(set) var recommendations: [TaskRecommendation] = []
    @Published private(set) var isLoading = false
    @Published var errorMessage: String?

    private let repository: TaskRepository
    private let aiService: AiTaskServicing
    private let locationService: LocationService

    init(repository: TaskRepository, aiService: AiTaskServicing, locationService: LocationService) {
        self.repository = repository
        self.aiService = aiService
        self.locationService = locationService
    }

    func ask() async {
        isLoading = true
        defer { isLoading = false }

        do {
            let tasks = try await repository.loadTasks()
            let window = availabilityWindow()
            recommendations = try await aiService.rankTasksForFreeTime(
                window: window,
                tasks: tasks,
                currentLocation: locationService.currentCoordinate
            )
        } catch {
            errorMessage = "Could not rank tasks for this free time."
        }
    }

    func requestLocation() {
        locationService.requestLocation()
    }

    private func availabilityWindow() -> AvailabilityWindow {
        if prompt.lowercased().contains("tomorrow") {
            let tomorrow = Calendar.current.date(byAdding: .day, value: 1, to: Date()) ?? Date()
            let start = Calendar.current.date(bySettingHour: 9, minute: 0, second: 0, of: tomorrow) ?? tomorrow
            return AvailabilityWindow(source: .prompt, start: start, end: start.addingTimeInterval(2 * 60 * 60), locationContext: "")
        }

        if prompt.lowercased().contains("manual") {
            return AvailabilityWindow(source: .manual, start: manualStart, end: manualEnd, locationContext: "")
        }

        let start = Date()
        return AvailabilityWindow(source: .prompt, start: start, end: start.addingTimeInterval(60 * 60), locationContext: "")
    }
}
