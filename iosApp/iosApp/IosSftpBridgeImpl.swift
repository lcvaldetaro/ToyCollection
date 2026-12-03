import Foundation
import Citadel
import NIO
import NIOSSH
import CryptoKit
import composeApp

/// Bridges Kotlin's `IosHostKeyDecision` interface (`decide(accepted: Bool) -> Void`) back to Swift
/// without triggering Kotlin/Native's nested-closure `KotlinUnit` return-type mismatch (BUG-016).
private final class HostKeyDecisionBox: NSObject, IosHostKeyDecision {
    private let onDecide: (Bool) -> Void

    init(onDecide: @escaping (Bool) -> Void) {
        self.onDecide = onDecide
    }

    func decide(accepted: Bool) {
        onDecide(accepted)
    }
}

/// Custom host-key validator that computes the server public key's fingerprint
/// and delegates trust verification to Kotlin (`onHostKeyUnverified` dialog).
private final class ToyDbHostKeyValidator: NIOSSHClientServerAuthenticationDelegate {
    private let hostname: String
    private let port: Int32
    private let approvedFingerprints: Set<String>
    private let verifyHostKey: (String, KotlinInt, String, any IosHostKeyDecision) -> Void

    init(
        hostname: String,
        port: Int32,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void
    ) {
        self.hostname = hostname
        self.port = port
        self.approvedFingerprints = Set(approvedFingerprints)
        self.verifyHostKey = verifyHostKey
    }

    /// Same format as sshj SecurityUtils.getFingerprint (Android/Desktop): MD5 of the key blob,
    /// lowercase hex pairs joined by ":" (BUG-011).
    private static func computeFingerprint(hostKey: NIOSSHPublicKey) -> String {
        var buffer = ByteBufferAllocator().buffer(capacity: 256)
        _ = hostKey.write(to: &buffer)
        let digest = Insecure.MD5.hash(data: Data(buffer.readableBytesView))
        return digest.map { String(format: "%02x", $0) }.joined(separator: ":")
    }

    func validateHostKey(hostKey: NIOSSHPublicKey, validationCompletePromise: EventLoopPromise<Void>) {
        let fingerprint = Self.computeFingerprint(hostKey: hostKey)
        if approvedFingerprints.contains(fingerprint) {
            validationCompletePromise.succeed(())
            return
        }
        DispatchQueue.global(qos: .userInitiated).async { [hostname, port, verifyHostKey] in
            let decisionBox = HostKeyDecisionBox { accepted in
                if accepted {
                    validationCompletePromise.succeed(())
                } else {
                    validationCompletePromise.fail(NSError(
                        domain: "ToyDbSftp",
                        code: -1001,
                        userInfo: [NSLocalizedDescriptionKey: "Host key verification rejected for \(hostname)"]
                    ))
                }
            }
            verifyHostKey(hostname, KotlinInt(int: port), fingerprint, decisionBox)
        }
    }
}

final class IosSftpBridgeImpl: NSObject, IosSftpBridge {

    private func connectAndRun<T>(
        host: String,
        port: Int32,
        username: String,
        password: String,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
        work: @escaping (SFTPClient) async throws -> T
    ) async throws -> T {
        let validator = ToyDbHostKeyValidator(
            hostname: host,
            port: port,
            approvedFingerprints: approvedFingerprints,
            verifyHostKey: verifyHostKey
        )
        let client = try await SSHClient.connect(
            host: host,
            port: Int(port),
            authenticationMethod: .passwordBased(username: username, password: password),
            hostKeyValidator: .custom(validator),
            reconnect: .never,
            algorithms: .all
        )
        do {
            let result = try await client.withSFTP { sftp in
                try await work(sftp)
            }
            try? await client.close()
            return result
        } catch {
            try? await client.close()
            throw error
        }
    }

    private func ensureRemoteDirectory(_ sftp: SFTPClient, remoteDir: String) async {
        let trimmed = remoteDir.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let isAbsolute = trimmed.hasPrefix("/")
        let parts = trimmed.split(separator: "/").map(String.init)
        var current = isAbsolute ? "" : "."
        for part in parts {
            current = current.isEmpty ? "/\(part)" : (current == "." ? part : "\(current)/\(part)")
            do {
                _ = try await sftp.getAttributes(at: current)
            } catch {
                try? await sftp.createDirectory(atPath: current)
            }
        }
    }

