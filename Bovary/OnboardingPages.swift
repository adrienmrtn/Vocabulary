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
        text + Text(verbatim: item.element + " ")
            .foregroundColor(Color.ink.opacity(item.offset < shown ? 1 : 0))
    }
}

private func split(_ sentence: String) -> [String] {
    sentence.split(separator: " ").map(String.init)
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

/// The first page: words of the day dealt one after the other, each with a tap.
struct WelcomePage: View {
    let next: () -> Void
    @State private var step = 0

    private let words = Catalog.showcase

    /// Where a card sits: 0 on top, 1 and 2 behind it, then out of sight at the
    /// back. The last place is the card that has just left, off to the side.
    private func place(_ index: Int) -> Int {
        let count = max(words.count, 1)
        return ((index - step) % count + count) % count
    }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 12)
            ZStack {
                ForEach(words.indices, id: \.self) { index in
                    let spot = place(index)
                    let gone = words.count > 3 && spot == words.count - 1
                    let depth = min(spot, 3)
                    DayCard(word: words[index])
                        .scaleEffect(gone ? 1 : 1 - CGFloat(depth) * 0.07)
                        .offset(x: gone ? -460 : 0, y: gone ? -70 : CGFloat(depth) * 20)
                        .rotationEffect(.degrees(gone ? -14 : (depth == 1 ? 2.5 : (depth == 2 ? -2.5 : 0))))
                        .opacity(gone || spot > 2 ? 0 : 1)
                        .zIndex(gone ? 10 : Double(4 - depth))
                }
            }
            .frame(height: 300)
            .accessibilityHidden(true)
            Text(tr("One word a day."))
                .font(.serif(40))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 34)
                .rise(0.2)
            Text(tr("Discover the richness of your language at last"))
                .font(.serif(20, weight: .medium))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 12)
                .padding(.top, 10)
                .rise(0.3)
            Spacer(minLength: 12)
            PrimaryButton(title: "Get started", haptic: false, action: next)
                .rise(0.45)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .task {
            // The cards turn in silence: a tick every two seconds would never end.
            guard words.count > 1 else { return }
            while await pause(2.3) {
                withAnimation(.spring(response: 0.6, dampingFraction: 0.76)) {
                    step += 1
                }
            }
        }
    }
}

private struct DayCard: View {
    let word: Word

    var body: some View {
        VStack(spacing: 10) {
            Text(tr("WORD OF THE DAY"))
                .font(.system(size: 11, weight: .bold))
                .tracking(1.5)
                .foregroundStyle(Color.brandBlue)
            Text(word.text)
                .font(.serif(40))
                .minimumScaleFactor(0.6)
                .lineLimit(1)
            if !word.pronunciation.isEmpty {
                Text(tr("/%@/", "\(word.pronunciation)"))
                    .font(.system(size: 14))
                    .foregroundStyle(Color.muted)
            }
            Text(word.definition)
                .font(.serif(19, weight: .medium))
                .multilineTextAlignment(.center)
                .lineLimit(3)
                .padding(.top, 4)
        }
        .foregroundStyle(Color.ink)
        .padding(24)
        .frame(maxWidth: .infinity)
        .frame(height: 250)
        .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).stroke(Color.line, lineWidth: 1.5))
        .shadow(color: Color.ink.opacity(0.1), radius: 16, y: 10)
    }
}

// MARK: - Weekly goal

/// How many words a week. The number follows the slider as it moves.
struct WeeklyGoalPage: View {
    @Binding var weekly: Int
    let next: () -> Void

    var body: some View {
        OnboardingPage(title: tr(WeeklyGoal.question), subtitle: tr("Even ten words a week add up."),
                       mascot: 64, cta: "Continue", next: next) {
            VStack(spacing: 0) {
                Text(verbatim: "\(weekly)")
                    .font(.serif(76))
                    .foregroundStyle(Color.brandBlue)
                    .monospacedDigit()
                    .contentTransition(.numericText(value: Double(weekly)))
                    .animation(.snappy(duration: 0.18), value: weekly)
                Text(tr("words\na week").replacingOccurrences(of: "\n", with: " "))
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(Color.muted)
                GlassSlider(value: $weekly, range: WeeklyGoal.range)
                    .padding(.top, 22)
                HStack {
                    Text(verbatim: "\(WeeklyGoal.range.lowerBound)")
                    Spacer()
                    Text(verbatim: "\(WeeklyGoal.range.upperBound)")
                }
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(Color.muted)
                .padding(.horizontal, 10)
                .padding(.top, 8)
                .accessibilityHidden(true)
            }
            .padding(.horizontal, 18)
            .padding(.top, 14)
            .padding(.bottom, 16)
            .background(GlassPanel())
            .padding(.top, 8)
            .rise(0.15)
        }
    }
}

/// Frosted glass over two soft lights, so there is something for it to blur.
private struct GlassPanel: View {
    private let shape = RoundedRectangle(cornerRadius: 32, style: .continuous)

    var body: some View {
        ZStack {
            Circle()
                .fill(Color.brandBlue.opacity(0.42))
                .frame(width: 190, height: 190)
                .blur(radius: 46)
                .offset(x: -96, y: -34)
            Circle()
                .fill(Color(hex: 0xFF9E6B).opacity(0.5))
                .frame(width: 170, height: 170)
                .blur(radius: 46)
                .offset(x: 104, y: 44)
            shape.fill(.ultraThinMaterial)
            shape.fill(Color.white.opacity(0.28))
            shape.strokeBorder(
                LinearGradient(colors: [Color.white, Color.white.opacity(0.25)],
                               startPoint: .topLeading, endPoint: .bottomTrailing),
                lineWidth: 1.5
            )
        }
        .shadow(color: Color.ink.opacity(0.08), radius: 20, y: 12)
        .accessibilityHidden(true)
    }
}

/// A glass slider for whole numbers. The thumb follows the finger exactly, from
/// left to right in every language; the value is the nearest number, with a
/// tick each time it changes.
private struct GlassSlider: View {
    @Binding var value: Int
    let range: ClosedRange<Int>

    /// Where the thumb is, from 0 at the left to 1 at the right.
    @State private var position: CGFloat
    @State private var dragging = false

    private let height: CGFloat = 64
    private let thumb: CGFloat = 52
    private let inset: CGFloat = 6

    init(value: Binding<Int>, range: ClosedRange<Int>) {
        _value = value
        self.range = range
        _position = State(initialValue: Self.place(of: value.wrappedValue, in: range))
    }

