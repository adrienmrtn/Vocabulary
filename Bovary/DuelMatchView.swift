import SwiftUI

/// What a duel is played against, and the seed its questions come from.
struct DuelMatchSetup: Identifiable {
    enum Kind {
        case bot(DuelBot, league: Int)
        case friend(FriendDuel)
    }

    let id = UUID()
    let kind: Kind
    let seed: UInt64

    var questionCount: Int {
        if case .friend(let duel) = kind { return duel.questionCount }
        return DuelQuestionBuilder.defaultCount
    }
}

/// A duel from the first question to the result: ten questions against the
/// clock, the right answer shown after each, then who won.
struct DuelMatchView: View {
    let setup: DuelMatchSetup
    /// Closes the duel; a setup given starts a rematch.
    let close: (DuelMatchSetup?) -> Void

    private enum Phase: Equatable {
        case intro, question, reveal, result
    }

    @State private var questions: [DuelQuestion] = []
    @State private var phase: Phase = .intro
    @State private var index = 0
    @State private var chosen: Int?
    @State private var started = Date()
    @State private var elapsed: Double = 0
    @State private var myScore = 0
    @State private var myAnswers: [Int] = []
    @State private var myRight = 0
    @State private var botScore = 0
    @State private var botAnswered = false
    @State private var lastPoints = 0
    @State private var confirmQuit = false
    /// The friend duel as the server last returned it.
    @State private var duel: FriendDuel?
    @State private var submitting = false
    @State private var submitFailed = false
    @State private var trophiesDelta: Int?
    @State private var recorded = false
    @State private var rematching = false

    private let clock = Timer.publish(every: 0.1, on: .main, in: .common).autoconnect()

    private var bot: DuelBot? {
        if case .bot(let bot, _) = setup.kind { return bot }
        return nil
    }

    private var botScript: [(right: Bool, seconds: Double)] {
        guard case .bot(let bot, let league) = setup.kind else { return [] }
        return bot.script(seed: setup.seed, count: max(questions.count, 1), league: league)
    }

    private var current: DuelQuestion? {
        questions.indices.contains(index) ? questions[index] : nil
    }

    var body: some View {
        VStack(spacing: 0) {
            topBar
            switch phase {
            case .intro: intro
            case .question, .reveal: questionView
            case .result: result
            }
        }
        .background(Color.white.ignoresSafeArea())
        .onAppear(perform: prepare)
        .onReceive(clock) { _ in tick() }
        .confirmationDialog(tr("Leave the duel?"), isPresented: $confirmQuit, titleVisibility: .visible) {
            Button(tr("Leave"), role: .destructive) { quit() }
            Button(tr("Keep playing"), role: .cancel) {}
        } message: {
            Text(tr("A duel left halfway counts as a loss."))
        }
        .interactiveDismissDisabled(phase != .result)
    }

    // MARK: Top bar

