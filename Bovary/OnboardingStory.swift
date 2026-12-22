import StoreKit
import SwiftUI

// The pages of the onboarding that tell the story of Bovary before and after
// the questions: Bovary speaking, the wall of words, the quotations on black,
// the word test played with cards, and a short lesson to try. `OnboardingView`
// decides their order; each one calls `next` when it is done.

// MARK: - Bovary speaks

/// Bovary says one line or more, typed letter by letter at a speaking pace:
/// a breath after each comma, a longer one after each full stop. A tap while
/// she types shows the whole line; the next one moves on.
struct TalkPage: View {
    /// Already translated.
    let lines: [String]
    /// The button on the last line, a key of the translations.
    var cta: String = "Continue"
    /// Which drawing of Bovary: "wave", "cheer", "think", "peek", "zen", "explore".
    var pose: String = "wave"
    let next: () -> Void

    @State private var index = 0
    /// Seconds since the current line began to appear.
    @State private var elapsed: Double = 0
    @State private var typing = true
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// Each letter lands crisply; this very short fade only removes the flicker.
    private let fade = 0.05

    private var line: String { lines[min(index, lines.count - 1)] }
    private var isLast: Bool { index >= lines.count - 1 }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 8)
            VStack(spacing: -12) {
                Mascot(size: 150, pose: pose)
                Bubble(pointer: false) {
                    typed
                        .id(index)
                        .transition(.opacity)
                        .padding(.top, 10)
                }
                .rise(0.1)
            }
            .padding(.horizontal, OnboardingLayout.side)
            if lines.count > 1 {
                HStack(spacing: 6) {
                    ForEach(lines.indices, id: \.self) { dot in
                        Capsule()
                            .fill(dot <= index ? Color.brandBlue : Color.line)
                            .frame(width: dot == index ? 18 : 6, height: 6)
                    }
                }
                .padding(.top, 18)
                .animation(.spring(response: 0.35, dampingFraction: 0.8), value: index)
                .accessibilityHidden(true)
            }
            Spacer(minLength: 16)
            Spacer(minLength: 0)
            OnboardingFooter(cta: isLast ? cta : "Continue", action: advance)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .onTapGesture { if typing { advance() } }
        .task(id: index) { await write() }
    }

    /// When each letter starts to appear, with a breath after punctuation.
    private func schedule(_ characters: [Character]) -> [Double] {
        var times: [Double] = []
        var time = 0.0
        for character in characters {
            times.append(time)
            switch character {
            case ".", ":", "!", "?", "…": time += 0.2
            case ",", ";": time += 0.1
            default: time += 0.03
            }
        }
        return times
    }

    /// The whole line holds its place from the start: the bubble does not grow while it is typed.
    private var typed: some View {
        let characters = Array(line)
        let times = schedule(characters)
        var shown = 0
        while shown < characters.count, elapsed >= times[shown] + fade { shown += 1 }
        var text = Text(verbatim: String(characters.prefix(shown)))
        var position = shown
        while position < characters.count, elapsed > times[position] {
            let opacity = min(1, (elapsed - times[position]) / fade)
            text = text + Text(verbatim: String(characters[position])).foregroundColor(Color.ink.opacity(opacity))
            position += 1
        }
        text = text + Text(verbatim: String(characters.dropFirst(position))).foregroundColor(.clear)
        return text
            .font(.figtree(23, .semibold))
            .foregroundStyle(Color.ink)
            .lineSpacing(3)
            .multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity)
            .accessibilityLabel(line)
    }

    private func advance() {
        if typing {
            // The first tap shows the whole line.
            typing = false
            elapsed = .greatestFiniteMagnitude
            Haptics.tap()
        } else if !isLast {
            elapsed = 0
            typing = true
            withAnimation(.spring(response: 0.45, dampingFraction: 0.85)) { index += 1 }
        } else {
            next()
        }
    }

    @MainActor
    private func write() async {
        let characters = Array(line)
        if reduceMotion {
            elapsed = .greatestFiniteMagnitude
            typing = false
            return
        }
        let times = schedule(characters)
        let total = (times.last ?? 0) + fade
        typing = true
        elapsed = 0
        try? await Task.sleep(nanoseconds: 450_000_000)
        let start = Date()
        var ticks = 0
        while typing {
            if Task.isCancelled { return }
            let now = Date().timeIntervalSince(start)
            if now >= total { break }
            elapsed = now
            // A light tick every few letters, like a pen on paper.
            let reached = times.prefix { $0 <= now }.count
            if reached / 5 > ticks {
                ticks = reached / 5
                Haptics.select()
            }
            try? await Task.sleep(nanoseconds: 16_000_000)
        }
        if Task.isCancelled { return }
        elapsed = .greatestFiniteMagnitude
        typing = false
    }
}

// MARK: - The wall of words

/// Three rows of the lessons' pictures that drift slowly, each its own way,
/// every picture swaying a little. The edges fade out.
struct WordWall: View {
    var tile: CGFloat = 92
    var spacing: CGFloat = 12

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// Pictures that ship with the app, never the same one in two rows.
    private static let rows: [[String]] = [
        ["lesson_sibylle", "lesson_w_ephemere", "lesson_hugo", "lesson_w_onirique", "lesson_venus",
         "lesson_w_limpide", "lesson_gargantua", "lesson_w_ferveur"],
        // The pictures of the topics, as in the themes.
        ["iso_emotions", "iso_literature", "iso_history", "iso_debate", "iso_nature", "iso_science",
         "iso_travel", "iso_society", "iso_voices"],
        ["lesson_s_pericles", "lesson_w_felicite", "lesson_rimbaud", "lesson_w_sagace", "lesson_spartans",
         "lesson_w_truculent", "lesson_helene", "lesson_w_allegresse", "lesson_lincoln"]
    ]
    /// Points per second; a negative speed drifts to the right.
    private static let speeds: [Double] = [15, -19, 12]

    var body: some View {
        TimelineView(.animation(paused: reduceMotion)) { timeline in
            let time = timeline.date.timeIntervalSinceReferenceDate
            VStack(spacing: spacing) {
                ForEach(Self.rows.indices, id: \.self) { row in
                    rowView(Self.rows[row], row: row, time: time)
                }
            }
        }
        .mask(
            LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.14),
                                   .init(color: .black, location: 0.86), .init(color: .clear, location: 1)],
                           startPoint: .leading, endPoint: .trailing)
        )
        .accessibilityHidden(true)
    }

    private func rowView(_ images: [String], row: Int, time: Double) -> some View {
        let step = Double(tile + spacing)
        let period = step * Double(images.count)
        var shift = (time * Self.speeds[row % Self.speeds.count]).truncatingRemainder(dividingBy: period)
        if shift < 0 { shift += period }
        // The row is laid twice end to end, so the loop never shows.
        return Color.clear
            .frame(height: tile + 14)
            .overlay(alignment: .leading) {
                HStack(spacing: spacing) {
                    ForEach(0..<(images.count * 2), id: \.self) { item in
                        let wave = Double(item % images.count) * 0.9 + Double(row) * 1.7
                        Image(images[item % images.count])
                            .resizable()
                            .scaledToFill()
                            .frame(width: tile, height: tile)
                            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .stroke(Color.white, lineWidth: 3))
                            .shadow(color: Color.blueDark.opacity(0.12), radius: 6, y: 3)
                            .rotationEffect(.degrees(sin(time * 0.55 + wave) * 2.4))
                            .offset(y: CGFloat(sin(time * 0.8 + wave) * 5))
                    }
                }
                .offset(x: -CGFloat(shift))
            }
            .clipped()
    }
}

/// What can honestly be said of Bovary, under the wall of words. The figures
/// come from the catalogue itself, never from a guess.
enum BovaryFacts {
    /// The lessons of the language being learned, rounded down to a ten.
    static var lessons: String {
        let count = LessonCatalog.all.count
        return count >= 20 ? "\(count / 10 * 10)+" : "\(max(count, 1))"
    }
}

/// "Discover the secrets of your language every day": the wall of words,
/// the promise, and the rating between two laurels.
struct SecretsPage: View {
    let next: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 0) {
                    WordWall(tile: 78, spacing: 10)
                        .padding(.top, 14)
                        .rise(0.05)
                    VStack(spacing: 12) {
                        Text(tr("Discover the secrets of your language every day"))
                            .font(.slab(28))
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                            .rise(0.25)
                        Text(tr("Get cultured without even noticing."))
                            .font(.figtree(17))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                            .rise(0.35)
                    }
                    .padding(.horizontal, OnboardingLayout.side)
                    .padding(.top, 18)
                    RatingBadge()
                        .padding(.top, 22)
                        .rise(0.5)
                }
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: "Continue", action: next)
        }
    }
}

