import CoreImage
import Foundation

enum FilmChecks {
    static func run() throws {
        for model in ["ILCE-6300", "ILCE-6500", "ILCE-6000", "ILCE-7"] {
            let name = "Sony \(model) Jitto"
            let expected: Float = model == "ILCE-6300" ? 0.4 : 0.35
            let untagged: NSDictionary = ["UniqueCameraModel": name]
            let tagged: NSDictionary = ["UniqueCameraModel": name, "BaselineExposure": 0]
            precondition(NeutralBaseline.correction(in: untagged, current: 0) == expected)
            precondition(NeutralBaseline.correction(in: untagged, current: 0.1) == nil)
            precondition(NeutralBaseline.correction(in: tagged, current: 0) == nil)
        }
        precondition(NeutralBaseline.correction(in: nil, current: 0) == nil)
        precondition(NeutralBaseline.correction(in: ["UniqueCameraModel": "Sony ILCE-7M2 Jitto"], current: 0) == nil)
        print("PASS neutral RAW baselines only for measured, untagged Jitto DNGs")
        // Independent linear RGB answers from the spectral model for gray and warm / blue patches.
        let references: [(Stock, [Float])] = [
            (.portra, [0.2176,0.2177,0.2176, 0.5830,0.2835,0.1533, 0.1096,0.2286,0.6358]),
            (.ektar,  [0.2207,0.2208,0.2208, 0.6895,0.2950,0.1322, 0.0783,0.2512,0.7458]),
            (.gold,   [0.2208,0.2208,0.2208, 0.6574,0.3016,0.1317, 0.1409,0.2200,0.6702]),
            (.provia, [0.1687,0.1885,0.1967, 0.4687,0.2884,0.1741, 0.0977,0.0883,0.3790]),
            (.velvia, [0.1575,0.2044,0.2113, 0.4698,0.3022,0.1689, 0.0825,0.0954,0.5087]),
            (.trix,   [0.1084,0.1084,0.1084, 0.1381,0.1381,0.1381, 0.3828,0.3828,0.3828])
        ]
        let linear = CGColorSpace(name: CGColorSpace.extendedLinearSRGB)!
        let context = CIContext(options: [.workingColorSpace: linear, .cacheIntermediates: false])
        let studio = try Darkroom()
        func patch(_ red: CGFloat, _ green: CGFloat, _ blue: CGFloat) -> CIImage {
            let color = CIColor(red: red, green: green, blue: blue, alpha: 1, colorSpace: linear)!
            return CIImage(color: color).cropped(to: CGRect(x: 0, y: 0, width: 4480, height: 3840))
        }
        func samples(_ image: CIImage, _ recipe: Adjustments, count: Int = 1) throws -> [Float] {
            let output = try studio.apply(recipe, to: image, seed: 25)
            var buffer = [Float](repeating: 0, count: count * 4)
            context.render(output, toBitmap: &buffer, rowBytes: count * 16,
                           bounds: CGRect(x: 100, y: 100, width: count, height: 1), format: .RGBAf, colorSpace: linear)
            return buffer
        }
        let gray = patch(0.18, 0.18, 0.18)
        for (stock, expected) in references {
            let recipe = Adjustments(stock: stock, grain: false)
            let rendered = try [gray, patch(0.51, 0.21, 0.12), patch(0.1, 0.07, 0.64)].flatMap {
                try samples($0, recipe).prefix(3)
            }
            let error = zip(rendered, expected).map { abs($0 - $1) }.max()!
            precondition(error < 0.012, "Film transform \(stock) RGB error \(error)")
            let noisy = try samples(gray, Adjustments(stock: stock), count: 256)
            let again = try samples(gray, Adjustments(stock: stock), count: 256)
            precondition(noisy == again && abs(noisy[0] - noisy[4]) > 0.00001)
            if stock == .trix {
                precondition(noisy[0] == noisy[1] && noisy[0] == noisy[2])
            }
        }
        let dark = patch(0.08, 0.08, 0.08).cropped(to: CGRect(x: 95, y: 95, width: 11, height: 11))
        let detail = dark.composited(over: gray)
        let increased = try samples(detail, Adjustments(structure: 60))[0]
        let decreased = try samples(detail, Adjustments(structure: -60))[0]
        let flat = try samples(gray, Adjustments(structure: 100))[0]
        precondition(increased < 0.08 && decreased > 0.08 && abs(flat - 0.18) < 0.001)
        print("PASS six film transforms, repeatable grain, monochrome and local contrast")
    }
}
