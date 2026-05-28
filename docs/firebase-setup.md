# Firebase Setup

## Authentication

Enable these Firebase Authentication providers:

- Apple
- Google

The native apps should request sign-in before cloud sync is enabled. Local task storage remains available for development.

## Firestore Collections

Tasks are stored under each user:

```text
users/{userId}/tasks/{taskId}
```

Each task stores:

- `title`
- `notes`
- `status`
- `scheduledStart`
- `scheduledEnd`
- `estimatedMinutes`
- `priority`
- `locationText`
- `placeId`
- `coordinates`
- `aiReason`
- `aiConfidence`
- `createdAt`
- `updatedAt`

## Cloud Functions

Deploy these callable functions:

- `suggestTaskDetails`
- `rankTasksForFreeTime`
- `confirmTaskSuggestion`

Set the OpenAI key as a Firebase secret:

```sh
firebase functions:secrets:set OPENAI_API_KEY
```

The functions use a deterministic fallback when `OPENAI_API_KEY` is not available, which makes tests and local development predictable.