/// The rating, alone and centred between two laurels: 4.8 and five stars.
struct RatingBadge: View {
    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "laurel.leading")
                .font(.system(size: 54, weight: .regular))
                .foregroundStyle(Color.sunYellow)
            VStack(spacing: 4) {
                Text(verbatim: (4.8).formatted(.number.precision(.fractionLength(1))))
                    .font(.slab(46))
                    .foregroundStyle(Color.ink)
                HStack(spacing: 3) {
                    ForEach(0..<5, id: \.self) { star in
                        Image(systemName: "star.fill")
                            .font(.system(size: 17))
                            .foregroundStyle(Color.sunYellow)
                            .modifier(Pop(delay: 0.6 + Double(star) * 0.08))
                    }
                }
                Text(tr("average rating"))
                    .font(.figtree(14, .semibold))
                    .foregroundStyle(Color.muted)
                    .padding(.top, 2)
            }
            Image(systemName: "laurel.trailing")
                .font(.system(size: 54, weight: .regular))
                .foregroundStyle(Color.sunYellow)
        }
        .padding(.vertical, 16)
        .padding(.horizontal, 22)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.mist))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr("Rated %@ out of 5", (4.8).formatted(.number.precision(.fractionLength(1)))))
    }
}

// MARK: - A scene that breathes

/// One of the drawings of the kit on a soft blue ground, slowly breathing,
/// with a title and a quieter line: "all the richness of your language".
struct ScenePage: View {
    let scene: String
    /// Already translated.
    var tag: String? = nil
    let title: String
    var subtitle: String? = nil
    var cta: String = "Continue"
    let next: () -> Void

    @State private var breathe = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        OnboardingPage(cta: cta, next: next) {
            VStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 28, style: .continuous).fill(Color.blueTint)
                    Image(scene)
                        .resizable()
                        .scaledToFit()
                        .padding(26)
                        .scaleEffect(breathe ? 1.05 : 0.98)
                }
                .frame(maxWidth: .infinity)
                .frame(height: 320)
                .accessibilityHidden(true)
                .rise(0.05)
                .padding(.bottom, 10)
                if let tag {
                    TagPill(text: tag).rise(0.15)
                }
                Text(title)
                    .font(.slab(30))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.22)
                if let subtitle {
                    Text(subtitle)
                        .font(.figtree(17))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                        .rise(0.32)
                }
            }
            .frame(maxWidth: .infinity)
        }
        .onAppear {
            guard !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 6).repeatForever(autoreverses: true)) { breathe = true }
        }
    }
}

// MARK: - Why Bovary: the quotations on black

/// The onboarding's quotations in the member's language, read from
/// "obquotes_<code>.json": the manifesto on black, and the three famous quotes.
/// Every text in it is already in that language, never a key to translate.
struct OnboardingQuotes: Decodable {
    struct Manifesto: Decodable {
        let id: String
        let author: String
        let text: String
        let source: String
        /// A photograph in the assets, when there is one.
        let portrait: String?
    }

    struct Famous: Decodable {
        let text: String
        /// Who, and when: "René Descartes · 1637".
        let author: String
        /// What it really meant, told under the first card.
        let explain: String?
    }

    let manifesto: [Manifesto]
    let quotations: [Famous]

    private static var cache: (language: String, quotes: OnboardingQuotes?)?

    /// The quotations of the member's language, or nil when it has none.
    static var current: OnboardingQuotes? {
        let language = Translations.language.rawValue
        if let cache, cache.language == language { return cache.quotes }
        var quotes: OnboardingQuotes?
        if let url = Bundle.main.url(forResource: "obquotes_\(language)", withExtension: "json"),
           let data = try? Data(contentsOf: url) {
            quotes = try? JSONDecoder().decode(OnboardingQuotes.self, from: data)
        }
        cache = (language, quotes)
        return quotes
    }
}

/// A quotation of the manifesto: a photograph, the words, who and when.
/// The texts are already in the member's language.
struct ManifestoQuote: Identifiable {
    let id: String
    /// A photograph in the assets; without one, the author's initials stand in a medallion.
    let portrait: String?
    let text: String
    let source: String
    let author: String

    /// The author's initials, for the medallion: "Victor Hugo" gives "VH".
    var initials: String {
        let words = author.split(separator: " ").filter { $0.first?.isLetter == true }
        let picked = words.count > 1 ? [words.first!, words.last!] : Array(words.prefix(1))
        return picked.compactMap { $0.first.map { String($0).uppercased(with: Translations.locale) } }.joined()
    }

    /// Those of the member's language, chosen among authors their country knows well.
    static var all: [ManifestoQuote] {
        if let quotes = OnboardingQuotes.current?.manifesto, !quotes.isEmpty {
            return quotes.map {
                ManifestoQuote(id: $0.id, portrait: $0.portrait, text: $0.text, source: $0.source, author: $0.author)
            }
        }
        return fallback
    }

    /// The English five, through the translations, should a language have no file.
    private static var fallback: [ManifestoQuote] {
        [
            ManifestoQuote(id: "wittgenstein", portrait: "portrait_wittgenstein",
                           text: tr("The limits of my language mean the limits of my world."),
                           source: tr("Tractatus, 1921"), author: "Ludwig Wittgenstein"),
            ManifestoQuote(id: "twain", portrait: "portrait_twain",
                           text: tr("The difference between the almost right word and the right word is the difference between the lightning bug and the lightning."),
                           source: tr("Letter, 1888"), author: "Mark Twain"),
            ManifestoQuote(id: "camus", portrait: "portrait_camus",
                           text: tr("To misname things is to add to the world's misfortune."),
                           source: tr("1944"), author: "Albert Camus"),
            ManifestoQuote(id: "flaubert", portrait: "portrait_flaubert",
                           text: tr("Human speech is like a cracked kettle on which we tap crude rhythms for bears to dance to, while we long to make music that will melt the stars."),
                           source: tr("Madame Bovary, 1857"), author: "Gustave Flaubert"),
            ManifestoQuote(id: "kipling", portrait: "portrait_kipling",
                           text: tr("Words are, of course, the most powerful drug used by mankind."),
                           source: tr("Speech, 1923"), author: "Rudyard Kipling")
        ]
    }
}

/// "Here's why we created Bovary": on black, the quotations come one per tap,
/// each with its photograph in black and white. The last tap moves on.
struct WhyBovaryPage: View {
    let next: () -> Void
    @State private var shown = 0

    private let quotes = ManifestoQuote.all

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ScrollViewReader { reader in
                ScrollView {
                    VStack(alignment: .leading, spacing: 0) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(tr("Here's why we created Bovary"))
                                .font(.slab(30))
                                .foregroundStyle(.white)
                                .fixedSize(horizontal: false, vertical: true)
                            Text(tr("Great minds said it long before us."))
                                .font(.figtree(17))
                                .foregroundStyle(Color.white.opacity(0.7))
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .rise(0.05)
                        VStack(alignment: .leading, spacing: 26) {
                            ForEach(Array(quotes.enumerated()), id: \.element.id) { item, quote in
                                row(quote)
                                    .opacity(item < shown ? 1 : 0)
                                    .offset(y: item < shown ? 0 : 18)
                                    .id(quote.id)
                                    .accessibilityHidden(item >= shown)
                            }
                        }
                        .padding(.top, 30)
                    }
                    .padding(.horizontal, OnboardingLayout.side)
                    .padding(.top, OnboardingLayout.top)
                    .padding(.bottom, 20)
                }
                .scrollIndicators(.hidden)
                .onChange(of: shown) { _, now in
                    guard now > 0, now <= quotes.count else { return }
                    withAnimation(.easeInOut(duration: 0.4)) { reader.scrollTo(quotes[now - 1].id, anchor: .bottom) }
                }
            }
            LightTapHint()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .contentShape(Rectangle())
        .onTapGesture(perform: advance)
        .accessibilityAddTraits(.isButton)
        .task {
            // The first one comes by itself, so the page never looks empty.
            try? await Task.sleep(nanoseconds: 900_000_000)
            if !Task.isCancelled && shown == 0 { reveal() }
        }
    }

    private func row(_ quote: ManifestoQuote) -> some View {
        HStack(alignment: .top, spacing: 14) {
            portrait(quote)
                .frame(width: 56, height: 56)
                .clipShape(Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 6) {
                Text(verbatim: Quotes.wrap(quote.text))
                    .font(.system(size: 19, design: .serif).readingItalic())
                    .foregroundStyle(.white)
                    .lineSpacing(2)
                    .fixedSize(horizontal: false, vertical: true)
                Text(verbatim: "\(quote.author) · \(quote.source)")
                    .font(.figtree(13))
                    .foregroundStyle(Color.white.opacity(0.6))
            }
            Spacer(minLength: 0)
        }
    }

    /// The photograph in black and white, or the initials in a blue medallion.
    @ViewBuilder
    private func portrait(_ quote: ManifestoQuote) -> some View {
        if let name = quote.portrait {
            Image(name)
                .resizable()
                .scaledToFill()
                .saturation(0)
        } else {
            Circle()
                .fill(LinearGradient(colors: [Color.blueDark, Color.brandBlue],
                                     startPoint: .topLeading, endPoint: .bottomTrailing))
                .overlay(Circle().strokeBorder(Color.white.opacity(0.35), lineWidth: 1.5))
                .overlay {
                    Text(verbatim: quote.initials)
                        .font(.system(size: 20, weight: .semibold, design: .serif))
                        .foregroundStyle(.white)
                        .minimumScaleFactor(0.6)
                }
        }
    }

    private func advance() {
        if shown < quotes.count {
            reveal()
        } else {
            Haptics.tap()
            next()
        }
    }

    private func reveal() {
        withAnimation(.spring(response: 0.5, dampingFraction: 0.85)) { shown += 1 }
        Haptics.page()
    }
}

