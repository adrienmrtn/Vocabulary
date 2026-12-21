import SwiftUI
import UIKit
import CoreImage.CIFilterBuiltins

// MARK: - The Duels tab

/// The duels: the member's league and record, a quick duel against one of
/// Bovary's writers (bots, said so), duels with friends by link, QR code or
/// from the list, and the friends themselves.
struct DuelsView: View {
    @ObservedObject private var record = DuelRecord.shared
    @ObservedObject private var service = DuelService.shared

    @State private var match: DuelMatchSetup?
    @State private var sheet: DuelSheet?
    @State private var busy = false
    @State private var message: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    header
                    DuelLeagueCard(trophies: record.stats.trophies)
                    playButtons
                    if !service.myTurn.isEmpty {
                        section(tr("Your turn")) {
                            ForEach(service.myTurn) { duel in
                                DuelRow(duel: duel) { play(duel) }
                            }
                        }
                    }
                    if !service.received.isEmpty {
                        section(tr("Friend requests")) {
                            ForEach(service.received) { card in
                                RequestRow(card: card)
                            }
                        }
                    }
                    friendsSection
                    if !service.waiting.isEmpty {
                        section(tr("Waiting for them")) {
                            ForEach(service.waiting) { duel in
                                DuelRow(duel: duel) { sheet = .share(duel) }
                            }
                        }
                    }
                    if !service.finished.isEmpty {
                        section(tr("Last duels")) {
                            ForEach(service.finished.prefix(8)) { duel in
                                DuelRow(duel: duel) {}
                            }
                        }
                    }
                    recordCard
                }
                .padding(.horizontal, 20)
                .padding(.top, 8)
                .padding(.bottom, 40)
            }
            .scrollIndicators(.hidden)
            .background(Color.white)
            .refreshable { await service.refresh() }
            .navigationBarHidden(true)
        }
        .task { await service.refresh() }
        .onAppear { handlePendingLink() }
        .onChange(of: service.pendingLink) { _, _ in handlePendingLink() }
        .fullScreenCover(item: $match) { setup in
            DuelMatchView(setup: setup) { next in
                match = nil
                if let next {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { match = next }
                }
            }
        }
        .sheet(item: $sheet) { sheet in
            switch sheet {
            case .addFriend: AddFriendSheet()
            case .share(let duel): ShareDuelSheet(duel: duel)
            case .join: JoinDuelSheet { setup in
                self.sheet = nil
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.45) { match = setup }
            }
            }
        }
        .overlay(alignment: .bottom) {
            if let message {
                Text(message)
                    .font(.figtree(15, .semibold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .background(Capsule().fill(Color.ink))
                    .padding(.bottom, 24)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .onTapGesture { self.message = nil }
            }
        }
        .animation(.easeOut(duration: 0.25), value: message)
    }

    // MARK: Parts

    private var header: some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 4) {
                Text(tr("Duels"))
                    .font(.slab(32))
                    .foregroundStyle(Color.ink)
                Text(tr("Words, speeches, quotes and expressions: who knows more?"))
                    .font(.figtree(15))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 8)
            Image("mascot_cheer")
                .resizable()
                .scaledToFit()
                .frame(width: 76, height: 76)
                .accessibilityHidden(true)
        }
        .padding(.top, 8)
    }

    private var playButtons: some View {
        VStack(spacing: 12) {
            Button {
                Haptics.tap()
                startBotDuel()
            } label: {
                HStack(spacing: 14) {
                    Image("obj_trophy")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 48, height: 48)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(tr("Quick duel"))
                            .font(.figtree(20, .bold))
                        Text(tr("Against a great writer, played by Bovary"))
                            .font(.figtree(14))
                            .opacity(0.85)
                            .multilineTextAlignment(.leading)
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "play.fill")
                        .font(.system(size: 18, weight: .bold))
                }
                .foregroundStyle(.white)
                .padding(18)
                .frame(maxWidth: .infinity)
                .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.brandBlue))
                .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.blueDark).offset(y: 4))
            }
            .buttonStyle(PressStyle())

            HStack(spacing: 12) {
                smallAction(tr("Challenge a friend"), art: "obj_letter") { challengeAnyone() }
                smallAction(tr("Join a duel"), art: "obj_magnifier") { sheet = .join }
            }
        }
    }

    private func smallAction(_ title: String, art: String, action: @escaping () -> Void) -> some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            VStack(spacing: 8) {
                Image(art)
                    .resizable()
                    .scaledToFit()
                    .frame(height: 40)
                Text(title)
                    .font(.figtree(15, .semibold))
                    .foregroundStyle(Color.ink)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .minimumScaleFactor(0.8)
            }
            .padding(.vertical, 14)
            .padding(.horizontal, 8)
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.blueTint))
            .overlay {
                if busy { ProgressView().tint(Color.brandBlue) }
            }
        }
        .buttonStyle(PressStyle())
        .disabled(busy)
    }

    private var friendsSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(tr("Friends"))
                    .font(.figtree(20, .bold))
                    .foregroundStyle(Color.ink)
                Spacer()
                Button {
                    Haptics.tap()
                    sheet = .addFriend
                } label: {
                    Label(tr("Add"), systemImage: "person.badge.plus")
                        .font(.figtree(15, .semibold))
                        .foregroundStyle(Color.brandBlue)
                }
            }
            switch service.availability {
            case .unavailable:
                infoCard(art: "mascot_think", title: tr("Friend duels are coming very soon."),
                         text: tr("Meanwhile, train against the great writers: your trophies are kept."))
            case .offline where service.me == nil:
                infoCard(art: "mascot_think", title: tr("You're offline"),
                         text: tr("Connect to the internet to duel your friends."))
            default:
                if service.friends.isEmpty {
                    Button {
                        Haptics.tap()
                        sheet = .addFriend
                    } label: {
                        infoCard(art: "mascot_wave", title: tr("Duel your friends"),
                                 text: tr("Send them your link or let them scan your QR code."))
                    }
                    .buttonStyle(PressStyle())
                } else {
                    VStack(spacing: 10) {
                        ForEach(service.friends) { friend in
                            FriendRow(card: friend) { challenge(friend) }
                        }
                    }
                }
            }
        }
    }

    private func infoCard(art: String, title: String, text: String) -> some View {
        HStack(spacing: 14) {
            Image(art)
                .resizable()
                .scaledToFit()
                .frame(width: 60, height: 60)
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.figtree(16, .bold))
                    .foregroundStyle(Color.ink)
                    .fixedSize(horizontal: false, vertical: true)
                Text(text)
                    .font(.figtree(14))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 20, style: .continuous).fill(Color.mist))
    }

    private var recordCard: some View {
        let stats = record.stats
        return VStack(alignment: .leading, spacing: 12) {
            Text(tr("Your record"))
                .font(.figtree(20, .bold))
                .foregroundStyle(Color.ink)
            HStack(spacing: 10) {
                statTile(value: "\(stats.wins)", label: tr("Wins"), color: Color(hex: 0x2E9E5B))
                statTile(value: "\(stats.losses)", label: tr("Losses"), color: Color.coral)
                statTile(value: "\(stats.bestStreak)", label: tr("Best streak"), color: Color.brandBlue)
                statTile(value: "\(stats.bestTrophies)", label: tr("Best"), color: Color.sunYellow)
            }
        }
    }

    private func statTile(value: String, label: String, color: Color) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.figtree(22, .bold))
                .foregroundStyle(color)
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(label)
                .font(.figtree(12, .semibold))
                .foregroundStyle(Color.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .padding(.vertical, 12)
        .frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.mist))
    }

    private func section<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title)
                .font(.figtree(20, .bold))
                .foregroundStyle(Color.ink)
            content()
        }
    }

    // MARK: Actions

    private func startBotDuel() {
        let league = record.league.id
        let pool = DuelBot.all
        let bot = pool[Int.random(in: 0..<pool.count)]
        let seed = DuelQuestionBuilder.newSeed()
        match = DuelMatchSetup(kind: .bot(bot, league: league), seed: seed)
        Analytics.track("duel_start", ["mode": "bot", "bot": bot.id])
    }

    private func challengeAnyone() {
        Task { await create(opponent: nil) }
    }

    private func challenge(_ friend: DuelCard) {
        Task { await create(opponent: friend.userID) }
    }

    private func create(opponent: UUID?) async {
        busy = true
        defer { busy = false }
        do {
            let duel = try await service.create(opponent: opponent)
            match = DuelMatchSetup(kind: .friend(duel), seed: UInt64(bitPattern: duel.seed))
            Analytics.track("duel_start", ["mode": opponent == nil ? "link" : "friend"])
        } catch {
            show(error.localizedDescription)
        }
    }

    private func play(_ duel: FriendDuel) {
        guard duel.language == Translations.language.rawValue else {
            show(tr("This duel is in another language. Switch your learning language to play it."))
            return
        }
        match = DuelMatchSetup(kind: .friend(duel), seed: UInt64(bitPattern: duel.seed))
    }

    private func handlePendingLink() {
        guard let target = service.pendingLink else { return }
        service.pendingLink = nil
        switch target {
        case .duel(let code):
            Task {
                do {
                    let duel = try await service.join(code: code)
                    if duel.myTurn {
                        play(duel)
                    } else {
                        show(tr("You've already played this duel."))
                    }
                } catch {
                    show(error.localizedDescription)
                }
            }
        case .friend(let code):
            Task {
                do {
                    let card = try await service.addFriend(code: code)
                    show(tr("%@ is now your friend!", card.shownName))
                } catch {
                    show(error.localizedDescription)
                }
            }
        }
    }

    private func show(_ text: String) {
        message = text
        Haptics.error()
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.5) {
            if message == text { message = nil }
        }
    }
}

