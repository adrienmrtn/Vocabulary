import MapKit
import SwiftUI

// The terms a reader may not know (a region, an old game, a trade) are
// underlined wherever they appear. A tap opens a card at the bottom of the
// screen: what it is, and a picture or a map when seeing it helps.

/// One entry of "glossary_<code>.json", in the member's language.
struct GlossaryEntry: Decodable, Identifiable, Hashable {
    struct Place: Decodable, Hashable {
        let lat: Double
        let lon: Double
        /// How far the region reaches around its centre; 0 for a town.
        let radius_km: Double
        /// The width of the view, so that the country is recognised.
        let span_km: Double
        let label: String

        var center: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lon) }
    }

    /// The forms it takes in the texts.
    let terms: [String]
    let title: String
    let text: String
    /// A picture of the asset catalogue, without its "note_" prefix.
    var image: String?
    var image_caption: String?
    var map: Place?

    var id: String { title }
}

enum Glossary {
    private static let scheme = "bovary-note"
    private static var cache: (language: String, entries: [GlossaryEntry], terms: [(term: String, entry: Int)])?

    private static var loaded: (entries: [GlossaryEntry], terms: [(term: String, entry: Int)]) {
        let language = Translations.language.rawValue
        if let cache, cache.language == language { return (cache.entries, cache.terms) }
        var entries: [GlossaryEntry] = []
        if let url = Bundle.main.url(forResource: "glossary_\(language)", withExtension: "json"),
           let data = try? Data(contentsOf: url) {
            entries = (try? JSONDecoder().decode([GlossaryEntry].self, from: data)) ?? []
        }
        // The longest first: "jeu de quilles" wins over "quilles".
        let terms = entries.enumerated()
            .flatMap { index, entry in entry.terms.map { (term: $0, entry: index) } }
            .sorted { $0.term.count > $1.term.count }
        cache = (language, entries, terms)
        return (entries, terms)
    }

    static var all: [GlossaryEntry] { loaded.entries }

    static func entry(for url: URL) -> GlossaryEntry? {
        guard url.scheme == scheme,
              let index = Int(url.absoluteString.dropFirst(scheme.count + 1)),
              all.indices.contains(index) else { return nil }
        return all[index]
    }

    /// Where the terms stand in a text: each entry once, the first time it appears.
    private static func matches(in text: String) -> [(range: Range<String.Index>, entry: Int)] {
        var found: [(range: Range<String.Index>, entry: Int)] = []
        for (term, entry) in loaded.terms where !found.contains(where: { $0.entry == entry }) {
            var from = text.startIndex
            while let range = text.range(of: term, options: .literal, range: from..<text.endIndex) {
                if isWhole(range, in: text), !found.contains(where: { $0.range.overlaps(range) }) {
                    found.append((range, entry))
                    break
                }
                from = range.upperBound
            }
        }
        return found
    }

    /// The term is not a piece of a longer word. Japanese and Chinese set no
    /// spaces, and Korean glues its particles after the word.
    private static func isWhole(_ range: Range<String.Index>, in text: String) -> Bool {
        let code = Translations.language.rawValue
        if code == "ja" || code == "zh-Hans" { return true }
        if range.lowerBound > text.startIndex {
            let before = text[text.index(before: range.lowerBound)]
            if before.isLetter || before.isNumber { return false }
        }
        if code == "ko" { return true }
        if range.upperBound < text.endIndex {
            let after = text[range.upperBound]
            if after.isLetter || after.isNumber { return false }
        }
        return true
    }

    static func hasTerm(_ text: String) -> Bool { !matches(in: text).isEmpty }

    /// The same text with its hard terms underlined and tappable.
    /// `size` is that of the text around them.
    static func link(_ source: AttributedString, size: CGFloat) -> AttributedString {
        let plain = String(source.characters)
        var text = source
        for match in matches(in: plain) {
            let start = plain.distance(from: plain.startIndex, to: match.range.lowerBound)
            let length = plain.distance(from: match.range.lowerBound, to: match.range.upperBound)
            let lower = text.characters.index(text.startIndex, offsetBy: start)
            let upper = text.characters.index(lower, offsetBy: length)
            text[lower..<upper].link = URL(string: "\(scheme):\(match.entry)")
            text[lower..<upper].foregroundColor = Color.brandBlue
            // Bold, underlined, on a touch of blue: it reads as something to tap.
            text[lower..<upper].font = Font.figtree(size, .bold)
            text[lower..<upper].underlineStyle = Text.LineStyle(pattern: .solid, color: Color.brandBlue)
            text[lower..<upper].backgroundColor = Color.brandBlue.opacity(0.1)
        }
        return text
    }

    static func link(_ source: String, size: CGFloat) -> AttributedString { link(AttributedString(source), size: size) }
}

/// Opens the card of a term tapped anywhere in the view.
private struct GlossaryNotes: ViewModifier {
    @State private var entry: GlossaryEntry?

    func body(content: Content) -> some View {
        content
            .tint(Color.brandBlue)
            .environment(\.openURL, OpenURLAction { url in
                guard let found = Glossary.entry(for: url) else { return .systemAction }
                Haptics.tap()
                Analytics.track("glossary_opened", ["term": found.title])
                entry = found
                return .handled
            })
            .sheet(item: $entry) { GlossaryCard(entry: $0) }
    }
}

