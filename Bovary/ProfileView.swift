import SwiftUI
import UIKit
import UserNotifications

struct ProfileView: View {
    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]
    private let shortcuts: [(title: String, image: String)] = [
        ("Favorites", "topic_emotions"),
        ("Your words", "topic_literature"),
        ("Collections", "tile_topics"),
        ("History", "history")
    ]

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
                    ProfileHeaderCard()
                        .rise(0.02)

                    SectionTitle(text: "Customize the app")
                        .rise(0.04)

                    LazyVGrid(columns: columns, spacing: 10) {
                        NavigationLink { RemindersScreen() } label: {
                            ProfileTile(title: "Reminders", image: "tile_reminders")
                        }
                        NavigationLink { VoiceScreen() } label: {
                            ProfileTile(title: "Voices", image: "tile_voices")
                        }
                        NavigationLink { WidgetScreen() } label: {
                            ProfileTile(title: "Home Screen widgets", image: "tile_widgets")
                        }
                        NavigationLink { ThemesScreen() } label: {
                            ProfileTile(title: "Themes", image: "tile_themes")
                        }
                        NavigationLink { IconScreen() } label: {
                            ProfileTile(title: "App icon", image: "tile_appicon")
                        }
                    }
                    .buttonStyle(PressStyle())
                    .rise(0.08)

                    SectionTitle(text: "Your Vocabulary")
                        .rise(0.12)

                    LazyVGrid(columns: columns, spacing: 10) {
                        ForEach(shortcuts, id: \.title) { shortcut in
                            NavigationLink {
                                destination(for: shortcut.title)
                            } label: {
                                HStack(spacing: 12) {
                                    FillImage(name: shortcut.image)
                                        .frame(width: 48, height: 48)
                                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                    Text(tr(shortcut.title))
                                        .font(.system(size: 16, weight: .medium))
                                        .foregroundStyle(Color.ink)
                                        .multilineTextAlignment(.leading)
                                        .lineLimit(2)
                                        .minimumScaleFactor(0.8)
                                    Spacer(minLength: 0)
                                }
                                .padding(.leading, 8)
                                .padding(.trailing, 10)
                                .frame(height: 64)
                                .card()
                                .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            }
                            .buttonStyle(PressStyle())
                        }
                    }
                    .rise(0.16)

                    // Easy to find, as App Review asks: the way to delete the account.
                    NavigationLink {
                        DeleteAccountScreen()
                    } label: {
                        HStack(spacing: 12) {
                            Image(systemName: "person.crop.circle.badge.xmark")
                                .font(.system(size: 18))
                            Text(tr("Delete account"))
                                .font(.system(size: 16, weight: .medium))
                            Spacer()
                            Image(systemName: "chevron.forward")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(Color.muted)
                        }
                        .foregroundStyle(Color(hex: 0xC0392B))
                        .padding(.horizontal, 16)
                        .frame(height: 56)
                        .card()
                        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(PressStyle())
                    .padding(.top, 12)
                    .rise(0.2)
                }
                .foregroundStyle(Color.ink)
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .tabRoot()
        }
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

/// The top of Profile: Emma, the member's name and their three numbers.
struct ProfileHeaderCard: View {
    @ObservedObject private var store = UserStore.shared

    var body: some View {
        VStack(spacing: 16) {
            HStack(spacing: 14) {
                Image("char_emma")
                    .resizable()
                    .scaledToFill()
                    .frame(width: 64, height: 64)
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(Color.white, lineWidth: 3))
                    .shadow(color: Color.ink.opacity(0.12), radius: 8, y: 4)
                VStack(alignment: .leading, spacing: 2) {
                    Text(store.state.displayName.isEmpty ? "Bovary" : store.state.displayName)
                        .font(.serif(26))
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                    Text(tr(League.tiers[League.shared.tier].name))
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(League.tiers[League.shared.tier].color)
                }
                Spacer(minLength: 0)
            }
            HStack(spacing: 0) {
                number("\(store.streak)", "Your streak", "flame.fill", .coral)
                divider
                number("\(store.state.history.count)", "Read", "text.book.closed.fill", .brandBlue)
                divider
                number("\(store.state.favorites.count)", "Favorited", "heart.fill", .plum)
            }
        }
        .foregroundStyle(Color.ink)
        .padding(18)
        .card(radius: 22)
    }

    private var divider: some View {
        Rectangle().fill(Color.line).frame(width: 1, height: 34)
    }

    private func number(_ value: String, _ label: String, _ symbol: String, _ color: Color) -> some View {
        VStack(spacing: 2) {
            HStack(spacing: 5) {
                Image(systemName: symbol)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(color)
                Text(value)
                    .font(.serif(22))
            }
            Text(tr(label))
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(Color.muted)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
    }
}

struct ProfileTile: View {
    let title: String
    let image: String

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            FillImage(name: image)
                .frame(height: 124)
            Text(tr(title))
                .font(.serif(18))
                .foregroundStyle(Color.ink)
                .multilineTextAlignment(.leading)
                .lineLimit(2, reservesSpace: true)
                .minimumScaleFactor(0.85)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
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
                                        .stroke(index == safeBackground ? Color.brandBlue : Color.line,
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
            IconOptions.backgrounds[background].color
                .overlay(Image(IconOptions.characters[character].image).resizable().scaledToFit())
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
                    ChoicePill(text: tr(option.name), fill: voice == option.id ? Color.blueTint : Color.white,
                               stroke: voice == option.id ? Color.brandBlue : Color.line,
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
    /// The reminder promised with the free trial: one notification the day
    /// before it ends. Asks for permission first if it was never asked.
    static func scheduleTrialReminder(trialDays: Int) {
        guard trialDays > 1 else { return }
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound]) { granted, _ in
            guard granted else { return }
            let content = UNMutableNotificationContent()
            content.title = tr("Your free trial ends tomorrow")
            content.body = tr("Your Bovary subscription starts tomorrow. You can cancel anytime in your App Store settings.")
            content.sound = .default
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: Double(trialDays - 1) * 86_400, repeats: false)
            center.add(UNNotificationRequest(identifier: "trial-reminder", content: content, trigger: trigger))
        }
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
    /// each time the app comes to the front.
    static func scheduleWords() {
        let center = UNUserNotificationCenter.current()
        center.getNotificationSettings { settings in
            guard settings.authorizationStatus == .authorized
                    || settings.authorizationStatus == .provisional else { return }
            DispatchQueue.main.async {
                let requests = wordRequests()
                center.getPendingNotificationRequests { pending in
                    // Adding replaces a request of the same name: only those
                    // that are not planned again need to go.
                    let keep = Set(requests.map(\.identifier))
                    let old = pending.map(\.identifier).filter { $0.hasPrefix("word-") && !keep.contains($0) }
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
        let all = Catalog.all
        let answers = UserStore.shared.state.onboarding
        let level = Int(answers[FeedFilter.levelAnswer]?.first ?? "") ?? 2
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
        for day in -1..<14 {
            guard requests.count < wordLimit,
                  let midnight = calendar.date(byAdding: .day, value: day, to: today) else { break }
            // Two words never share a minute, however short the span.
            var lastMinute = -1
            for slot in 0..<perDay where requests.count < wordLimit {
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
                content.title = word.text.prefix(1).uppercased() + word.text.dropFirst()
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
        .navigationTitle(tr("Reminders"))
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
