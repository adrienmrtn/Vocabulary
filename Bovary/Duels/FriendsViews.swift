import SwiftUI

// MARK: - Edit handle

struct EditHandleSheet: View {
    @Environment(LanguageManager.self) private var languageManager
    @Environment(\.dismiss) private var dismiss

    let currentHandle: String
    var onSaved: (String) -> Void

    @State private var draft: String = ""
    @State private var isSaving = false
    @State private var errorMessage: String?
    /// Secousse du champ à chaque @ refusé.
    @State private var errorShake = 0

    var body: some View {
        NavigationStack {
            ZStack {
                DS.canvas.ignoresSafeArea()
                VStack(alignment: .leading, spacing: 18) {
                    Text(languageManager.text("friends.handle.edit.subtitle"))
                        .font(DS.sans(.subheadline))
                        .foregroundStyle(DS.inkSecondary)
                        .fixedSize(horizontal: false, vertical: true)

                    HStack(spacing: 8) {
                        Text("@")
                            .font(DS.title(.title3, .semibold))
                            .foregroundStyle(DS.accent)
                        TextField(languageManager.text("friends.handle.placeholder"), text: $draft)
                            .font(DS.title(.title3, .semibold))
                            .foregroundStyle(DS.ink)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .keyboardType(.asciiCapable)
                    }
                    .padding(16)
                    .dsOptionCard(errorMessage == nil ? .idle : .wrong)
                    .dsShake(trigger: errorShake)

                    Text(languageManager.text("friends.handle.rules"))
                        .font(DS.sans(.caption))
                        .foregroundStyle(DS.inkSecondary)

                    if let errorMessage {
                        Text(errorMessage)
                            .font(DS.sans(.footnote, .medium))
                            .foregroundStyle(DS.danger)
                    }

                    Spacer()

                    Button {
                        save()
                    } label: {
                        HStack(spacing: 8) {
                            if isSaving { ProgressView().tint(.white) }
                            Text(languageManager.text("friends.handle.save"))
                        }
                    }
                    .buttonStyle(DSPrimaryButtonStyle())
                    .disabled(isSaving || sanitizedDraft.isEmpty)
                }
                .padding(20)
            }
            .navigationTitle(languageManager.text("friends.handle.edit.title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(languageManager.text("settings.reset.alert.cancel")) { dismiss() }
                }
            }
            .onAppear {
                draft = currentHandle
            }
        }
        .bovarySheetChrome()
    }

    private var sanitizedDraft: String {
        draft
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "@", with: "")
            .lowercased()
    }

    private func save() {
        isSaving = true
        errorMessage = nil
        Task {
            do {
                let updated = try await SocialService.shared.updateHandle(sanitizedDraft)
                Haptics.success()
                onSaved(updated)
                dismiss()
            } catch let error as SocialError {
                errorMessage = error.localizedMessage(languageManager: languageManager)
                Haptics.error()
                errorShake += 1
            } catch {
                errorMessage = languageManager.text("friends.error.generic")
                Haptics.error()
                errorShake += 1
            }
            isSaving = false
        }
    }
}

// MARK: - Add friend

struct AddFriendSheet: View {
    @Environment(LanguageManager.self) private var languageManager
    @Environment(\.dismiss) private var dismiss

    /// L'avatar du lecteur, pour sa carte « Mon QR code ».
    var myAvatarId: String? = nil
    var onAdded: () -> Void

    @State private var draft: String = ""
    @State private var isSaving = false
    @State private var errorMessage: String?
    @State private var successMessage: String?
    @State private var showMyQR = false
    @State private var showScanner = false
    /// Secousse du champ à chaque demande refusée.
    @State private var errorShake = 0

    /// L'état du champ : neutre, vert une fois la demande partie, rouge si elle est refusée.
    private var fieldState: DSOptionState {
        if successMessage != nil { return .correct }
        if errorMessage != nil { return .wrong }
        return .idle
    }

