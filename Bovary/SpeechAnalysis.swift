import SwiftUI
import UIKit

// What goes further than the story of a great speech: how it came to be given,
// its picture looked at detail by detail, its stylistic devices, and what
// happened next.

/// "speech_analysis_<code>.json", in the member's language.
struct SpeechAnalysis: Decodable {
    struct Device: Decodable, Hashable {
        /// "Anaphore".
        let name: String
        /// The words of the speech where it is heard.
        let line: String
        /// What the figure is, then what it does here.
        let what: String
        let effect: String
    }

    /// How it came to this, in a few lines.
    var before: String?
    /// What happened next.
    var after: String?
    var devices: [Device]?

    struct Picture: Decodable {
        struct Detail: Decodable {
            let title: String
            let text: String
        }

        let title: String
        let intro: String
        let details: [Detail]
        let closing: String
    }

    /// Where the camera stops: shared by every language, in "speech_spots.json".
    struct Spot: Decodable {
        let x: Double
        let y: Double
        let zoom: Double
    }

    private struct File: Decodable {
        let speeches: [String: SpeechAnalysis]
        let pictures: [String: Picture]
    }

    private static var cache: (language: String, file: File?)?
    private static let spots: [String: [Spot]] = read("speech_spots") ?? [:]

    private static func read<T: Decodable>(_ name: String) -> T? {
        guard let url = Bundle.main.url(forResource: name, withExtension: "json"),
              let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(T.self, from: data)
    }

    private static var file: File? {
        let language = Translations.language.rawValue
        if let cache, cache.language == language { return cache.file }
        let file: File? = read("speech_analysis_\(language)")
        cache = (language, file)
        return file
    }

    static func of(_ lesson: Lesson) -> SpeechAnalysis? { file?.speeches[lesson.id] }

    /// The picture of a lesson with its stops, when it has been studied.
    static func picture(_ asset: String) -> (text: Picture, spots: [Spot])? {
        guard let text = file?.pictures[asset], let stops = spots[asset],
              !stops.isEmpty, stops.count == text.details.count else { return nil }
        return (text, stops)
    }
}

// MARK: - Looking closely at the picture

/// The picture stays, the eye travels: from the whole to each detail, then
/// back to the whole. The numbers on the picture lead to their detail too.
struct PictureExplorer: View {
    let asset: String
    let picture: SpeechAnalysis.Picture
    let spots: [SpeechAnalysis.Spot]

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// 0: the whole picture; 1…n: a detail; n + 1: the whole again, to conclude.
    @State private var stop = 0
    @State private var image: UIImage?

    private var last: Int { spots.count + 1 }
    private var spot: SpeechAnalysis.Spot? { spots.indices.contains(stop - 1) ? spots[stop - 1] : nil }

    private var title: String {
        if let spot = picture.details.indices.contains(stop - 1) ? picture.details[stop - 1] : nil { return spot.title }
        return stop == 0 ? picture.title : tr("The whole picture again")
    }

