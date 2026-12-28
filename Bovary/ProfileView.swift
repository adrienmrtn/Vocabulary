import SwiftUI
import UIKit
import UserNotifications
import RevenueCat

struct ProfileView: View {
    @ObservedObject private var store = UserStore.shared
    @ObservedObject private var subscriptions = Subscriptions.shared
    /// The offer, opened from the Premium card: on the welcome gift while it lasts.
    @State private var offer: OfferEntry?

    enum OfferEntry: String, Identifiable {
        case card, gift
        var id: String { rawValue }
    }

    private let shortcuts: [(title: String, image: String)] = [
        ("History", "obj_openbook"),
        ("Favorites", "bonus_heart"),
        ("Your words", "obj_book"),
        ("Collections", "obj_books")
    ]

    /// How many the member has, drawn at the end of a shortcut's row.
    private func count(for title: String) -> Int {
        switch title {
        case "Favorites": return store.state.favorites.count
        case "Your words": return store.state.customWords.count
        case "Collections": return store.state.collections.count
        default: return store.state.history.count
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    ScreenHeader(title: "Profile") {
                        NavigationLink {
                            SettingsScreen()
                        } label: {
                            Image(systemName: "gearshape")
                                .font(.system(size: 20, weight: .medium))
                                .foregroundStyle(Color.ink)
                                .frame(width: 44, height: 44)
                                .background(Circle().fill(Color.white))
                                .overlay(Circle().strokeBorder(Color.line, lineWidth: 1.5))
                                .contentShape(Circle())
                        }
                        .buttonStyle(PressStyle())
                        .accessibilityLabel(tr("Settings"))
                    }

                    // Who you are: name, title, points and streak.
                    ProfileHeaderCard()
                        .rise(0.02)

                    // Without Premium: what is missing, and the way in.
                    if !subscriptions.isPremium {
                        PremiumUpsellCard(open: { offer = $0 ? .gift : .card })
                            .rise(0.04)
                    }

                    // What you have won, in one row; every medal one tap away.
                    NavigationLink { MedalsScreen() } label: {
                        MedalsStrip()
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.05)

                    // What you have read, and the words to test yourself on.
                    SectionTitle(text: "Your Vocabulary")
                        .rise(0.08)
                    NavigationLink {
                        HistoryScreen(startInTest: true)
                    } label: {
                        TestMeBanner(count: store.state.history.count)
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.1)

                    // One card, a row for each list, with how many it holds.
                    VStack(spacing: 0) {
                        ForEach(Array(shortcuts.enumerated()), id: \.offset) { item in
                            NavigationLink {
                                destination(for: item.element.title)
                            } label: {
                                ProfileRow(image: item.element.image, title: item.element.title,
                                           value: "\(count(for: item.element.title))")
                            }
                            .buttonStyle(PressStyle())
                            if item.offset < shortcuts.count - 1 {
                                Rectangle().fill(Color.line).frame(height: 1)
                            }
                        }
                    }
                    .card()
                    .rise(0.12)

                    // The figures and the app's look, each behind a single row.
                    SectionTitle(text: "More")
                        .rise(0.14)
                    VStack(spacing: 0) {
                        NavigationLink { StatisticsScreen() } label: {
                            ProfileRow(image: "bonus_trophy", title: "Statistics",
                                       detail: "XP, lessons, time spent and your week")
                        }
                        .buttonStyle(PressStyle())
                        Rectangle().fill(Color.line).frame(height: 1)
                        NavigationLink { CustomizeScreen() } label: {
                            ProfileRow(image: "obj_rose", title: "Customize the app",
                                       detail: "Themes, reminders, voices, widgets, icon")
                        }
                        .buttonStyle(PressStyle())
                    }
                    .card()
                    .rise(0.16)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .tabBarFoot()
            }
            .tabRoot()
            .fullScreenCover(item: $offer) { entry in
                OfferView(onContinue: { offer = nil }, discountFirst: entry == .gift,
                          source: entry == .gift ? "profile_gift" : "profile_card")
            }
        }
    }
}

/// The card of Profile for a member without Premium: what Bovary Premium
/// opens, the free days, and the welcome gift while its 24 hours last.
struct PremiumUpsellCard: View {
    /// True to open on the welcome gift.
    let open: (Bool) -> Void

    @ObservedObject private var subscriptions = Subscriptions.shared

    private let lines = [
        "Every speech, read and explained",
        "Every quote and expression",
        "Unlimited stories, games and duels"
    ]