/// "Tap to continue" in white, pulsing, at the bottom of a dark page.
struct LightTapHint: View {
    @State private var pulse = false

    var body: some View {
        Text(tr("Tap to continue"))
            .font(.figtree(15, .semibold))
            .foregroundStyle(Color.white.opacity(0.7))
            .opacity(pulse ? 1 : 0.45)
            .frame(maxWidth: .infinity)
            .frame(height: 56)
            .onAppear {
                withAnimation(.easeInOut(duration: 1.1).repeatForever(autoreverses: true)) { pulse = true }
            }
            .accessibilityHidden(true)
    }
}

// MARK: - Speeches

/// "Speeches that changed history": three speech lessons fan out like cards
/// laid on a table, then one sentence that stayed rises over them.
struct SpeechesPage: View {
    let next: () -> Void
    @State private var fanned = false
    @State private var quoted = false

    /// Three great speeches of the language being learned, those with a picture at hand first.
    private let speeches: [Lesson] = {
        let all = LessonCatalog.all.filter { $0.kind == .speech }
        let ready = all.filter { LessonPictures.ready($0.cover) != nil }
        return Array((ready + all.filter { LessonPictures.ready($0.cover) == nil }).prefix(3))
    }()

    var body: some View {
        OnboardingPage(cta: "Continue", next: next) {
            VStack(spacing: 14) {
                ZStack {
                    ForEach(Array(speeches.enumerated()), id: \.element.id) { item, lesson in
                        let spread = CGFloat(item) - CGFloat(speeches.count - 1) / 2
                        card(lesson)
                            .rotationEffect(.degrees(fanned ? Double(spread) * 9 : 0))
                            .offset(x: fanned ? spread * 86 : 0, y: fanned ? abs(spread) * 18 : 0)
                            .zIndex(spread == 0 ? 2 : 1)
                    }
                    if quoted {
                        Text(verbatim: Quotes.wrap("I have a dream."))
                            .font(.system(size: 19, design: .serif).readingItalic())
                            .foregroundStyle(Color.ink)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 11)
                            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.white))
                            .shadow(color: Color.blueDark.opacity(0.22), radius: 10, y: 6)
                            .rotationEffect(.degrees(-4))
                            .offset(y: -138)
                            .zIndex(3)
                            .transition(.scale(scale: 0.4).combined(with: .opacity))
                    }
                }
                .padding(.top, 34)
                .frame(height: 330)
                .frame(maxWidth: .infinity)
                .accessibilityHidden(true)
                TagPill(text: tr("Great speeches"))
                    .rise(0.3)
                Text(tr("Relive the speeches that changed history"))
                    .font(.slab(29))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.35)
                Text(tr("Who spoke, what was at stake, and the words that carried the crowd."))
                    .font(.figtree(17))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.45)
            }
            .frame(maxWidth: .infinity)
        }
        .task {
            try? await Task.sleep(nanoseconds: 300_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(.spring(response: 0.7, dampingFraction: 0.72)) { fanned = true }
            Haptics.page()
            try? await Task.sleep(nanoseconds: 700_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(.spring(response: 0.45, dampingFraction: 0.6)) { quoted = true }
            Haptics.tap()
        }
    }

    private func card(_ lesson: Lesson) -> some View {
        Color.mist
            .overlay(LessonPicture(name: lesson.cover, fill: true))
            .clipped()
            .frame(width: 168, height: 236)
            .overlay(alignment: .bottomLeading) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(lesson.title)
                        .font(.figtree(14, .bold))
                        .lineLimit(2)
                    Text(lesson.hand)
                        .font(.figtree(11))
                        .foregroundStyle(Color.muted)
                        .lineLimit(1)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.white)
            }
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(Color.white, lineWidth: 4))
            .shadow(color: Color.blueDark.opacity(0.18), radius: 12, y: 6)
    }
}

// MARK: - Quotations

/// "Quotes everyone uses, finally explained": three quotation cards land one
/// after the other; the first opens to tell what it really meant.
struct QuotationsPage: View {
    let next: () -> Void
    @State private var shown = 0
    @State private var opened = false

    private struct Item {
        /// Already in the member's language.
        let text: String
        let author: String
    }

    /// The three quotes of the member's language, with what the first one meant.
    private let items: [Item]
    private let explanation: String

    init(next: @escaping () -> Void) {
        self.next = next
        if let famous = OnboardingQuotes.current?.quotations, !famous.isEmpty {
            items = famous.prefix(3).map { Item(text: $0.text, author: $0.author) }
            explanation = famous.first?.explain ?? ""
        } else {
            items = [
                Item(text: tr("I think, therefore I am."), author: "René Descartes · 1637"),
                Item(text: tr("To be, or not to be, that is the question."), author: "William Shakespeare · 1603"),
                Item(text: tr("I came, I saw, I conquered."), author: "Julius Caesar · 47 BC")
            ]
            explanation = tr("Descartes doubts everything, even his own body. One thing resists: the doubt itself proves that someone is thinking.")
        }
    }

    var body: some View {
        OnboardingPage(cta: "Continue", next: next) {
            VStack(spacing: 14) {
                Image("obj_bubble")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 70)
                    .modifier(Pop(delay: 0.05))
                    .accessibilityHidden(true)
                Text(tr("Famous quotes, finally explained"))
                    .font(.slab(29))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.1)
                Text(tr("Who said it, when, and what it really meant."))
                    .font(.figtree(17))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.15)
                VStack(spacing: 10) {
                    ForEach(items.indices, id: \.self) { item in
                        card(items[item], first: item == 0)
                            .opacity(item < shown ? 1 : 0)
                            .offset(x: item < shown ? 0 : (item % 2 == 0 ? -30 : 30))
                            .rotationEffect(.degrees(item < shown ? 0 : (item % 2 == 0 ? -4 : 4)))
                    }
                }
                .padding(.top, 8)
            }
            .frame(maxWidth: .infinity)
        }
        .task {
            for item in 1...items.count {
                try? await Task.sleep(nanoseconds: item == 1 ? 450_000_000 : 380_000_000)
                guard !Task.isCancelled else { return }
                withAnimation(.spring(response: 0.5, dampingFraction: 0.78)) { shown = item }
                Haptics.select()
            }
            try? await Task.sleep(nanoseconds: 500_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(.spring(response: 0.5, dampingFraction: 0.85)) { opened = true }
        }
    }

    private func card(_ item: Item, first: Bool) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(verbatim: Quotes.wrap(item.text))
                .font(.system(size: 18, design: .serif).readingItalic())
                .foregroundStyle(Color.ink)
                .fixedSize(horizontal: false, vertical: true)
            Text(verbatim: item.author)
                .font(.figtree(13))
                .foregroundStyle(Color.muted)
            if first && opened && !explanation.isEmpty {
                Text(explanation)
                    .font(.figtree(14))
                    .foregroundStyle(Color.blueDark)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 4)
                    .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(first ? Color.blueTint : Color.mist))
    }
}

// MARK: - Books a year

/// "How many books do you read a year?", on a slider from none to fifty and
/// more. The pile of books grows with the answer.
struct BooksPage: View {
    static let question = "How many books do you read a year?"
    let next: () -> Void
    @State private var books: Double = 6

    private var count: Int { Int(books.rounded()) }

    private var verdict: String {
        switch count {
        case 0: return tr("No problem, I'll bring the stories to you.")
        case 1...4: return tr("A few good books, that's a fine start.")
        case 5...14: return tr("A real reader!")
        case 15...39: return tr("A great reader. You'll love the rare words.")
        default: return tr("A devourer of books. Respect.")
        }
    }

