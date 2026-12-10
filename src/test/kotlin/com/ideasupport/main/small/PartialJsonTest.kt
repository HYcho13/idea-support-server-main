package com.ideasupport.main.small

import com.ideasupport.infra.ai.PartialJson
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PartialJsonTest {
	@Test fun `닫히지 않은 JSON에서 지금까지 받은 문자열을 꺼낸다`() {
		val text = """{"title":"감자 캠핑","content":"캠핑장에서 감자를"""
		assertEquals("감자 캠핑", PartialJson.stringField(text, "title"))
		assertEquals("캠핑장에서 감자를", PartialJson.stringField(text, "content"))
	}

	@Test fun `아직 도착하지 않은 필드는 null이다`() {
		assertNull(PartialJson.stringField("""{"title":"감""", "content"))
		assertNull(PartialJson.stringField("""{"tit""", "title"))
	}

	@Test fun `이스케이프는 풀고 잘린 이스케이프는 기다린다`() {
		assertEquals("줄1\n\"인용\" A", PartialJson.stringField("""{"content":"줄1\n\"인용\" A""", "content"))
		assertEquals("끝", PartialJson.stringField("""{"content":"끝\""", "content"))
		assertEquals("끝", PartialJson.stringField("""{"content":"끝\u00""", "content"))
	}

	@Test fun `값 안의 이스케이프된 키 문자열에는 속지 않는다`() {
		val text = """{"content":"\"title\": \"가짜\"","title":"진짜"}"""
		assertEquals("진짜", PartialJson.stringField(text, "title"))
	}
}
