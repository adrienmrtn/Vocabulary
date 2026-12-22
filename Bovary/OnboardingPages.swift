import StoreKit
import SwiftUI

// The onboarding pages that play an animation of their own. `OnboardingView`
// decides their order; each one calls `next` when it is done.

/// Waits, then runs `body`. Returns false when the page was left meanwhile.
private func pause(_ seconds: Double) async -> Bool {
    do {
        try await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
        return true
    } catch {
        return false
    }
}

/// A sentence of which only the first `shown` words can be seen. The others
/// already hold their place, so nothing moves while it is written out.
private func written(_ words: [String], shown: Int) -> Text {
    words.enumerated().reduce(Text(verbatim: "")) { text, item in
        text + Text(verbatim: item.element + wordGap)
            .foregroundColor(Color.ink.opacity(item.offset < shown ? 1 : 0))
    }
}

/// What goes between two written-out pieces: nothing in Chinese and Japanese.
private var unspaced: Bool { Translations.language == .chinese || Translations.language == .japanese }
private var wordGap: String { unspaced ? "" : " " }

/// The words of a sentence. Chinese and Japanese put no space between words:
/// they are written out two characters at a time. Korean spaces its words.
private func split(_ sentence: String) -> [String] {
    guard unspaced else { return sentence.split(separator: " ").map(String.init) }
    // A piece ends after two characters or at a punctuation mark, so a comma
    // always closes its piece.
    var pieces: [String] = []
    var piece = ""
    for character in sentence where character != " " || !piece.isEmpty {
        piece.append(character)
        if piece.count == 2 || "，、。！？：；,".contains(character) {
            pieces.append(piece)
            piece = ""
        }
    }
    if !piece.isEmpty { pieces.append(piece) }
    return pieces
}

/// The weekly goal: any number of words from 10 to 50, chosen on a slider.
enum WeeklyGoal {
    static let question = "How many words do you want to learn per week?"
    static let range = 10...50
    static let standard = 30

    /// What the member chose, or the standard goal before they have.
    static var current: Int {
        let answer = UserStore.shared.state.onboarding[question]?.first ?? ""
        guard let number = Int(answer.prefix { $0.isNumber }) else { return standard }
        return min(max(number, range.lowerBound), range.upperBound)
    }
}

// MARK: - Welcome

/// The first page: Bovary sets off with her book, the name, the promise, and
/// two ways in: start the onboarding, or log in to an account made before.
struct WelcomePage: View {
    let next: () -> Void
    let login: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 8)
            VStack(spacing: 0) {
                Image("mascot_explore")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 300, height: 288)
                    .rise(0.05)
                Ellipse()
                    .fill(Color.deepTeal.opacity(0.08))
                    .frame(width: 220, height: 16)
                    .padding(.top, -10)
                Text(verbatim: "Bovary")
                    .font(.slab(56, .heavy))
                    .padding(.top, 26)
                    .rise(0.15)
                (Text(tr("Your path")) + Text(verbatim: "\n") + Text(tr("to a richer vocabulary."))
                    .foregroundColor(Color.brandBlue))
                    .font(.figtree(25, .bold))
                    .multilineTextAlignment(.center)
                    .lineSpacing(2)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 14)
                    .rise(0.25)
            }
            Spacer(minLength: 12)
            PrimaryButton(title: "Get started", haptic: false, action: next)
                .rise(0.4)
            Button {
                Haptics.tap()
                login()
            } label: {
                Text(tr("Log in"))
                    .font(.figtree(16, .bold))
                    .foregroundStyle(Color.ink)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
                    .contentShape(Rectangle())
            }
            .padding(.top, 8)
            .rise(0.45)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        // The mint wash reaches the top of the screen, over the empty bar.
        .background {
            LinearGradient(stops: [.init(color: Color(hex: 0xBFFFF9), location: 0),
                                   .init(color: .white, location: 0.78)],
                           startPoint: .top, endPoint: .bottom)
                .padding(.top, -120)
                .ignoresSafeArea()
        }
    }
}

// MARK: - Weekly goal

/// How many words a week: a big handwritten number in a mint disc, with a
/// button on each side and a slider under it.
struct WeeklyGoalPage: View {
    @Binding var weekly: Int
    let next: () -> Void

    private func change(_ step: Int) {
        let number = min(max(weekly + step, WeeklyGoal.range.lowerBound), WeeklyGoal.range.upperBound)
        guard number != weekly else { return }
        Haptics.select()
        weekly = number
    }

    var body: some View {
        OnboardingPage(title: tr(WeeklyGoal.question), subtitle: tr("Even ten words a week add up."),
                       cta: "Continue", next: next) {
            VStack(spacing: 0) {
                HStack(spacing: 22) {
                    stepper("minus", label: "Fewer words") { change(-5) }
                    VStack(spacing: 0) {
                        Text(verbatim: "\(weekly)")
                            .font(.hand(92))
                            .foregroundStyle(Color.brandBlue)
                            .monospacedDigit()
                            .contentTransition(.numericText(value: Double(weekly)))
                            .animation(.snappy(duration: 0.18), value: weekly)
                        Text(tr("words\na week").replacingOccurrences(of: "\n", with: " "))
                            .font(.figtree(16, .bold))
                            .foregroundStyle(Color.deepTeal)
                            .multilineTextAlignment(.center)
                            .padding(.top, -10)
                    }
                    .frame(width: 190, height: 190)
                    .background(Circle().fill(Color.blueTint))
                    stepper("plus", label: "More words") { change(5) }
                }
                .padding(.top, 18)
                GoalSlider(value: $weekly, range: WeeklyGoal.range)
                    .padding(.horizontal, 14)
                    .padding(.top, 44)
                HStack {
                    Text(verbatim: "\(WeeklyGoal.range.lowerBound) · \(tr("relaxed"))")
                    Spacer()
                    Text(verbatim: "\(WeeklyGoal.range.upperBound) · \(tr("intense"))")
                }
                .font(.figtree(14))
                .foregroundStyle(Color.muted)
                .padding(.horizontal, 4)
                .padding(.top, 14)
                .accessibilityHidden(true)
            }
            .rise(0.15)
        }
    }

    private func stepper(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 20, weight: .bold))
                .foregroundStyle(Color.deepTeal)
                .frame(width: 52, height: 52)
                .background(Circle().fill(Color.white))
                .overlay(Circle().strokeBorder(Color.line, lineWidth: 2))
                .contentShape(Circle())
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(tr(label))
    }
}

/// A slider for whole numbers: a teal bar and a white knob ringed in deep
/// teal. The knob follows the finger; the value is the nearest number, with a
/// tick each time it changes.
private struct GoalSlider: View {
    @Binding var value: Int
    let range: ClosedRange<Int>

    @State private var dragging = false
    private let knob: CGFloat = 28

    private var fraction: CGFloat {
        CGFloat(value - range.lowerBound) / CGFloat(max(range.upperBound - range.lowerBound, 1))
    }

    var body: some View {
        GeometryReader { proxy in
            let width = max(proxy.size.width, 1)
            ZStack(alignment: .leading) {
                Capsule().fill(Color.line).frame(height: 10)
                Capsule().fill(Color.brandBlue).frame(width: max(10, width * fraction), height: 10)
                Circle()
                    .fill(Color.white)
                    .overlay(Circle().strokeBorder(Color.deepTeal, lineWidth: 3))
                    .frame(width: knob, height: knob)
                    .scaleEffect(dragging ? 1.15 : 1)
                    .offset(x: width * fraction - knob / 2)
            }
            .frame(height: knob)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { drag in
                        dragging = true
                        let spot = min(max(drag.location.x / width, 0), 1)
                        let span = CGFloat(range.upperBound - range.lowerBound)
                        let number = range.lowerBound + Int((spot * span).rounded())
                        if number != value {
                            value = number
                            Haptics.select()
                        }
                    }
                    .onEnded { _ in dragging = false }
            )
            .animation(.interactiveSpring(response: 0.2, dampingFraction: 0.85), value: value)
            .animation(.spring(response: 0.25, dampingFraction: 0.7), value: dragging)
        }
        .frame(height: 28)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement()
        .accessibilityLabel(tr(WeeklyGoal.question))
        .accessibilityValue("\(value)")
        .accessibilityAdjustableAction { direction in
            let step = direction == .increment ? 5 : -5
            value = min(max(value + step, range.lowerBound), range.upperBound)
        }
    }
}

// MARK: - Bovary says hello

/// Right after the name: Bovary, in a mint disc, greets the member by it in
/// handwriting, then says, one word at a time, what she is here for. A tap
/// finishes the writing at once.
struct HelloPage: View {
    let next: () -> Void

    private let name = UserStore.shared.state.displayName.trimmingCharacters(in: .whitespaces)
    private let words = split(tr("Every day, a few new words to speak better and understand your language."))

    private var greeting: String {
        name.isEmpty ? tr("Delighted!") : tr("Delighted, %@.", name)
    }

    var body: some View {
        OnboardingPage(cta: "Let's get acquainted", next: next) {
            VStack(spacing: 0) {
                MascotDisc(pose: "cheer", size: 240)
                    .padding(.top, 26)
                HandText(text: greeting, size: 50)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.6)
                    .padding(.top, 34)
                    .rise(0.2)
                Text(tr("I'm Bovary."))
                    .font(.slab(26))
                    .padding(.top, 8)
                    .rise(0.3)
                Text(words.joined(separator: wordGap))
                    .font(.figtree(16))
                    .lineSpacing(4)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: 300)
                    .padding(.top, 14)
                    .rise(0.35)
            }
            .frame(maxWidth: .infinity)
        }
    }
}

// MARK: - A year of words

/// Turns the weekly goal into a line through time: today, a week, a month,
/// six months, then the year in pink handwriting. The stops light up one
/// after the other, and Bovary looks on.
struct YearPage: View {
    let next: () -> Void
    @State private var phase = 0

    private let weekly = WeeklyGoal.current

    private var total: Int { weekly * 52 }
    private var month: Int { Int((Double(total) / 12).rounded()) }
    private var perDay: String {
        let daily = Double(weekly) / 7
        return daily < 2 ? tr("more than one new word") : tr("about %@ new words", "\(Int(daily.rounded()))")
    }

    private var stops: [(label: String, value: Int)] {
        [("Today", 0), ("This week", weekly), ("In a month", month), ("In six months", weekly * 26), ("In a year", total)]
    }

