import SwiftUI

enum Finish {
    static let paper = Color(red: 0.98, green: 0.976, blue: 0.945)
    static let steel = Color(red: 0.73, green: 0.75, blue: 0.76)
    static let silver = Color(red: 0.87, green: 0.89, blue: 0.9)
    static let enamel = Color(white: 0.075)
    static let texture: NSImage? = {
        guard let url = Bundle.main.url(forResource: "back", withExtension: "png"),
              let src = CGImageSourceCreateWithURL(url as CFURL, nil),
              let small = CGImageSourceCreateThumbnailAtIndex(src, 0, [
                kCGImageSourceThumbnailMaxPixelSize: 768,
                kCGImageSourceCreateThumbnailFromImageAlways: true
              ] as CFDictionary),
              let strip = small.cropping(to: CGRect(x: 0, y: 0, width: small.width, height: 150))
        else { return nil }
        return NSImage(cgImage: strip, size: NSSize(width: 384, height: 75))
    }()
}

struct TactileButton: ButtonStyle {
    var light = false
    @State private var hover = false
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(light ? Color.black : hover ? Finish.paper : Finish.steel)
            .background {
                let base = light ? Finish.silver : Color.white.opacity(hover ? 0.14 : 0.045)
                RoundedRectangle(cornerRadius: 7)
                    .fill(LinearGradient(colors: [base, base.opacity(0.79)], startPoint: .top, endPoint: .bottom))
                    .overlay(RoundedRectangle(cornerRadius: 7).strokeBorder(.white.opacity(0.11)))
                    .brightness(configuration.isPressed ? -0.13 : light && hover ? 0.07 : 0)
            }
            .onHover { hover = $0 }
    }
}

struct FilmBack: View {
    static let size = NSSize(width: 374, height: 450)
    @ObservedObject var library: Library
    @State var settings = false
    @ObservedObject private var sheet: ContactSheet

    init(library: Library, settings: Bool = false) {
        self.library = library
        sheet = library.sheet
        _settings = State(initialValue: settings)
    }

    var body: some View {
        VStack(spacing: 0) {
            header
            if settings {
                Preferences(library: library)
            } else {
                Finder(sheet: library.sheet)
                footer
            }
        }
        .padding(.horizontal, 16)
        .frame(width: Self.size.width, height: Self.size.height)
        .background {
            Finish.enamel.overlay {
                if let texture = Finish.texture {
                    Image(nsImage: texture).resizable(resizingMode: .tile).opacity(0.54)
                }
            }
        }
        .foregroundStyle(Finish.paper)
        .preferredColorScheme(.dark)
        .tint(Finish.silver)
        .onExitCommand {
            if settings { settings = false } else { NSApp.keyWindow?.performClose(nil) }
        }
    }

    private var header: some View {
        HStack(spacing: 9) {
            if settings {
                icon("chevron.left", "Back to recent frames") { settings = false }
                Text("Import settings").font(.system(size: 17, weight: .semibold))
                Spacer()
            } else {
                Image(nsImage: LabMark.image).resizable().frame(width: 28, height: 28)
                    .accessibilityHidden(true)
                Text("Jitto Lab").font(.system(size: 19, weight: .bold)).tracking(-0.55)
                Spacer()
                if let frame = sheet.frame {
                    icon("slider.horizontal.3", "Develop frame") { DevelopWindow.show(frame) }
                }
                icon("gearshape", "Import settings") { settings = true }
                    .keyboardShortcut(",", modifiers: .command)
            }
            Menu {
                Button("Import Connected Card", action: library.scan).disabled(library.busy)
                Button("Import from Folder…", action: library.chooseSource).disabled(library.busy)
                Button("Open Photo Folder", action: library.reveal)
                if let frame = sheet.frame {
                    Button("Double-Click to Develop " + frame.rollLabel + "…") {
                        let folder = library.destination
                        Task { await FinderOpening.offer(frame, in: folder) }
                    }
                    .disabled(library.busy)
                }
                Divider()
                Button("Show Last Import Log", action: library.showLog)
                    .disabled(!FileManager.default.fileExists(atPath: library.log.path))
                Button("Quit Jitto Lab") { NSApp.terminate(nil) }
                    .disabled(library.busy).keyboardShortcut("q")
            } label: {
                Image(systemName: "ellipsis").frame(width: 28, height: 28)
                    .background(.white.opacity(0.06), in: RoundedRectangle(cornerRadius: 7))
            }
            .menuStyle(.borderlessButton).menuIndicator(.hidden).fixedSize()
            .accessibilityLabel("More actions").help("More actions")
        }
        .frame(height: 54)
    }

