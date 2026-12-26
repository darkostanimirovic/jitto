import AppKit
import SwiftUI

final class AppDelegate: NSObject, NSApplicationDelegate, NSPopoverDelegate {
    private let library = Library()
    private let status = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
    private let panel = NSPopover()

    func applicationDidFinishLaunching(_ note: Notification) {
        guard let button = status.button else { NSApp.terminate(nil); return }
        button.title = " 67"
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

    func applicationShouldTerminate(_ sender: NSApplication) -> NSApplication.TerminateReply {
        !library.busy && DevelopWindow.canQuit() ? .terminateNow : .terminateCancel
    }

    func displayStatus() {
        let icon = library.busy ? "arrow.down.circle" : library.failed ? "exclamationmark.triangle" : "camera.aperture"
        status.button?.image = NSImage(systemSymbolName: icon, accessibilityDescription: "Roll67")
        status.button?.toolTip = library.message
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
