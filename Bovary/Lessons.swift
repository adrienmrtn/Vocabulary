import SwiftUI

// The lessons, new in 1.0.4: a word, a great speech or a famous quotation
// told with pictures.
// In the feed a lesson is a picture from edge to edge, its title written on
// it. Opened, it is read from top to bottom, one passage per tap on the
// button at the bottom.

/// A word, a great speech or a famous quotation, and the passages that tell it.
struct Lesson: Identifiable, Decodable, Hashable {
    enum Kind: String, Decodable, CaseIterable {
        case word, speech, quote

        /// The label of the kind, a key of the strings files.
        var label: String {
            switch self {
            case .word: return "Word"
            case .speech: return "Great speech"
            case .quote: return "Quote"
            }
        }

        /// The kit drawing that stands for the kind on a badge.
        var art: String {
            switch self {
            case .word: return "obj_book"
            case .speech: return "obj_bubble"
            case .quote: return "obj_quill"
            }
        }
    }

    let id: String
    let kind: Kind
    let title: String
    let pronunciation: String?
    /// The handwritten line above the title: "le mot du jour", "Victor Hugo, 1849".
    let hand: String
    /// Two or three sentences that make one want to open it. Markdown.
    let hook: String
    /// The picture of the page in the feed, a name in the asset catalogue.
    let cover: String
    let steps: [LessonStep]
    /// When, where, in what work and before whom: speeches and quotations.
    let context: LessonContext?

    static func == (a: Lesson, b: Lesson) -> Bool { a.id == b.id }
    func hash(into hasher: inout Hasher) { hasher.combine(id) }

    private enum CodingKeys: String, CodingKey {
        case id, kind, title, pronunciation, hand, hook, cover, steps, context
    }

    /// Tolerant: a lesson with no picture (a quotation by a writer of whom we
    /// have none) gets a typographic cover; a missing line is left empty.
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(String.self, forKey: .id)
        kind = (try? container.decodeIfPresent(Kind.self, forKey: .kind)) ?? .word
        title = try container.decode(String.self, forKey: .title)
        pronunciation = try container.decodeIfPresent(String.self, forKey: .pronunciation)
        hand = (try container.decodeIfPresent(String.self, forKey: .hand)) ?? ""
        hook = (try container.decodeIfPresent(String.self, forKey: .hook)) ?? ""
        cover = (try container.decodeIfPresent(String.self, forKey: .cover)) ?? ""
        steps = (try container.decodeIfPresent([LessonStep].self, forKey: .steps)) ?? []
        context = try? container.decodeIfPresent(LessonContext.self, forKey: .context)
    }

    /// No picture to show: the cover is set in type instead.
    var hasPicture: Bool { !cover.isEmpty }

    /// For a quotation: the words themselves, without their marks, for its cover.
    var quotation: String {
        let raw = steps.first(where: { $0.type == "quote" })?.quote ?? title
        return String(LessonText.styled(raw, size: 16).characters)
            .trimmingCharacters(in: CharacterSet(charactersIn: "«»“”\" \u{00A0}"))
    }

    /// For a word: its short meaning, as the catalogue gives it.
    var definition: String? {
        guard kind == .word, let word = Catalog.word(for: id) else { return nil }
        return word.definition
    }

    /// The hook without its marks, for a plain text.
    var plainHook: String {
        String(LessonText.styled(hook, size: 16).characters)
    }

    /// What is shared from a lesson: the word and its meaning, or the
    /// speech or quotation and who said it, then the way to the app.
    var shareText: String {
        let lead: String
        if let definition {
            lead = "\(title): \(definition)"
        } else {
            lead = "\(title) (\(hand))\n\(plainHook)"
        }
        return "\(lead)\n\n\(tr("Learn a new word every day with Bovary")) \(Links.share.absoluteString)"
    }
}

/// The setting of a speech or a quotation. A fact nobody is sure of is left out.
struct LessonContext: Decodable, Hashable {
    /// "9 juillet 1849", or the year a book came out.
    var date: String?
    /// "Assemblée législative, Paris".
    var place: String?
    /// The work a quotation comes from, or the occasion of a speech.
    var work: String?
    /// Who was listening, or who it was written to.
    var audience: String?
    /// Two sentences: who speaks, what is happening, what is at stake.
    var scene: String?

    /// "9 juillet 1849 · Assemblée législative, Paris", for a single line.
    var line: String {
        [date, place].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · ")
    }
}

/// One passage of a lesson: what one tap on the button brings.
/// `type` says which fields are read: image, question, text, title, word,
/// split, quote, quiz or mould.
struct LessonStep: Decodable {
    let type: String
    var text: String?
    var note: String?
    var kicker: String?
    var title: String?
    var asset: String?
    var caption: String?
    var alt: String?
    var word: String?
    var meta: String?
    var quote: String?
    var parts: [String]?
    var heading: String?
    var options: [String]?
    var answer: Int?
    var right: String?
    var wrong: String?
    var topics: [LessonTopic]?
}

/// A subject to try a figure of speech on, and the sentences it gives.
struct LessonTopic: Decodable {
    let name: String
    let lines: [String]
}

/// The lessons of the language the app teaches: "lessons_<code>.json". A
/// language with no such file has no lesson, and its feed stays as it was.
enum LessonCatalog {
    private static var cache: (language: String, lessons: [Lesson])?

    static var all: [Lesson] {
        let language = Translations.language.rawValue
        if let cache, cache.language == language { return cache.lessons }
        var lessons: [Lesson] = []
        if let url = Bundle.main.url(forResource: "lessons_\(language)", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let decoded = try? JSONDecoder().decode([Lesson].self, from: data) {
            lessons = decoded.filter { !$0.steps.isEmpty }
        }
        cache = (language, lessons)
        return lessons
    }

    /// The lesson that tells this word of the dictionary, if it has one.
    static func word(_ lemma: String) -> Lesson? {
        if index?.language != Translations.language.rawValue {
            var byWord: [String: Lesson] = [:]
            for lesson in all where lesson.kind == .word { byWord[lesson.id] = lesson }
            index = (Translations.language.rawValue, byWord)
        }
        return index?.lessons[lemma]
    }

    private static var index: (language: String, lessons: [String: Lesson])?

    /// The lessons of one kind, in the order of the file.
    static func of(_ kind: Lesson.Kind) -> [Lesson] {
        all.filter { $0.kind == kind }
    }

    /// Today's order: the lessons that are not a word of the dictionary (the
    /// great speeches and the quotations) turn by one each day, those not read
    /// yet first.
    static func today() -> [Lesson] {
        let known = Set(Catalog.all.map(\.text))
        let stories = all.filter { $0.kind != .word || !known.contains($0.id) }
        // A quotation after every second speech, so a day brings both.
        var quotes = ArraySlice(stories.filter { $0.kind == .quote })
        var lessons: [Lesson] = []
        for (index, story) in stories.filter({ $0.kind != .quote }).enumerated() {
            lessons.append(story)
            if index % 2 == 1, let quote = quotes.popFirst() { lessons.append(quote) }
        }
        lessons.append(contentsOf: quotes)
        guard lessons.count > 1 else { return lessons }
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        let shift = day % lessons.count
        let turned = Array(lessons[shift...] + lessons[..<shift])
        let read = LessonProgress.read
        return turned.filter { !read.contains($0.id) } + turned.filter { read.contains($0.id) }
    }
}

/// What the member has read and liked among the lessons, kept on the device.
enum LessonProgress {
    private static let readKey = "lessonsRead"
    private static let likedKey = "lessonsLiked"

