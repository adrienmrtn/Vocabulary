import SwiftUI
import StoreKit

// Pieces new in 1.1, shared by Explore, History and Settings: the row of
// filters, a lesson in a list, the flashcards of "Test me", and the page that
// asks for a rating.

// MARK: - Filters

/// A row of capsules that narrows a list: one is chosen at a time. It runs to
/// the edges of a page with 20-point margins and scrolls sideways when the
/// names are long.
struct FilterChips<Option: Hashable>: View {
    let options: [Option]
    @Binding var selection: Option
    /// The key of the strings files each option is named by.
    let title: (Option) -> String
    /// A drawing of the kit beside the name, if any.
    var art: (Option) -> String? = { _ in nil }

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(options, id: \.self) { option in
                    chip(option)
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 2)
        }
        .scrollIndicators(.hidden)
        .noTabBarClearance()
        .padding(.horizontal, -20)
    }

    private func chip(_ option: Option) -> some View {
        let on = option == selection
        return Button {
            guard !on else { return }
            Haptics.select()
            withAnimation(.easeInOut(duration: 0.2)) { selection = option }
        } label: {
            HStack(spacing: 6) {
                if let name = art(option) {
                    Image(name)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 22, height: 22)
                        .accessibilityHidden(true)
                }
                Text(tr(title(option)))
                    .font(.figtree(15, .semibold))
                    .lineLimit(1)
            }
            .foregroundStyle(on ? Color.white : Color.ink)
            .padding(.leading, art(option) == nil ? 16 : 10)
            .padding(.trailing, 16)
            .frame(height: 42)
            .background(Capsule().fill(on ? Color.brandBlue : Color.mist))
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
        .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
    }
}

/// What the Explore tab shows: everything, or one kind of content.
enum ExploreFilter: String, CaseIterable, Hashable {
    case words, speeches, quotes, expressions

    /// A key of the strings files.
    var title: String {
        switch self {
        case .words: return "Words"
        case .speeches: return "Speeches"
        case .quotes: return "Quotes"
        case .expressions: return "Expressions"
        }
    }

    var art: String {
        switch self {
        case .words: return Lesson.Kind.word.art
        case .speeches: return Lesson.Kind.speech.art
        case .quotes: return Lesson.Kind.quote.art
        case .expressions: return "obj_bubble"
        }
    }

    /// The kind of lesson listed, for the sections made of lessons.
    var kind: Lesson.Kind? {
        switch self {
        case .words: return .word
        case .speeches: return .speech
        case .quotes: return .quote
        case .expressions: return nil
        }
    }
}

// MARK: - A lesson in a list

/// One lesson in a list: its picture, what it is, its title, and for a word
/// its short meaning. A tick says it was read.
struct LessonRow: View {
    let lesson: Lesson
    /// Given by the list, so the tick shows as soon as the lesson is read.
    var read: Bool? = nil

    var body: some View {
        let read = self.read ?? LessonProgress.read.contains(lesson.id)
        HStack(spacing: 14) {
            LessonCover(name: lesson.cover, compact: true, lesson: lesson)
                .frame(width: 72, height: 72)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                if lesson.kind != .word {
                    Text(lesson.hand)
                        .font(.figtree(13, .medium))
                        .foregroundStyle(Color.muted)
                        .lineLimit(1)
                }
                Text(lesson.title)
                    .font(.serif(lesson.kind == .word ? 21 : 17))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
                if let definition = lesson.definition {
                    Text(definition)
                        .font(.figtree(14))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.leading)
                        .lineLimit(2)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            HStack(spacing: 8) {
                if read { ReadTick() }
                Image(systemName: "chevron.forward")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color.muted)
                    .accessibilityHidden(true)
            }
        }
        .padding(10)
        .padding(.trailing, 6)
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// A lesson as a card in a row that scrolls sideways: its picture on top,
/// who said it and the title under it.
struct LessonCard: View {
    let lesson: Lesson
    var read: Bool? = nil