    var body: some View {
        OnboardingPage(title: tr("How many books do you read a year?"),
                       subtitle: tr("Roughly, there's no wrong answer."),
                       cta: "Continue", next: {
                           UserStore.shared.setOnboarding(Self.question, answers: ["\(count)"])
                           Analytics.track("onboarding_answer", ["question": Self.question, "answer": "\(count)"])
                           next()
                       }) {
            VStack(spacing: 18) {
                Image("obj_books")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 90 + CGFloat(min(count, 50)) * 1.6)
                    .animation(.spring(response: 0.4, dampingFraction: 0.7), value: count)
                    .frame(height: 180, alignment: .bottom)
                    .accessibilityHidden(true)
                    .rise(0.1)
                Text(count >= 50 ? "50+" : "\(count)")
                    .font(.figtree(64, .bold))
                    .foregroundStyle(Color.brandBlue)
                    .contentTransition(.numericText())
                    .animation(.snappy, value: count)
                Text(verdict)
                    .font(.figtree(16, .semibold))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .frame(minHeight: 44)
                    .animation(.easeOut(duration: 0.2), value: verdict)
                Slider(value: $books, in: 0...50, step: 1)
                    .tint(Color.brandBlue)
                    .onChange(of: count) { _, _ in Haptics.select() }
                    .accessibilityLabel(tr("How many books do you read a year?"))
                HStack {
                    Text(verbatim: "0")
                    Spacer()
                    Text(verbatim: "50+")
                }
                .font(.figtree(13, .semibold))
                .foregroundStyle(Color.muted)
            }
            .padding(.top, 6)
        }
    }
}

// MARK: - The word test, with cards

/// The fifteen words of the test, in the member's language, from
/// "testwords_<code>.json": five fairly simple, five hard, five that almost
/// nobody knows but that are worth knowing. Read once per language, so the
/// result, the lesson to try and the profile all read the same list.
enum WordTest {
    struct Card: Identifiable {
        let id: String
        /// What is shown, in the member's language.
        let word: String
        /// How it reads, for a script where that helps (the kana of a Japanese word).
        let reading: String?
        /// 0 fairly simple, 1 hard, 2 rare.
        let level: Int
        /// The lesson that tells it, when the catalogue has one.
        let lesson: Lesson?
        /// What it means, in a sentence.
        let definition: String
        /// Where it comes from, for the lesson to try.
        let etymology: String?
        /// A short story told around it, for the lesson to try.
        let story: String?
        /// A sentence that uses the word, for the lesson to try.
        var example: String? = nil
        /// Words close in meaning, and one that says the opposite.
        var synonyms: [String] = []
        var antonym: String? = nil
        /// How to use it well: a nuance, a trap, a register.
        var tip: String? = nil
        /// Its roots, each with its meaning, and how they join ("+" or "→").
        var parts: [WordPiece] = []
        var join: String? = nil
        /// A picture of the thing itself, without its "note_" prefix.
        var image: String? = nil
        var imageCaption: String? = nil

        /// Whether the lesson to try has a page on how to use the word.
        var hasUsage: Bool { example != nil || !synonyms.isEmpty || tip != nil }

        /// Whether the lesson to try can be told on this word.
        var hasDemo: Bool { !definition.isEmpty && etymology != nil && story != nil }
    }

    /// One entry of "testwords_<code>.json".
    private struct Entry: Decodable {
        let word: String
        let reading: String?
        let level: Int
        let definition: String
        let etymology: String?
        let story: String?
        let example: String?
        let synonyms: [String]?
        let antonym: String?
        let tip: String?
        let parts: [WordPiece]?
        let join: String?
        let image: String?
        let image_caption: String?
    }

    /// The keys the answers are saved under, one per level (read by the profile page).
    static let keys = ["Beginner words", "Intermediate words", "Advanced words"]

    private static var cache: (language: String, cards: [Card])?

    static var cards: [Card] {
        let language = Translations.language.rawValue
        if let cache, cache.language == language { return cache.cards }
        var result: [Card] = []
        if let url = Bundle.main.url(forResource: "testwords_\(language)", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let entries = try? JSONDecoder().decode([Entry].self, from: data) {
            result = entries.map { entry in
                Card(id: entry.word, word: entry.word, reading: entry.reading,
                     level: min(max(entry.level, 0), 2), lesson: lesson(for: entry.word),
                     definition: entry.definition, etymology: entry.etymology, story: entry.story,
                     example: entry.example, synonyms: entry.synonyms ?? [], antonym: entry.antonym, tip: entry.tip,
                     parts: entry.parts ?? [], join: entry.join,
                     image: entry.image, imageCaption: entry.image_caption)
            }
        }
        if result.isEmpty { result = fallback }
        cache = (language, result)
        return result
    }

    /// The lesson of the catalogue on this word, if there is one.
    private static func lesson(for word: String) -> Lesson? {
        let key = word.lowercased()
        return LessonCatalog.word(key)
            ?? LessonCatalog.all.first { $0.kind == .word && $0.title.lowercased() == key }
    }

    /// Should a language have no file: the English words through the
    /// translations, and five rare words that each have a lesson.
    private static var fallback: [Card] {
        let everyday = ["Genuine", "Squint", "Whisper", "Jumble", "Borrow"]
        let literary = ["Morose", "Impeccable", "Squander", "Pervasive", "Deportment"]
        var result: [Card] = []
        for word in everyday {
            result.append(Card(id: word, word: tr(word), reading: nil, level: 0, lesson: nil,
                               definition: "", etymology: nil, story: nil))
        }
        for word in literary {
            result.append(Card(id: word, word: tr(word), reading: nil, level: 1, lesson: nil,
                               definition: "", etymology: nil, story: nil))
        }
        for lesson in LearnWordsPage.picks.prefix(5) {
            result.append(Card(id: lesson.id, word: lesson.title, reading: nil, level: 2, lesson: lesson,
                               definition: "", etymology: nil, story: nil))
        }
        return result
    }

    /// The ids of the words the member knows, filled in as the cards go.
    static var known: Set<String> = []
    /// Whether the test was played in this launch.
    static var played = false

    /// The word the lesson to try is told on: the first rare word the member
    /// did not know, else the first hard one, else a simple one; when they
    /// knew them all, the last rare word. Only words with a definition, an
    /// etymology and a story are picked.
    static var demoWord: (card: Card, unknown: Bool)? {
        let told = cards.filter(\.hasDemo)
        for level in [2, 1, 0] {
            if let card = told.first(where: { $0.level == level && !known.contains($0.id) }) {
                return (card, true)
            }
        }
        if let card = told.last { return (card, false) }
        return nil
    }

    /// A lesson of the catalogue to try: that of the demo word when it has
    /// one, else that of a word the member did not know, else any.
    static var lessonToTry: (lesson: Lesson, unknown: Bool)? {
        if let pick = demoWord, let lesson = pick.card.lesson { return (lesson, pick.unknown) }
        if let card = cards.first(where: { $0.lesson != nil && !known.contains($0.id) }), let lesson = card.lesson {
            return (lesson, true)
        }
        if let lesson = cards.compactMap(\.lesson).first { return (lesson, false) }
        if let lesson = LessonCatalog.all.first(where: { $0.kind == .word }) { return (lesson, false) }
        return nil
    }

    static func save() {
        played = true
        for (level, key) in keys.enumerated() {
            let words = cards.filter { $0.level == level && known.contains($0.id) }.map(\.id)
            UserStore.shared.setOnboarding(key, answers: words.isEmpty ? ["None of these"] : words)
        }
        Analytics.track("onboarding_answer", [
            "question": "Word test",
            "answer": "\(known.count)",
            "answers": Array(known)
        ])
    }
}

/// "Let's see where you stand": the words come as a stack of cards. Swipe
/// right for a word you know, left for one you don't, or use the buttons.
struct WordTestPage: View {
    let next: () -> Void

    @State private var index = 0
    @State private var drag: CGSize = .zero
    @State private var armed = false
    /// The cards already answered, and the side they left from.
    @State private var gone: [String: CGFloat] = [:]