    var body: some View {
        OnboardingPage(title: tr("With me, in a year..."), subtitle: tr("At your own pace, never forced."),
                       cta: "Continue", next: next) {
            VStack(spacing: 10) {
                ZStack(alignment: .topTrailing) {
                    VStack(alignment: .leading, spacing: 0) {
                        ForEach(stops.indices, id: \.self) { index in
                            stop(index)
                                .reveal(phase > index)
                        }
                    }
                    .padding(.leading, 6)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    Mascot(size: 96, pose: "explore")
                        .padding(.top, 70)
                        .padding(.trailing, -4)
                }
                Text(tr("That's %@ every day, with your goal of %@ words a week.", "\(perDay)", "\(weekly)"))
                    .font(.figtree(15))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .lineSpacing(2)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 8)
                    .reveal(phase > stops.count)
            }
        }
        .task {
            for step in 1...(stops.count + 1) {
                guard await pause(step == 1 ? 0.4 : 0.35) else { return }
                withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                    phase = step
                }
                if step == stops.count { Haptics.success() } else { Haptics.tap() }
            }
        }
    }

    private func stop(_ index: Int) -> some View {
        let last = index == stops.count - 1
        let item = stops[index]
        return HStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(last ? Color.accentPink : (index == 0 ? Color.blueTint : Color.brandBlue))
                    .frame(width: last ? 56 : 46, height: last ? 56 : 46)
                    .overlay {
                        if last {
                            Circle().strokeBorder(Color(hex: 0xFFE6F2), lineWidth: 6)
                                .frame(width: 68, height: 68)
                        }
                    }
                Image(systemName: last ? "star.fill" : "checkmark")
                    .font(.system(size: last ? 22 : 17, weight: .heavy))
                    .foregroundStyle(index == 0 ? Color.deepTeal : .white)
            }
            .frame(width: 46)
            VStack(alignment: .leading, spacing: 0) {
                Text(tr(item.label))
                    .font(.figtree(14, .bold))
                    .foregroundStyle(Color.muted)
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text(item.value.formatted(.number.locale(Translations.locale)))
                        .font(last ? Font.hand(52) : Font.slab(24, .heavy))
                        .foregroundStyle(last ? Color.accentPink : Color.ink)
                        .monospacedDigit()
                    Text(tr("words"))
                        .font(.figtree(15, .medium))
                        .foregroundStyle(Color.muted)
                }
            }
            Spacer(minLength: 0)
        }
        .frame(height: last ? 96 : 74)
        .background(alignment: .leading) {
            if !last {
                // The line down to the next stop.
                Rectangle()
                    .fill(Color.brandBlue)
                    .frame(width: 4)
                    .offset(x: 21, y: 37)
            }
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: - The word of the day, page by page

/// What a day with Bovary holds, shown on today's featured word, as pages of a
/// ruled notebook: the word, its story, a quotation from a book when there is
/// one, and how it is used. Tabs at the top say where the member is.
struct DailyPage: View {
    let next: () -> Void
    @State private var index = 0

    private let word = Catalog.featured

    private enum Card {
        case word, story, quote, use
    }

    private var cards: [Card] {
        var list: [Card] = [.word]
        if !word.origin.isEmpty { list.append(.story) }
        if let quote = word.quote, !quote.isEmpty { list.append(.quote) }
        list.append(.use)
        return list
    }

    private func title(_ card: Card) -> String {
        switch card {
        case .word: return "Here is your word of the day."
        case .story: return "And the story it tells."
        case .quote: return "In the words of great authors."
        case .use: return "And how to make it yours."
        }
    }

    private func tab(_ card: Card) -> String {
        switch card {
        case .word: return "Word"
        case .story: return "Story"
        case .quote: return "Quote"
        case .use: return "Use"
        }
    }

    private var cta: String {
        if index == cards.count - 1 { return "All that, every day?" }
        return index == 0 ? "And that's not all" : "What else?"
    }

    var body: some View {
        let cards = self.cards
        return OnboardingPage(title: tr(title(cards[index])), cta: cta, next: advance) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 6) {
                    ForEach(cards.indices, id: \.self) { item in
                        Text(tr(tab(cards[item])))
                            .font(.figtree(14, .bold))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                            .foregroundStyle(item == index ? Color.white : (item < index ? Color.deepTeal : Color.muted))
                            .frame(maxWidth: .infinity)
                            .frame(height: 34)
                            .background(Capsule().fill(item == index ? Color.brandBlue
                                                       : (item < index ? Color.blueTint : Color.mist)))
                    }
                }
                .accessibilityHidden(true)
                face(cards[index])
                    .id(index)
                    .transition(.asymmetric(insertion: .opacity.combined(with: .offset(x: 30)),
                                            removal: .opacity.combined(with: .offset(x: -30))))
                    .padding(.leading, 30)
                    .padding(.top, 34)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .background(alignment: .topLeading) { NotebookPaper().ignoresSafeArea(edges: .bottom) }
    }

    private func advance() {
        guard index + 1 < cards.count else {
            next()
            return
        }
        Haptics.page()
        withAnimation(.spring(response: 0.5, dampingFraction: 0.85)) {
            index += 1
        }
    }

    @ViewBuilder
    private func face(_ card: Card) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            switch card {
            case .word:
                HStack {
                    Spacer()
                    HandText(text: tr("new!"), size: 26, color: .accentPink)
                        .rotationEffect(.degrees(-6))
                        .padding(.trailing, 20)
                }
                .padding(.bottom, -6)
                Text(word.text)
                    .font(.slab(52, .heavy))
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                WavyLine()
                    .stroke(Color.brandBlue, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    .frame(width: 230, height: 12)
                // No pronunciation and no speaker in the onboarding demo.
                Text(word.partOfSpeech)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                .font(.figtree(17))
                .foregroundStyle(Color.muted)
                .padding(.top, 6)
                Text(word.meaning)
                    .font(.figtree(24))
                    .lineSpacing(6)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 30)
            case .story:
                if let roots = WordRoots.featured(word) {
                    WordRootsView(roots: roots)
                        .padding(.top, 6)
                } else {
                    HandText(text: tr("Where it comes from…"), size: 28)
                    Text(word.text)
                        .font(.slab(30, .heavy))
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .padding(.top, 8)
                }
                Text(word.origin)
                    .font(.figtree(17))
                    .foregroundStyle(Color.muted)
                    .lineSpacing(7)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 26)
            case .quote:
                Text(verbatim: "“")
                    .font(.hand(120))
                    .foregroundStyle(Color.accentPink)
                    .frame(height: 60, alignment: .top)
                    .padding(.top, 10)
                Text(word.quote ?? "")
                    .font(.hand(31))
                    .lineSpacing(2)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 6)
                if let source = word.quoteSource, !source.isEmpty {
                    HStack(spacing: 10) {
                        Image(systemName: "book.closed")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundStyle(Color.deepTeal)
                            .frame(width: 40, height: 40)
                            .background(Circle().fill(Color.blueTint))
                        Text(source)
                            .font(.figtree(15, .bold))
                            .lineLimit(2)
                    }
                    .padding(.top, 22)
                }
            case .use:
                Text(highlighted(word.example))
                    .font(.figtree(22))
                    .lineSpacing(6)
                    .fixedSize(horizontal: false, vertical: true)
                if !word.synonyms.isEmpty {
                    HandText(text: tr("Same idea, other words:"), size: 26)
                        .padding(.top, 30)
                    SynonymChips(items: Array(word.synonyms.prefix(4)))
                        .padding(.top, 10)
                }
            }
        }
        .foregroundStyle(Color.ink)
    }

    /// The example, with the word itself on a pink highlighter stroke.
    private func highlighted(_ sentence: String) -> AttributedString {
        var text = AttributedString(sentence)
        if let range = text.range(of: word.text, options: .caseInsensitive) {
            text[range].backgroundColor = Color(hex: 0xFFC2DF)
            text[range].font = .figtree(22, .bold)
        }
        return text
    }
}

/// The featured word taken apart: its roots, each with what it meant, and
/// what they make together. Written for the word each language features,
/// from the origin in its catalogue; the others keep the plain story.
private struct WordRoots {
    let from: String
    let parts: [(text: String, gloss: String?)]
    let result: (text: String, gloss: String?)

    static func featured(_ word: Word) -> WordRoots? {
        guard let entry = table[Translations.language.base], entry.lemma == word.text else { return nil }
        return entry.roots
    }

    private static let table: [String: (lemma: String, roots: WordRoots)] = [
        "en": ("mercurial", WordRoots(from: "From Latin…",
                                      parts: [("Mercurius", "the god Mercury"), ("-alis", "of")],
                                      result: ("mercurialis", "of the god Mercury"))),
        "fr": ("acariâtre", WordRoots(from: "Du nom d'un saint…",
                                      parts: [("saint Acaire", "évêque de Noyon")],
                                      result: ("acariâtre", "on l'invoquait contre la folie"))),
        "es": ("efímero", WordRoots(from: "Del griego…", parts: [("epí", "sobre"), ("hēméra", "día")],
                                    result: ("ephḗmeros", "de un solo día"))),
        "it": ("effimero", WordRoots(from: "Dal greco…", parts: [("epí", "sopra"), ("hēméra", "giorno")],
                                     result: ("ephḗmeros", "che dura un giorno"))),
        "pt-BR": ("efêmero", WordRoots(from: "Do grego…", parts: [("epi", "sobre"), ("hêmera", "dia")],
                                       result: ("ephêmeros", "que dura um dia"))),
        "el": ("εφήμερος", WordRoots(from: "Από τα αρχαία…", parts: [("ἐπί", "πάνω"), ("ἡμέρα", "μέρα")],
                                      result: ("ἐφήμερος", "που διαρκεί μία μέρα"))),
        "da": ("vemod", WordRoots(from: "Fra middelnedertysk…", parts: [("we", "smerte"), ("mod", "sind")],
                                  result: ("wemod", nil))),
        "nb": ("vemod", WordRoots(from: "Fra middelnedertysk…", parts: [("wē", "smerte, ve"), ("mōt", "sinn")],
                                  result: ("wēmōt", nil))),
        "nl": ("weemoed", WordRoots(from: "Uit twee woorden…", parts: [("wee", "pijn, smart"), ("moed", "gemoed")],
                                    result: ("weemoed", nil))),
        "pt-PT": ("desassossego", WordRoots(from: "De…", parts: [("des-", nil), ("sossego", "de sossegar")],
                                            result: ("desassossego", nil))),
        "cs": ("pomíjivý", WordRoots(from: "Od slovesa…", parts: [("po-", nil), ("míjet", "minout")],
                                     result: ("pomíjet", "co přejde a zmizí"))),
        "ru": ("мимолётный", WordRoots(from: "Из двух слов…", parts: [("мимо", nil), ("лететь", nil)],
                                       result: ("мимолётный", "пролетающий мимо"))),
        "ja": ("儚い", WordRoots(from: "語源…", parts: [("はか", "目当て"), ("無い", nil)],
                                result: ("儚い", nil)))
    ]
}

