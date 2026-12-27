import AppKit
import CoreImage
import ImageIO

struct Adjustments: Equatable, Codable {
    var stock = Stock.neutral
    var grain = true
    var structure = 0.0
    var exposure = 0.0
    var warmth = 0.0
    var highlights = 0.0
    var shadows = 0.0

    func apply(to source: CIImage) -> CIImage {
        var image = source
        if exposure != 0 {
            image = image.applyingFilter("CIExposureAdjust", parameters: ["inputEV": exposure])
        }
        if warmth != 0 {
            image = image.applyingFilter("CITemperatureAndTint", parameters: [
                "inputNeutral": CIVector(x: 6500 + warmth * 25, y: 0),
                "inputTargetNeutral": CIVector(x: 6500, y: 0)
            ])
        }
        if highlights != 0 || shadows != 0 {
            image = image.applyingFilter("CIHighlightShadowAdjust", parameters: [
                "inputHighlightAmount": 1 - highlights / 100, "inputShadowAmount": shadows / 100
            ])
        }
        return image.cropped(to: source.extent)
    }
}

enum PhotoError: LocalizedError {
    case decode, conversion, stock
    var errorDescription: String? {
        switch self {
        case .decode: return "Couldn’t read the full image. Check the imported file."
        case .conversion: return "Couldn’t open this ARW. Check the DNG converter and try again."
        case .stock: return "Couldn’t load the film profile. Rebuild Jitto Lab with its film resources."
        }
    }
}

/// Confine the context, preview and temporary RAW conversion to one serial worker.
final class Renderer {
    private let context: CIContext = {
        var options: [CIContextOption: Any] = [.cacheIntermediates: false,
            .workingColorSpace: CGColorSpace(name: CGColorSpace.extendedLinearSRGB)!]
        if #available(macOS 14.0, *) { options[.memoryTarget] = 128 }
        return CIContext(options: options)
    }()
    private let rgb = CGColorSpace(name: CGColorSpace.sRGB)!
    private let source: URL
    private let temporary: URL?
    private var proxy: CIImage?
    private var linear = false
    private let studio: Darkroom
    private let seed: Int
    private let base: URL

    init(_ frame: Frame, resources: URL? = Bundle.main.resourceURL) throws {
        studio = try Darkroom()
        seed = (frame.roll * 10 + frame.number) % 16_777_216
        base = frame.id.deletingPathExtension()
        // Develop the mosaic even for RAW + JPEG. The Sony preview is only for browsing.
        let raw = frame.files.first { ["DNG", "ARW"].contains($0.pathExtension) }
        guard let arw = raw, arw.pathExtension == "ARW" else {
            source = raw ?? frame.id
            temporary = nil
            return
        }
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: false,
                                                attributes: [.posixPermissions: 0o700])
        temporary = directory
        source = directory.appendingPathComponent("frame.DNG")
        do {
            try Self.convert(arw, to: source, resources: resources)
        } catch {
            try? FileManager.default.removeItem(at: directory)
            throw PhotoError.conversion
        }
    }

    deinit {
        if let temporary { try? FileManager.default.removeItem(at: temporary) }
    }

    private static func convert(_ arw: URL, to dng: URL, resources: URL?) throws {
        guard let resources else { throw PhotoError.conversion }
        let path = try String(contentsOf: resources.appendingPathComponent("python-path"), encoding: .utf8)
            .trimmingCharacters(in: .newlines)
        let task = Process(), input = Pipe(), result = Pipe()
        task.executableURL = URL(fileURLWithPath: path)
        task.arguments = [resources.appendingPathComponent("dng.py").path, "--pipe"]
        task.standardInput = input
        task.standardOutput = result
        try task.run()
        let line = [arw, dng].map { Data($0.path.utf8).base64EncodedString() }.joined(separator: " ") + "\n"
        let writer = input.fileHandleForWriting
        do {
            defer { try? writer.close() }
            try writer.write(contentsOf: Data(line.utf8))
        }
        let output = result.fileHandleForReading.readDataToEndOfFile()
        task.waitUntilExit()
        guard task.terminationStatus == 0, output == Data("OK\n".utf8) else { throw PhotoError.conversion }
    }

    private func decode(small: Bool, film: Bool) throws -> CIImage {
        if small, linear == film, let proxy { return proxy }
        let image: CIImage
        if source.pathExtension == "DNG" {
            guard let raw = CIRAWFilter(imageURL: source) else { throw PhotoError.decode }
            if film {
                raw.boostAmount = 0
                if raw.isLocalToneMapSupported { raw.localToneMapAmount = 0 }
            } else {
                NeutralBaseline.apply(to: raw)
            }
            if small { raw.scaleFactor = Float(min(1, 1440 / max(raw.nativeSize.width, raw.nativeSize.height))) }
            guard let mosaic = raw.outputImage else { throw PhotoError.decode }
            image = mosaic
        } else {
            guard let jpeg = CIImage(contentsOf: source, options: [.applyOrientationProperty: true])
            else { throw PhotoError.decode }
            let scale = small ? min(1, 1440 / max(jpeg.extent.width, jpeg.extent.height)) : 1
            image = jpeg.transformed(by: CGAffineTransform(scaleX: scale, y: scale))
        }
        guard small else { return image }
        // Materialize the working image once. Slider changes never reprocess the full mosaic.
        guard let reduced = context.createCGImage(image, from: image.extent.integral, format: .RGBAh,
                                                  colorSpace: CGColorSpace(name: CGColorSpace.extendedLinearSRGB)!)
        else { throw PhotoError.decode }
        let base = CIImage(cgImage: reduced)
        linear = film
        proxy = base
        return base
    }

    func preview(_ recipe: Adjustments) throws -> CGImage {
        let image = try studio.apply(recipe, to: decode(small: true, film: recipe.stock != .neutral), seed: seed)
        guard let result = context.createCGImage(image, from: image.extent, format: .RGBA8, colorSpace: rgb)
        else { throw PhotoError.decode }
        return result
    }

    func save(_ recipe: Adjustments) throws -> URL {
        let manager = FileManager.default
        let folder = base.deletingLastPathComponent()
        let file = folder.appendingPathComponent(".roll67-\(UUID()).jpg")
        defer { try? manager.removeItem(at: file); context.clearCaches() }
        let source = try decode(small: false, film: recipe.stock != .neutral)
        let image = try studio.apply(recipe, to: source, seed: seed)
        let quality = CIImageRepresentationOption(rawValue: kCGImageDestinationLossyCompressionQuality as String)
        try context.writeJPEGRepresentation(of: image, to: file, colorSpace: rgb, options: [quality: 0.95])
        guard let check = CGImageSourceCreateWithURL(file as CFURL, nil),
              CGImageSourceGetStatus(check) == .statusComplete else { throw PhotoError.decode }
        // Never occupy a camera filename, overwrite a prior edit, or store an identical rendering twice.
        var suffix = 1
        while true {
            let version = suffix == 1 ? "" : "-\(suffix)"
            let url = folder.appendingPathComponent(base.lastPathComponent + "-Edit" + version + ".jpg")
            if !manager.fileExists(atPath: url.path) {
                try manager.moveItem(at: file, to: url)
                return url
            }
            if (try? url.resourceValues(forKeys: [.isSymbolicLinkKey]).isSymbolicLink) == false,
               manager.contentsEqual(atPath: file.path, andPath: url.path) { return url }
            suffix += 1
        }
    }
}
