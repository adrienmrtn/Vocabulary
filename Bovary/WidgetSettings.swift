import SwiftUI
import WidgetKit

/// What the app shares with its widget: the language being learned and the
/// widget's colour. Both live in the App Group's defaults, which need the
/// "App Groups" capability with this identifier on the app and on the widget.
/// Without it the widget keeps its own defaults (device language, blue).
enum WidgetSettings {
    static let group = "group.com.vikstudios.bovary"
    static let colorKey = "widgetColor"
    static let languageKey = "widgetLanguage"

    static let defaults = UserDefaults(suiteName: group)

    /// Background and text colours, in the order the widget knows them.
    /// Keep in step with `WidgetPalette` in `BovaryWidget.swift`.
    static let colors: [(name: String, background: Color, text: Color)] = [
        ("Blue", Color(hex: 0x3259AE), .white),
        ("Cream", Color(hex: 0xFFF8F4), Color(hex: 0x1B1A2E)),
        ("Coral", Color(hex: 0xF54B40), .white),
        ("Mustard", Color(hex: 0xFAB128), Color(hex: 0x1B1A2E)),
        ("Lime", Color(hex: 0xE4F06A), Color(hex: 0x1B1A2E)),
        ("Purple", Color(hex: 0x762C89), .white),
        ("Teal", Color(hex: 0x1F8A8C), .white),
        ("Pink", Color(hex: 0xF9A8D4), Color(hex: 0x1B1A2E))
    ]

    /// Tell the widget which language the member learns, and redraw it.
    static func setLanguage(_ language: AppLanguage) {
        defaults?.set(language.rawValue, forKey: languageKey)
        reload()
    }

    static func reload() {
        WidgetCenter.shared.reloadAllTimelines()
    }
}

/// The small widget as it will look on the Home Screen.
struct WidgetPreview: View {
    let color: Int

    /// Today's word: the one the widget shows.
    private let word = Catalog.wordOfTheDay()

    var body: some View {
        let style = WidgetSettings.colors[min(max(color, 0), WidgetSettings.colors.count - 1)]
        VStack(alignment: .leading, spacing: 6) {
            Text(tr("WORD OF THE DAY"))
                .font(.system(size: 10, weight: .bold))
                .scriptTracking(1)
                .opacity(0.8)
            Text(word.text)
                .font(.serif(24))
                .minimumScaleFactor(0.6)
                .lineLimit(1)
            Text(word.definition)
                .font(.system(size: 13))
                .lineLimit(4)
            Spacer(minLength: 0)
        }
        .foregroundStyle(style.text)
        .padding(16)
        .frame(width: 158, height: 158, alignment: .topLeading)
        .background(style.background)
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).stroke(Color.line, lineWidth: 1.5))
        .shadow(color: Color.ink.opacity(0.14), radius: 12, y: 10)
    }
}

/// The preview and the row of colours, shared by onboarding and Profile.
struct WidgetColorPicker: View {
    @AppStorage(WidgetSettings.colorKey, store: WidgetSettings.defaults) private var color = 0

    var body: some View {
        VStack(spacing: 20) {
            WidgetPreview(color: color)
            VStack(spacing: 8) {
                SectionLabel(text: "Widget color")
                HStack(spacing: 6) {
                    ForEach(WidgetSettings.colors.indices, id: \.self) { index in
                        Button {
                            Haptics.select()
                            Analytics.track("widget_color_changed", ["color": WidgetSettings.colors[index].name])
                            color = index
                            WidgetSettings.reload()
                        } label: {
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .fill(WidgetSettings.colors[index].background)
                                .frame(height: 44)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .stroke(index == color ? Color.brandBlue : Color.line,
                                                lineWidth: index == color ? 3 : 1.5)
                                )
                        }
                        .accessibilityLabel(tr(WidgetSettings.colors[index].name))
                    }
                }
            }
        }
        .foregroundStyle(Color.ink)
    }
}

/// How to put the widget on the Home Screen: iOS lets only the member do it.
struct WidgetSteps: View {
    private let steps = [
        "Touch and hold an empty area of your Home Screen",
        "Tap Edit or +, then Add Widget",
        "Search for Bovary and choose a size"
    ]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            SectionLabel(text: "Add it to your Home Screen")
            ForEach(steps.indices, id: \.self) { index in
                HStack(alignment: .top, spacing: 12) {
                    Text("\(index + 1)")
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(.white)
                        .frame(width: 26, height: 26)
                        .background(Circle().fill(Color.brandBlue))
                    Text(tr(steps[index]))
                        .font(.system(size: 16))
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.top, 2)
                }
            }
        }
        .foregroundStyle(Color.ink)
    }
}

struct WidgetScreen: View {
    var body: some View {
        ScrollView {
            VStack(spacing: 28) {
                WidgetColorPicker()
                WidgetSteps()
            }
            .padding(20)
        }
        .background(Color.cream)
        .wideMargins()
        .tabBarClearance()
        .navigationTitle(tr("Home Screen widgets"))
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { Haptics.page() }
        .trackScreen("widgets")
    }
}