    /// How much lower the welcome gift is than the yearly plan, in percent.
    private var percent: Int {
        guard let main = subscriptions.main?.annual ?? subscriptions.main?.availablePackages.first,
              let gift = subscriptions.discount?.annual ?? subscriptions.discount?.availablePackages.first
        else { return 0 }
        return PlanQuote(gift, trialEligible: false).discount(against: PlanQuote(main, trialEligible: false))
    }

    private func giftOpen(at date: Date) -> Bool {
        subscriptions.discount != nil && DiscountWindow.remaining(at: date) > 0
    }

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let gift = giftOpen(at: context.date)
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .top, spacing: 10) {
                    VStack(alignment: .leading, spacing: 10) {
                        TagPill(text: tr("BOVARY PREMIUM"))
                        Text(tr("You're missing the best of Bovary"))
                            .font(.slab(22))
                            .foregroundStyle(.white)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 0)
                    FitImage(name: "bonus_crown")
                        .frame(width: 78, height: 78)
                        .accessibilityHidden(true)
                }
                VStack(alignment: .leading, spacing: 8) {
                    ForEach(lines, id: \.self) { line in
                        HStack(spacing: 10) {
                            Image(systemName: "checkmark.circle.fill")
                                .font(.system(size: 17))
                                .foregroundStyle(Color.sunYellow)
                            Text(tr(line))
                                .font(.figtree(15, .semibold))
                                .foregroundStyle(.white)
                        }
                    }
                }
                if gift {
                    HStack(spacing: 10) {
                        Image(systemName: "gift.fill")
                            .font(.system(size: 18))
                            .foregroundStyle(Color.sunYellow)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(percent > 0 ? tr("Your welcome gift: -%@%%", "\(percent)") : tr("Your welcome gift"))
                                .font(.figtree(15, .bold))
                            Text(tr("Ends in %@", DiscountWindow.clock(DiscountWindow.remaining(at: context.date))))
                                .font(.figtree(13, .semibold))
                                .monospacedDigit()
                                .opacity(0.8)
                        }
                        .foregroundStyle(.white)
                        Spacer(minLength: 0)
                    }
                    .padding(12)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white.opacity(0.14)))
                }
                Button {
                    Haptics.tap()
                    Analytics.track("profile_upsell_tapped", ["gift": gift])
                    open(gift)
                } label: {
                    Text(gift ? tr("Use my gift")
                         : subscriptions.trialDays.map { tr("Try %@ days for free", "\($0)") }
                            ?? tr("Unlock Bovary Premium"))
                        .font(.figtree(17, .bold))
                        .foregroundStyle(Color.blueDark)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                        .frame(maxWidth: .infinity)
                        .frame(height: 52)
                        .background(Capsule().fill(Color.white))
                        .contentShape(Capsule())
                }
                .buttonStyle(PressStyle())
            }
            .padding(18)
            .background(
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .fill(LinearGradient(colors: [Color.brandBlue, Color.blueDark],
                                         startPoint: .topLeading, endPoint: .bottomTrailing))
            )
        }
        .onAppear {
            Analytics.track("profile_upsell_shown", ["gift": giftOpen(at: Date())])
        }
    }
}

/// A row of Profile: a drawing, a title (and a line under it), what it holds, a chevron.
struct ProfileRow: View {
    let image: String
    let title: String
    var detail: String? = nil
    var value: String? = nil

    var body: some View {
        HStack(spacing: 12) {
            FitImage(name: image)
                .frame(width: 48, height: 48)
            VStack(alignment: .leading, spacing: 2) {
                Text(tr(title))
                    .font(.figtree(16, .semibold))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                if let detail {
                    Text(tr(detail))
                        .font(.figtree(13))
                        .foregroundStyle(Color.muted)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
            }
            Spacer(minLength: 8)
            if let value {
                Text(value)
                    .font(.figtree(17, .bold))
                    .foregroundStyle(Color.brandBlue)
            }
            Image(systemName: "chevron.forward")
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(Color.muted)
        }
        .padding(.leading, 10)
        .padding(.trailing, 14)
        .frame(minHeight: 64)
        .contentShape(Rectangle())
    }
}

/// The medals in one row: the ones won first, then a few still to win.
struct MedalsStrip: View {
    @ObservedObject private var rewards = Rewards.shared

