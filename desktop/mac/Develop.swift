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
        window.title = "Roll67   ·   \(frame.rollLabel)   /   \(frame.label)"
        window.contentViewController = NSHostingController(rootView: Develop(session: session))
        window.setContentSize(Develop.size)
        window.contentMinSize = NSSize(width: 730, height: 600)
        window.center()
        session.load()
    }

    func windowShouldClose(_ sender: NSWindow) -> Bool {
        if session.saving { return false }
        guard session.unsaved else { return true }
        let prompt = NSAlert()
        prompt.messageText = "Discard the adjustments to \(session.frame.label)?"
        prompt.informativeText = "Save a JPEG to keep this edit. The source file stays unchanged."
        prompt.addButton(withTitle: "Keep Editing")
        prompt.addButton(withTitle: "Discard")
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

final class DevelopSession: ObservableObject {
    let frame: Frame
    @Published private(set) var image: CGImage?
    @Published private(set) var saving = false
    @Published private(set) var error: String?
    @Published private(set) var saved: URL?
    @Published var original = false { didSet { update() } }
    @Published var recipe = Adjustments() { didSet { update() } }
    private var lastSave = Adjustments()
    var unsaved: Bool { recipe != Adjustments() && recipe != lastSave }
    private var renderer: Renderer?
    private var version = 0
    private let queue = OperationQueue()

    init(_ frame: Frame) {
        self.frame = frame
        queue.maxConcurrentOperationCount = 1
        queue.qualityOfService = .userInitiated
    }

    func stop() {
        version += 1
        queue.cancelAllOperations()
        renderer = nil
        image = nil
    }

    func load() {
        let token = version
        queue.addOperation { [weak self, frame] in
            let result = Result { try Renderer(frame) }
            DispatchQueue.main.async {
                guard let self, self.version == token else { return }
                do { self.renderer = try result.get(); self.update() }
                catch { self.error = error.localizedDescription }
            }
        }
    }

    private func update() {
        guard let renderer, !saving else { return }
        error = nil
        if recipe != lastSave { saved = nil }
        version += 1
        let token = version
        queue.cancelAllOperations()
        let values = original ? Adjustments() : recipe
        queue.addOperation { [weak self] in
            let result = autoreleasepool { Result { try renderer.preview(values) } }
            DispatchQueue.main.async {
                guard let self, self.version == token else { return }
                do { self.image = try result.get() }
                catch { self.error = error.localizedDescription }
            }
        }
    }

    func save() {
        guard !saving, !original, let renderer else { return }
        saving = true
        error = nil
        saved = nil
        queue.addOperation { [weak self, recipe] in
            let result = autoreleasepool { Result { try renderer.save(recipe) } }
            DispatchQueue.main.async {
                guard let self else { return }
                self.saving = false
                switch result {
                case .success(let url): self.saved = url; self.lastSave = recipe
                case .failure(let error): self.error = error.localizedDescription
                }
            }
        }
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
                Spacer(minLength: 0)
                if let error = session.error {
                    Text(error).font(.callout).foregroundStyle(Finish.brass).fixedSize(horizontal: false, vertical: true)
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
        .foregroundStyle(Finish.paper).tint(Finish.brass).preferredColorScheme(.dark)
    }

    private func control(_ label: String, _ value: Binding<Double>, _ range: ClosedRange<Double>,
                         _ step: Double, _ format: String) -> some View {
        VStack(spacing: 3) {
            HStack {
                Text(label)
                Spacer()
                Text(value.wrappedValue == 0 ? "0" : String(format: format, value.wrappedValue))
                    .monospacedDigit().foregroundStyle(Finish.brass)
            }
            Slider(value: Binding(get: { value.wrappedValue }, set: {
                value.wrappedValue = ($0 / step).rounded() * step
            }), in: range).labelsHidden().accessibilityLabel(label)
        }
    }
}
