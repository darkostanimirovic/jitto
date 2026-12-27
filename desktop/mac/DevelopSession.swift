import SwiftUI

final class DevelopSession: ObservableObject {
    let frame: Frame
    @Published private(set) var image: CGImage?
    @Published private(set) var saving = false
    @Published private(set) var error: String?
    @Published private(set) var saved: URL?
    @Published private(set) var editError: String?
    @Published private(set) var notice: String?
    @Published private(set) var remembered: Adjustments?
    @Published var original = false { didSet { update() } }
    @Published var recipe = Adjustments() {
        didSet {
            guard recipe != oldValue else { return }
            saved = nil
            update()
            if !restoring { scheduleWrite() }
        }
    }
    var unsaved: Bool { recipe != (remembered ?? Adjustments()) }
    private let sidecar: Sidecar
    private let writer = DispatchQueue(label: "dev.jitto.lab.edits", qos: .utility)
    private var pending: DispatchWorkItem?
    private var revision = 0
    private var restoring = false
    private var renderer: Renderer?
    private var version = 0
    private let queue = OperationQueue()

    init(_ frame: Frame) {
        self.frame = frame
        sidecar = Sidecar(frame)
        queue.maxConcurrentOperationCount = 1
        queue.qualityOfService = .userInitiated
    }

    func stop() {
        version += 1
        revision += 1
        pending?.cancel()
        queue.cancelAllOperations()
        renderer = nil
        image = nil
    }

    func load() {
        let token = version
        queue.addOperation { [weak self, frame, writer, sidecar] in
            let edits = writer.sync { Result { try sidecar.load() } }
            let result = Result { try Renderer(frame) }
            DispatchQueue.main.async {
                guard let self, self.version == token else { return }
                self.restoring = true
                switch edits {
                case .success(let values):
                    if values != Adjustments() { self.remembered = values }
                    self.recipe = values
                case .failure(let error): self.editError = error.localizedDescription
                }
                self.restoring = false
                do { self.renderer = try result.get(); self.update() }
                catch { self.error = error.localizedDescription }
            }
        }
    }

    private func scheduleWrite(immediate: Bool = false) {
        revision += 1
        let token = revision
        pending?.cancel()
        let work = DispatchWorkItem { [weak self, sidecar, recipe] in
            let result = Result { try sidecar.store(recipe); return sidecar.notice }
            DispatchQueue.main.async {
                guard let self, self.revision == token else { return }
                self.pending = nil
                self.report(result, values: recipe)
            }
        }
        pending = work
        writer.asyncAfter(deadline: .now() + (immediate ? 0 : 0.45), execute: work)
    }

    private func report(_ result: Result<String?, Error>, values: Adjustments) {
        switch result {
        case .success(let notice):
            remembered = values
            self.notice = notice
            editError = nil
        case .failure(let error):
            editError = error.localizedDescription
        }
    }

    /// Called before frame changes, close and quit. Drain even a just-reset edit.
    func finishEdits() -> Bool {
        guard pending != nil || unsaved else { return true }
        revision += 1
        pending?.cancel()
        pending = nil
        let values = recipe
        let result = writer.sync { Result { try sidecar.store(values); return sidecar.notice } }
        report(result, values: values)
        return editError == nil
    }

    private func update() {
        guard let renderer, !saving else { return }
        error = nil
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
        if unsaved || pending != nil { scheduleWrite(immediate: true) }
        saving = true
        error = nil
        saved = nil
        queue.addOperation { [weak self, recipe] in
            let result = autoreleasepool { Result { try renderer.save(recipe) } }
            DispatchQueue.main.async {
                guard let self else { return }
                self.saving = false
                switch result {
                case .success(let url): self.saved = url
                case .failure(let error): self.error = error.localizedDescription
                }
            }
        }
    }
}
