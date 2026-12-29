package work.socialhub.kbsky.com.atproto.server

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import work.socialhub.kbsky.api.entity.com.atproto.server.ServerCreateSessionRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerCreateSessionRequestTest {

    @Test
    fun testAuthFactorTokenIsSerialized() {
        val request = ServerCreateSessionRequest().also {
            it.identifier = "handle.example.com"
            it.password = "password"
            it.authFactorToken = "123456"
        }

        val json = Json.parseToJsonElement(request.toMappedJson()).jsonObject

        assertEquals("handle.example.com", json["identifier"]?.jsonPrimitive?.content)
        assertEquals("password", json["password"]?.jsonPrimitive?.content)
        assertEquals(JsonPrimitive("123456"), json["authFactorToken"])
    }

    @Test
    fun testAuthFactorTokenIsOmittedWhenNotSet() {
        val request = ServerCreateSessionRequest().also {
            it.identifier = "handle.example.com"
            it.password = "password"
        }

        val json = Json.parseToJsonElement(request.toMappedJson()).jsonObject

        assertEquals("handle.example.com", json["identifier"]?.jsonPrimitive?.content)
        assertEquals("password", json["password"]?.jsonPrimitive?.content)
        assertNull(json["authFactorToken"])
    }
}
