package eu.w0x7ce.bledebugger.core.storage

import android.content.Context
import eu.w0x7ce.bledebugger.core.model.MacroProject
import eu.w0x7ce.bledebugger.core.model.ProtocolSchema
import eu.w0x7ce.bledebugger.core.model.QuickCommand
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * 100% offline local persistence store for user favorites, custom Quick Commands,
 * Protocol Schemas, and BLE Macro regression projects. No telemetry, zero network.
 */
class BleDebuggerStore(context: Context) {

    private val dir = File(context.filesDir, "ble_debugger_store").apply { mkdirs() }
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun saveQuickCommands(commands: List<QuickCommand>) {
        File(dir, "quick_commands.json").writeText(json.encodeToString(commands))
    }

    fun loadQuickCommands(): List<QuickCommand>? {
        val f = File(dir, "quick_commands.json")
        if (!f.exists()) return null
        return runCatching { json.decodeFromString<List<QuickCommand>>(f.readText()) }.getOrNull()
    }

    fun saveSchemas(schemas: List<ProtocolSchema>) {
        File(dir, "schemas.json").writeText(json.encodeToString(schemas))
    }

    fun loadSchemas(): List<ProtocolSchema>? {
        val f = File(dir, "schemas.json")
        if (!f.exists()) return null
        return runCatching { json.decodeFromString<List<ProtocolSchema>>(f.readText()) }.getOrNull()
    }

    fun saveMacros(macros: List<MacroProject>) {
        File(dir, "macros.json").writeText(json.encodeToString(macros))
    }

    fun loadMacros(): List<MacroProject>? {
        val f = File(dir, "macros.json")
        if (!f.exists()) return null
        return runCatching { json.decodeFromString<List<MacroProject>>(f.readText()) }.getOrNull()
    }

    fun saveFavorites(addresses: Set<String>) {
        File(dir, "favorites.json").writeText(json.encodeToString(addresses.toList()))
    }

    fun loadFavorites(): Set<String> {
        val f = File(dir, "favorites.json")
        if (!f.exists()) return emptySet()
        return runCatching { json.decodeFromString<List<String>>(f.readText()).toSet() }.getOrDefault(emptySet())
    }

    fun saveLanguageTag(tag: String) {
        File(dir, "language.txt").writeText(tag)
    }

    fun loadLanguageTag(): String {
        val f = File(dir, "language.txt")
        if (!f.exists()) return ""
        return runCatching { f.readText().trim() }.getOrDefault("")
    }

    fun hasCompletedFirstLaunch(): Boolean = File(dir, "first_launch_done.txt").exists()

    fun markFirstLaunchCompleted() {
        runCatching { File(dir, "first_launch_done.txt").writeText("1") }
    }
}
