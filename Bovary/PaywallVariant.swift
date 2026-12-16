import Foundation

/// Which version of the paywall this install sees, set from Supabase
/// (table `paywall_variants`) without an app update.
///
/// Each version names a RevenueCat offering for the paywall (the paywall
/// sells its yearly plan only) and, maybe, the
/// offering of the lower price shown once the paywall is closed. Each install
/// draws its version once, by weight, among the versions whose weight is above
/// 0, and keeps it: a new weight only changes what the next installs draw. A
/// version deleted from the table sends its installs to a new draw.
///
/// A version whose offering is `current` hands the choice to RevenueCat: the
/// paywall shows the customer's current offering, so an Experiment (A/B/C
/// test of prices, with or without trial) or a Targeting rule set in the
/// RevenueCat dashboard decides, with no app update. The lower price is then
/// the offering named by the metadata `discount_offering` of that offering.
///
/// Without any version (no weight above 0, or Supabase never reached), the
/// paywall shows RevenueCat's current offering and the offering "discount".
///
/// The Android app draws the same way (PaywallVariant.kt).
enum PaywallVariant {
    struct Row: Codable, Equatable {
        let id: String
        let weight: Int
        let offering: String
        let discountOffering: String?

        enum CodingKeys: String, CodingKey {
            case id, weight, offering
            case discountOffering = "discount_offering"
        }
    }

    /// The name recorded when the paywall shows the current offering.
    static let defaultID = "default"

    /// The offering of a version that lets RevenueCat choose (Experiments,
    /// Targeting): the customer's current offering.
    static let currentOffering = "current"
    /// The key of an offering's metadata, in RevenueCat, that names its lower price.
    static let discountKey = "discount_offering"
    /// That metadata's value for no lower price.
    static let noDiscount = "none"

    /// The name recorded for an offering RevenueCat chose: `rc_` and its
    /// identifier, in the letters the database keeps.
    static func revenueCatID(_ offering: String) -> String {
        let letters = offering.lowercased().map { ($0.isASCII && ($0.isLetter || $0.isNumber)) || $0 == "_" ? $0 : "_" }
        return String(("rc_" + String(letters)).prefix(40))
    }

    private static let assignedKey = "paywallVariant"
    private static let reportedKey = "paywallVariantReported"

    /// The version drawn for this install, kept between launches.
    static var assigned: Row? {
        get {
            guard let data = UserDefaults.standard.data(forKey: assignedKey) else { return nil }
            return try? JSONDecoder().decode(Row.self, from: data)
        }
        set {
            if let newValue, let data = try? JSONEncoder().encode(newValue) {
                UserDefaults.standard.set(data, forKey: assignedKey)
            } else {
                UserDefaults.standard.removeObject(forKey: assignedKey)
            }
        }
    }

    /// The version the paywall shows now: the one drawn, or "default" when the
    /// paywall shows the current offering. Every paywall and purchase event carries it.
    private(set) static var current = defaultID

    /// The versions in Supabase, read once per launch.
    private static var loading: Task<[Row]?, Never>?

    /// The version of this install: drawn now if it has none yet. Nil means
    /// the current offering, as before.
    @MainActor
    static func resolve() async -> Row? {
        if loading == nil {
            loading = Task { await fetch() }
        }
        guard let rows = await loading?.value else {
            // Supabase out of reach: the version drawn on an earlier launch, if
            // any. The next paywall asks again.
            loading = nil
            return assigned
        }
        let chosen = choose(from: rows, kept: assigned, roll: Double.random(in: 0..<1))
        assigned = chosen
        return chosen
    }

    /// Keeps the version already drawn while it is in the table (with its
    /// offerings as they are now), or draws one by weight.
    static func choose(from rows: [Row], kept: Row?, roll: Double) -> Row? {
        if let kept, let row = rows.first(where: { $0.id == kept.id }) {
            return row
        }
        return draw(rows, roll: roll)
    }

    /// One version, each with a chance proportional to its weight. `roll` is in [0, 1).
    static func draw(_ rows: [Row], roll: Double) -> Row? {
        let candidates = rows.filter { $0.weight > 0 }.sorted { $0.id < $1.id }
        let total = candidates.reduce(0) { $0 + $1.weight }
        guard total > 0 else { return nil }
        var point = roll * Double(total)
        for row in candidates {
            point -= Double(row.weight)
            if point < 0 { return row }
        }
        return candidates.last
    }

    /// Records the version the paywall shows, once each time it changes.
    @MainActor
    static func showing(_ id: String, assigned row: Row?) {
        current = id
        guard UserDefaults.standard.string(forKey: reportedKey) != id else { return }
        UserDefaults.standard.set(id, forKey: reportedKey)
        Analytics.track("paywall_variant", [
            "variant": id, "assigned": row?.id,
            "offering": row?.offering, "discount_offering": row?.discountOffering
        ])
    }

    /// The events that say which version they come from.
    static func concerns(_ event: String) -> Bool {
        event.hasPrefix("paywall_") || event.hasPrefix("purchase_") || event.hasPrefix("restore_")
            || event.hasPrefix("trial_") || event == "onboarding_trial_step" || event == "premium_status_changed"
            || event == "premium_crown_tapped"
    }

    /// The table, or nil when it doesn't answer within five seconds: the plans
    /// can't wait longer than that.
    private static func fetch() async -> [Row]? {
        await withTaskGroup(of: [Row]?.self) { group in
            group.addTask { await request() }
            group.addTask {
                try? await Task.sleep(nanoseconds: 5_000_000_000)
                return nil
            }
            let first = await group.next() ?? nil
            group.cancelAll()
            return first
        }
    }

    private static func request() async -> [Row]? {
        guard let data = try? await Backend.shared.client.from("paywall_variants")
            .select("id,weight,offering,discount_offering")
            .execute().data else { return nil }
        return try? JSONDecoder().decode([Row].self, from: data)
    }
}
