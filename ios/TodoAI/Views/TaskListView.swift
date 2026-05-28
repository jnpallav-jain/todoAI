import SwiftUI

struct TaskListView: View {
    @StateObject var viewModel: TaskListViewModel

    init(viewModel: TaskListViewModel) {
        _viewModel = StateObject(wrappedValue: viewModel)
    }

    var body: some View {
        NavigationStack {
            List {
                ForEach(viewModel.sections) { section in
                    Section(section.title) {
                        ForEach(section.tasks) { task in
                            TaskRowView(task: task) {
                                Task { await viewModel.complete(task) }
                            } addToCalendar: {
                                Task { await viewModel.addToCalendar(task) }
                            } delete: {
                                Task { await viewModel.delete(task) }
                            }
                        }
                    }
                }
            }
            .overlay {
                if viewModel.sections.isEmpty && !viewModel.isLoading {
                    ContentUnavailableView("No tasks", systemImage: "checklist", description: Text("Add a task to get started."))
                }
            }
            .navigationTitle("Tasks")
            .task {
                await viewModel.load()
            }
            .onAppear {
                Task { await viewModel.load() }
            }
            .refreshable {
                await viewModel.load()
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
