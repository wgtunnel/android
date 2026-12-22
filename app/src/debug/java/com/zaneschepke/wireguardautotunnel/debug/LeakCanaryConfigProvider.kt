package com.zaneschepke.wireguardautotunnel.debug

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import com.zaneschepke.wireguardautotunnel.BuildConfig
import leakcanary.LeakCanary
import shark.IgnoredReferenceMatcher
import shark.ReferencePattern.InstanceFieldPattern

/** LeakCanary is off unless the build sets -Pleakcanary=true. */
class LeakCanaryConfigProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        LeakCanary.config =
            LeakCanary.config.copy(
                dumpHeap = BuildConfig.LEAK_CANARY,
                referenceMatchers =
                    LeakCanary.config.referenceMatchers +
                        listOf(
                            IgnoredReferenceMatcher(
                                InstanceFieldPattern(
                                    "android.service.quicksettings.TileService\$2",
                                    "this\$0",
                                ),
                            ),
                            IgnoredReferenceMatcher(
                                InstanceFieldPattern("android.net.VpnService\$Callback", "this\$0"),
                            ),
                        ),
            )
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