    private let cards = WordTest.cards
    // In Arabic and Hebrew the whole page is mirrored, drag and offsets
    // included: a swipe toward "I know it" (the trailing side) still says so.
    private static let levelNames = ["Everyday word", "Literary word", "Rare word"]
    private static let levelArt = ["obj_bubble", "obj_quill", "obj_lorgnette"]

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 8) {
                TagPill(text: tr("Word %@ of %@", "\(min(index + 1, cards.count))", "\(cards.count)"))
                    .contentTransition(.numericText())
                Text(tr("Do you know this word?"))
                    .font(.slab(28))
                    .fixedSize(horizontal: false, vertical: true)
                Text(tr("Be honest. Swipe the card, or use the buttons."))
                    .font(.figtree(16))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .rise(0.05)
            ZStack {
                ForEach(Array(cards.enumerated()).reversed(), id: \.element.id) { item, card in
                    if item <= index + 2 {
                        let depth = max(0, item - index)
                        let exit = gone[card.id]
                        let x = exit ?? (item == index ? drag.width : 0)
                        cardView(card, top: item == index)
                            .scaleEffect(1 - CGFloat(depth) * 0.05)
                            .offset(y: CGFloat(depth) * 16)
                            .rotationEffect(.degrees(depth == 0 ? Double(x) / 22 : (depth == 1 ? 2.5 : -2.5)))
                            .offset(x: x, y: item == index ? drag.height * 0.15 : 0)
                            .opacity(exit == nil ? 1 : 0)
                            .zIndex(Double(cards.count - item))
                            .allowsHitTesting(item == index)
                    }
                }
            }
            .padding(.bottom, 30)
            .frame(maxHeight: .infinity)
            .rise(0.15)
            HStack(spacing: 12) {
                answerButton(tr("I don't know"), filled: false) { answer(false) }
                answerButton(tr("I know it"), filled: true) { answer(true) }
            }
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.top, OnboardingLayout.top)
        .padding(.bottom, OnboardingLayout.bottom)
        .onAppear { WordTest.known = [] }
    }

    private func cardView(_ card: WordTest.Card, top: Bool) -> some View {
        VStack(spacing: 16) {
            Image(Self.levelArt[card.level])
                .resizable()
                .scaledToFit()
                .frame(height: 70)
                .accessibilityHidden(true)
            VStack(spacing: 4) {
                Text(card.word)
                    .font(.slab(36))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.5)
                if let reading = card.reading {
                    Text(reading)
                        .font(.figtree(16))
                        .foregroundStyle(Color.muted)
                }
            }
            TagPill(text: tr(Self.levelNames[card.level]),
                    fill: card.level == 2 ? Color.sunYellow : Color.blueTint)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
        .frame(height: 300)
        .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).stroke(Color.line, lineWidth: 2))
        .shadow(color: Color.blueDark.opacity(0.12), radius: 14, y: 8)
        .overlay(alignment: .topLeading) {
            if top { stamp(tr("I know it"), Color(hex: 0x2E9E5B)).opacity(stampOpacity(true)).padding(16) }
        }
        .overlay(alignment: .topTrailing) {
            if top { stamp(tr("I don't know"), Color.ink).opacity(stampOpacity(false)).padding(16) }
        }
        .gesture(
            DragGesture()
                .onChanged { value in
                    guard top else { return }
                    drag = value.translation
                    let nowArmed = abs(value.translation.width) > 90
                    if nowArmed != armed {
                        armed = nowArmed
                        Haptics.select()
                    }
                }
                .onEnded { value in
                    guard top else { return }
                    if value.translation.width > 90 {
                        answer(true)
                    } else if value.translation.width < -90 {
                        answer(false)
                    } else {
                        withAnimation(.snappy) { drag = .zero }
                    }
                }
        )
        .accessibilityElement(children: .combine)
    }

    private func stamp(_ text: String, _ color: Color) -> some View {
        Text(text)
            .font(.figtree(17, .bold))
            .foregroundStyle(.white)
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(color))
    }

    private func stampOpacity(_ forKnown: Bool) -> Double {
        let amount = Double(drag.width) / 90
        return min(1, max(0, forKnown ? amount : -amount))
    }

    private func answerButton(_ title: String, filled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.figtree(17, .semibold))
                .foregroundStyle(filled ? Color.white : Color.ink)
                .frame(maxWidth: .infinity)
                .frame(height: 56)
                .background(Capsule().fill(filled ? Color.brandBlue : Color.white))
                .overlay(Capsule().strokeBorder(filled ? Color.clear : Color.line, lineWidth: 2))
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
        .disabled(index >= cards.count)
    }

    private func answer(_ knows: Bool) {
        guard cards.indices.contains(index) else { return }
        let current = cards[index]
        armed = false
        if knows {
            WordTest.known.insert(current.id)
            Haptics.success()
        } else {
            Haptics.tap()
        }
        // The card leaves on the answer's side while the next one comes up.
        let last = index >= cards.count - 1
        withAnimation(.easeOut(duration: 0.28)) {
            gone[current.id] = knows ? 520 : -520
            drag = .zero
            index += 1
        }
        if last {
            WordTest.save()
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { next() }
        }
    }
}

/// "Bravo, Max! You already have a good vocabulary": the fifteen words fan
/// out, those known in blue, the others greyed, and the count goes up.
struct WordTestResultPage: View {
    let next: () -> Void

    @State private var count = 0
    @State private var fanned = false
    @State private var verdictShown = false

    private let cards = WordTest.cards
    private let name = UserStore.shared.state.displayName.trimmingCharacters(in: .whitespaces)
    private var score: Int { cards.filter { WordTest.known.contains($0.id) }.count }

    private var headline: String {
        name.isEmpty ? tr("Bravo!") : tr("Bravo, %@!", name)
    }

    private var verdict: String {
        if score >= 10 { return tr("You already have a good vocabulary.") }
        if score >= 5 { return tr("You already have a solid base to build on.") }
        return tr("Everyone starts somewhere. That's exactly why I'm here.")
    }

    var body: some View {
        OnboardingPage(title: headline, spoken: true, cta: "Continue", next: next) {
            VStack(spacing: 16) {
                HStack(spacing: -26) {
                    ForEach(Array(cards.enumerated()), id: \.element.id) { item, card in
                        let known = WordTest.known.contains(card.id)
                        let spread = CGFloat(item) - CGFloat(cards.count - 1) / 2
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .fill(known ? Color.brandBlue : Color.mist)
                            .frame(width: 40, height: 58)
                            .overlay(RoundedRectangle(cornerRadius: 8, style: .continuous).stroke(Color.white, lineWidth: 2))
                            .overlay {
                                Image(systemName: known ? "checkmark" : "questionmark")
                                    .font(.system(size: 13, weight: .bold))
                                    .foregroundStyle(known ? Color.white : Color.muted)
                            }
                            .rotationEffect(.degrees(fanned ? Double(spread) * 4.5 : 0))
                            .offset(y: fanned ? abs(spread) * 3 : 0)
                            .shadow(color: Color.blueDark.opacity(0.14), radius: 4, y: 2)
                    }
                }
                .frame(maxWidth: .infinity)
                .frame(height: 110)
                .accessibilityHidden(true)
                VStack(spacing: 6) {
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text(verbatim: "\(count)")
                            .font(.figtree(72, .bold))
                            .foregroundStyle(Color.brandBlue)
                            .contentTransition(.numericText())
                        Text(tr("of %@", "\(cards.count)"))
                            .font(.figtree(28, .semibold))
                    }
                    Text(tr("words known"))
                        .font(.figtree(15, .semibold))
                        .foregroundStyle(Color.muted)
                    Text(verdict)
                        .font(.figtree(17))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 8)
                        .opacity(verdictShown ? 1 : 0)
                        .offset(y: verdictShown ? 0 : 10)
                }
                .frame(maxWidth: .infinity)
                .accessibilityElement(children: .combine)
            }
        }
        .onAppear(perform: play)
    }

    private func play() {
        withAnimation(.spring(response: 0.6, dampingFraction: 0.8).delay(0.4)) { fanned = true }
        // The count goes up one notch at a time, with a tick.
        for step in 0...score where step > 0 {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.8 + Double(step) * 0.12) {
                withAnimation(.easeOut(duration: 0.15)) { count = step }
                Haptics.select()
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.1 + Double(score) * 0.12) {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.85)) { verdictShown = true }
            Haptics.success()
        }
    }
}

// MARK: - Where the member stands

extension WordTest {
    /// "Top X %" among Bovary's readers, from the test's score. Kept near the
    /// middle on purpose (38 to 62): a believable place, with room to climb.
    /// The same score always gives the same place.
    static var topPercent: Int {
        let total = max(cards.count, 1)
        let score = cards.filter { known.contains($0.id) }.count
        let raw = 62 - Int((Double(score) / Double(total) * 24).rounded())
        // Never 10% or better at the start: the top 10% is the goal to reach.
        return min(max(raw, 38, 11), 62)
    }
}

/// Social proof after the test: "You're in the top 46% of Bovary readers",
/// on a bell curve of readers with the member's place marked on it.
struct WordTestRankingPage: View {
    let next: () -> Void

    @State private var shown = false
    private let top = WordTest.topPercent

    var body: some View {
        OnboardingPage(title: tr("You're in the top %@%% of Bovary readers", "\(top)"), spoken: true,
                       cta: "Continue", next: next) {
            VStack(spacing: 18) {
                ReaderCurve(top: top, shown: shown)
                    .frame(height: 190)
                    .padding(.horizontal, 4)
                Text(tr("Every word you learn moves you further to the right."))
                    .font(.figtree(17))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .opacity(shown ? 1 : 0)
                HStack(spacing: 10) {
                    FitImage(name: "iso_trophy")
                        .frame(width: 40, height: 40)
                        .accessibilityHidden(true)
                    Text(tr("Learn new words every day to join the top 10%!"))
                        .font(.figtree(17, .bold))
                        .foregroundStyle(Color.brandBlue)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                }
                .padding(14)
                .frame(maxWidth: .infinity)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.blueTint))
                .opacity(shown ? 1 : 0)
                .offset(y: shown ? 0 : 12)
            }
            .frame(maxWidth: .infinity)
        }
        .onAppear {
            Analytics.track("onboarding_ranking", ["top": top])
            withAnimation(.spring(response: 0.9, dampingFraction: 0.8).delay(0.3)) { shown = true }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) { Haptics.success() }
        }
    }
}