private struct WordRootsView: View {
    let roots: WordRoots

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HandText(text: roots.from, size: 26)
            HStack(alignment: .top, spacing: 8) {
                ForEach(roots.parts.indices, id: \.self) { index in
                    if index > 0 {
                        Text(verbatim: "+")
                            .font(.slab(28, .heavy))
                            .padding(.top, 8)
                    }
                    piece(roots.parts[index].text, gloss: roots.parts[index].gloss, fill: .brandBlue)
                }
            }
            .padding(.top, 14)
            HStack(alignment: .top, spacing: 10) {
                Text(verbatim: "=")
                    .font(.slab(28, .heavy))
                    .padding(.top, 8)
                piece(roots.result.text, gloss: roots.result.gloss, fill: .violet)
            }
            .padding(.top, 14)
        }
        .environment(\.layoutDirection, .leftToRight)
    }

    private func piece(_ text: String, gloss: String?, fill: Color) -> some View {
        VStack(spacing: 6) {
            Text(text)
                .font(.slab(20))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
                .foregroundStyle(.white)
                .padding(.vertical, 12)
                .padding(.horizontal, 14)
                .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(fill))
                .background(RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(Color.black.opacity(0.15)).offset(y: 4))
            if let gloss {
                HandText(text: gloss, size: 22, color: .accentPink)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }
}

/// Synonyms as outlined chips, wrapping onto new lines.
private struct SynonymChips: View {
    let items: [String]

    var body: some View {
        CenteredWordFlow(spacing: 10, lineSpacing: 10) {
            ForEach(items, id: \.self) { item in
                Text(item)
                    .font(.slab(17))
                    .foregroundStyle(Color.deepTeal)
                    .lineLimit(1)
                    .padding(.horizontal, 14)
                    .frame(height: 44)
                    .background(RoundedRectangle(cornerRadius: 14).fill(Color.white))
                    .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(Color.brandBlue, lineWidth: 2))
            }
        }
    }
}

/// A ruled page: pale teal lines and a pink margin.
private struct NotebookPaper: View {
    var body: some View {
        Canvas { context, size in
            var y: CGFloat = 150
            while y < size.height {
                context.fill(Path(CGRect(x: 0, y: y, width: size.width, height: 2)), with: .color(Color(hex: 0xDCEBFF)))
                y += 35
            }
            context.fill(Path(CGRect(x: 40, y: 0, width: 2, height: size.height)), with: .color(Color(hex: 0xFFC2DF)))
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// A wavy underline, drawn under the word of the day.
private struct WavyLine: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        let step: CGFloat = 20
        path.move(to: CGPoint(x: rect.minX, y: rect.midY + 3))
        var x = rect.minX
        var up = true
        while x < rect.maxX {
            let end = min(x + step, rect.maxX)
            path.addQuadCurve(to: CGPoint(x: end, y: rect.midY + 3),
                              control: CGPoint(x: (x + end) / 2, y: up ? rect.minY : rect.maxY))
            up.toggle()
            x = end
        }
        return path
    }
}

// MARK: - A few minutes a day

/// Two curves drawn side by side: a few minutes a day with Bovary, and no
/// routine at all. The picture carries no figure; it shows a direction.
struct GrowthPage: View {
    let next: () -> Void
    @State private var drawn: CGFloat = 0
    @State private var listed = false

    private let gains = ["your vocabulary", "the way you write", "your conversations"]
    private let orange = Color(hex: 0xFF8A1F)

    var body: some View {
        OnboardingPage(title: tr("A few minutes a day change everything."), mascot: 64,
                       cta: "Continue", next: next) {
            VStack(spacing: 12) {
                chart
                    .rise(0.15)
                gainsCard
                    .reveal(listed)
            }
        }
        .task {
            guard await pause(0.7) else { return }
            withAnimation(.easeInOut(duration: 1.5)) {
                drawn = 1
            }
            guard await pause(1.4) else { return }
            Haptics.success()
            withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                listed = true
            }
        }
    }

    private var chart: some View {
        VStack(spacing: 12) {
            ZStack {
                VStack(spacing: 0) {
                    ForEach(0..<3, id: \.self) { _ in
                        Rectangle().fill(Color.line).frame(height: 1)
                        Spacer(minLength: 0)
                    }
                    Rectangle().fill(Color.line).frame(height: 1.5)
                }
                GrowthCurve(end: 0.08, closed: true)
                    .fill(LinearGradient(colors: [Color.brandBlue.opacity(0.2), Color.brandBlue.opacity(0)],
                                         startPoint: .top, endPoint: .bottom))
                    .opacity(Double(drawn))
                GrowthCurve(end: 0.76)
                    .trim(from: 0, to: drawn)
                    .stroke(orange, style: StrokeStyle(lineWidth: 3, lineCap: .round, dash: [7, 7]))
                GrowthCurve(end: 0.08)
                    .trim(from: 0, to: drawn)
                    .stroke(Color.brandBlue, style: StrokeStyle(lineWidth: 4, lineCap: .round))
            }
            .frame(height: 150)
            // Time runs from left to right in every language.
            .environment(\.layoutDirection, .leftToRight)
            .accessibilityHidden(true)
            HStack {
                Text(tr("Today"))
                    .foregroundStyle(Color.muted)
                Spacer()
                Text(tr("3 months"))
                    .fontWeight(.semibold)
            }
            .font(.system(size: 14))
            .environment(\.layoutDirection, .leftToRight)
            HStack(spacing: 18) {
                legend(Color.brandBlue, "With Bovary", dashed: false)
                legend(orange, "Without a routine", dashed: true)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity)
        .card(radius: 24)
    }

    private func legend(_ color: Color, _ text: String, dashed: Bool) -> some View {
        HStack(spacing: 8) {
            HStack(spacing: 3) {
                ForEach(0..<(dashed ? 3 : 1), id: \.self) { _ in
                    Capsule()
                        .fill(color)
                        .frame(width: dashed ? 6 : 24, height: 3.5)
                }
            }
            .frame(width: 24)
            Text(tr(text))
                .font(.system(size: 14))
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
    }

    private var gainsCard: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(tr("With Bovary, you sharpen"))
                .font(.slab(20))
                .padding(.bottom, 8)
            ForEach(gains.indices, id: \.self) { index in
                HStack {
                    Text(tr(gains[index]))
                        .font(.system(size: 17))
                    Spacer(minLength: 8)
                    Image(systemName: "arrow.up.right")
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(Color.brandBlue)
                }
                .padding(.vertical, 9)
                if index < gains.count - 1 {
                    Rectangle().fill(Color.line).frame(height: 1)
                }
            }
        }
        .padding(.horizontal, 18)
        .padding(.top, 16)
        .padding(.bottom, 6)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.blueTint))
    }
}

/// A curve that leaves the bottom left corner and reaches the right edge at
/// `end`, a share of the height counted from the top. `closed` adds the area under it.
private struct GrowthCurve: Shape {
    let end: CGFloat
    var closed = false

    func path(in rect: CGRect) -> Path {
        let start: CGFloat = 0.94
        var path = Path()
        path.move(to: CGPoint(x: rect.minX, y: rect.minY + rect.height * start))
        path.addCurve(
            to: CGPoint(x: rect.maxX, y: rect.minY + rect.height * end),
            control1: CGPoint(x: rect.minX + rect.width * 0.4, y: rect.minY + rect.height * (start - 0.04)),
            control2: CGPoint(x: rect.minX + rect.width * 0.7,
                              y: rect.minY + rect.height * (end + (start - end) * 0.25))
        )
        if closed {
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
            path.closeSubpath()
        }
        return path
    }
}

// MARK: - Widgets

struct WidgetPage: View {
    let next: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 26) {
                    PageHeader(title: tr("Your word of the day, without even opening the app"),
                               subtitle: tr("You can also add the words on your Lock Screen, so you don't forget to become smarter!"))
                    HomeScreenArt(word: Catalog.featured)
                        .modifier(Pop(delay: 0.1))
                        .frame(maxWidth: .infinity)
                        .accessibilityHidden(true)
                }
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, OnboardingLayout.top)
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            VStack(spacing: 0) {
                PrimaryButton(title: "Add the widget", haptic: false) {
                    Analytics.track("widget_intent", ["choice": "add"])
                    next()
                }
                Button {
                    Analytics.track("widget_intent", ["choice": "not_now"])
                    next()
                } label: {
                    Text(tr("Not now"))
                        .font(.figtree(16, .bold))
                        .foregroundStyle(Color.deepTeal)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .contentShape(Rectangle())
                }
            }
            .padding(.horizontal, OnboardingLayout.side)
            .padding(.top, 8)
            .padding(.bottom, OnboardingLayout.bottom - 6)
        }
    }
}

/// A phone's Home Screen on a mint wash: the word-of-the-day widget beside
/// four apps, and two rows of apps under it.
private struct HomeScreenArt: View {
    let word: Word

    private let small: [UInt32] = [0xF9C74F, 0x90BE6D, 0x577590, 0xF3722C]
    private let rows: [UInt32] = [0xF9C74F, 0x90BE6D, 0x577590, 0xF3722C, 0x43AA8B, 0xF94144, 0x277DA1, 0xF8961E]

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack(alignment: .top, spacing: 10) {
                VStack(alignment: .leading, spacing: 0) {
                    Text(tr("WORD OF THE DAY"))
                        .font(.figtree(9, .bold))
                        .scriptTracking(0.8)
                        .opacity(0.8)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                    Text(word.text)
                        .font(.slab(16, .heavy))
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .padding(.top, 8)
                    Text(word.meaning)
                        .font(.figtree(9))
                        .lineLimit(3)
                        .opacity(0.9)
                        .padding(.top, 4)
                    Spacer(minLength: 0)
                }
                .foregroundStyle(.white)
                .padding(14)
                .frame(width: 108, height: 108, alignment: .topLeading)
                .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.brandBlue))
                .shadow(color: .black.opacity(0.18), radius: 10, y: 8)
                LazyVGrid(columns: Array(repeating: GridItem(.fixed(48), spacing: 10), count: 2), spacing: 10) {
                    ForEach(small.indices, id: \.self) { index in
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .fill(Color(hex: small[index]))
                            .frame(width: 48, height: 48)
                    }
                }
                .frame(width: 106)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.fixed(46), spacing: 13), count: 4), spacing: 13) {
                ForEach(rows.indices, id: \.self) { index in
                    RoundedRectangle(cornerRadius: 11, style: .continuous)
                        .fill(Color(hex: rows[index]))
                        .frame(width: 46, height: 46)
                }
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 18)
        .frame(width: 264, height: 364, alignment: .top)
        .background(LinearGradient(colors: [Color(hex: 0xDCEBFF), Color(hex: 0x8FD9CF)],
                                   startPoint: .top, endPoint: .bottom))
        .clipShape(RoundedRectangle(cornerRadius: 34, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 40, style: .continuous)
            .strokeBorder(Color.ink, lineWidth: 8)
            .padding(-8))
        .padding(8)
        .environment(\.layoutDirection, .leftToRight)
    }
}

