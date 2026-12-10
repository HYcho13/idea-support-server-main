package com.ideasupport.main.small

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.ideasupport.core.dto.app.idea.CreateIdeaOutDto
import com.ideasupport.core.dto.app.idea.IdeaOutDto
import com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE
import com.ideasupport.lib.common.exception.ServerErrorException
import com.ideasupport.main.app.idea.IdeaStreamWriter
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant
import org.springframework.mock.web.MockHttpServletResponse

class IdeaStreamWriterTest {
	private val mapper = jacksonObjectMapper().findAndRegisterModules()
	private val response = MockHttpServletResponse()
	private val idea = IdeaOutDto("i1", "c1", emptyList(), "", "제목", "본문", null, "mock", false, Instant.EPOCH)

	private fun lines() = response.contentAsString.trim().lines().map { mapper.readTree(it) }

	@Test fun `생성 조각과 최종 결과를 NDJSON 줄로 보낸다`() {
		IdeaStreamWriter(response, mapper).run { onPartial ->
			onPartial("제", "")
			onPartial("제목", "본문")
			CreateIdeaOutDto(idea, false)
		}
		assertEquals("application/x-ndjson;charset=UTF-8", response.contentType)
		assertEquals("no", response.getHeader("X-Accel-Buffering"))
		assertEquals(listOf("delta", "delta", "done"), lines().map { it.path("type").asText() })
		assertEquals("본문", lines()[1].path("content").asText())
		assertFalse(lines()[2].path("cached").asBoolean())
	}

	@Test fun `시작 전 오류는 그대로 던져 일반 오류 응답이 되게 한다`() {
		assertThrows(ServerErrorException::class.java) {
			IdeaStreamWriter(response, mapper).run { throw ServerErrorException(INTERNAL_ERROR_CODE.RATE_LIMITED) }
		}
		assertEquals("", response.contentAsString)
	}

	@Test fun `시작 후 오류는 error 줄로 알린다`() {
		IdeaStreamWriter(response, mapper).run { onPartial ->
			onPartial("제목", "앞부분")
			throw ServerErrorException(INTERNAL_ERROR_CODE.AI_TIMEOUT)
		}
		val last = lines().last()
		assertEquals("error", last.path("type").asText())
		assertEquals(1110, last.path("code").asInt())
	}
}