    private static func place(of value: Int, in range: ClosedRange<Int>) -> CGFloat {
        CGFloat(value - range.lowerBound) / CGFloat(max(range.upperBound - range.lowerBound, 1))
    }

    var body: some View {
        GeometryReader { proxy in
            let travel = max(proxy.size.width - thumb - inset * 2, 1)
            let x = inset + travel * position
            ZStack(alignment: .leading) {
                Capsule().fill(.ultraThinMaterial)
                Capsule().fill(Color.white.opacity(0.35))
                // The filled part wraps the thumb.
                Capsule()
                    .fill(LinearGradient(colors: [Color(hex: 0x7FAAFF), Color.brandBlue],
                                         startPoint: .leading, endPoint: .trailing))
                    .frame(width: x + thumb + inset)
                    .shadow(color: Color.brandBlue.opacity(0.35), radius: 10, y: 4)
                Capsule()
                    .strokeBorder(
                        LinearGradient(colors: [Color.white, Color.white.opacity(0.3)],
                                       startPoint: .top, endPoint: .bottom),
                        lineWidth: 1.5
                    )
                Circle()
                    .fill(Color.white)
                    .overlay(
                        Circle().fill(LinearGradient(colors: [Color.white, Color(hex: 0xE3ECFF)],
                                                     startPoint: .top, endPoint: .bottom))
                    )
                    .overlay(
                        Image(systemName: "arrow.left.and.right")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(Color.brandBlue)
                    )
                    .frame(width: thumb, height: thumb)
                    .shadow(color: Color.ink.opacity(0.22), radius: dragging ? 10 : 6, y: 3)
                    .scaleEffect(dragging ? 1.08 : 1)
                    .offset(x: x)
            }
            .contentShape(Capsule())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { drag in
                        let spot = min(max((drag.location.x - inset - thumb / 2) / travel, 0), 1)
                        withAnimation(.interactiveSpring(response: 0.18, dampingFraction: 0.86)) {
                            position = spot
                            dragging = true
                        }
                        let span = CGFloat(range.upperBound - range.lowerBound)
                        let number = range.lowerBound + Int((spot * span).rounded())
                        if number != value {
                            value = number
                            Haptics.select()
                        }
                    }
                    .onEnded { _ in
                        // Settle on the exact place of the number that was chosen.
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.75)) {
                            position = Self.place(of: value, in: range)
                            dragging = false
                        }
                    }
            )
        }
        .frame(height: height)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement()
        .accessibilityLabel(tr(WeeklyGoal.question))
        .accessibilityValue("\(value)")
        .accessibilityAdjustableAction { direction in
            let step = direction == .increment ? 5 : -5
            let number = min(max(value + step, range.lowerBound), range.upperBound)
            value = number
            position = Self.place(of: number, in: range)
        }
    }
}

// MARK: - Bovary says hello

/// Right after the name: Bovary greets the member by it and says, one word at
/// a time, what she is here for. A tap finishes the writing at once.
struct HelloPage: View {
    let next: () -> Void
    @State private var shown = 0
    @State private var finished = false

    private let name = UserStore.shared.state.displayName
    private let words = split(tr("Every day, I teach you new words, so that you grow more eloquent and truly understand your language."))

    private var greeting: String {
        name.isEmpty ? tr("Delighted. I'm Bovary.") : tr("Delighted, %@. I'm Bovary.", name)
    }

    var body: some View {
        OnboardingPage(centered: true, cta: "Let's get acquainted", next: next) {
            VStack(spacing: 20) {
                Mascot(size: 148)
                Bubble {
                    VStack(spacing: 10) {
                        Text(greeting)
                            .font(.serif(28))
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                        written(words, shown: shown)
                            .font(.serif(20, weight: .medium))
                            .lineSpacing(2)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityLabel(words.joined(separator: " "))
                    }
                }
                .rise(0.3)
            }
        }
        .contentShape(Rectangle())
        .onTapGesture {
            guard !finished else { return }
            finished = true
            withAnimation(.easeOut(duration: 0.3)) {
                shown = words.count
            }
        }
        .task {
            guard await pause(1.0) else { return }
            for index in words.indices where !finished {
                withAnimation(.easeOut(duration: 0.25)) {
                    shown = index + 1
                }
                if index.isMultiple(of: 3) { Haptics.select() }
                guard await pause(0.1) else { return }
            }
            finished = true
        }
    }
}

// MARK: - A year of words

/// Turns the weekly goal into a week, a month and a year. The three lines
/// arrive one after the other, then the year counts up.
struct YearPage: View {
    let next: () -> Void
    @State private var phase = 0
    @State private var counted = 0

    private let weekly = WeeklyGoal.current

    private var total: Int { weekly * 52 }
    private var month: Int { Int((Double(total) / 12).rounded()) }
    private var perDay: String {
        let daily = Double(weekly) / 7
        return daily < 2 ? tr("more than one new word") : tr("about %@ new words", "\(Int(daily.rounded()))")
    }

    var body: some View {
        OnboardingPage(title: tr("With me, in a year..."), subtitle: tr("At your own pace, never forced."),
                       mascot: 64, cta: "Continue", next: next) {
            VStack(spacing: 12) {
                row("This week", weekly)
                    .reveal(phase >= 1)
                row("In a month", month)
                    .reveal(phase >= 2)
                yearCard
                    .reveal(phase >= 3)
                Text(tr("That's %@ every day, with your goal of %@ words a week.", "\(perDay)", "\(weekly)"))
                    .font(.system(size: 15))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 8)
                    .padding(.top, 6)
                    .reveal(phase >= 4)
            }
        }
        .task {
            for step in 1...3 {
                guard await pause(step == 1 ? 0.5 : 0.45) else { return }
                withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                    phase = step
                }
                Haptics.tap()
            }
            // The year counts up to the exact total in a little over a second.
            for tick in 1...24 {
                guard await pause(0.045) else { return }
                withAnimation(.snappy(duration: 0.12)) {
                    counted = total * tick / 24
                }
                if tick.isMultiple(of: 6) { Haptics.select() }
            }
            guard await pause(0.25) else { return }
            Haptics.success()
            withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                phase = 4
            }
        }
    }

    private func row(_ label: String, _ value: Int) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(tr(label))
                .font(.system(size: 17, weight: .medium))
                .lineLimit(1)
                .minimumScaleFactor(0.8)
            Spacer(minLength: 8)
            Text(value.formatted())
                .font(.serif(34))
                .monospacedDigit()
            Text(tr("words"))
                .font(.system(size: 15))
                .foregroundStyle(Color.muted)
        }
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity)
        .frame(height: 72)
        .card(radius: 22)
        .accessibilityElement(children: .combine)
    }

    private var yearCard: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(tr("In a year"))
                .font(.system(size: 17, weight: .semibold))
                .opacity(0.85)
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                Text(counted.formatted())
                    .font(.serif(64))
                    .monospacedDigit()
                    .contentTransition(.numericText(value: Double(counted)))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Text(tr("more words"))
                    .font(.system(size: 17, weight: .medium))
                    .opacity(0.85)
                    .lineLimit(2)
            }
        }
        .foregroundStyle(.white)
        .padding(.horizontal, 20)
        .padding(.vertical, 18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .fill(LinearGradient(colors: [Color.brandBlue, Color(hex: 0x0738B8)],
                                     startPoint: .topLeading, endPoint: .bottomTrailing))
        )
        .shadow(color: Color.brandBlue.opacity(0.28), radius: 14, y: 8)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(tr("In a year")), \(total.formatted()) \(tr("more words"))")
    }
}

