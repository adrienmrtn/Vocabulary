import XCTest

func keep(_ t: XCTestCase, _ name: String) {
    let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot()); a.name = name; a.lifetime = .keepAlways; t.add(a)
}

final class ReminderProbe: XCTestCase {
    func testColdTap() {
        let app = XCUIApplication(bundleIdentifier: "com.vikstudios.artura"), home = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        app.launchArguments = ["-demoProfile", "YES", "-noSplash", "YES", "-appTab", "profile"]
        app.launch(); sleep(6)
        let toggle = app.switches.firstMatch
        for _ in 0..<4 where !toggle.isHittable { app.swipeUp(); sleep(1) }
        print("PROBE switch", toggle.exists, toggle.label, toggle.value ?? "")
        if (toggle.value as? String) == "1" { toggle.switches.firstMatch.tap(); sleep(1) }
        toggle.switches.firstMatch.tap(); sleep(2)
        let allow = home.buttons["Allow"]; if allow.waitForExistence(timeout: 5) { allow.tap() }
        sleep(3); keep(self, "reminder-on")
        app.terminate()
        let banner = home.otherElements["NotificationShortLookView"].firstMatch
        XCTAssert(banner.waitForExistence(timeout: 60)); keep(self, "reminder-banner"); banner.tap(); sleep(9); keep(self, "reminder-lesson")
        print("PROBE state", app.state.rawValue)
        XCTAssert(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Pearl'")).firstMatch.waitForExistence(timeout: 10))
    }
}

final class SidewaysProbe: XCTestCase {
    func testPictures() {
        let app = XCUIApplication(bundleIdentifier: "com.vikstudios.artura")
        XCUIDevice.shared.orientation = .landscapeLeft
        for (name, extra) in [("home", []), ("explore", ["-appTab", "explore"]), ("games", ["-appTab", "games"]), ("lesson", ["-openArtwork", "perle"]),
                              ("plans", ["-paywall", "plans"]), ("session", ["-reviewSession", "YES"])] as [(String, [String])] {
            app.launchArguments = ["-demoProfile", "YES", "-noSplash", "YES"] + extra
            app.launch(); sleep(8); keep(self, "ipadside-" + name)
        }
        app.launchArguments = ["-noSplash", "YES"]; app.launch(); sleep(8); keep(self, "ipadside-hello")
    }
}