enum DuelSheet: Identifiable {
    case addFriend
    case join
    case share(FriendDuel)

    var id: String {
        switch self {
        case .addFriend: return "add"
        case .join: return "join"
        case .share(let duel): return "share-\(duel.id)"
        }
    }
}

// MARK: - League card

struct DuelLeagueCard: View {
    let trophies: Int

    var body: some View {
        let league = DuelLeague.of(trophies)
        let next = league.next
        let progress: Double = {
            guard let next else { return 1 }
            let span = Double(next.minTrophies - league.minTrophies)
            return min(1, max(0, Double(trophies - league.minTrophies) / span))
        }()
        return HStack(spacing: 16) {
            ZStack {
                Circle().fill(league.color.opacity(0.16))
                Image(league.art)
                    .resizable()
                    .scaledToFit()
                    .padding(12)
            }
            .frame(width: 74, height: 74)
            VStack(alignment: .leading, spacing: 6) {
                Text(tr(league.name))
                    .font(.figtree(18, .bold))
                    .foregroundStyle(Color.ink)
                HStack(spacing: 6) {
                    Image(systemName: "trophy.fill")
                        .foregroundStyle(Color.sunYellow)
                    Text("\(trophies)")
                        .font(.figtree(17, .bold))
                        .foregroundStyle(Color.ink)
                        .contentTransition(.numericText())
                }
                GeometryReader { proxy in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.line)
                        Capsule().fill(league.color).frame(width: max(8, proxy.size.width * progress))
                    }
                }
                .frame(height: 8)
                if let next {
                    Text(tr("%@ trophies to the %@", "\(next.minTrophies - trophies)", tr(next.name)))
                        .font(.figtree(13))
                        .foregroundStyle(Color.muted)
                        .lineLimit(2)
                } else {
                    Text(tr("The highest league. Bravo!"))
                        .font(.figtree(13))
                        .foregroundStyle(Color.muted)
                }
            }
        }
        .padding(18)
        .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(Color.white))
        .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).stroke(Color.line, lineWidth: 2))
    }
}

