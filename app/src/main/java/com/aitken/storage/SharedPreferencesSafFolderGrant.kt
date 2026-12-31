package com.aitken.storage

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Production SafFolderGrant. Persists the granted tree URI in
 * SharedPreferences and takes the persistable read/write URI permission at
 * grant time, so the grant survives a reboot, not just an app restart.
 *
 * [key] tells grants apart: the default is the session backup folder; the field map keeps its
 * own field folder under [FIELD_FOLDER_KEY], so the two can never be mixed up.
 */
class SharedPreferencesSafFolderGrant(
    private val context: Context,
    private val key: String = KEY_URI
) : SafFolderGrant {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun grantedUri(): String? = prefs.getString(key, null)

    override fun persist(treeUriString: String) {
        val uri = Uri.parse(treeUriString)
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        prefs.edit().putString(key, treeUriString).apply()
    }

    companion object {
        private const val PREFS_NAME = "aitken_storage"
        private const val KEY_URI = "granted_tree_uri"
        /** The two-way Syncthing folder for reference spots and their photos. */
        const val FIELD_FOLDER_KEY = "field_tree_uri"
    }
}
