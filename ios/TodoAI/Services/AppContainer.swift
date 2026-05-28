import Combine
import Foundation

@MainActor
final class AppContainer: ObservableObject {
    @Published private(set) var session: UserSession?

    let taskRepository: TaskRepository
    let aiService: AiTaskServicing
    let authenticationService: AuthenticationServicing
    let calendarService: CalendarService
    let locationService: LocationService

    init(
        taskRepository: TaskRepository? = nil,
        aiService: AiTaskServicing? = nil,
        authenticationService: AuthenticationServicing? = nil,
        calendarService: CalendarService? = nil,
        locationService: LocationService? = nil
    ) {
        if let taskRepository {
            self.taskRepository = taskRepository
        } else {
            #if canImport(FirebaseAuth) && canImport(FirebaseFirestore)
            self.taskRepository = FirebaseTaskRepository()
            #else
            self.taskRepository = LocalTaskRepository()
            #endif
        }

        self.aiService = aiService ?? LocalAiTaskService()

        if let authenticationService {
            self.authenticationService = authenticationService
        } else {
            #if canImport(FirebaseAuth)
            self.authenticationService = FirebaseAuthenticationService()
            #else
            self.authenticationService = LocalAuthenticationService()
            #endif
        }

        self.calendarService = calendarService ?? CalendarService()
        self.locationService = locationService ?? LocationService()
        self.session = self.authenticationService.currentSession
    }

    func refreshSession() {
        session = authenticationService.currentSession
    }
}
