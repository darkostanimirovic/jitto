import AppKit

/// Finder keeps the choice on each existing crop. Never change the handler for a file type.
@MainActor
enum FinderOpening {
    static func offer(_ frame: Frame, in library: URL) async {
        let prompt = NSAlert()
        prompt.messageText = "Open " + frame.rollLabel + " in Jitto Lab on double-click?"
        prompt.informativeText = "This changes the Finder setting for the crops already in this roll. Originals, saved edits and other rolls keep their current apps."
        prompt.addButton(withTitle: "Use Jitto Lab")
        prompt.addButton(withTitle: "Cancel")
        guard prompt.runModal() == .alertFirstButtonReturn else { return }

        let failed: [URL]
        do {
            failed = try await apply(to: frame, in: library) { file in
                try await NSWorkspace.shared.setDefaultApplication(at: Bundle.main.bundleURL, toOpenFileAt: file)
            }
            if failed.isEmpty { return }
        } catch {
            failed = [frame.id]
        }
        let alert = NSAlert()
        alert.messageText = "Finder couldn’t change the opening app"
        alert.informativeText = "Use Open With → Jitto Lab for " + failed.map(\.lastPathComponent).joined(separator: ", ") + "."
        alert.runModal()
    }

    static func apply(to frame: Frame, in library: URL, assign: (URL) async throws -> Void) async throws -> [URL] {
        let roll = try Frame.importedRoll(containing: frame.id, in: library)
        guard roll.contains(where: { $0.files.contains(frame.id) }) else { throw CocoaError(.fileNoSuchFile) }
        var failed: [URL] = []
        for file in roll.flatMap(\.files) {
            do { try await assign(file) }
            catch { failed.append(file) }
        }
        return failed
    }
}
