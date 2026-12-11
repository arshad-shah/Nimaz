package com.arshadshah.nimaz

import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.arshadshah.nimaz.data.local.user.NimazUserDatabase
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The backup rules decide whether a user who changes phones keeps their prayer history.
 *
 * Both files were exclude-lists, and both were broken without a single test going red: the
 * Android 12+ rules let the large content database count against the 25 MB quota (an app over it
 * gets **nothing** backed up), and the Android 11 rules kept a stray sample `<include>` that
 * limited backup to SharedPreferences. They are include-only now, and this pins that shape.
 */
class BackupRulesTest {

    private data class Rule(val domain: String, val path: String)

    private fun sections(file: String): Map<String, Pair<Set<Rule>, Int>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/xml/$file"))
        val root = doc.documentElement
        val containers = if (root.tagName == "full-backup-content") listOf(root)
        else listOf("cloud-backup", "device-transfer").mapNotNull {
            root.getElementsByTagName(it).item(0) as Element?
        }
        return containers.associate { section ->
            val includes = section.getElementsByTagName("include")
            val rules = (0 until includes.length).map {
                val e = includes.item(it) as Element
                Rule(e.getAttribute("domain"), e.getAttribute("path"))
            }.toSet()
            section.tagName to (rules to section.getElementsByTagName("exclude").length)
        }
    }

    private val all = sections("data_extraction_rules.xml") + mapOf(
        "full-backup-content" to sections("backup_rules.xml").values.single(),
    )

    @Test
    fun `every section is include-only and lists the same files`() {
        assertThat(all.keys).containsExactly("cloud-backup", "device-transfer", "full-backup-content")
        val first = all.values.first().first
        all.forEach { (name, value) ->
            assertWithMessage("$name excludes").that(value.second).isEqualTo(0)
            assertWithMessage(name).that(value.first).isEqualTo(first)
        }
    }

    @Test
    fun `the user database and preferences are backed up`() {
        all.values.forEach { (rules, _) ->
            assertThat(rules).contains(Rule("database", NimazUserDatabase.DATABASE_NAME))
            assertThat(rules).contains(Rule("file", "datastore/nimaz_preferences.preferences_pb"))
        }
    }

    @Test
    fun `nothing large or re-downloadable is backed up`() {
        all.values.forEach { (rules, _) ->
            assertThat(rules.map { it.path }).containsNoneOf(
                NimazDatabase.DATABASE_NAME, "adhan/", "quran_audio/", "qaida_lessons/",
                // Orphaned on installs from before #723 — no longer written, never backed up.
                "datastore/nimaz_ai_device.preferences_pb",
            )
            rules.filter { it.domain == "database" }.forEach {
                assertThat(it.path).startsWith(NimazUserDatabase.DATABASE_NAME)
            }
        }
    }
}
