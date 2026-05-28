import Foundation

enum Config {
    static var openAIApiKey: String {
        guard let value = Bundle.main.infoDictionary?["OPENAI_API_KEY"] as? String,
              !value.isEmpty,
              value != "your_openai_api_key_here" else {
            preconditionFailure("OPENAI_API_KEY is missing. Add it to TodoAI/Config.xcconfig.")
        }
        return value
    }
}
