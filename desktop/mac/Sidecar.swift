import Foundation

private struct RecipeFile: Codable {
    let version: Int
    let settings: Adjustments

    func validated() throws -> Adjustments {
        guard version == 1,
              (-3...3).contains(settings.exposure),
              (-100...100).contains(settings.warmth),
              (-100...100).contains(settings.structure),
              (0...100).contains(settings.shadows),
              (0...100).contains(settings.highlights) else { throw SidecarError.invalid }
        return settings
    }
}

enum SidecarError: LocalizedError {
    case invalid, changed, unavailable
    var errorDescription: String? {
        switch self {
        case .invalid: return "Unreadable or newer Jitto Lab settings. The file is unchanged."
        case .changed: return "Settings changed elsewhere. Reopen this frame before editing."
        case .unavailable: return "Check the photo folder and its write permissions."
        }
    }
}

/// The native recipe stays independent of XMP rewrites by another editor.
/// All reads and writes for one session run on the same serial queue.
final class Sidecar {
    let url: URL
    let xmp: URL?
    private let source: URL
    private var bytes: Data?
    private var loaded = false
    private(set) var settings = Adjustments()
    private(set) var notice: String?

    init(_ frame: Frame) {
        source = frame.id
        let stem = frame.id.deletingPathExtension()
        url = stem.appendingPathExtension("roll67.json")
        xmp = frame.files.contains { ["ARW", "DNG"].contains($0.pathExtension) }
            ? stem.appendingPathExtension("xmp") : nil
    }

    func load() throws -> Adjustments {
        loaded = false
        let data = try Self.read(url)
        if let data {
            guard let record = try? JSONDecoder().decode(RecipeFile.self, from: data) else {
                throw SidecarError.invalid
            }
            settings = try record.validated()
        } else { settings = Adjustments() }
        bytes = data
        loaded = true
        return settings
    }

    func store(_ new: Adjustments) throws {
        guard loaded else { throw SidecarError.invalid }
        guard new != settings else { return }
        let record = RecipeFile(version: 1, settings: new)
        _ = try record.validated()
        let data = try JSONEncoder().encode(record)
        let oldXMP = bytes == nil ? nil : Self.cameraRaw(settings)
        guard (try? source.resourceValues(forKeys: [.isRegularFileKey, .isSymbolicLinkKey]))
            .map({ $0.isRegularFile == true && $0.isSymbolicLink == false }) == true else {
            throw SidecarError.unavailable
        }
        try Self.publish(data, to: url, replacing: bytes)
        settings = new
        bytes = data
        guard let xmp else { return }
        do {
            let current = try Self.read(xmp)
            // Never take ownership of someone else's metadata, even after an edit here.
            guard current == nil || current == oldXMP else { throw SidecarError.changed }
            let next = Self.cameraRaw(new)
            if current != next { try Self.publish(next, to: xmp, replacing: current) }
            notice = nil
        } catch {
            notice = "Edits saved in Jitto Lab. Camera Raw XMP unchanged."
        }
    }

    // Read only small, regular sidecars. A broken link is still an occupied name.
    private static func read(_ url: URL) throws -> Data? {
        var info = stat()
        if lstat(url.path, &info) != 0 {
            if errno == ENOENT { return nil }
            throw SidecarError.unavailable
        }
        guard info.st_mode & S_IFMT == S_IFREG, info.st_size <= 16384 else { throw SidecarError.invalid }
        let handle = try FileHandle(forReadingFrom: url)
        defer { try? handle.close() }
        let data = try handle.read(upToCount: 16385) ?? Data()
        guard data.count == info.st_size else { throw SidecarError.changed }
        return data
    }

    private static func publish(_ data: Data, to url: URL, replacing previous: Data?) throws {
        let staged = url.deletingLastPathComponent().appendingPathComponent(".roll67-\(UUID()).tmp")
        try data.write(to: staged, options: .withoutOverwriting)
        defer { try? FileManager.default.removeItem(at: staged) }
        guard try read(url) == previous else { throw SidecarError.changed }
        if previous == nil {
            try FileManager.default.moveItem(at: staged, to: url)
        } else {
            _ = try FileManager.default.replaceItemAt(url, withItemAt: staged)
        }
    }

    // The two renderers have different tone curves. Only transfer comparable controls.
    static func cameraRaw(_ edit: Adjustments) -> Data {
        let exposure = String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), edit.exposure)
        let mono = edit.stock == .trix ? "True" : "False"
        let xml = """
        <x:xmpmeta xmlns:x="adobe:ns:meta/">
         <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
          <rdf:Description rdf:about="" xmlns:crs="http://ns.adobe.com/camera-raw-settings/1.0/"
           crs:HasSettings="True" crs:ProcessVersion="11.0"
           crs:Exposure2012="\(exposure)" crs:Highlights2012="\(-Int(edit.highlights.rounded()))"
           crs:Shadows2012="\(Int(edit.shadows.rounded()))" crs:Clarity2012="\(Int(edit.structure.rounded()))"
           crs:ConvertToGrayscale="\(mono)" />
         </rdf:RDF>
        </x:xmpmeta>
        """
        return Data(xml.utf8)
    }
}
