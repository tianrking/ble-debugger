package eu.w0x7ce.bledebugger

import eu.w0x7ce.bledebugger.core.dict.BluetoothDictionaries
import eu.w0x7ce.bledebugger.core.protocol.AdRecordParser
import eu.w0x7ce.bledebugger.core.protocol.AiProtocolAnalyzer
import eu.w0x7ce.bledebugger.core.protocol.BinaryProtocolDecoder
import eu.w0x7ce.bledebugger.core.protocol.ChecksumEngine
import eu.w0x7ce.bledebugger.core.protocol.LockFreeRingBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolAndParserTest {

    @Test
    fun `foc binary frame encode decode roundtrip`() {
        val frame = BinaryProtocolDecoder.encodeFocFrame(
            seq = 123,
            rpm = 1520,
            tempC = 37.45f,
            angleDeg = 182.5f,
            flags = 0x05
        )
        val decoded = BinaryProtocolDecoder.decodeBinaryFrame(frame, BinaryProtocolDecoder.defaultFocSchema)
        assertNotNull(decoded)
        assertTrue(decoded!!.checksumValid)
        assertEquals(123.0, decoded.values["seq"]!!, 0.001)
        assertEquals(1520.0, decoded.values["rpm"]!!, 0.001)
        assertEquals(37.45, decoded.values["temp"]!!, 0.01)
        assertEquals(182.5, decoded.values["angle"]!!, 0.01)
        assertEquals(0x05, decoded.bitfields["flags"])
    }

    @Test
    fun `vofa firewater text parser extracts named and positional channels`() {
        val named = BinaryProtocolDecoder.parseTextLine("pitch:12.3,roll:-4.5,yaw:0.8\n")
        assertEquals(12.3, named["pitch"]!!, 0.001)
        assertEquals(-4.5, named["roll"]!!, 0.001)
        assertEquals(0.8, named["yaw"]!!, 0.001)

        val positional = BinaryProtocolDecoder.parseTextLine("1.5,-2.5,3.0")
        assertEquals(1.5, positional["ch1"]!!, 0.001)
        assertEquals(-2.5, positional["ch2"]!!, 0.001)
        assertEquals(3.0, positional["ch3"]!!, 0.001)
    }

    @Test
    fun `ad record parser decodes tlv blocks and vendor`() {
        val raw = ChecksumEngine.parseHex("02 01 06 03 03 10 FF 07 FF E5 02 01 F4 01 00")
        val parsed = AdRecordParser.parse(raw)
        assertEquals(3, parsed.blocks.size)
        assertEquals("Espressif Systems", parsed.vendorName)
        assertEquals(0x01, parsed.blocks[0].adType)
        assertEquals(0x03, parsed.blocks[1].adType)
        assertEquals(0xFF, parsed.blocks[2].adType)
    }

    @Test
    fun `ring buffer handles wrap around and stats accurately`() {
        val buf = LockFreeRingBuffer(capacity = 4)
        listOf(10f, 20f, 30f, 40f, 50f).forEach { buf.push(it) }
        val out = FloatArray(4)
        val count = buf.copyInto(out)
        assertEquals(4, count)
        assertEquals(20f, out[0], 0.001f)
        assertEquals(50f, out[3], 0.001f)
        val st = buf.stats()
        assertEquals(50f, st.current, 0.001f)
        assertEquals(20f, st.min, 0.001f)
        assertEquals(50f, st.max, 0.001f)
        assertEquals(35f, st.avg, 0.001f)
    }

    @Test
    fun `ai analyzer detects fixed header and crc16 modbus`() {
        val frames = (1..12).map { i ->
            BinaryProtocolDecoder.encodeFocFrame(
                seq = 100 + i,
                rpm = 1400 + i * 20,
                tempC = 36.5f + i * 0.1f,
                angleDeg = (i * 15f),
                flags = 0x01
            )
        }
        val result = AiProtocolAnalyzer.analyze(frames)
        assertEquals("AA 55", result.detectedHeader)
        assertEquals("CRC16_MODBUS", result.detectedChecksum)
        assertTrue(result.confidencePercent >= 95)
    }

    @Test
    fun `bluetooth dictionaries diagnose gatt 133 and oui vendor`() {
        val diag = BluetoothDictionaries.diagnoseGattStatus(133)
        assertEquals("GATT_ERROR", diag.name)
        assertTrue(diag.causes.isNotEmpty())
        assertEquals("Espressif Systems", BluetoothDictionaries.lookupVendorByMac("EC:62:60:9A:14:F2"))
        assertEquals("Nordic UART Service (NUS)", BluetoothDictionaries.lookupServiceName("6E400001-B5A3-F393-E0A9-E50E24DCCA9E"))
    }
}
