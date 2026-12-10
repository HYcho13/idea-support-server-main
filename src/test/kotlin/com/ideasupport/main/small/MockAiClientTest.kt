package com.ideasupport.main.small

import com.ideasupport.infra.ai.MockAiClient
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class MockAiClientTest {
	@Test fun `시연 문장은 마지막 단어의 받침에 맞춰 을과 를을 고른다`() {
		val mock = MockAiClient()
		assertTrue(mock.generateIdea("음식 개발", listOf("탄산수", "현미", "생강"), "", null).content.contains("생강을 결합"))
		assertTrue(mock.generateIdea("음식 개발", listOf("생강", "현미", "탄산수"), "", null).content.contains("탄산수를 결합"))
		assertTrue(mock.generateIdea("프로그램 개발", listOf("앱", "지도", "API"), "", null).content.contains("API를 결합"))
	}

	@Test fun `시연 스트리밍은 본문을 조금씩 늘려 가며 보내고 마지막은 전체 결과다`() {
		val seen = mutableListOf<String>()
		val result = MockAiClient(0).streamIdea("음식", listOf("감자", "캠핑", "치즈"), "", null) { _, content -> seen += content }
		assertTrue(seen.size > 3)
		assertTrue(seen.zipWithNext().all { (a, b) -> b.startsWith(a) && b.length > a.length })
		assertEquals(result.content, seen.last())
	}
}