/// The widget's colour: the widget, large, on a mint panel, and the eight
/// colours in a row, each with its name.
struct OnboardingWidgetColor: View {
    @AppStorage(WidgetSettings.colorKey, store: WidgetSettings.defaults) private var color = 0
    private let word = Catalog.featured

    var body: some View {
        let style = WidgetSettings.colors[min(max(color, 0), WidgetSettings.colors.count - 1)]
        VStack(spacing: 28) {
            VStack(alignment: .leading, spacing: 0) {
                Text(tr("WORD OF THE DAY"))
                    .font(.figtree(10, .bold))
                    .scriptTracking(0.8)
                    .opacity(0.8)
                Text(word.text)
                    .font(.slab(28, .heavy))
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .padding(.top, 8)
                Text(word.meaning)
                    .font(.figtree(16))
                    .lineLimit(4)
                    .opacity(0.9)
                    .padding(.top, 4)
                Spacer(minLength: 0)
            }
            .foregroundStyle(style.text)
            .padding(14)
            .frame(width: 190, height: 190, alignment: .topLeading)
            .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(style.background))
            .shadow(color: .black.opacity(0.18), radius: 10, y: 8)
            .animation(.easeInOut(duration: 0.25), value: color)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 30)
            .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.blueTint))
            .accessibilityHidden(true)
            HStack(spacing: 0) {
                ForEach(WidgetSettings.colors.indices, id: \.self) { index in
                    let on = index == color
                    Button {
                        Haptics.select()
                        Analytics.track("widget_color_changed", ["color": WidgetSettings.colors[index].name])
                        color = index
                        WidgetSettings.reload()
                    } label: {
                        VStack(spacing: 6) {
                            Circle()
                                .fill(WidgetSettings.colors[index].background)
                                .frame(width: 38, height: 38)
                                .overlay(Circle().strokeBorder(on ? Color.white : Color.line, lineWidth: on ? 3 : 1))
                                .background(Circle().stroke(Color.brandBlue, lineWidth: on ? 6 : 0))
                            Text(tr(WidgetSettings.colors[index].name))
                                .font(.figtree(11, on ? .bold : .medium))
                                .foregroundStyle(on ? Color.ink : Color.muted)
                                .lineLimit(1)
                                .minimumScaleFactor(0.7)
                        }
                        .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(PressStyle())
                    .accessibilityLabel(tr(WidgetSettings.colors[index].name))
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
        }
    }
}

/// The themes as six small word cards, three by two, each with its name.
struct OnboardingThemeCards: View {
    @AppStorage("theme") private var theme = 0
    private let word = Catalog.featured
    private let columns = Array(repeating: GridItem(.flexible(), spacing: 12), count: 3)

    var body: some View {
        LazyVGrid(columns: columns, spacing: 16) {
            ForEach(AppTheme.all.indices, id: \.self) { index in
                let item = AppTheme.all[index]
                let on = index == theme
                Button {
                    Haptics.select()
                    Analytics.track("theme_changed", ["theme": index, "before": theme])
                    withAnimation(.spring(response: 0.35, dampingFraction: 0.7)) { theme = index }
                    Backend.shared.scheduleSync()
                } label: {
                    VStack(spacing: 6) {
                        VStack(alignment: .leading, spacing: 0) {
                            Text(tr("WORD OF THE DAY"))
                                .font(.figtree(8, .bold))
                                .scriptTracking(0.6)
                                .opacity(0.7)
                                .lineLimit(1)
                                .minimumScaleFactor(0.6)
                            Spacer(minLength: 0)
                            Text(word.text)
                                .font(.slab(17, .heavy))
                                .lineLimit(1)
                                .minimumScaleFactor(0.5)
                            Text(word.meaning)
                                .font(.figtree(10))
                                .lineLimit(2)
                                .opacity(0.85)
                                .padding(.top, 3)
                        }
                        .foregroundStyle(item.text)
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .frame(height: 150)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(item.ground))
                        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .strokeBorder(on ? Color.white : Color.line, lineWidth: on ? 3 : 1))
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .stroke(Color.brandBlue, lineWidth: on ? 6 : 0))
                        Text(tr(item.name))
                            .font(.figtree(14, on ? .bold : .medium))
                            .foregroundStyle(on ? Color.ink : Color.muted)
                    }
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr(item.name))
                .accessibilityAddTraits(on ? .isSelected : [])
                .rise(0.06 + Double(index) * 0.04)
            }
        }
        .environment(\.layoutDirection, .leftToRight)
    }
}

// MARK: - Loading

/// A short wait between the questions and the profile. Nothing is computed
/// here: the bar fills on a timer and names three steps, then a button appears.
struct LoadingPage: View {
    let next: () -> Void
    @State private var progress = 0.0
    @State private var done = 0
    @State private var ready = false

    private let steps = ["Reading your answers", "Measuring your vocabulary", "Choosing your first words",
                         "Picking speeches and quotes for you", "Planning your words of the day"]
    /// The drawing beside each step, from the kit.
    private let icons = ["obj_letter", "obj_magnifier", "obj_openbook", "obj_bubble", "obj_idea"]

    var body: some View {
        VStack(spacing: 0) {
            Text(tr(ready ? "Your program is ready" : "Building your program"))
                .font(.slab(24))
                .multilineTextAlignment(.center)
                .contentTransition(.opacity)
                .padding(.top, 30)
                .rise(0.1)
            // A teal ring fills around Bovary, who meditates on a mint disc.
            ZStack {
                Circle().stroke(Color.line, lineWidth: 14)
                Circle()
                    .trim(from: 0, to: progress)
                    .stroke(Color.brandBlue, style: StrokeStyle(lineWidth: 14, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                Circle()
                    .fill(Color.blueTint)
                    .padding(14)
                VStack(spacing: 0) {
                    Mascot(size: 104, pose: ready ? "cheer" : "think")
                        .id(ready)
                    Text(verbatim: "\(Int(progress * 100))%")
                        .font(.hand(40))
                        .foregroundStyle(Color.brandBlue)
                        .monospacedDigit()
                        .contentTransition(.numericText())
                        .padding(.top, -8)
                }
            }
            .frame(width: 230, height: 230)
            .padding(.top, 28)
            .accessibilityElement()
            .accessibilityLabel(tr("Progress"))
            .accessibilityValue("\(Int(progress * 100)) %")
            VStack(alignment: .leading, spacing: 0) {
                ForEach(steps.indices, id: \.self) { index in
                    HStack(spacing: 12) {
                        ZStack {
                            if index < done {
                                Circle().fill(Color.brandBlue)
                                Image(systemName: "checkmark")
                                    .font(.system(size: 12, weight: .heavy))
                                    .foregroundStyle(.white)
                            } else if index == done {
                                Circle().stroke(Color.line, lineWidth: 3)
                                Circle()
                                    .trim(from: 0, to: 0.7)
                                    .stroke(Color.brandBlue, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                                    .rotationEffect(.degrees(Double(Int(progress * 40)) * 36))
                            } else {
                                Circle().stroke(Color.line, lineWidth: 3)
                            }
                        }
                        .frame(width: 26, height: 26)
                        Image(icons[index])
                            .resizable()
                            .scaledToFit()
                            .frame(width: 28, height: 28)
                            .opacity(index <= done ? 1 : 0.35)
                            .accessibilityHidden(true)
                        Text(tr(steps[index]))
                            .font(.figtree(16))
                            .foregroundStyle(index < done ? Color.ink : Color.muted)
                            .lineLimit(2)
                            .minimumScaleFactor(0.85)
                    }
                    .frame(height: 42)
                }
            }
            .padding(.top, 24)
            .padding(.horizontal, 6)
            Spacer(minLength: 12)
            PrimaryButton(title: "See my program", enabled: ready, haptic: false, action: next)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .task {
            // 50 small steps over about five seconds, with a tick as each line completes.
            for tick in 1...50 {
                guard await pause(0.1) else { return }
                withAnimation(.easeOut(duration: 0.2)) {
                    progress = Double(tick) / 50
                }
                let finished = tick * steps.count / 50
                if finished != done {
                    withAnimation(.spring(response: 0.4, dampingFraction: 0.6)) {
                        done = finished
                    }
                    Haptics.tap()
                }
            }
            guard await pause(0.4) else { return }
            Haptics.success()
            withAnimation(.spring(response: 0.5, dampingFraction: 0.75)) {
                ready = true
            }
        }
    }
}

// MARK: - Words through the day

/// Where the daily words are planned. A row of marks stands for the day: one
/// mark per word, between the two hours chosen. The marks light up one after
/// the other, and each one drops the notification the member would get then.
struct RemindersPage: View {
    let next: () -> Void
    @AppStorage("remindersPerDay") private var perDay = 10
    @AppStorage("reminderStart") private var startMinutes = 9 * 60
    @AppStorage("reminderEnd") private var endMinutes = 22 * 60
    @State private var step = 0

    private let words = Catalog.showcase

    var body: some View {
        OnboardingPage(title: tr("Get words throughout the day"), subtitle: tr("Only words, never ads."),
                       mascot: 60, cta: "Allow and Save",
                       footnote: tr("You can change this anytime."),
                       secondary: "Don't enable",
                       secondaryAction: {
                           Analytics.track("onboarding_notifications_declined", [:])
                           next()
                       },
                       next: { Notifications.requestPermission(then: next) }) {
            VStack(spacing: 20) {
                banner
                settings
                    .rise(0.2)
            }
        }
        .task {
            // In silence: there are controls to set on this page.
            while await pause(1.7) {
                withAnimation(.spring(response: 0.5, dampingFraction: 0.78)) {
                    step += 1
                }
            }
        }
    }

    /// One notification at a time, on a teal panel with words written behind it.
    private var banner: some View {
        let word = words[step % max(words.count, 1)]
        return ZStack {
            HStack(alignment: .top, spacing: 12) {
                Image("mascot_zen")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 32, height: 32)
                    .frame(width: 38, height: 38)
                    .background(RoundedRectangle(cornerRadius: 9, style: .continuous).fill(Color.brandBlue))
                VStack(alignment: .leading, spacing: 2) {
                    HStack {
                        Text(verbatim: "Bovary")
                            .font(.figtree(13, .bold))
                            .foregroundStyle(Color.ink)
                        Spacer(minLength: 8)
                        Text(tr("now"))
                            .font(.figtree(13))
                            .foregroundStyle(Color.muted)
                    }
                    Text(word.text)
                        .font(.figtree(15, .bold))
                        .lineLimit(1)
                    Text(word.meaning)
                        .font(.figtree(14))
                        .foregroundStyle(Color(hex: 0x3E4549))
                        .lineLimit(2)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(0.92)))
            .id(step)
            .transition(.asymmetric(insertion: .move(edge: .top).combined(with: .opacity),
                                    removal: .opacity.combined(with: .scale(scale: 0.96))))
        }
        .frame(height: 96)
        .padding(.horizontal, 16)
        .padding(.top, 18)
        .padding(.bottom, 16)
        .background {
            ZStack(alignment: .topLeading) {
                Color.brandBlue
                ForEach(Array(["lucid", "serene", "novel", "brisk"].enumerated()), id: \.offset) { item in
                    let spots: [(CGFloat, CGFloat, Double)] = [(-6, -4, -10), (230, 6, 8), (150, 104, -6), (-10, 102, 6)]
                    Text(verbatim: item.element)
                        .font(.hand(34))
                        .foregroundStyle(Color.white.opacity(0.12))
                        .rotationEffect(.degrees(spots[item.offset].2))
                        .offset(x: spots[item.offset].0, y: spots[item.offset].1)
                }
            }
            .environment(\.layoutDirection, .leftToRight)
        }
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .accessibilityHidden(true)
    }

    /// How many, from when, until when: three lines, with rules between them.
    private var settings: some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                Text(tr("How many"))
                    .font(.figtree(17, .bold))
                Spacer(minLength: 8)
                stepButton("minus", label: "Fewer") {
                    perDay = max(1, perDay - 1)
                }
                (Text(verbatim: "\(perDay)").font(.hand(38)).foregroundColor(Color.brandBlue)
                 + Text(verbatim: " ") + Text(tr("a day")).font(.figtree(14)).foregroundColor(Color.muted))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .monospacedDigit()
                    .frame(minWidth: 84)
                    .contentTransition(.numericText(value: Double(perDay)))
                stepButton("plus", label: "More") {
                    perDay = min(30, perDay + 1)
                }
            }
            .frame(height: 60)
            Rectangle().fill(Color.mist).frame(height: 1)
            DatePicker(tr("Start at"), selection: time($startMinutes), displayedComponents: .hourAndMinute)
                .frame(height: 52)
            Rectangle().fill(Color.mist).frame(height: 1)
            DatePicker(tr("End at"), selection: time($endMinutes), displayedComponents: .hourAndMinute)
                .frame(height: 52)
        }
        .font(.figtree(17))
        .foregroundStyle(Color.ink)
    }