// MARK: - The word of the day, card by card

/// What a day with Bovary holds, shown on today's featured word: the word, its
/// story, a quotation from a book when there is one, and how it is used. The
/// button deals the next card; the last one moves on.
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

    /// The word with a capital, as on a dictionary entry.
    private var headword: String {
        word.text.prefix(1).uppercased() + word.text.dropFirst()
    }

    private func title(_ card: Card) -> String {
        switch card {
        case .word: return "Here is your word of the day."
        case .story: return "And the story it tells."
        case .quote: return "In the words of great authors."
        case .use: return "And how to make it yours."
        }
    }

    private var cta: String {
        if index == cards.count - 1 { return "All that, every day?" }
        return index == 0 ? "And that's not all" : "What else?"
    }

    var body: some View {
        let cards = self.cards
        return OnboardingPage(title: tr(title(cards[index])), mascot: 64, cta: cta, next: advance) {
            VStack(spacing: 6) {
                ZStack(alignment: .top) {
                    ForEach(cards.indices, id: \.self) { item in
                        let gone = item < index
                        let depth = min(max(item - index, 0), 2)
                        face(cards[item])
                            // The cards underneath are blank until their turn comes.
                            .opacity(item <= index ? 1 : 0)
                            .padding(22)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .frame(height: 300, alignment: .top)
                            .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.white))
                            .overlay(
                                RoundedRectangle(cornerRadius: 26, style: .continuous)
                                    .strokeBorder(Color.line, lineWidth: 1.5)
                            )
                            .shadow(color: Color.ink.opacity(0.07), radius: 12, y: 8)
                            .scaleEffect(gone ? 1 : 1 - CGFloat(depth) * 0.05, anchor: .bottom)
                            .offset(x: gone ? -460 : 0, y: gone ? -40 : CGFloat(depth) * 12)
                            .rotationEffect(.degrees(gone ? -12 : 0))
                            .opacity(gone || item - index > 2 ? 0 : 1)
                            .zIndex(Double(cards.count - item))
                            .accessibilityHidden(item != index)
                    }
                }
                .frame(height: 324, alignment: .top)
                .rise(0.15)
                PageDots(count: cards.count, index: index)
            }
        }
    }

    private func advance() {
        guard index + 1 < cards.count else {
            next()
            return
        }
        Haptics.page()
        withAnimation(.spring(response: 0.55, dampingFraction: 0.82)) {
            index += 1
        }
    }

    @ViewBuilder
    private func face(_ card: Card) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            switch card {
            case .word:
                CardLabel(text: "Word of the day")
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(headword)
                        .font(.serif(40))
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                    Text(word.partOfSpeech)
                        .font(.serif(17, weight: .medium))
                        .foregroundStyle(Color.muted)
                        .lineLimit(1)
                }
                .padding(.top, 10)
                if !word.pronunciation.isEmpty {
                    Text(verbatim: "/\(word.pronunciation)/")
                        .font(.system(size: 14))
                        .foregroundStyle(Color.muted)
                        .padding(.top, 2)
                }
                Rectangle()
                    .fill(Color.line)
                    .frame(height: 1)
                    .padding(.vertical, 14)
                Text(word.meaning)
                    .font(.system(size: 18))
                    .lineSpacing(3)
                    .minimumScaleFactor(0.75)
            case .story:
                CardLabel(text: "Its story")
                Text(headword)
                    .font(.serif(26))
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                    .padding(.top, 10)
                Rectangle()
                    .fill(Color.line)
                    .frame(height: 1)
                    .padding(.vertical, 14)
                Text(word.origin)
                    .font(.serif(21, weight: .medium))
                    .lineSpacing(4)
                    .minimumScaleFactor(0.65)
            case .quote:
                CardLabel(text: "In literature")
                Image(systemName: "quote.opening")
                    .font(.system(size: 20, weight: .bold))
                    .foregroundStyle(Color.brandBlue.opacity(0.35))
                    .padding(.top, 12)
                Text(word.quote ?? "")
                    .font(.serif(20, weight: .medium))
                    .lineSpacing(3)
                    .minimumScaleFactor(0.65)
                    .padding(.top, 8)
                if let source = word.quoteSource, !source.isEmpty {
                    Text(source)
                        .font(.system(size: 14))
                        .foregroundStyle(Color.muted)
                        .lineLimit(2)
                        .padding(.top, 10)
                }
            case .use:
                CardLabel(text: "In a sentence")
                Text(word.example)
                    .font(.serif(20, weight: .medium))
                    .lineSpacing(3)
                    .minimumScaleFactor(0.7)
                    .padding(.top, 10)
                if !word.synonyms.isEmpty {
                    Rectangle()
                        .fill(Color.line)
                        .frame(height: 1)
                        .padding(.vertical, 14)
                    Text(tr("Synonyms"))
                        .font(.system(size: 13, weight: .medium))
                        .foregroundStyle(Color.muted)
                    HStack(spacing: 6) {
                        ForEach(Array(word.synonyms.prefix(3)), id: \.self) { synonym in
                            Text(synonym)
                                .font(.system(size: 13, weight: .medium))
                                .foregroundStyle(Color(hex: 0x0A3FB3))
                                .lineLimit(1)
                                .minimumScaleFactor(0.7)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(Color.blueTint))
                        }
                    }
                    .padding(.top, 8)
                }
            }
            Spacer(minLength: 0)
        }
        .foregroundStyle(Color.ink)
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
                .font(.serif(21))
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
        .padding(.bottom, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 24)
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

