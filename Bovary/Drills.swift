import SwiftUI
import Foundation

// MARK: - The exercises' questions

/// The questions only the exercises of Practice ask, built from the words
/// and expressions of the member's language: nothing is written for them.
enum DrillQuestions {
    /// Three words close in meaning and one stranger among them.
    static func oddOne(_ word: Word) -> LevelQuestion? {
        let close = word.synonyms.filter { $0 != word.text }
        guard close.count >= 2 else { return nil }
        let friends = Array(close.prefix(2))
        let intruder = LevelQuestions.distractors(word, count: 4).map(\.text).first {
            !close.contains($0) && $0 != word.text
        }
        guard let intruder else { return nil }
        return LevelQuestion(kind: .oddOne, word: word, bubble: tr("Which one doesn't belong?"),
                             prompt: tr("Three of these words share a meaning. Find the one that doesn't."),
                             options: ([word.text] + friends + [intruder]).shuffled(), answer: intruder)
    }

    /// The word's own sentence with a plainer word in its place: which finer
    /// word could take it back?
    static func sayBetter(_ word: Word, choices: Int) -> LevelQuestion? {
        guard let plain = word.synonyms.first(where: { $0 != word.text }),
              let sentence = LevelQuestions.blanked(word.example, word: word, mark: Quotes.wrap(plain))
        else { return nil }
        return LevelQuestion(kind: .sayBetter, word: word,
                             bubble: tr("Say it better: which word could replace the one in quotes?"),
                             prompt: sentence, options: LevelQuestions.wordOptions(word, choices: max(choices, 3)),
                             answer: word.text)
    }

    /// The word in its own sentence, or slipped into another word's sentence.
    static func wellUsed(_ word: Word) -> LevelQuestion? {
        let yes = tr("Well used")
        let no = tr("Misused")
        let mark = Quotes.wrap(word.text)
        if Bool.random() {
            let other = LevelQuestions.distractors(word, count: 6).first {
                LevelQuestions.blanked($0.example, word: $0) != nil
            }
            if let other, let wrong = LevelQuestions.blanked(other.example, word: other, mark: mark) {
                return LevelQuestion(kind: .wellUsed, word: word, bubble: tr("Is “%@” well used here?", word.text),
                                     prompt: wrong, options: [yes, no], answer: no)
            }
        }
        guard let right = LevelQuestions.blanked(word.example, word: word, mark: mark) else { return nil }
        return LevelQuestion(kind: .wellUsed, word: word, bubble: tr("Is “%@” well used here?", word.text),
                             prompt: right, options: [yes, no], answer: yes)
    }

    /// What an expression of the language means, among the meanings of others.
    static func idiom(_ idiom: Idiom) -> LevelQuestion? {
        let others = ExpressionCatalog.all.filter { $0.id != idiom.id && $0.meaning != idiom.meaning }
            .shuffled().prefix(3).map(\.meaning)
        guard others.count == 3 else { return nil }
        return LevelQuestion(kind: .idiom, word: nil, bubble: tr("What does this expression mean?"),
                             prompt: Quotes.wrap(idiom.expression), options: (others + [idiom.meaning]).shuffled(),
                             answer: idiom.meaning, idiom: idiom)
    }
}

// MARK: - Missed words

/// The words missed lately, the latest first: in games, levels and duels.
/// A word leaves the list the next time it is answered right.
final class MissedWords: ObservableObject {
    static let shared = MissedWords()

    private static let key = "missedWords"
    private static let capacity = 60

    @Published private(set) var lemmas: [String]

    private init() {
        lemmas = UserDefaults.standard.stringArray(forKey: MissedWords.key) ?? []
    }

    /// The missed words that still exist in the language's catalogue.
    var words: [Word] {
        lemmas.compactMap { Catalog.word(for: $0) }
    }

    var count: Int { words.count }

    func note(_ lemma: String, correct: Bool) {
        var list = lemmas.filter { $0 != lemma }
        if !correct { list.insert(lemma, at: 0) }
        list = Array(list.prefix(MissedWords.capacity))
        guard list != lemmas else { return }
        lemmas = list
        UserDefaults.standard.set(list, forKey: MissedWords.key)
    }

    /// A question of a duel: the word it is about, when the catalogue has it.
    func note(duel question: DuelQuestion, correct: Bool) {
        var texts = [question.question]
        if let options = question.options, let index = question.correctIndex, options.indices.contains(index) {
            texts.append(options[index])
        }
        guard let word = texts.lazy.compactMap({ Catalog.word(for: $0) }).first else { return }
        note(word.text, correct: correct)
    }

    func reset() {
        lemmas = []
        UserDefaults.standard.removeObject(forKey: MissedWords.key)
    }
}

// MARK: - Answer card for an expression

/// The answer in full for an expression: what it means and how it was born.
struct IdiomRevealCard: View {
    let idiom: Idiom
    let right: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(idiom.expression)
                .font(.serif(28))
                .fixedSize(horizontal: false, vertical: true)
            Text(idiom.meaning)
                .font(.serif(20, weight: .medium))
                .lineSpacing(2)
                .fixedSize(horizontal: false, vertical: true)
            if !idiom.hook.isEmpty {
                block(tr("Origin"), symbol: "hourglass", color: .amber, text: idiom.hook)
            }
            if !idiom.today.isEmpty {
                block(tr("Today"), symbol: "text.bubble.fill", color: .brandBlue, text: idiom.today)
            }
        }
        .foregroundStyle(Color.ink)
        .padding(20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 26, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous)
            .strokeBorder(right ? Color.lagoon : Color.line, lineWidth: 2))
    }

    private func block(_ title: String, symbol: String, color: Color, text: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 6) {
                Image(systemName: symbol).font(.system(size: 13, weight: .bold))
                Text(title.uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(1.2)
            }
            .foregroundStyle(color)
            Text(text)
                .font(.figtree(16))
                .lineSpacing(2)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

// MARK: - Practice tiles

/// An exercise of the grid: its symbol and its name.
struct ExerciseTile: View {
    let mode: GameMode

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Image(systemName: mode.symbol)
                .font(.system(size: 22, weight: .semibold))
                .foregroundStyle(Color.brandBlue)
                .frame(width: 40, height: 40)
                .background(Circle().fill(Color.blueTint))
                .padding(.bottom, 4)
            Text(tr(mode.title))
                .font(.slab(17))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
            Text(tr(mode.rule))
                .font(.figtree(12, .medium))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.leading)
                .lineLimit(2, reservesSpace: true)
                .minimumScaleFactor(0.85)
        }
        .padding(14)
        .frame(maxWidth: .infinity, minHeight: 128, alignment: .topLeading)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Color.line, lineWidth: 1.5))
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.line).offset(y: 3))
        .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        .accessibilityElement(children: .combine)
        .accessibilityHint(tr(mode.rule))
    }
}

extension GameMode {
    /// The symbol of an exercise in the grid.
    var symbol: String {
        switch self {
        case .define: return "book.closed"
        case .rightWord: return "scope"
        case .oddOne: return "circle.grid.2x2"
        case .fillGap: return "text.insert"
        case .sayBetter: return "pencil.and.scribble"
        case .wellUsed: return "text.badge.checkmark"
        case .trueOrFalse: return "checkmark.seal"
        case .wellSaid: return "quote.bubble"
        case .pair: return "rectangle.2.swap"
        case .quotes: return "quote.opening"
        case .warmup: return "timer"
        case .missed: return "arrow.counterclockwise"
        default: return "gamecontroller"
        }
    }
}
