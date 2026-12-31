package com.melisma.app.lyrics.romanize

import java.util.concurrent.CopyOnWriteArrayList
import kotlin.reflect.KProperty

/** Something read from the app's own files when it is first wanted, and again if it has been let go since. */
internal class Table<T : Any>(private val load: () -> T) {

    @Volatile
    private var held: T? = null

    init {
        all += this
    }

    operator fun getValue(owner: Any?, property: KProperty<*>): T =
        held ?: synchronized(this) { held ?: load().also { held = it } }

    companion object {
        private val all = CopyOnWriteArrayList<Table<*>>()

        /** Lets go of every one. Whoever is using one keeps it until they are done. */
        fun releaseAll() = all.forEach { it.held = null }
    }
}