extension View {
    func glossaryNotes() -> some View { modifier(GlossaryNotes()) }
}

/// What a term is, in a few lines, with a picture or a map.
struct GlossaryCard: View {
    let entry: GlossaryEntry
    @Environment(\.dismiss) private var dismiss

    private var picture: UIImage? { entry.image.flatMap { UIImage(named: "note_\($0)") } }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(alignment: .top, spacing: 12) {
                    Text(entry.title)
                        .font(.slab(28))
                        .foregroundStyle(Color.ink)
                        .fixedSize(horizontal: false, vertical: true)
                        .accessibilityAddTraits(.isHeader)
                    Spacer(minLength: 0)
                    Button {
                        Haptics.tap()
                        dismiss()
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(Color.ink)
                            .frame(width: 36, height: 36)
                            .background(Circle().fill(Color.mist))
                            .contentShape(Circle())
                    }
                    .buttonStyle(PressStyle())
                    .accessibilityLabel(tr("Close"))
                }
                Text(entry.text)
                    .font(.figtree(18))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(5)
                    .fixedSize(horizontal: false, vertical: true)
                if let picture {
                    CaptionedPicture(image: picture, caption: entry.image_caption, height: 260)
                }
                if let place = entry.map {
                    GlossaryMap(place: place)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 24)
            .padding(.top, 28)
            .padding(.bottom, 24)
        }
        .scrollIndicators(.hidden)
        .background(Color.white.ignoresSafeArea())
        .wideMargins()
        .presentationDetents(picture == nil && entry.map == nil ? [.height(300), .large] : [.fraction(0.72), .large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(28)
        .environment(\.layoutDirection, Translations.language.isRightToLeft ? .rightToLeft : .leftToRight)
    }
}

/// The region in its country, its extent in blue.
private struct GlossaryMap: View {
    let place: GlossaryEntry.Place

    var body: some View {
        Map(initialPosition: .region(MKCoordinateRegion(center: place.center,
                                                        latitudinalMeters: place.span_km * 700,
                                                        longitudinalMeters: place.span_km * 1000)),
            interactionModes: [.pan, .zoom]) {
            if place.radius_km > 0 {
                MapCircle(center: place.center, radius: place.radius_km * 1000)
                    .foregroundStyle(Color.brandBlue.opacity(0.25))
                    .stroke(Color.brandBlue, lineWidth: 2)
            }
            Marker(place.label, coordinate: place.center)
                .tint(Color.brandBlue)
        }
        .mapStyle(.standard(pointsOfInterest: .excludingAll))
        .frame(height: 240)
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        .accessibilityLabel(place.label)
    }
}

/// A picture shown whole, with its caption and its credit.
struct CaptionedPicture: View {
    let image: UIImage
    let caption: String?
    var height: CGFloat = 280

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Image(uiImage: image)
                .resizable()
                .scaledToFit()
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                .frame(maxWidth: .infinity, maxHeight: height)
                .accessibilityLabel(caption ?? "")
            if let caption {
                Text(caption)
                    .font(.figtree(12))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityHidden(true)
            }
        }
    }
}

// MARK: - The pieces of a word or an expression

/// One piece: "coup blanc", and what it means.
struct WordPiece: Decodable, Hashable {
    let word: String
    let note: String
}

/// The pieces one under the other, joined by a plus (roots) or an arrow (one
/// form becoming the next): what makes a word or an expression click.
struct WordPieces: View {
    let pieces: [WordPiece]
    let join: String?

    private var becomes: Bool { join == "→" }

    var body: some View {
        VStack(spacing: 8) {
            ForEach(Array(pieces.enumerated()), id: \.offset) { index, piece in
                if index > 0 {
                    Image(systemName: becomes ? "arrow.down" : "plus")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(Color.brandBlue)
                        .accessibilityHidden(true)
                }
                let last = becomes && index == pieces.count - 1
                VStack(alignment: .leading, spacing: 6) {
                    Text(piece.word)
                        .font(.slab(24))
                        .foregroundStyle(last ? Color.brandBlue : Color.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(Glossary.link(piece.note, size: 17))
                        .font(.figtree(17))
                        .foregroundStyle(Color.ink)
                        .lineSpacing(4)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .fill(last ? Color.white : Color.blueTint))
                .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .stroke(Color.brandBlue, lineWidth: last ? 2 : 0))
                .rise(0.1 + Double(index) * 0.15)
            }
        }
    }
}

/// Says once per page that the underlined words can be tapped.
struct GlossaryHint: View {
    /// The texts of the page: no hint when nothing in them is underlined.
    let texts: [String?]
    /// The texts read just above: the hint was already given if one had a term.
    var before: [String?] = []

    var body: some View {
        if texts.contains(where: { Glossary.hasTerm($0 ?? "") }), !before.contains(where: { Glossary.hasTerm($0 ?? "") }) {
            Label(tr("Tap an underlined word to see what it is."), systemImage: "hand.tap.fill")
                .font(.figtree(13, .medium))
                .foregroundStyle(Color.muted)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}