    private var topBar: some View {
        HStack(spacing: 12) {
            Button {
                if phase == .result || phase == .intro { close(nil) } else { confirmQuit = true }
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Color.muted)
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.mist))
            }
            .accessibilityLabel(tr("Close"))
            if phase == .question || phase == .reveal {
                HStack(spacing: 4) {
                    ForEach(0..<max(questions.count, 1), id: \.self) { item in
                        Capsule()
                            .fill(item < index || (item == index && phase == .reveal) ? Color.brandBlue : Color.line)
                            .frame(height: 6)
                    }
                }
                Text(verbatim: "\(myScore)")
                    .font(.figtree(18, .bold))
                    .foregroundStyle(Color.brandBlue)
                    .contentTransition(.numericText())
                    .frame(minWidth: 34)
            } else {
                Spacer()
            }
        }
        .padding(.horizontal, 20)
        .padding(.top, 8)
        .padding(.bottom, 6)
    }

    // MARK: Intro

    private var intro: some View {
        VStack(spacing: 24) {
            Spacer(minLength: 10)
            HStack(alignment: .center, spacing: 18) {
                player(image: "mascot_cheer", name: tr("You"), detail: tr(DuelRecord.shared.league.name))
                Text(verbatim: "VS")
                    .font(.slab(34))
                    .foregroundStyle(Color.brandBlue)
                opponentBadge
            }
            .padding(.horizontal, 20)
            VStack(spacing: 8) {
                Text(tr("%@ questions, 15 seconds each", "\(setup.questionCount)"))
                    .font(.figtree(17, .semibold))
                    .foregroundStyle(Color.ink)
                Text(tr("Words, speeches, quotes and expressions. The faster you answer, the more points you get."))
                    .font(.figtree(15))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.horizontal, 28)
            HStack(spacing: 10) {
                ForEach(DuelQuestion.Category.allCases, id: \.self) { category in
                    Image(category.art)
                        .resizable()
                        .scaledToFit()
                        .frame(width: 44, height: 44)
                        .padding(8)
                        .background(Circle().fill(Color.blueTint))
                }
            }
            Spacer()
            if questions.isEmpty {
                Text(tr("Not enough content in this language for a duel yet."))
                    .font(.figtree(15))
                    .foregroundStyle(Color.coral)
                    .padding(.horizontal, 20)
            }
            PrimaryButton(title: "Start the duel", enabled: !questions.isEmpty) { begin() }
                .padding(.horizontal, 20)
                .padding(.bottom, 20)
        }
    }

    @ViewBuilder
    private var opponentBadge: some View {
        switch setup.kind {
        case .bot(let bot, _):
            player(image: bot.art, name: bot.name, detail: tr("Bot · played by Bovary"))
        case .friend(let duel):
            VStack(spacing: 8) {
                DuelAvatar(card: duel.them, size: 96)
                Text(duel.them?.shownName ?? tr("A friend"))
                    .font(.figtree(16, .bold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Text(duel.theyPlayed ? tr("Already played") : tr("Plays after you"))
                    .font(.figtree(13))
                    .foregroundStyle(Color.muted)
            }
            .frame(maxWidth: .infinity)
        }
    }

    private func player(image: String, name: String, detail: String) -> some View {
        VStack(spacing: 8) {
            Image(image)
                .resizable()
                .scaledToFill()
                .frame(width: 96, height: 96)
                .background(Color.blueTint)
                .clipShape(Circle())
                .overlay(Circle().stroke(Color.brandBlue, lineWidth: 3))
            Text(name)
                .font(.figtree(16, .bold))
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Text(detail)
                .font(.figtree(13))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .lineLimit(2)
        }
        .frame(maxWidth: .infinity)
    }

    // MARK: A question

    private var questionView: some View {
        VStack(spacing: 0) {
            ScrollView {
                if let question = current {
                    VStack(alignment: .leading, spacing: 16) {
                        HStack(spacing: 10) {
                            Image(question.category.art)
                                .resizable()
                                .scaledToFit()
                                .frame(width: 30, height: 30)
                            Text(tr(question.category.label).uppercased())
                                .font(.system(size: 12, weight: .bold))
                                .tracking(1.2)
                                .foregroundStyle(Color.brandBlue)
                            Spacer()
                            if let bot {
                                botStatus(bot)
                            }
                        }
                        timerBar
                        Text(question.prompt)
                            .font(.figtree(17, .semibold))
                            .foregroundStyle(Color.muted)
                        Text(question.subject)
                            .font(question.category == .quote || question.subject.count > 60
                                  ? Font.system(size: 21, design: .serif).italic() : Font.slab(30))
                            .foregroundStyle(Color.ink)
                            .fixedSize(horizontal: false, vertical: true)
                        VStack(spacing: 10) {
                            ForEach(question.choices.indices, id: \.self) { choice in
                                answerButton(question, choice)
                            }
                        }
                        if phase == .reveal {
                            revealCard(question)
                                .transition(.move(edge: .bottom).combined(with: .opacity))
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 8)
                    .padding(.bottom, 20)
                    .id(question.id)
                }
            }
            .scrollIndicators(.hidden)
            if phase == .reveal {
                PrimaryButton(title: index + 1 < questions.count ? "Next question" : "See the result") { advance() }
                    .padding(.horizontal, 20)
                    .padding(.bottom, 16)
            }
        }
    }

    private var timerBar: some View {
        let fraction = phase == .reveal ? 0 : max(0, 1 - elapsed / DuelScoring.timeLimit)
        return GeometryReader { proxy in
            ZStack(alignment: .leading) {
                Capsule().fill(Color.line)
                Capsule()
                    .fill(fraction < 0.3 ? Color.coral : Color.brandBlue)
                    .frame(width: proxy.size.width * fraction)
            }
        }
        .frame(height: 8)
        .animation(.linear(duration: 0.1), value: elapsed)
    }

    private func botStatus(_ bot: DuelBot) -> some View {
        HStack(spacing: 6) {
            Image(bot.art)
                .resizable()
                .scaledToFill()
                .frame(width: 28, height: 28)
                .clipShape(Circle())
            Text(verbatim: "\(botScore)")
                .font(.figtree(15, .bold))
                .foregroundStyle(Color.ink)
                .contentTransition(.numericText())
            if botAnswered && phase == .question {
                Image(systemName: "checkmark.circle.fill")
                    .foregroundStyle(Color.muted)
                    .transition(.scale)
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 4)
        .background(Capsule().fill(Color.mist))
        .accessibilityElement(children: .combine)
    }

    private func answerButton(_ question: DuelQuestion, _ choice: Int) -> some View {
        let revealing = phase == .reveal
        let isRight = choice == question.answer
        let isChosen = chosen == choice
        let fill: Color = {
            guard revealing else { return Color.white }
            if isRight { return Color(hex: 0xE3F5EA) }
            if isChosen { return Color(hex: 0xFDE5D6) }
            return Color.white
        }()
        let stroke: Color = {
            guard revealing else { return Color.line }
            if isRight { return Color(hex: 0x2E9E5B) }
            if isChosen { return Color.coral }
            return Color.line
        }()
        return Button {
            answer(choice)
        } label: {
            HStack(spacing: 12) {
                Text(question.choices[choice])
                    .font(.figtree(16, .semibold))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
                if revealing && isRight {
                    Image(systemName: "checkmark.circle.fill").foregroundStyle(Color(hex: 0x2E9E5B))
                } else if revealing && isChosen {
                    Image(systemName: "xmark.circle.fill").foregroundStyle(Color.coral)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity, minHeight: 54, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(fill))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(stroke, lineWidth: 2))
        }
        .buttonStyle(PressStyle())
        .disabled(revealing)
    }

    private func revealCard(_ question: DuelQuestion) -> some View {
        let right = chosen == question.answer
        return VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Image(right ? "mascot_cheer" : "mascot_think")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 54, height: 54)
                VStack(alignment: .leading, spacing: 2) {
                    Text(right ? tr("Well done!") : (chosen == -1 ? tr("Time's up!") : tr("Not quite")))
                        .font(.figtree(18, .bold))
                        .foregroundStyle(right ? Color(hex: 0x2E9E5B) : Color.coral)
                    if right {
                        Text(tr("+%@ points", "\(lastPoints)"))
                            .font(.figtree(14, .semibold))
                            .foregroundStyle(Color.muted)
                    } else {
                        Text(tr("The answer: %@", question.choices[question.answer]))
                            .font(.figtree(14, .semibold))
                            .foregroundStyle(Color.ink)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
            if !question.explanation.isEmpty {
                Text(question.explanation)
                    .font(.figtree(15))
                    .foregroundStyle(Color.ink)
                    .lineSpacing(3)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
    }

    // MARK: Result

    private var outcome: DuelRecord.Outcome? {
        switch setup.kind {
        case .bot:
            if myScore > botScore { return .win }
            if myScore < botScore { return .loss }
            return .draw
        case .friend:
            guard let duel else { return nil }
            return Self.outcome(of: duel)
        }
    }

    private static func outcome(of duel: FriendDuel) -> DuelRecord.Outcome? {
        guard duel.isDone else { return nil }
        if duel.winner == nil { return .draw }
        return duel.won(by: duel.me?.userID) ? .win : .loss
    }

    private var result: some View {
        ScrollView {
            VStack(spacing: 20) {
                let ending = self.outcome
                Image(ending == .win ? "mascot_cheer" : (ending == .loss ? "mascot_zen" : "mascot_think"))
                    .resizable()
                    .scaledToFit()
                    .frame(height: 140)
                    .padding(.top, 10)
                Text(title(for: ending))
                    .font(.slab(32))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                scoreBoard
                if let delta = trophiesDelta, ending != nil {
                    HStack(spacing: 6) {
                        Image(systemName: "trophy.fill").foregroundStyle(Color.sunYellow)
                        Text(verbatim: delta >= 0 ? "+\(delta)" : "\(delta)")
                            .font(.figtree(20, .bold))
                            .foregroundStyle(delta >= 0 ? Color(hex: 0x2E9E5B) : Color.coral)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(Capsule().fill(Color.mist))
                }
                Text(tr("%@ right answers out of %@", "\(myRight)", "\(questions.count)"))
                    .font(.figtree(15))
                    .foregroundStyle(Color.muted)
                friendFollowUp
                VStack(spacing: 10) {
                    if rematchAvailable {
                        PrimaryButton(title: "Rematch", enabled: !rematching) { rematch() }
                    }
                    Button {
                        close(nil)
                    } label: {
                        Text(tr("Back to duels"))
                            .font(.figtree(16, .semibold))
                            .foregroundStyle(Color.brandBlue)
                            .frame(maxWidth: .infinity)
                            .frame(height: 50)
                    }
                }
                .padding(.top, 6)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 30)
        }
    }

    private func title(for outcome: DuelRecord.Outcome?) -> String {
        switch outcome {
        case .win: return tr("Victory!")
        case .loss: return tr("So close!")
        case .draw: return tr("A draw!")
        case nil: return tr("Well played!")
        }
    }

    private var scoreBoard: some View {
        HStack(spacing: 0) {
            scoreColumn(name: tr("You"), score: "\(myScore)", highlight: true)
            Rectangle().fill(Color.line).frame(width: 2, height: 54)
            switch setup.kind {
            case .bot(let bot, _):
                scoreColumn(name: bot.name, score: "\(botScore)", highlight: false)
            case .friend:
                scoreColumn(name: duel?.them?.shownName ?? tr("Your friend"),
                            score: duel?.theirScore.map { "\($0)" } ?? "?", highlight: false)
            }
        }
        .padding(.vertical, 14)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.mist))
    }

    private func scoreColumn(name: String, score: String, highlight: Bool) -> some View {
        VStack(spacing: 4) {
            Text(score)
                .font(.figtree(34, .bold))
                .foregroundStyle(highlight ? Color.brandBlue : Color.ink)
            Text(name)
                .font(.figtree(14, .semibold))
                .foregroundStyle(Color.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
    }

    /// After a friend duel: the score is being sent, or waiting for them, or the link to share.
    @ViewBuilder
    private var friendFollowUp: some View {
        if case .friend = setup.kind {
            if submitting {
                ProgressView(tr("Sending your score…"))
                    .tint(Color.brandBlue)
            } else if submitFailed {
                VStack(spacing: 8) {
                    Text(tr("Your score couldn't be sent."))
                        .font(.figtree(15, .semibold))
                        .foregroundStyle(Color.coral)
                    Button(tr("Try again")) { submit() }
                        .font(.figtree(16, .bold))
                }
            } else if let duel, !duel.isDone {
                VStack(spacing: 14) {
                    if duel.them == nil {
                        Text(tr("Now challenge someone with the same questions!"))
                            .font(.figtree(16, .semibold))
                            .multilineTextAlignment(.center)
                        QRCard(url: duel.link, caption: tr("Scan to play the same questions. The highest score wins."))
                    } else {
                        Text(tr("Waiting for %@ to play. You'll see who won here.", duel.them?.shownName ?? ""))
                            .font(.figtree(15))
                            .foregroundStyle(Color.muted)
                            .multilineTextAlignment(.center)
                    }
                    ShareLink(item: duel.link,
                              message: Text(tr("I scored %@ on Bovary. Can you beat me? Same questions, highest score wins.", "\(myScore)"))) {
                        Label(tr("Send the link"), systemImage: "square.and.arrow.up")
                            .font(.figtree(17, .semibold))
                            .foregroundStyle(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 54)
                            .background(Capsule().fill(Color.brandBlue))
                    }
                    .buttonStyle(PressStyle())
                }
            }
        }
    }

    private var rematchAvailable: Bool {
        switch setup.kind {
        case .bot: return true
        case .friend: return duel?.isDone == true && duel?.them != nil
        }
    }

    // MARK: Flow

    private func prepare() {
        guard questions.isEmpty else { return }
        questions = DuelQuestionBuilder.make(seed: setup.seed, count: setup.questionCount)
    }

    private func begin() {
        Haptics.page()
        withAnimation(.easeOut(duration: 0.3)) {
            phase = .question
        }
        startQuestion()
    }

    private func startQuestion() {
        chosen = nil
        elapsed = 0
        botAnswered = false
        started = Date()
    }

    private func tick() {
        guard phase == .question else { return }
        elapsed = Date().timeIntervalSince(started)
        let script = botScript
        if bot != nil, script.indices.contains(index), !botAnswered, elapsed >= script[index].seconds {
            withAnimation(.spring(response: 0.3)) { botAnswered = true }
        }
        if elapsed >= DuelScoring.timeLimit {
            answer(-1)
        }
    }

    private func answer(_ choice: Int) {
        guard phase == .question, let question = current else { return }
        let seconds = min(elapsed, DuelScoring.timeLimit)
        let right = choice == question.answer
        let points = DuelScoring.points(right: right, seconds: seconds)
        chosen = choice
        lastPoints = points
        myAnswers.append(choice)
        if right {
            myRight += 1
            Haptics.success()
        } else {
            Haptics.error()
        }
        let script = botScript
        var botPoints = 0
        if bot != nil, script.indices.contains(index) {
            botPoints = DuelScoring.points(right: script[index].right, seconds: script[index].seconds)
        }
        withAnimation(.spring(response: 0.4, dampingFraction: 0.85)) {
            myScore += points
            botScore += botPoints
            botAnswered = true
            phase = .reveal
        }
    }

    private func advance() {
        Haptics.page()
        if index + 1 < questions.count {
            withAnimation(.easeInOut(duration: 0.25)) {
                index += 1
                phase = .question
            }
            startQuestion()
        } else {
            finish()
        }
    }

    private func finish() {
        withAnimation(.easeInOut(duration: 0.3)) { phase = .result }
        switch setup.kind {
        case .bot(let bot, _):
            if let outcome {
                trophiesDelta = DuelRecord.shared.record(outcome, againstBot: true)
                recorded = true
                Progression.shared.add(outcome == .win ? 30 : 15, source: "duel")
                Analytics.track("duel_finish", ["mode": "bot", "bot": bot.id, "score": myScore,
                                                "opponent": botScore, "outcome": "\(outcome)"])
                if outcome == .win { Haptics.success() }
            }
        case .friend(let initial):
            duel = initial
            submit()
        }
    }

    private func submit() {
        guard case .friend(let initial) = setup.kind else { return }
        submitting = true
        submitFailed = false
        Task {
            do {
                let updated = try await DuelService.shared.submit(duel: duel ?? initial, score: myScore, answers: myAnswers)
                duel = updated
                submitting = false
                if updated.isDone, !recorded, let outcome = Self.outcome(of: updated) {
                    recorded = true
                    DuelRecord.shared.record(outcome, againstBot: false, countTrophies: false)
                    trophiesDelta = updated.myTrophiesDelta
                    Progression.shared.add(outcome == .win ? 30 : 15, source: "duel")
                    if outcome == .win { Haptics.success() }
                } else if !recorded {
                    Progression.shared.add(15, source: "duel")
                    recorded = true
                }
                Analytics.track("duel_finish", ["mode": "friend", "score": myScore, "done": updated.isDone])
            } catch {
                submitting = false
                submitFailed = true
            }
        }
    }

    private func rematch() {
        switch setup.kind {
        case .bot(let bot, _):
            close(DuelMatchSetup(kind: .bot(bot, league: DuelRecord.shared.league.id),
                                 seed: DuelQuestionBuilder.newSeed()))
        case .friend:
            guard let them = duel?.them else { return }
            rematching = true
            Task {
                do {
                    let next = try await DuelService.shared.create(opponent: them.userID)
                    rematching = false
                    close(DuelMatchSetup(kind: .friend(next), seed: UInt64(bitPattern: next.seed)))
                } catch {
                    rematching = false
                }
            }
        }
    }

    /// Leaving halfway: against a bot it is a loss; against a friend the
    /// score so far is sent.
    private func quit() {
        switch setup.kind {
        case .bot:
            DuelRecord.shared.record(.loss, againstBot: true)
            close(nil)
        case .friend(let initial):
            let score = myScore
            let answers = myAnswers
            Task { _ = try? await DuelService.shared.submit(duel: duel ?? initial, score: score, answers: answers) }
            close(nil)
        }
    }
}
