import SwiftUI

struct ProfileView: View {
    @StateObject var viewModel: ProfileViewModel
    @State private var isShowingSignOutDialog = false
    @State private var isShowingStatistics = false

    init(viewModel: ProfileViewModel) {
        _viewModel = StateObject(wrappedValue: viewModel)
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(viewModel.displayName)
                            .font(.title2)
                            .fontWeight(.semibold)
                        if let email = viewModel.email, !email.isEmpty {
                            Text(email)
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .padding(.vertical, 8)
                }

                Section {
                    Button {
                        isShowingStatistics = true
                    } label: {
                        ProfileActionRow(title: "Statistics", subtitle: "View active and completed task progress.", systemImage: "chart.pie")
                    }
                    .buttonStyle(.plain)

                    Button(role: .destructive) {
                        isShowingSignOutDialog = true
                    } label: {
                        ProfileActionRow(title: "Sign out", subtitle: nil, systemImage: "rectangle.portrait.and.arrow.right")
                    }
                    .buttonStyle(.plain)
                }
            }
            .navigationTitle("Profile")
            .navigationDestination(isPresented: $isShowingStatistics) {
                StatisticsView(viewModel: viewModel)
            }
            .task {
                await viewModel.load()
            }
            .refreshable {
                await viewModel.load()
            }
            .alert("Sign out?", isPresented: $isShowingSignOutDialog) {
                Button("Cancel", role: .cancel) {}
                Button("Sign out", role: .destructive) {
                    viewModel.signOut()
                }
            } message: {
                Text("Are you sure you want to sign out?")
            }
            .alert("TodoAI", isPresented: Binding(
                get: { viewModel.errorMessage != nil },
                set: { _ in viewModel.errorMessage = nil }
            )) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(viewModel.errorMessage ?? "")
            }
        }
    }
}

private struct ProfileActionRow: View {
    let title: String
    let subtitle: String?
    let systemImage: String

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage)
                .frame(width: 28)
                .foregroundStyle(.tint)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.headline)
                if let subtitle {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }

            Spacer()
        }
        .padding(.vertical, 6)
    }
}

private struct StatisticsView: View {
    @ObservedObject var viewModel: ProfileViewModel
    @State private var isShowingCompletedTasks = false

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 10) {
                    Text("Completed")
                        .font(.headline)
                    Text("\(viewModel.completedPercentage)%")
                        .font(.largeTitle)
                        .fontWeight(.semibold)
                    ProgressView(value: Double(viewModel.completedPercentage), total: 100)
                }
                .padding(.vertical, 8)
            }

            Section {
                StatisticRow(title: "Active tasks", value: "\(viewModel.activeTasks)")

                Button {
                    isShowingCompletedTasks = true
                } label: {
                    StatisticRow(title: "Completed tasks", value: "\(viewModel.completedTasks)")
                }
                .buttonStyle(.plain)
            }
        }
        .navigationTitle("Statistics")
        .task {
            await viewModel.load()
        }
        .sheet(isPresented: $isShowingCompletedTasks) {
            CompletedTasksSheet(tasks: viewModel.completedTaskList)
                .presentationDetents([.medium, .large])
        }
    }
}

private struct StatisticRow: View {
    let title: String
    let value: String

    var body: some View {
        HStack {
            Text(title)
                .font(.headline)
            Spacer()
            Text(value)
                .font(.title2)
                .fontWeight(.semibold)
        }
        .padding(.vertical, 8)
    }
}

private struct CompletedTasksSheet: View {
    let tasks: [TodoTask]
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                if tasks.isEmpty {
                    ContentUnavailableView("No completed tasks", systemImage: "checkmark.circle")
                } else {
                    ForEach(tasks) { task in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(task.title)
                                .font(.headline)
                            Text("Completed \(task.updatedAt.formatted(date: .abbreviated, time: .shortened))")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        .padding(.vertical, 4)
                    }
                }
            }
            .navigationTitle("Completed Tasks")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") {
                        dismiss()
                    }
                }
            }
        }
    }
}
