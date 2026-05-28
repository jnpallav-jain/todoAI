import SwiftUI

struct RootView: View {
    @ObservedObject var container: AppContainer
    @State private var isShowingAddTask = false

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            TabView {
                FreeTimeAssistantView(
                    viewModel: FreeTimeAssistantViewModel(
                        repository: container.taskRepository,
                        aiService: container.aiService,
                        locationService: container.locationService
                    ),
                    locationService: container.locationService
                )
                .tabItem {
                    Label("Free Time", systemImage: "sparkles")
                }

                TaskListView(
                    viewModel: TaskListViewModel(
                        repository: container.taskRepository,
                        calendarService: container.calendarService
                    )
                )
                .tabItem {
                    Label("Tasks", systemImage: "checklist")
                }

                ProfileView(
                    viewModel: ProfileViewModel(
                        repository: container.taskRepository,
                        authenticationService: container.authenticationService,
                        onSessionChanged: { container.refreshSession() }
                    )
                )
                .tabItem {
                    Label("Profile", systemImage: "person.circle")
                }
            }

            Button {
                isShowingAddTask = true
            } label: {
                Image(systemName: "plus")
                    .font(.title2.weight(.semibold))
                    .frame(width: 56, height: 56)
                    .background(.tint, in: Circle())
                    .foregroundStyle(.white)
                    .shadow(radius: 6, y: 3)
            }
            .padding(.trailing, 20)
            .padding(.bottom, 72)
            .accessibilityLabel("Add task")
        }
        .fullScreenCover(isPresented: $isShowingAddTask) {
            AddTaskView(
                viewModel: AddTaskViewModel(repository: container.taskRepository),
                onClose: { isShowingAddTask = false }
            )
        }
    }
}
