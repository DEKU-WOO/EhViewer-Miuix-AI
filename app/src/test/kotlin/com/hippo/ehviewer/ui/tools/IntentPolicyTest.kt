package com.hippo.ehviewer.ui.tools

import com.hippo.ehviewer.download.DownloadService
import com.hippo.ehviewer.util.InternalIntentGuard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IntentPolicyTest {
    private val restricted = setOf("com.hippo.ehviewer.action.INSTALL_UPDATE", DownloadService.ACTION_START_DOWNLOADSCENE)
    private val token = "process-token"
    private val installAction = "com.hippo.ehviewer.action.INSTALL_UPDATE"

    @Test
    fun restrictedActionWithMatchingTokenIsTrusted() {
        assertTrue(IntentPolicy.isInternalIntentTrusted(installAction, token, token, restricted))
    }

    @Test
    fun restrictedActionWithMissingOrWrongTokenIsRejected() {
        assertFalse(IntentPolicy.isInternalIntentTrusted(installAction, null, token, restricted))
        assertFalse(IntentPolicy.isInternalIntentTrusted(installAction, "wrong", token, restricted))
        assertFalse(IntentPolicy.isInternalIntentTrusted(installAction, "", token, restricted))
    }

    @Test
    fun restrictedActionWithBlankExpectedTokenIsRejected() {
        assertFalse(IntentPolicy.isInternalIntentTrusted(installAction, "", "", restricted))
        assertFalse(IntentPolicy.isInternalIntentTrusted(installAction, null, null, restricted))
    }

    @Test
    fun updateNotificationTokenRemainsTrustedAfterProcessRestart() {
        var persistedToken: String? = null
        var generatedTokens = 0
        val writeToken: (String) -> Boolean = { value ->
            persistedToken = value
            true
        }
        val createToken = {
            generatedTokens++
            "persistent-update-token-$generatedTokens"
        }

        val tokenEmbeddedInNotification = InternalIntentGuard.getOrCreatePersistentToken(
            read = { persistedToken },
            write = writeToken,
            create = createToken,
        )
        val tokenLoadedAfterRestart = InternalIntentGuard.getOrCreatePersistentToken(
            read = { persistedToken },
            write = writeToken,
            create = createToken,
        )

        assertEquals(1, generatedTokens)
        assertEquals(tokenEmbeddedInNotification, tokenLoadedAfterRestart)
        assertTrue(
            IntentPolicy.isInternalIntentTrusted(
                installAction,
                tokenEmbeddedInNotification,
                tokenLoadedAfterRestart,
                restricted,
            ),
        )
    }

    @Test
    fun downloadNotificationTokenRemainsTrustedAfterProcessRestart() {
        var persistedToken: String? = null
        var generatedTokens = 0
        val writeToken: (String) -> Boolean = { value ->
            persistedToken = value
            true
        }
        val createToken = {
            generatedTokens++
            "persistent-download-token-$generatedTokens"
        }

        val tokenEmbeddedInNotification = InternalIntentGuard.getOrCreatePersistentToken(
            read = { persistedToken },
            write = writeToken,
            create = createToken,
        )
        val tokenLoadedAfterRestart = InternalIntentGuard.getOrCreatePersistentToken(
            read = { persistedToken },
            write = writeToken,
            create = createToken,
        )

        assertEquals(1, generatedTokens)
        assertEquals(tokenEmbeddedInNotification, tokenLoadedAfterRestart)
        assertTrue(
            IntentPolicy.isInternalIntentTrusted(
                DownloadService.ACTION_START_DOWNLOADSCENE,
                tokenEmbeddedInNotification,
                tokenLoadedAfterRestart,
                restricted,
            ),
        )
        assertFalse(
            IntentPolicy.isInternalIntentTrusted(
                DownloadService.ACTION_START_DOWNLOADSCENE,
                "process-token-before-restart",
                tokenLoadedAfterRestart,
                restricted,
            ),
        )
        assertFalse(
            IntentPolicy.isInternalIntentTrusted(
                DownloadService.ACTION_START_DOWNLOADSCENE,
                InternalIntentGuard.token,
                tokenLoadedAfterRestart,
                restricted,
            ),
        )
    }

    @Test
    fun notificationTokenIsNotIssuedWhenPersistenceFails() {
        val token = InternalIntentGuard.getOrCreatePersistentToken(
            read = { null },
            write = { false },
            create = { "unpersisted-token" },
        )

        assertNull(token)
        assertFalse(IntentPolicy.isInternalIntentTrusted(installAction, "unpersisted-token", token, restricted))
        assertFalse(
            IntentPolicy.isInternalIntentTrusted(
                DownloadService.ACTION_START_DOWNLOADSCENE,
                InternalIntentGuard.token,
                token,
                restricted,
            ),
        )
    }

    @Test
    fun unrelatedActionNeedsNoToken() {
        assertTrue(IntentPolicy.isInternalIntentTrusted("android.intent.action.VIEW", null, token, restricted))
    }

    @Test
    fun privateDirectoriesAreProtectedAgainstTraversal() {
        val dirs = listOf("/data/user/0/com.hippo.ehviewer", "/data/user/0/com.hippo.ehviewer/cache")
        assertTrue(IntentPolicy.isInsideAnyDir("/data/user/0/com.hippo.ehviewer/databases/eh.db", dirs))
        assertTrue(IntentPolicy.isInsideAnyDir("/sdcard/../data/user/0/com.hippo.ehviewer/files/a", dirs))
        assertFalse(IntentPolicy.isInsideAnyDir("/data/user/0/com.hippo.ehviewer.other/file.cbz", dirs))
        assertFalse(IntentPolicy.isInsideAnyDir("/storage/emulated/0/Download/book.cbz", dirs))
    }
}
