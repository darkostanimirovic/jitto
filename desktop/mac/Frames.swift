import AppKit
import ImageIO

/// The same exposure can have three representations. Only list it once.
struct Frame: Identifiable {
    let roll: Int
    let number: Int
    let files: [URL]
    let date: Date

    var id: URL { files[0] }
    var rollLabel: String { String(format: "Roll %02d", roll) }
    var label: String { String(format: "Frame %02d", number) }
    var formats: String { files.map(\.pathExtension).joined(separator: " · ") }
    var previewOrder: [URL] { ["JPG", "ARW", "DNG"].compactMap { ext in files.first { $0.pathExtension == ext } } }

    private static let rollKeys: Set<URLResourceKey> = [.isDirectoryKey, .isSymbolicLinkKey, .contentModificationDateKey]

    private static func rollInfo(_ url: URL) -> (URL, Int, Date)? {
        let name = url.lastPathComponent
        guard name.count == 8, name.first == "R", let roll = Int(name.dropFirst()), roll > 0,
              name == String(format: "R%07d", roll),
              let info = try? url.resourceValues(forKeys: rollKeys),
              info.isDirectory == true, info.isSymbolicLink == false else { return nil }
        return (url, roll, info.contentModificationDate ?? .distantPast)
    }

    /// Read only the selected roll, even when it is older than the five in the popover.
    static func importedRoll(containing file: URL, in library: URL) throws -> [Frame] {
        guard file.isFileURL else { return [] }
        let folder = file.deletingLastPathComponent()
        let root = folder.deletingLastPathComponent().resolvingSymlinksInPath()
        guard root.path == library.resolvingSymlinksInPath().path,
              let (url, number, date) = rollInfo(folder) else { return [] }
        return try frames(in: url, roll: number, date: date)
    }

    static func selected(_ urls: [URL], in library: URL) throws -> Frame? {
        guard let first = urls.first, urls.allSatisfy({ $0.isFileURL }) else { return nil }
        let requested = Set(urls.map { $0.standardizedFileURL.path })
        return try importedRoll(containing: first, in: library).first { frame in
            requested.isSubset(of: Set(frame.files.map { $0.standardizedFileURL.path }))
        }
    }

    private static func frames(in url: URL, roll: Int, date: Date) throws -> [Frame] {
        let manager = FileManager.default
        var frames: [Frame] = []
        let keys: Set<URLResourceKey> = [.isRegularFileKey, .isSymbolicLinkKey, .fileSizeKey, .creationDateKey]
        let entries = try manager.contentsOfDirectory(at: url, includingPropertiesForKeys: Array(keys),
                                                      options: .skipsHiddenFiles)
        let names = Dictionary(grouping: entries, by: \.lastPathComponent)
        for n in 1...10 {
            let stem = String(format: "F%02d.", n)
            var files: [URL] = []
            var created: Date?
            for ext in ["DNG", "JPG", "ARW"] {
                guard let file = names[stem + ext]?.first,
                      let info = try? file.resourceValues(forKeys: keys),
                      info.isRegularFile == true, info.isSymbolicLink == false,
                      (info.fileSize ?? 0) > 0 else { continue }
                files.append(file)
                if let timestamp = info.creationDate { created = min(created ?? timestamp, timestamp) }
            }
            if !files.isEmpty {
                frames.append(Frame(roll: roll, number: n, files: files, date: created ?? date))
            }
        }
        return frames
    }

    /// Browse completed outputs only. Never descend into Originals or traverse symlinks.
    static func recent(in folder: URL) throws -> [Frame] {
        let manager = FileManager.default
        guard manager.fileExists(atPath: folder.path) else { return [] }
        var rolls: [(URL, Int, Date)] = []
        let candidates = try manager.contentsOfDirectory(at: folder, includingPropertiesForKeys: Array(rollKeys),
                                                       options: .skipsHiddenFiles)
        for url in candidates {
            if let info = rollInfo(url) { rolls.append(info) }
        }
        rolls.sort { $0.2 == $1.2 ? $0.1 > $1.1 : $0.2 > $1.2 }
        var frames: [Frame] = []
        for (url, roll, date) in rolls.prefix(5) {
            frames.append(contentsOf: try Self.frames(in: url, roll: roll, date: date))
        }
        // Visit recently imported rolls last, keeping each roll in exposure order.
        let latest = Dictionary(grouping: frames, by: \.roll).mapValues {
            $0.map(\.date).max() ?? .distantPast
        }
        return frames.sorted {
            (latest[$0.roll]!, $0.roll, $0.number) < (latest[$1.roll]!, $1.roll, $1.number)
        }
    }
}

enum Thumbnail {
    private static let options: [CFString: Any] = [
        kCGImageSourceShouldCache: false, kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true, kCGImageSourceThumbnailMaxPixelSize: 640
    ]

    static func read(_ frame: Frame) -> NSImage? {
        for file in frame.previewOrder {
            if file.pathExtension == "ARW" {
                if let photo = embedded(file) { return photo }
                continue
            }
            if let src = CGImageSourceCreateWithURL(file as CFURL, options as CFDictionary),
               let cg = CGImageSourceCreateThumbnailAtIndex(src, 0, options as CFDictionary) {
                return NSImage(cgImage: cg, size: .zero)
            }
        }
        return nil
    }