/// An iPhone drawn in the page: first the Home Screen with the widget, then,
/// after a tap, the Lock Screen with the word of the day.
struct WidgetPage: View {
    let next: () -> Void
    @State private var lockScreen = false
    @State private var ready = false

    private let word = Catalog.featured

    var body: some View {
        VStack(spacing: 0) {
            Text(tr(lockScreen
                 ? "Your word of the day, right on your Lock Screen"
                 : "With widgets, you learn words without even opening the app"))
                .font(.serif(26))
                .multilineTextAlignment(.center)
                .lineLimit(4)
                .minimumScaleFactor(0.75)
                .padding(.horizontal, 12)
                .padding(.top, OnboardingLayout.top)
                // The same height for both titles, so the phone never moves.
                .frame(height: 132, alignment: .top)
                .id(lockScreen)
                .transition(.opacity)
            // The phone shrinks to the room there is, down to a small iPhone.
            GeometryReader { proxy in
                let scale = min(1, max(0.5, (proxy.size.height - 16) / 462))
                phone
                    .scaleEffect(scale)
                    .frame(width: proxy.size.width, height: proxy.size.height)
            }
            TapToContinue(shown: ready, action: advance)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .onTapGesture {
            if ready { advance() }
        }
        .task(id: lockScreen) {
            guard await pause(1.4) else { return }
            withAnimation(.easeOut(duration: 0.3)) {
                ready = true
            }
        }
    }

    private var phone: some View {
        PhoneFrame {
            ZStack {
                if lockScreen {
                    LockScreenArt(word: word)
                        .transition(.opacity.combined(with: .scale(scale: 1.06)))
                } else {
                    HomeScreenArt(word: word)
                        .transition(.opacity.combined(with: .scale(scale: 0.94)))
                }
            }
        }
        .modifier(Pop(delay: 0.1))
        .accessibilityHidden(true)
    }

    private func advance() {
        if lockScreen {
            next()
        } else {
            Haptics.page()
            ready = false
            withAnimation(.easeInOut(duration: 0.5)) {
                lockScreen = true
            }
        }
    }
}

private struct PhoneFrame<Content: View>: View {
    @ViewBuilder let content: () -> Content

    var body: some View {
        content()
            .frame(width: 226, height: 462)
            .clipShape(RoundedRectangle(cornerRadius: 40, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 40, style: .continuous).stroke(Color.ink, lineWidth: 7))
            .overlay(alignment: .top) {
                Capsule().fill(Color.ink).frame(width: 66, height: 19).padding(.top, 15)
            }
            .shadow(color: Color.ink.opacity(0.18), radius: 22, y: 14)
    }
}

private struct HomeScreenArt: View {
    let word: Word

    private let apps: [UInt32] = [0xF54B40, 0x145E61, 0xFFD84A, 0x762C89, 0x0A5CFF, 0xFF8A1F, 0x1B1A2E, 0x5FB37C]

    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(hex: 0xCFE0FF), Color(hex: 0xFFE9DC)], startPoint: .top, endPoint: .bottom)
            VStack(spacing: 16) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(tr("WORD OF THE DAY"))
                        .font(.system(size: 8, weight: .bold))
                        .tracking(1)
                        .opacity(0.8)
                    Text(word.text)
                        .font(.serif(24))
                    Text(word.definition)
                        .font(.system(size: 10.5))
                        .lineLimit(2)
                }
                .foregroundStyle(.white)
                .padding(14)
                .frame(width: 186, height: 96, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.brandBlue))
                .shadow(color: Color.brandBlue.opacity(0.35), radius: 10, y: 6)
                LazyVGrid(columns: Array(repeating: GridItem(.fixed(36), spacing: 14), count: 4), spacing: 16) {
                    ForEach(apps.indices, id: \.self) { index in
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .fill(Color(hex: apps[index]).opacity(0.85))
                            .frame(width: 36, height: 36)
                    }
                }
                Spacer(minLength: 0)
                HStack(spacing: 14) {
                    ForEach(0..<4, id: \.self) { index in
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .fill(Color.white.opacity(0.9))
                            .frame(width: 36, height: 36)
                            .overlay(Circle().fill(Color(hex: apps[index])).frame(width: 14, height: 14))
                    }
                }
                .padding(10)
                .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white.opacity(0.45)))
            }
            .padding(.top, 56)
            .padding(.bottom, 16)
        }
    }
}

