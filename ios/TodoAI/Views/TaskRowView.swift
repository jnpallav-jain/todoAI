import SwiftUI

struct TaskRowView: View {
    let task: TodoTask
    let complete: () -> Void
    let addToCalendar: () -> Void
    let delete: () -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(task.title)
                            .font(.headline)
                        if !task.locationText.isEmpty {
                            Text(task.locationText)
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                    }

                    Spacer()

                    Text(task.priority.rawValue.capitalized)
                        .font(.caption)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(priorityColor.opacity(0.14), in: Capsule())
                        .foregroundStyle(priorityColor)
                }

                HStack {
                    Label("\(task.estimatedMinutes) min", systemImage: "clock")
                    if let scheduledStart = task.scheduledStart {
                        Label(scheduledStart.formatted(date: .abbreviated, time: .shortened), systemImage: "calendar")
                    }
                }
                .font(.caption)
                .foregroundStyle(.secondary)

                if !task.aiReason.isEmpty {
                    Text(task.aiReason)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                HStack {
                    Button("Done", action: complete)
                        .buttonStyle(.borderedProminent)
                    Button("Calendar", action: addToCalendar)
                        .buttonStyle(.bordered)
                }
            }

            Button(role: .destructive, action: delete) {
                Image(systemName: "trash")
                    .font(.title3)
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
        }
        .padding(.vertical, 6)
    }

    private var priorityColor: Color {
        switch task.priority {
        case .high: return .red
        case .medium: return .blue
        case .low: return .green
        }
    }
}