    var body: some View {
        NavigationStack {
            ZStack {
                DS.canvas.ignoresSafeArea()
                VStack(alignment: .leading, spacing: 18) {
                    Text(languageManager.text("friends.add.requestSubtitle"))
                        .font(DS.sans(.subheadline))
                        .foregroundStyle(DS.inkSecondary)
                        .fixedSize(horizontal: false, vertical: true)

                    HStack(spacing: 8) {
                        Text("@")
                            .font(DS.title(.title3, .semibold))
                            .foregroundStyle(DS.accent)
                        TextField(languageManager.text("friends.handle.placeholder"), text: $draft)
                            .font(DS.title(.title3, .semibold))
                            .foregroundStyle(DS.ink)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .keyboardType(.asciiCapable)
                            .submitLabel(.done)
                            .onSubmit { add() }
                    }
                    .padding(16)
                    .dsOptionCard(fieldState)
                    .dsShake(trigger: errorShake)

                    if let errorMessage {
                        Text(errorMessage)
                            .font(DS.sans(.footnote, .medium))
                            .foregroundStyle(DS.danger)
                    }
                    if let successMessage {
                        // Demande partie : la coche se dessine, avec rebond.
                        HStack(spacing: 8) {
                            DSCheckBadge(size: 22)
                            Text(successMessage)
                                .font(DS.sans(.footnote, .bold))
                                .foregroundStyle(DS.success)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .transition(.scale(scale: 0.8).combined(with: .opacity))
                    }

                    // Sans taper de @ : montrer son QR code, ou scanner celui de l'ami.
                    HStack(spacing: 10) {
                        FriendQRActionButton(systemImage: "qrcode", title: languageManager.text("profile.qr.mine")) {
                            showMyQR = true
                        }
                        FriendQRActionButton(systemImage: "qrcode.viewfinder", title: languageManager.text("profile.qr.scan")) {
                            showScanner = true
                        }
                    }

                    Spacer(minLength: 0)

                    Button { add() } label: {
                        HStack(spacing: 8) {
                            if isSaving { ProgressView().tint(.white) }
                            Text(languageManager.text("friends.request.send"))
                        }
                    }
                    .buttonStyle(DSPrimaryButtonStyle())
                    .disabled(isSaving || sanitized.isEmpty)
                }
                .padding(20)
            }
            .navigationTitle(languageManager.text("friends.add.title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(languageManager.text("settings.reset.alert.cancel")) { dismiss() }
                }
            }
            .sheet(isPresented: $showMyQR) {
                MyFriendQRSheet(avatarId: myAvatarId, onAdded: onAdded)
                    .bovarySheetChrome()
            }
            .sheet(isPresented: $showScanner) {
                FriendQRScannerSheet(onAdded: onAdded)
                    .bovarySheetChrome()
            }
        }
        .bovarySheetChrome()
    }

    private var sanitized: String {
        draft
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "@", with: "")
            .lowercased()
    }

    private func add() {
        isSaving = true
        errorMessage = nil
        successMessage = nil
        Task {
            do {
                let outcome = try await SocialService.shared.sendFriendRequest(handle: sanitized)
                let message: String
                switch outcome {
                case .sent:
                    message = languageManager.text("friends.request.sent")
                case .accepted:
                    message = languageManager.text("friends.request.autoAccepted")
                }
                Haptics.success()
                withAnimation(DS.Motion.pop) { successMessage = message }
                onAdded()
                try? await Task.sleep(nanoseconds: 900_000_000)
                dismiss()
            } catch let error as SocialError {
                errorMessage = error.localizedMessage(languageManager: languageManager)
                Haptics.error()
                errorShake += 1
            } catch {
                errorMessage = languageManager.text("friends.error.generic")
                Haptics.error()
                errorShake += 1
            }
            isSaving = false
        }
    }
}

// MARK: - Friend profile