    static var read: Set<String> {
        Set(UserDefaults.standard.stringArray(forKey: readKey) ?? [])
    }

    static func markRead(_ id: String) {
        var ids = read
        guard !ids.contains(id) else { return }
        ids.insert(id)
        UserDefaults.standard.set(Array(ids), forKey: readKey)
        League.shared.add(40)
        Rewards.shared.check()
    }

    static func isLiked(_ id: String) -> Bool {
        (UserDefaults.standard.stringArray(forKey: likedKey) ?? []).contains(id)
    }

    static func setLiked(_ id: String, _ liked: Bool) {
        var ids = Set(UserDefaults.standard.stringArray(forKey: likedKey) ?? [])
        if liked { ids.insert(id) } else { ids.remove(id) }
        UserDefaults.standard.set(Array(ids), forKey: likedKey)
    }

    /// The lessons the member gave a thumbs up to at their end: what they enjoyed,
    /// apart from what they keep in their favorites.
    private static let thumbsKey = "lessonThumbsUp"

    static func isThumbsUp(_ id: String) -> Bool {
        (UserDefaults.standard.stringArray(forKey: thumbsKey) ?? []).contains(id)
    }

    static func setThumbsUp(_ id: String, _ on: Bool) {
        var ids = Set(UserDefaults.standard.stringArray(forKey: thumbsKey) ?? [])
        if on { ids.insert(id) } else { ids.remove(id) }
        UserDefaults.standard.set(Array(ids), forKey: thumbsKey)
    }
}

/// The lessons' texts carry **bold**, *italics* and ==highlighted== words: set
/// here in the app's fonts, the highlight as a stroke of yellow marker.
enum LessonText {
    static func styled(_ source: String, size: CGFloat, strong: Color? = nil) -> AttributedString {
        let options = AttributedString.MarkdownParsingOptions(interpretedSyntax: .inlineOnlyPreservingWhitespace)
        // The parser knows no highlight: it travels through it as a link of our own.
        let marked = source.replacingOccurrences(of: "==(.+?)==", with: "[$1](hl://mark)", options: .regularExpression)
        var text = (try? AttributedString(markdown: marked, options: options)) ?? AttributedString(source)
        var highlighted: [Range<AttributedString.Index>] = []
        for run in text.runs where run.link?.scheme == "hl" {
            highlighted.append(run.range)
        }
        var bold: [Range<AttributedString.Index>] = []
        var italic: [Range<AttributedString.Index>] = []
        for run in text.runs {
            guard let intent = run.inlinePresentationIntent else { continue }
            if intent.contains(.stronglyEmphasized) {
                bold.append(run.range)
            } else if intent.contains(.emphasized) {
                italic.append(run.range)
            }
        }
        text.font = Font.figtree(size)
        for range in bold {
            text[range].font = Font.figtree(size, .bold)
            if let strong { text[range].foregroundColor = strong }
        }
        for range in italic {
            text[range].font = Font.figtree(size).readingItalic()
        }
        for range in highlighted {
            text[range].link = nil
            text[range].backgroundColor = Color(hex: 0xFFE08A)
        }
        return text
    }
}

// MARK: The page in the feed

/// A lesson in the feed: its picture from edge to edge, the word or the
/// speech's title under it, and a button to begin. A word shows its short
/// meaning at once; the story is kept for the lesson itself.
struct LessonPage: View {
    let lesson: Lesson
    /// The word of the dictionary this lesson tells: its heart is then the
    /// word's own favorite.
    var lemma: String? = nil
    /// Says that more pages wait below: on the first pages of the feed, until
    /// the member has scrolled a few times.
    var hint: Bool = false
    /// The room kept free at the bottom for the floating tab bar.
    var bottomRoom: CGFloat = 110
    let open: () -> Void
    @State private var liked = false

    private var isWord: Bool { lesson.kind == .word }

    /// Only one word a day is the word of the day: the one the widget shows.
    private var isWordOfTheDay: Bool { isWord && Catalog.isWordOfTheDay(lesson.id) }

    var body: some View {
        GeometryReader { proxy in
            VStack(alignment: .leading, spacing: 0) {
                // The picture runs edge to edge under the status bar and ends
                // on a curve; like and share sit on its lower corner.
                LessonCover(name: lesson.cover, lesson: lesson)
                    .frame(width: proxy.size.width, height: proxy.size.height * 0.5)
                    .clipped()
                    .clipShape(ArcBottom())
                    .accessibilityHidden(true)
                    .overlay(alignment: .bottomTrailing) {
                        rail
                            .padding(.trailing, 16)
                            .padding(.bottom, 26)
                    }
                texts
                    .contentShape(Rectangle())
                    .onTapGesture {
                        Haptics.tap()
                        begin("card")
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 2)
                Spacer(minLength: 8)
                Button {
                    Haptics.tap()
                    begin("button")
                } label: {
                    HStack(spacing: 8) {
                        Text(tr("Start"))
                            .font(.figtree(17, .semibold))
                        Image(systemName: "play.fill")
                            .font(.system(size: 11, weight: .bold))
                    }
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 56)
                    .background(PillGround())
                    .padding(.bottom, 3)
                    .contentShape(Capsule())
                }
                .buttonStyle(PressStyle())
                .padding(.horizontal, 24)
                ScrollHint(text: hint ? tr("Swipe up for more words") : nil)
                    .padding(.top, 10)
                    // The tab bar sits below.
                    .padding(.bottom, bottomRoom)
            }
            .frame(width: proxy.size.width, height: proxy.size.height, alignment: .top)
        }
        .background(Color.white)
        .onAppear {
            LessonPictures.prepare(lesson)
            if let lemma {
                liked = UserStore.shared.isFavorite(lemma)
            } else {
                liked = LessonProgress.isLiked(lesson.id)
            }
        }
        .environment(\.layoutDirection, Translations.language.isRightToLeft ? .rightToLeft : .leftToRight)
    }

