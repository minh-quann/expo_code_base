import ExpoModulesCore
import UIKit

public class CustomAppUpdateModule: Module {
  public func definition() -> ModuleDefinition {
    Name("CustomAppUpdate")

    AsyncFunction("checkAppStoreVersion") { (bundleId: String, country: String, promise: Promise) in
      // Append timestamp parameter to bypass CDN/HTTP caching
      let urlString = "https://itunes.apple.com/lookup?bundleId=\(bundleId)&country=\(country)&_=" + String(Date().timeIntervalSince1970)
      guard let url = URL(string: urlString) else {
        promise.reject("INVALID_URL", "Invalid iTunes lookup URL")
        return
      }

      let task = URLSession.shared.dataTask(with: url) { data, response, error in
        if let error = error {
          promise.reject("FETCH_ERROR", error.localizedDescription)
          return
        }
        guard let data = data else {
          promise.reject("NO_DATA", "No data returned from iTunes lookup")
          return
        }

        do {
          if let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
             let results = json["results"] as? [[String: Any]],
             let first = results.first {
            let version = first["version"] as? String ?? "0.0.0"
            let storeUrl = first["trackViewUrl"] as? String ?? ""
            let releaseNotes = first["releaseNotes"] as? String ?? ""
            promise.resolve([
              "version": version,
              "storeUrl": storeUrl,
              "releaseNotes": releaseNotes
            ])
          } else {
            promise.resolve([
              "version": "0.0.0",
              "storeUrl": "",
              "releaseNotes": ""
            ])
          }
        } catch {
          promise.reject("PARSE_ERROR", error.localizedDescription)
        }
      }
      task.resume()
    }

    Function("openStoreUrl") { (url: String) in
      var targetUrl = url
      // Transform TestFlight HTTP URLs to direct itms-beta scheme to open TestFlight app directly
      if targetUrl.contains("testflight.apple.com") {
        targetUrl = targetUrl.replacingOccurrences(of: "^https?://", with: "itms-beta://", options: .regularExpression)
      }
      if let storeURL = URL(string: targetUrl) {
        DispatchQueue.main.async {
          UIApplication.shared.open(storeURL, options: [:], completionHandler: nil)
        }
      }
    }
  }
}
