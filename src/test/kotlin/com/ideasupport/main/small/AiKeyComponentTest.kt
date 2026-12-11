package com.ideasupport.main.small

import com.ideasupport.infra.ai.AiKeyComponent
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.springframework.jdbc.core.JdbcTemplate

class AiKeyComponentTest {
	private val token = "test-only-registration-token-0123456789abcdef"
	private val hash = AiKeyComponent.sha256Bytes(token).joinToString("") { "%02x".format(it) }

	private fun component(
		configuredHash: String = hash,
		aesKey: String = "local-test-aes-32-characters-key",
	) = AiKeyComponent(mock(JdbcTemplate::class.java), aesKey, "", configuredHash)

	@Test fun `키는 암호문으로만 저장되고 같은 AES 키로만 풀린다`() {
		val key = "AIzaTestOnlyKey_0123456789abcdefghijkl"
		val keys = component()
		val first = keys.encrypt(key)
		assertFalse(first.contains(key))
		assertNotEquals(first, keys.encrypt(key), "매번 다른 IV를 써야 한다")
		assertEquals(key, keys.decrypt(first))
		assertThrows(Exception::class.java) { component(aesKey = "another-server-aes-32-characters").decrypt(first) }
	}

	@Test fun `등록 토큰은 해시가 맞을 때만 통과한다`() {
		val keys = component()
		assertNull(keys.checkToken(token, "1.1.1.1"))
		assertEquals("invalid", keys.checkToken("wrong", "1.1.1.1"))
		assertEquals("invalid", keys.checkToken(null, "1.1.1.1"))
	}

	@Test fun `해시가 없으면 등록 기능이 꺼진다`() {
		assertEquals("disabled", component(configuredHash = "").checkToken(token, "1.1.1.1"))
		assertFalse(component(configuredHash = "").status().registrationEnabled)
	}

	@Test fun `같은 주소에서 다섯 번 틀리면 맞는 토큰도 잠시 막는다`() {
		val keys = component()
		repeat(5) { assertEquals("invalid", keys.checkToken("wrong-$it", "2.2.2.2")) }
		assertEquals("locked", keys.checkToken(token, "2.2.2.2"))
		assertNull(keys.checkToken(token, "3.3.3.3"), "다른 주소는 영향을 받지 않는다")
	}
}