    private var shown: [Rewards.Medal] {
        let won = Rewards.medals.filter { rewards.earned.contains($0.id) }
        let waiting = Rewards.medals.filter { !rewards.earned.contains($0.id) }
        return Array((won + waiting).prefix(5))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 6) {
                Text(tr("Medals"))
                    .font(.serif(22))
                    .foregroundStyle(Color.ink)
                Text("\(rewards.earned.count)/\(Rewards.medals.count)")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Color.muted)
                Spacer()
                Text(tr("See all"))
                    .font(.figtree(14, .semibold))
                    .foregroundStyle(Color.brandBlue)
                Image(systemName: "chevron.forward")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(Color.brandBlue)
            }
            HStack(spacing: 0) {
                ForEach(shown) { medal in
                    MedalBadge(medal: medal, size: 50, locked: !rewards.earned.contains(medal.id))
                        .frame(maxWidth: .infinity)
                }
            }
        }
        .padding(16)
        .card()
        .contentShape(Rectangle())
    }
}

/// Every medal, on its own page.
struct MedalsScreen: View {
    var body: some View {
        ScrollView {
            MedalsGrid()
                .padding(.horizontal, 20)
                .padding(.top, 12)
                .padding(.bottom, 32)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Medals"))
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// The figures, on their own page.
struct StatisticsScreen: View {
    var body: some View {
        ScrollView {
            StatisticsSection()
                .padding(.horizontal, 20)
                .padding(.top, 12)
                .padding(.bottom, 32)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Statistics"))
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// The app's look and habits: themes, reminders, voices, widgets and the icon.
/// Reached from Profile and from Settings.
struct CustomizeScreen: View {
    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                // Themes first, across the page; the four others in a square.
                NavigationLink { ThemesScreen() } label: {
                    ProfileFeature(title: "Themes", detail: "The theme colours the Words tab.", image: "obj_rose")
                }
                .buttonStyle(PressStyle())
                .rise(0.02)
                LazyVGrid(columns: columns, spacing: 10) {
                    NavigationLink { RemindersScreen() } label: {
                        ProfileTile(title: "Notifications", image: "obj_letter")
                    }
                    NavigationLink { VoiceScreen() } label: {
                        ProfileTile(title: "Voices", image: "obj_bubble")
                    }
                    NavigationLink { WidgetScreen() } label: {
                        ProfileTile(title: "Home Screen widgets", image: "obj_letter")
                    }
                    NavigationLink { IconScreen() } label: {
                        ProfileTile(title: "App icon", image: "icon_default")
                    }
                }
                .buttonStyle(PressStyle())
                .rise(0.06)
            }
            .padding(.horizontal, 20)
            .padding(.top, 12)
            .padding(.bottom, 32)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Customize the app"))
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// "Test me": the words already read come back one by one, a tap shows the meaning.
struct TestMeBanner: View {
    let count: Int

    var body: some View {
        HStack(spacing: 14) {
            Image("obj_lorgnette")
                .resizable()
                .scaledToFit()
                .frame(width: 54, height: 54)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                Text(tr("Test me"))
                    .font(.figtree(19, .bold))
                    .foregroundStyle(.white)
                Text(count == 0 ? tr("Read a few words first, then test yourself here.")
                                : tr("%@ words to test yourself on", "\(count)"))
                    .font(.figtree(14))
                    .foregroundStyle(Color.white.opacity(0.85))
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.forward")
                .font(.system(size: 14, weight: .bold))
                .foregroundStyle(.white)
                .frame(width: 32, height: 32)
                .background(Circle().fill(Color.white.opacity(0.18)))
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .fill(LinearGradient(colors: [Color.brandBlue, Color.blueDark], startPoint: .topLeading, endPoint: .bottomTrailing))
        )
        .contentShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

/// Deleting the account, step by step: what it erases, then a confirmation.
/// Without an account, it erases the data kept on this device and on our servers.
struct DeleteAccountScreen: View {
    @Environment(\.dismiss) private var dismiss
    @State private var confirming = false
    @State private var busy = false
    @State private var failed = false
    @State private var done = false

    private var hasAccount: Bool { Backend.shared.hasAccount }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Image("char_emma")
                    .resizable()
                    .scaledToFill()
                    .frame(width: 120, height: 120)
                    .clipShape(Circle())
                    .frame(maxWidth: .infinity)
                Text(tr("Delete account"))
                    .font(.serif(32))
                Text(hasAccount
                     ? tr("Deleting your account erases your account, your words, collections, history and progress, on this device and on our servers. It cannot be undone.")
                     : tr("You are not signed in, so there is no account to delete. You can still erase your words, history and progress, on this device and on our servers."))
                    .font(.system(size: 16))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
                Text(tr("An active subscription is not cancelled by this: manage it in your Apple ID settings."))
                    .font(.system(size: 14))
                    .foregroundStyle(Color.muted)
                    .fixedSize(horizontal: false, vertical: true)
                if done {
                    Label(tr("Done. Everything was erased."), systemImage: "checkmark.circle.fill")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(Color(hex: 0x3C8D5A))
                } else {
                    Button {
                        Haptics.tap()
                        confirming = true
                    } label: {
                        HStack {
                            if busy { ProgressView().tint(.white) }
                            Text(hasAccount ? tr("Delete my account") : tr("Delete my data"))
                        }
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 54)
                        .background(Capsule().fill(Color(hex: 0xC0392B)))
                    }
                    .buttonStyle(PressStyle())
                    .disabled(busy)
                    .padding(.top, 8)
                }
            }
            .foregroundStyle(Color.ink)
            .padding(24)
        }
        .background(Color.cream.ignoresSafeArea())
        .wideMargins()
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Analytics.track("delete_account_opened", ["signed_in": hasAccount]) }
        .alert(hasAccount ? tr("Delete account") : tr("Delete my data"), isPresented: $confirming) {
            Button(tr("Delete"), role: .destructive) { erase() }
            Button(tr("Cancel"), role: .cancel) {}
        } message: {
            Text(tr("This cannot be undone."))
        }
        .alert(tr("Something went wrong. Please try again."), isPresented: $failed) {
            Button(tr("OK"), role: .cancel) {}
        }
    }

    private func erase() {
        busy = true
        let account = hasAccount
        Task { @MainActor in
            do {
                if account {
                    try await Backend.shared.deleteAccount()
                } else {
                    try await Backend.shared.deleteMyData()
                }
                Haptics.success()
                done = true
                Analytics.track("delete_account_done", ["signed_in": account])
            } catch {
                failed = !Backend.isCancellation(error)
            }
            busy = false
        }
    }
}

extension ProfileView {
    @ViewBuilder
    func destination(for title: String) -> some View {
        switch title {
        case "Favorites": FavoritesScreen()
        case "Your words": OwnWordsScreen()
        case "Collections": CollectionsScreen()
        default: HistoryScreen()
        }
    }
}

/// The top of Profile: the member's initial and name, and their three numbers.
struct ProfileHeaderCard: View {
    @ObservedObject private var store = UserStore.shared
    @ObservedObject private var progression = Progression.shared

    private var name: String {
        store.state.displayName.isEmpty ? "Bovary" : store.state.displayName
    }

    var body: some View {
        let rank = progression.rank
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 14) {
                Text(String(name.prefix(1)).uppercased(with: Translations.locale))
                    .font(.slab(28))
                    .foregroundStyle(Color.brandBlue)
                    .frame(width: 62, height: 62)
                    .background(Circle().fill(Color.white))
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.5), lineWidth: 3).padding(-4))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 4) {
                    Text(name)
                        .font(.slab(26))
                        .foregroundStyle(.white)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                    HStack(spacing: 6) {
                        Image(rank.art)
                            .resizable()
                            .scaledToFit()
                            .frame(width: 20, height: 20)
                            .accessibilityHidden(true)
                        Text(tr(rank.name))
                            .font(.figtree(14, .bold))
                            .foregroundStyle(.white)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(Color.white.opacity(0.18)))
                }
                Spacer(minLength: 0)
                Image("mascot_cheer")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 70, height: 80)
                    .accessibilityHidden(true)
            }

            // The way to the next title.
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(tr("%@ XP", "\(progression.totalPoints)"))
                        .font(.figtree(14, .bold))
                    Spacer()
                    if let next = progression.nextRank {
                        Text(tr("Next: %@", tr(next.name)))
                            .font(.figtree(13, .semibold))
                            .foregroundStyle(Color.white.opacity(0.8))
                    }
                }
                .foregroundStyle(.white)
                GeometryReader { proxy in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.22))
                        Capsule().fill(Color.sunYellow)
                            .frame(width: max(10, proxy.size.width * progression.rankFraction))
                    }
                }
                .frame(height: 10)
            }

            HStack(spacing: 8) {
                chip("bonus_flame", "\(store.streak)", "Your streak")
                chip("obj_openbook", "\(store.state.history.count)", "Read")
                chip("reward_gold", "\(Rewards.shared.earned.count)", "Medals")
            }
        }
        .padding(18)
        .background(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .fill(LinearGradient(colors: [Color.brandBlue, Color.blueDark], startPoint: .topLeading, endPoint: .bottomTrailing))
        )
        .shadow(color: Color.blueDark.opacity(0.25), radius: 14, y: 8)
    }

    private func chip(_ art: String, _ value: String, _ label: String) -> some View {
        HStack(spacing: 8) {
            Image(art)
                .resizable()
                .scaledToFit()
                .frame(width: 26, height: 26)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 0) {
                Text(value)
                    .font(.figtree(18, .bold))
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Text(tr(label))
                    .font(.figtree(11, .semibold))
                    .foregroundStyle(Color.muted)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(Color.white))
        .accessibilityElement(children: .combine)
    }
}