    private func stepButton(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button {
            Haptics.select()
            withAnimation(.snappy(duration: 0.2)) {
                action()
            }
        } label: {
            Image(systemName: symbol)
                .font(.system(size: 15, weight: .bold))
                .foregroundStyle(Color.ink)
                .frame(width: 44, height: 44)
                .background(Circle().fill(Color.white))
                .overlay(Circle().strokeBorder(Color.line, lineWidth: 2))
                .contentShape(Circle())
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(tr(label))
    }

    /// A time of day kept as minutes since midnight.
    private func time(_ minutes: Binding<Int>) -> Binding<Date> {
        Binding<Date>(
            get: {
                Calendar.current.date(bySettingHour: minutes.wrappedValue / 60 % 24,
                                      minute: minutes.wrappedValue % 60, second: 0, of: Date()) ?? Date()
            },
            set: { date in
                let parts = Calendar.current.dateComponents([.hour, .minute], from: date)
                minutes.wrappedValue = (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
            }
        )
    }
}

// MARK: - Profile

/// What the answers add up to, as a program: the pace, the level, the topics,
/// the first week day by day, and the first words.
struct ProfilePage: View {
    let next: () -> Void
    @State private var phase = 0

    private let answers = UserStore.shared.state.onboarding
    private let name = UserStore.shared.state.displayName
    private let character = UserDefaults.standard.integer(forKey: "iconCharacter")
    private let background = UserDefaults.standard.integer(forKey: "iconBackground")

    private static let levels = ["Beginner", "Intermediate", "Advanced"]

    /// Words ticked in the three tests, out of 18. Harder words weigh more.
    private var known: (count: Int, score: Int) {
        var count = 0
        var score = 0
        for (weight, title) in ["Beginner words", "Intermediate words", "Advanced words"].enumerated() {
            let ticked = (answers[title] ?? []).filter { $0 != "None of these" }.count
            count += ticked
            score += ticked * (weight + 1)
        }
        return (count, score)
    }

    /// 0 beginner, 1 intermediate, 2 advanced. The score runs from 0 to 36.
    private var level: Int {
        known.score < 10 ? 0 : (known.score < 22 ? 1 : 2)
    }

    /// Where a score puts the member on the bar, from 0.04 to 0.96: about the
    /// share of readers who score less. The steps come from the answers of the
    /// first 106 members (Supabase, December 2026): median 14, 90th percentile
    /// 21. Dividing by 36 left everyone in the left half, as the rare words of
    /// the third round are rarely known. The same steps as TestResult on Android.
    static func barPosition(score: Int) -> Double {
        let steps: [(score: Int, fraction: Double)] = [(0, 0.04), (6, 0.12), (8, 0.25), (14, 0.5), (18, 0.75),
                                                       (21, 0.88), (30, 0.96)]
        guard score > steps[0].score else { return steps[0].fraction }
        for i in 1..<steps.count where score <= steps[i].score {
            let low = steps[i - 1], high = steps[i]
            return low.fraction + (high.fraction - low.fraction) * Double(score - low.score)
                / Double(high.score - low.score)
        }
        return steps[steps.count - 1].fraction
    }

    private let weekly = WeeklyGoal.current

    private var topics: [String] { answers["Which topics are you interested in?"] ?? [] }
    private var focus: [String] { answers["Where does your vocabulary feel weakest?"] ?? [] }

    /// Three words of the member's level, as a taste of what comes first.
    private var firstWords: [Word] {
        let match = Catalog.feed.filter { $0.level == level + 1 }
        return Array((match.isEmpty ? Catalog.feed : match).prefix(3))
    }

    /// The first week, day by day: what each day brings.
    private static let week: [(icon: String, title: String, detail: String)] = [
        ("obj_openbook", "Your first word lesson", "A word, its meaning, its story"),
        ("obj_bubble", "A great speech", "Who spoke, and the words that carried the crowd"),
        ("obj_quill", "A famous quotation, explained", "Who said it, and why it lasted"),
        ("obj_idea", "Your first game", "Play with the words you've met"),
        ("obj_books", "Words from your topics", "Chosen from what you like"),
        ("obj_magnifier", "Test yourself", "The words of the week, on cards"),
        ("obj_trophy", "One week in a row", "Your first streak, and your first badge")
    ]

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 18) {
                    header
                        .rise(0.05)
                    planCard.reveal(phase >= 1)
                    hero.reveal(phase >= 1)
                    if !topics.isEmpty || !focus.isEmpty {
                        focusCard.reveal(phase >= 2)
                    }
                    weekCard.reveal(phase >= 3)
                    wordsCard.reveal(phase >= 3)
                }
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, OnboardingLayout.top)
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: "Continue", action: next)
                .background(Color.white)
        }
        .task {
            // Kept, so the feed can start with words of this level.
            UserStore.shared.setOnboarding(FeedFilter.levelAnswer, answers: ["\(level + 1)"])
            for step in 1...3 {
                guard await pause(step == 1 ? 0.4 : 0.4) else { return }
                withAnimation(.spring(response: 0.6, dampingFraction: 0.8)) {
                    phase = step
                }
                Haptics.tap()
            }
        }
    }

    /// Bovary, pleased, and the title by the member's name.
    private var header: some View {
        VStack(spacing: 10) {
            Mascot(size: 110, pose: "cheer")
            Text(name.isEmpty ? tr("Your program is ready!") : tr("Your program is ready, %@!", name))
                .font(.slab(28))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            Text(tr("Built from your answers and your test. You can change it anytime."))
                .font(.figtree(16))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity)
    }

    /// Three figures side by side: the pace, the level, the year.
    private var planCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            sectionTitle("Your plan")
            HStack(spacing: 10) {
                metric(icon: "obj_flame", value: "\(weekly)", label: tr("words a week"))
                metric(icon: "obj_trophy", value: tr(Self.levels[level]), label: tr("your level"))
                metric(icon: "obj_books", value: "+\(weekly * 52)", label: tr("words in a year"))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func metric(icon: String, value: String, label: String) -> some View {
        VStack(spacing: 6) {
            Image(icon)
                .resizable()
                .scaledToFit()
                .frame(height: 34)
                .accessibilityHidden(true)
            Text(value)
                .font(.figtree(19, .bold))
                .foregroundStyle(Color.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(label)
                .font(.figtree(12))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .minimumScaleFactor(0.85)
        }
        .padding(.vertical, 14)
        .padding(.horizontal, 6)
        .frame(maxWidth: .infinity)
        .frame(minHeight: 124, alignment: .top)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
        .accessibilityElement(children: .combine)
    }

    /// What the member will read about, and where they want the right word.
    private var focusCard: some View {
        VStack(alignment: .leading, spacing: 14) {
            if !topics.isEmpty {
                topicRow
            }
            if !focus.isEmpty {
                VStack(alignment: .leading, spacing: 10) {
                    sectionTitle("Where you'll improve")
                    CenteredWordFlow(spacing: 8, lineSpacing: 8, leading: true) {
                        ForEach(focus, id: \.self) { place in
                            Text(tr(place))
                                .font(.figtree(14, .medium))
                                .foregroundStyle(Color.ink)
                                .lineLimit(1)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(Capsule().fill(Color.mist))
                        }
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// The first week as a timeline: a dot and a line, one day per row.
    private var weekCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            sectionTitle("Your first week")
            VStack(spacing: 0) {
                ForEach(Self.week.indices, id: \.self) { day in
                    let item = Self.week[day]
                    HStack(alignment: .top, spacing: 12) {
                        Text(verbatim: "\(day + 1)")
                            .font(.figtree(13, .bold))
                            .foregroundStyle(day == 0 ? Color.white : Color.brandBlue)
                            .frame(width: 28, height: 28)
                            .background(Circle().fill(day == 0 ? Color.brandBlue : Color.blueTint))
                        VStack(alignment: .leading, spacing: 2) {
                            Text(day == 0 ? tr("Today") : tr("Day %@", "\(day + 1)"))
                                .font(.figtree(12, .bold))
                                .foregroundStyle(Color.brandBlue)
                            Text(tr(item.title))
                                .font(.figtree(16, .bold))
                                .foregroundStyle(Color.ink)
                                .fixedSize(horizontal: false, vertical: true)
                            Text(tr(item.detail))
                                .font(.figtree(13))
                                .foregroundStyle(Color.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(.bottom, 14)
                        Spacer(minLength: 0)
                        Image(item.icon)
                            .resizable()
                            .scaledToFit()
                            .frame(width: 34, height: 34)
                            .accessibilityHidden(true)
                    }
                    .background(alignment: .topLeading) {
                        // The line down to the next day.
                        if day < Self.week.count - 1 {
                            Rectangle()
                                .fill(Color.blueTint)
                                .frame(width: 3)
                                .padding(.top, 28)
                                .padding(.leading, 12.5)
                        }
                    }
                }
            }
            .padding(16)
            .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white)
                .shadow(color: Color.blueDark.opacity(0.10), radius: 14, y: 6))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// The word profile: the name, and where the test puts the member on a
    /// bar that runs from mint to deep teal.
    private var hero: some View {
        // In place from the start: the knob does not travel as the page arrives.
        let fraction = Self.barPosition(score: known.score)
        return VStack(alignment: .leading, spacing: 0) {
            Text(tr("YOUR LEVEL"))
                .font(.figtree(12, .bold))
                .scriptTracking(0.8)
                .foregroundStyle(Color.brandBlue)
            HStack(alignment: .firstTextBaseline) {
                Text(name.isEmpty ? tr("Your profile") : name)
                    .font(.slab(26))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Spacer(minLength: 8)
            }
            .padding(.top, 2)
            GeometryReader { proxy in
                ZStack(alignment: .leading) {
                    Capsule()
                        .fill(LinearGradient(colors: [Color.blueTint, Color.brandBlue, Color.deepTeal],
                                             startPoint: .leading, endPoint: .trailing))
                        .frame(height: 10)
                    Circle()
                        .fill(Color.white)
                        .overlay(Circle().strokeBorder(Color.deepTeal, lineWidth: 3))
                        .frame(width: 24, height: 24)
                        .offset(x: proxy.size.width * fraction - 12)
                        .transaction { $0.animation = nil }
                }
                .frame(height: 24)
            }
            .frame(height: 24)
            .environment(\.layoutDirection, .leftToRight)
            .padding(.top, 16)
            HStack {
                Text(tr("Beginner"))
                Spacer(minLength: 8)
                Text(tr("Advanced"))
            }
            .font(.figtree(13))
            .foregroundStyle(Color.muted)
            .padding(.top, 8)
            Text(tr("%@ of %@ test words known", "\(known.count)", "\(WordTest.cards.count)"))
                .font(.figtree(15, .medium))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 8)
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.white)
            .shadow(color: Color.blueDark.opacity(0.12), radius: 18, y: 8))
    }

    private var topicRow: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle("What you'll read about")
            CenteredWordFlow(spacing: 8, lineSpacing: 8, leading: true) {
                ForEach(topics, id: \.self) { topic in
                    HStack(spacing: 8) {
                        FitImage(name: Topic.all.first { $0.name == topic }?.art ?? "iso_society")
                            .colorMultiply(Color.blueTint)
                            .frame(width: 28, height: 28)
                        Text(tr(topic))
                            .font(.figtree(14, .medium))
                            .foregroundStyle(Color.deepTeal)
                            .lineLimit(1)
                    }
                    .padding(.leading, 4)
                    .padding(.trailing, 12)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(Color.blueTint))
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var wordsCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            sectionTitle("Your first words")
            VStack(spacing: 0) {
                ForEach(firstWords) { word in
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 1) {
                            Text(word.text)
                                .font(.slab(18))
                                .lineLimit(1)
                            Text(word.meaning)
                                .font(.figtree(13))
                                .foregroundStyle(Color.muted)
                                .lineLimit(1)
                        }
                        Spacer(minLength: 0)
                        levelTag(word.level)
                    }
                    .padding(.vertical, 10)
                    .overlay(alignment: .top) { Rectangle().fill(Color.mist).frame(height: 1) }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// The word's level on a small tag: mint, violet or pink.
    private func levelTag(_ value: Int) -> some View {
        let look: (name: String, ground: UInt32, ink: UInt32) = switch value {
        case ...1: ("Beginner", 0xEAF2FF, 0x015559)
        case 2: ("Intermediate", 0xEFEBFF, 0x7761F4)
        default: ("Advanced", 0xFFE6F2, 0xD6247F)
        }
        return Text(tr(look.name))
            .font(.figtree(12, .bold))
            .foregroundStyle(Color(hex: look.ink))
            .lineLimit(1)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(Capsule().fill(Color(hex: look.ground)))
    }

    private func sectionTitle(_ text: String) -> some View {
        Text(tr(text).uppercased(with: Translations.locale))
            .font(.figtree(13, .bold))
            .scriptTracking(0.6)
            .foregroundStyle(Color.muted)
    }
}

/// The upper half of a circle, drawn from the left up to `fraction` of its length.
private struct DialArc: Shape {
    var fraction: Double

    var animatableData: Double {
        get { fraction }
        set { fraction = newValue }
    }

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let radius = min(rect.width / 2, rect.height) - 8
        path.addArc(center: CGPoint(x: rect.midX, y: rect.maxY - 8), radius: radius,
                    startAngle: .degrees(180), endAngle: .degrees(180 + 180 * min(max(fraction, 0), 1)),
                    clockwise: false)
        return path
    }
}

// MARK: - Why words matter

/// What a richer vocabulary brings: a title, then five benefits, all written
/// out one word at a time. A tap finishes the writing at once.
struct BenefitsPage: View {
    let next: () -> Void
    @State private var shown = 0
    @State private var finished = false

    private let title = split(tr("With Bovary, you'll"))
    /// How many words of the title are written by hand: up to its last comma.
    /// The rest, "you'll", is set in the title face on its own line.
    private var handCount: Int {
        guard let last = title.lastIndex(where: { $0.hasSuffix(",") || $0.hasSuffix("،") || $0.hasSuffix("、") || $0.hasSuffix("，") }),
              last < title.count - 1 else { return title.count }
        return last + 1
    }
    private let benefits: [(symbol: String, words: [String])] = [
        ("star", split(tr("Think more clearly"))),
        ("globe", split(tr("Understand your culture better"))),
        ("heart", split(tr("Put your emotions into words"))),
        ("person", split(tr("Feel more confident in conversations"))),
        ("quote.opening", split(tr("Speak more eloquently")))
    ]

    /// How many words come before a given benefit.
    private func start(_ index: Int) -> Int {
        benefits.prefix(index).reduce(title.count) { $0 + $1.words.count }
    }

    private var total: Int { start(benefits.count) }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // "With Bovary," in handwriting, then "you'll" under it.
            VStack(alignment: .leading, spacing: 0) {
                title.prefix(handCount).enumerated().reduce(Text(verbatim: "")) { text, item in
                    text + Text(verbatim: item.element + wordGap)
                        .foregroundColor(Color.brandBlue.opacity(item.offset < shown ? 1 : 0))
                }
                .font(.hand(46))
                if handCount < title.count {
                    title.dropFirst(handCount).enumerated().reduce(Text(verbatim: "")) { text, item in
                        text + Text(verbatim: item.element + wordGap)
                            .foregroundColor(Color.ink.opacity(item.offset + handCount < shown ? 1 : 0))
                    }
                    .font(.slab(27))
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, 26)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(title.joined(separator: wordGap))
            VStack(spacing: 10) {
                ForEach(benefits.indices, id: \.self) { index in
                    let tinted = index.isMultiple(of: 2)
                    HStack(spacing: 14) {
                        Image(systemName: benefits[index].symbol)
                            .font(.system(size: 16, weight: .medium))
                            .foregroundStyle(Color.brandBlue)
                            .frame(width: 40, height: 40)
                            .background(Circle().fill(Color.white))
                            .overlay(Circle().strokeBorder(tinted ? Color.clear : Color.blueTint, lineWidth: 1.5))
                        written(benefits[index].words, shown: shown - start(index))
                            .font(.figtree(17, .medium))
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .accessibilityLabel(benefits[index].words.joined(separator: wordGap))
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .frame(minHeight: 62)
                    .background(RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .fill(tinted ? Color.blueTint : Color.mist))
                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .strokeBorder(Color.blueTint, lineWidth: 2))
                    .reveal(shown > start(index))
                }
            }
            .padding(.top, 24)
            Spacer(minLength: 12)
            PrimaryButton(title: "Continue", enabled: finished, haptic: false, action: next)
                .reveal(finished)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .onTapGesture {
            guard !finished else { return }
            withAnimation(.easeOut(duration: 0.3)) {
                shown = total
                finished = true
            }
        }
        .task {
            guard await pause(0.5) else { return }
            for index in 0..<total where !finished {
                withAnimation(.spring(response: 0.4, dampingFraction: 0.8)) {
                    shown = index + 1
                }
                // One tick as each line begins, not one per word.
                if index + 1 == title.count || benefits.indices.contains(where: { start($0) == index }) {
                    Haptics.select()
                }
                guard await pause(0.14) else { return }
            }
            guard await pause(0.3) else { return }
            if !finished { Haptics.success() }
            withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                finished = true
            }
        }
    }
}

/// Why Bovary exists, on two white pages: a sentence in Roboto Slab, then an
/// answer in teal handwriting, underlined. The second page shows the novel
/// Bovary is named after. The first sentence arrives, then the handwriting.
struct ManifestoPage: View {
    let next: () -> Void
    @State private var phase = 0
    @Environment(\.requestReview) private var requestReview
    /// Whether the onboarding already asked for a rating.
    @AppStorage("reviewOnboardingAsked") private var reviewAsked = false

    private let lead: Bool
    private let statement: String
    private let answer: String

    init(part: Int, next: @escaping () -> Void) {
        self.next = next
        lead = part == 0
        if lead {
            // One sentence in the translations: cut after its first full stop.
            let text = tr("Vocabulary is the most useful thing you can learn, and the simplest. Yet hardly anyone works on it.")
            let cut = text.range(of: ". ") ?? text.range(of: "。")
            if let cut {
                statement = String(text[..<cut.upperBound]).trimmingCharacters(in: .whitespaces)
                answer = String(text[cut.upperBound...]).trimmingCharacters(in: .whitespaces)
            } else {
                statement = text
                answer = ""
            }
        } else {
            statement = tr("That's why we built Bovary, named after one of the most iconic novels of all time.")
            answer = tr("We want you to fall for your language again, like a game.")
        }
    }

    /// "Bovary" on a pink highlighter stroke.
    private var marked: AttributedString {
        var text = AttributedString(statement)
        if let range = text.range(of: "Bovary") {
            text[range].backgroundColor = Color(hex: 0xFFC2DF)
        }
        return text
    }

    /// The conviction, with "most useful" on pink and "simplest" on mint,
    /// as each language says them.
    private var conviction: AttributedString {
        var text = AttributedString(statement)
        guard let marks = Self.marks[Translations.language.base] else { return text }
        if let range = text.range(of: marks.useful) { text[range].backgroundColor = Color(hex: 0xFFC2DF) }
        if let range = text.range(of: marks.simple) { text[range].backgroundColor = Color(hex: 0xCFF5EF) }
        return text
    }

    private static let marks: [String: (useful: String, simple: String)] = [
        "en": ("most useful", "simplest"), "ar": ("أنفع", "أبسطه"), "cs": ("nejužitečnější", "nejsnazší"),
        "da": ("mest nyttige", "enkleste"), "de": ("Nützlichste", "Einfachste"), "el": ("πιο χρήσιμο", "πιο απλό"),
        "es": ("más útil", "más sencillo"), "fi": ("hyödyllisin", "helpoin"), "fr": ("plus utile", "plus simple"),
        "he": ("הכי שימושי", "הכי פשוט"), "hr": ("najkorisnije", "najjednostavnije"),
        "lv": ("visnoderīgākais", "visvienkāršākais"), "et": ("kõige kasulikum", "kõige lihtsam"),
        "lt": ("naudingiausia", "paprasčiausia"), "bg": ("най-полезното", "най-лесното"),
        "hu": ("leghasznosabb", "legegyszerűbb"), "it": ("più utile", "più semplice"), "ja": ("役に立ち", "シンプル"),
        "nb": ("nyttigste", "enkleste"), "nl": ("nuttigste", "makkelijkste"), "pl": ("najprzydatniejsza", "najprostsza"),
        "pt-BR": ("mais útil", "mais simples"), "pt-PT": ("mais útil", "mais simples"),
        "ro": ("cel mai util", "cel mai simplu"), "ru": ("самое полезное", "самое простое"),
        "sk": ("najužitočnejšie", "najľahšie"), "sl": ("najbolj uporabna", "najpreprostejša"),
        "sv": ("mest användbara", "enklaste"), "tr": ("en faydalı", "en basit"),
        "zh-Hans": ("最有用", "最简单"), "ko": ("가장 유용하고", "가장 쉬운")
    ]

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Spacer(minLength: 12)
            if lead {
                Text(conviction)
                    .font(.slab(33, .heavy))
                    .lineSpacing(8)
                    .fixedSize(horizontal: false, vertical: true)
                    .reveal(phase >= 1)
            } else {
                HStack(alignment: .center, spacing: 18) {
                    NovelCover()
                    Text(marked)
                        .font(.slab(22))
                        .lineSpacing(5)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .reveal(phase >= 1)
            }
            if !answer.isEmpty {
                VStack(alignment: .leading, spacing: 2) {
                    HandText(text: answer, size: lead ? 40 : 38)
                    if lead {
                        WavyUnderline()
                            .stroke(Color.brandBlue, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                            .frame(width: 250, height: 14)
                    }
                }
                .padding(.top, lead ? 30 : 40)
                .reveal(phase >= 2)
            }
            Spacer(minLength: 12)
            PrimaryButton(title: "Continue", enabled: phase >= 2, haptic: false, action: next)
                .reveal(phase >= 2)
        }
        // Bovary peeks in at the corner, over the space under the text.
        .overlay(alignment: .bottomTrailing) {
            if lead {
                Mascot(size: 80, pose: "peek")
                    .padding(.trailing, 14)
                    .padding(.bottom, 84)
            }
        }
        .padding(.horizontal, OnboardingLayout.side + 4)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .onTapGesture {
            guard phase < 2 else { return }
            withAnimation(.easeOut(duration: 0.3)) { phase = 2 }
        }
        .task {
            guard await pause(0.4) else { return }
            withAnimation(.spring(response: 0.55, dampingFraction: 0.85)) { phase = max(phase, 1) }
            Haptics.select()
            guard await pause(1.2) else { return }
            if phase < 2 { Haptics.success() }
            withAnimation(.spring(response: 0.55, dampingFraction: 0.85)) { phase = 2 }
            // The page that says why Bovary was made: the moment to ask for a rating, once.
            // Never in the screenshots CI takes.
            guard lead, !reviewAsked, UserDefaults.standard.string(forKey: "screenshotScreen") == nil,
                  await pause(0.8) else { return }
            reviewAsked = true
            Analytics.track("rating_prompt_requested", ["screen": "onboarding", "stage": 0])
            requestReview()
        }
    }
}

/// The cover of the novel, slightly tilted: deep teal, with a pink rule.
private struct NovelCover: View {
    var body: some View {
        VStack(spacing: 0) {
            Rectangle().fill(Color(hex: 0xFFD3EA)).frame(width: 70, height: 2)
            Text(verbatim: "Madame Bovary")
                .font(.slab(19, .heavy))
                .multilineTextAlignment(.center)
                .padding(.top, 18)
            Text(verbatim: "Gustave Flaubert")
                .font(.figtree(11))
                .opacity(0.85)
                .padding(.top, 8)
            Spacer(minLength: 0)
            Text(verbatim: "1857")
                .font(.hand(20))
                .foregroundStyle(Color(hex: 0xFFD3EA))
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 12)
        .padding(.vertical, 16)
        .frame(width: 130, height: 190)
        .background(
            UnevenRoundedRectangle(topLeadingRadius: 6, bottomLeadingRadius: 6,
                                   bottomTrailingRadius: 14, topTrailingRadius: 14)
                .fill(Color.deepTeal)
                .overlay(alignment: .leading) {
                    Rectangle().fill(Color.blueDark).frame(width: 6)
                }
                .clipShape(UnevenRoundedRectangle(topLeadingRadius: 6, bottomLeadingRadius: 6,
                                                  bottomTrailingRadius: 14, topTrailingRadius: 14))
        )
        .shadow(color: .black.opacity(0.25), radius: 12, y: 12)
        .rotationEffect(.degrees(-5))
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityLabel(Text(verbatim: "Madame Bovary, Gustave Flaubert, 1857"))
    }
}

/// A loose hand-drawn underline.
private struct WavyUnderline: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.minX + 3, y: rect.minY + rect.height * 0.65))
        path.addCurve(to: CGPoint(x: rect.maxX - 3, y: rect.minY + rect.height * 0.35),
                      control1: CGPoint(x: rect.minX + rect.width * 0.23, y: rect.minY),
                      control2: CGPoint(x: rect.minX + rect.width * 0.54, y: rect.maxY))
        return path
    }
}