private struct LockScreenArt: View {
    let word: Word

    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(hex: 0x1B1A2E), Color(hex: 0x34306B)], startPoint: .top, endPoint: .bottom)
            VStack(spacing: 2) {
                Image(systemName: "lock.fill")
                    .font(.system(size: 13))
                    .padding(.bottom, 6)
                Text(Date.now.formatted(.dateTime.weekday(.wide).month(.wide).day().locale(Locale(identifier: Translations.language.rawValue))))
                    .font(.system(size: 12, weight: .medium))
                Text(tr("9:41"))
                    .font(.system(size: 62, weight: .semibold, design: .rounded))
                VStack(alignment: .leading, spacing: 3) {
                    Text(tr("WORD OF THE DAY"))
                        .font(.system(size: 8, weight: .bold))
                        .tracking(1)
                        .opacity(0.75)
                    Text(word.text)
                        .font(.serif(20))
                    Text(word.definition)
                        .font(.system(size: 10.5))
                        .lineLimit(2)
                }
                .padding(12)
                .frame(width: 186, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.white.opacity(0.16)))
                .padding(.top, 10)
                Spacer(minLength: 0)
                HStack {
                    Circle().fill(Color.white.opacity(0.18)).frame(width: 34, height: 34)
                        .overlay(Image(systemName: "flashlight.off.fill").font(.system(size: 14)))
                    Spacer()
                    Circle().fill(Color.white.opacity(0.18)).frame(width: 34, height: 34)
                        .overlay(Image(systemName: "camera.fill").font(.system(size: 13)))
                }
                .padding(.horizontal, 26)
            }
            .foregroundStyle(.white)
            .padding(.top, 52)
            .padding(.bottom, 22)
        }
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

    private let steps = ["Reading your answers", "Estimating your level", "Building your word plan"]

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 12)
            FloatingArt(name: "result", size: 190)
            Text(tr(ready ? "Your profile is ready" : "Creating your profile"))
                .font(.serif(28))
                .multilineTextAlignment(.center)
                .contentTransition(.opacity)
                .padding(.top, 34)
                .rise(0.15)
            Text(tr("%@%%", "\(Int(progress * 100))"))
                .font(.serif(44))
                .foregroundStyle(Color.brandBlue)
                .contentTransition(.numericText())
                .monospacedDigit()
                .padding(.top, 14)
            ProgressView(value: progress)
                .tint(Color.brandBlue)
                .scaleEffect(y: 2.2)
                .padding(.horizontal, 40)
                .padding(.top, 10)
            VStack(alignment: .leading, spacing: 14) {
                ForEach(steps.indices, id: \.self) { index in
                    HStack(spacing: 12) {
                        Image(systemName: index < done ? "checkmark.circle.fill" : "circle")
                            .font(.system(size: 22))
                            .foregroundStyle(index < done ? Color.brandBlue : Color.line)
                            .contentTransition(.symbolEffect(.replace))
                        Text(tr(steps[index]))
                            .font(.system(size: 16, weight: index < done ? .semibold : .regular))
                            .foregroundStyle(index <= done ? Color.ink : Color.muted)
                    }
                }
            }
            .padding(.top, 34)
            Spacer(minLength: 12)
            PrimaryButton(title: "See my profile", enabled: ready, haptic: false, action: next)
                .reveal(ready)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .task {
            // 40 small steps over about four seconds, with a tick as each line completes.
            for tick in 1...40 {
                guard await pause(0.1) else { return }
                withAnimation(.easeOut(duration: 0.2)) {
                    progress = Double(tick) / 40
                }
                let finished = tick * steps.count / 40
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
    private let gold = Color(hex: 0xF2B01E)

    /// The mark that is lit, and the word that goes with it.
    private var active: Int { step % max(perDay, 1) }

    /// Minutes since midnight of a given mark.
    private func minutes(_ slot: Int) -> Int {
        // An end hour before the start hour means the small hours of the next day.
        let end = endMinutes > startMinutes ? endMinutes : endMinutes + 24 * 60
        return perDay <= 1 ? startMinutes : startMinutes + (end - startMinutes) * slot / (perDay - 1)
    }

    private func clock(_ minutes: Int) -> String {
        let date = Calendar.current.date(bySettingHour: minutes / 60 % 24, minute: minutes % 60, second: 0,
                                         of: Date()) ?? Date()
        return date.formatted(Date.FormatStyle(date: .omitted, time: .shortened)
            .locale(Locale(identifier: Translations.language.rawValue)))
    }

    var body: some View {
        OnboardingPage(title: tr("Get words throughout the day"), subtitle: tr("Only words, never ads."),
                       mascot: 60, cta: "Allow and Save",
                       footnote: tr("No strings attached: you can change this anytime."),
                       next: { Notifications.requestPermission(then: next) }) {
            VStack(spacing: 14) {
                banner
                day
                    .rise(0.15)
                settings
                    .rise(0.25)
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

    /// One notification at a time, as it would land on the Lock Screen.
    private var banner: some View {
        let word = words[step % max(words.count, 1)]
        return ZStack {
            HStack(spacing: 12) {
                IconTile(character: 0, background: 0)
                    .frame(width: 40, height: 40)
                VStack(alignment: .leading, spacing: 2) {
                    HStack {
                        Text(word.text.prefix(1).uppercased() + word.text.dropFirst())
                            .font(.system(size: 15, weight: .semibold))
                            .lineLimit(1)
                        Spacer(minLength: 8)
                        Text(clock(minutes(active)))
                            .font(.system(size: 13))
                            .foregroundStyle(Color.muted)
                            .monospacedDigit()
                    }
                    Text(word.definition)
                        .font(.system(size: 14))
                        .foregroundStyle(Color.muted)
                        .lineLimit(1)
                }
            }
            .padding(.horizontal, 14)
            .frame(height: 68)
            .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white))
            .shadow(color: Color.ink.opacity(0.1), radius: 12, y: 6)
            .id(step)
            .transition(.asymmetric(insertion: .move(edge: .top).combined(with: .opacity),
                                    removal: .opacity.combined(with: .scale(scale: 0.96))))
        }
        .frame(height: 72)
        .accessibilityHidden(true)
    }

    /// The day as a row of marks, from the first hour to the last.
    private var day: some View {
        VStack(spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text(tr("Your day, word by word"))
                    .font(.serif(19))
                Spacer(minLength: 8)
                Text(tr("%@ a day", "\(perDay)"))
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Color.brandBlue)
                    .monospacedDigit()
                    .contentTransition(.numericText(value: Double(perDay)))
            }
            GeometryReader { proxy in
                let travel = max(proxy.size.width - 8, 1)
                ZStack(alignment: .leading) {
                    Capsule()
                        .fill(Color.line)
                        .frame(height: 4)
                    ForEach(0..<max(perDay, 1), id: \.self) { slot in
                        Capsule()
                            .fill(slot == active ? gold : Color.brandBlue)
                            .frame(width: 8, height: slot == active ? 30 : 18)
                            .offset(x: perDay <= 1 ? 0 : travel * CGFloat(slot) / CGFloat(perDay - 1))
                            .transition(.scale.combined(with: .opacity))
                    }
                }
                .frame(height: 32)
            }
            .frame(height: 32)
            // Time runs from left to right in every language.
            .environment(\.layoutDirection, .leftToRight)
            .animation(.spring(response: 0.35, dampingFraction: 0.7), value: perDay)
            HStack {
                Text(clock(startMinutes))
                Spacer()
                Text(clock(endMinutes))
            }
            .font(.system(size: 13, weight: .medium))
            .foregroundStyle(Color.muted)
            .monospacedDigit()
            .environment(\.layoutDirection, .leftToRight)
        }
        .padding(16)
        .frame(maxWidth: .infinity)
        .card(radius: 22)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr("%@ a day", "\(perDay)"))
    }

    /// How many, from when, until when: three lines on one card.
    private var settings: some View {
        VStack(spacing: 0) {
            HStack {
                Text(tr("How many"))
                Spacer()
                stepButton("minus", label: "Fewer") {
                    perDay = max(1, perDay - 1)
                }
                Text(verbatim: "\(perDay)")
                    .font(.serif(22))
                    .monospacedDigit()
                    .frame(minWidth: 36)
                    .contentTransition(.numericText(value: Double(perDay)))
                stepButton("plus", label: "More") {
                    perDay = min(30, perDay + 1)
                }
            }
            .padding(.horizontal, 16)
            .frame(height: 58)
            Rectangle().fill(Color.line).frame(height: 1).padding(.leading, 16)
            DatePicker(tr("Start at"), selection: time($startMinutes), displayedComponents: .hourAndMinute)
                .padding(.horizontal, 16)
                .frame(height: 58)
            Rectangle().fill(Color.line).frame(height: 1).padding(.leading, 16)
            DatePicker(tr("End at"), selection: time($endMinutes), displayedComponents: .hourAndMinute)
                .padding(.horizontal, 16)
                .frame(height: 58)
        }
        .font(.system(size: 16, weight: .medium))
        .foregroundStyle(Color.ink)
        .card(radius: 22)
    }

    private func stepButton(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button {
            Haptics.select()
            withAnimation(.snappy(duration: 0.2)) {
                action()
            }
        } label: {
            Image(systemName: symbol)
                .font(.system(size: 14, weight: .bold))
                .foregroundStyle(Color.brandBlue)
                .frame(width: 38, height: 38)
                .background(Circle().fill(Color.blueTint))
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

/// What the answers add up to: a blue card with the member's character and a
/// level dial, three figures, the topics they picked and their first words.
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

    private let weekly = WeeklyGoal.current

    private var topics: [String] { answers["Which topics are you interested in?"] ?? [] }
    private var focus: [String] { answers["Where does your vocabulary feel weakest?"] ?? [] }

    /// Three words of the member's level, as a taste of what comes first.
    private var firstWords: [Word] {
        let match = Catalog.feed.filter { $0.level == level + 1 }
        return Array((match.isEmpty ? Catalog.feed : match).prefix(3))
    }

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 14) {
                    Speech(title: name.isEmpty ? tr("Bravo!") : tr("Bravo, %@!", name),
                           subtitle: tr("You already know %@ of the 18 words. The finest are still to come.",
                                        "\(known.count)"),
                           mascot: 64)
                        .padding(.bottom, 6)
                    hero.reveal(phase >= 1)
                    figures.reveal(phase >= 2)
                    if !topics.isEmpty {
                        topicRow.reveal(phase >= 3)
                    }
                    if !focus.isEmpty {
                        focusCard.reveal(phase >= 4)
                    }
                    wordsCard.reveal(phase >= 5)
                }
                .padding(.horizontal, OnboardingLayout.side)
                .padding(.top, OnboardingLayout.top)
                .padding(.bottom, OnboardingLayout.gap)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollIndicators(.hidden)
            OnboardingFooter(cta: "Continue", action: next)
        }
        .task {
            // Kept, so the feed can start with words of this level.
            UserStore.shared.setOnboarding(FeedFilter.levelAnswer, answers: ["\(level + 1)"])
            for step in 1...5 {
                // A part that is not shown takes no time.
                if (step == 3 && topics.isEmpty) || (step == 4 && focus.isEmpty) {
                    phase = step
                    continue
                }
                guard await pause(step == 1 ? 0.5 : 0.45) else { return }
                withAnimation(.spring(response: 0.6, dampingFraction: 0.8)) {
                    phase = step
                }
                Haptics.tap()
            }
        }
    }

    private var hero: some View {
        VStack(spacing: 18) {
            HStack(spacing: 14) {
                IconTile(character: character, background: background)
                    .frame(width: 64, height: 64)
                VStack(alignment: .leading, spacing: 2) {
                    Text(tr("WORD PROFILE"))
                        .font(.system(size: 11, weight: .bold))
                        .tracking(1.5)
                        .opacity(0.75)
                    Text(name.isEmpty ? tr("Your profile") : name)
                        .font(.serif(28))
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                }
                Spacer(minLength: 0)
            }
            VStack(spacing: 6) {
                ZStack(alignment: .bottom) {
                    DialArc(fraction: 1)
                        .stroke(Color.white.opacity(0.22), style: StrokeStyle(lineWidth: 14, lineCap: .round))
                    DialArc(fraction: phase >= 1 ? max(0.06, Double(known.score) / 36) : 0)
                        .stroke(Color(hex: 0xFFD84A), style: StrokeStyle(lineWidth: 14, lineCap: .round))
                        .animation(.spring(response: 1.2, dampingFraction: 0.75).delay(0.3), value: phase)
                    // Narrower than the inside of the arc at this height, in any language.
                    Text(tr(Self.levels[level]))
                        .font(.serif(30))
                        .lineLimit(1)
                        .minimumScaleFactor(0.5)
                        .frame(width: 150)
                        .padding(.bottom, 6)
                }
                .frame(width: 236, height: 126)
                HStack {
                    Text(tr("Beginner"))
                    Spacer(minLength: 8)
                    Text(tr("Advanced"))
                }
                .font(.system(size: 11, weight: .semibold))
                .lineLimit(1)
                .opacity(0.7)
                .frame(width: 236)
            }
            Text(tr("%@ of 18 test words known", "\(known.count)"))
                .font(.system(size: 14, weight: .medium))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .opacity(0.85)
        }
        .foregroundStyle(.white)
        .padding(20)
        .frame(maxWidth: .infinity)
        .background(
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .fill(LinearGradient(colors: [Color.brandBlue, Color(hex: 0x0738B8)],
                                     startPoint: .topLeading, endPoint: .bottomTrailing))
        )
        .shadow(color: Color.brandBlue.opacity(0.3), radius: 16, y: 10)
    }

    private var figures: some View {
        HStack(spacing: 10) {
            figure("\(weekly)", "words\na week", "target")
            figure((weekly * 52).formatted(), "new words\nin a year", "chart.line.uptrend.xyaxis")
            figure("1 min", "a day\nis enough", "clock")
        }
    }

    private func figure(_ value: String, _ label: String, _ symbol: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Image(systemName: symbol)
                .font(.system(size: 15, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
            Text(tr(value))
                .font(.serif(24))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(tr(label))
                .font(.system(size: 12))
                .foregroundStyle(Color.muted)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 18)
    }

    private var topicRow: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle("What you'll read about")
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(topics, id: \.self) { topic in
                        FillImage(name: Topic.all.first { $0.name == topic }?.image ?? "tile_topics")
                            .frame(width: 132, height: 92)
                            .overlay(alignment: .bottomLeading) {
                                Text(tr(topic))
                                    .font(.system(size: 13, weight: .bold))
                                    .foregroundStyle(.white)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(Color.ink.opacity(0.75)))
                                    .padding(8)
                            }
                            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    }
                }
            }
        }
    }

    private var focusCard: some View {
        HStack(spacing: 14) {
            Image(systemName: "scope")
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .frame(width: 48, height: 48)
                .background(Circle().fill(Color.blueTint))
            VStack(alignment: .leading, spacing: 3) {
                sectionTitle("Where we'll help most")
                Text(focus.map { tr($0) }.joined(separator: ", "))
                    .font(.system(size: 16, weight: .semibold))
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(14)
        .card(radius: 20)
    }

    private var wordsCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            sectionTitle("Your first words")
            ForEach(firstWords) { word in
                VStack(alignment: .leading, spacing: 2) {
                    Text(word.text).font(.serif(21))
                    Text(word.meaning)
                        .font(.system(size: 14))
                        .foregroundStyle(Color.muted)
                        .lineLimit(2)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(radius: 20)
    }

    private func sectionTitle(_ text: String) -> some View {
        Text(tr(text))
            .font(.system(size: 13, weight: .medium))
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

    private let title = split(tr("Thanks to Bovary, you will be able to"))
    private let benefits: [(symbol: String, words: [String])] = [
        ("sparkles", split(tr("Think more clearly"))),
        ("globe", split(tr("Understand your culture better"))),
        ("heart.fill", split(tr("Put your emotions into words"))),
        ("person.2.fill", split(tr("Feel more confident in conversations"))),
        ("quote.bubble.fill", split(tr("Speak more eloquently")))
    ]

    /// How many words come before a given benefit.
    private func start(_ index: Int) -> Int {
        benefits.prefix(index).reduce(title.count) { $0 + $1.words.count }
    }

    private var total: Int { start(benefits.count) }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 12)
            written(title, shown: shown)
                .font(.serif(28))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 12)
                .accessibilityLabel(title.joined(separator: " "))
            VStack(spacing: 10) {
                ForEach(benefits.indices, id: \.self) { index in
                    HStack(spacing: 14) {
                        Image(systemName: benefits[index].symbol)
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(Color.brandBlue)
                            .frame(width: 38, height: 38)
                            .background(Circle().fill(Color.blueTint))
                        written(benefits[index].words, shown: shown - start(index))
                            .font(.system(size: 17, weight: .semibold))
                            .multilineTextAlignment(.leading)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .accessibilityLabel(benefits[index].words.joined(separator: " "))
                    }
                    .padding(.leading, 10)
                    .padding(.trailing, 18)
                    .padding(.vertical, 9)
                    .frame(minHeight: 56)
                    .background(RoundedRectangle(cornerRadius: 28).fill(Color.white))
                    .overlay(RoundedRectangle(cornerRadius: 28).strokeBorder(Color.line, lineWidth: 1.5))
                    .reveal(shown > start(index))
                }
            }
            .padding(.top, 30)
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

/// Why Bovary exists, in three short paragraphs written out one word at a
/// time. A tap finishes the writing at once.
struct ManifestoPage: View {
    let next: () -> Void
    @State private var shown = 0
    @State private var finished = false

    private let paragraphs: [[String]]
    /// The first page carries the conviction, set larger.
    private let lead: Bool

    init(part: Int, next: @escaping () -> Void) {
        self.next = next
        lead = part == 0
        let texts = lead
            ? ["Vocabulary is the most important and the simplest thing you can learn. Yet most people never give it a thought."]
            : ["That's why we built Bovary, named after one of the most iconic novels of all time.",
               "We want to help you grow closer to your language, as if you were playing a game."]
        paragraphs = texts.map { split(tr($0)) }
    }

    /// How many words come before a given paragraph.
    private func start(_ index: Int) -> Int {
        paragraphs.prefix(index).reduce(0) { $0 + $1.count }
    }

    private var total: Int { start(paragraphs.count) }

    var body: some View {
        VStack(spacing: 0) {
            Spacer(minLength: 12)
            Mascot(size: 88)
            Bubble {
                VStack(spacing: 14) {
                    ForEach(paragraphs.indices, id: \.self) { index in
                        written(paragraphs[index], shown: shown - start(index))
                            .font(.serif(lead ? 25 : 21, weight: lead ? .bold : .medium))
                            .lineSpacing(2)
                            .multilineTextAlignment(.center)
                            .minimumScaleFactor(0.8)
                            .accessibilityLabel(paragraphs[index].joined(separator: " "))
                    }
                }
            }
            .padding(.top, 16)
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
            guard await pause(0.7) else { return }
            for index in 0..<total where !finished {
                withAnimation(.easeOut(duration: 0.25)) {
                    shown = index + 1
                }
                // One tick as each paragraph begins, not one per word.
                if paragraphs.indices.contains(where: { start($0) == index }) {
                    Haptics.select()
                }
                guard await pause(0.09) else { return }
            }
            guard await pause(0.3) else { return }
            if !finished { Haptics.success() }
            withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                finished = true
            }
        }
    }
}

// MARK: - The gift

/// A present that opens quickly. Once it is open, what it holds is written
/// out one word at a time, then the page waits for a tap.
struct GiftPage: View {
    let next: () -> Void
    @State private var open = 0.0
    @State private var wobble = false
    @State private var opened = false
    @State private var shown = 0
    @State private var finished = false

    private let ribbon = Color(hex: 0xFFD84A)
    private let words = tr("We're giving you full access to Bovary, free for 3 days.")
        .split(separator: " ").map(String.init)

    private var sentence: Text {
        words.enumerated().reduce(Text(verbatim: "")) { text, item in
            text + Text(item.element + " ").foregroundColor(Color.ink.opacity(item.offset < shown ? 1 : 0))
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            ZStack {
                Text(tr("We have a gift for you"))
                    .opacity(opened ? 0 : 1)
                sentence
                    .opacity(opened ? 1 : 0)
                    .accessibilityLabel(words.joined(separator: " "))
            }
            .font(.serif(30))
            .multilineTextAlignment(.center)
            .minimumScaleFactor(0.8)
            .padding(.horizontal, 8)
            .padding(.top, OnboardingLayout.top + 14)
            .frame(height: 176, alignment: .top)
            Spacer(minLength: 12)
            ZStack {
                Circle()
                    .fill(RadialGradient(colors: [ribbon.opacity(0.85), ribbon.opacity(0)],
                                         center: .center, startRadius: 0, endRadius: 160))
                    .frame(width: 320, height: 320)
                    .scaleEffect(0.5 + 0.6 * open)
                    .opacity(open)
                    .offset(y: -30)
                ForEach(0..<8, id: \.self) { index in
                    let angle = Double(index) / 8 * 2 * Double.pi
                    let across: Double = cos(angle) * 130 * open
                    let up: Double = -50 + sin(angle) * 110 * open - 30 * open
                    Image(systemName: "sparkle")
                        .font(.system(size: CGFloat(14 + (index % 3) * 7)))
                        .foregroundStyle(ribbon)
                        .offset(x: across, y: up)
                        .opacity(open)
                        .scaleEffect(0.3 + 0.7 * open)
                }
                VStack(spacing: 0) {
                    ZStack(alignment: .top) {
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .fill(Color(hex: 0x0848CC))
                            .frame(width: 196, height: 46)
                            .overlay(Rectangle().fill(ribbon).frame(width: 30))
                        HStack(spacing: -6) {
                            Ellipse().fill(ribbon).frame(width: 46, height: 30).rotationEffect(.degrees(-24))
                            Ellipse().fill(ribbon).frame(width: 46, height: 30).rotationEffect(.degrees(24))
                        }
                        .offset(y: -22)
                    }
                    .offset(y: -96 * open)
                    .rotationEffect(.degrees(-18 * open), anchor: .bottomLeading)
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(Color.brandBlue)
                        .frame(width: 172, height: 132)
                        .overlay(Rectangle().fill(ribbon).frame(width: 30))
                }
                .rotationEffect(.degrees(open > 0 ? 0 : (wobble ? 3 : -3)), anchor: .bottom)
            }
            .frame(height: 300)
            .accessibilityHidden(true)
            Text(tr("We really want you to try Bovary for free."))
                .font(.serif(20, weight: .medium))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 12)
                .reveal(finished)
            Spacer(minLength: 12)
            TapToContinue(shown: finished, action: next)
        }
        .padding(.horizontal, OnboardingLayout.side)
        .padding(.bottom, OnboardingLayout.bottom)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .onTapGesture {
            if finished { next() }
        }
        .task {
            withAnimation(.easeInOut(duration: 0.12).repeatCount(5, autoreverses: true)) {
                wobble = true
            }
            guard await pause(0.7) else { return }
            Haptics.success()
            withAnimation(.spring(response: 0.7, dampingFraction: 0.62)) {
                open = 1
            }
            guard await pause(0.6) else { return }
            withAnimation(.easeInOut(duration: 0.3)) {
                opened = true
            }
            for index in words.indices {
                withAnimation(.easeOut(duration: 0.25)) {
                    shown = index + 1
                }
                guard await pause(0.16) else { return }
            }
            guard await pause(0.3) else { return }
            withAnimation(.spring(response: 0.5, dampingFraction: 0.8)) {
                finished = true
            }
        }
    }
}

