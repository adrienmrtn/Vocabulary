import SwiftUI

/// A question about a word of the chosen language ("Why is a bad film a
/// turnip?") and its true answer, told in a few short chapters. Written for
/// each language about its own words, never translated: the bundled
/// `curiosities_<code>.json` (English: `curiosities_en.json`).
struct Curiosity: Identifiable, Hashable, Decodable {
    struct Chapter: Hashable, Decodable {
        let title: String
        let text: String
    }

    let id: String
    let question: String
    let word: String
    let theme: String
    let level: Int
    let answer: [Chapter]
    let takeaway: String
    /// The lesson whose story answers the question, when there is one.
    let lesson: String?

    enum CodingKeys: String, CodingKey {
        case id, question, word, theme, level, answer, takeaway, lesson
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        question = try c.decode(String.self, forKey: .question)
        word = (try? c.decode(String.self, forKey: .word)) ?? ""
        theme = (try? c.decode(String.self, forKey: .theme)) ?? ""
        level = (try? c.decode(Int.self, forKey: .level)) ?? 1
        answer = (try? c.decode([Chapter].self, forKey: .answer)) ?? []
        takeaway = (try? c.decode(String.self, forKey: .takeaway)) ?? ""
        let linked = try? c.decode(String.self, forKey: .lesson)
        lesson = (linked?.isEmpty ?? true) ? nil : linked
    }

    /// The lesson that tells the answer, if the language has it.
    var story: Lesson? {
        guard let lesson else { return nil }
        return LessonCatalog.all.first { $0.id == lesson }
    }

    /// The word of the dictionary the question is about, if it is one.
    var related: Word? {
        word.isEmpty ? nil : Catalog.word(for: word)
    }
}

/// Wraps one entry so that a broken one does not empty the whole file.
private struct Lenient<T: Decodable>: Decodable {
    let value: T?
    init(from decoder: Decoder) throws {
        value = try? T(from: decoder)
    }
}

enum CuriosityCatalog {
    private static var cache: (language: String, items: [Curiosity])?

    static var all: [Curiosity] {
        let language = Translations.language.rawValue
        if let cache, cache.language == language {
            return cache.items
        }
        var items: [Curiosity] = []
        if let url = Bundle.main.url(forResource: "curiosities_\(language)", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let decoded = try? JSONDecoder().decode([Lenient<Curiosity>].self, from: data) {
            items = decoded.compactMap(\.value).filter { !$0.answer.isEmpty }
        }
        cache = (language, items)
        return items
    }

    /// Today's questions: unanswered ones first, closest to the member's
    /// level, in an order that turns every day.
    static func today(count: Int, level: Int) -> [Curiosity] {
        let items = all
        guard !items.isEmpty else { return [] }
        let read = CuriosityProgress.read
        let day = Calendar.current.ordinality(of: .day, in: .era, for: Date()) ?? 0
        let ranked = items.enumerated().sorted { lhs, rhs in
            func score(_ entry: (offset: Int, element: Curiosity)) -> (Int, Int, Int) {
                let unread = read.contains(entry.element.id) ? 1 : 0
                let distance = level == 0 ? 0 : abs(entry.element.level - level)
                let turn = (entry.offset + items.count - (day * 5) % items.count) % items.count
                return (unread, distance, turn)
            }
            return score(lhs) < score(rhs)
        }
        return ranked.prefix(count).map(\.element)
    }
}

/// Which answers were discovered and which questions were liked. Kept on this device.
enum CuriosityProgress {
    private static let readKey = "curiositiesRead"
    private static let likedKey = "curiositiesLiked"

    static var read: Set<String> {
        Set(UserDefaults.standard.stringArray(forKey: readKey) ?? [])
    }

    static var liked: Set<String> {
        Set(UserDefaults.standard.stringArray(forKey: likedKey) ?? [])
    }

    static func markRead(_ id: String) {
        var ids = read
        guard !ids.contains(id) else { return }
        ids.insert(id)
        UserDefaults.standard.set(Array(ids), forKey: readKey)
        League.shared.add(10)
        Rewards.shared.check()
    }

    static func toggleLiked(_ id: String) {
        var ids = liked
        if ids.contains(id) { ids.remove(id) } else { ids.insert(id) }
        UserDefaults.standard.set(Array(ids), forKey: likedKey)
    }

    /// Forget it all, with the rest of the member's data.
    static func reset() {
        UserDefaults.standard.removeObject(forKey: readKey)
        UserDefaults.standard.removeObject(forKey: likedKey)
    }
}

// MARK: - Feed page

/// A question in the home feed: big, alone on its page, with the way to
/// its answer, and the share, favorite and save buttons of a word.
struct CuriosityPage: View {
    let item: Curiosity
    let theme: AppTheme
    /// The room kept free at the bottom for the tab bar.
    var bottomRoom: CGFloat = 92
    /// Opens the answer; false when a gate stands before it.
    let open: () -> Bool
    /// Saves the related word in a collection, when there is one.
    var save: ((Word) -> Void)? = nil