/// The readers of Bovary as a bell curve: the share ahead of the member in
/// blue, a pin with "You" where they stand. Drawn left to right whatever the
/// language: more words is always to the right.
struct ReaderCurve: View {
    let top: Int
    let shown: Bool

    /// Where the member stands, from 0 (left) to 1 (right).
    private var place: CGFloat { 1 - CGFloat(top) / 100 }

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            let chart = CGSize(width: size.width, height: size.height - 28)
            ZStack(alignment: .topLeading) {
                BellShape(from: 0, to: 1)
                    .fill(Color.mist)
                BellShape(from: place, to: 1)
                    .fill(Color.brandBlue.opacity(0.85))
                    .mask(alignment: .leading) {
                        Rectangle().frame(width: shown ? chart.width : chart.width * place)
                    }
                BellShape(from: 0, to: 1, closed: false)
                    .stroke(Color.brandBlue, lineWidth: 2.5)
                pin(in: chart)
            }
            .frame(width: chart.width, height: chart.height)
            HStack {
                Text(tr("Fewer words"))
                Spacer()
                Text(tr("More words"))
            }
            .font(.figtree(13, .semibold))
            .foregroundStyle(Color.muted)
            .frame(width: size.width)
            .offset(y: chart.height + 8)
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(tr("You're in the top %@%% of Bovary readers", "\(top)")))
    }

    private func pin(in chart: CGSize) -> some View {
        let x = chart.width * place
        let y = chart.height * (1 - BellShape.height(at: place) * 0.92)
        return VStack(spacing: 4) {
            Text(tr("You"))
                .font(.figtree(14, .bold))
                .foregroundStyle(.white)
                .padding(.horizontal, 10)
                .frame(height: 26)
                .background(Capsule().fill(Color.ink))
            Circle()
                .fill(Color.white)
                .frame(width: 16, height: 16)
                .overlay(Circle().strokeBorder(Color.ink, lineWidth: 4))
        }
        .scaleEffect(shown ? 1 : 0.3)
        .opacity(shown ? 1 : 0)
        .position(x: x, y: y - 22)
    }
}

/// A bell curve over the rectangle, filled between two places (0 to 1).
struct BellShape: Shape {
    var from: CGFloat
    var to: CGFloat
    var closed = true

    /// The curve's height at a place, from 0 to 1.
    static func height(at x: CGFloat) -> CGFloat {
        let d = (x - 0.5) / 0.18
        return CGFloat(exp(Double(-d * d / 2)))
    }

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let steps = 80
        let start = Int((from * CGFloat(steps)).rounded(.down))
        let end = Int((to * CGFloat(steps)).rounded(.up))
        func point(_ i: Int) -> CGPoint {
            let x = CGFloat(i) / CGFloat(steps)
            return CGPoint(x: rect.minX + x * rect.width,
                           y: rect.maxY - Self.height(at: x) * rect.height * 0.92)
        }
        if closed {
            path.move(to: CGPoint(x: rect.minX + CGFloat(start) / CGFloat(steps) * rect.width, y: rect.maxY))
            for i in start...end { path.addLine(to: point(i)) }
            path.addLine(to: CGPoint(x: rect.minX + CGFloat(end) / CGFloat(steps) * rect.width, y: rect.maxY))
            path.closeSubpath()
        } else {
            path.move(to: point(start))
            for i in (start + 1)...end { path.addLine(to: point(i)) }
        }
        return path
    }
}

// MARK: - A lesson to try

/// Bovary introduces the lesson to try, on a word the member did not know.
struct LessonIntroPage: View {
    let next: () -> Void

    private var lines: [String] {
        let pick: (word: String, unknown: Bool)?
        if let demo = WordTest.demoWord {
            pick = (demo.card.word, demo.unknown)
        } else if let lesson = WordTest.lessonToTry {
            pick = (lesson.lesson.title, lesson.unknown)
        } else {
            pick = nil
        }
        guard let pick else {
            return [tr("Let's see how one of my lessons works.")]
        }
        return pick.unknown
            ? [tr("Let's see how I can help you with one of my lessons, on « %@ », a word you said you didn't know.",
                  pick.word)]
            : [tr("You knew every word! Let's see how one of my lessons works, on « %@ ».", pick.word)]
    }

    var body: some View {
        TalkPage(lines: lines, cta: "Show me", pose: "explore", next: next)
    }
}

/// A short lesson to try, in four taps: the word and what it means first,
/// then where it comes from, then the story behind it, then a word of praise.
struct LessonDemoPage: View {
    let next: () -> Void

    /// CI screenshots can open a given step: -screenshotStage 2
    @State private var stage = UserDefaults.standard.integer(forKey: "screenshotStage")

    /// The word of the test the demo is told on, with its own definition,
    /// etymology and story, in the member's language.
    private let card: WordTest.Card? = WordTest.demoWord?.card
    /// The catalogue's lesson on that word when there is one (for its picture),
    /// else, without a demo word, a lesson to try.
    private let lesson: Lesson? = WordTest.demoWord != nil ? WordTest.demoWord?.card.lesson : WordTest.lessonToTry?.lesson

    private var picture: LessonStep? { lesson?.steps.first { $0.type == "image" } }
    private var wordStep: LessonStep? { lesson?.steps.first { $0.type == "word" } }
    private var word: String { card?.word ?? wordStep?.word ?? lesson?.title ?? "" }

    /// The passages that come after the word, in the lesson's order.
    private var afterWord: [LessonStep] {
        guard let steps = lesson?.steps, let start = steps.firstIndex(where: { $0.type == "word" }) else { return [] }
        return Array(steps[(start + 1)...])
    }

    /// What the word means: the first passage after it.
    private var definition: String? {
        if let card, !card.definition.isEmpty { return card.definition }
        return afterWord.first { $0.type == "text" }?.text
    }

    /// The short story: the demo word's own, else the lesson's hook.
    private var storyText: String { card?.story ?? lesson?.hook ?? "" }

    /// Where it comes from: the word cut in two when the lesson does it,
    /// else the next passage after the meaning.
    private var etymology: (parts: [String], text: String)? {
        if let text = card?.etymology { return ([], text) }
        if let split = afterWord.first(where: { $0.type == "split" }), let text = split.text {
            return (split.parts ?? [], text)
        }
        let texts = afterWord.filter { $0.type == "text" }.compactMap(\.text)
        return texts.count > 1 ? ([], texts[1]) : nil
    }

    /// The page on how to use the word, when the test word comes with one.
    private var usage: WordTest.Card? { card?.hasUsage == true ? card : nil }

