import Foundation

#if canImport(FirebaseAuth) && canImport(FirebaseFirestore)
import FirebaseAuth
import FirebaseFirestore

@MainActor
final class FirebaseTaskRepository: TaskRepository {
    private let firestore = Firestore.firestore()

    func loadTasks() async throws -> [TodoTask] {
        let uid = try currentUserId()
        let snapshot = try await firestore
            .collection("users")
            .document(uid)
            .collection("tasks")
            .getDocuments()

        return snapshot.documents.compactMap { document in
            decodeTask(id: document.documentID, userId: uid, data: document.data())
        }
    }

    func save(_ task: TodoTask) async throws {
        let uid = try currentUserId()
        try await firestore
            .collection("users")
            .document(uid)
            .collection("tasks")
            .document(task.id)
            .setData(encodeTask(task, userId: uid), merge: true)
    }

    func delete(_ task: TodoTask) async throws {
        let uid = try currentUserId()
        try await firestore
            .collection("users")
            .document(uid)
            .collection("tasks")
            .document(task.id)
            .delete()
    }

    func updateStatus(taskId: String, status: TaskStatus) async throws {
        let uid = try currentUserId()
        try await firestore
            .collection("users")
            .document(uid)
            .collection("tasks")
            .document(taskId)
            .updateData([
                "status": status.rawValue,
                "updatedAt": ISO8601DateFormatter().string(from: Date())
            ])
    }

    private func currentUserId() throws -> String {
        guard let uid = Auth.auth().currentUser?.uid else {
            throw FirebaseTaskRepositoryError.notSignedIn
        }
        return uid
    }

    private func decodeTask(id: String, userId: String, data: [String: Any]) -> TodoTask? {
        guard let title = data["title"] as? String else { return nil }
        return TodoTask(
            id: id,
            userId: data["userId"] as? String ?? userId,
            title: title,
            notes: data["notes"] as? String ?? "",
            status: TaskStatus(rawValue: data["status"] as? String ?? "open") ?? .open,
            scheduledStart: parseDate(data["scheduledStart"]),
            scheduledEnd: parseDate(data["scheduledEnd"]),
            estimatedMinutes: data["estimatedMinutes"] as? Int ?? 45,
            priority: TaskPriority(rawValue: data["priority"] as? String ?? "medium") ?? .medium,
            locationText: data["locationText"] as? String ?? "Any suitable location",
            placeId: data["placeId"] as? String,
            coordinates: decodeCoordinates(data["coordinates"]),
            aiReason: data["aiReason"] as? String ?? "",
            aiConfidence: data["aiConfidence"] as? Double ?? 0,
            createdAt: parseDate(data["createdAt"]) ?? Date(),
            updatedAt: parseDate(data["updatedAt"]) ?? Date()
        )
    }

    private func encodeTask(_ task: TodoTask, userId: String) -> [String: Any] {
        [
            "id": task.id,
            "userId": userId,
            "title": task.title,
            "notes": task.notes,
            "status": task.status.rawValue,
            "scheduledStart": task.scheduledStart.map { ISO8601DateFormatter().string(from: $0) } as Any,
            "scheduledEnd": task.scheduledEnd.map { ISO8601DateFormatter().string(from: $0) } as Any,
            "estimatedMinutes": task.estimatedMinutes,
            "priority": task.priority.rawValue,
            "locationText": task.locationText,
            "placeId": task.placeId as Any,
            "coordinates": task.coordinates.map { ["latitude": $0.latitude, "longitude": $0.longitude] } as Any,
            "aiReason": task.aiReason,
            "aiConfidence": task.aiConfidence,
            "createdAt": ISO8601DateFormatter().string(from: task.createdAt),
            "updatedAt": ISO8601DateFormatter().string(from: Date())
        ]
    }

    private func parseDate(_ value: Any?) -> Date? {
        if let value = value as? String {
            return ISO8601DateFormatter().date(from: value)
        }
        return nil
    }

    private func decodeCoordinates(_ value: Any?) -> GeoPoint? {
        guard let data = value as? [String: Any],
              let latitude = data["latitude"] as? Double,
              let longitude = data["longitude"] as? Double else {
            return nil
        }
        return GeoPoint(latitude: latitude, longitude: longitude)
    }
}

enum FirebaseTaskRepositoryError: Error {
    case notSignedIn
}
#endif

