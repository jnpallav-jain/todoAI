import EventKit
import Foundation

final class CalendarService {
    private let store = EKEventStore()

    func requestAccess() async -> Bool {
        await withCheckedContinuation { continuation in
            if #available(iOS 17.0, *) {
                store.requestFullAccessToEvents { granted, _ in
                    continuation.resume(returning: granted)
                }
            } else {
                store.requestAccess(to: .event) { granted, _ in
                    continuation.resume(returning: granted)
                }
            }
        }
    }

    func busyWindows(from start: Date, to end: Date) async -> [AvailabilityWindow] {
        guard await requestAccess() else { return [] }
        let predicate = store.predicateForEvents(withStart: start, end: end, calendars: nil)
        return store.events(matching: predicate).map {
            AvailabilityWindow(source: .calendar, start: $0.startDate, end: $0.endDate, locationContext: $0.location ?? "")
        }
    }

    func createEvent(for task: TodoTask) async throws {
        guard await requestAccess(), let start = task.scheduledStart else { return }
        let event = EKEvent(eventStore: store)
        event.title = task.title
        event.notes = task.notes
        event.location = task.locationText
        event.startDate = start
        event.endDate = task.scheduledEnd ?? start.addingTimeInterval(TimeInterval(task.estimatedMinutes * 60))
        event.calendar = store.defaultCalendarForNewEvents
        try store.save(event, span: .thisEvent)
    }
}

