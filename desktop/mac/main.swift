import AppKit
import SwiftUI

enum LabMark {
    static let image: NSImage = {
        let icon = NSImage(named: "LabTemplate")
            ?? NSImage(systemSymbolName: "circle.tophalf.filled", accessibilityDescription: "Jitto Lab")
            ?? NSWorkspace.shared.icon(forFile: Bundle.main.bundlePath)
        icon.isTemplate = true
        icon.size = NSSize(width: 20, height: 20)
        icon.accessibilityDescription = "Jitto Lab"
        return icon
    }()
}

final class AppDelegate: NSObject, NSApplicationDelegate, NSPopoverDelegate {
    private let library = Library()
    private let status = NSStatusBar.system.statusItem(withLength: NSStatusItem.squareLength)
    private let panel = NSPopover()

    func applicationDidFinishLaunching(_ note: Notification) {
        guard let button = status.button else { NSApp.terminate(nil); return }
        button.setAccessibilityLabel("Jitto Lab")
        button.target = self
        button.action = #selector(toggle)
        panel.behavior = .transient
        panel.delegate = self
        panel.appearance = NSAppearance(named: .darkAqua)
        panel.contentViewController = NSHostingController(rootView: FilmBack(library: library))
        panel.contentSize = FilmBack.size
        library.onChange = { [weak self] in
            guard let self else { return }
            self.displayStatus()
            if self.panel.isShown && !self.library.busy {
                self.library.sheet.refresh(self.library.destination)
            }
        }
        displayStatus()
        library.start()
    }

    func application(_ application: NSApplication, open urls: [URL]) {
        if panel.isShown { panel.performClose(nil) }
        if let frame = try? Frame.selected(urls, in: library.destination) {
            DevelopWindow.show(frame)
            return
        }
        application.activate(ignoringOtherApps: true)
        let alert = NSAlert()
        alert.messageText = urls.count > 1 ? "Choose one frame at a time" : "Choose an imported Jitto frame"
        alert.informativeText = "Open a DNG, ARW or JPG from a roll in " + library.destinationLabel
            + ". For a camera original, import the card first."
        alert.addButton(withTitle: "OK")
        alert.addButton(withTitle: "Open Photo Folder")
        if alert.runModal() == .alertSecondButtonReturn { library.reveal() }
    }

    func applicationShouldTerminate(_ sender: NSApplication) -> NSApplication.TerminateReply {
        !library.busy && DevelopWindow.canQuit() ? .terminateNow : .terminateCancel
    }

    func displayStatus() {
        let symbol = library.busy ? "arrow.down.circle" : library.failed ? "exclamationmark.triangle" : nil
        status.button?.image = symbol.flatMap {
            NSImage(systemSymbolName: $0, accessibilityDescription: library.message)
        } ?? LabMark.image
        status.button?.toolTip = "Jitto Lab · " + library.message
    }

    @objc private func toggle() {
        if panel.isShown { panel.performClose(nil); return }
        guard let button = status.button else { return }
        NSApp.activate(ignoringOtherApps: true)
        library.sheet.refresh(library.destination)
        panel.show(relativeTo: button.bounds, of: button, preferredEdge: .minY)
        panel.contentViewController?.view.window?.makeKey()
    }

    func popoverDidClose(_ notification: Notification) {
        library.sheet.close()
    }
}

let application = NSApplication.shared
application.setActivationPolicy(.accessory)
#if SNAPSHOT
try Screens.run()
#else
let delegate = AppDelegate()
application.delegate = delegate
application.run()
#endif
