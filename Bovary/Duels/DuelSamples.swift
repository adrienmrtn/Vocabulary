import SwiftUI

/// Made-up duels for the screens CI opens to take its pictures (`-screenshotScreen duelhome`…):
/// no account, no server. Never shown to a member.
enum DuelSamples {
    private static let table: [(Int, String, String, Int)] = [
        (1, "aesop", "Aesop", 0),
        (2, "homer", "Homer", 100),
        (3, "sappho", "Sappho", 200),
        (4, "virgil", "Virgil", 300),
        (5, "ovid", "Ovid", 400),
        (6, "murasaki", "Murasaki", 500),
        (7, "dante", "Dante", 650),
        (8, "petrarch", "Petrarch", 800),
        (9, "chaucer", "Chaucer", 950),
        (10, "rabelais", "Rabelais", 1100),
        (11, "montaigne", "Montaigne", 1300),
        (12, "cervantes", "Cervantes", 1500),
        (13, "shakespeare", "Shakespeare", 1700),
        (14, "moliere", "Molière", 1900),
        (15, "la_fontaine", "La Fontaine", 2100),
        (16, "goethe", "Goethe", 2350),
        (17, "austen", "Austen", 2600),
        (18, "pushkin", "Pushkin", 2850),
        (19, "balzac", "Balzac", 3100),
        (20, "hugo", "Hugo", 3400),
        (21, "andersen", "Andersen", 3700),
        (22, "dickens", "Dickens", 4000),
        (23, "baudelaire", "Baudelaire", 4300),
        (24, "dostoevsky", "Dostoevsky", 4650),
        (25, "tolstoy", "Tolstoy", 5000),
        (26, "flaubert", "Flaubert", 5400),
        (27, "woolf", "Woolf", 5800),
        (28, "borges", "Borges", 6200),
        (29, "camus", "Camus", 6600),
        (30, "bovary", "Bovary", 7000),
    ]

    static let leagues: [DuelLeague] = table.map { row in
        DuelLeague(position: row.0, slug: row.1, name: row.2, minTrophies: row.3,
                   backgroundURL: nil, thumbURL: nil, accentHex: "#3259AE")
    }

    static let opponent = DuelOpponent(handle: "clara_lit", countryCode: "FR", avatarId: Avatars.all.last,
                                       trophies: 612, leaguePosition: 5)

    static let player = DuelPlayerIdentity(handle: "emma", avatarId: Avatars.all.first, trophies: trophies)

    /// Halfway through the fourth league.
    static let trophies = (leagues[3].minTrophies + leagues[4].minTrophies) / 2

    static let profile = DuelProfile(trophies: trophies, bestTrophies: trophies + 24, games: 18, wins: 12,
                                     losses: 6, winStreak: 3, bestWinStreak: 5, leaguePosition: 4)

    static let home = DuelHome(handle: "emma", profile: profile, leagues: leagues, recent: [
        DuelRecentMatch(matchId: UUID(), opponent: opponent, won: true, abandoned: false,
                        playerScore: 14, opponentScore: 11, trophiesDelta: 28),
        DuelRecentMatch(matchId: UUID(), opponent: opponent, won: false, abandoned: false,
                        playerScore: 9, opponentScore: 12, trophiesDelta: -18),
    ])

    /// Questions made from the words of the app's language.
    private static let questions: [DuelQuestion] = Catalog.all.prefix(6).enumerated().map { offset, word in
        let others = Catalog.all.dropFirst(10 + offset * 3).prefix(3).map(\.meaning)
        return DuelQuestion(id: "sample\(offset)", kind: .mcq, subject: "meanings", prompt: "word_meaning",
                            question: word.text, detail: nil, options: [word.meaning] + others, correctIndex: 0,
                            imageURL: nil, imageCredit: nil, sliderMin: nil, sliderMax: nil, sliderStep: nil,
                            correctValue: nil, unit: nil, explanation: nil, timeLimitMs: 25_000)
    }

    static let match: DuelMatch = {
        let bot = questions.prefix(5).map { _ in DuelBotAnswer(correct: true, choice: 0, value: nil, timeMs: 21_000) }
        let mixed = DuelRoundPlan(number: 1, kind: .mixed, picker: nil, subject: nil,
                                  questions: Array(questions.prefix(5)), bot: Array(bot), options: nil)
        let options = ["meanings", "e_gap", "q_tf"].map {
            DuelRoundOption(subject: $0, questions: Array(questions.prefix(5)), bot: Array(bot))
        }
        let pick = DuelRoundPlan(number: 1, kind: .pick, picker: "me", subject: nil, questions: nil, bot: nil, options: options)
        let first = UserDefaults.standard.bool(forKey: "screenshotDuelPick") ? pick : mixed
        return DuelMatch(matchId: UUID(), opponent: opponent, rounds: [first, mixed, mixed, mixed],
                         tiebreak: questions[5], tiebreakBot: nil, searchMs: 1000)
    }()

    static let summary = DuelSummary(match: match, playerScore: 14, opponentScore: 11, won: true, abandoned: false,
                                     tiebreak: false, answers: [])

    static let result = DuelResult(matchId: match.matchId, won: true, abandoned: false, playerScore: 14,
                                   opponentScore: 11, tiebreak: false, trophiesBefore: trophies - 28,
                                   trophiesDelta: 28, trophiesAfter: trophies, leagueBefore: 4, leagueAfter: 4,
                                   profile: profile)
}
