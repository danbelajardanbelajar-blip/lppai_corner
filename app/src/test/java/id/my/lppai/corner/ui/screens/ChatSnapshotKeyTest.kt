package id.my.lppai.corner.ui.screens

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatSnapshotKeyTest {
    @Test
    fun accountsNeverShareHistory() = assertNotEquals(
        chatSnapshotKey("portal_7", false, 0),
        chatSnapshotKey("portal_8", false, 0)
    )

    @Test
    fun unknownAccountHasNoHistory() = assertNull(chatSnapshotKey(null, false, 0))
}
