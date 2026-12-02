package com.kabirinvents.kabirlauncher

import android.content.SharedPreferences

/** The unlocked mode's working settings exist in this process only. */
internal object PrivateModeSession {
    private val values = mutableMapOf<String, Any>()
    @Volatile var modeId: String? = null
        private set

    @Synchronized fun start(id: String, snapshot: Map<String, Any>) {
        values.clear()
        values.putAll(snapshot)
        modeId = id
    }

    @Synchronized fun end() {
        values.clear()
        modeId = null
    }

    @Synchronized fun value(key: String): Any? = values[key]
    @Synchronized fun snapshot(): Map<String, Any> = values.toMap()
    @Synchronized fun write(changes: Map<String, Any?>) {
        changes.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
    }
}

internal class PrivateModePreferences(private val disk: SharedPreferences) : SharedPreferences by disk {
    private fun inMemory(key: String) = PrivateModeSession.modeId != null && key in HomeModeRepository.MODE_KEYS
    private fun value(key: String) = PrivateModeSession.value(key)

    override fun getAll(): MutableMap<String, *> =
        if (PrivateModeSession.modeId == null) disk.all
        else (disk.all.filterKeys { !inMemory(it) } + PrivateModeSession.snapshot()).toMutableMap()

    override fun contains(key: String) = if (inMemory(key)) value(key) != null else disk.contains(key)
    override fun getString(key: String, defValue: String?): String? =
        if (inMemory(key)) value(key) as? String ?: defValue else disk.getString(key, defValue)
    override fun getBoolean(key: String, defValue: Boolean): Boolean =
        if (inMemory(key)) value(key) as? Boolean ?: defValue else disk.getBoolean(key, defValue)
    override fun getInt(key: String, defValue: Int): Int =
        if (inMemory(key)) (value(key) as? Number)?.toInt() ?: defValue else disk.getInt(key, defValue)
    override fun getLong(key: String, defValue: Long): Long =
        if (inMemory(key)) (value(key) as? Number)?.toLong() ?: defValue else disk.getLong(key, defValue)
    override fun getFloat(key: String, defValue: Float): Float =
        if (inMemory(key)) (value(key) as? Number)?.toFloat() ?: defValue else disk.getFloat(key, defValue)
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        if (inMemory(key)) (value(key) as? Set<String>)?.toMutableSet() ?: defValues else disk.getStringSet(key, defValues)

    override fun edit(): SharedPreferences.Editor {
        val editor = disk.edit()
        return object : SharedPreferences.Editor by editor {
            private val changes = mutableMapOf<String, Any?>()

            override fun putString(key: String, value: String?) = apply {
                if (inMemory(key)) changes[key] = value else editor.putString(key, value)
            }
            override fun putBoolean(key: String, value: Boolean) = apply {
                if (inMemory(key)) changes[key] = value else editor.putBoolean(key, value)
            }
            override fun putInt(key: String, value: Int) = apply {
                if (inMemory(key)) changes[key] = value else editor.putInt(key, value)
            }
            override fun putLong(key: String, value: Long) = apply {
                if (inMemory(key)) changes[key] = value else editor.putLong(key, value)
            }
            override fun putFloat(key: String, value: Float) = apply {
                if (inMemory(key)) changes[key] = value else editor.putFloat(key, value)
            }
            override fun putStringSet(key: String, values: Set<String>?) = apply {
                if (inMemory(key)) changes[key] = values?.toSet() else editor.putStringSet(key, values)
            }
            override fun remove(key: String) = apply {
                if (inMemory(key)) changes[key] = null else editor.remove(key)
            }
            override fun clear() = apply {
                changes.clear()
                if (PrivateModeSession.modeId != null) HomeModeRepository.MODE_KEYS.forEach { changes[it] = null }
                else editor.clear()
            }
            override fun apply() {
                PrivateModeSession.write(changes)
                editor.apply()
            }
            override fun commit(): Boolean {
                val committed = editor.commit()
                if (committed) PrivateModeSession.write(changes)
                return committed
            }
        }
    }
}