/// A friend's page: their handle and avatar, whether they are in the app, the challenge
/// button, their league and duels, and what they read this week. Removing the friend is at
/// the bottom, as in Sophia.
struct FriendProfileView: View {
    @Environment(LanguageManager.self) private var languageManager
    @Environment(\.dismiss) private var dismiss

    let userId: UUID
    let fallbackHandle: String

    @State private var profile: FriendProfile?
    @State private var isLoading = true
    @State private var errorMessage: String?
    @State private var showRemoveConfirm = false
    @State private var isRemoving = false

    var body: some View {
        ZStack {
            DS.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    header

                    if isLoading {
                        ProgressView()
                            .frame(maxWidth: .infinity)
                            .padding(.top, 40)
                    } else if let profile {
                        loadedContent(profile)
                    } else if let errorMessage {
                        Text(errorMessage)
                            .font(DS.sans(.subheadline, .medium))
                            .foregroundStyle(DS.danger)
                            .padding(.top, 16)
                    }

                    if profile != nil {
                        Button(role: .destructive) {
                            showRemoveConfirm = true
                        } label: {
                            HStack(spacing: 8) {
                                if isRemoving { ProgressView() }
                                Text(languageManager.text("friends.remove"))
                            }
                        }
                        .buttonStyle(DSSecondaryButtonStyle(foreground: DS.danger))
                        .padding(.top, 24)
                        .disabled(isRemoving)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 8)
                .padding(.bottom, 120)
            }
            .scrollIndicators(.hidden)
        }
        .navigationBarHidden(true)
        .alert(languageManager.text("friends.remove.title"), isPresented: $showRemoveConfirm) {
            Button(languageManager.text("settings.reset.alert.cancel"), role: .cancel) {}
            Button(languageManager.text("friends.remove.confirm"), role: .destructive) {
                removeFriend()
            }
        } message: {
            Text(languageManager.text("friends.remove.message"))
        }
        .task { await load() }
    }

    /// Back on the leading side, the handle in the middle.
    private var header: some View {
        HStack(spacing: 10) {
            ProfileRoundButton(
                systemImage: "chevron.backward",
                accessibilityLabel: languageManager.text("elevateProfile.back")
            ) {
                dismiss()
            }
            Spacer(minLength: 0)
            Text("@\(profile?.handle ?? fallbackHandle)")
                .font(DS.sans(.callout, .heavy))
                .foregroundStyle(DS.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Spacer(minLength: 0)
            Color.clear.frame(width: 44, height: 44)
        }
    }

    @ViewBuilder
    private func loadedContent(_ profile: FriendProfile) -> some View {
        identityCard(profile)
            .padding(.top, 10)
            .dsStagger(0)
        if profile.canChallenge {
            challengeButton(profile)
                .padding(.top, 12)
                .dsStagger(1)
        } else if let note = languageNote(profile) {
            Text(note)
                .font(DS.sans(.footnote))
                .foregroundStyle(DS.inkSecondary)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 12)
                .dsStagger(1)
        }
        duelCard(profile)
            .padding(.top, 16)
            .dsStagger(2)
        statsGrid(profile)
            .padding(.top, 12)
            .dsStagger(3)
    }

    private func identityCard(_ profile: FriendProfile) -> some View {
        HStack(alignment: .center, spacing: 14) {
            AvatarCircle(
                avatarId: profile.avatarId,
                initial: String(profile.handle.prefix(1)).uppercased(with: Translations.locale),
                size: 80
            )
            .overlay(alignment: .bottomTrailing) {
                if profile.online {
                    DuelOnlineDot(size: 18)
                        .offset(x: -3, y: -3)
                }
            }
            .dsPopIn(delay: 0.1)
            VStack(alignment: .leading, spacing: 3) {
                Text("@\(profile.handle)")
                    .font(DS.title(.title3, .heavy))
                    .foregroundStyle(DS.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                if let presence = presenceText(profile) {
                    Text(presence)
                        .font(DS.sans(.footnote, .bold))
                        .foregroundStyle(profile.online ? DS.success : DS.inkSecondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
            }
            Spacer(minLength: 0)
        }
        .dsCard(padding: 16)
    }

    /// "Online", or "Seen 5 minutes ago": the system writes the duration in the app's language.
    private func presenceText(_ profile: FriendProfile) -> String? {
        if profile.online { return languageManager.text("duel.friend.online") }
        guard let seconds = profile.lastSeenSeconds else { return nil }
        let formatter = RelativeDateTimeFormatter()
        formatter.locale = languageManager.locale
        formatter.unitsStyle = .full
        let ago = formatter.localizedString(fromTimeInterval: -Double(max(seconds, 60)))
        return String(format: languageManager.text("friends.lastSeen"), ago)
    }

    /// A friendly duel needs both players in the same language: the questions are the same.
    private func languageNote(_ profile: FriendProfile) -> String? {
        guard let code = profile.lang, code != languageManager.current.rawValue else { return nil }
        let name = Translations.locale.localizedString(forIdentifier: code) ?? code
        return tr("Duels between friends are played in one language. @%@ plays in %@.", profile.handle, name)
    }

    /// "Challenge": a friendly duel, without trophies. The friend has 15 seconds to join.
    private func challengeButton(_ profile: FriendProfile) -> some View {
        VStack(spacing: 8) {
            Button {
                DuelFriendPresenter.present(.challenge(userId: profile.userId, handle: profile.handle, avatarId: profile.avatarId))
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: "bolt.fill")
                        .font(.system(size: 16, weight: .bold))
                    Text(languageManager.text("duel.friend.challenge"))
                }
            }
            .buttonStyle(DSPrimaryButtonStyle())

            HStack(spacing: 6) {
                if profile.online {
                    DuelOnlineDot(size: 10)
                }
                Text(languageManager.text(profile.online ? "duel.friend.online" : "duel.friend.offline"))
                    .font(DS.sans(.footnote))
                    .foregroundStyle(DS.inkSecondary)
            }
            .frame(maxWidth: .infinity)
        }
    }

    /// Their league and trophies, then their duels and our friendly duels.
    private func duelCard(_ profile: FriendProfile) -> some View {
        let league = DuelService.shared.home?.league(position: profile.leaguePosition)
        let leagueTitle: String = league.map { DuelFormat.leagueName($0, language: languageManager.current) }
            ?? String(format: languageManager.text("duel.league.position"), profile.leaguePosition)
        let shape = RoundedRectangle(cornerRadius: DS.Radius.card, style: .continuous)
        return VStack(alignment: .leading, spacing: 8) {
            ZStack {
                DuelLeagueBackdrop(league: league, thumb: true)
                DuelPalette.night.opacity(0.45)
                HStack(alignment: .center, spacing: 8) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(languageManager.text("tab.duels").uppercased(with: Translations.locale))
                            .font(DS.sans(.caption, .heavy))
                            .scriptTracking(0.8)
                            .foregroundStyle(.white)
                        Text(leagueTitle)
                            .font(DS.title(.title3, .heavy))
                            .foregroundStyle(.white)
                            .lineLimit(1)
                            .minimumScaleFactor(0.6)
                    }
                    Spacer(minLength: 8)
                    DuelTrophyCount(value: profile.trophies, size: 20, color: .white)
                }
                .padding(.horizontal, 16)
            }
            .frame(height: 96)
            .frame(maxWidth: .infinity)
            .clipShape(shape)
            .accessibilityElement(children: .combine)

            VStack(spacing: 0) {
                duelRow(label: "duel.stats.games", value: profile.duelGames.formatted(language: languageManager.current))
                ProfileRowDivider()
                duelRow(label: "duel.stats.wins", value: profile.duelWins.formatted(language: languageManager.current))
                ProfileRowDivider()
                duelRow(label: "duel.stats.best", value: profile.bestTrophies.formatted(language: languageManager.current))
                if profile.friendlyPlayed > 0 {
                    ProfileRowDivider()
                    duelRow(
                        label: "duel.friend.headToHead",
                        value: "\(profile.friendlyWon) – \(profile.friendlyLost)"
                    )
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 2)
            .dsCard(padding: 0)
        }
    }

    private func duelRow(label: String, value: String) -> some View {
        HStack {
            Text(languageManager.text(label))
                .font(DS.sans(.subheadline))
                .foregroundStyle(DS.inkSecondary)
            Spacer(minLength: 8)
            Text(value)
                .font(DS.sans(.subheadline, .bold))
                .monospacedDigit()
                .foregroundStyle(DS.ink)
                .environment(\.layoutDirection, .leftToRight)
        }
        .padding(.vertical, 11)
    }

    /// What they read: the streak, this week's points, every word read.
    private func statsGrid(_ profile: FriendProfile) -> some View {
        let thisWeek = profile.weekKey == League.shared.weekKey()
        return HStack(alignment: .top, spacing: 10) {
            friendStatTile(
                icon: "flame.fill",
                tint: DS.warm,
                value: profile.streak,
                label: languageManager.text("friends.stats.streak")
            )
            friendStatTile(
                icon: "star.fill",
                tint: DS.accent,
                value: thisWeek ? profile.weekPoints : 0,
                label: tr("Points this week")
            )
            friendStatTile(
                icon: "book.fill",
                tint: DS.success,
                value: profile.wordsRead,
                label: tr("Words read")
            )
        }
    }

    private func friendStatTile(icon: String, tint: Color, value: Int, label: String) -> some View {
        VStack(spacing: 4) {
            Image(systemName: icon)
                .font(.system(size: 15, weight: .bold))
                .foregroundStyle(tint)
                .frame(height: 20)
                .accessibilityHidden(true)
            Text(value.formatted(language: languageManager.current))
                .font(DS.title(.title3, .heavy))
                .foregroundStyle(DS.ink)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text(label)
                .font(DS.sans(.caption2))
                .foregroundStyle(DS.inkSecondary)
                .multilineTextAlignment(.center)
                .lineLimit(2, reservesSpace: true)
                .minimumScaleFactor(0.8)
        }
        .padding(.vertical, 12)
        .padding(.horizontal, 6)
        .frame(maxWidth: .infinity, alignment: .top)
        .dsCard(padding: 0)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("\(value), \(label)"))
    }

    private func load() async {
        isLoading = true
        errorMessage = nil
        do {
            profile = try await DuelLiveService.shared.friendProfile(userId: userId)
        } catch let error as SocialError {
            errorMessage = error.localizedMessage(languageManager: languageManager)
        } catch {
            errorMessage = languageManager.text("friends.error.generic")
        }
        isLoading = false
    }

    private func removeFriend() {
        isRemoving = true
        Task {
            do {
                try await SocialService.shared.removeFriend(userId: userId)
                await DuelService.shared.refreshLeaderboard()
                Haptics.soft()
                dismiss()
            } catch {
                errorMessage = languageManager.text("friends.error.generic")
            }
            isRemoving = false
        }
    }
}