// MARK: - Other languages

/// Bovary teaches every language of the app: "hello" in six of them, in
/// handwriting, on tilted tiles. The language being learned comes first, in teal.
struct LanguagesPage: View {
    let next: () -> Void

    private static let hello: [AppLanguage: String] = [
        .english: "hello", .french: "bonjour", .spanish: "hola", .spanishLatAm: "hola", .italian: "ciao", .german: "hallo",
        .portugueseBrazil: "olá", .portuguesePortugal: "olá", .dutch: "hallo", .swedish: "hej",
        .danish: "hej", .norwegian: "hei", .finnish: "hei", .polish: "cześć", .czech: "ahoj",
        .slovak: "ahoj", .slovenian: "živjo", .croatian: "bok", .hungarian: "szia", .romanian: "salut",
        .estonian: "tere", .latvian: "sveiki", .lithuanian: "labas", .bulgarian: "здравей",
        .greek: "γεια", .russian: "привет", .turkish: "merhaba", .arabic: "مرحبا", .hebrew: "שלום",
        .japanese: "こんにちは", .chinese: "你好", .korean: "안녕하세요"
    ]

    /// The language being learned, then five others.
    private var shown: [AppLanguage] {
        let current = Translations.language
        let others: [AppLanguage] = [.english, .spanish, .italian, .german, .french, .portugueseBrazil]
        return Array(([current] + others.filter { $0 != current }).prefix(6))
    }