// MARK: - Rows

struct DuelAvatar: View {
    /// A member's card, or nil for an open seat.
    let card: DuelCard?
    var size: CGFloat = 44

    var body: some View {
        ZStack {
            Circle().fill(Color.blueTint)
            if let card {
                Text(String(card.shownName.replacingOccurrences(of: "@", with: "").prefix(1)).uppercased())
                    .font(.slab(size * 0.42))
                    .foregroundStyle(Color.brandBlue)
            } else {
                Image(systemName: "questionmark")
                    .font(.system(size: size * 0.38, weight: .bold))
                    .foregroundStyle(Color.brandBlue)
            }
        }
        .frame(width: size, height: size)
    }
}

struct FriendRow: View {
    let card: DuelCard
    let challenge: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            DuelAvatar(card: card)
            VStack(alignment: .leading, spacing: 2) {
                Text(card.shownName)
                    .font(.figtree(16, .semibold))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                HStack(spacing: 8) {
                    Label("\(card.trophies)", systemImage: "trophy.fill")
                        .labelStyle(.titleAndIcon)
                    if let mine = card.myWins, let theirs = card.theirWins, mine + theirs > 0 {
                        Text(verbatim: "\(mine) – \(theirs)")
                    }
                }
                .font(.figtree(13))
                .foregroundStyle(Color.muted)
            }
            Spacer(minLength: 8)
            Button {
                Haptics.tap()
                challenge()
            } label: {
                Text(tr("Duel"))
                    .font(.figtree(15, .bold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(Capsule().fill(Color.brandBlue))
            }
            .buttonStyle(PressStyle())
        }
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.mist))
        .contextMenu {
            Button(role: .destructive) {
                Task { await DuelService.shared.remove(card) }
            } label: {
                Label(tr("Remove"), systemImage: "person.badge.minus")
            }
        }
    }
}