    private func begin(_ source: String) {
        Analytics.track("lesson_opened", ["id": lesson.id, "kind": lesson.kind.rawValue, "source": source])
        open()
    }

    /// The badge over the title: the kind of lesson, with its kit drawing.
    private var badge: some View {
        let label = isWordOfTheDay ? "Word of the day" : lesson.kind.label
        let ground: Color
        switch lesson.kind {
        case .word: ground = isWordOfTheDay ? Color.sunYellow : Color.blueTint
        case .speech: ground = Color.cloud
        case .quote: ground = Color.bMint
        }
        return HStack(spacing: 6) {
            Image(isWordOfTheDay ? "obj_idea" : lesson.kind.art)
                .resizable()
                .scaledToFit()
                .frame(width: 20, height: 20)
                .accessibilityHidden(true)
            Text(tr(label).uppercased(with: Translations.locale))
                .font(.figtree(12, .bold))
                .scriptTracking(0.8)
                .foregroundStyle(Color.ink)
                .lineLimit(1)
        }
        .padding(.leading, 8)
        .padding(.trailing, 12)
        .frame(height: 28)
        .background(Capsule().fill(ground))
    }

    private var texts: some View {
        VStack(alignment: .leading, spacing: 10) {
            badge
            VStack(alignment: .leading, spacing: 0) {
                // A word needs no line above it: the badge says what it is.
                if !isWord {
                    Text(lesson.hand)
                        .font(.figtree(15))
                        .foregroundStyle(Color.muted)
                }
                // A quotation stands between the language's quotation marks.
                Text(verbatim: lesson.kind == .quote ? Quotes.ensure(lesson.title) : lesson.title)
                    .font(.slab(isWord ? 38 : 30))
                    .foregroundStyle(Color.ink)
                    .lineLimit(isWord ? 1 : 2)
                    .minimumScaleFactor(0.5)
                    .accessibilityAddTraits(.isHeader)
                if let pronunciation = lesson.pronunciation, !pronunciation.isEmpty {
                    Text(pronunciation)
                        .font(.figtree(16, .medium))
                        .foregroundStyle(Color.muted)
                        .padding(.top, 2)
                }
            }
            if let definition = lesson.definition {
                // The meaning first, in a word or two: the story waits in the lesson.
                Text(definition)
                    .font(.figtree(19, .medium))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(3)
                    .lineLimit(4)
                    .minimumScaleFactor(0.8)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.blueTint))
                    .overlay(alignment: .leading) {
                        Capsule().fill(Color.brandBlue).frame(width: 4).padding(.vertical, 10)
                    }
                Text(tr("Tap Start to discover its story"))
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
            } else {
                Text(LessonText.styled(lesson.hook, size: 16, strong: .ink))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(4)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// Like and share, on the trailing side as on a video feed.
    private var rail: some View {
        VStack(spacing: 14) {
            Button {
                liked.toggle()
                if liked { Haptics.success() } else { Haptics.tap() }
                if let lemma {
                    if UserStore.shared.isFavorite(lemma) != liked { UserStore.shared.toggleFavorite(lemma) }
                } else {
                    LessonProgress.setLiked(lesson.id, liked)
                }
                Analytics.track("lesson_liked", ["id": lesson.id, "liked": liked])
            } label: {
                Image(systemName: liked ? "heart.fill" : "heart")
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundStyle(liked ? Color.accentPink : Color.ink)
                    .frame(width: 46, height: 46)
                    .background(Circle().fill(Color.white).shadow(color: .black.opacity(0.2), radius: 7, y: 4))
                    .contentShape(Circle())
                    .scaleEffect(liked ? 1.08 : 1)
                    .animation(.spring(response: 0.3, dampingFraction: 0.55), value: liked)
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Like"))
            .accessibilityAddTraits(liked ? [.isSelected, .isButton] : .isButton)
            ShareLink(item: lesson.shareText) {
                Image(systemName: "square.and.arrow.up")
                    .font(.system(size: 19, weight: .semibold))
                    .foregroundStyle(Color.ink)
                    .frame(width: 46, height: 46)
                    .background(Circle().fill(Color.white).shadow(color: .black.opacity(0.2), radius: 7, y: 4))
                    .contentShape(Circle())
            }
            .accessibilityLabel(tr("Share"))
        }
    }
}

/// The sign that more waits below: a chevron that bobs, and while the
/// member is new to the feed, a line that says so. Always the same height,
/// so the page does not move when the line goes.
struct ScrollHint: View {
    /// Already translated; nil shows the chevron alone.
    let text: String?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var bob = false

    var body: some View {
        HStack(spacing: 6) {
            if let text {
                Text(text)
                    .font(.figtree(13, .semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            Image(systemName: "chevron.down")
                .font(.system(size: 15, weight: .heavy))
                .offset(y: bob ? 3 : -3)
                // Scoped to the chevron, so the endless bob never moves the feed.
                .animation(reduceMotion ? nil : Animation.easeInOut(duration: 0.9).repeatForever(autoreverses: true), value: bob)
        }
        .foregroundStyle(Color.brandBlue)
        .padding(.horizontal, text == nil ? 12 : 14)
        .frame(height: 30)
        .background(Capsule().fill(Color.blueTint))
        .overlay(Capsule().strokeBorder(Color.brandBlue.opacity(0.18), lineWidth: 1))
        .frame(maxWidth: .infinity)
        .accessibilityLabel(text ?? tr("Swipe up for more words"))
        .onAppear {
            guard !reduceMotion else { return }
            bob = true
        }
    }
}

/// The picture of a lesson in the feed and in the lists. A photograph or a
/// painting covers the frame; a drawing of Bovary's kit (a scene, an object,
/// Emma) is shown whole on the mist of the blue.
struct LessonCover: View {
    let name: String
    /// A thumbnail in a list: the drawing gets a thinner margin.
    var compact = false
    /// The lesson itself, for a cover set in type when it has no picture.
    var lesson: Lesson? = nil

    static func isKitArt(_ name: String) -> Bool {
        name.hasPrefix("scene_") || name.hasPrefix("obj_") || name.hasPrefix("mascot_")
    }

    var body: some View {
        if name.isEmpty, let lesson {
            TypeCover(lesson: lesson, compact: compact)
        } else if Self.isKitArt(name) {
            ZStack {
                LinearGradient(colors: [Color.blueTint, Color.bMint], startPoint: .top, endPoint: .bottom)
                Image(name)
                    .resizable()
                    .scaledToFit()
                    .padding(.horizontal, compact ? 8 : 36)
                    .padding(.top, compact ? 8 : 54)
                    .padding(.bottom, compact ? 8 : 30)
            }
        } else {
            LessonPicture(name: name, fill: true)
        }
    }
}

/// The cover of a lesson that has no picture, a quotation most often: the
/// words set large in white on the brand's blue, under a great quotation
/// mark, and who said them.
struct TypeCover: View {
    let lesson: Lesson
    var compact = false

    var body: some View {
        ZStack(alignment: .topLeading) {
            LinearGradient(colors: [Color.brandBlue, Color.blueDark], startPoint: .topLeading, endPoint: .bottomTrailing)
            Text(verbatim: "\u{201C}")
                .font(.system(size: compact ? 70 : 220, weight: .bold, design: .serif))
                .foregroundStyle(Color.white.opacity(0.16))
                .offset(x: compact ? 4 : 14, y: compact ? -14 : -40)
                .accessibilityHidden(true)
            if compact {
                Image(lesson.kind.art)
                    .resizable()
                    .scaledToFit()
                    .padding(14)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                VStack(alignment: .leading, spacing: 12) {
                    Spacer(minLength: 0)
                    Text(lesson.kind == .quote ? lesson.quotation : lesson.title)
                        .font(.system(size: 30, weight: .semibold, design: .serif).readingItalic())
                        .foregroundStyle(.white)
                        .lineSpacing(3)
                        .lineLimit(5)
                        .minimumScaleFactor(0.6)
                        .fixedSize(horizontal: false, vertical: true)
                    if !lesson.hand.isEmpty {
                        Text(verbatim: "— \(lesson.hand)")
                            .font(.figtree(15, .semibold))
                            .foregroundStyle(Color.white.opacity(0.75))
                    }
                }
                .padding(.horizontal, 28)
                .padding(.top, 70)
                .padding(.bottom, 44)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading)
            }
        }
    }
}

// MARK: The lesson, read

/// A lesson read from top to bottom. Each tap on the button brings the next
/// passage under the ones already read and brings it up to the upper third
/// of the screen; nothing is ever replaced.
struct LessonView: View {
    let lesson: Lesson
    /// Every passage at once: for the screenshots taken by CI.
    var openAll = false
    /// Called once the lesson is read to its end, just before it closes: the
    /// feed then moves on to the next page by itself.
    var onComplete: () -> Void = {}
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var revealed = 1
    /// The answer picked in each quiz, and the subject picked in each mould, by passage.
    @State private var picked: [Int: Int] = [:]
    @State private var topic: [Int: Int] = [:]
    @State private var opened = Date()
    @State private var cheering = false

    /// The passages: for a word, its meaning and the word at work first, then
    /// the story the lesson tells.
    private var steps: [LessonStep] { LessonIntro.steps(of: lesson) }

    private var count: Int { steps.count }
    private var finished: Bool { revealed >= count }

    /// The passage just shown is a question with no right answer yet.
    private var locked: Bool {
        let index = revealed - 1
        guard steps.indices.contains(index) else { return false }
        let step = steps[index]
        return step.type == "quiz" && picked[index] != step.answer
    }

    private var reveal: Animation {
        reduceMotion ? .easeInOut(duration: 0.2) : .spring(response: 0.55, dampingFraction: 0.84)
    }

    var body: some View {
        GeometryReader { geo in
            VStack(spacing: 0) {
                header
                ScrollViewReader { reader in
                    ScrollView {
                        VStack(alignment: .leading, spacing: 20) {
                            ForEach(0..<min(revealed, count), id: \.self) { index in
                                VStack(alignment: .leading, spacing: 0) {
                                    // What the scroll aims at: the top of the passage.
                                    Color.clear.frame(height: 0).id("step\(index)")
                                    passage(index)
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .transition(entrance(steps[index]))
                            }
                        }
                        .padding(.horizontal, 24)
                        .padding(.top, 12)
                        // Room under the last passage, so it can rise to the upper third.
                        .padding(.bottom, max(160, geo.size.height * 0.85))
                    }
                    .scrollIndicators(.hidden)
                    .overlay(alignment: .bottom) { footer(reader) }
                    .onAppear {
                        // CI screenshots can open the lesson further down: -screenshotLessonStep 9
                        guard openAll, let step = UserDefaults.standard.string(forKey: "screenshotLessonStep") else { return }
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
                            reader.scrollTo("step\(step)", anchor: .top)
                        }
                    }
                }
            }
        }
        .background(Color.white.ignoresSafeArea())
        .foregroundStyle(Color.ink)
        .overlay {
            if cheering {
                LessonBravo(lesson: lesson, still: reduceMotion) {
                    onComplete()
                    dismiss()
                }
                    .transition(.opacity)
            }
        }
        .onAppear {
            opened = Date()
            if openAll { revealed = count }
            // CI screenshots can show the end of a lesson: -screenshotLessonBravo 1
            if openAll, UserDefaults.standard.string(forKey: "screenshotLessonBravo") != nil { cheering = true }
        }
        .onDisappear {
            Analytics.track("lesson_closed", [
                "id": lesson.id,
                "passages": revealed,
                "of": count,
                "seconds": Int(Date().timeIntervalSince(opened))
            ])
        }
        .glossaryNotes()
        .environment(\.layoutDirection, Translations.language.isRightToLeft ? .rightToLeft : .leftToRight)
    }

    private func entrance(_ step: LessonStep) -> AnyTransition {
        if reduceMotion { return .opacity }
        if step.type == "image" {
            return .opacity.combined(with: .offset(y: 18)).combined(with: .scale(scale: 0.97))
        }
        return .opacity.combined(with: .offset(y: 18))
    }

    private func advance(_ reader: ScrollViewProxy) {
        guard !locked else { return }
        Haptics.page()
        if finished {
            Haptics.success()
            withAnimation(.easeOut(duration: 0.25)) { cheering = true }
            return
        }
        let target = revealed
        withAnimation(reveal) { revealed += 1 }
        if revealed >= count {
            LessonProgress.markRead(lesson.id)
            Analytics.track("lesson_finished", ["id": lesson.id, "kind": lesson.kind.rawValue])
        }
        // Once the passage is in the page, bring it up to 38 % of the height.
        DispatchQueue.main.async {
            withAnimation(reveal) {
                reader.scrollTo("step\(target)", anchor: UnitPoint(x: 0.5, y: 0.38))
            }
        }
    }

    /// The way out, and how far into the lesson the member is.
    private var header: some View {
        HStack(spacing: 14) {
            Button {
                Haptics.tap()
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Color.ink)
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.mist))
                    .contentShape(Circle())
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Close"))
            GeometryReader { proxy in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.line)
                    Capsule()
                        .fill(Color.bTeal)
                        .frame(width: proxy.size.width * CGFloat(min(revealed, count)) / CGFloat(max(count, 1)))
                }
            }
            .frame(height: 6)
            .animation(.spring(response: 0.4, dampingFraction: 0.8), value: revealed)
            .accessibilityHidden(true)
        }
        .padding(.horizontal, 20)
        .padding(.top, 8)
        .padding(.bottom, 10)
    }

