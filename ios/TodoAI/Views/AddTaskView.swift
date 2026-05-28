import SwiftUI

struct AddTaskView: View {
    @StateObject var viewModel: AddTaskViewModel
    let onClose: () -> Void

    init(viewModel: AddTaskViewModel, onClose: @escaping () -> Void) {
        _viewModel = StateObject(wrappedValue: viewModel)
        self.onClose = onClose
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Task") {
                    TextEditor(text: $viewModel.taskText)
                        .frame(minHeight: 120)
                }

                Section {
                    Button {
                        Task { _ = await viewModel.save() }
                    } label: {
                        Label(viewModel.isLoading ? "Saving" : "Save", systemImage: "checkmark.circle")
                    }
                    .disabled(viewModel.taskText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || viewModel.isLoading)
                }
            }
            .navigationTitle("Add Task")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Back", action: onClose)
                }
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