    private let tilts: [Double] = [-3, 2, -2, 3, -1, 2]
    private let columns = [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)]

    var body: some View {
        OnboardingPage(title: tr("I can teach you the languages you're learning, too."),
                       subtitle: tr("English, Spanish, Italian, German… Switch anytime in your settings."),
                       cta: "Continue", next: next) {
            LazyVGrid(columns: columns, spacing: 14) {
                ForEach(Array(shown.enumerated()), id: \.element) { item in
                    let first = item.offset == 0
                    VStack(spacing: 2) {
                        Text(verbatim: Self.hello[item.element] ?? "hello")
                            .font(.hand(36))
                            .lineLimit(1)
                            .minimumScaleFactor(0.6)
                        Text(verbatim: item.element.name)
                            .font(.figtree(13, .bold))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .foregroundStyle(first ? Color.white : Color.deepTeal)
                    .padding(.horizontal, 8)
                    .frame(maxWidth: .infinity)
                    .frame(height: 104)
                    .background(RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .fill(first ? Color.brandBlue : Color.blueTint))
                    .rotationEffect(.degrees(tilts[item.offset % tilts.count]))
                    .modifier(Pop(delay: 0.25 + Double(item.offset) * 0.06))
                }
            }
            .padding(.top, 6)
            // The same order of tiles in every language.
            .environment(\.layoutDirection, .leftToRight)
        }
    }
}

// MARK: - Language

/// The second page: which language the member wants to enrich. Choosing one
/// switches the catalogue and the interface straight away.
struct LanguagePage: View {
    let next: () -> Void
    @ObservedObject private var store = LanguageStore.shared