struct RequestRow: View {
    let card: DuelCard

    var body: some View {
        HStack(spacing: 12) {
            DuelAvatar(card: card)
            Text(card.shownName)
                .font(.figtree(16, .semibold))
                .foregroundStyle(Color.ink)
                .lineLimit(1)
            Spacer(minLength: 8)
            Button {
                Task { await DuelService.shared.respond(to: card, accept: false) }
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(Color.muted)
                    .frame(width: 36, height: 36)
                    .background(Circle().fill(Color.white))
            }
            .accessibilityLabel(tr("Decline"))
            Button {
                Haptics.success()
                Task { await DuelService.shared.respond(to: card, accept: true) }
            } label: {
                Text(tr("Accept"))
                    .font(.figtree(15, .bold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 9)
                    .background(Capsule().fill(Color.brandBlue))
            }
        }
        .buttonStyle(PressStyle())
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.blueTint))
    }
}

struct DuelRow: View {
    let duel: FriendDuel
    let action: () -> Void

    private var status: (text: String, color: Color) {
        if duel.isDone {
            if duel.winner == nil { return (tr("Draw"), Color.muted) }
            return duel.won(by: duel.me?.userID)
                ? (tr("Won"), Color(hex: 0x2E9E5B))
                : (tr("Lost"), Color.coral)
        }
        if duel.myTurn { return (tr("Play"), Color.brandBlue) }
        if duel.them == nil { return (tr("Share the link"), Color.brandBlue) }
        return (tr("Their turn"), Color.muted)
    }

    var body: some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            HStack(spacing: 12) {
                DuelAvatar(card: duel.them)
                VStack(alignment: .leading, spacing: 2) {
                    Text(duel.them?.shownName ?? tr("Open duel"))
                        .font(.figtree(16, .semibold))
                        .foregroundStyle(Color.ink)
                        .lineLimit(1)
                    if let mine = duel.myScore {
                        Text(duel.theirScore.map { tr("%@ to %@", "\(mine)", "\($0)") } ?? tr("Your score: %@", "\(mine)"))
                            .font(.figtree(13))
                            .foregroundStyle(Color.muted)
                    } else {
                        Text(tr("%@ questions", "\(duel.questionCount)"))
                            .font(.figtree(13))
                            .foregroundStyle(Color.muted)
                    }
                }
                Spacer(minLength: 8)
                Text(status.text)
                    .font(.figtree(14, .bold))
                    .foregroundStyle(status.color)
            }
            .padding(12)
            .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(Color.mist))
        }
        .buttonStyle(PressStyle())
    }
}

// MARK: - QR code

struct QRCodeView: View {
    let text: String

