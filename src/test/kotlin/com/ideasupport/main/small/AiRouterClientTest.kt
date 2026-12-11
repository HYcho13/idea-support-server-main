package com.ideasupport.main.small

import com.ideasupport.infra.ai.AiKeyComponent
import com.ideasupport.infra.ai.AiRouterClient
import com.ideasupport.infra.ai.GeminiAiClient
import com.ideasupport.infra.ai.MockAiClient
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*

class AiRouterClientTest {
	private val gemini = mock(GeminiAiClient::class.java).also { `when`(it.source).thenReturn("gemini") }
	private val keys = mock(AiKeyComponent::class.java)

	@Test fun `등록된 키가 없으면 시연 모드다`() {
		`when`(keys.hasRegisteredKey()).thenReturn(false)
		assertEquals("mock", AiRouterClient(MockAiClient(0), gemini, keys, "mock").source)
	}

	@Test fun `관리자 API로 키를 등록하면 수업 서버가 mock이어도 Gemini를 쓴다`() {
		`when`(keys.hasRegisteredKey()).thenReturn(true)
		assertEquals("gemini", AiRouterClient(MockAiClient(0), gemini, keys, "mock").source)
	}

	@Test fun `AI_MODE=gemini는 기존처럼 Gemini다`() {
		`when`(keys.hasRegisteredKey()).thenReturn(false)
		assertEquals("gemini", AiRouterClient(MockAiClient(0), gemini, keys, "gemini").source)
	}
}
