# TodoAI

TodoAI is a native iOS and Android to-do app starter with shared Firebase backend logic. It follows MVVM in both native clients:

- Models describe tasks, availability windows, AI suggestions, and recommendations.
- Services and repositories isolate persistence, AI, calendar, and location concerns.
- View models own screen state and actions.
- Views render SwiftUI or Jetpack Compose UI.

The workspace is split into:

- `ios/`: SwiftUI app source.
- `android/`: Kotlin + Jetpack Compose app source.
- `firebase/functions/`: Cloud Functions that keep OpenAI calls server-side.
- `docs/`: implementation notes and Firebase setup.

## What Works In This Starter

- Add a task from natural language.
- Review AI-generated task details before saving.
- Store tasks locally by default in both native apps.
- Group tasks by Today, Tomorrow, Upcoming, and Unscheduled.
- Ask what can be done in free time today or tomorrow.
- Use server-side Firebase Functions for production AI and Firestore workflows.
- Use local deterministic AI fallback when Firebase/OpenAI is not configured yet.

## Firebase Setup

1. Create a Firebase project.
2. Enable Authentication providers for Apple and Google.
3. Enable Firestore.
4. Add iOS and Android apps in Firebase console.
5. Place Firebase config files:
   - iOS: `ios/TodoAI/GoogleService-Info.plist`
   - Android: `android/app/google-services.json`
6. Add Firebase SDKs:
   - iOS: in Xcode, add Firebase iOS SDK packages for Auth and Firestore, then switch `AppContainer` to `FirebaseAuthenticationService` and `FirebaseTaskRepository`.
   - Android: the Gradle files already include Firebase Auth, Firestore, and Functions. The Google Services plugin is applied automatically when `google-services.json` exists.
7. Deploy backend:

```sh
cd firebase/functions
npm install
firebase functions:secrets:set OPENAI_API_KEY
firebase deploy --only functions,firestore
```

The native apps are wired through repository and service interfaces. Local implementations are the default so the UI can run before Firebase credentials are added; Firebase adapters can be swapped in from each app container once the project files are present.

## Local Verification

This machine currently has Node and Xcode installed, but not `npm`, `gradle`, or `firebase`. The pure Firebase domain tests can run with Node after dependencies are not required:

```sh
node --test firebase/functions/test/domain.test.mjs
```

Use Xcode to open `ios/TodoAI.xcodeproj`. Use Android Studio to open `android/`.