    var body: some View {
        if let image = Self.make(text) {
            Image(uiImage: image)
                .interpolation(.none)
                .resizable()
                .scaledToFit()
                .accessibilityLabel(tr("QR code"))
        } else {
            Color.mist
        }
    }

    static func make(_ text: String) -> UIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scaled = output.transformed(by: CGAffineTransform(scaleX: 10, y: 10))
        let context = CIContext()
        guard let cgImage = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cgImage)
    }
}

/// A QR code on a white card with the brand's blue frame.
struct QRCard: View {
    let url: URL
    let caption: String

    var body: some View {
        VStack(spacing: 12) {
            QRCodeView(text: url.absoluteString)
                .frame(width: 200, height: 200)
                .padding(14)
                .background(RoundedRectangle(cornerRadius: 22, style: .continuous).fill(Color.white))
                .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).stroke(Color.brandBlue, lineWidth: 3))
            Text(caption)
                .font(.figtree(14))
                .foregroundStyle(Color.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

// MARK: - Sheets

struct AddFriendSheet: View {
    @ObservedObject private var service = DuelService.shared
    @Environment(\.dismiss) private var dismiss
    @State private var entry = ""
    @State private var result: String?
    @State private var failed = false
    @State private var working = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 22) {
                    if let code = service.me?.friendCode {
                        let url = DuelLinks.friendURL(code: code)
                        QRCard(url: url, caption: tr("Let a friend scan it with their camera: you become friends at once."))
                        if let handle = service.me?.handle {
                            Text(verbatim: "@\(handle)")
                                .font(.figtree(17, .bold))
                                .foregroundStyle(Color.ink)
                        }
                        ShareLink(item: url,
                                  message: Text(tr("Duel me on Bovary! Words, speeches, quotes: let's see who knows more."))) {
                            Label(tr("Share my link"), systemImage: "square.and.arrow.up")
                                .font(.figtree(17, .semibold))
                                .foregroundStyle(.white)
                                .frame(maxWidth: .infinity)
                                .frame(height: 54)
                                .background(Capsule().fill(Color.brandBlue))
                        }
                        .buttonStyle(PressStyle())
                    } else {
                        VStack(spacing: 10) {
                            Image("mascot_think").resizable().scaledToFit().frame(height: 110)
                            Text(service.availability == .unavailable
                                 ? tr("Friend duels are coming very soon.")
                                 : tr("Connect to the internet to duel your friends."))
                                .font(.figtree(16, .semibold))
                                .multilineTextAlignment(.center)
                        }
                        .padding(.vertical, 20)
                    }

                    VStack(alignment: .leading, spacing: 10) {
                        Text(tr("Add a friend"))
                            .font(.figtree(18, .bold))
                        Text(tr("Their name (@…) or their friend code."))
                            .font(.figtree(14))
                            .foregroundStyle(Color.muted)
                        HStack(spacing: 10) {
                            TextField(tr("@name or code"), text: $entry)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                                .font(.figtree(17))
                                .padding(.horizontal, 14)
                                .frame(height: 50)
                                .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.mist))
                            Button {
                                add()
                            } label: {
                                Group {
                                    if working {
                                        ProgressView().tint(.white)
                                    } else {
                                        Image(systemName: "arrow.right")
                                            .font(.system(size: 18, weight: .bold))
                                    }
                                }
                                .foregroundStyle(.white)
                                .frame(width: 50, height: 50)
                                .background(Circle().fill(Color.brandBlue))
                            }
                            .disabled(entry.trimmingCharacters(in: .whitespaces).count < 3 || working)
                        }
                        if let result {
                            Text(result)
                                .font(.figtree(14, .semibold))
                                .foregroundStyle(failed ? Color.coral : Color(hex: 0x2E9E5B))
                        }
                    }
                    if !service.sent.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(tr("Requests sent"))
                                .font(.figtree(16, .bold))
                            ForEach(service.sent) { card in
                                HStack {
                                    DuelAvatar(card: card, size: 34)
                                    Text(card.shownName).font(.figtree(15))
                                    Spacer()
                                    Text(tr("Pending")).font(.figtree(13)).foregroundStyle(Color.muted)
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                .padding(20)
            }
            .navigationTitle(tr("Friends"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr("Done")) { dismiss() }
                }
            }
        }
        .presentationDetents([.large])
        .task { if service.me == nil { await service.refresh() } }
    }

    private func add() {
        let text = entry.trimmingCharacters(in: .whitespacesAndNewlines)
        working = true
        Task {
            defer { working = false }
            do {
                let card: DuelCard
                if case .friend(let code)? = DuelLinks.parse(text: text), !text.hasPrefix("@") {
                    card = try await service.addFriend(code: code)
                    result = tr("%@ is now your friend!", card.shownName)
                } else {
                    card = try await service.requestFriend(handle: text)
                    result = tr("Request sent to %@.", card.shownName)
                }
                failed = false
                entry = ""
                Haptics.success()
            } catch {
                failed = true
                result = error.localizedDescription
                Haptics.error()
            }
        }
    }
}

