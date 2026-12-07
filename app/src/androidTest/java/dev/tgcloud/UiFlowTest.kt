package dev.tgcloud

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tgcloud.data.FileEntity
import dev.tgcloud.ui.FileListScreen
import dev.tgcloud.ui.LoginScreen
import dev.tgcloud.vm.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiFlowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun loginPhoneFlow() {
        var phone = ""
        rule.setContent {
            LoginScreen(LoginUi(step = LoginStep.PHONE), { _, _ -> }, { phone = it }, {}, {}, {})
        }
        rule.onNodeWithTag("phone").performTextInput("+15551234567")
        rule.onNodeWithTag("phoneSubmit").performClick()
        assertEquals("+15551234567", phone)
    }

    @Test fun loginShowsQrAndCodeSteps() {
        rule.setContent {
            LoginScreen(LoginUi(step = LoginStep.QR, mode = LoginMode.QR, qrLink = "tg://login?token=abc"),
                { _, _ -> }, {}, {}, {}, {})
        }
        rule.onNodeWithContentDescription("Login QR").assertExists()
        rule.onNodeWithTag("usePhone").assertExists()
    }

    @Test fun fileListShowsAndSearchEmits() {
        var q = ""
        val files = listOf(
            FileEntity(1, 1, "report.pdf", 100, "", 1, tags = "work"),
            FileEntity(2, 2, "photo.jpg", 200, "", 2, tags = "personal")
        )
        // Mimic the ViewModel: state flows down, events flow up.
        var ui = androidx.compose.runtime.mutableStateOf(FilesUi(files = files))
        rule.setContent {
            FileListScreen(ui.value,
                { q = it; ui.value = ui.value.copy(query = q, files = files.filter { f -> f.name.contains(q) || f.tags.contains(q) }) },
                {}, {}, {}, {})
        }
        rule.onNodeWithTag("row_report.pdf").assertExists()
        rule.onNodeWithTag("row_photo.jpg").assertExists()
        rule.onNodeWithTag("search").performTextInput("report")
        rule.waitForIdle()
        assertEquals("report", q)
        rule.onNodeWithTag("row_report.pdf").assertExists()
        rule.onNodeWithTag("row_photo.jpg").assertDoesNotExist()
    }

    @Test fun uploadProgressVisible() {
        rule.setContent {
            FileListScreen(FilesUi(uploads = listOf(UploadUi(java.util.UUID.randomUUID(), "big.zip", 42, "RUNNING"))),
                {}, {}, {}, {}, {})
        }
        rule.onNodeWithTag("uploads").assertExists()
        rule.onNodeWithTag("uploads").performClick()
        rule.onNodeWithText("big.zip — 42% (running)").assertExists()
    }
}