    // ImageIO rejects the altered Sony RAW dimensions. Read the bounded in-file JPEG
    // and use the enclosing TIFF orientation. Never read the sensor strip for a preview.
    private static func embedded(_ url: URL) -> NSImage? {
        guard let handle = try? FileHandle(forReadingFrom: url) else { return nil }
        defer { try? handle.close() }
        func chunk(_ offset: Int, _ length: Int) -> [UInt8]? {
            guard offset >= 0, length > 0, offset + length <= 4194304,
                  (try? handle.seek(toOffset: UInt64(offset))) != nil,
                  let data = try? handle.read(upToCount: length), data.count == length else { return nil }
            return Array(data)
        }
        func word(_ b: [UInt8], _ i: Int) -> Int { Int(b[i]) | (Int(b[i+1]) << 8) }
        func long(_ b: [UInt8], _ i: Int) -> Int { word(b, i) | (word(b, i+2) << 16) }
        guard let header = chunk(0, 8), long(header, 0) == 0x002a4949 else { return nil }
        let offset = long(header, 4)
        guard let count = chunk(offset, 2), word(count, 0) <= 256,
              let entries = chunk(offset + 2, word(count, 0) * 12) else { return nil }
        var start = 0, length = 0, rotation = 1
        for i in stride(from: 0, to: entries.count, by: 12) where long(entries, i+4) == 1 {
            switch word(entries, i) {
            case 274: rotation = word(entries, i+8)
            case 513: start = long(entries, i+8)
            case 514: length = long(entries, i+8)
            default: break
            }
        }
        guard start > 0, length > 0, start + length <= 4194304,
              (try? handle.seek(toOffset: UInt64(start))) != nil,
              let data = try? handle.read(upToCount: length), data.count == length,
              let src = CGImageSourceCreateWithData(data as CFData, nil),
              let image = CGImageSourceCreateThumbnailAtIndex(src, 0, options as CFDictionary) else { return nil }
        let degrees: CGFloat = rotation == 3 ? 180 : rotation == 6 ? -90 : rotation == 8 ? 90 : 0
        if degrees == 0 { return NSImage(cgImage: image, size: .zero) }
        let portrait = rotation == 6 || rotation == 8
        let width = portrait ? image.height : image.width, height = portrait ? image.width : image.height
        guard let canvas = CGContext(data: nil, width: width, height: height, bitsPerComponent: 8,
                                     bytesPerRow: 0, space: CGColorSpaceCreateDeviceRGB(),
                                     bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return nil }
        canvas.translateBy(x: CGFloat(width)/2, y: CGFloat(height)/2)
        canvas.rotate(by: degrees * .pi / 180)
        canvas.draw(image, in: CGRect(x: -image.width/2, y: -image.height/2, width: image.width, height: image.height))
        guard let cg = canvas.makeImage() else { return nil }
        return NSImage(cgImage: cg, size: .zero)
    }
}

final class ContactSheet: ObservableObject {
    @Published private(set) var frames: [Frame] = []
    @Published private(set) var index = 0
    @Published private(set) var image: NSImage?
    @Published private(set) var loading = false
    @Published private(set) var issue: String?
    var frame: Frame? { frames.indices.contains(index) ? frames[index] : nil }
    private var generation = 0
    private let reader: OperationQueue = {
        let queue = OperationQueue()
        queue.maxConcurrentOperationCount = 1
        queue.qualityOfService = .userInitiated
        return queue
    }()
    private let cache: NSCache<NSURL, NSImage> = {
        let cache = NSCache<NSURL, NSImage>()
        cache.countLimit = 5
        cache.totalCostLimit = 8 * 1024 * 1024
        return cache
    }()

    func close() {
        reader.cancelAllOperations()
        generation += 1
        cache.removeAllObjects()
        image = nil
        frames = []
        loading = false
        issue = nil
    }

    func refresh(_ url: URL) {
        close()
        loading = true
        let token = generation
        reader.addOperation { [weak self] in
            let list = try? Frame.recent(in: url)
            DispatchQueue.main.async {
                guard let self, self.generation == token else { return }
                self.loading = false
                guard let list else { self.issue = "Check photo folder access"; return }
                self.frames = list
                if !list.isEmpty { self.select(list.count - 1) }
            }
        }
    }

    func select(_ newIndex: Int) {
        guard frames.indices.contains(newIndex) else { return }
        generation += 1
        let token = generation
        reader.cancelAllOperations()
        index = newIndex
        issue = nil
        let photo = frames[index]
        image = cache.object(forKey: photo.id as NSURL)
        loading = image == nil
        guard loading else { return }
        reader.addOperation { [weak self] in
            let result = autoreleasepool { Thumbnail.read(photo) }
            DispatchQueue.main.async {
                guard let self, self.generation == token else { return }
                self.loading = false
                self.image = result
                if let result {
                    self.cache.setObject(result, forKey: photo.id as NSURL, cost: 640 * 640 * 4)
                } else { self.issue = "Preview unavailable" }
            }
        }
    }

    #if SNAPSHOT
    func fixture(_ list: [Frame]) {
        frames = list
        index = max(0, list.count - 1)
        if let frame { image = Thumbnail.read(frame) }
    }
    #endif
}
