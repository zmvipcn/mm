import Foundation

final class SessionStore {
    private let defaults = UserDefaults.standard
    private let tokenKey = "mm_token"
    private let userKey = "mm_user"

    var token: String? {
        get {
            let value = defaults.string(forKey: tokenKey)
            return value?.isEmpty == false ? value : nil
        }
        set {
            if let newValue, !newValue.isEmpty {
                defaults.set(newValue, forKey: tokenKey)
            } else {
                defaults.removeObject(forKey: tokenKey)
            }
        }
    }

    func user() -> User? {
        guard let data = defaults.data(forKey: userKey) else { return nil }
        return try? JSONDecoder().decode(User.self, from: data)
    }

    func save(_ auth: AuthResult) {
        token = auth.token
        saveUser(auth.user)
    }

    func saveUser(_ user: User) {
        guard let data = try? JSONEncoder().encode(user) else { return }
        defaults.set(data, forKey: userKey)
    }

    func clear() {
        defaults.removeObject(forKey: tokenKey)
        defaults.removeObject(forKey: userKey)
    }
}