    /// The button that brings the next passage, on a white fade over the text.
    private func footer(_ reader: ScrollViewProxy) -> some View {
        PrimaryButton(title: locked ? "Pick the right sentence" : (finished ? "Finish" : "Continue"),
                      enabled: !locked, haptic: false) {
            advance(reader)
        }
        .padding(.horizontal, 24)
        .padding(.top, 28)
        .padding(.bottom, 10)
        .background(
            LinearGradient(stops: [
                .init(color: .white.opacity(0), location: 0),
                .init(color: .white, location: 0.38)
            ], startPoint: .top, endPoint: .bottom)
            .ignoresSafeArea(edges: .bottom)
        )
    }

    // MARK: Passages

    @ViewBuilder
    private func passage(_ index: Int) -> some View {
        let step = steps[index]
        switch step.type {
        case "intro": introBlock(step)
        case "image": picture(step)
        case "question": headline(step.text ?? "", size: 24)
        case "title": titleBlock(step)
        case "word": wordBlock(step)
        case "split": splitBlock(step)
        case "quote": quoteBlock(step)
        case "speech": SpeechReading(lesson: lesson)
        case "context":
            if let context = lesson.context { LessonContextCard(context: context, kind: lesson.kind) }
        case "before": SpeechHistory(title: "How it came to this", symbol: "clock.arrow.circlepath", text: step.text ?? "")
        case "after": SpeechHistory(title: "What happened next", symbol: "arrow.turn.down.right", text: step.text ?? "")
        case "devices": SpeechDevices(devices: SpeechAnalysis.of(lesson)?.devices ?? [])
        case "explore":
            if let asset = step.asset, let picture = SpeechAnalysis.picture(asset) {
                PictureExplorer(asset: asset, picture: picture.text, spots: picture.spots)
            }
        case "quiz": quizBlock(step, index: index)
        case "mould": mouldBlock(step, index: index)
        default: paragraph(step)
        }
    }

