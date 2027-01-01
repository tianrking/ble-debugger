package eu.w0x7ce.bledebugger

import eu.w0x7ce.bledebugger.core.dict.BluetoothDictionaries
import eu.w0x7ce.bledebugger.core.i18n.AppLanguage
import eu.w0x7ce.bledebugger.core.protocol.AiProtocolAnalyzer
import eu.w0x7ce.bledebugger.core.protocol.BinaryProtocolDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun `gatt diagnostics provide complete english and chinese fields`() {
        for (code in listOf(0, 8, 19, 22, 62, 133, 137, 257, 999)) {
            val diag = BluetoothDictionaries.diagnoseGattStatus(code)
            assertTrue("Missing summaryEn for $code", diag.summaryEn.isNotBlank())
            assertTrue("Missing summaryZh for $code", diag.summaryZh.isNotBlank())
            assertTrue("Missing recommendedActionEn for $code", diag.recommendedActionEn.isNotBlank())
            assertEquals("Causes count mismatch for $code", diag.causes.size, diag.causesEn.size)
        }
    }

    @Test
    fun `ai analyzer respects locale and does not fabricate empty heatmap`() {
        assertTrue(AiProtocolAnalyzer.buildHeatmap(emptyList(), isChinese = false).isEmpty())
        val frames = (1..5).map { BinaryProtocolDecoder.encodeFocFrame(it, 1200 + it * 10, 36.5f, it * 10f, 0x01) }
        val en = AiProtocolAnalyzer.analyze(frames, isChinese = false)
        val zh = AiProtocolAnalyzer.analyze(frames, isChinese = true)
        assertTrue(en.generatedPrompt.startsWith("Analyze the following"))
        assertFalse(en.generatedPrompt.contains("请分析"))
        assertTrue(zh.generatedPrompt.startsWith("请分析以下"))
    }
}
