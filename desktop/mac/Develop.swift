import SwiftUI

/// Keep only one full editing session resident. The popover can close independently.
final class DevelopWindow: NSObject, NSWindowDelegate {
    private static var current: DevelopWindow?
    private let window: NSWindow
    private let session: DevelopSession

    static func show(_ frame: Frame) {
        if let active = current, active.session.frame.id != frame.id {
            guard active.windowShouldClose(active.window) else {
                active.window.makeKeyAndOrderFront(nil)
                return
            }
            active.window.close()
        }
        if current == nil { current = DevelopWindow(frame) }
        NSApp.activate(ignoringOtherApps: true)
        current?.window.makeKeyAndOrderFront(nil)
    }

    private init(_ frame: Frame) {
        session = DevelopSession(frame)
        window = NSWindow(contentRect: NSRect(origin: .zero, size: Develop.size),
                          styleMask: [.titled, .closable, .resizable], backing: .buffered, defer: false)
        super.init()
        window.isReleasedWhenClosed = false
        window.delegate = self
        window.appearance = NSAppearance(named: .darkAqua)
        window.title = "Jitto Lab   ·   \(frame.rollLabel)   /   \(frame.label)"
        window.contentViewController = NSHostingController(rootView: Develop(session: session))
        window.setContentSize(Develop.size)
        window.contentMinSize = NSSize(width: 730, height: 600)
        window.center()
        session.load()
    }

    func windowShouldClose(_ sender: NSWindow) -> Bool {
        if session.saving { return false }
        if session.finishEdits() { return true }
        let prompt = NSAlert()
        prompt.messageText = "Couldn’t save adjustments to \(session.frame.label)."
        prompt.informativeText = session.editError ?? "Closing will lose your latest settings."
        prompt.addButton(withTitle: "Keep Editing")
        prompt.addButton(withTitle: "Close Without Saving Settings")
        return prompt.runModal() == .alertSecondButtonReturn
    }

    func windowWillClose(_ notification: Notification) {
        session.stop()
        Self.current = nil
    }

    static func canQuit() -> Bool {
        guard let active = current else { return true }
        return active.windowShouldClose(active.window)
    }
}

struct Develop: View {
    static let size = NSSize(width: 986, height: 652)
    @ObservedObject var session: DevelopSession

    var body: some View {
        HStack(spacing: 0) {
            ZStack {
                Color.black
                if let image = session.image {
                    Image(decorative: image, scale: 1).resizable().scaledToFit().padding(14)
                } else if session.error == nil {
                    ProgressView("Opening \(session.frame.label)…")
                }
            }
            VStack(alignment: .leading, spacing: 13) {
                HStack {
                    Text("Develop").font(.system(size: 21, weight: .semibold))
                    Spacer()
                    Button("Reset") { session.recipe = Adjustments(); session.original = false }
                        .disabled(session.recipe == Adjustments())
                }
                Text(session.frame.rollLabel + "   /   " + session.frame.label)
                    .font(.callout).foregroundStyle(Finish.steel)
                Divider()
                Group {
                    Picker("Film", selection: $session.recipe.stock) {
                        ForEach(Stock.allCases, id: \.self) { film in Text(film.name).tag(film) }
                    }
                    .pickerStyle(.menu).help("Simulate a print or slide. No film uses the standard camera rendering.")
                    control("Exposure", $session.recipe.exposure, -3...3, 0.05, "%+.2f EV")
                    control("Warmth", $session.recipe.warmth, -100...100, 1, "%+.0f")
                    control("Highlights", $session.recipe.highlights, 0...100, 1, "−%.0f")
                    control("Shadows", $session.recipe.shadows, 0...100, 1, "+%.0f")
                    control("Structure", $session.recipe.structure, -100...100, 1, "%+.0f")
                        .help("Increase or soften local contrast")
                    Toggle("Film grain", isOn: $session.recipe.grain).toggleStyle(.checkbox)
                        .disabled(session.recipe.stock == .neutral)
                }
                .disabled(session.original)
                Toggle("Show original", isOn: $session.original)
                    .toggleStyle(.checkbox).help("Compare with the unadjusted crop")
                Group {
                    if let message = session.editError ?? session.notice {
                        Text(message).foregroundStyle(Finish.silver)
                    } else if session.unsaved {
                        Text("Saving adjustments…")
                    } else if session.remembered != nil {
                        Label("Adjustments saved", systemImage: "checkmark")
                    } else {
                        Text("Adjustments save automatically")
                    }
                }
                .font(.caption).foregroundStyle(Finish.steel)
                .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
                if let error = session.error {
                    Text(error).font(.callout).foregroundStyle(Finish.silver).fixedSize(horizontal: false, vertical: true)
                } else if let url = session.saved {
                    Button("Show JPEG in Finder") { NSWorkspace.shared.activateFileViewerSelecting([url]) }
                        .buttonStyle(.link)
                }
                Button(action: session.save) {
                    Label(session.saving ? "Saving…" : "Save JPEG", systemImage: "square.and.arrow.down")
                        .font(.system(size: 13, weight: .semibold)).frame(maxWidth: .infinity).frame(height: 37)
                }
                .help("Save a full-size JPEG beside this frame. Previous versions stay unchanged.")
                .keyboardShortcut("s", modifiers: .command)
                .buttonStyle(TactileButton(light: true)).disabled(session.original)
                .opacity(session.image == nil || session.original ? 0.45 : 1)
            }
            .disabled(session.saving || session.image == nil)
            .padding(22).frame(width: 268)
            .background(Finish.enamel)
        }
        .foregroundStyle(Finish.paper).tint(Finish.silver).preferredColorScheme(.dark)
    }

    private func control(_ label: String, _ value: Binding<Double>, _ range: ClosedRange<Double>,
                         _ step: Double, _ format: String) -> some View {
        VStack(spacing: 3) {
            HStack {
                Text(label)
                Spacer()
                Text(value.wrappedValue == 0 ? "0" : String(format: format, value.wrappedValue))
                    .monospacedDigit().foregroundStyle(Finish.silver)
            }
            Slider(value: Binding(get: { value.wrappedValue }, set: {
                value.wrappedValue = ($0 / step).rounded() * step
            }), in: range).labelsHidden().accessibilityLabel(label)
        }
    }
}