    func testConnection(
        host: String,
        port: Int32,
        username: String,
        password: String,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
        onComplete: @escaping (String?) -> Void
    ) {
        Task.detached {
            do {
                try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { _ in () }
                onComplete(nil)
            } catch {
                onComplete(error.localizedDescription)
            }
        }
    }

    func listRemoteFiles(
        host: String,
        port: Int32,
        username: String,
        password: String,
        remoteDir: String,
        treatMissingDirAsEmpty: Bool,
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
        onComplete: @escaping ([IosRemoteFileInfo]?, String?) -> Void
    ) {
        Task.detached {
            do {
                let files: [IosRemoteFileInfo] = try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { sftp in
                    let trimmedDir = remoteDir.trimmingCharacters(in: .whitespacesAndNewlines)
                    let targetDir = trimmedDir.isEmpty ? "." : trimmedDir
                    do {
                        let messages = try await sftp.listDirectory(atPath: targetDir)
                        var out: [IosRemoteFileInfo] = []
                        for msg in messages {
                            for comp in msg.components {
                                let name = comp.filename
                                if name == "." || name == ".." { continue }
                                let size = Int64(comp.attributes.size ?? 0)
                                let mtime = Int64(comp.attributes.accessModificationTime?.modificationTime.timeIntervalSince1970 ?? 0)
                                let perms = comp.attributes.permissions ?? 0
                                // S_IFMT = 0xF000, S_IFREG = 0x8000 (match sshj isRegularFile; exclude directories, symlinks, FIFOs).
                                let modeType = perms & 0xF000
                                let isReg = modeType != 0 ? (modeType == 0x8000) : comp.longname.hasPrefix("-")
                                out.append(IosRemoteFileInfo(
                                    name: name,
                                    isRegularFile: isReg,
                                    size: size,
                                    mtimeSec: mtime
                                ))
                            }
                        }
                        return out
                    } catch {
                        if treatMissingDirAsEmpty {
                            return []
                        }
                        throw error
                    }
                }
                onComplete(files, nil)
            } catch {
                onComplete(nil, error.localizedDescription)
            }
        }
    }

    func uploadFiles(
        host: String,
        port: Int32,
        username: String,
        password: String,
        remoteDir: String,
        filePairs: [KotlinPair<NSString, NSString>],
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
        onFileUploaded: @escaping (KotlinInt, KotlinInt) -> Void,
        onComplete: @escaping (String?) -> Void
    ) {
        Task.detached {
            do {
                try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { sftp in
                    await self.ensureRemoteDirectory(sftp, remoteDir: remoteDir)
                    let total = Int32(filePairs.count)
                    for (idx, pair) in filePairs.enumerated() {
                        let localPath = (pair.first as String?) ?? ""
                        let remotePath = (pair.second as String?) ?? ""
                        let localURL = URL(fileURLWithPath: localPath)
                        let handle = try FileHandle(forReadingFrom: localURL)
                        defer { try? handle.close() }
                        try await sftp.withFile(
                            filePath: remotePath,
                            flags: [.write, .create, .truncate]
                        ) { file in
                            var offset: UInt64 = 0
                            while let chunk = try handle.read(upToCount: 32 * 1024), !chunk.isEmpty {
                                var buf = ByteBufferAllocator().buffer(capacity: chunk.count)
                                buf.writeBytes(chunk)
                                try await file.write(buf, at: offset)
                                offset += UInt64(chunk.count)
                            }
                        }
                        // Keep the local modification time on the server, like sshj put() (BUG-010).
                        // Use non-fatal try? so SSH_FXP_SETSTAT-restricted servers do not fail batch uploads (BUG-031).
                        if let values = try? localURL.resourceValues(forKeys: [.contentModificationDateKey]),
                           let mtime = values.contentModificationDate {
                            try? await sftp.setAttributes(
                                at: remotePath,
                                to: SFTPFileAttributes(
                                    accessModificationTime: .init(accessTime: mtime, modificationTime: mtime)
                                )
                            )
                        }
                        onFileUploaded(KotlinInt(int: Int32(idx + 1)), KotlinInt(int: total))
                    }
                }
                onComplete(nil)
            } catch {
                onComplete(error.localizedDescription)
            }
        }
    }