    /// What each step shows, in order.
    private enum Stage { case meaning, origin, story, usage, praise }
    private var order: [Stage] {
        usage == nil ? [.meaning, .origin, .story, .praise] : [.meaning, .origin, .story, .usage, .praise]
    }
    private var stages: Int { order.count }
    private var current: Stage { order[min(stage, order.count - 1)] }

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 6) {
                ForEach(0..<stages, id: \.self) { dot in
                    Capsule()
                        .fill(dot <= stage ? Color.brandBlue : Color.line)
                        .frame(maxWidth: .infinity)
                        .frame(height: 5)
                }
            }
            .padding(.horizontal, OnboardingLayout.side)
            .padding(.top, 6)
            .animation(.easeOut(duration: 0.3), value: stage)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if card != nil || lesson != nil {
                        TagPill(text: tr("Your first lesson"))
                        switch current {
                        case .meaning: definitionView
                        case .origin: etymologyView
                        case .story: story
                        case .usage: usageView
                        case .praise: praise
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, 18)
                .padding(.bottom, OnboardingLayout.gap)
                .id(stage)
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                        removal: .opacity))
            }
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: footer, action: advance)
        }
        .glossaryNotes()
        .task {
            // Nothing to try without a lesson: the page steps aside.
            if card == nil && lesson == nil { next() }
        }
    }

    private var footer: String {
        switch current {
        case .meaning: return "Where does it come from?"
        case .origin: return "And its story?"
        case .story: return usage == nil ? "Got it" : "How do I use it?"
        case .usage: return "Got it"
        case .praise: return "Continue"
        }
    }

    /// The word and what it means. No voice and no pronunciation here: the
    /// demo stays silent and reads at a glance.
    private var definitionView: some View {
        VStack(alignment: .leading, spacing: 16) {
                VStack(spacing: 8) {
                    if let kicker = wordStep?.kicker {
                        Text(kicker.uppercased(with: Translations.locale))
                            .font(.system(size: 12, weight: .bold))
                            .scriptTracking(1.4)
                            .foregroundStyle(Color.brandBlue)
                    }
                    Text(word)
                        .font(.slab(40))
                        .foregroundStyle(Color.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.5)
                }
                .padding(.vertical, 28)
                .padding(.horizontal, 20)
                .frame(maxWidth: .infinity)
                .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(Color.white))
                .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).stroke(Color.line, lineWidth: 2))
                .shadow(color: Color.blueDark.opacity(0.12), radius: 14, y: 8)
                .modifier(Pop(delay: 0.05))
            section(tr("What it means"), icon: "obj_openbook", text: definition ?? storyText, tint: Color.blueTint)
                .rise(0.25)
            if let example = card?.example {
                quote(example)
                    .rise(0.4)
            }
        }
    }

    /// A sentence that uses the word, set like a quotation.
    private func quote(_ text: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(tr("In a sentence").uppercased(with: Translations.locale))
                .font(.system(size: 12, weight: .bold))
                .scriptTracking(1.2)
                .foregroundStyle(Color.brandBlue)
            Text(text)
                .font(.figtree(18).readingItalic())
                .foregroundStyle(Color.ink)
                .lineSpacing(5)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.vertical, 6)
        .padding(.leading, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(alignment: .leading) {
            Capsule().fill(Color.brandBlue).frame(width: 4)
        }
    }

    /// How to use the word: its neighbours, its opposite, and a tip.
    private var usageView: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(tr("How to use it"))
                .font(.slab(26))
                .rise(0.02)
            if let synonyms = usage?.synonyms, !synonyms.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Text(tr("Close in meaning").uppercased(with: Translations.locale))
                        .font(.system(size: 12, weight: .bold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.brandBlue)
                    FlowChips(items: synonyms)
                }
                .rise(0.12)
            }
            if let antonym = usage?.antonym {
                VStack(alignment: .leading, spacing: 8) {
                    Text(tr("The opposite").uppercased(with: Translations.locale))
                        .font(.system(size: 12, weight: .bold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.brandBlue)
                    FlowChips(items: [antonym])
                }
                .rise(0.22)
            }
            if let tip = usage?.tip {
                section(tr("Good to know"), icon: "obj_quill", text: tip, tint: Color.mist)
                    .rise(0.32)
            }
        }
    }

    /// Where the word comes from, its pieces laid side by side when the lesson cuts it.
    private var etymologyView: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(tr("Where it comes from"))
                .font(.slab(26))
                .rise(0.02)
            if let parts = etymology?.parts, !parts.isEmpty {
                HStack(spacing: 8) {
                    ForEach(Array(parts.enumerated()), id: \.offset) { item, part in
                        Text(part)
                            .font(.slab(26))
                            .foregroundStyle(item == 0 ? Color.white : Color.ink)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)
                            .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(item == 0 ? Color.brandBlue : Color.blueTint))
                            .modifier(Pop(delay: 0.1 + Double(item) * 0.18))
                        if item < parts.count - 1 {
                            Image(systemName: "plus")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundStyle(Color.muted)
                        }
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 6)
            }
            if let card, !card.parts.isEmpty {
                WordPieces(pieces: card.parts, join: card.join)
            }
            section(nil, icon: "obj_quill", text: etymology?.text ?? definition ?? "", tint: Color.mist)
                .rise(0.35)
            GlossaryHint(texts: [etymology?.text, card?.parts.map(\.note).joined(separator: " ")])
                .rise(0.45)
        }
    }

    /// The story the word comes from: the picture, then the hook.
    private var story: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(tr("The story behind it"))
                .font(.slab(26))
                .rise(0.02)
            if let name = card?.image, let own = UIImage(named: "note_\(name)") {
                CaptionedPicture(image: own, caption: card?.imageCaption)
                    .rise(0.1)
            } else if let cover = picture?.asset ?? lesson?.cover, !cover.isEmpty {
                Color.mist
                    .overlay(LessonPicture(name: cover, fill: true))
                    .clipped()
                    .frame(maxWidth: .infinity)
                    .frame(height: 250)
                    .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                    .accessibilityLabel(picture?.alt ?? "")
                    .rise(0.1)
            } else {
                Image("obj_book")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 120)
                    .frame(maxWidth: .infinity)
                    .accessibilityHidden(true)
                    .rise(0.1)
            }
            Text(Glossary.link(LessonText.styled(storyText, size: 19)))
                .lineSpacing(6)
                .fixedSize(horizontal: false, vertical: true)
                .rise(0.25)
            GlossaryHint(texts: [storyText])
                .rise(0.35)
        }
    }

    private func section(_ title: String?, icon: String, text: String, tint: Color) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(icon)
                .resizable()
                .scaledToFit()
                .frame(width: 34, height: 34)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 6) {
                if let title {
                    Text(title.uppercased(with: Translations.locale))
                        .font(.system(size: 12, weight: .bold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.brandBlue)
                }
                Text(Glossary.link(LessonText.styled(text, size: 18)))
                    .lineSpacing(5)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(tint))
    }

    private var praise: some View {
        VStack(spacing: 14) {
            Mascot(size: 130, pose: "cheer")
                .frame(maxWidth: .infinity)
            Text(tr("One more word in your pocket!"))
                .font(.slab(28))
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
                .fixedSize(horizontal: false, vertical: true)
                .rise(0.1)
            Text(tr("« %@ » is now yours. Every lesson goes on with its history, examples and a quick game.", word))
                .font(.figtree(17))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .rise(0.2)
        }
        .onAppear { Haptics.success() }
    }

    private func advance() {
        if stage >= stages - 1 {
            Analytics.track("onboarding_lesson_demo_done", ["id": card?.id ?? lesson?.id ?? ""])
            next()
            return
        }
        Haptics.page()
        withAnimation(.spring(response: 0.45, dampingFraction: 0.88)) { stage += 1 }
    }
}

// MARK: - An expression to try

/// The expression the onboarding tells, from "demoexpression_<code>.json":
/// one object, in the member's language, English when there is none.
struct DemoExpression: Decodable {
    let expression: String
    let meaning: String
    let origin: String?
    let story: String?
    let example: String?
    let tip: String?
    /// What makes it click: the first form and what it became, or its words one by one.
    let parts: [WordPiece]?
    let join: String?
    /// A picture of the thing at the heart of it, without its "note_" prefix.
    let image: String?
    let image_caption: String?

    /// The question its story opens with, when the catalogue tells it too.
    var hook: String? {
        ExpressionCatalog.all.first { $0.expression.lowercased() == expression.lowercased() }?.hook
    }

    private static var cache: (language: String, value: DemoExpression?)?

    static var current: DemoExpression? {
        let language = Translations.language.rawValue
        if let cache, cache.language == language { return cache.value }
        let value = load(language) ?? load("en")
        cache = (language, value)
        return value
    }

    private static func load(_ code: String) -> DemoExpression? {
        guard let url = Bundle.main.url(forResource: "demoexpression_\(code)", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let value = try? JSONDecoder().decode(DemoExpression.self, from: data),
              !value.expression.isEmpty, !value.meaning.isEmpty else { return nil }
        return value
    }

    /// The expression between the quotation marks of the member's language.
    var quoted: String {
        let locale = Translations.locale
        let open = locale.quotationBeginDelimiter ?? "\u{201C}"
        let close = locale.quotationEndDelimiter ?? "\u{201D}"
        // French sets its guillemets apart with a no-break space.
        if open == "\u{00AB}" { return "\u{00AB}\u{00A0}\(expression)\u{00A0}\u{00BB}" }
        return open + expression + close
    }
}

/// A quick lesson on an expression, told like the lesson on a word: what it
/// means, where it comes from, its story, how to use it, then a word of praise.
/// Silent: no voice reads it.
struct ExpressionDemoPage: View {
    let next: () -> Void

    /// CI screenshots can open a given step: -screenshotStage 2
    @State private var stage = UserDefaults.standard.integer(forKey: "screenshotStage")

    private let expression = DemoExpression.current

    private enum Stage { case meaning, origin, story, usage, praise }

    private var order: [Stage] {
        guard let expression else { return [] }
        var result: [Stage] = [.meaning]
        if expression.origin != nil { result.append(.origin) }
        if expression.story != nil { result.append(.story) }
        if expression.example != nil || expression.tip != nil { result.append(.usage) }
        result.append(.praise)
        return result
    }

