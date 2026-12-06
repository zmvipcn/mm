import Foundation

enum APIClient {
    static let origin = "https://mm.zmvip.cn"
    static let baseURL = origin + "/api"
    static let wsURL = "wss://mm.zmvip.cn/api/ws"

    static var token: String?

    private struct Envelope<T: Decodable>: Decodable {
        let code: Int?
        let message: String?
        let data: T?
    }

    static func get<T: Decodable>(
        _ path: String,
        query: [URLQueryItem] = []
    ) async throws -> T {
        try await perform("GET", path, query: query, body: nil, auth: true)
    }

    static func post<T: Decodable>(
        _ path: String,
        body: [String: Any]? = nil,
        auth: Bool = true,
        allowEmpty: Bool = false
    ) async throws -> T {
        try await perform("POST", path, query: [], body: body, auth: auth, allowEmpty: allowEmpty)
    }

    static func put<T: Decodable>(
        _ path: String,
        body: [String: Any]? = nil
    ) async throws -> T {
        try await perform("PUT", path, query: [], body: body, auth: true)
    }

    static func delete<T: Decodable>(_ path: String) async throws -> T {
        try await perform("DELETE", path, query: [], body: nil, auth: true, allowEmpty: true)
    }

    static func absolute(_ raw: String?) -> URL? {
        guard let raw, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return nil
        }
        if raw.hasPrefix("http://") || raw.hasPrefix("https://") {
            return URL(string: raw)
        }
        if raw.hasPrefix("/") {
            return URL(string: origin + raw)
        }
        return URL(string: origin + "/" + raw)
    }

    static func upload(data: Data, fileName: String, mime: String) async throws -> UploadResult {
        let boundary = "MMBoundary-\(UUID().uuidString)"
        let safeName = fileName.replacingOccurrences(of: "\"", with: "_")
        var body = Data()

        func append(_ value: String) {
            body.append(Data(value.utf8))
        }

        append("--\(boundary)\r\n")
        append("Content-Disposition: form-data; name=\"file\"; filename=\"\(safeName)\"\r\n")
        append("Content-Type: \(mime)\r\n\r\n")
        body.append(data)
        append("\r\n--\(boundary)--\r\n")

        guard let url = URL(string: baseURL + "/upload") else {
            throw APIError(status: 0, message: "上传地址无效")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = 60
        request.setValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
        if let token, !token.isEmpty {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        request.httpBody = body

        let (responseData, response) = try await URLSession.shared.data(for: request)
        return try decode(UploadResult.self, data: responseData, response: response)
    }

    private static func perform<T: Decodable>(
        _ method: String,
        _ path: String,
        query: [URLQueryItem],
        body: [String: Any]?,
        auth: Bool,
        allowEmpty: Bool = false
    ) async throws -> T {
        guard let base = URL(string: baseURL + path),
              var components = URLComponents(url: base, resolvingAgainstBaseURL: false) else {
            throw APIError(status: 0, message: "请求地址无效")
        }
        if !query.isEmpty {
            components.queryItems = query
        }
        guard let url = components.url else {
            throw APIError(status: 0, message: "请求地址无效")
        }

        var request = URLRequest(url: url)
        request.httpMethod = method
        request.timeoutInterval = 30
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if auth, let token, !token.isEmpty {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        if let body {
            request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        } else if method != "GET" && method != "DELETE" {
            request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            request.httpBody = Data("{}".utf8)
        }

        let (responseData, response) = try await URLSession.shared.data(for: request)
        return try decode(T.self, data: responseData, response: response, allowEmpty: allowEmpty)
    }

    private static func decode<T: Decodable>(
        _ type: T.Type,
        data: Data,
        response: URLResponse,
        allowEmpty: Bool = false
    ) throws -> T {
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        let envelope = try? JSONDecoder().decode(Envelope<T>.self, from: data)

        if let envelope, let code = envelope.code, code != 0 {
            throw APIError(status: status, message: envelope.message ?? "请求失败")
        }
        guard (200..<300).contains(status) else {
            let fallback = String(data: data, encoding: .utf8) ?? "网络请求失败 (\(status))"
            throw APIError(status: status, message: envelope?.message ?? fallback)
        }
        if let envelope, let value = envelope.data {
            return value
        }
        if allowEmpty, T.self == EmptyResult.self {
            return EmptyResult() as! T
        }
        throw APIError(status: status, message: "服务器返回格式异常")
    }
}