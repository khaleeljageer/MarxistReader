package org.cpimtn.marxist.android.app

import android.content.Context
import java.io.File

/**
 * Removes what the old in-repo `:reader` module (replaced by the `com.jskaleel.epub:reader`
 * library in 7.0.0) left on the device: its Room database, its book covers and its navigator
 * preferences. The new library keeps its data under different names, so none of this is read
 * any more. Safe to run on every start: each step is a no-op once the files are gone.
 *
 * Only touches files the old reader owned — the downloaded epubs themselves live in
 * `filesDir/downloads` and are left alone.
 */
internal object LegacyReaderCleanup {

    private const val LEGACY_DATABASE = "ebooks_database"
    private const val LEGACY_COVERS_DIR = "covers"
    private const val LEGACY_PREFERENCES_FILE = "datastore/navigator-preferences.preferences_pb"

    fun run(context: Context) {
        context.deleteDatabase(LEGACY_DATABASE)
        File(context.filesDir, LEGACY_COVERS_DIR).deleteRecursively()
        File(context.filesDir, LEGACY_PREFERENCES_FILE).delete()
    }
}
