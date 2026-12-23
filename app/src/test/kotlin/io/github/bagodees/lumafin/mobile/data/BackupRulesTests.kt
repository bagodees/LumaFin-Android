package io.github.bagodees.lumafin.mobile.data

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Backups may hold only the app's settings: a restored phone must not come back signed in, above all not
 * without the PINs, and downloads are too large.
 */
class BackupRulesTests : FunSpec({
	fun rules(file: String, section: String): List<Triple<String, String, String>> {
		val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/$file"))
		val element = document.getElementsByTagName(section).item(0) as Element
		return (0 until element.childNodes.length).mapNotNull { element.childNodes.item(it) as? Element }
			.map { Triple(it.tagName, it.getAttribute("domain"), it.getAttribute("path")) }
	}
	val settingsOnly = listOf(Triple("include", "sharedpref", "settings.xml"))

	test("cloud backups and device transfers hold only the settings (Android 12 and newer)") {
		rules("data_extraction_rules.xml", "cloud-backup") shouldBe settingsOnly
		rules("data_extraction_rules.xml", "device-transfer") shouldBe settingsOnly
	}

	test("backups hold only the settings (Android 11 and older)") {
		rules("backup_rules.xml", "full-backup-content") shouldBe settingsOnly
	}
})
