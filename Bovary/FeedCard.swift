import SwiftUI

/// The one card of the feed: a word, a speech, a quotation, an expression or
/// a question all wear it. A picture from edge to edge that ends on a curve,
/// like, save and share on its lower corner, then on the leading side a
/// badge, the title, a few lines, and one blue button at the same height on
/// every page.
struct FeedCard<Cover: View, Extra: View>: View {
    struct Badge {
        /// Already translated.
        let text: String
        let art: String
        var ground: Color = .blueTint
    }

    let theme: AppTheme
    let badge: Badge
    /// The line over the title: who said it, and when.
    var kicker: String? = nil
    let title: String
    var titleSize: CGFloat = 30
    var titleLines = 3
    /// Already translated.
    let cta: String
    var ctaSymbol = "play.fill"
    var hint = false
    var bottomRoom: CGFloat = 110
    let liked: Bool
    let like: () -> Void
    /// Whether the word is in a collection, and the way to put it in one.
    var saved = false
    var save: (() -> Void)? = nil
    let shareText: String
    var onShare: () -> Void = {}
    /// Where the tap came from: "card" or "button".
    let open: (String) -> Void
    @ViewBuilder let cover: () -> Cover
    @ViewBuilder let extra: () -> Extra

    var body: some View {
        GeometryReader { proxy in
            VStack(alignment: .leading, spacing: 0) {
                // Half the page; it gives way to a long text down to a third.
                Color.clear
                    .overlay { cover() }
                    // A light veil under the status bar: the time reads on a dark picture.
                    .overlay(alignment: .top) {
                        LinearGradient(colors: [Color.white.opacity(0.6), Color.white.opacity(0)],
                                       startPoint: .top, endPoint: .bottom)
                            .frame(height: 76)
                    }
                    .clipped()
                    .clipShape(ArcBottom())
                    .accessibilityHidden(true)
                    .overlay(alignment: .bottomTrailing) {
                        rail
                            .padding(.trailing, 16)
                            .padding(.bottom, 26)
                    }
                    .frame(width: proxy.size.width)
                    .frame(minHeight: proxy.size.height * 0.34, maxHeight: proxy.size.height * 0.5)
                texts
                    .contentShape(Rectangle())
                    .onTapGesture {
                        Haptics.tap()
                        open("card")
                    }
                    .padding(.horizontal, 24)
                    .padding(.top, 2)
                    .layoutPriority(1)
                Spacer(minLength: 8)
                    .layoutPriority(-1)
                button
                    .padding(.horizontal, 24)
                    .layoutPriority(1)
                ScrollHint(text: hint ? tr("Swipe up for more words") : nil)
                    .padding(.top, 10)
                    // The tab bar sits below.
                    .padding(.bottom, bottomRoom)
                    .layoutPriority(1)
            }
            .frame(width: proxy.size.width, height: proxy.size.height, alignment: .top)
        }
        .foregroundStyle(theme.text)
        .background(theme.ground)
        .environment(\.layoutDirection, Translations.language.isRightToLeft ? .rightToLeft : .leftToRight)
    }