    var body: some View {
        let read = self.read ?? LessonProgress.read.contains(lesson.id)
        VStack(alignment: .leading, spacing: 8) {
            LessonCover(name: lesson.cover, compact: true, lesson: lesson)
                .frame(width: 180, height: 120)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(alignment: .topLeading) {
                    if read {
                        ReadTick(onPicture: true)
                            .padding(8)
                    }
                }
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(lesson.hand)
                    .font(.figtree(12, .medium))
                    .foregroundStyle(Color.muted)
                    .lineLimit(1)
                Text(lesson.title)
                    .font(.serif(16))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2, reservesSpace: true)
            }
            .padding(.horizontal, 4)
        }
        .frame(width: 180, alignment: .leading)
        .padding(8)
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// The green tick of what was already read: "Read", left of the chevron.
struct ReadTick: View {
    /// Over a picture: on a white pill, so it reads on any photograph.
    var onPicture = false

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 14, weight: .bold))
            Text(tr("Read"))
                .font(.figtree(12, .bold))
                .lineLimit(1)
        }
        .foregroundStyle(Color.readGreen)
        .padding(.horizontal, 8)
        .frame(height: 24)
        .background(Capsule().fill(onPicture ? Color.white : Color.readGreen.opacity(0.12)))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr("Read"))
    }
}

extension Color {
    /// The green of what is done: a lesson read, a word already met.
    static let readGreen = Color(hex: 0x1F9D5C)
}

// MARK: - Test me

/// "Test me", in the history: the words already seen, one card at a time.
/// The word first; a tap shows its meaning; the member says whether they
/// knew it, which the reviews of the games take into account.
struct HistoryFlashcards: View {
    let words: [Word]
    @State private var deck: [Word] = []
    @State private var index = 0
    @State private var revealed = false
    @State private var known = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(spacing: 18) {
            if deck.isEmpty {
                Spacer()
            } else if index >= deck.count {
                finished
            } else {
                counter
                card(deck[index])
                    .id(deck[index].text)
                    .transition(.asymmetric(insertion: .move(edge: .trailing).combined(with: .opacity),
                                            removal: .move(edge: .leading).combined(with: .opacity)))
                Spacer(minLength: 0)
                buttons(deck[index])
            }
        }
        .padding(.horizontal, 20)
        .padding(.top, 8)
        .padding(.bottom, 16)
        // A test needs the whole height: the tab bar steps aside meanwhile.
        .hidesFloatingTabBar()
        .onAppear {
            if deck.isEmpty { start() }
        }
    }

    private func start() {
        deck = words.shuffled()
        index = 0
        known = 0
        revealed = false
        Analytics.track("history_test_started", ["words": words.count])
    }

    private var counter: some View {
        HStack(spacing: 10) {
            Text(verbatim: "\(index + 1)/\(deck.count)")
                .font(.figtree(14, .bold))
                .monospacedDigit()
            GeometryReader { proxy in
                ZStack(alignment: .leading) {
                    Capsule().fill(Color.line)
                    Capsule()
                        .fill(Color.brandBlue)
                        .frame(width: proxy.size.width * CGFloat(index + 1) / CGFloat(max(deck.count, 1)))
                }
            }
            .frame(height: 6)
            .animation(.easeOut(duration: 0.25), value: index)
        }
        .foregroundStyle(Color.ink)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(index + 1) / \(deck.count)")
    }

    private func card(_ word: Word) -> some View {
        Button {
            guard !revealed else { return }
            reveal()
        } label: {
            VStack(spacing: 14) {
                Image(revealed ? "obj_idea" : "obj_lorgnette")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 64)
                    .accessibilityHidden(true)
                Text(word.text)
                    .font(.slab(revealed ? 34 : 44))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                if !word.pronunciation.isEmpty {
                    Text(verbatim: ipaText(word.pronunciation))
                        .font(.figtree(15))
                        .foregroundStyle(Color.muted)
                }
                if revealed {
                    Text(word.definition)
                        .font(.figtree(19, .medium))
                        .foregroundStyle(Color.ink)
                        .multilineTextAlignment(.center)
                        .lineSpacing(3)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 4)
                        .transition(.opacity.combined(with: .offset(y: 8)))
                } else {
                    Text(tr("Tap to see the definition"))
                        .font(.figtree(14, .semibold))
                        .foregroundStyle(Color.brandBlue)
                        .padding(.top, 6)
                }
            }
            .padding(.horizontal, 22)
            .padding(.vertical, 28)
            .frame(maxWidth: .infinity)
            .frame(minHeight: 320)
            .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(revealed ? Color.blueTint : Color.mist))
            .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous)
                .strokeBorder(revealed ? Color.brandBlue.opacity(0.35) : Color.line, lineWidth: 1.5))
            .rotation3DEffect(.degrees(revealed && !reduceMotion ? 360 : 0), axis: (x: 0, y: 1, z: 0))
            .contentShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
        }
        .buttonStyle(PressStyle())
    }

    @ViewBuilder
    private func buttons(_ word: Word) -> some View {
        if revealed {
            HStack(spacing: 10) {
                answer(word, knew: false)
                answer(word, knew: true)
            }
        } else {
            PrimaryButton(title: "Show the definition", haptic: false) { reveal() }
        }
    }

    private func answer(_ word: Word, knew: Bool) -> some View {
        Button {
            if knew { Haptics.success() } else { Haptics.tap() }
            ReviewStore.shared.record(word.text, correct: knew)
            if knew { known += 1 }
            Analytics.track("history_test_answered", ["lemma": word.text, "knew": knew])
            withAnimation(reduceMotion ? .easeInOut(duration: 0.2) : .spring(response: 0.45, dampingFraction: 0.85)) {
                revealed = false
                index += 1
            }
            if index >= deck.count {
                Analytics.track("history_test_finished", ["words": deck.count, "known": known])
            }
        } label: {
            Text(tr(knew ? "I knew it" : "Not yet"))
                .font(.figtree(17, .semibold))
                .foregroundStyle(knew ? Color.white : Color.ink)
                .frame(maxWidth: .infinity)
                .frame(height: 56)
                .background {
                    if knew {
                        PillGround()
                    } else {
                        Capsule().fill(Color.mist)
                    }
                }
                .padding(.bottom, 3)
                .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }

    private func reveal() {
        Haptics.page()
        withAnimation(reduceMotion ? .easeInOut(duration: 0.2) : .spring(response: 0.55, dampingFraction: 0.8)) {
            revealed = true
        }
    }

    private var finished: some View {
        VStack(spacing: 14) {
            Spacer(minLength: 0)
            Image("mascot_cheer")
                .resizable()
                .scaledToFit()
                .frame(height: 200)
                .accessibilityHidden(true)
            Text(tr("Well done!"))
                .font(.serif(30))
                .foregroundStyle(Color.ink)
            Text(tr("You knew %@ of %@ words.", "\(known)", "\(deck.count)"))
                .font(.figtree(17))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
            Spacer(minLength: 0)
            PrimaryButton(title: "Start again") {
                withAnimation(.easeInOut(duration: 0.25)) { start() }
            }
        }
        .frame(maxWidth: .infinity)
    }
}

