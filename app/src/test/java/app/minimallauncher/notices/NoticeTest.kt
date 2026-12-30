package app.minimallauncher.notices

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticeTest {

    @Test
    fun `shows useful notices, newest first`() {
        val notices = listOf(
            Notice("old", "Finished", "Your reply is ready", 1, "completion"),
            Notice("new", "Code", "", 5, "bogosort"),
            Notice("summary", "Claude", "2 messages", 6, "completion", isGroupSummary = true),
            Notice("promotion", "New!", "Try this", 7, "marketing"),
            Notice("empty", " ", "", 8, "completion"),
        )
        assertEquals(listOf("new", "old"), notices.worthShowing().map { it.key })
    }
}