/// A square tile of Profile: the drawing, whole, over its title.
struct ProfileTile: View {
    let title: String
    let image: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            FitImage(name: image)
                .frame(maxWidth: .infinity)
                .frame(height: 92)
            Text(tr(title))
                .font(.serif(17))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(2, reservesSpace: true)
                .minimumScaleFactor(0.85)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 12)
        .padding(.top, 10)
        .padding(.bottom, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// The wide tile of Profile: a title and a line on the left, the drawing on the right.
struct ProfileFeature: View {
    let title: String
    let detail: String
    let image: String

    var body: some View {
        HStack(spacing: 8) {
            VStack(alignment: .leading, spacing: 4) {
                Text(tr(title))
                    .font(.serif(22))
                    .foregroundStyle(Color.ink)
                Text(tr(detail))
                    .font(.system(size: 14))
                    .foregroundStyle(Color.muted)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            FitImage(name: image)
                .frame(width: 132, height: 112)
        }
        .padding(.leading, 18)
        .padding(.trailing, 12)
        .padding(.vertical, 10)
        .card()
        .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

// MARK: - App icon

/// Character and background pickers, shared by onboarding and Profile.
struct IconPicker: View {
    @AppStorage("iconCharacter") private var character = 0
    @AppStorage("iconBackground") private var background = 0

    private var safeCharacter: Int { min(max(character, 0), IconOptions.characters.count - 1) }
    private var safeBackground: Int { min(max(background, 0), IconOptions.backgrounds.count - 1) }

    var body: some View {
        VStack(spacing: 20) {
            IconTile(character: safeCharacter, background: safeBackground)
                .frame(width: 132, height: 132)
                .shadow(color: Color.ink.opacity(0.14), radius: 12, y: 10)

            VStack(spacing: 8) {
                SectionLabel(text: "Character")
                HStack(spacing: 8) {
                    ForEach(IconOptions.characters.indices, id: \.self) { index in
                        Button {
                            Haptics.select()
                            Analytics.track("icon_style_changed", ["character": index, "background": background])
                            character = index
                            Backend.shared.scheduleSync()
                        } label: {
                            IconTile(character: index, background: safeBackground)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .stroke(Color.brandBlue, lineWidth: index == safeCharacter ? 3 : 0)
                                )
                        }
                        .buttonStyle(PressStyle())
                        .accessibilityLabel(tr(IconOptions.characters[index].name))
                    }
                }
                Text(tr(IconOptions.characters[safeCharacter].name))
                    .font(.system(size: 15, weight: .semibold))
            }

            VStack(spacing: 8) {
                SectionLabel(text: "Background")
                HStack(spacing: 6) {
                    ForEach(IconOptions.backgrounds.indices, id: \.self) { index in
                        Button {
                            Haptics.select()
                            Analytics.track("icon_style_changed", ["character": character, "background": index])
                            background = index
                            Backend.shared.scheduleSync()
                        } label: {
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .fill(IconOptions.backgrounds[index].color)
                                .frame(height: 44)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(index == safeBackground ? Color.brandBlue : Color.clear,
                                                lineWidth: index == safeBackground ? 3 : 1.5)
                                )
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(PressStyle())
                        .accessibilityLabel(tr("%@ background", "\(IconOptions.backgrounds[index].name)"))
                    }
                }
            }
        }
        .foregroundStyle(Color.ink)
    }
}

struct IconTile: View {
    let character: Int
    let background: Int

    var body: some View {
        GeometryReader { proxy in
            let radius = proxy.size.width * 0.23
            // The icon the app ships with is its own drawing, not a character on a ground.
            Group {
                if character == 0 && background == 0 {
                    Image("icon_default").resizable().scaledToFill()
                } else {
                    IconOptions.backgrounds[background].color
                        .overlay(Image(IconOptions.characters[character].image).resizable().scaledToFit())
                }
            }
                .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: radius, style: .continuous)
                        .stroke(Color.line, lineWidth: 1.5)
                )
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

struct IconScreen: View {
    @AppStorage("iconCharacter") private var character = 0
    @AppStorage("iconBackground") private var background = 0

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                IconPicker()
                PrimaryButton(title: "Use this icon") {
                    AppIcon.apply(character: character, background: background)
                }
            }
            .padding(20)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("App icon"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Haptics.page() }
        .trackScreen("app_icon")
    }
}

// MARK: - Voice

struct VoiceList: View {
    @AppStorage("voiceLanguage") private var voice = Translations.language.defaultVoice

    var body: some View {
        VStack(spacing: 10) {
            ForEach(VoiceOption.all) { option in
                Button {
                    Haptics.select()
                    Analytics.track("voice_changed", ["voice": option.id, "before": voice])
                    voice = option.id
                    Speaker.shared.say(tr("Flaubert searched for the right word."), language: option.id)
                } label: {
                    ChoicePill(text: tr(option.name), fill: voice == option.id ? Color.blueTint : Color.mist,
                               stroke: voice == option.id ? Color.brandBlue : Color.clear,
                               strokeWidth: voice == option.id ? 2 : 1.5) {
                        ChoiceMark(on: voice == option.id)
                    }
                }
                .buttonStyle(PressStyle())
            }
        }
    }
}

struct VoiceScreen: View {
    var body: some View {
        ScrollView {
            VoiceList()
                .padding(20)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Voices"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Haptics.page() }
        .trackScreen("voices")
    }
}

// MARK: - Reminders

struct ReminderSettings: View {
    @AppStorage("remindersPerDay") private var perDay = 10
    @AppStorage("reminderStart") private var startMinutes = 9 * 60
    @AppStorage("reminderEnd") private var endMinutes = 22 * 60

    var body: some View {
        VStack(spacing: 14) {
            HStack {
                Text(tr("How many")).font(.system(size: 16, weight: .medium))
                Spacer()
                Stepper(tr("%@x", "\(perDay)"), value: $perDay, in: 1...30)
                    .fixedSize()
                    .onChange(of: perDay) { _, _ in Haptics.select() }
            }
            .padding(.horizontal, 18)
            .frame(height: 58)
            .card(radius: 20)

            VStack(spacing: 0) {
                DatePicker(tr("Start at"), selection: binding($startMinutes), displayedComponents: .hourAndMinute)
                    .padding(.horizontal, 18)
                    .frame(height: 58)
                Divider().overlay(Color.line)
                DatePicker(tr("End at"), selection: binding($endMinutes), displayedComponents: .hourAndMinute)
                    .padding(.horizontal, 18)
                    .frame(height: 58)
            }
            .font(.system(size: 16, weight: .medium))
            .card(radius: 20)
        }
        .foregroundStyle(Color.ink)
    }

    /// Stores a time of day as minutes since midnight.
    private func binding(_ minutes: Binding<Int>) -> Binding<Date> {
        Binding<Date>(
            get: {
                Calendar.current.date(bySettingHour: minutes.wrappedValue / 60,
                                      minute: minutes.wrappedValue % 60,
                                      second: 0, of: Date()) ?? Date()
            },
            set: { date in
                let parts = Calendar.current.dateComponents([.hour, .minute], from: date)
                minutes.wrappedValue = (parts.hour ?? 0) * 60 + (parts.minute ?? 0)
            }
        )
    }
}

enum Notifications {
    /// Whether the member wants words through the day. Never set for those who
    /// allowed them before the end of the trial had its own notification.
    static let wordsKey = "wordRemindersOn"

    private static var wordsWanted: Bool {
        UserDefaults.standard.object(forKey: wordsKey) as? Bool ?? true
    }

    /// Asks iOS for permission, plans the words if it is given, then goes on.
    static func requestPermission(then completion: @escaping () -> Void) {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            let defaults = UserDefaults.standard
            Analytics.track("notification_permission", [
                "granted": granted,
                "per_day": defaults.object(forKey: "remindersPerDay") as? Int ?? 10,
                "start": defaults.object(forKey: "reminderStart") as? Int ?? 9 * 60,
                "end": defaults.object(forKey: "reminderEnd") as? Int ?? 22 * 60
            ])
            DispatchQueue.main.async {
                defaults.set(true, forKey: wordsKey)
                scheduleWords()
                completion()
            }
        }
    }

    /// iOS keeps at most 64 notifications waiting for an app.
    private static let wordLimit = 60

    /// Plans the coming word notifications: as many a day as the member
    /// chose, spread between the two hours they chose, each with a different
    /// word. Nothing happens without permission. iOS cannot draw a new word
    /// by itself, so only the next sixty are planned, and the plan is renewed
    /// each time the app comes to the front. The first days get all their words;
    /// after that one a day, so a member who does not come back for a while
    /// still hears from their words for weeks.
    static func scheduleWords() {
        let center = UNUserNotificationCenter.current()
        center.getNotificationSettings { settings in
            guard settings.authorizationStatus == .authorized
                    || settings.authorizationStatus == .provisional else { return }
            DispatchQueue.main.async {
                let requests = wordsWanted ? wordRequests() : []
                center.getPendingNotificationRequests { pending in
                    // Adding replaces a request of the same name: only those
                    // that are not planned again need to go.
                    let keep = Set(requests.map(\.identifier))
                    // "trial-reminder", "trial-ends-tomorrow": what the end of the trial was called
                    // before TrialReminder.
                    let old = pending.map(\.identifier).filter {
                        ($0.hasPrefix("word-") && !keep.contains($0))
                            || $0 == "trial-reminder" || $0 == "trial-ends-tomorrow"
                    }
                    center.removePendingNotificationRequests(withIdentifiers: old)
                    for request in requests {
                        center.add(request)
                    }
                }
            }
        }
    }

    /// The words the notifications draw from: those of the member's level and
    /// above, the topics they chose first, and none already seen when there are
    /// enough others. A member at the hardest level gets only rare words; one
    /// who did not take the test gets the refined and rare ones.
    static func notificationWords() -> [Word] {
        // Words with an illustrated lesson, which a tap on the notification opens.
        let told = Catalog.all.filter { LessonCatalog.word($0.text) != nil }
        let all = told.count >= 60 ? told : Catalog.all
        let answers = UserStore.shared.state.onboarding
        let level = WordDifficulty.level == 0 ? 2 : WordDifficulty.level
        let chosen = Set((answers[FeedFilter.topicsAnswer] ?? []).compactMap { name in
            Topic.all.first { $0.name == name }?.slug
        })
        let seen = Set(UserStore.shared.state.history.map(\.lemma))
        var pool = all.filter { $0.level >= max(1, level) }
        if pool.count < 30 { pool = all.filter { $0.level >= max(1, level - 1) } }
        let fresh = pool.filter { !seen.contains($0.text) }
        if fresh.count >= 30 { pool = fresh }
        let onTopic = pool.filter { $0.topics?.contains { chosen.contains($0) } == true }
        // Two thirds from their topics when there are enough of them.
        if onTopic.count >= 20 {
            let others = pool.filter { word in !onTopic.contains(word) }
            var mixed: [Word] = []
            var topicIndex = 0
            var otherIndex = 0
            while topicIndex < onTopic.count || otherIndex < others.count {
                for _ in 0..<2 where topicIndex < onTopic.count {
                    mixed.append(onTopic[topicIndex])
                    topicIndex += 1
                }
                if otherIndex < others.count {
                    mixed.append(others[otherIndex])
                    otherIndex += 1
                }
            }
            pool = mixed
        }
        return pool.isEmpty ? all : pool
    }

    private static func wordRequests() -> [UNNotificationRequest] {
        let defaults = UserDefaults.standard
        let perDay = min(max(defaults.object(forKey: "remindersPerDay") as? Int ?? 10, 1), 30)
        let start = defaults.object(forKey: "reminderStart") as? Int ?? 9 * 60
        // An end hour before the start hour means the small hours of the next day.
        let chosenEnd = defaults.object(forKey: "reminderEnd") as? Int ?? 22 * 60
        let end = chosenEnd > start ? chosenEnd : chosenEnd + 24 * 60
        let words = notificationWords()
        guard !words.isEmpty else { return [] }

        let calendar = Calendar.current
        let now = Date()
        let today = calendar.startOfDay(for: now)
        let dayNumber = calendar.ordinality(of: .day, in: .era, for: now) ?? 0
        var requests: [UNNotificationRequest] = []
        // From yesterday: when the span crosses midnight, last night's words
        // still fall in the small hours of today.
        for day in -1..<wordLimit {
            guard requests.count < wordLimit,
                  let midnight = calendar.date(byAdding: .day, value: day, to: today) else { break }
            // Two words never share a minute, however short the span.
            var lastMinute = -1
            let whole = day <= 1 || requests.count + perDay <= wordLimit / 2
            for slot in 0..<(whole ? perDay : 1) where requests.count < wordLimit {
                let minute = perDay == 1 ? start : start + (end - start) * slot / (perDay - 1)
                guard minute != lastMinute else { continue }
                lastMinute = minute
                // By the clock, not by elapsed time: the hour holds when the clocks change.
                let base = calendar.date(byAdding: .day, value: minute / 1440, to: midnight) ?? midnight
                guard let fire = calendar.date(bySettingHour: minute / 60 % 24, minute: minute % 60,
                                               second: 0, of: base),
                      fire > now.addingTimeInterval(60) else { continue }
                // A different word for each notification, changing from day to day.
                let word = words[((dayNumber + day) * perDay + slot) * 37 % words.count]
                let content = UNMutableNotificationContent()
                content.title = word.text.prefix(1).uppercased(with: Translations.locale) + word.text.dropFirst()
                content.body = word.definition
                content.userInfo = ["lemma": word.text, "language": Translations.language.rawValue]
                // Only the first word of the day makes a sound.
                if slot == 0 { content.sound = .default }
                let parts = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: fire)
                requests.append(UNNotificationRequest(
                    identifier: "word-\(day)-\(slot)", content: content,
                    trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
            }
        }
        return requests
    }
}

struct RemindersScreen: View {
    /// The member refused notifications: only iOS Settings can allow them now.
    @State private var denied = false
    /// The reminders were just saved: the button shows a tick for a moment.
    @State private var saved = false
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                ReminderSettings()
                if denied {
                    Text(tr("Allow notifications to get daily words"))
                        .font(.system(size: 15))
                        .foregroundStyle(Color.muted)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Button {
                    Haptics.tap()
                    if denied {
                        openSettings()
                    } else {
                        save()
                    }
                } label: {
                    ZStack {
                        if saved {
                            Image(systemName: "checkmark")
                                .font(.system(size: 22, weight: .bold))
                                .transition(.scale(scale: 0.4).combined(with: .opacity))
                        } else {
                            Text(tr(denied ? "Open Settings" : "Allow and Save"))
                                .font(.system(size: 18, weight: .semibold))
                                .lineLimit(1)
                                .minimumScaleFactor(0.8)
                                .padding(.horizontal, 16)
                                .transition(.opacity)
                        }
                    }
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 60)
                    .background(Capsule().fill(Color.brandBlue))
                    .contentShape(Capsule())
                }
                .buttonStyle(PressStyle())
                .disabled(saved)
                .accessibilityLabel(tr(saved ? "Saved" : (denied ? "Open Settings" : "Allow and Save")))
            }
            .padding(20)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Notifications"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            Haptics.page()
            readPermission()
        }
        .trackScreen("reminders")
        // Back from iOS Settings: the permission may have changed there.
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { readPermission() }
        }
    }

    private func readPermission() {
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            let refused = settings.authorizationStatus == .denied
            DispatchQueue.main.async {
                denied = refused
            }
        }
    }

    private func openSettings() {
        guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
        UIApplication.shared.open(url)
    }

    /// Asks for the permission if it was never asked, plans the words, then
    /// says what happened: a tick when they are planned, the way to iOS
    /// Settings when notifications are refused.
    private func save() {
        Notifications.requestPermission {
            UNUserNotificationCenter.current().getNotificationSettings { settings in
                let refused = settings.authorizationStatus == .denied
                DispatchQueue.main.async {
                    denied = refused
                    if refused {
                        Haptics.error()
                        return
                    }
                    Haptics.success()
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                        saved = true
                    }
                    DispatchQueue.main.asyncAfter(deadline: .now() + 1.6) {
                        withAnimation(.easeOut(duration: 0.2)) {
                            saved = false
                        }
                    }
                }
            }
        }
    }
}