    private func prose(_ source: String) -> some View {
        Text(Glossary.link(LessonText.styled(source, size: 18)))
            .lineSpacing(7)
            .fixedSize(horizontal: false, vertical: true)
    }

    private func headline(_ text: String, size: CGFloat) -> some View {
        Text(text)
            .font(.slab(size))
            .lineSpacing(3)
            .fixedSize(horizontal: false, vertical: true)
            .accessibilityAddTraits(.isHeader)
    }

    private func paragraph(_ step: LessonStep) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            prose(step.text ?? "")
            if let note = step.note {
                Text(LessonText.styled(note, size: 13))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private func picture(_ step: LessonStep) -> some View {
        let name = step.asset ?? ""
        return VStack(alignment: .leading, spacing: 8) {
            Group {
                if LessonCover.isKitArt(name) {
                    // A drawing of the kit, whole, on the mist of the blue.
                    Image(name)
                        .resizable()
                        .scaledToFit()
                        .frame(maxHeight: 240)
                        .padding(24)
                        .frame(maxWidth: .infinity)
                        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
                } else {
                    LessonPicture(name: name)
                        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                        .frame(maxHeight: 440)
                        .frame(maxWidth: .infinity)
                }
            }
            .accessibilityLabel(step.alt ?? "")
            if let caption = step.caption {
                Text(LessonText.styled(caption, size: 13))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private func titleBlock(_ step: LessonStep) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            if let kicker = step.kicker {
                Text(kicker)
                    .font(.figtree(12, .bold))
                    .scriptTracking(0.8)
                    .foregroundStyle(Color(hex: 0x8A1552))
            }
            headline(step.title ?? "", size: 34)
        }
    }

    private func wordBlock(_ step: LessonStep) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            if let kicker = step.kicker {
                Text(kicker)
                    .font(.figtree(12, .bold))
                    .scriptTracking(0.8)
                    .foregroundStyle(Color.deepTeal)
            }
            if let text = step.text { prose(text) }
            // The word on a card of its own, in the mist of the blue.
            VStack(alignment: .leading, spacing: 6) {
                Text(step.word ?? "")
                    .font(.slab(42))
                    .foregroundStyle(Color.blueDark)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .accessibilityAddTraits(.isHeader)
                if let meta = step.meta {
                    Text(meta)
                        .font(.figtree(14))
                        .foregroundStyle(Color.muted)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(20)
            .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.blueTint))
            .padding(.top, 6)
        }
    }

