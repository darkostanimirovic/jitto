import CoreImage
import Foundation

enum Stock: String, CaseIterable, Codable {
    case neutral, portra, ektar, gold, provia, velvia, trix

    var name: String {
        switch self {
        case .neutral: return "No film"
        case .portra: return "Kodak Portra 400"
        case .ektar: return "Kodak Ektar 100"
        case .gold: return "Kodak Gold 200"
        case .provia: return "Fujifilm Provia 100F"
        case .velvia: return "Fujifilm Velvia 50"
        case .trix: return "Kodak Tri-X 400"
        }
    }
}

/// A serial render session keeps only its current 65³ transform and grain response.
final class Darkroom {
    private let structure: CIColorKernel
    private let shape: CIColorKernel
    private let emulsion: CIKernel
    private var table: Table?

    init() throws {
        guard let url = Bundle.main.url(forResource: "Darkroom", withExtension: "metallib")
        else { throw PhotoError.stock }
        let library = try Data(contentsOf: url)
        structure = try CIColorKernel(functionName: "structure", fromMetalLibraryData: library)
        shape = try CIColorKernel(functionName: "shape", fromMetalLibraryData: library)
        emulsion = try CIKernel(functionName: "emulsion", fromMetalLibraryData: library)
    }

    func apply(_ recipe: Adjustments, to input: CIImage, seed: Int) throws -> CIImage {
        var image = recipe.apply(to: input)
        let extent = image.extent
        let scale = Float(min(extent.width, extent.height) / 3840)
        if recipe.structure != 0 {
            let mean = image.clampedToExtent().applyingGaussianBlur(sigma: 18 * Double(scale)).cropped(to: extent)
            guard let adjusted = structure.apply(extent: extent, arguments: [image, mean, recipe.structure / 100])
            else { throw PhotoError.stock }
            image = adjusted
        }
        if recipe.stock == .neutral { return image }
        if table?.stock != recipe.stock { table = try Table(recipe.stock) }
        guard let table, let mapped = shape.apply(extent: extent, arguments: [image]) else { throw PhotoError.stock }
        let print = mapped.applyingFilter("CIColorCube", parameters: [
            "inputCubeDimension": Table.side, "inputCubeData": table.cube
        ])
        guard recipe.grain else { return print }
        let response = table.response
        let chroma: Float = recipe.stock == .trix ? 0 : 0.22
        guard let final = emulsion.apply(extent: extent,
            roiCallback: { index, rect in index == 0 ? rect : response.extent },
            arguments: [print, response, scale, Float(seed), chroma]) else { throw PhotoError.stock }
        return final
    }

    private struct Table {
        static let side = 65
        let stock: Stock
        let cube: Data
        let response: CIImage

        init(_ stock: Stock) throws {
            self.stock = stock
            let count = Self.side * Self.side * Self.side
            let bytes = count * 3 * 2
            guard let url = Bundle.main.url(forResource: stock.rawValue, withExtension: "rgb", subdirectory: "Stocks"),
                  let packed = try? Data(contentsOf: url, options: .mappedIfSafe),
                  packed.count == bytes + 256 * 4 else { throw PhotoError.stock }
            // Core Image requires linear, premultiplied RGBA float texels, red changing fastest.
            var data = Data(count: count * 16)
            packed.withUnsafeBytes { input in
                let src = input.bindMemory(to: UInt16.self)
                data.withUnsafeMutableBytes { output in
                    let dst = output.bindMemory(to: Float.self)
                    for i in 0..<count {
                        dst[4*i] = Float(src[3*i]) / 65535
                        dst[4*i+1] = Float(src[3*i+1]) / 65535
                        dst[4*i+2] = Float(src[3*i+2]) / 65535
                        dst[4*i+3] = 1
                    }
                }
            }
            cube = data
            response = CIImage(bitmapData: packed.subdata(in: bytes..<packed.count), bytesPerRow: 1024,
                               size: CGSize(width: 256, height: 1), format: .Rf, colorSpace: nil)
        }
    }
}
