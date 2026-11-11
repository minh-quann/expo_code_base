import ExpoModulesCore
import Foundation
import CryptoKit

public class CustomCryptoModule: Module {
  public func definition() -> ModuleDefinition {
    Name("CustomCrypto")

    // Computes HMAC-SHA256 of a message with a Base64-encoded key, returns Base64 string
    Function("hmacSha256") { (message: String, base64Key: String) -> String in
      guard let keyData = Data(base64Encoded: base64Key),
            let messageData = message.data(using: .utf8) else {
        return ""
      }
      let key = SymmetricKey(data: keyData)
      let signature = HMAC<SHA256>.authenticationCode(for: messageData, using: key)
      return Data(signature).base64EncodedString()
    }

    // Computes SHA-256 hex digest of a message
    Function("sha256") { (message: String) -> String in
      guard let messageData = message.data(using: .utf8) else {
        return ""
      }
      let digest = SHA256.hash(data: messageData)
      return digest.map { String(format: "%02x", $0) }.joined()
    }
  }
}

