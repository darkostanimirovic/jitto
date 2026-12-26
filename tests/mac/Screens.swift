import AppKit
import SwiftUI

/// Build with -D SNAPSHOT. The caller supplies a disposable photo library and output folder.
enum Screens {
    static func run() throws {
        guard CommandLine.arguments.count == 3 else { fatalError("Expected fixture path and output path") }
        try FilmChecks.run()
        let source = URL(fileURLWithPath: CommandLine.arguments[1])
        let target = URL(fileURLWithPath: CommandLine.arguments[2])
        precondition(LabMark.image.isTemplate && LabMark.image.isValid)
        precondition(LabMark.image.representations.contains { $0.pixelsWide == 32 })
        let pictures = target.appendingPathComponent("Pictures")
        let legacy = pictures.appendingPathComponent("Roll67")
        precondition(Library.defaultFolder(in: pictures).lastPathComponent == "Jitto")
        try FileManager.default.createDirectory(at: legacy, withIntermediateDirectories: true)
        precondition(Library.defaultFolder(in: pictures).path == legacy.path)
        let suite = "dev.roll67.tests." + UUID().uuidString
        let preferences = UserDefaults(suiteName: suite)!
        defer { preferences.removePersistentDomain(forName: suite) }
        let displayFolder = FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Pictures/Jitto")
        preferences.set(displayFolder.path, forKey: "library")
        let library = Library(preferences)
        precondition(library.destination.path == displayFolder.path)
        precondition(library.raw == .dng && library.originals && library.auto)
        library.raw = .arw
        library.originals = false
        precondition(library.environment == ["ROLL67_ARCHIVE":"0", "ROLL67_KEEP_ARW":"1", "ROLL67_DNG":"0"])
        library.raw = .both
        precondition(Library(preferences).raw == .both && !Library(preferences).originals)
        library.raw = .dng
        library.originals = true
        let list = try Frame.recent(in: source)
        precondition(list.count >= 2 && Set(list.map(\.id)).count == list.count)
        precondition(list.flatMap(\.files).allSatisfy {
            (try? $0.resourceValues(forKeys: [.isSymbolicLinkKey]).isSymbolicLink) == false
        })
        for photo in list {
            precondition(Thumbnail.read(photo) != nil, "Preview failed for " + photo.id.lastPathComponent)
        }
        try FileManager.default.createDirectory(at: target, withIntermediateDirectories: true)
        try render(FilmBack(library: library), to: target.appendingPathComponent("empty.png"))
        library.sheet.fixture(list)
        try render(FilmBack(library: library), to: target.appendingPathComponent("frames.png"))
        try render(FilmBack(library: library, settings: true), to: target.appendingPathComponent("settings.png"))
        let values = Adjustments(stock: .portra, structure: 22, exposure: 0.35, warmth: 12, highlights: 23, shadows: 16)
        try SidecarChecks.run(in: target, values: values)
        if let fixtures = ProcessInfo.processInfo.environment["ROLL67_PROOFS"] {
            try SavedJPEGs.check(fixtures, output: target, recipe: values)
        }
        let develop = DevelopSession(list.last!)
        develop.load()
        waitForImage(develop)
        let before = develop.image!
        develop.recipe = values
        let deadline = Date(timeIntervalSinceNow: 15)
        while develop.image === before && deadline > Date() {
            RunLoop.main.run(until: Date(timeIntervalSinceNow: 0.04))
        }
        precondition(develop.image !== before)
        let savedBy = Date(timeIntervalSinceNow: 4)
        while develop.unsaved && savedBy > Date() {
            RunLoop.main.run(until: Date(timeIntervalSinceNow: 0.04))
        }
        precondition(develop.remembered == values && !develop.unsaved)
        develop.original = true
        precondition(develop.finishEdits())
        develop.original = false
        try render(Develop(session: develop), to: target.appendingPathComponent("develop.png"), size: Develop.size)
        develop.stop()
        precondition(develop.image == nil)
        let restored = DevelopSession(list.last!)
        restored.load()
        waitForImage(restored)
        precondition(restored.recipe == values && !restored.unsaved && !restored.original)
        restored.recipe = Adjustments()
        precondition(restored.finishEdits())
        restored.stop()
        let cleared = try Sidecar(list.last!).load()
        precondition(cleared == Adjustments())
        library.sheet.select(0)
        precondition(library.sheet.frame?.id == list.first?.id)
        library.sheet.close()
        precondition(library.sheet.image == nil && library.sheet.frames.isEmpty)
        print("PASS preferences, previews, carousel, Develop and cache cleanup")
    }

    private static func waitForImage(_ session: DevelopSession) {
        let deadline = Date(timeIntervalSinceNow: 30)
        while session.image == nil && session.error == nil && deadline > Date() {
            RunLoop.main.run(until: Date(timeIntervalSinceNow: 0.04))
        }
        precondition(session.image != nil, session.error ?? "Timed out")
    }

    static func render<V: View>(_ screen: V, to url: URL, size: NSSize = FilmBack.size) throws {
        let bounds = NSRect(origin: .zero, size: size)
        let window = NSWindow(contentRect: bounds, styleMask: [.borderless], backing: .buffered, defer: false)
        window.appearance = NSAppearance(named: .darkAqua)
        window.isReleasedWhenClosed = false
        let view = NSHostingView(rootView: screen)
        view.frame = bounds
        window.contentView = view
        window.display()
        RunLoop.main.run(until: Date(timeIntervalSinceNow: 0.15))
        view.layoutSubtreeIfNeeded()
        let bitmap = view.bitmapImageRepForCachingDisplay(in: bounds)!
        view.cacheDisplay(in: bounds, to: bitmap)
        try bitmap.representation(using: .png, properties: [:])!.write(to: url)
        window.close()
    }
}
