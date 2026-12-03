package com.vikstudios.bovary

import com.vikstudios.bovary.analytics.AnalyticsJson
import com.vikstudios.bovary.analytics.EventQueue
import com.vikstudios.bovary.analytics.EventSender
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.util.UUID

/** The queue, the batches and the JSON that `log_events` reads (supabase/migrations/20261202170000_analytics.sql). */
class AnalyticsTest {
    private fun tempFile(): File = File.createTempFile("analytics", ".json").apply {
        delete()
        deleteOnExit()
    }

    private var counter = 0

    private fun event(name: String = "word_viewed", props: Map<String, Any?> = mapOf("lemma" to "ennui")): JsonObject =
        AnalyticsJson.event(
            id = UUID.randomUUID().toString(),
            name = name,
            ts = AnalyticsJson.timestamp(1_796_000_000_000L + counter++),
            sessionId = UUID.randomUUID().toString(),
            screen = "words",
            language = "fr",
            appVersion = "1.0",
            isPremium = false,
            props = AnalyticsJson.props(props),
        )

    // The queue

    @Test
    fun theQueueSurvivesTheProcess() {
        val file = tempFile()
        val queue = EventQueue(file)
        val added = List(30) { event() }
        added.forEach { queue.add(it) }
        queue.save()

        val reloaded = EventQueue(file)
        assertEquals(added.map { EventQueue.id(it) }, reloaded.ids())
        assertEquals(added, reloaded.batch(100))
    }

    @Test
    fun aDamagedFileGivesAnEmptyQueue() {
        val file = tempFile()
        file.writeText("{not json")
        assertEquals(0, EventQueue(file).size)
    }

    @Test
    fun theQueueKeepsTheNewestWhenFull() {
        val queue = EventQueue(null, capacity = 10)
        val added = List(15) { event() }
        added.forEach { queue.add(it) }
        assertEquals(10, queue.size)
        assertEquals(added.takeLast(10).map { EventQueue.id(it) }, queue.ids())
    }

    // Batches

    @Test
    fun aBatchLeavesAtTwentyFiveEvents() {
        val queue = EventQueue(null)
        repeat(EventSender.FLUSH_AT - 1) { assertTrue(queue.add(event()) < EventSender.FLUSH_AT) }
        assertTrue(queue.add(event()) >= EventSender.FLUSH_AT)
    }

    @Test
    fun everythingIsSentInBatchesOfAtMostTheBatchSize() = runTest {
        val file = tempFile()
        val queue = EventQueue(file)
        repeat(450) { queue.add(event()) }
        val sizes = mutableListOf<Int>()
        val sender = EventSender(queue) { batch -> sizes.add(batch.size); true }
        assertTrue(sender.flush())
        assertEquals(listOf(200, 200, 50), sizes)
        assertTrue(sizes.all { it <= 500 })
        assertEquals(0, queue.size)
        // What was sent is gone from the disk too.
        assertEquals(0, EventQueue(file).size)
    }

    @Test
    fun aFailedSendKeepsTheEventsAndNeverSendsOneTwice() = runTest {
        val file = tempFile()
        val queue = EventQueue(file)
        val added = List(260) { event() }
        added.forEach { queue.add(it) }

        val received = mutableListOf<String>()
        var fail = true
        // The first batch reaches the server, the second fails.
        var calls = 0
        val sender = EventSender(queue) { batch ->
            calls++
            if (calls == 2 && fail) {
                false
            } else {
                received += batch.mapNotNull { EventQueue.id(it) }
                true
            }
        }
        assertFalse(sender.flush())
        assertEquals(60, queue.size)
        // The process dies here: the events left are on disk.
        val reloaded = EventQueue(file)
        assertEquals(60, reloaded.size)

        fail = false
        val again = EventSender(reloaded) { batch ->
            received += batch.mapNotNull { EventQueue.id(it) }
            true
        }
        assertTrue(again.flush())
        assertEquals(added.map { EventQueue.id(it) }, received)
        assertEquals(received.size, received.toSet().size)
        assertEquals(0, reloaded.size)
    }

    @Test
    fun anErrorWhileSendingIsAFailure() = runTest {
        val queue = EventQueue(null)
        queue.add(event())
        val sender = EventSender(queue) { throw IllegalStateException("offline") }
        assertFalse(sender.flush())
        assertEquals(1, queue.size)
    }

    // The JSON

    private val uuid = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    private val eventNames = listOf(
        "first_open", "app_launch", "session_start", "app_foreground", "app_background", "screen_viewed",
        "onboarding_step", "onboarding_answer", "onboarding_back", "onboarding_name", "onboarding_completed",
        "onboarding_replayed", "language_changed", "notification_permission", "notification_opened", "word_viewed",
        "word_detail_opened", "pronunciation_played", "word_shared", "favorite_added", "favorite_removed",
        "saved_added", "saved_removed", "collection_created", "collection_renamed", "collection_deleted",
        "collection_word_removed", "custom_word_added", "custom_word_deleted", "name_changed",
        "feed_filter_changed", "theme_changed", "icon_style_changed", "app_icon_applied", "widget_color_changed",
        "voice_changed", "widgets_changed", "game_started", "game_answer", "game_finished", "game_abandoned",
        "paywall_viewed", "paywall_closed", "paywall_dismissed", "premium_crown_tapped", "purchase_started",
        "purchase_completed", "purchase_cancelled", "purchase_failed", "restore_started", "restore_finished",
        "premium_status_changed", "account_sign_in_started", "account_connected", "account_failed",
        "account_sign_in_cancelled", "account_skipped", "account_signed_out", "account_deleted",
        "rating_prompt_requested", "rating_prompt_result",
    )

