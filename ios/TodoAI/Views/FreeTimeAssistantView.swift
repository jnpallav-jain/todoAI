import SwiftUI

struct FreeTimeAssistantView: View {
    @StateObject var viewModel: FreeTimeAssistantViewModel
    @ObservedObject var locationService: LocationService

    init(viewModel: FreeTimeAssistantViewModel, locationService: LocationService) {
        _viewModel = StateObject(wrappedValue: viewModel)
        self.locationService = locationService
    }

    var body: some View {
        NavigationStack {
            List {
                Section("Ask") {
                    TextField("I have 1 hour today", text: $viewModel.prompt, axis: .vertical)

                    HStack {
                        Button {
                            viewModel.requestLocation()
                        } label: {
                            Label("Use Location", systemImage: "location")
                        }
                        .buttonStyle(.bordered)

                        Button {
                            Task { await viewModel.ask() }
                        } label: {
                            Label(viewModel.isLoading ? "Checking" : "Find Tasks", systemImage: "sparkles")
                        }
                        .buttonStyle(.borderedProminent)
                    }
                }

                Section("Recommendations") {
                    ForEach(viewModel.recommendations) { recommendation in
                        Button {
                            locationService.openMap(for: recommendation)
                        } label: {
                            VStack(alignment: .leading, spacing: 8) {
                                HStack {
                                    Text(recommendation.title)
                                        .font(.headline)
                                    Spacer()
                                    Text("\(recommendation.estimatedMinutes) min")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                if !recommendation.locationText.isEmpty {
                                    Text(recommendation.locationText)
                                        .font(.subheadline)
                                        .foregroundStyle(.secondary)
                                }
                                Text(recommendation.reason)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            .padding(.vertical, 4)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .navigationTitle("Free Time")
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
