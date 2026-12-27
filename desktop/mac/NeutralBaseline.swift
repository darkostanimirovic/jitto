import CoreImage
import ImageIO

/// Core Image's baseline for the original ARW disappears in our untagged DNG.
/// Measured on macOS 26.6.2 with the originals in tests/sony_raw.py.
enum NeutralBaseline {
    static func correction(in metadata: NSDictionary?, current: Float) -> Float? {
        guard current == 0, metadata?[kCGImagePropertyDNGBaselineExposure] == nil,
              let model = metadata?[kCGImagePropertyDNGUniqueCameraModel] as? String else { return nil }
        switch model {
        case "Sony ILCE-6300 Jitto": return 0.4
        case "Sony ILCE-6500 Jitto", "Sony ILCE-6000 Jitto", "Sony ILCE-7 Jitto": return 0.35
        default: return nil
        }
    }

    static func apply(to raw: CIRAWFilter) {
        let metadata = (raw.properties as NSDictionary)[kCGImagePropertyDNGDictionary] as? NSDictionary
        if let value = correction(in: metadata, current: raw.baselineExposure) { raw.baselineExposure = value }
    }
}
