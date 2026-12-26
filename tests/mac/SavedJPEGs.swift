import AppKit

/// Optional A6300 integration fixtures. Use separate test files, never an active photo folder.
enum SavedJPEGs {
    static func check(_ root: String, output: URL, recipe: Adjustments) throws {
        let folder = URL(fileURLWithPath: root)
        let scratch = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: scratch, withIntermediateDirectories: false)
        defer { try? FileManager.default.removeItem(at: scratch) }
        let expected = ["landscape.DNG": (4480, 3840), "portrait.DNG": (3840, 4480),
                        "camera.ARW": (4480, 3840), "photo.JPG": (4480, 3840)]
        for (file, (width, height)) in expected {
            try autoreleasepool {
                let source = scratch.appendingPathComponent(file)
                try FileManager.default.copyItem(at: folder.appendingPathComponent(file), to: source)
                let frame = Frame(roll: 1, number: 1, files: [source], date: .now)
                let sidecar = Sidecar(frame)
                _ = try sidecar.load()
                try sidecar.store(recipe)
                let reopened = try Sidecar(frame).load()
                precondition(reopened == recipe && (sidecar.xmp == nil) == (file == "photo.JPG"))
                if file == "landscape.DNG" {
                    let record = try Data(contentsOf: sidecar.xmp!)
                    try record.write(to: output.appendingPathComponent("landscape.xmp"))
                }
                let renderer = try Renderer(frame, resources: folder)
                let proxy = try renderer.preview(recipe)
                precondition(max(proxy.width, proxy.height) < 1450)
                let target = try renderer.save(recipe)
                defer { try? FileManager.default.removeItem(at: target) }
                guard let saved = CGImageSourceCreateWithURL(target as CFURL, nil),
                      let image = CGImageSourceCreateImageAtIndex(saved, 0, nil) else {
                    fatalError("JPEG did not decode")
                }
                print("JPEG from \(file)  \(image.width) × \(image.height)")
                precondition(image.width == width && image.height == height)
                let same = try renderer.save(reopened)
                precondition(same == target, "Identical rendering stored twice")
                if file == "landscape.DNG" {
                    var next = recipe
                    next.stock = .trix
                    let other = try renderer.save(next)
                    defer { try? FileManager.default.removeItem(at: other) }
                    precondition(other.lastPathComponent == "landscape-Edit-2.jpg")
                    precondition(FileManager.default.fileExists(atPath: target.path))
                    for stock in Stock.allCases {
                        next.stock = stock
                        let proof = try renderer.preview(next)
                        let data = NSBitmapImageRep(cgImage: proof)
                        let jpeg = data.representation(using: .jpeg, properties: [.compressionFactor: 0.94])!
                        try jpeg.write(to: output.appendingPathComponent(stock.rawValue + ".jpg"))
                    }
                }
            }
        }
    }
}