// MARK: - Rating

/// A page of its own to ask for a rating, opened from Settings: Emma, a word
/// on why it matters to us, and the button that brings Apple's prompt. iOS
/// decides whether the prompt shows; at most three times a year.
struct RateScreen: View {
    @Environment(\.requestReview) private var requestReview

    var body: some View {
        ScrollView {
            VStack(spacing: 18) {
                Image("mascot_zen")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 230)
                    .accessibilityHidden(true)
                    .rise(0.02)
                HStack(spacing: 6) {
                    ForEach(0..<5, id: \.self) { _ in
                        Image(systemName: "star.fill")
                            .font(.system(size: 26))
                            .foregroundStyle(Color.sunYellow)
                    }
                }
                .accessibilityHidden(true)
                .rise(0.06)
                Text(tr("Do you like Bovary?"))
                    .font(.serif(30))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .rise(0.1)
                Text(tr("If you support our project, leave us a little rating. We are a small team of language lovers, and every rating helps other curious minds find Bovary."))
                    .font(.figtree(17))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .lineSpacing(3)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.14)
                PrimaryButton(title: "Rate Bovary") {
                    Analytics.track("rating_prompt_requested", ["screen": "settings_rate"])
                    requestReview()
                }
                .padding(.top, 10)
                .rise(0.18)
            }
            .padding(.horizontal, 24)
            .padding(.top, 20)
            .padding(.bottom, 32)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Rate Bovary"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Haptics.page() }
        .trackScreen("rate")
    }
}
