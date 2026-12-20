import SwiftUI

// The lessons, new in 1.0.4: a word or a great speech told with pictures.
// In the feed a lesson is a picture from edge to edge, its title written on
// it. Opened, it is read from top to bottom, one passage per tap on the
// button at the bottom.

/// A word or a great speech, and the passages that tell it.
struct Lesson: Identifiable, Decodable, Hashable {
    enum Kind: String, Decodable {
        case word, speech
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

    static func == (a: Lesson, b: Lesson) -> Bool { a.id == b.id }
    func hash(into hasher: inout Hasher) { hasher.combine(id) }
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

    /// Today's order: the lessons that are not a word of the dictionary (the
    /// great speeches) turn by one each day, those not read yet first.
    static func today() -> [Lesson] {
        let known = Set(Catalog.all.map(\.text))
        let lessons = all.filter { $0.kind != .word || !known.contains($0.id) }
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
            text[range].font = Font.figtree(size).italic()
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
/// speech's title written on it in white, and a button to begin.
struct LessonPage: View {
    let lesson: Lesson
    /// The word of the dictionary this lesson tells: its heart is then the
    /// word's own favorite.
    var lemma: String? = nil
    let open: () -> Void
    @State private var liked = false

    private var isWord: Bool { lesson.kind == .word }

    var body: some View {
        GeometryReader { proxy in
            VStack(alignment: .leading, spacing: 0) {
                // The picture runs edge to edge under the status bar and ends
                // on a curve; like and share sit on its lower corner.
                LessonPicture(name: lesson.cover, fill: true)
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
                // The tab bar sits below.
                .padding(.bottom, 112)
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

    private var texts: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(tr(isWord ? "Word" : "Great speech").uppercased())
                .font(.figtree(12, .bold))
                .kerning(0.8)
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 12)
                .frame(height: 26)
                .background(Capsule().fill(isWord ? Color.sunYellow : Color.cloud))
            VStack(alignment: .leading, spacing: 0) {
                Text(lesson.hand)
                    .font(.figtree(15))
                    .foregroundStyle(Color.muted)
                Text(lesson.title)
                    .font(.slab(isWord ? 46 : 36))
                    .foregroundStyle(Color.ink)
                    .lineLimit(isWord ? 1 : 2)
                    .minimumScaleFactor(0.5)
                    .accessibilityAddTraits(.isHeader)
                if let pronunciation = lesson.pronunciation {
                    Text(pronunciation)
                        .font(.figtree(16, .medium))
                        .foregroundStyle(Color.muted)
                        .padding(.top, 2)
                }
            }
            Text(LessonText.styled(lesson.hook, size: 16, strong: .ink))
                .foregroundStyle(Color.ink)
                .lineSpacing(4)
                .fixedSize(horizontal: false, vertical: true)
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
            ShareLink(item: "\(lesson.title) — \(String(LessonText.styled(lesson.hook, size: 16).characters))") {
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

// MARK: The lesson, read

/// A lesson read from top to bottom. Each tap on the button brings the next
/// passage under the ones already read and brings it up to the upper third
/// of the screen; nothing is ever replaced.
struct LessonView: View {
    let lesson: Lesson
    /// Every passage at once: for the screenshots taken by CI.
    var openAll = false
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var revealed = 1
    /// The answer picked in each quiz, and the subject picked in each mould, by passage.
    @State private var picked: [Int: Int] = [:]
    @State private var topic: [Int: Int] = [:]
    @State private var opened = Date()
    @State private var cheering = false

    private var count: Int { lesson.steps.count }
    private var finished: Bool { revealed >= count }

    /// The passage just shown is a question with no right answer yet.
    private var locked: Bool {
        let index = revealed - 1
        guard lesson.steps.indices.contains(index) else { return false }
        let step = lesson.steps[index]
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
                                .transition(entrance(lesson.steps[index]))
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
                LessonBravo(title: lesson.title, still: reduceMotion) { dismiss() }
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
        let step = lesson.steps[index]
        switch step.type {
        case "image": picture(step)
        case "question": headline(step.text ?? "", size: 24)
        case "title": titleBlock(step)
        case "word": wordBlock(step)
        case "split": splitBlock(step)
        case "quote": quoteBlock(step)
        case "quiz": quizBlock(step, index: index)
        case "mould": mouldBlock(step, index: index)
        default: paragraph(step)
        }
    }

    private func prose(_ source: String) -> some View {
        Text(LessonText.styled(source, size: 18))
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
        VStack(alignment: .leading, spacing: 8) {
            LessonPicture(name: step.asset ?? "")
                .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                .frame(maxHeight: 440)
                .frame(maxWidth: .infinity)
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
                    .kerning(0.8)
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
                    .kerning(0.8)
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
        text.font = Font.system(size: 22, design: .serif).italic()
        for range in marked {
            text[range].font = Font.system(size: 22, weight: .semibold, design: .serif).italic()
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

/// The end of a lesson: confetti, a word of praise, then back to the feed. It
/// closes by itself after a moment, or at a tap.
private struct LessonBravo: View {
    let title: String
    let still: Bool
    let done: () -> Void
    @State private var shown = false
    @State private var fallen = false

    private struct Piece {
        let x: CGFloat, y: CGFloat, w: CGFloat, h: CGFloat, angle: Double, color: Color
    }

    private let pieces: [Piece] = {
        var generator = SystemRandomNumberGenerator()
        let colors: [Color] = [.bTeal, .deepTeal, Color(hex: 0xFFE08A), Color(hex: 0xF27BB1), Color(hex: 0x4D9DF2)]
        return (0..<54).map { _ in
            Piece(x: CGFloat.random(in: 0...1, using: &generator),
                  y: CGFloat.random(in: 0.05...1, using: &generator),
                  w: ([8, 10, 14] as [CGFloat]).randomElement(using: &generator) ?? 10,
                  h: ([14, 18, 8] as [CGFloat]).randomElement(using: &generator) ?? 14,
                  angle: Double.random(in: 0...90, using: &generator),
                  color: colors.randomElement(using: &generator) ?? .bTeal)
        }
    }()

    var body: some View {
        ZStack {
            Color.white.ignoresSafeArea()
            if !still {
                GeometryReader { proxy in
                    ForEach(pieces.indices, id: \.self) { index in
                        let piece = pieces[index]
                        RoundedRectangle(cornerRadius: 3)
                            .fill(piece.color.opacity(0.9))
                            .frame(width: piece.w, height: piece.h)
                            .rotationEffect(.degrees(piece.angle + (fallen ? 160 : 0)))
                            .position(x: piece.x * proxy.size.width,
                                      y: fallen ? piece.y * proxy.size.height : -30)
                            .animation(.easeOut(duration: 1.5).delay(Double(index % 14) * 0.05), value: fallen)
                    }
                }
                .ignoresSafeArea()
                .accessibilityHidden(true)
            }
            VStack(spacing: 14) {
                Image(systemName: "checkmark")
                    .font(.system(size: 34, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: 84, height: 84)
                    .background(Circle().fill(Color.bTeal))
                    .scaleEffect(shown ? 1 : 0.4)
                Text(tr("Bravo!"))
                    .font(.hand(54))
                    .foregroundStyle(Color.deepTeal)
                Text(tr("Lesson complete"))
                    .font(.figtree(13, .bold))
                    .kerning(1)
                    .textCase(.uppercase)
                    .foregroundStyle(Color.muted)
                Text(title)
                    .font(.slab(24))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.horizontal, 32)
            .opacity(shown ? 1 : 0)
            .offset(y: shown ? 0 : 16)
        }
        .contentShape(Rectangle())
        .onTapGesture { done() }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
        .onAppear {
            fallen = true
            withAnimation(still ? .easeInOut(duration: 0.2) : .spring(response: 0.5, dampingFraction: 0.6)) { shown = true }
            // A CI screenshot keeps the page up.
            guard UserDefaults.standard.string(forKey: "screenshotLessonBravo") == nil else { return }
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.4) { done() }
        }
    }
}