    /// The word's card, before its story: the word, how it sounds, what it
    /// means, and a sentence that uses it.
    private func introBlock(_ step: LessonStep) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 6) {
                Image("obj_openbook")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .accessibilityHidden(true)
                Text(tr("Definition").uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(0.8)
                    .foregroundStyle(Color.brandBlue)
            }
            VStack(alignment: .leading, spacing: 4) {
                Text(step.word ?? "")
                    .font(.slab(42))
                    .foregroundStyle(Color.blueDark)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .accessibilityAddTraits(.isHeader)
                if let meta = step.meta, !meta.isEmpty {
                    Text(meta)
                        .font(.figtree(15))
                        .foregroundStyle(Color.muted)
                }
            }
            if let text = step.text {
                Text(text)
                    .font(.figtree(20, .medium))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(4)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if let example = step.quote, !example.isEmpty {
                VStack(alignment: .leading, spacing: 6) {
                    Text(tr("In a sentence").uppercased(with: Translations.locale))
                        .font(.figtree(11, .bold))
                        .scriptTracking(0.8)
                        .foregroundStyle(Color.muted)
                    Text(verbatim: Quotes.wrap(example))
                        .font(.system(size: 18, design: .serif).readingItalic())
                        .foregroundStyle(Color.ink)
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.white))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(20)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.blueTint))
        .overlay(alignment: .leading) {
            Capsule().fill(Color.brandBlue).frame(width: 4).padding(.vertical, 18)
        }
    }

    private func splitBlock(_ step: LessonStep) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            LessonSplit(parts: step.parts ?? [], still: reduceMotion || openAll)
            if let text = step.text { prose(text) }
        }
    }

    private func quoteBlock(_ step: LessonStep) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(quoteText(step.quote ?? ""))
                .lineSpacing(5)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 20)
                .padding(.vertical, 18)
                .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.mist))
            if let text = step.text { prose(text) }
        }
    }

    /// A quotation in a serif italic; what the lesson is about stands out in blue.
    private func quoteText(_ source: String) -> AttributedString {
        var text = LessonText.styled(source, size: 21)
        var marked: [Range<AttributedString.Index>] = []
        for run in text.runs where run.inlinePresentationIntent?.contains(.stronglyEmphasized) == true {
            marked.append(run.range)
        }
        text.font = Font.system(size: 22, design: .serif).readingItalic()
        for range in marked {
            text[range].font = Font.system(size: 22, weight: .semibold, design: .serif).readingItalic()
            text[range].foregroundColor = Color.blueDark
            text[range].backgroundColor = Color.bMint
        }
        return text
    }

    private func quizBlock(_ step: LessonStep, index: Int) -> some View {
        let options = step.options ?? []
        let choice = picked[index]
        let isRight = choice != nil && choice == step.answer
        return VStack(alignment: .leading, spacing: 12) {
            headline(step.heading ?? "", size: 21)
            ForEach(options.indices, id: \.self) { option in
                let on = choice == option
                let good = option == step.answer
                Button {
                    guard !isRight else { return }
                    if good { Haptics.success() } else { Haptics.error() }
                    withAnimation(.easeOut(duration: 0.2)) { picked[index] = option }
                    Analytics.track("lesson_quiz_answered", ["id": lesson.id, "right": good])
                } label: {
                    Text(options[option])
                        .font(.figtree(17, .medium))
                        .foregroundStyle(Color.ink)
                        .multilineTextAlignment(.leading)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 15)
                        .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .fill(on ? (good ? Color.bMint : Color(hex: 0xFFF1E0)) : Color.white))
                        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .strokeBorder(on ? (good ? Color.deepTeal : Color(hex: 0xB4530A)) : Color.line,
                                          lineWidth: on ? 2 : 1))
                        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(PressStyle())
                .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
            }
            if choice != nil, let feedback = isRight ? step.right : step.wrong {
                prose(feedback)
                    .padding(.top, 2)
                    .transition(.opacity)
            }
        }
    }

    private func mouldBlock(_ step: LessonStep, index: Int) -> some View {
        let topics = step.topics ?? []
        let chosen = min(topic[index] ?? 0, max(topics.count - 1, 0))
        return VStack(alignment: .leading, spacing: 14) {
            headline(step.heading ?? "", size: 21)
            HStack(spacing: 8) {
                ForEach(topics.indices, id: \.self) { option in
                    let on = option == chosen
                    Button {
                        Haptics.select()
                        withAnimation(.easeOut(duration: 0.2)) { topic[index] = option }
                    } label: {
                        Text(topics[option].name)
                            .font(.figtree(15, .bold))
                            .foregroundStyle(on ? Color.white : Color.deepTeal)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                            .padding(.horizontal, 14)
                            .frame(height: 40)
                            .background(Capsule().fill(on ? Color.deepTeal : Color.white))
                            .overlay(Capsule().strokeBorder(Color.deepTeal, lineWidth: 1.5))
                            .contentShape(Capsule())
                    }
                    .buttonStyle(PressStyle())
                    .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
                }
            }
            if topics.indices.contains(chosen) {
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(topics[chosen].lines, id: \.self) { line in
                        Text(LessonText.styled(line, size: 19, strong: .deepTeal))
                            .lineSpacing(6)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.bMint))
                .id(chosen)
                .transition(.opacity)
            }
        }
    }
}

/// A word that comes apart: its pieces start joined, then step away from one
/// another, each on its own colour.
private struct LessonSplit: View {
    let parts: [String]
    /// No movement: the pieces are apart from the start.
    let still: Bool
    @State private var apart = false

    private static let grounds: [Color] = [.sunYellow, .cloud]
    private static let inks: [Color] = [.deepTeal, Color(hex: 0x8A1552)]

    var body: some View {
        HStack(spacing: apart ? 10 : 0) {
            ForEach(parts.indices, id: \.self) { index in
                Text(parts[index])
                    .font(.slab(32))
                    .foregroundStyle(Self.inks[index % Self.inks.count])
                    .lineLimit(1)
                    .padding(.horizontal, apart ? 16 : 2)
                    .frame(height: 58)
                    .background(RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .fill(Self.grounds[index % Self.grounds.count].opacity(apart ? 1 : 0)))
                if apart, index < parts.count - 1 {
                    Text(verbatim: "+")
                        .font(.figtree(20, .bold))
                        .foregroundStyle(Color.muted)
                        .transition(.opacity.combined(with: .scale))
                }
            }
        }
        .minimumScaleFactor(0.6)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(parts.joined(separator: " + "))
        .onAppear {
            if still {
                apart = true
            } else {
                withAnimation(.spring(response: 0.6, dampingFraction: 0.72).delay(0.45)) { apart = true }
            }
        }
    }
}

/// The end of a lesson: confetti, Emma cheering, the word and its meaning
/// once more, and the way to share it before going back to the feed.
private struct LessonBravo: View {
    let lesson: Lesson
    let still: Bool
    let done: () -> Void
    @State private var shown = false
    @State private var favorite = false
    @State private var thumbsUp = false

    /// The word of the dictionary the lesson tells, when there is one: its
    /// favorite is then the word's own, the one listed in Favorites.
    private var lemma: String? {
        lesson.kind == .word && Catalog.word(for: lesson.id) != nil ? lesson.id : nil
    }

    private func toggleFavorite() {
        favorite.toggle()
        if favorite { Haptics.success() } else { Haptics.tap() }
        if let lemma {
            if UserStore.shared.isFavorite(lemma) != favorite { UserStore.shared.toggleFavorite(lemma) }
        } else {
            LessonProgress.setLiked(lesson.id, favorite)
        }
        Analytics.track("lesson_favorite", ["id": lesson.id, "kind": lesson.kind.rawValue,
                                            "on": favorite, "source": "bravo"])
    }

    private func toggleThumbs() {
        thumbsUp.toggle()
        if thumbsUp { Haptics.success() } else { Haptics.tap() }
        LessonProgress.setThumbsUp(lesson.id, thumbsUp)
        Analytics.track("lesson_thumbs_up", ["id": lesson.id, "kind": lesson.kind.rawValue, "on": thumbsUp])
    }