    private var current: Stage { order.isEmpty ? .praise : order[min(stage, order.count - 1)] }

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 6) {
                ForEach(order.indices, id: \.self) { dot in
                    Capsule()
                        .fill(dot <= stage ? Color.brandBlue : Color.line)
                        .frame(maxWidth: .infinity)
                        .frame(height: 5)
                }
            }
            .padding(.horizontal, OnboardingLayout.side)
            .padding(.top, 6)
            .animation(.easeOut(duration: 0.3), value: stage)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if let expression {
                        TagPill(text: tr("Your first expression"))
                        switch current {
                        case .meaning: meaningView(expression)
                        case .origin: originView(expression)
                        case .story: storyView(expression)
                        case .usage: usageView(expression)
                        case .praise: praise(expression)
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, 18)
                .padding(.bottom, OnboardingLayout.gap)
                .id(stage)
                .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                        removal: .opacity))
            }
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: footer, action: advance)
        }
        .glossaryNotes()
        .task {
            // Nothing to tell in this language: the page steps aside.
            if expression == nil { next() }
        }
    }

    private var footer: String {
        guard stage < order.count - 1 else { return "Continue" }
        switch order[stage + 1] {
        case .origin: return "Where does this expression come from?"
        case .story: return "And its story?"
        case .usage: return "How do I use it?"
        default: return "Got it"
        }
    }

    /// The expression on its card, between quotation marks, then what it means.
    private func meaningView(_ expression: DemoExpression) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            VStack(spacing: 10) {
                Image("obj_bubble")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 46, height: 46)
                    .accessibilityHidden(true)
                Text(expression.quoted)
                    .font(.slab(30))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .minimumScaleFactor(0.6)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.vertical, 26)
            .padding(.horizontal, 20)
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(Color.white))
            .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).stroke(Color.line, lineWidth: 2))
            .shadow(color: Color.blueDark.opacity(0.12), radius: 14, y: 8)
            .modifier(Pop(delay: 0.05))
            card(tr("What it means"), icon: "obj_openbook", text: expression.meaning, tint: Color.blueTint)
                .rise(0.25)
            if let hook = expression.hook {
                EmmaSays(pose: .think, text: hook, height: 120)
                    .rise(0.45)
            }
        }
    }

    private func originView(_ expression: DemoExpression) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(tr("Where it comes from"))
                .font(.slab(26))
                .rise(0.02)
            if let parts = expression.parts, !parts.isEmpty {
                WordPieces(pieces: parts, join: expression.join)
            }
            card(nil, icon: "obj_quill", text: expression.origin ?? "", tint: Color.mist)
                .rise(0.4)
            GlossaryHint(texts: [expression.origin, expression.parts?.map(\.note).joined(separator: " ")])
                .rise(0.5)
        }
    }

    private func storyView(_ expression: DemoExpression) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(tr("The story behind it"))
                .font(.slab(26))
                .rise(0.02)
            if let name = expression.image, let picture = UIImage(named: "note_\(name)") {
                CaptionedPicture(image: picture, caption: expression.image_caption)
                    .rise(0.1)
            } else {
                Image("obj_lorgnette")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 110)
                    .frame(maxWidth: .infinity)
                    .accessibilityHidden(true)
                    .rise(0.1)
            }
            Text(Glossary.link(LessonText.styled(expression.story ?? "", size: 19)))
                .lineSpacing(6)
                .fixedSize(horizontal: false, vertical: true)
                .rise(0.25)
            GlossaryHint(texts: [expression.story])
                .rise(0.35)
        }
    }

    /// The expression in a sentence, then a tip on how to use it.
    private func usageView(_ expression: DemoExpression) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(tr("How to use it"))
                .font(.slab(26))
                .rise(0.02)
            if let example = expression.example {
                VStack(alignment: .leading, spacing: 6) {
                    Text(tr("In a sentence").uppercased(with: Translations.locale))
                        .font(.system(size: 12, weight: .bold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.brandBlue)
                    Text(example)
                        .font(.figtree(18).readingItalic())
                        .foregroundStyle(Color.ink)
                        .lineSpacing(5)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(.vertical, 6)
                .padding(.leading, 14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .overlay(alignment: .leading) {
                    Capsule().fill(Color.brandBlue).frame(width: 4)
                }
                .rise(0.12)
            }
            if let tip = expression.tip {
                card(tr("Good to know"), icon: "obj_idea", text: tip, tint: Color.mist)
                    .rise(0.25)
            }
        }
    }

    private func praise(_ expression: DemoExpression) -> some View {
        VStack(spacing: 14) {
            Mascot(size: 130, pose: "cheer")
                .frame(maxWidth: .infinity)
            Text(tr("One more expression in your pocket!"))
                .font(.slab(28))
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
                .fixedSize(horizontal: false, vertical: true)
                .rise(0.1)
            Text(tr("%@ is now yours. Every day, Bovary tells you where the expressions you use come from.",
                    expression.quoted))
                .font(.figtree(17))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .rise(0.2)
        }
        .onAppear { Haptics.success() }
    }

    private func card(_ title: String?, icon: String, text: String, tint: Color) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(icon)
                .resizable()
                .scaledToFit()
                .frame(width: 34, height: 34)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 6) {
                if let title {
                    Text(title.uppercased(with: Translations.locale))
                        .font(.system(size: 12, weight: .bold))
                        .scriptTracking(1.2)
                        .foregroundStyle(Color.brandBlue)
                }
                Text(Glossary.link(LessonText.styled(text, size: 18)))
                    .lineSpacing(5)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(tint))
    }

    private func advance() {
        if stage >= order.count - 1 {
            Analytics.track("onboarding_expression_demo_done", ["expression": expression?.expression ?? ""])
            next()
            return
        }
        Haptics.page()
        withAnimation(.spring(response: 0.45, dampingFraction: 0.88)) { stage += 1 }
    }
}

// MARK: - Made by language lovers

/// "Bovary was made by language lovers, for language lovers": two rows of
/// portraits drift by, the great writers who loved their language, and the
/// App Store asks for a rating once.
struct MadeByPage: View {
    let next: () -> Void
    @Environment(\.requestReview) private var requestReview
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// Asked once per launch, even if the member comes back to this page.
    private static var asked = false

    private static let rows: [[String]] = [
        ["char_flaubert", "portrait_twain", "char_sand", "portrait_camus", "char_austen", "portrait_kipling"],
        ["char_woolf", "portrait_wittgenstein", "char_dickinson", "portrait_flaubert", "char_shelley", "char_emma"]
    ]

    var body: some View {
        OnboardingPage(cta: "Continue", next: next) {
            VStack(spacing: 14) {
                TimelineView(.animation(paused: reduceMotion)) { timeline in
                    let time = timeline.date.timeIntervalSinceReferenceDate
                    VStack(spacing: 14) {
                        ForEach(Self.rows.indices, id: \.self) { row in
                            marquee(Self.rows[row], speed: row == 0 ? 18 : -14, time: time)
                        }
                    }
                }
                .mask(
                    LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.12),
                                           .init(color: .black, location: 0.88), .init(color: .clear, location: 1)],
                                   startPoint: .leading, endPoint: .trailing)
                )
                .padding(.horizontal, -OnboardingLayout.side)
                .accessibilityHidden(true)
                .rise(0.05)
                Text(tr("Bovary was made by language lovers, for language lovers."))
                    .font(.slab(29))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 14)
                    .rise(0.2)
                Text(tr("If you like it too, a few stars help other curious minds find us."))
                    .font(.figtree(17))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.3)
                HStack(spacing: 4) {
                    ForEach(0..<5, id: \.self) { star in
                        Image(systemName: "star.fill")
                            .font(.system(size: 22))
                            .foregroundStyle(Color.sunYellow)
                            .modifier(Pop(delay: 0.5 + Double(star) * 0.1))
                    }
                }
                .accessibilityHidden(true)
            }
            .frame(maxWidth: .infinity)
        }
        .task {
            guard !Self.asked else { return }
            try? await Task.sleep(nanoseconds: 1_400_000_000)
            guard !Task.isCancelled, !Self.asked else { return }
            Self.asked = true
            Analytics.track("rating_prompt", ["from": "onboarding"])
            requestReview()
        }
    }

    private func marquee(_ images: [String], speed: Double, time: Double) -> some View {
        let size: CGFloat = 76
        let spacing: CGFloat = 14
        let period = Double(size + spacing) * Double(images.count)
        var shift = (time * speed).truncatingRemainder(dividingBy: period)
        if shift < 0 { shift += period }
        return Color.clear
            .frame(height: size + 6)
            .overlay(alignment: .leading) {
                HStack(spacing: spacing) {
                    ForEach(0..<(images.count * 2), id: \.self) { item in
                        Image(images[item % images.count])
                            .resizable()
                            .scaledToFill()
                            .frame(width: size, height: size)
                            .background(Color.blueTint)
                            .clipShape(Circle())
                            .overlay(Circle().stroke(Color.white, lineWidth: 3))
                            .shadow(color: Color.blueDark.opacity(0.12), radius: 5, y: 3)
                    }
                }
                .offset(x: -CGFloat(shift))
            }
            .clipped()
    }
}