    private func icon(_ name: String, _ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: name).font(.system(size: 14, weight: .medium)).frame(width: 29, height: 29)
        }
        .buttonStyle(TactileButton()).accessibilityLabel(title).help(title)
    }

    private var footer: some View {
        HStack(spacing: 10) {
            Circle()
                .fill(library.failed ? Color.orange : library.busy ? Finish.silver : Finish.steel.opacity(0.65))
                .frame(width: 7, height: 7)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                Text(library.message).font(.system(size: 13, weight: .medium)).lineLimit(1)
                Text(library.busy ? "Keep the card connected" :
                     library.failed ? "Check the import log" : library.auto ? "Automatic import on" : "Manual import")
                    .font(.system(size: 12)).foregroundStyle(Finish.steel)
            }
            Spacer(minLength: 0)
            Button {
                if library.failed { library.showLog() }
                else if let frame = sheet.frame { NSWorkspace.shared.activateFileViewerSelecting([frame.id]) }
                else { library.reveal() }
            } label: {
                Label(library.failed ? "View log" : sheet.frame == nil ? "Open folder" : "Open roll",
                      systemImage: library.failed ? "doc.text" : "folder")
                    .font(.system(size: 12, weight: .semibold)).padding(.horizontal, 11).frame(height: 32)
            }
            .buttonStyle(TactileButton(light: true))
            .help(library.failed ? library.log.path : sheet.frame.map { "Show " + $0.rollLabel + " in Finder" } ?? library.destinationLabel)
        }
        .frame(height: 68)
        .overlay(alignment: .top) { Divider() }
    }
}

private struct Preferences: View {
    @ObservedObject var library: Library
    private func toggle(_ label: String, _ value: Binding<Bool>) -> some View {
        HStack {
            Text(label)
            Spacer()
            Toggle(label, isOn: value).labelsHidden()
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 12) {
                Image(systemName: "folder").font(.title2).foregroundStyle(Finish.silver)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Photo folder").fontWeight(.medium)
                    Text(library.destinationLabel).font(.callout).lineLimit(1)
                        .truncationMode(.middle).foregroundStyle(Finish.steel)
                        .help(library.destination.path)
                }
                Spacer(minLength: 2)
                Button("Change…", action: library.chooseDestination).disabled(library.busy)
            }
            Divider()
            toggle("Import automatically", $library.auto)
            Text("Connect via Mass Storage or use a card reader. Only Jitto Camera frames are imported.")
                .fixedSize(horizontal: false, vertical: true).foregroundStyle(Finish.steel).font(.callout)
            Divider()
            VStack(alignment: .leading, spacing: 8) {
                Text("Cropped RAW").fontWeight(.medium)
                Picker("Cropped RAW", selection: $library.raw) {
                    ForEach(RawChoice.allCases, id: \.self) { value in Text(value.rawValue).tag(value) }
                }
                .labelsHidden().pickerStyle(.segmented)
                Text(library.raw.advice).font(.callout).foregroundStyle(Finish.steel)
                    .fixedSize(horizontal: false, vertical: true)
            }
            toggle("Back up full Sony originals", $library.originals)
            VStack(alignment: .leading, spacing: 4) {
                let mb = library.raw.megabytes + (library.originals ? 25 : 0)
                Text("About \(mb) MB per RAW shot").fontWeight(.medium).foregroundStyle(Finish.silver)
                Text("JPEG crops are always kept. Existing files and the card stay unchanged.")
                    .font(.callout).foregroundStyle(Finish.steel).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .toggleStyle(.switch).controlSize(.regular)
        .disabled(library.busy).padding(.top, 6).padding(.bottom, 14)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }
}
