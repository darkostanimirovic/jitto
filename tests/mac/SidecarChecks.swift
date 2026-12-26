import Foundation

enum SidecarChecks {
    static func run(in target: URL, values: Adjustments) throws {
        let files = FileManager.default
        let folder = target.appendingPathComponent("R0000002")
        try files.createDirectory(at: folder, withIntermediateDirectories: true)
        let sources = ["F07.DNG", "F07.JPG", "F07.ARW"].map { folder.appendingPathComponent($0) }
        let original = Data("unchanged".utf8)
        for file in sources { try original.write(to: file) }
        let frame = Frame(roll: 2, number: 7, files: sources, date: .now)
        let storage = Sidecar(frame)
        let initial = try storage.load()
        precondition(initial == Adjustments() && !files.fileExists(atPath: storage.url.path))
        try storage.store(values)
        let xmp = storage.xmp!
        precondition(xmp.lastPathComponent == "F07.xmp")
        precondition(storage.url.lastPathComponent == "F07.roll67.json")
        let document = try XMLDocument(contentsOf: xmp)
        let attributes = try document.nodes(forXPath: "//*[local-name()='Description']").first as! XMLElement
        precondition(attributes.attribute(forName: "crs:Exposure2012")?.stringValue == "0.35")
        precondition(attributes.attribute(forName: "crs:Highlights2012")?.stringValue == "-23")
        precondition(attributes.attribute(forName: "crs:Shadows2012")?.stringValue == "16")
        precondition(attributes.attribute(forName: "crs:Clarity2012")?.stringValue == "22")
        let arw = Frame(roll: 2, number: 7, files: [sources[2]], date: .now)
        let previous = try Sidecar(arw).load()
        precondition(previous == values)
        let stale = Sidecar(frame)
        _ = try stale.load()
        var mono = values
        mono.stock = .trix
        mono.grain = false
        try storage.store(mono)
        let newXMP = try String(contentsOf: xmp, encoding: .utf8)
        precondition(newXMP.contains("ConvertToGrayscale=\"True\""))
        do { try stale.store(Adjustments()); fatalError("Overwrote more recent settings") }
        catch SidecarError.changed {}
        let external = Data("other editor's sidecar".utf8)
        try external.write(to: xmp)
        try storage.store(values)
        let untouched = try Data(contentsOf: xmp)
        precondition(untouched == external && storage.notice != nil)
        let restored = try Sidecar(frame).load()
        precondition(restored == values)
        for file in sources {
            let data = try Data(contentsOf: file)
            precondition(data == original)
        }
        for bad in ["{}", "{\"version\":2}", "broken", String(repeating: "a", count: 20000)] {
            let bytes = Data(bad.utf8)
            try bytes.write(to: storage.url)
            let invalid = Sidecar(frame)
            do { _ = try invalid.load(); fatalError("Accepted bad settings") }
            catch SidecarError.invalid {}
            do { try invalid.store(mono); fatalError("Overwrote unreadable settings") }
            catch SidecarError.invalid {}
            let check = try Data(contentsOf: storage.url)
            precondition(check == bytes)
        }
        try files.removeItem(at: storage.url)
        try files.createSymbolicLink(at: storage.url, withDestinationURL: sources[0])
        do { _ = try Sidecar(frame).load(); fatalError("Followed a link") }
        catch SidecarError.invalid {}
        let check = try Data(contentsOf: sources[0])
        precondition(check == original)
        print("PASS exact settings, Camera Raw fields, RAW pairing, conflicts and unsafe files")
    }
}