// MARK: - Friends section (Duels tab)

/// Under the friends' trophies: the requests received, the member's handle, and the ways to add
/// a friend (by handle, by showing one's QR code, by scanning a friend's), as in Sophia.
struct FriendsSection: View {
    @Environment(LanguageManager.self) private var languageManager
    @Bindable var social: SocialService
    /// Called when a friend was added or a request accepted, to refresh the leaderboard.
    var onChange: () -> Void = {}

    @State private var showAddFriend = false
    @State private var showEditHandle = false
    @State private var showMyQR = false
    @State private var showScanner = false
    @State private var respondingIds: Set<UUID> = []

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if !social.pendingRequests.isEmpty {
                requestsCard
                    .transition(.scale(scale: 0.96).combined(with: .opacity))
            }
            handleCard
            addActions
        }
        .animation(DS.Motion.snappy, value: social.pendingRequests.count)
        .sheet(isPresented: $showAddFriend) {
            AddFriendSheet(myAvatarId: Avatars.mine) {
                refreshAfterAdd()
            }
            .presentationDetents([.medium, .large])
            .bovarySheetChrome()
        }
        .sheet(isPresented: $showEditHandle) {
            EditHandleSheet(currentHandle: social.myHandle ?? "") { _ in
                Task { await social.refreshAll() }
                onChange()
            }
            .presentationDetents([.medium])
            .bovarySheetChrome()
        }
        .sheet(isPresented: $showMyQR) {
            MyFriendQRSheet(avatarId: Avatars.mine) {
                refreshAfterAdd()
            }
            .bovarySheetChrome()
        }
        .sheet(isPresented: $showScanner) {
            FriendQRScannerSheet {
                refreshAfterAdd()
            }
            .bovarySheetChrome()
        }
    }

    private func refreshAfterAdd() {
        Task {
            await social.refreshPendingRequests()
            onChange()
        }
    }

    /// The member's handle, the one friends type to find them. Touching it opens the editor.
    private var handleCard: some View {
        Button {
            showEditHandle = true
        } label: {
            HStack(spacing: 12) {
                AvatarCircle(
                    avatarId: Avatars.mine,
                    initial: String((social.myHandle ?? "B").prefix(1)).uppercased(with: Translations.locale),
                    size: 42
                )
                VStack(alignment: .leading, spacing: 1) {
                    Text(languageManager.text("friends.you"))
                        .font(DS.sans(.caption, .bold))
                        .foregroundStyle(DS.inkSecondary)
                    Text("@\(social.myHandle ?? "…")")
                        .font(DS.sans(.callout, .bold))
                        .foregroundStyle(DS.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                }
                Spacer(minLength: 8)
                Image(systemName: "pencil")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(DS.accent)
                    .frame(width: 34, height: 34)
                    .background(Circle().fill(DS.accentTint))
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .contentShape(Rectangle())
        }
        .buttonStyle(FriendRowPress())
        .dsCard(padding: 0)
        .accessibilityLabel(Text(languageManager.text("friends.handle.edit.title")))
    }

    /// "Add a friend" as the main button, then "My QR code" and "Scan".
    private var addActions: some View {
        VStack(spacing: 10) {
            Button {
                showAddFriend = true
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: "person.badge.plus")
                        .font(.system(size: 16, weight: .bold))
                    Text(languageManager.text("friends.add.title"))
                }
            }
            .buttonStyle(DSPrimaryButtonStyle())

            HStack(spacing: 10) {
                FriendQRActionButton(systemImage: "qrcode", title: languageManager.text("profile.qr.mine")) {
                    showMyQR = true
                }
                FriendQRActionButton(systemImage: "qrcode.viewfinder", title: languageManager.text("profile.qr.scan")) {
                    showScanner = true
                }
            }
        }
    }

    // MARK: Requests received

    private var requestsCard: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                DSEyebrow(text: languageManager.text("friends.requests.title"))
                Spacer()
                Text("\(social.pendingRequests.count)")
                    .font(DS.sans(.caption2, .heavy))
                    .foregroundStyle(.white)
                    .monospacedDigit()
                    .padding(.horizontal, 7)
                    .padding(.vertical, 2)
                    .background(DS.accent, in: Capsule())
                    .contentTransition(.numericText())
            }
            .padding(.horizontal, 16)
            .padding(.top, 14)
            .padding(.bottom, 8)

            ForEach(Array(social.pendingRequests.enumerated()), id: \.element.id) { index, request in
                if index > 0 {
                    ProfileRowDivider()
                        .padding(.horizontal, 16)
                }
                requestRow(request)
                    .transition(.scale(scale: 0.9).combined(with: .opacity))
            }
            .padding(.bottom, 6)
        }
        .dsCard(padding: 0)
    }

    private func requestRow(_ request: FriendRequest) -> some View {
        HStack(spacing: 12) {
            AvatarCircle(avatarId: nil, initial: String(request.handle.prefix(1)).uppercased(with: Translations.locale), size: 38)

            Text("@\(request.handle)")
                .font(DS.sans(.subheadline, .bold))
                .foregroundStyle(DS.ink)
                .lineLimit(1)

            Spacer(minLength: 8)

            Button {
                respond(request, accept: false)
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(DS.inkSecondary)
                    .frame(width: 40, height: 40)
                    .background(DS.surface, in: Circle())
                    .overlay { Circle().strokeBorder(DS.hairline, lineWidth: 1.5) }
                    .contentShape(Circle())
            }
            .buttonStyle(PressableStyle(scale: 0.84, haptic: false))
            .disabled(respondingIds.contains(request.requestId))
            .accessibilityLabel(Text(languageManager.text("friends.requests.decline")))

            Button {
                respond(request, accept: true)
            } label: {
                Image(systemName: "checkmark")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: 40, height: 40)
                    .background(DS.accent, in: Circle())
                    .contentShape(Circle())
            }
            .buttonStyle(PressableStyle(scale: 0.84, haptic: false))
            .disabled(respondingIds.contains(request.requestId))
            .accessibilityLabel(Text(languageManager.text("friends.requests.accept")))
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
    }

    private func respond(_ request: FriendRequest, accept: Bool) {
        guard !respondingIds.contains(request.requestId) else { return }
        if accept {
            Haptics.success()
        } else {
            Haptics.soft()
        }
        respondingIds.insert(request.requestId)
        Task {
            try? await social.respondToRequest(requestId: request.requestId, accept: accept)
            respondingIds.remove(request.requestId)
            if accept { onChange() }
        }
    }
}

