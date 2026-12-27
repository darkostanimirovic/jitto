import CoreImage
import ImageIO

/// Core Image applies a 0.4 EV baseline to Sony's α6300 ARW. The cropped DNG
/// carries the same samples, but loses Apple's model-specific default.
enum NeutralBaseline {
    static func missing(in metadata: NSDictionary?, current: Float) -> Bool {
        current == 0 &&
        metadata?[kCGImagePropertyDNGUniqueCameraModel] as? String == "Sony ILCE-6300 Roll67" &&
        metadata?[kCGImagePropertyDNGBaselineExposure] == nil
    }

    static func apply(to raw: CIRAWFilter) {
        let metadata = (raw.properties as NSDictionary)[kCGImagePropertyDNGDictionary] as? NSDictionary
        if missing(in: metadata, current: raw.baselineExposure) { raw.baselineExposure = 0.4 }
    }
}
