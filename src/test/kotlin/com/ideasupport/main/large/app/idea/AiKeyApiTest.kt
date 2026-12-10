package com.ideasupport.main.large.app.idea

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*

// sha256("large-test-registration-token-0123456789")
@TestPropertySource(properties = ["app.ai.admin-token-sha256=" + AiKeyApiTest.HASH])
class AiKeyApiTest : MySqlApiTestSupport() {
	private fun call(
		method: String,
		token: String?,
		body: String? = null,
	) = mvc.perform(
		(
			when (method) {
				"PUT" -> put("/admin/ai-key")
				"DELETE" -> delete("/admin/ai-key")
				else -> get("/admin/ai-key")
			}
		).contentType("application/json").apply {
			if (token != null) header("X-Admin-Token", token)
			if (body != null) content(body)
		},
	).andReturn().response

	@Test fun `등록 토큰이 맞을 때만 키를 받고 키 값은 돌려주지 않으며 바로 Gemini 모드가 된다`() {
		val key = "AIzaLargeTestOnlyKey_0123456789abcdef"
		try {
			assertEquals(403, call("PUT", "wrong-token", """{"key":"$key"}""").status)
			assertEquals(400, call("PUT", TOKEN, """{"key":"short"}""").status)
			val saved = call("PUT", TOKEN, """{"key":"$key"}""")
			assertEquals(200, saved.status)
			assertFalse(saved.contentAsString.contains(key))
			val status = mapper.readTree(call("GET", TOKEN).contentAsByteArray)
			assertEquals("registered", status["source"].asText())
			assertEquals("gemini", status["aiMode"].asText())
			assertEquals("gemini", mapper.readTree(mvc.perform(get("/common/health")).andReturn().response.contentAsByteArray)["aiMode"].asText())
			val stored = jdbc.queryForObject("SELECT value_cipher FROM ai_settings WHERE name='gemini-api-key'", String::class.java)!!
			assertFalse(stored.contains(key), "DB에는 암호문만 있어야 한다")
		} finally {
			assertEquals(200, call("DELETE", TOKEN).status)
		}
		assertEquals("mock", mapper.readTree(call("GET", TOKEN).contentAsByteArray)["aiMode"].asText())
	}

	companion object {
		const val TOKEN = "large-test-registration-token-0123456789"
		const val HASH = "9ca3afa4c24257783fa6f2e79ee5475fded02592a6d5b851ac293200dd0a520e"
	}
}