// MARK: - The reminder promise

/// The promise that goes with the trial: Bovary says it, one word at a time,
/// then the card that will say it in the app is shown, and the way out under it.
struct ReminderPage: View {
    let next: () -> Void
    @State private var shown = 0
    @State private var finished = false

    private let words = tr("We'll remind you in the app 1 day before your free trial ends.")
        .split(separator: " ").map(String.init)

    var body: some View {
        OnboardingPage(centered: true, cta: "Continue", next: next) {
            VStack(spacing: 18) {
                Mascot(size: 96)
                Bubble {
                    VStack(spacing: 8) {
                        written(words, shown: shown)
                            .font(.serif(25))
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityLabel(words.joined(separator: " "))
                        Text(tr("So you can try the app with complete peace of mind."))
                            .font(.serif(18, weight: .medium))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                            .reveal(finished)
                    }
                }
                .rise(0.2)
                // The card, as it will appear at the top of the home page.
                HStack(spacing: 12) {
                    Image(systemName: "hourglass")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(.white)
                        .frame(width: 40, height: 40)
                        .background(Circle().fill(Color.brandBlue))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: "Bovary")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(Color.muted)
                        Text(tr("Your free trial ends tomorrow"))
                            .font(.system(size: 15, weight: .semibold))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                }
                .padding(14)
                .frame(maxWidth: .infinity)
                .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white))
                .shadow(color: Color.ink.opacity(0.1), radius: 12, y: 6)
                .reveal(finished)
                .accessibilityHidden(true)
                HStack(spacing: 8) {
                    Image(systemName: "checkmark.seal.fill")
                        .foregroundStyle(Color.brandBlue)
                    Text(tr("No commitment. Cancel anytime."))
                        .font(.system(size: 15, weight: .semibold))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(Capsule().fill(Color.blueTint))
                .frame(maxWidth: .infinity)
                .reveal(finished)
            }
        }
        .contentShape(Rectangle())
        .onTapGesture {
            guard !finished else { return }
            withAnimation(.easeOut(duration: 0.3)) {
                shown = words.count
                finished = true
            }
        }
        .task {
            guard await pause(0.8) else { return }
            for index in words.indices where !finished {
                withAnimation(.easeOut(duration: 0.25)) {
                    shown = index + 1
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

// MARK: - Other languages

/// Bovary teaches every language of the app: the flags arrive one by one,
/// and the language being learned now wears a ring.
struct LanguagesPage: View {
    let next: () -> Void

    private let languages = AppLanguage.allCases
    private let columns = Array(repeating: GridItem(.flexible(), spacing: 10), count: 5)

    var body: some View {
        OnboardingPage(title: tr("I can teach you the languages you're learning, too."),
                       subtitle: tr("English, Spanish, Italian, German... Switch language whenever you like, in your settings, and enrich your foreign languages as well."),
                       mascot: 64, cta: "Continue", next: next) {
            LazyVGrid(columns: columns, spacing: 12) {
                ForEach(Array(languages.enumerated()), id: \.element) { item in
                    let current = item.element == Translations.language
                    Text(item.element.flag)
                        .font(.system(size: 28))
                        .frame(width: 54, height: 54)
                        .background(Circle().fill(Color.white))
                        .overlay(
                            Circle().strokeBorder(current ? Color.brandBlue : Color.line,
                                                  lineWidth: current ? 2.5 : 1.5)
                        )
                        .modifier(Pop(delay: 0.25 + Double(item.offset) * 0.035))
                        .accessibilityLabel(item.element.name)
                }
            }
            .padding(.top, 4)
            // The same order of flags in every language.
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
            ChoicePill(text: language.name, emoji: language.flag, fill: on ? Color.blueTint : Color.white,
                       stroke: on ? Color.brandBlue : Color.line, strokeWidth: on ? 2 : 1.5) {
                ChoiceMark(on: on)
            }
        }
    }
}
