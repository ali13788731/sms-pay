package ir.smsforward

import ir.smsforward.FallbackPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Test

class FallbackPolicyTest {
    private fun d(
        age: Long = 0, wait: Long = 0, offlineOnly: Boolean = false, connected: Boolean = true,
        validated: Boolean = true, total: Int = 1, failed: Int = 0, dead: Int = 0
    ) = FallbackPolicy.decide(age, wait, offlineOnly, connected, validated, total, failed, dead)

    private val min = 60_000L

    @Test fun offlineImmediate() = assertEquals(Decision.SEND_NO_INTERNET, d(connected = false, validated = false))
    @Test fun offlineStillWaiting() = assertEquals(Decision.WAIT, d(age = min, wait = 5 * min, connected = false, validated = false))
    @Test fun offlineAfterWait() = assertEquals(Decision.SEND_NO_INTERNET, d(age = 5 * min, wait = 5 * min, connected = false, validated = false))
    @Test fun onlineInFlight() = assertEquals(Decision.WAIT, d(age = 5_000))
    @Test fun onlineAllFailed() = assertEquals(Decision.SEND_CHANNEL_FAILED, d(failed = 1))
    @Test fun oneOfTwoFailed() = assertEquals(Decision.WAIT, d(total = 2, failed = 1))
    @Test fun hungChannel() = assertEquals(Decision.SEND_CHANNEL_FAILED, d(age = min))
    @Test fun failedButWaiting() = assertEquals(Decision.WAIT, d(age = min, wait = 5 * min, failed = 1))
    @Test fun unvalidatedNetworkStillTriesChannels() = assertEquals(Decision.WAIT, d(validated = false))
    @Test fun offlineOnlyUnvalidated() = assertEquals(Decision.SEND_NO_INTERNET, d(offlineOnly = true, validated = false))
    @Test fun offlineOnlyKeepsWaiting() = assertEquals(Decision.WAIT, d(age = 10 * min, offlineOnly = true, failed = 1))
    @Test fun offlineOnlyGivesUp() = assertEquals(Decision.DROP, d(offlineOnly = true, failed = 1, dead = 1))
}