    var body: some View {
        VStack(spacing: 0) {
            // The title and the line under it each keep a fixed place, outside the
            // list: a new language changes their length, and nothing else moves.
            Text(tr("Which language do you want to enrich?"))
                .font(.serif(28))
                .multilineTextAlignment(.center)
                .lineLimit(3)
                .minimumScaleFactor(0.6)
                .frame(maxWidth: .infinity)
                .frame(height: 100)
                .padding(.horizontal, 12)
                .padding(.top, 4)
                .animation(.easeInOut(duration: 0.2), value: store.language)
            Text(tr("Your words and the app will be in this language."))
                .font(.system(size: 15))
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .minimumScaleFactor(0.7)
                .frame(maxWidth: .infinity)
                .frame(height: 40, alignment: .top)
                .padding(.horizontal, 12)
                .padding(.bottom, 12)
            ScrollViewReader { reader in
                ScrollView {
                    VStack(spacing: 10) {
                        ForEach(AppLanguage.allCases) { language in
                            row(language)
                                .id(language)
                        }
                    }
                    .padding(.vertical, 2)
                }
                .scrollIndicators(.hidden)
                .onAppear {
                    // The language already chosen may be far down the list.
                    reader.scrollTo(store.language, anchor: .center)
                }
            }
            .rise(0.1)
            PrimaryButton(title: "Continue", haptic: false, action: next)
                .padding(.top, 8)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        // Arabic and Hebrew would mirror the page under the finger.
        .environment(\.layoutDirection, .leftToRight)
    }

    private func row(_ language: AppLanguage) -> some View {
        let on = store.language == language
        return Button {
            Haptics.select()
            store.choose(language)
        } label: {
            ChoicePill(text: language.name, emoji: language.flag, image: language.flagImage, fill: on ? Color.blueTint : Color.mist,
                       stroke: on ? Color.brandBlue : Color.clear, strokeWidth: on ? 2 : 1.5) {
                ChoiceMark(on: on)
            }
        }
    }
}

// MARK: - What the member will learn

/// "You'll learn words": a tilted wall of the pictures the lessons open
/// with, each with its word, fading into the page.
struct LearnWordsPage: View {
    let next: () -> Void

    /// The word lessons whose picture ships with the app.
    private let lessons: [Lesson] = LearnWordsPage.picks

    /// Nine word lessons, those whose picture is already at hand first.
    /// Fetched when the onboarding opens, so the wall is there on arrival.
    static var picks: [Lesson] {
        let words = LessonCatalog.all.filter { $0.kind == .word }
        let ready = words.filter { LessonPictures.ready($0.cover) != nil }
        let rest = words.filter { LessonPictures.ready($0.cover) == nil }
        return Array((ready + rest).prefix(9))
    }

    var body: some View {
        OnboardingPage(cta: "Continue", next: next) {
            VStack(spacing: 10) {
                wall
                    .frame(height: 400)
                    .padding(.horizontal, -OnboardingLayout.side)
                    .padding(.top, -OnboardingLayout.top)
                    .accessibilityHidden(true)
                Text(tr("You'll learn words that widen your vocabulary"))
                    .font(.slab(28))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.1)
                Text(tr("Every word has its story, told in pictures."))
                    .font(.figtree(16))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.15)
            }
            .frame(maxWidth: .infinity)
        }
    }

    private var wall: some View {
        let heights: [CGFloat] = [170, 150, 190]
        let shifts: [CGFloat] = [0, -50, 20]
        return GeometryReader { proxy in
            HStack(alignment: .top, spacing: 10) {
                ForEach(0..<3, id: \.self) { column in
                    VStack(spacing: 10) {
                        ForEach(0..<3, id: \.self) { row in
                            let index = column * 3 + row
                            if index < lessons.count {
                                tile(lessons[index], height: heights[(index + column) % 3])
                            }
                        }
                    }
                    .offset(y: shifts[column])
                }
            }
            .frame(width: proxy.size.width + 80)
            .rotationEffect(.degrees(-8))
            .offset(x: -40, y: -40)
        }
        .overlay(alignment: .bottom) {
            LinearGradient(colors: [.white.opacity(0), .white], startPoint: .top, endPoint: .bottom)
                .frame(height: 130)
        }
        .clipped()
    }

    private func tile(_ lesson: Lesson, height: CGFloat) -> some View {
        Color.mist
            .overlay(LessonPicture(name: lesson.cover, fill: true))
            .clipped()
            .frame(maxWidth: .infinity)
            .frame(height: height)
            .overlay(alignment: .bottomLeading) {
                Text(lesson.title)
                    .font(.figtree(13, .semibold))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(Color.white))
                    .padding(8)
            }
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// "You'll learn speeches": Martin Luther King in front of a yellow sun on
/// the blue sky, then two sentences that stayed.
struct LearnSpeechesPage: View {
    let next: () -> Void

    var body: some View {
        OnboardingPage(bleed: true, cta: "Continue", next: next) {
            VStack(spacing: 12) {
                sky
                    .frame(height: 330)
                    .padding(.horizontal, -OnboardingLayout.side)
                    .padding(.top, -OnboardingLayout.top)
                    .accessibilityHidden(true)
                TagPill(text: tr("Washington, 28 August 1963"))
                Text(tr("You'll learn speeches that changed history"))
                    .font(.slab(26))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.1)
                quote("cut_lincoln", tr("Government of the people, by the people, for the people."),
                      "Abraham Lincoln · 1863")
                    .rise(0.15)
                quote("cut_truth", "Ain't I a woman?", "Sojourner Truth · 1851")
                    .rise(0.2)
            }
            .frame(maxWidth: .infinity)
        }
    }

    private var sky: some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            ZStack(alignment: .bottom) {
                Color.skyBlue
                Capsule().fill(Color.skyLight)
                    .frame(width: 70, height: 26)
                    .position(x: 60, y: 44)
                Circle().fill(Color.sunYellow)
                    .frame(width: 210, height: 210)
                    .position(x: width / 2, y: 190)
                Circle().fill(Color.cloud)
                    .frame(width: 150, height: 150)
                    .position(x: 24, y: 330)
                Circle().fill(Color.cloud)
                    .frame(width: 130, height: 130)
                    .position(x: width - 26, y: 336)
                Image("cut_king")
                    .resizable()
                    .scaledToFit()
                    .frame(height: 290)
                    .offset(y: 8)
                Text(verbatim: Quotes.wrap("I have a dream."))
                    .font(.system(size: 19, design: .serif).readingItalic())
                    .foregroundStyle(Color.ink)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 10)
                    .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.white))
                    .shadow(color: Color.blueDark.opacity(0.25), radius: 9, y: 6)
                    .rotationEffect(.degrees(4))
                    .position(x: width - 104, y: 52)
            }
        }
        .clipShape(ArcBottom())
        // The sky goes on behind the progress bar, up to the top of the screen.
        .background(alignment: .top) {
            Color.skyBlue.frame(height: 400).offset(y: -398)
        }
    }

    private func quote(_ portrait: String, _ text: String, _ caption: String) -> some View {
        HStack(alignment: .top, spacing: 14) {
            Image(portrait)
                .resizable()
                .scaledToFill()
                .frame(width: 52, height: 52, alignment: .top)
                .background(Color.bMint)
                .clipShape(Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(verbatim: Quotes.wrap(text))
                    .font(.system(size: 17, design: .serif).readingItalic())
                    .foregroundStyle(Color.ink)
                    .fixedSize(horizontal: false, vertical: true)
                Text(verbatim: caption)
                    .font(.figtree(13))
                    .foregroundStyle(Color.muted)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.mist))
    }
}

// MARK: - Reading without the dictionary

/// "With Bovary, you can also read books without ever reaching for the
/// dictionary": an open book, and the words that no longer stop the reading.
struct DictionaryPage: View {
    let next: () -> Void

    private let words = ["Ineffable", "Laconic", "Petrichor"]

    var body: some View {
        OnboardingPage(cta: "Continue", next: next) {
            VStack(spacing: 18) {
                ZStack(alignment: .bottomTrailing) {
                    FitImage(name: "obj_openbook")
                        .frame(maxWidth: 230, maxHeight: 230)
                        .modifier(Pop(delay: 0.05))
                    Mascot(size: 92, pose: "zen")
                        .offset(x: 28, y: 12)
                }
                .frame(maxWidth: .infinity)
                .padding(.top, 10)
                .accessibilityHidden(true)
                HStack(spacing: 8) {
                    ForEach(Array(words.enumerated()), id: \.offset) { index, word in
                        Text(tr(word))
                            .font(.figtree(14, .semibold))
                            .foregroundStyle(Color.brandBlue)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                            .padding(.horizontal, 12)
                            .frame(height: 32)
                            .background(Capsule().fill(Color.blueTint))
                            .modifier(Pop(delay: 0.3 + Double(index) * 0.15))
                    }
                }
                .accessibilityHidden(true)
                Text(tr("With Bovary, you can also read books without ever reaching for the dictionary."))
                    .font(.slab(28))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.2)
                Text(tr("The rare words of the great books become yours, one a day."))
                    .font(.figtree(17))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.3)
            }
            .frame(maxWidth: .infinity)
        }
    }
}

// MARK: - Challenge your friends

/// Duels in the onboarding: a cup, a crown and a flame, and Bovary as referee.
struct FriendsDuelPage: View {
    let next: () -> Void

    var body: some View {
        OnboardingPage(cta: "Continue", next: next) {
            VStack(spacing: 18) {
                ZStack {
                    FitImage(name: "obj_trophy")
                        .frame(maxWidth: 220, maxHeight: 220)
                        .modifier(Pop(delay: 0.05))
                    HStack {
                        FitImage(name: "bonus_crown")
                            .frame(width: 70, height: 70)
                            .rotationEffect(.degrees(-10))
                            .modifier(Pop(delay: 0.35))
                        Spacer()
                        FitImage(name: "obj_flame")
                            .frame(width: 64, height: 64)
                            .rotationEffect(.degrees(8))
                            .modifier(Pop(delay: 0.5))
                    }
                    .frame(maxWidth: 300)
                    .offset(y: -40)
                }
                .frame(maxWidth: .infinity)
                .padding(.top, 10)
                .accessibilityHidden(true)
                HStack(spacing: 10) {
                    Mascot(size: 64, pose: "cheer")
                    Text(tr("Duels"))
                        .font(.figtree(13, .bold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 12)
                        .frame(height: 28)
                        .background(Capsule().fill(Color.brandBlue))
                }
                .accessibilityHidden(true)
                .rise(0.15)
                Text(tr("You can also challenge your friends to see who masters the language best."))
                    .font(.slab(28))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.2)
                Text(tr("Quick duels on words, expressions and quotes. The best one wins the trophies."))
                    .font(.figtree(17))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .rise(0.3)
            }
            .frame(maxWidth: .infinity)
        }
    }
}
