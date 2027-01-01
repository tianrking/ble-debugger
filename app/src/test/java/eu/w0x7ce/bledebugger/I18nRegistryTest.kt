package eu.w0x7ce.bledebugger

import eu.w0x7ce.bledebugger.core.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class I18nRegistryTest {

    @Test
    fun `app language registry resolves tags accurately`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLanguage.fromTag("zh-CN"))
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLanguage.fromTag("zh-cn"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("xx-UNKNOWN"))
    }

    @Test
    fun `english and chinese string catalogs have identical keys`() {
        val enFile = File("src/main/res/values/strings.xml")
        val zhFile = File("src/main/res/values-zh-rCN/strings.xml")
        if (!enFile.exists() || !zhFile.exists()) return
        val regex = Regex("""name="([^"]+)"""")
        val enKeys = regex.findAll(enFile.readText()).map { it.groupValues[1] }.toSet()
        val zhKeys = regex.findAll(zhFile.readText()).map { it.groupValues[1] }.toSet()
        val missingInZh = enKeys - zhKeys
        val extraInZh = zhKeys - enKeys
        assertTrue("Missing in zh-CN: $missingInZh", missingInZh.isEmpty())
        assertTrue("Extra in zh-CN: $extraInZh", extraInZh.isEmpty())
    }
}
