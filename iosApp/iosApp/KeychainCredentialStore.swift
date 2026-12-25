import Foundation
import Security

/// Stores app-owned credentials in the iOS Keychain.
///
/// Items are available after the first device unlock so permitted background
/// work can use them, and are bound to this device so they are not migrated to
/// another device through backup or restore.
final class KeychainCredentialStore {
    enum StoreError: Error {
        case keychainStatus(OSStatus)
        case invalidUtf8
        case emptyAccount
    }

    private let service: String

    init(service: String = (Bundle.main.bundleIdentifier ?? "com.music.audify.ios") + ".credentials") {
        self.service = service
    }

    /// Returns nil only when the requested credential does not exist.
    /// Other Keychain failures are surfaced to the caller.
    func read(account: String) throws -> String? {
        guard !account.isEmpty else { throw StoreError.emptyAccount }
        var query = baseQuery(account: account)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne

        var result: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess else { throw StoreError.keychainStatus(status) }
        guard let data = result as? Data, let value = String(data: data, encoding: .utf8) else {
            throw StoreError.invalidUtf8
        }
        return value
    }

    func write(_ value: String, for account: String) throws {
        guard !account.isEmpty else { throw StoreError.emptyAccount }
        let data = Data(value.utf8)
        let query = baseQuery(account: account)
        let attributes = [kSecValueData as String: data]

        let updateStatus = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
        if updateStatus == errSecSuccess { return }
        guard updateStatus == errSecItemNotFound else {
            throw StoreError.keychainStatus(updateStatus)
        }

        var insert = query
        insert[kSecValueData as String] = data
        insert[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        let addStatus = SecItemAdd(insert as CFDictionary, nil)
        if addStatus == errSecSuccess { return }
        // Another writer may have inserted the same item between update and add.
        if addStatus == errSecDuplicateItem {
            let retryStatus = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
            if retryStatus == errSecSuccess { return }
            throw StoreError.keychainStatus(retryStatus)
        }
        throw StoreError.keychainStatus(addStatus)
    }

    /// Deleting a credential that is already absent is considered successful.
    func delete(for account: String) throws {
        guard !account.isEmpty else { throw StoreError.emptyAccount }
        let status = SecItemDelete(baseQuery(account: account) as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else {
            throw StoreError.keychainStatus(status)
        }
    }

    private func baseQuery(account: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecAttrSynchronizable as String: false,
        ]
    }
}
