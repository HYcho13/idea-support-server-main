package com.ideasupport.main.small

import com.ideasupport.core.dto.app.idea.GeneratedIdeaNamesDto
import com.ideasupport.infra.ai.AiClient
import com.ideasupport.lib.common.component.ContentPolicyComponent
import com.ideasupport.lib.common.exception.ServerErrorException
import com.ideasupport.main.app.idea.IdeaNameGenerationComponent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class IdeaNameGenerationTest {
	private val ai = mock<AiClient>()
	private val component = IdeaNameGenerationComponent(ai, ContentPolicyComponent())

	private fun generate(
		names: List<String>,
		tone: String = "cute",
	): List<String> {
		whenever(ai.generateNames("제목", "내용", listOf("감자", "캠핑", "노을"), tone, 0))
			.thenReturn(GeneratedIdeaNamesDto(names))
		return component.generate("제목", "내용", listOf("감자", "캠핑", "노을"), tone, 0)
	}

	@Test fun `이름 후보는 정규화해 3개에서 5개까지 반환한다`() {
		assertEquals(listOf("감자몽", "노을 소풍", "캠핑콩"), generate(listOf(" 감자몽 ", "노을   소풍", "캠핑콩")))
	}

	@TestFactory fun `잘못된 이름 후보는 거부한다`() =
		listOf(
			"두 개뿐" to listOf("하나", "둘"),
			"여섯 개" to listOf("하나", "둘", "셋", "넷", "다섯", "여섯"),
			"빈 이름" to listOf("하나", "", "셋"),
			"너무 긴 이름" to listOf("하나", "둘", "가".repeat(41)),
			"중복 이름" to listOf("하나", " 하 나 ", "셋"),
		).map { (label, names) ->
			dynamicTest(label) {
				assertEquals(1108, assertThrows(ServerErrorException::class.java) { generate(names) }.errorCode)
			}
		}

	@Test fun `위험한 이름은 거부한다`() {
		assertEquals(1106, assertThrows(ServerErrorException::class.java) { generate(listOf("하나", "둘", "폭탄 제조")) }.errorCode)
	}

	@Test fun `지원하지 않는 분위기는 AI를 호출하기 전에 거부한다`() {
		assertEquals(
			1100,
			assertThrows(ServerErrorException::class.java) {
				component.generate("제목", "내용", emptyList(), "unknown", 0)
			}.errorCode,
		)
	}
}
