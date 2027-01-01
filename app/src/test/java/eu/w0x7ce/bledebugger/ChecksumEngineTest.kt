package eu.w0x7ce.bledebugger

import eu.w0x7ce.bledebugger.core.model.PayloadFormat
import eu.w0x7ce.bledebugger.core.model.TrailerMode
import eu.w0x7ce.bledebugger.core.protocol.ChecksumEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecksumEngineTest {

    @Test
    fun `parseHex and toHex roundtrip`() {
        val bytes = ChecksumEngine.parseHex("AA 55 01 05 DC")
        assertArrayEquals(
            byteArrayOf(0xAA.toByte(), 0x55, 0x01, 0x05, 0xDC.toByte()),
            bytes
        )
        assertEquals("AA 55 01 05 DC", ChecksumEngine.toHex(bytes))
    }

    @Test
    fun `crc16 modbus append and verify`() {
        val payload = ChecksumEngine.parseHex("01 03 00 00 00 02")
        val withCrc = ChecksumEngine.appendTrailer(payload, TrailerMode.CRC16_MODBUS)
        assertEquals(8, withCrc.size)
        assertTrue(ChecksumEngine.verifyChecksum(withCrc, "crc16_modbus"))

        // Corrupt a single byte and confirm failure
        val corrupted = withCrc.copyOf()
        corrupted[2] = 0xFF.toByte()
        assertFalse(ChecksumEngine.verifyChecksum(corrupted, "crc16_modbus"))
    }

    @Test
    fun `crc8 sum8 xor8 and ccitt verify`() {
        val payload = ChecksumEngine.parseHex("AA 55 10 20 30")
        assertTrue(ChecksumEngine.verifyChecksum(ChecksumEngine.appendTrailer(payload, TrailerMode.CRC8), "crc8"))
        assertTrue(ChecksumEngine.verifyChecksum(ChecksumEngine.appendTrailer(payload, TrailerMode.SUM8), "sum8"))
        assertTrue(ChecksumEngine.verifyChecksum(ChecksumEngine.appendTrailer(payload, TrailerMode.XOR8), "xor8"))
        assertTrue(ChecksumEngine.verifyChecksum(ChecksumEngine.appendTrailer(payload, TrailerMode.CRC16_CCITT), "crc16_ccitt"))
    }

    @Test
    fun `formatBytes supports multiple numeric views`() {
        val bytes = ChecksumEngine.parseHex("DC 05") // 1500 LE
        assertEquals("1500", ChecksumEngine.formatBytes(bytes, PayloadFormat.U16_LE))
        assertEquals("1500", ChecksumEngine.formatBytes(bytes, PayloadFormat.I16_LE))
        assertEquals("OK", ChecksumEngine.formatBytes("OK".toByteArray(), PayloadFormat.UTF8))
    }
}