    /// Writes [data] to [path], replacing an existing file (BUG-035).
    /// `Data.write(options: .atomic)` can fail with "an item with the same name already exists" (Cocoa 516)
    /// when the file exists or is created during the write (for example by the HTTP photo download in SyncImage,
    /// or a name that differs only in case on the Simulator's case-insensitive Mac disk).
    static func writeReplacing(_ data: Data, to path: String) throws {
        let fm = FileManager.default
        let target = URL(fileURLWithPath: path)
        let temp = target.deletingLastPathComponent()
            .appendingPathComponent(".\(target.lastPathComponent).\(UUID().uuidString).partial")
        try data.write(to: temp)
        do {
            // POSIX rename(2) replaces an existing target in one atomic step. FileManager.moveItem refuses an
            // existing target, and a delete-then-move leaves a gap in which the HTTP photo download (SyncImage)
            // can create the file again. rename(2) also works when the existing name differs only in case
            // (server has "car1433t0.jpg" and "car1433T0.jpg"; the Simulator's Mac disk is case-insensitive,
            // so both are one local file there and the last file downloaded wins).
            if rename(temp.path, path) != 0 {
                let code = errno
                if code == EEXIST {
                    // Seen only in the Simulator: it refuses to create a name that differs only in case from an
                    // existing file (rename, atomic and plain writes all fail with EEXIST / Cocoa 516), although
                    // the Mac disk itself allows it. Delete the other-case file(s) by their exact names, then rename.
                    // Retry a few times because the HTTP photo download (SyncImage) can create the file again.
                    let folder = target.deletingLastPathComponent()
                    let wanted = target.lastPathComponent
                    for _ in 0..<5 {
                        let clashes = ((try? fm.contentsOfDirectory(atPath: folder.path)) ?? [])
                            .filter { $0 != wanted && $0.caseInsensitiveCompare(wanted) == .orderedSame }
                        for name in clashes {
                            try? fm.removeItem(at: folder.appendingPathComponent(name))
                        }
                        if rename(temp.path, path) == 0 { return }
                    }
                }
                throw NSError(
                    domain: NSPOSIXErrorDomain,
                    code: Int(code),
                    userInfo: [NSLocalizedDescriptionKey:
                        "Cannot save \(target.lastPathComponent): \(String(cString: strerror(code)))"]
                )
            }
        } catch {
            try? fm.removeItem(at: temp)
            throw error
        }
    }

    func downloadFiles(
        host: String,
        port: Int32,
        username: String,
        password: String,
        items: [IosDownloadItem],
        approvedFingerprints: [String],
        verifyHostKey: @escaping (String, KotlinInt, String, any IosHostKeyDecision) -> Void,
        onFileDownloaded: @escaping (KotlinInt, KotlinInt) -> Void,
        onComplete: @escaping (String?) -> Void
    ) {
        Task.detached {
            do {
                try await self.connectAndRun(
                    host: host,
                    port: port,
                    username: username,
                    password: password,
                    approvedFingerprints: approvedFingerprints,
                    verifyHostKey: verifyHostKey
                ) { sftp in
                    let total = Int32(items.count)
                    for (idx, item) in items.enumerated() {
                        let remotePath = item.remotePath
                        let localPath = item.localPath
                        let buffer = try await sftp.withFile(
                            filePath: remotePath,
                            flags: [.read]
                        ) { file in
                            try await file.readAll()
                        }
                        let data = Data(buffer.readableBytesView)
                        try IosSftpBridgeImpl.writeReplacing(data, to: localPath)
                        // Set local modification time directly from item.mtimeSec (already listed via listRemoteFiles)
                        // without ~1,500 redundant sftp.getAttributes(at:) round-trips (BUG-010 & BUG-031).
                        if item.mtimeSec > 0 {
                            let mtime = Date(timeIntervalSince1970: TimeInterval(item.mtimeSec))
                            try? FileManager.default.setAttributes(
                                [.modificationDate: mtime],
                                ofItemAtPath: localPath
                            )
                        }
                        onFileDownloaded(KotlinInt(int: Int32(idx + 1)), KotlinInt(int: total))
                    }
                }
                onComplete(nil)
            } catch {
                onComplete(error.localizedDescription)
            }
        }
    }
}
