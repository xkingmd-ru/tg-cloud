package dev.tgcloud

import dev.tgcloud.core.Limits
import dev.tgcloud.data.FileEntity
import dev.tgcloud.vm.LoginMode
import dev.tgcloud.vm.LoginStep
import dev.tgcloud.vm.Sort
import dev.tgcloud.vm.sortFiles
import dev.tgcloud.vm.stepFor
import org.drinkless.tdlib.TdApi
import org.junit.Assert.*
import org.junit.Test

class LimitsTest {
    @Test fun freeLimitEnforced() {
        assertTrue(Limits.ok(2L * 1024 * 1024 * 1024, false))
        assertFalse(Limits.ok(2L * 1024 * 1024 * 1024 + 1, false))
        assertFalse(Limits.ok(0, false))
    }
    @Test fun premiumLimitEnforced() {
        assertTrue(Limits.ok(4L * 1024 * 1024 * 1024, true))
        assertFalse(Limits.ok(4L * 1024 * 1024 * 1024 + 1, true))
        assertFalse(Limits.ok(3L * 1024 * 1024 * 1024, false))
    }
}

class LoginReducerTest {
    @Test fun credsFirst() =
        assertEquals(LoginStep.CREDS, stepFor(TdApi.AuthorizationStateWaitPhoneNumber(), LoginMode.PHONE, false))
    @Test fun phoneStep() =
        assertEquals(LoginStep.PHONE, stepFor(TdApi.AuthorizationStateWaitPhoneNumber(), LoginMode.PHONE, true))
    @Test fun codeAnd2fa() {
        assertEquals(LoginStep.CODE, stepFor(TdApi.AuthorizationStateWaitCode(null), LoginMode.PHONE, true))
        assertEquals(LoginStep.PASSWORD, stepFor(TdApi.AuthorizationStateWaitPassword("", false, false, ""), LoginMode.PHONE, true))
    }
    @Test fun qrStep() =
        assertEquals(LoginStep.QR, stepFor(TdApi.AuthorizationStateWaitOtherDeviceConfirmation("tg://login?token=x"), LoginMode.QR, true))
}

class SortTest {
    private val a = FileEntity(1, 1, "beta", 300, "", 30)
    private val b = FileEntity(2, 2, "Alpha", 100, "", 20)
    private val c = FileEntity(3, 3, "gamma", 200, "", 10)

    @Test fun byDate() = assertEquals(listOf(1L, 2L, 3L), sortFiles(listOf(c, a, b), Sort.DATE_DESC).map { it.messageId })
    @Test fun byNameCaseInsensitive() = assertEquals(listOf(2L, 1L, 3L), sortFiles(listOf(a, b, c), Sort.NAME_ASC).map { it.messageId })
    @Test fun bySize() = assertEquals(listOf(1L, 3L, 2L), sortFiles(listOf(b, c, a), Sort.SIZE_DESC).map { it.messageId })
}