    @Test
    fun everyEventNameIsOneTheServerTakes() {
        eventNames.forEach { assertTrue(it, AnalyticsJson.NAME.matches(it)) }
        assertFalse(AnalyticsJson.NAME.matches("Word_viewed"))
        assertFalse(AnalyticsJson.NAME.matches("word-viewed"))
    }

    @Test
    fun anEventHasTheShapeTheServerReads() {
        val made = event("onboarding_answer", mapOf(
            "question" to "How old are you?",
            "answers" to listOf("25 to 34"),
            "index" to 3,
            "seconds" to 2.5,
            "multiple" to false,
            "missing" to null,
        ))
        assertTrue(uuid.matches(made["event_id"]!!.jsonPrimitive.content))
        assertTrue(uuid.matches(made["session_id"]!!.jsonPrimitive.content))
        assertEquals("onboarding_answer", made["name"]!!.jsonPrimitive.content)
        assertNotNull(Instant.parse(made["ts"]!!.jsonPrimitive.content))
        assertEquals("fr", made["language"]!!.jsonPrimitive.content)
        assertEquals("1.0", made["app_version"]!!.jsonPrimitive.content)
        assertEquals("false", made["is_premium"]!!.jsonPrimitive.content)
        val props = made["props"]!!.jsonObject
        assertFalse(props.containsKey("missing"))
        assertEquals(JsonArray(listOf(JsonPrimitive("25 to 34"))), props["answers"])
        assertEquals(3, props["index"]!!.jsonPrimitive.content.toInt())
        assertTrue(AnalyticsJson.size(props) <= 4096)
    }

    @Test
    fun timestampsAreIsoInUtc() {
        assertEquals("2026-12-03T09:15:02.123Z", AnalyticsJson.timestamp(Instant.parse("2026-12-03T09:15:02.123Z").toEpochMilli()))
    }

    @Test
    fun largeDetailsAreMadeSmallEnough() {
        val huge = mapOf(
            "words" to List(50) { "x".repeat(200) },
            "text" to "y".repeat(500),
            "other" to "z".repeat(500),
            "more" to "w".repeat(500),
            "again" to "v".repeat(500),
            "count" to 7,
        )
        val props = AnalyticsJson.props(huge)
        assertTrue(AnalyticsJson.size(props) <= AnalyticsJson.MAX_PROPS_BYTES)
        assertEquals(7, props["count"]!!.jsonPrimitive.content.toInt())
    }

    @Test
    fun theInstallHasTheShapeTheServerReads() {
        val install = AnalyticsJson.install(
            mapOf(
                "install_id" to UUID.randomUUID().toString(),
                "installed_at" to Instant.parse("2026-12-03T09:15:02Z"),
                "is_reinstall" to false,
                "app_version" to "1.0",
                "build" to "12",
                "device_languages" to listOf("fr-FR", "en-US"),
                "utc_offset_min" to 60,
                "display_name" to null,
                "widgets" to listOf("word"),
                "premium_expires_at" to java.util.Date(1_800_000_000_000L),
            ),
            mapOf(
                "channel" to "play",
                "installer" to "com.android.vending",
                "onboarded" to true,
                "screen" to "411x891",
                "scale" to 2.625,
                "font_scale" to 1.0,
                "voiceover" to false,
                "reduce_motion" to false,
                "bold_text" to false,
                "low_power" to false,
                "dark_mode" to false,
                "currency" to "EUR",
                "calendar" to "gregory",
                "first_weekday" to 2,
                "sessions" to 12345,
                "sdk" to 36,
            ),
        )
        assertTrue(uuid.matches(install["install_id"]!!.jsonPrimitive.content))
        assertEquals("android", install["platform"]!!.jsonPrimitive.content)
        assertFalse(install.containsKey("display_name"))
        assertFalse(install.containsKey("idfv"))
        assertNotNull(Instant.parse(install["installed_at"]!!.jsonPrimitive.content))
        assertNotNull(Instant.parse(install["premium_expires_at"]!!.jsonPrimitive.content))
        assertEquals(JsonArray(listOf(JsonPrimitive("fr-FR"), JsonPrimitive("en-US"))), install["device_languages"])
        val device = install["device"]!!.jsonObject
        assertEquals("android", device["platform"]!!.jsonPrimitive.content)
        assertEquals("play", device["channel"]!!.jsonPrimitive.content)
        assertTrue(AnalyticsJson.size(device) <= 2048)
        assertTrue(AnalyticsJson.size(device) <= AnalyticsJson.MAX_DEVICE_BYTES)
    }

    @Test
    fun valuesAreConvertedAsOnIos() {
        assertEquals(500, AnalyticsJson.value("a".repeat(600)).jsonPrimitive.content.length)
        assertEquals(50, (AnalyticsJson.value(List(80) { "w$it" }) as JsonArray).size)
        assertEquals(kotlinx.serialization.json.JsonNull, AnalyticsJson.value(Double.NaN))
        assertEquals("true", AnalyticsJson.value(true).jsonPrimitive.content)
    }
}
