package nzbcast.jellyfin.http

import io.ktor.http.HttpStatusCode
import io.ktor.server.engine.defaultExceptionStatusCode
import io.ktor.server.plugins.BadRequestException
import nzbcast.jellyfin.system.auth.AuthenticateUserByName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class DecodeJellyfinTest {
    @Test
    fun `a body that does not parse is a bad request that leaves the body out`() {
        val failure = assertFailsWith<BadRequestException> {
            decodeJellyfin<AuthenticateUserByName>("""{"Username":"me","Pw":"secret"""")
        }

        assertEquals(HttpStatusCode.BadRequest, defaultExceptionStatusCode(failure))
        assertFalse("secret" in failure.stackTraceToString())
    }

    @Test
    fun `a body that parses is read`() {
        assertEquals("secret", decodeJellyfin<AuthenticateUserByName>("""{"Pw":"secret"}""").pw)
    }
}