    /// A round action with its icon and its name, filled once chosen.
    private func action(_ title: String, icon: String, on: Bool, tint: Color,
                        perform: @escaping () -> Void) -> some View {
        Button(action: perform) {
            HStack(spacing: 8) {
                Image(systemName: on ? icon + ".fill" : icon)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(on ? Color.white : tint)
                    .symbolEffect(.bounce, value: on)
                Text(tr(title))
                    .font(.figtree(15, .semibold))
                    .foregroundStyle(on ? Color.white : Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
            }
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .background(Capsule().fill(on ? tint : Color.white))
            .overlay(Capsule().stroke(on ? tint : Color.line, lineWidth: 2))
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    var body: some View {
        ZStack {
            Color.white.ignoresSafeArea()
            if !still {
                ConfettiOnce()
                    .ignoresSafeArea()
            }
            VStack(spacing: 0) {
                Spacer(minLength: 12)
                VStack(spacing: 12) {
                    Image("mascot_cheer")
                        .resizable()
                        .scaledToFit()
                        .frame(height: 170)
                        .scaleEffect(shown ? 1 : 0.6)
                        .accessibilityHidden(true)
                    Text(tr("Bravo!"))
                        .font(.hand(54))
                        .foregroundStyle(Color.brandBlue)
                    Text(tr("Lesson complete"))
                        .font(.figtree(13, .bold))
                        .scriptTracking(1)
                        .textCase(.uppercase)
                        .foregroundStyle(Color.muted)
                    VStack(spacing: 6) {
                        Text(lesson.title)
                            .font(.slab(26))
                            .foregroundStyle(Color.ink)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        Text(lesson.definition ?? lesson.hand)
                            .font(.figtree(16))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .lineLimit(3)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.horizontal, 18)
                    .padding(.vertical, 14)
                    .frame(maxWidth: .infinity)
                    .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
                    .padding(.top, 6)
                }
                .opacity(shown ? 1 : 0)
                .offset(y: shown ? 0 : 16)
                Spacer(minLength: 12)
                VStack(spacing: 10) {
                    HStack(spacing: 10) {
                        action("Add to favorites", icon: "heart", on: favorite, tint: .accentPink,
                               perform: toggleFavorite)
                        action("I like it", icon: "hand.thumbsup", on: thumbsUp, tint: .brandBlue,
                               perform: toggleThumbs)
                    }
                    ShareLink(item: lesson.shareText) {
                        HStack(spacing: 8) {
                            Image(systemName: "square.and.arrow.up")
                                .font(.system(size: 15, weight: .semibold))
                            Text(tr(lesson.kind == .word ? "Share this word" : "Share this lesson"))
                                .font(.figtree(17, .semibold))
                        }
                        .foregroundStyle(Color.brandBlue)
                        .frame(maxWidth: .infinity)
                        .frame(height: 56)
                        .background(Capsule().fill(Color.blueTint))
                        .contentShape(Capsule())
                    }
                    .buttonStyle(PressStyle())
                    .simultaneousGesture(TapGesture().onEnded {
                        Analytics.track("lesson_shared", ["id": lesson.id, "kind": lesson.kind.rawValue, "source": "bravo"])
                        Rewards.shared.noteShare()
                    })
                    PrimaryButton(title: "Continue") { done() }
                }
                .opacity(shown ? 1 : 0)
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 10)
        }
        .onAppear {
            favorite = lemma.map { UserStore.shared.isFavorite($0) } ?? LessonProgress.isLiked(lesson.id)
            thumbsUp = LessonProgress.isThumbsUp(lesson.id)
            withAnimation(still ? .easeInOut(duration: 0.2) : .spring(response: 0.5, dampingFraction: 0.6)) { shown = true }
        }
    }
}

/// What a word's lesson opens with: its meaning and a sentence that uses it,
/// before the story. Taken from the catalogue of the language; failing that,
/// from the lesson itself (the passage that follows the word's card).
enum LessonIntro {
    private static var cache: [String: [LessonStep]] = [:]

    static func steps(of lesson: Lesson) -> [LessonStep] {
        if lesson.kind != .word {
            var told = lesson.steps
            // Its setting right after its title, before the story begins.
            if lesson.context != nil {
                let title = told.firstIndex { $0.type == "title" }
                told.insert(LessonStep(type: "context"), at: title.map { $0 + 1 } ?? 0)
            }
            guard lesson.kind == .speech else { return told }
            // A speech goes further: how it came to this and its picture detail
            // by detail before the story, then its devices, the speech itself to
            // read, and what happened next.
            let analysis = SpeechAnalysis.of(lesson)
            var opening: [LessonStep] = []
            if let before = analysis?.before { opening.append(LessonStep(type: "before", text: before)) }
            if SpeechAnalysis.picture(lesson.cover) != nil {
                opening.append(LessonStep(type: "explore", asset: lesson.cover))
            }
            let start = told.firstIndex { $0.type == "context" } ?? told.firstIndex { $0.type == "title" }
            told.insert(contentsOf: opening, at: start.map { $0 + 1 } ?? 0)
            if let devices = analysis?.devices, !devices.isEmpty { told.append(LessonStep(type: "devices")) }
            if SpeechText.has(lesson) { told.append(LessonStep(type: "speech", text: lesson.id)) }
            if let after = analysis?.after { told.append(LessonStep(type: "after", text: after)) }
            return told
        }
        let key = Translations.language.rawValue + "|" + lesson.id
        if let kept = cache[key] { return kept }
        var result = lesson.steps
        if let intro = intro(of: lesson) { result.insert(intro, at: 0) }
        cache[key] = result
        return result
    }

    private static func intro(of lesson: Lesson) -> LessonStep? {
        if let word = Catalog.word(for: lesson.id) {
            var meta: [String] = []
            if !word.pronunciation.isEmpty { meta.append("/\(word.pronunciation)/") }
            if !word.partOfSpeech.isEmpty { meta.append(word.partOfSpeech) }
            return LessonStep(type: "intro", text: word.meaning, word: lesson.title,
                              meta: meta.joined(separator: " · "), quote: word.example)
        }
        // No entry in the catalogue: the meaning the lesson gives after the word's card.
        guard let at = lesson.steps.firstIndex(where: { $0.type == "word" }),
              let next = lesson.steps[(at + 1)...].first(where: { $0.type == "text" }),
              let text = next.text else { return nil }
        let plain = String(LessonText.styled(text, size: 16).characters)
        return LessonStep(type: "intro", text: plain, word: lesson.title,
                          meta: lesson.pronunciation ?? lesson.steps[at].meta, quote: nil)
    }
}


// MARK: - The setting of a speech or a quotation

/// When and where the words were said, in what work or on what occasion and
/// before whom, then the scene in two sentences.
struct LessonContextCard: View {
    let context: LessonContext
    let kind: Lesson.Kind

    private struct Fact: Identifiable {
        let symbol: String
        let label: String
        let value: String
        var id: String { label }
    }

    private var facts: [Fact] {
        let all: [(String, String, String?)] = [
            ("calendar", "Date", context.date),
            ("mappin.and.ellipse", "Place", context.place),
            (kind == .speech ? "building.columns" : "book.closed", kind == .speech ? "Occasion" : "Source", context.work),
            ("person.2", "Audience", context.audience)
        ]
        return all.compactMap { symbol, label, value in
            guard let value, !value.isEmpty else { return nil }
            return Fact(symbol: symbol, label: label, value: value)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(tr("Context").uppercased(with: Translations.locale))
                .font(.figtree(12, .bold))
                .scriptTracking(0.8)
                .foregroundStyle(Color.brandBlue)
                .accessibilityAddTraits(.isHeader)
            ForEach(facts) { fact in
                HStack(alignment: .top, spacing: 12) {
                    Image(systemName: fact.symbol)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(Color.brandBlue)
                        .frame(width: 34, height: 34)
                        .background(Circle().fill(Color.blueTint))
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(tr(fact.label))
                            .font(.figtree(12, .semibold))
                            .foregroundStyle(Color.muted)
                        Text(fact.value)
                            .font(.figtree(16, .semibold))
                            .foregroundStyle(Color.ink)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                }
                .accessibilityElement(children: .combine)
            }
            if let scene = context.scene, !scene.isEmpty {
                if !facts.isEmpty { Divider().overlay(Color.line) }
                Text(Glossary.link(scene))
                    .font(.figtree(16))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(5)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(20)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.white))
        .overlay(
            RoundedRectangle(cornerRadius: 24, style: .continuous)
                .stroke(Color.line, lineWidth: 1.5)
        )
    }
}

// MARK: - Reading the speech

/// The text of a great speech, in the language it was given in, with its
/// translations: "speech_originals.json", one entry per lesson id.
struct SpeechText: Decodable {
    /// The language code of the original ("en", "fr", "la", "grc", "ar"…).
    let lang: String
    /// Where and when, in the original's own words when it helps (optional).
    var place: String?
    /// The speech, or its best-known passage when `full` is false.
    let text: String
    /// True when `text` is the whole speech.
    var full: Bool?
    /// The same passage in the languages of the app, by code.
    var translations: [String: String]?

    private static var cache: [String: SpeechText]?

    static var all: [String: SpeechText] {
        if let cache { return cache }
        var result: [String: SpeechText] = [:]
        if let url = Bundle.main.url(forResource: "speech_originals", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let decoded = try? JSONDecoder().decode([String: SpeechText].self, from: data) {
            result = decoded
        }
        cache = result
        return result
    }

    static func of(_ lesson: Lesson) -> SpeechText? { all[lesson.id] }

    /// Whether the lesson can end with its speech: an original, or at least
    /// the lines the lesson quotes.
    static func has(_ lesson: Lesson) -> Bool {
        of(lesson) != nil || lesson.steps.contains { $0.type == "quote" && !($0.quote ?? "").isEmpty }
    }

    /// The original is written right to left.
    var isRightToLeft: Bool { ["ar", "he", "fa", "ur"].contains(lang) }

    /// "Latin", "English"… in the member's language.
    var languageName: String {
        let name = Translations.locale.localizedString(forLanguageCode: lang)
            ?? (lang == "grc" ? Translations.locale.localizedString(forLanguageCode: "el") : nil)
            ?? lang
        return name.prefix(1).uppercased(with: Translations.locale) + name.dropFirst()
    }
}

/// The last passage of a speech: the speech itself, original first, then
/// its translation in the member's language.
struct SpeechReading: View {
    let lesson: Lesson

    private var speech: SpeechText? { SpeechText.of(lesson) }
    private var member: String { Translations.language.rawValue }

    /// The translation to show under the original, none when the member
    /// reads the original's own language.
    private var translation: String? {
        guard let speech, !readsOriginal else { return nil }
        if let text = speech.translations?[member] { return text }
        // pt-BR and pt-PT share a translation when only one is written.
        let base = String(member.prefix(2))
        return speech.translations?.first { $0.key.hasPrefix(base) }?.value
    }

    /// The member's language is the original's ("pt" for pt-BR and pt-PT).
    private var readsOriginal: Bool {
        guard let speech else { return false }
        return speech.lang == member || speech.lang.hasPrefix(member + "-") || member.hasPrefix(speech.lang + "-")
    }

    /// The lines the lesson quotes, in the member's language: what is left
    /// when the passage has no translation in it.
    private var quotedLines: [String] {
        lesson.steps.compactMap { $0.type == "quote" ? $0.quote : nil }
            .map { $0.replacingOccurrences(of: "**", with: "") }
            .filter { !$0.isEmpty }
    }

    /// "Abraham Lincoln, 1863".
    private var byline: String { lesson.hand }

    var body: some View {
        VStack(alignment: .center, spacing: 18) {
            VStack(spacing: 8) {
                Image("obj_letter")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 56, height: 56)
                    .accessibilityHidden(true)
                Text(tr("Read the speech").uppercased(with: Translations.locale))
                    .font(.system(size: 13, weight: .heavy))
                    .scriptTracking(1.6)
                    .foregroundStyle(Color.brandBlue)
                Text(lesson.title)
                    .font(.slab(26))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                if !byline.isEmpty {
                    Text(byline)
                        .font(.figtree(15, .semibold))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                }
                if let line = lesson.context?.line, !line.isEmpty {
                    Text(line)
                        .font(.figtree(14))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.top, 8)

            if let speech {
                card(label: speech.full == true
                        ? tr("The original · %@", speech.languageName)
                        : tr("The original · %@ · excerpt", speech.languageName),
                     text: speech.text,
                     rightToLeft: speech.isRightToLeft,
                     original: true)
                if let translation {
                    card(label: tr("Translation"), text: translation,
                         rightToLeft: Translations.language.isRightToLeft, original: false)
                } else if !readsOriginal, !quotedLines.isEmpty {
                    lines
                }
            } else {
                Text(tr("The full original text is not available for this speech yet."))
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
                lines
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 10)
    }

    /// The lines the lesson quoted, in the member's language.
    private var lines: some View {
        card(label: tr("Its key lines"), text: quotedLines.joined(separator: "\n\n"),
             rightToLeft: Translations.language.isRightToLeft, original: false)
    }

    /// A text on its card: the original on cream with a serif, the
    /// translation on mist. An original keeps its own writing direction.
    private func card(label: String, text: String, rightToLeft: Bool, original: Bool) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 8) {
                Capsule()
                    .fill(original ? Color.brandBlue : Color.bTeal)
                    .frame(width: 4, height: 16)
                Text(label.uppercased(with: Translations.locale))
                    .font(.system(size: 12, weight: .bold))
                    .scriptTracking(1.2)
                    .foregroundStyle(original ? Color.brandBlue : Color.blueDark)
            }
            Text(text)
                .font(original ? Font.system(size: 19, design: .serif) : .figtree(17))
                .lineSpacing(original ? 8 : 6)
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(rightToLeft ? .trailing : .leading)
                .frame(maxWidth: .infinity, alignment: rightToLeft ? .trailing : .leading)
                .fixedSize(horizontal: false, vertical: true)
                .textSelection(.enabled)
                .environment(\.layoutDirection, rightToLeft ? .rightToLeft : .leftToRight)
        }
        .padding(20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .fill(original ? Color(hex: 0xFBF6EC) : Color.mist)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .stroke(original ? Color.line : Color.clear, lineWidth: 1.5)
        )
    }
}
