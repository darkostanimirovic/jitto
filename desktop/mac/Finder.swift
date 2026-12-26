import SwiftUI

struct Finder: View {
    @ObservedObject var sheet: ContactSheet
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(spacing: 0) {
            ZStack {
                RoundedRectangle(cornerRadius: 10)
                    .fill(.black)
                    .overlay(RoundedRectangle(cornerRadius: 10).strokeBorder(
                        LinearGradient(colors: [.white.opacity(0.15), .white.opacity(0.33)],
                                       startPoint: .top, endPoint: .bottom), lineWidth: 1))
                if let frame = sheet.frame {
                    if let image = sheet.image {
                        Button { DevelopWindow.show(frame) } label: {
                            Image(nsImage: image).resizable().aspectRatio(contentMode: .fit)
                                .frame(width: 258, height: 222)
                        }
                        .buttonStyle(.plain)
                        .help("Develop " + frame.id.lastPathComponent)
                        .accessibilityLabel("Develop \(frame.rollLabel), \(frame.label)")
                    } else if !sheet.loading {
                        Button("Develop…") { DevelopWindow.show(frame) }
                    }
                    HStack {
                        arrow(-1, "Previous frame")
                        Spacer()
                        arrow(1, "Next frame")
                    }
                    .padding(.horizontal, 4)
                } else if !sheet.loading {
                    VStack(spacing: 11) {
                        Image(systemName: "sdcard").font(.system(size: 31, weight: .light))
                            .foregroundStyle(Finish.silver)
                        Text(sheet.issue ?? "No frames yet").font(.headline)
                        Text(sheet.issue == nil
                             ? "Connect your camera in Mass Storage mode or use a card reader."
                             : "Choose a readable folder in settings.")
                            .font(.callout).foregroundStyle(Finish.steel).multilineTextAlignment(.center)
                            .frame(width: 224)
                    }
                }
                if sheet.loading {
                    ProgressView().controlSize(.small).accessibilityLabel("Loading preview")
                }
            }
            .frame(height: 240)
            if let frame = sheet.frame {
                HStack {
                    Text(frame.rollLabel).fontWeight(.medium)
                    Text("·").foregroundStyle(Finish.steel)
                    Text(frame.label).foregroundStyle(Finish.steel)
                    Spacer()
                    Text(sheet.issue ?? frame.formats)
                        .font(.system(size: 11, weight: .medium)).tracking(0.7).foregroundStyle(Finish.steel)
                }
                .font(.system(size: 13)).frame(height: 38)
                .contextMenu {
                    Button("Develop…") { DevelopWindow.show(frame) }
                    Divider()
                    ForEach(frame.files, id: \.self) { url in
                        Button("Open \(url.lastPathComponent)") { NSWorkspace.shared.open(url) }
                    }
                    Button("Show in Finder") { NSWorkspace.shared.activateFileViewerSelecting(frame.files) }
                }
            } else {
                Text("Recent frames").font(.callout).foregroundStyle(Finish.steel).frame(height: 38)
            }
            HStack(spacing: 0) {
                ForEach(1...10, id: \.self) { slot in
                    let index = sheet.frames.firstIndex { $0.roll == sheet.frame?.roll && $0.number == slot }
                    let selected = slot == sheet.frame?.number
                    Button {
                        if let index { sheet.select(index) }
                    } label: {
                        Lamp(lit: index != nil, selected: selected)
                            .frame(width: 30, height: 30)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain).disabled(index == nil)
                    .accessibilityLabel("Frame \(slot)")
                    .accessibilityAddTraits(selected ? .isSelected : [])
                    .help(index == nil ? "No frame" : "Show frame \(slot)")
                }
            }
            .padding(.horizontal, 7)
            .background {
                RoundedRectangle(cornerRadius: 7)
                    .fill(Color.black.opacity(0.72))
                    .overlay(RoundedRectangle(cornerRadius: 7).strokeBorder(.white.opacity(0.18)))
            }
            .animation(reduceMotion ? nil : .easeOut(duration: 0.16), value: sheet.index)
            Spacer(minLength: 0)
        }.frame(height: 328)
    }

    private func arrow(_ direction: Int, _ title: String) -> some View {
        let next = sheet.index + direction
        let available = sheet.frames.indices.contains(next)
        return Button { sheet.select(next) } label: {
            Image(systemName: direction < 0 ? "chevron.left" : "chevron.right")
                .font(.system(size: 15, weight: .medium))
                .foregroundStyle(Finish.paper.opacity(available ? 0.9 : 0.25))
                .frame(width: 33, height: 94).contentShape(Rectangle())
        }
        .buttonStyle(.plain).disabled(!available).help(title).accessibilityLabel(title)
        .keyboardShortcut(direction < 0 ? .leftArrow : .rightArrow, modifiers: [])
    }
}

private struct Lamp: View {
    let lit: Bool
    let selected: Bool
    var body: some View {
        let glass: [Color] = lit
            ? [Color(red: 0.73, green: 0.39, blue: 0.13), Color(red: 0.99, green: 0.71, blue: 0.35),
               Color(red: 0.84, green: 0.47, blue: 0.16)]
            : [Color(white: 0.11), Color(white: 0.24), Color(white: 0.13)]
        ZStack {
            RoundedRectangle(cornerRadius: 2)
                .fill(LinearGradient(colors: glass, startPoint: .top, endPoint: .bottom))
                .overlay(RoundedRectangle(cornerRadius: 2).strokeBorder(.white.opacity(selected ? 0.55 : 0.14)))
                .frame(width: 21, height: 7)
                .brightness(selected ? 0.12 : 0)
            if selected {
                Image(systemName: "arrowtriangle.up.fill")
                    .font(.system(size: 5)).foregroundStyle(Finish.silver).offset(y: 9)
            }
        }
    }
}
