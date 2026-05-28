import Foundation
import UIKit

#if canImport(FirebaseAuth)
import FirebaseAuth
#endif

#if canImport(FirebaseCore)
import FirebaseCore
#endif

#if canImport(GoogleSignIn)
import GoogleSignIn
#endif

struct UserSession: Equatable {
    let userId: String
    let displayName: String?
    let email: String?
}

@MainActor
protocol AuthenticationServicing: AnyObject {
    var currentSession: UserSession? { get }
    func signIn(email: String, password: String) async throws
    func signInWithGoogle(presenting viewController: UIViewController) async throws
    func signOut() throws
}

@MainActor
final class LocalAuthenticationService: AuthenticationServicing {
    private(set) var currentSession: UserSession?

    func signIn(email: String, password: String) async throws {
        currentSession = UserSession(
            userId: "local-user",
            displayName: "Local User",
            email: email
        )
    }

    func signInWithGoogle(presenting viewController: UIViewController) async throws {
        currentSession = UserSession(
            userId: "local-google-user",
            displayName: "Google User",
            email: "google@local"
        )
    }

    func signOut() throws {
        currentSession = nil
    }
}

#if canImport(FirebaseAuth)
@MainActor
final class FirebaseAuthenticationService: AuthenticationServicing {
    var currentSession: UserSession? {
        guard let user = Auth.auth().currentUser else { return nil }
        return UserSession(userId: user.uid, displayName: user.displayName, email: user.email)
    }

    func signIn(email: String, password: String) async throws {
        try await Auth.auth().signIn(withEmail: email, password: password)
    }

    func signInWithGoogle(presenting viewController: UIViewController) async throws {
        #if canImport(GoogleSignIn) && canImport(FirebaseCore)
        guard let clientID = FirebaseApp.app()?.options.clientID else {
            throw AuthenticationError.missingGoogleClientId
        }

        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
        let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: viewController)

        guard let idToken = result.user.idToken?.tokenString else {
            throw AuthenticationError.missingGoogleIdToken
        }

        let credential = GoogleAuthProvider.credential(
            withIDToken: idToken,
            accessToken: result.user.accessToken.tokenString
        )
        try await Auth.auth().signIn(with: credential)
        #else
        throw AuthenticationError.googleSignInUnavailable
        #endif
    }

    func signOut() throws {
        try Auth.auth().signOut()
    }
}
#endif

enum AuthenticationError: LocalizedError {
    case missingGoogleClientId
    case missingGoogleIdToken
    case googleSignInUnavailable

    var errorDescription: String? {
        switch self {
        case .missingGoogleClientId:
            "Google client ID is missing. Check GoogleService-Info.plist."
        case .missingGoogleIdToken:
            "Google Sign-In did not return an ID token."
        case .googleSignInUnavailable:
            "Google Sign-In is not available in this build."
        }
    }
}