    @State private var liked = false
    @State private var read = false

    private var plain: Bool { theme.name == "White" }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 100)
            Image("obj_idea")
                .resizable()
                .scaledToFit()
                .frame(height: 76)
                .padding(.bottom, 22)
                .accessibilityHidden(true)
            Text(item.question)
                .font(.serif(36))
                .multilineTextAlignment(.center)
                .lineSpacing(2)
                .minimumScaleFactor(0.6)
                .lineLimit(5)
            pill
                .padding(.top, 18)
            reveal
                .padding(.top, 30)
            actions
                .padding(.top, 26)
            Spacer(minLength: 20)
            Image(systemName: "chevron.compact.down")
                .font(.system(size: 26, weight: .semibold))
                .opacity(0.45)
                .padding(.bottom, bottomRoom)
                .accessibilityHidden(true)
        }
        .foregroundStyle(theme.text)
        .padding(.horizontal, 26)
        .onAppear {
            liked = CuriosityProgress.liked.contains(item.id)
            read = CuriosityProgress.read.contains(item.id)
        }
    }

    private var pill: some View {
        Text(tr("Did you know?"))
            .font(.serif(17, weight: .medium))
            .readingItalic()
            .foregroundStyle(theme.text.opacity(0.7))
            .padding(.horizontal, 18)
            .frame(height: 36)
            .background(Capsule().fill(plain ? Color.white : theme.text.opacity(0.1)))
            .overlay(Capsule().stroke(plain ? Color.line : .clear, lineWidth: 1))
            .shadow(color: .black.opacity(plain ? 0.05 : 0), radius: 8, y: 3)
    }

    private var reveal: some View {
        Button {
            Haptics.tap()
            Analytics.track("curiosity_revealed", ["id": item.id, "lesson": item.story != nil])
            if open() { read = true }
        } label: {
            HStack(spacing: 10) {
                Text(tr(read ? "Read the answer again" : "Discover the answer"))
                    .font(.figtree(18, .semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Image(systemName: read ? "checkmark" : "chevron.down")
                    .font(.system(size: 15, weight: .bold))
            }
            .foregroundStyle(plain ? Color.white : theme.ground)
            .padding(.horizontal, 30)
            .frame(height: 56)
            .background(Capsule().fill(plain ? Color.brandBlue : theme.text))
            .shadow(color: (plain ? Color.brandBlue : Color.black).opacity(0.25), radius: 12, y: 6)
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }

    private var actions: some View {
        HStack(spacing: 18) {
            ShareLink(item: shareText) {
                circle("square.and.arrow.up")
            }
            .simultaneousGesture(TapGesture().onEnded {
                Analytics.track("curiosity_shared", ["id": item.id])
                Rewards.shared.noteShare()
            })
            .accessibilityLabel(tr("Share"))
            Button {
                Haptics.tap()
                CuriosityProgress.toggleLiked(item.id)
                liked.toggle()
                Analytics.track("curiosity_liked", ["id": item.id, "liked": liked])
            } label: {
                circle(liked ? "heart.fill" : "heart", tint: liked ? Color.accentPink : nil)
                    .contentTransition(.symbolEffect(.replace))
                    .symbolEffect(.bounce, value: liked)
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Favorite"))
            if let word = item.related, let save {
                Button {
                    Haptics.tap()
                    save(word)
                } label: {
                    circle(UserStore.shared.isSaved(word.text) ? "bookmark.fill" : "bookmark")
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Add to a collection"))
            }
        }
    }

    private var shareText: String {
        let first = (item.answer.first?.text ?? "").replacingOccurrences(of: "*", with: "")
        return "\(item.question)\n\n\(first)\n\n\(tr("Learn a new word every day with Bovary")) \(Links.share.absoluteString)"
    }

    private func circle(_ symbol: String, tint: Color? = nil) -> some View {
        Image(systemName: symbol)
            .font(.system(size: 21, weight: .medium))
            .foregroundStyle(tint ?? (plain ? Color.brandBlue : theme.text))
            .frame(width: 56, height: 56)
            .background(Circle().fill(plain ? Color.white : theme.text.opacity(0.1)))
            .overlay(Circle().stroke(plain ? Color.line : .clear, lineWidth: 1))
            .shadow(color: .black.opacity(plain ? 0.05 : 0), radius: 8, y: 3)
            .contentShape(Circle())
    }
}

// MARK: - The answer

/// The answer to a question, one chapter after the other, then what to
/// remember and the word it is about.
struct CuriosityAnswerView: View {
    let item: Curiosity
    /// Every chapter at once: for the screenshots taken by CI.
    var openAll = false
    @Environment(\.dismiss) private var dismiss
    @State private var shown = 1
    @State private var detail: Word?
    @State private var opened = Date()

    private var allShown: Bool { shown >= item.answer.count }

    var body: some View {
        VStack(spacing: 0) {
            header
            ScrollViewReader { reader in
                ScrollView {
                    VStack(alignment: .leading, spacing: 18) {
                        hero
                        chapters
                        if allShown {
                            after
                                .transition(.opacity.combined(with: .move(edge: .bottom)))
                        } else {
                            next(reader)
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 8)
                    .padding(.bottom, 48)
                }
                .scrollIndicators(.hidden)
            }
        }
        .background(Color.cream.ignoresSafeArea())
        .foregroundStyle(Color.ink)
        .onAppear {
            opened = Date()
            if openAll { shown = item.answer.count }
            if item.answer.count <= 1 { CuriosityProgress.markRead(item.id) }
        }
        .onDisappear {
            Analytics.track("curiosity_closed", [
                "id": item.id,
                "chapters": shown,
                "seconds": Int(Date().timeIntervalSince(opened))
            ])
        }
        .sheet(item: $detail) { word in
            WordDetailView(word: word)
                .presentationDetents([.large])
        }
    }

    private func next(_ reader: ScrollViewProxy) -> some View {
        PrimaryButton(title: "Continue", haptic: false) {
            Haptics.page()
            withAnimation(.spring(response: 0.55, dampingFraction: 0.82)) {
                shown += 1
            }
            if shown >= item.answer.count {
                CuriosityProgress.markRead(item.id)
                Analytics.track("curiosity_finished", ["id": item.id])
            }
            let target = shown - 1
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) {
                withAnimation(.easeInOut(duration: 0.5)) {
                    reader.scrollTo("answer\(target)", anchor: .top)
                }
            }
        }
        .padding(.top, 4)
    }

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
                    .background(Circle().fill(Color.white))
                    .overlay(Circle().stroke(Color.line, lineWidth: 1))
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Close"))
            HStack(spacing: 5) {
                ForEach(0..<max(item.answer.count, 1), id: \.self) { index in
                    Capsule()
                        .fill(index < shown ? Color.brandBlue : Color.line)
                        .frame(height: 6)
                }
            }
            .animation(.spring(response: 0.4, dampingFraction: 0.8), value: shown)
            .accessibilityHidden(true)
        }
        .padding(.horizontal, 20)
        .padding(.top, 8)
        .padding(.bottom, 10)
    }

    private var hero: some View {
        VStack(alignment: .leading, spacing: 12) {
            TagPill(text: tr("Did you know?"), fill: Color.blueTint)
            Text(item.question)
                .font(.slab(32))
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.bottom, 6)
    }

    private var chapters: some View {
        VStack(alignment: .leading, spacing: 12) {
            ForEach(Array(item.answer.prefix(shown).enumerated()), id: \.offset) { index, chapter in
                CuriosityChapterCard(number: index + 1, chapter: chapter)
                    .id("answer\(index)")
                    .transition(.asymmetric(insertion: .opacity.combined(with: .offset(y: 24)), removal: .opacity))
            }
        }
    }

    private var after: some View {
        VStack(alignment: .leading, spacing: 18) {
            if !item.takeaway.isEmpty {
                VStack(alignment: .leading, spacing: 10) {
                    Label(tr("To remember"), systemImage: "lightbulb.fill")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(Color.brandBlue)
                    Text(item.takeaway)
                        .font(.slab(21))
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(18)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
            }
            if let word = item.related {
                relatedWord(word)
            }
            PrimaryButton(title: "Done") { dismiss() }
        }
    }

    private func relatedWord(_ word: Word) -> some View {
        Button {
            Haptics.tap()
            detail = word
            Analytics.track("word_detail_opened", ["lemma": word.text, "source": "curiosity"])
        } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(tr("The word"))
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(Color.muted)
                    Text(word.text)
                        .font(.slab(22))
                    Text(word.meaning)
                        .font(.figtree(15))
                        .foregroundStyle(Color.ink.opacity(0.75))
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 8)
                Image(systemName: "chevron.forward")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Color.muted)
            }
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .card()
            .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(PressStyle())
    }
}

/// One chapter of an answer, numbered.
private struct CuriosityChapterCard: View {
    let number: Int
    let chapter: Curiosity.Chapter

    static func styled(_ source: String) -> AttributedString {
        let options = AttributedString.MarkdownParsingOptions(interpretedSyntax: .inlineOnlyPreservingWhitespace)
        return (try? AttributedString(markdown: source, options: options)) ?? AttributedString(source)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Text(verbatim: "\(number)")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: 28, height: 28)
                    .background(Circle().fill(Color.brandBlue))
                Text(chapter.title)
                    .font(.serif(22))
                    .fixedSize(horizontal: false, vertical: true)
            }
            // The texts mark foreign words and titles in *italics*.
            Text(Self.styled(chapter.text))
                .font(.serif(19, weight: .medium))
                .lineSpacing(4)
                .foregroundStyle(Color.ink.opacity(0.88))
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card()
    }
}