/// After playing first: the link and the QR code that bring a friend in.
struct ShareDuelSheet: View {
    let duel: FriendDuel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    Text(duel.them == nil
                         ? tr("Who will take up your challenge?")
                         : tr("%@ has been challenged!", duel.them?.shownName ?? ""))
                        .font(.slab(26))
                        .multilineTextAlignment(.center)
                    if let score = duel.myScore {
                        Text(tr("Your score: %@", "\(score)"))
                            .font(.figtree(17, .semibold))
                            .foregroundStyle(Color.brandBlue)
                    }
                    QRCard(url: duel.link, caption: tr("Scan to play the same questions. The highest score wins."))
                    ShareLink(item: duel.link,
                              message: Text(tr("I challenge you on Bovary! Same questions, highest score wins."))) {
                        Label(tr("Send the link"), systemImage: "square.and.arrow.up")
                            .font(.figtree(17, .semibold))
                            .foregroundStyle(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 54)
                            .background(Capsule().fill(Color.brandBlue))
                    }
                    .buttonStyle(PressStyle())
                    Text(tr("Code: %@", duel.code))
                        .font(.figtree(15, .semibold))
                        .foregroundStyle(Color.muted)
                        .textSelection(.enabled)
                }
                .padding(20)
            }
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr("Done")) { dismiss() }
                }
            }
        }
    }
}

/// Joining a duel with the code a friend gave.
struct JoinDuelSheet: View {
    let start: (DuelMatchSetup) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var entry = ""
    @State private var error: String?
    @State private var working = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 18) {
                Image("obj_magnifier").resizable().scaledToFit().frame(height: 90)
                Text(tr("Enter the duel's code or paste its link."))
                    .font(.figtree(16))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.center)
                TextField(tr("Code"), text: $entry)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .font(.figtree(22, .bold))
                    .multilineTextAlignment(.center)
                    .frame(height: 56)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.mist))
                if let error {
                    Text(error)
                        .font(.figtree(14, .semibold))
                        .foregroundStyle(Color.coral)
                        .multilineTextAlignment(.center)
                }
                PrimaryButton(title: "Join", enabled: !working && entry.trimmingCharacters(in: .whitespaces).count >= 4) {
                    join()
                }
                Text(tr("Or scan a friend's QR code with your camera."))
                    .font(.figtree(13))
                    .foregroundStyle(Color.muted)
                Spacer()
            }
            .padding(20)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(tr("Cancel")) { dismiss() }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func join() {
        let target = DuelLinks.parse(text: entry)
        let fallback = DuelLinks.Target.duel(entry.uppercased().filter { $0.isLetter || $0.isNumber })
        guard case .duel(let code) = target ?? fallback else {
            error = tr("This code doesn't match any duel or reader.")
            return
        }
        working = true
        Task {
            defer { working = false }
            do {
                let duel = try await DuelService.shared.join(code: code)
                guard duel.myTurn else {
                    error = tr("You've already played this duel.")
                    return
                }
                guard duel.language == Translations.language.rawValue else {
                    error = tr("This duel is in another language. Switch your learning language to play it.")
                    return
                }
                start(DuelMatchSetup(kind: .friend(duel), seed: UInt64(bitPattern: duel.seed)))
            } catch {
                self.error = error.localizedDescription
            }
        }
    }
}
