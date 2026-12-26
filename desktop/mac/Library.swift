import AppKit
import Combine

enum RawChoice: String, CaseIterable {
    case dng = "DNG", arw = "ARW", both = "Both"
    var megabytes: Int {
        switch self { case .dng: return 34; case .arw: return 18; case .both: return 52 }
    }
    var advice: String {
        switch self {
        case .dng: return "DNG opens in Preview and keeps the RAW sensor values."
        case .arw: return "Smaller files. Some editors, including Preview, may reject a cropped ARW."
        case .both: return "Two copies of the same cropped sensor data, one in each format."
        }
    }
}

final class Library: NSObject, ObservableObject {
    private let files = FileManager.default
    private let settings: UserDefaults
    let sheet = ContactSheet()
    var onChange: (() -> Void)?
    private var pending: [URL] = []
    @Published private(set) var active: URL?
    @Published private(set) var destination: URL
    @Published private(set) var message = "Ready to import"
    @Published private(set) var failed = false
    @Published var auto: Bool {
        didSet {
            settings.set(auto, forKey: "automatic")
            if auto { scan() } else { pending.removeAll() }
        }
    }
    @Published var originals: Bool {
        didSet { settings.set(originals, forKey: "archive") }
    }
    @Published var raw: RawChoice {
        didSet { settings.set(raw.rawValue, forKey: "croppedRAW") }
    }
    var busy: Bool { active != nil }
    var log: URL { files.homeDirectoryForCurrentUser.appendingPathComponent("Library/Logs/Roll67-import.log") }
    var destinationLabel: String { (destination.path as NSString).abbreviatingWithTildeInPath }
    var environment: [String: String] {
        ["ROLL67_ARCHIVE": originals ? "1" : "0",
         "ROLL67_KEEP_ARW": raw == .dng ? "0" : "1",
         "ROLL67_DNG": raw == .arw ? "0" : "1"]
    }

    init(_ preferences: UserDefaults = .standard) {
        settings = preferences
        let path = preferences.string(forKey: "library")
        let pictures = FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent("Pictures")
        destination = path.map { URL(fileURLWithPath: $0) } ?? Self.defaultFolder(in: pictures)
        auto = preferences.object(forKey: "automatic") as? Bool ?? true
        originals = preferences.object(forKey: "archive") as? Bool ?? true
        raw = RawChoice(rawValue: preferences.string(forKey: "croppedRAW") ?? "") ?? .dng
        super.init()
    }

    static func defaultFolder(in pictures: URL) -> URL {
        // An upgrade may have a library but no saved preference for its location.
        let legacy = pictures.appendingPathComponent("Roll67")
        return FileManager.default.fileExists(atPath: legacy.path) ? legacy : pictures.appendingPathComponent("Jitto")
    }

    func start() {
        NSWorkspace.shared.notificationCenter.addObserver(self, selector: #selector(mounted(_:)),
            name: NSWorkspace.didMountNotification, object: nil)
        if auto { scan() }
    }

    func reveal() {
        do {
            try files.createDirectory(at: destination, withIntermediateDirectories: true)
            if !NSWorkspace.shared.open(destination) { report("Cannot open photo folder") }
        } catch { report("Check photo folder access") }
    }

    func showLog() {
        if files.fileExists(atPath: log.path) { NSWorkspace.shared.open(log) }
    }

    private func choose(_ title: String, _ initial: URL, create: Bool) -> URL? {
        NSApp.activate(ignoringOtherApps: true)
        let panel = NSOpenPanel()
        panel.title = title
        panel.directoryURL = initial
        panel.canChooseDirectories = true
        panel.canChooseFiles = false
        panel.canCreateDirectories = create
        return panel.runModal() == .OK ? panel.url?.resolvingSymlinksInPath() : nil
    }

    func chooseDestination() {
        guard !busy, let url = choose("Choose a Jitto Lab photo folder", destination, create: true), !busy else { return }
        if isCard(url) || url.path == "/" { report("Choose a folder outside the card"); return }
        settings.set(url.path, forKey: "library")
        destination = url
        message = "Photo folder changed"
        failed = false
        onChange?()
    }

    func chooseSource() {
        guard !busy else { return }
        if let url = choose("Choose the folder containing ROLL67 and DCIM", URL(fileURLWithPath: "/Volumes"), create: false) {
            if isCard(url) { enqueue(url) } else { report("Select a Jitto Camera card or backup") }
        }
    }

    private func isCard(_ url: URL) -> Bool {
        let root = url.appendingPathComponent("ROLL67")
        guard (try? root.resourceValues(forKeys: [.isSymbolicLinkKey]).isSymbolicLink) == false else { return false }
        return ["STATE0.BIN", "STATE1.BIN"].contains { files.isReadableFile(atPath: root.appendingPathComponent($0).path) }
    }

    private func candidate(_ url: URL) -> Bool {
        guard url.deletingLastPathComponent().path == "/Volumes",
              let properties = try? url.resourceValues(forKeys: [.volumeIsLocalKey, .volumeIsInternalKey, .volumeIsRemovableKey]),
              properties.volumeIsLocal == true,
              properties.volumeIsInternal == false || properties.volumeIsRemovable == true else { return false }
        return isCard(url)
    }

    @objc private func mounted(_ note: Notification) {
        guard auto, let url = note.userInfo?[NSWorkspace.volumeURLUserInfoKey] as? URL else { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
            if self.auto && self.candidate(url) { self.enqueue(url) }
        }
    }

    func scan() {
        let volumes = files.mountedVolumeURLs(includingResourceValuesForKeys: nil, options: .skipHiddenVolumes) ?? []
        let cards = volumes.filter(candidate)
        if cards.isEmpty && !busy {
            message = "Waiting for a card"
            failed = false
            onChange?()
        }
        for url in cards { enqueue(url) }
    }

    private func report(_ reason: String) {
        message = reason
        failed = true
        onChange?()
    }

    private func enqueue(_ url: URL) {
        if active != url && !pending.contains(url) { pending.append(url) }
        next()
    }

    private func next() {
        guard active == nil, !pending.isEmpty else { return }
        let source = pending.removeFirst()
        let out = destination.resolvingSymlinksInPath()
        if out.path == source.path || out.path.hasPrefix(source.path + "/") {
            report("Choose a different photo folder")
            next()
            return
        }
        active = source
        failed = false
        message = "Importing from " + source.lastPathComponent
        onChange?()
        let task = Process()
        task.executableURL = Bundle.main.resourceURL!.appendingPathComponent("run.sh")
        task.arguments = [source.path, out.path]
        task.environment = ProcessInfo.processInfo.environment.merging(environment) { _, new in new }
        do {
            try files.createDirectory(at: log.deletingLastPathComponent(), withIntermediateDirectories: true)
            try Data().write(to: log, options: .atomic)
            let handle = try FileHandle(forWritingTo: log)
            task.standardOutput = handle
            task.standardError = handle
            task.terminationHandler = { process in
                try? handle.close()
                DispatchQueue.main.async {
                    self.active = nil
                    if process.terminationStatus == 0 {
                        self.failed = false
                        let now = DateFormatter.localizedString(from: Date(), dateStyle: .none, timeStyle: .short)
                        self.message = "Import complete · " + now
                        self.onChange?()
                    } else {
                        self.report("Import incomplete")
                    }
                    self.next()
                }
            }
            try task.run()
        } catch {
            active = nil
            report("Couldn’t start importer")
            next()
        }
    }
}
