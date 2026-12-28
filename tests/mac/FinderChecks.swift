import Foundation

enum FinderChecks {
    static func run(in folder: URL) throws {
        // On macOS 26, declaring DNG and ARW individually displaced Preview even at Alternate rank.
        let plist = try Data(contentsOf: URL(fileURLWithPath: "desktop/mac/Info.plist"))
        let info = try PropertyListSerialization.propertyList(from: plist, format: nil) as! [String: Any]
        let types = info["CFBundleDocumentTypes"] as! [[String: Any]]
        precondition(types.count == 1 && types[0]["LSHandlerRank"] as? String == "Alternate")
        precondition(types[0]["LSItemContentTypes"] as? [String] == ["public.camera-raw-image", "public.jpeg"])

        let files = FileManager.default
        let library = folder.appendingPathComponent("Photo Library")
        func roll(_ n: Int) -> URL { library.appendingPathComponent(String(format: "R%07d", n)) }
        for n in 1...6 {
            try files.createDirectory(at: roll(n), withIntermediateDirectories: true)
            try Data([1]).write(to: roll(n).appendingPathComponent("F01.JPG"))
        }
        let old = roll(1)
        func file(_ name: String) -> URL { old.appendingPathComponent(name) }
        for name in ["F01.DNG", "F01.ARW", "F02.JPG", "F01-Edit.jpg", "F11.JPG", "F01.xmp"] {
            try Data([2]).write(to: file(name))
        }
        try Data().write(to: file("F03.JPG"))
        try files.createSymbolicLink(at: file("F04.JPG"), withDestinationURL: file("F02.JPG"))
        try files.createSymbolicLink(at: roll(7), withDestinationURL: old)
        try files.setAttributes([.modificationDate: Date(timeIntervalSince1970: 1000)], ofItemAtPath: old.path)
        let recent = try Frame.recent(in: library)
        precondition(recent.count == 5 && !recent.contains { $0.roll == 1 || $0.roll == 7 })
        let siblings = ["F01.DNG", "F01.JPG", "F01.ARW"].map(file)
        for selected in siblings.map({ [$0] }) + [siblings] {
            let opened = try Frame.selected(selected, in: library)
            precondition(opened?.roll == 1 && opened?.number == 1 && opened?.files == siblings)
        }
        let jpg = try Frame.selected([file("F02.JPG")], in: library)
        precondition(jpg?.id == file("F02.JPG"))
        let crops = try Frame.importedRoll(containing: file("F02.JPG"), in: library).flatMap(\.files)
        precondition(crops == siblings + [file("F02.JPG")])
        let elsewhere = folder.appendingPathComponent("Card/JITTO/R0000001")
        try files.createDirectory(at: elsewhere, withIntermediateDirectories: true)
        let external = elsewhere.appendingPathComponent("F01.JPG")
        try Data([3]).write(to: external)
        for selection in [[], [external], [roll(7).appendingPathComponent("F01.JPG")],
                          [file("F01.DNG"), file("F02.JPG")], [file("F01.ARW"), external],
                          [file("F03.JPG")], [file("F04.JPG")], [file("F11.JPG")],
                          [file("F01-Edit.jpg")], [file("F01.xmp")], [file("F09.DNG")]] {
            let match = try Frame.selected(selection, in: library)
            precondition(match == nil)
        }
        print("PASS Finder selection, older rolls, RAW + JPEG grouping and card isolation")
    }
}
