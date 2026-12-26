import AppKit

final class Library: NSObject, NSApplicationDelegate, NSMenuDelegate {
    let files = FileManager.default
    let settings = UserDefaults.standard
    let status = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
    var pending: [URL] = []
    var active: URL?
    var message = "Waiting for a Roll67 card"
    var failed = false
    let menu = NSMenu()
    var destination: URL {
        if let path = settings.string(forKey: "library") { return URL(fileURLWithPath: path) }
        return files.homeDirectoryForCurrentUser.appendingPathComponent("Pictures/Roll67")
    }
    var auto: Bool { settings.object(forKey: "automatic") as? Bool ?? true }
    var log: URL {
        files.homeDirectoryForCurrentUser.appendingPathComponent("Library/Logs/Roll67-import.log")
    }

    func applicationDidFinishLaunching(_ notification: Notification) {
        status.menu = menu
        menu.delegate = self
        update()
        let center = NSWorkspace.shared.notificationCenter
        center.addObserver(self, selector: #selector(mounted(_:)), name: NSWorkspace.didMountNotification, object: nil)
        if auto { scan() }
    }

    private func update() {
        let symbol = active != nil ? "arrow.down.circle" : failed ? "exclamationmark.triangle" : "camera.aperture"
        status.button?.image = NSImage(systemSymbolName: symbol, accessibilityDescription: "Roll67")
        status.button?.title = " 67"
        status.button?.toolTip = message
    }

    @discardableResult
    private func item(_ title: String, _ selector: Selector? = nil, key: String = "") -> NSMenuItem {
        let row = NSMenuItem(title: title, action: selector, keyEquivalent: key)
        row.target = self
        row.isEnabled = selector != nil
        menu.addItem(row)
        return row
    }

    func menuNeedsUpdate(_ menu: NSMenu) {
        menu.removeAllItems()
        item("Roll67  ·  " + message)
        menu.addItem(.separator())
        item("Open Photo Folder", #selector(reveal))
        item((destination.path as NSString).abbreviatingWithTildeInPath)
        item("Choose Photo Folder…", active == nil ? #selector(chooseDestination) : nil)
        menu.addItem(.separator())
        item("Import Automatically", #selector(toggle)).state = auto ? .on : .off
        item("Import Connected Card", active == nil ? #selector(scan) : nil)
        item("Import from Folder…", active == nil ? #selector(chooseSource) : nil)
        if files.fileExists(atPath: log.path) { item("Show Last Import Log", #selector(showLog)) }
        menu.addItem(.separator())
        item("Quit Roll67 Importer", active == nil ? #selector(quit) : nil, key: "q")
    }

    @objc private func quit() { NSApp.terminate(nil) }
    @objc private func toggle() {
        settings.set(!auto, forKey: "automatic")
        if auto { scan() } else { pending.removeAll() }
    }
    @objc private func reveal() {
        do {
            try files.createDirectory(at: destination, withIntermediateDirectories: true)
            NSWorkspace.shared.open(destination)
        } catch { report(error.localizedDescription) }
    }
    @objc private func showLog() { NSWorkspace.shared.open(log) }

    private func choose(_ title: String, _ initial: URL) -> URL? {
        NSApp.activate(ignoringOtherApps: true)
        let panel = NSOpenPanel()
        panel.title = title
        panel.directoryURL = initial
        panel.canChooseDirectories = true
        panel.canChooseFiles = false
        panel.canCreateDirectories = true
        return panel.runModal() == .OK ? panel.url?.resolvingSymlinksInPath() : nil
    }

    @objc private func chooseDestination() {
        guard let url = choose("Choose a folder for cropped photos and originals", destination) else { return }
        if isCard(url) || url.path == "/" { report("Choose a folder outside the card"); return }
        settings.set(url.path, forKey: "library")
        message = "Photo folder changed"
        failed = false
        update()
    }

    @objc private func chooseSource() {
        if let url = choose("Choose the folder containing ROLL67 and DCIM", URL(fileURLWithPath: "/Volumes")) {
            if isCard(url) { enqueue(url) } else { report("Select a card with a ROLL67 folder") }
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

    @objc private func scan() {
        let volumes = files.mountedVolumeURLs(includingResourceValuesForKeys: nil, options: .skipHiddenVolumes) ?? []
        let cards = volumes.filter(candidate)
        if cards.isEmpty && active == nil {
            message = "Waiting for Mass Storage or a card reader"
            failed = false
            update()
        }
        for url in cards { enqueue(url) }
    }

    private func report(_ reason: String) {
        message = reason
        failed = true
        update()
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
            report("Choose a destination outside the card")
            next()
            return
        }
        active = source
        failed = false
        message = "Importing " + source.lastPathComponent + "…"
        update()
        let task = Process()
        task.executableURL = Bundle.main.resourceURL!.appendingPathComponent("run.sh")
        task.arguments = [source.path, out.path]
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
                        self.message = "Import complete · " + DateFormatter.localizedString(from: Date(), dateStyle: .none, timeStyle: .short)
                        self.update()
                    } else {
                        self.report("Import incomplete · Check log")
                    }
                    self.next()
                }
            }
            try task.run()
        } catch {
            active = nil
            report(error.localizedDescription)
            next()
        }
    }
}

let application = NSApplication.shared
let library = Library()
application.setActivationPolicy(.accessory)
application.delegate = library
application.run()
