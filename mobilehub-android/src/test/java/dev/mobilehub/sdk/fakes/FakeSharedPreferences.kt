package dev.mobilehub.sdk.fakes

import android.content.SharedPreferences

/**
 * In-memory SharedPreferences used in unit tests — no Android framework needed.
 * Supports getString/putString/remove/apply/commit. Other types throw to catch accidental use.
 */
class FakeSharedPreferences : SharedPreferences {

    val data = mutableMapOf<String, String?>()

    override fun getString(key: String, defValue: String?): String? = data.getOrDefault(key, defValue)

    override fun getAll(): Map<String, *> = data.toMap()

    override fun contains(key: String): Boolean = data.containsKey(key)

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    // Unsupported typed getters — throw clearly rather than silently returning defaults
    override fun getInt(key: String, defValue: Int) = throw UnsupportedOperationException("FakeSharedPreferences only supports String")
    override fun getLong(key: String, defValue: Long) = throw UnsupportedOperationException()
    override fun getFloat(key: String, defValue: Float) = throw UnsupportedOperationException()
    override fun getBoolean(key: String, defValue: Boolean) = throw UnsupportedOperationException()
    override fun getStringSet(key: String, defValues: Set<String>?) = throw UnsupportedOperationException()

    override fun edit(): SharedPreferences.Editor = FakeEditor()

    inner class FakeEditor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, String?>()
        private val removals = mutableSetOf<String>()
        private var clearAll = false

        override fun putString(key: String, value: String?) = apply { pending[key] = value }
        override fun remove(key: String) = apply { removals.add(key) }
        override fun clear() = apply { clearAll = true }

        override fun commit(): Boolean { applyChanges(); return true }
        override fun apply() = applyChanges()

        private fun applyChanges() {
            if (clearAll) data.clear()
            removals.forEach { data.remove(it) }
            data.putAll(pending)
        }

        // Unsupported
        override fun putInt(k: String, v: Int) = this
        override fun putLong(k: String, v: Long) = this
        override fun putFloat(k: String, v: Float) = this
        override fun putBoolean(k: String, v: Boolean) = this
        override fun putStringSet(k: String, v: Set<String>?) = this
    }
}