    private var texts: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 6) {
                Image(badge.art)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .accessibilityHidden(true)
                Text(badge.text.uppercased(with: Translations.locale))
                    .font(.figtree(12, .bold))
                    .scriptTracking(0.8)
                    .foregroundStyle(Color.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .padding(.leading, 8)
            .padding(.trailing, 12)
            .frame(height: 28)
            .background(Capsule().fill(badge.ground))
            VStack(alignment: .leading, spacing: 0) {
                if let kicker, !kicker.isEmpty {
                    Text(kicker)
                        .font(.figtree(15))
                        .opacity(0.65)
                }
                Text(verbatim: title)
                    .font(.slab(titleSize))
                    .lineLimit(titleLines)
                    .minimumScaleFactor(0.5)
                    .accessibilityAddTraits(.isHeader)
            }
            extra()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var button: some View {
        Button {
            Haptics.tap()
            open("button")
        } label: {
            HStack(spacing: 8) {
                Text(cta)
                    .font(.figtree(17, .semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Image(systemName: ctaSymbol)
                    .font(.system(size: 12, weight: .bold))
            }
            .foregroundStyle(theme.isPlain ? Color.white : theme.ground)
            .padding(.horizontal, 20)
            .frame(maxWidth: .infinity)
            .frame(height: 56)
            .background(PillGround(fill: theme.isPlain ? .brandBlue : theme.text,
                                   lip: theme.isPlain ? .blueDark : theme.text.opacity(0.5)))
            .padding(.bottom, 3)
            .contentShape(Capsule())
        }
        .buttonStyle(PressStyle())
    }

    /// Like, save and share, on the trailing side as on a video feed.
    private var rail: some View {
        VStack(spacing: 12) {
            Button(action: like) {
                disc(liked ? "heart.fill" : "heart", tint: liked ? .accentPink : .ink)
                    .scaleEffect(liked ? 1.08 : 1)
                    .animation(.spring(response: 0.3, dampingFraction: 0.55), value: liked)
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(tr("Like"))
            .accessibilityAddTraits(liked ? [.isSelected, .isButton] : .isButton)
            if let save {
                Button {
                    Haptics.tap()
                    save()
                } label: {
                    disc(saved ? "bookmark.fill" : "bookmark", tint: saved ? .brandBlue : .ink)
                }
                .buttonStyle(PressStyle())
                .accessibilityLabel(tr("Add to a collection"))
            }
            ShareLink(item: shareText) {
                disc("square.and.arrow.up", tint: .ink)
            }
            .simultaneousGesture(TapGesture().onEnded(onShare))
            .accessibilityLabel(tr("Share"))
        }
    }

    private func disc(_ symbol: String, tint: Color) -> some View {
        Image(systemName: symbol)
            .font(.system(size: 19, weight: .semibold))
            .foregroundStyle(tint)
            .frame(width: 46, height: 46)
            .background(Circle().fill(Color.white).shadow(color: .black.opacity(0.2), radius: 7, y: 4))
            .contentShape(Circle())
    }
}

extension AppTheme {
    /// The white theme, the default: the brand's blues stand on it.
    var isPlain: Bool { name == "White" }
}

/// The meaning of a word on its card, on a pale ground with a blue edge.
struct FeedMeaning: View {
    let text: String
    let theme: AppTheme

    var body: some View {
        Text(text)
            .font(.figtree(19, .medium))
            .lineSpacing(3)
            .lineLimit(4)
            .minimumScaleFactor(0.8)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(theme.isPlain ? Color.blueTint : theme.text.opacity(0.1)))
            .overlay(alignment: .leading) {
                Capsule().fill(theme.isPlain ? Color.brandBlue : theme.text).frame(width: 4).padding(.vertical, 10)
            }
    }
}

/// A word that has no lesson: its drawing, its meaning, a sentence, and the
/// way to its page.
struct WordCard: View {
    let word: Word
    let theme: AppTheme
    var hint = false
    var bottomRoom: CGFloat = 110
    let save: () -> Void
    let open: () -> Void
    @ObservedObject private var store = UserStore.shared

    var body: some View {
        let today = Catalog.isWordOfTheDay(word.text)
        FeedCard(theme: theme,
                 badge: .init(text: tr(today ? "Word of the day" : "Word"), art: today ? "obj_idea" : "obj_book",
                              ground: today ? .sunYellow : .blueTint),
                 title: word.text, titleSize: 38, titleLines: 1,
                 cta: tr("Discover its story"), hint: hint, bottomRoom: bottomRoom,
                 liked: store.isFavorite(word.text),
                 like: {
                     Haptics.tap()
                     store.toggleFavorite(word.text)
                 },
                 saved: store.isSaved(word.text), save: save,
                 shareText: "\(word.text): \(word.definition)\n\n\(tr("Learn a new word every day with Bovary")) \(Links.share.absoluteString)",
                 onShare: {
                     Analytics.track("word_shared", ["lemma": word.text, "source": "feed"])
                     Rewards.shared.noteShare()
                 },
                 open: { _ in open() },
                 cover: { LessonCover(name: FeedArt.art(for: word)) },
                 extra: {
                     Button {
                         Haptics.tap()
                         Speaker.shared.say(word.text)
                         Analytics.track("pronunciation_played", ["lemma": word.text, "source": "feed"])
                     } label: {
                         HStack(spacing: 8) {
                             Text(word.pronunciation.isEmpty ? tr("Listen") : ipaText(word.pronunciation))
                                 .font(.figtree(16, .medium))
                             Image(systemName: "speaker.wave.2")
                                 .font(.system(size: 14, weight: .semibold))
                         }
                         .opacity(0.65)
                         .contentShape(Rectangle())
                     }
                     .buttonStyle(PressStyle())
                     .accessibilityLabel(tr("Listen to %@", "\(word.text)"))
                     FeedMeaning(text: word.definition, theme: theme)
                     if !word.example.isEmpty {
                         Text(verbatim: Quotes.wrap(word.example))
                             .font(.figtree(16).readingItalic())
                             .opacity(0.75)
                             .lineSpacing(2)
                             .lineLimit(3)
                             .minimumScaleFactor(0.85)
                     }
                 })
    }
}