    private var text: String {
        if picture.details.indices.contains(stop - 1) { return picture.details[stop - 1].text }
        return stop == 0 ? picture.intro : picture.closing
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            GeometryReader { proxy in frame(proxy.size) }
                .aspectRatio(1 / 1.15, contentMode: .fit)
                .background(Color(hex: 0x14120F))
                .clipped()
                // The stops are places on the picture: never mirrored.
                .environment(\.layoutDirection, .leftToRight)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(picture.title)
            VStack(alignment: .leading, spacing: 10) {
                Text(tr("Look closer").uppercased(with: Translations.locale)
                     + (spot == nil ? "" : "  \(stop)/\(spots.count)"))
                    .font(.figtree(12, .bold))
                    .scriptTracking(0.8)
                    .foregroundStyle(Color.brandBlue)
                Text(title)
                    .font(.slab(24))
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Text(Glossary.link(text, size: 17))
                    .font(.figtree(17))
                    .lineSpacing(5)
                    .fixedSize(horizontal: false, vertical: true)
                controls
                    .padding(.top, 6)
            }
            .foregroundStyle(Color.ink)
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.white)
        }
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).stroke(Color.line, lineWidth: 1.5))
        .task(id: asset) {
            image = LessonPictures.ready(asset)
            if image == nil { image = await LessonPictures.load(asset) }
            // CI screenshots can open a given detail: -screenshotSpot 2
            let wanted = UserDefaults.standard.integer(forKey: "screenshotSpot")
            if wanted > 0 { stop = min(wanted, last) }
        }
    }

    @ViewBuilder
    private func frame(_ size: CGSize) -> some View {
        if let image, image.size.width > 0, image.size.height > 0, size.width > 0 {
            let fit = min(size.width / image.size.width, size.height / image.size.height)
            let whole = CGSize(width: image.size.width * fit, height: image.size.height * fit)
            let zoom = spot?.zoom ?? 1
            let shift = offset(whole: whole, frame: size, zoom: zoom)
            Image(uiImage: image)
                .resizable()
                .interpolation(.high)
                .frame(width: whole.width, height: whole.height)
                .overlay { if stop == 0 { marks(whole) } }
                .scaleEffect(zoom)
                .offset(shift)
                .frame(width: size.width, height: size.height)
        }
    }

    /// Brings the detail to the middle, without showing past the picture's edge.
    private func offset(whole: CGSize, frame: CGSize, zoom: Double) -> CGSize {
        guard let spot else { return .zero }
        func move(_ place: Double, _ length: CGFloat, _ room: CGFloat) -> CGFloat {
            let scaled = length * zoom
            let limit = max((scaled - room) / 2, 0)
            return min(max((0.5 - place) * scaled, -limit), limit)
        }
        return CGSize(width: move(spot.x, whole.width, frame.width), height: move(spot.y, whole.height, frame.height))
    }

    private func marks(_ whole: CGSize) -> some View {
        ForEach(Array(spots.enumerated()), id: \.offset) { index, spot in
            Button { go(index + 1) } label: {
                Text(verbatim: "\(index + 1)")
                    .font(.system(size: 13, weight: .heavy))
                    .foregroundStyle(Color.ink)
                    .frame(width: 26, height: 26)
                    .background(Circle().fill(Color.white.opacity(0.92)))
                    .overlay(Circle().stroke(Color.brandBlue, lineWidth: 2))
                    .padding(9)
                    .contentShape(Circle())
            }
            .buttonStyle(PressStyle())
            .position(x: whole.width * spot.x, y: whole.height * spot.y)
        }
    }

    private var controls: some View {
        HStack(spacing: 12) {
            Button { go(stop - 1) } label: {
                Image(systemName: "chevron.backward")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(Color.ink)
                    .frame(width: 46, height: 46)
                    .background(Circle().fill(Color.mist))
            }
            .buttonStyle(PressStyle())
            .opacity(stop == 0 ? 0.35 : 1)
            .disabled(stop == 0)
            .accessibilityLabel(tr("Back"))
            Button { go(stop == last ? 0 : stop + 1) } label: {
                Text(tr(stop == 0 ? "Explore the picture" : (stop == last ? "See it again" : "Next detail")))
                    .font(.figtree(16, .bold))
                    .foregroundStyle(Color.brandBlue)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .frame(maxWidth: .infinity, minHeight: 46)
                    .background(Capsule().fill(Color.blueTint))
            }
            .buttonStyle(PressStyle())
        }
    }

    private func go(_ next: Int) {
        guard (0...last).contains(next) else { return }
        Haptics.page()
        if next == 1, stop == 0 { Analytics.track("picture_explored", ["asset": asset]) }
        withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.9)) { stop = next }
    }
}

// MARK: - Stylistic devices

/// The figures of a speech: its name, the line where it is heard, what it is
/// and what it does.
struct SpeechDevices: View {
    let devices: [SpeechAnalysis.Device]

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(tr("Stylistic devices"))
                .font(.slab(26))
                .accessibilityAddTraits(.isHeader)
            ForEach(Array(devices.enumerated()), id: \.offset) { index, device in
                VStack(alignment: .leading, spacing: 10) {
                    HStack(spacing: 10) {
                        Text(verbatim: "\(index + 1)")
                            .font(.system(size: 14, weight: .heavy))
                            .foregroundStyle(.white)
                            .frame(width: 28, height: 28)
                            .background(Circle().fill(Color.brandBlue))
                            .accessibilityHidden(true)
                        Text(device.name)
                            .font(.figtree(19, .bold))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Text(LessonText.styled(Quotes.ensure(device.line), size: 18))
                        .readingItalic()
                        .lineSpacing(5)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.leading, 12)
                        .overlay(alignment: .leading) {
                            Capsule().fill(Color.sunYellow).frame(width: 4)
                        }
                    Text(Glossary.link(device.what, size: 15))
                        .font(.figtree(15))
                        .foregroundStyle(Color.muted)
                        .lineSpacing(4)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(Glossary.link(LessonText.styled(device.effect, size: 17), size: 17))
                        .lineSpacing(5)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(18)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.mist))
            }
        }
        .foregroundStyle(Color.ink)
    }
}

/// "How it came to this" and "What happened next": a title and a few lines.
struct SpeechHistory: View {
    let title: String
    let symbol: String
    let text: String

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Label(tr(title), systemImage: symbol)
                .font(.figtree(15, .bold))
                .foregroundStyle(Color.brandBlue)
                .accessibilityAddTraits(.isHeader)
            Text(Glossary.link(LessonText.styled(text, size: 18), size: 18))
                .lineSpacing(6)
                .fixedSize(horizontal: false, vertical: true)
        }
        .foregroundStyle(Color.ink)
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.blueTint))
    }
}
