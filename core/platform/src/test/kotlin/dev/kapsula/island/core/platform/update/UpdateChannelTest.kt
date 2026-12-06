package dev.kapsula.island.core.platform.update

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UpdateChannelTest {
    @Test
    fun `known store and privileged installer are managed`() {
        assertTrue(UpdateChannel.isStoreManaged("org.fdroid.fdroid", null, false))
        assertTrue(UpdateChannel.isStoreManaged("com.android.packageinstaller", "org.fdroid.basic", false))
        assertTrue(UpdateChannel.isStoreManaged("com.looker.droidify", null, false))
        assertTrue(UpdateChannel.isStoreManaged("other.store", null, true))
    }

    @Test
    fun `direct and unknown installations keep optional GitHub checks`() {
        assertFalse(UpdateChannel.isStoreManaged(null, null, false))
        assertFalse(UpdateChannel.isStoreManaged("com.android.packageinstaller", "browser", false))
        assertFalse(UpdateChannel.isStoreManaged("unknown", null, false))
    }
}
