import Foundation

enum AvailabilitySource: String, Codable, CaseIterable, Identifiable {
    case prompt
    case calendar
    case manual

    var id: String { rawValue }
}

struct AvailabilityWindow: Identifiable, Codable, Equatable {
    var id = UUID()
    var source: AvailabilitySource
    var start: Date
    var end: Date
    var locationContext: String

    var durationMinutes: Int {
        max(0, Int(end.timeIntervalSince(start) / 60))
    }
}