/// « Mon QR code », « Scanner » : un bouton secondaire (carte blanche bordée) avec son pictogramme.
struct FriendQRActionButton: View {
    let systemImage: String
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: systemImage)
                    .font(.system(size: 16, weight: .semibold))
                Text(title)
                    .font(DS.sans(.subheadline, .bold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            .foregroundStyle(DS.ink)
            .padding(.horizontal, 10)
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .dsOptionCard(.idle)
            .contentShape(RoundedRectangle(cornerRadius: DS.Radius.card, style: .continuous))
        }
        .buttonStyle(.pressable)
    }
}

/// Le retour au toucher des lignes et des colonnes du classement des amis.
struct FriendRowPress: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .opacity(configuration.isPressed ? 0.92 : 1)
            .animation(DS.Motion.press, value: configuration.isPressed)
    }
}

// MARK: - Errors

extension SocialError {
    func localizedMessage(languageManager: LanguageManager) -> String {
        switch self {
        case .notSignedIn:
            return languageManager.text("friends.error.notSignedIn")
        case .invalidHandle:
            return languageManager.text("friends.error.invalidHandle")
        case .handleTaken:
            return languageManager.text("friends.error.handleTaken")
        case .handleNotAllowed:
            return languageManager.text("friends.error.handleNotAllowed")
        case .userNotFound:
            return languageManager.text("friends.error.userNotFound")
        case .cannotAddSelf:
            return languageManager.text("friends.error.cannotAddSelf")
        case .notFriends:
            return languageManager.text("friends.error.notFriends")
        case .alreadyFriends:
            return languageManager.text("friends.error.alreadyFriends")
        case .requestAlreadySent:
            return languageManager.text("friends.error.requestAlreadySent")
        case .requestNotFound:
            return languageManager.text("friends.error.requestNotFound")
        case .underlying:
            return languageManager.text("friends.error.generic")
        }
    }
}
