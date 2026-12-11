package com.ideasupport.main.app.idea
import org.springframework.stereotype.Component
import com.fasterxml.jackson.databind.ObjectMapper
import com.ideasupport.infra.ai.AiClient
import com.ideasupport.core.dto.app.idea.GeneratedIdeaDto
import com.ideasupport.lib.common.component.ContentPolicyComponent
import com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE
import com.ideasupport.lib.common.exception.ServerErrorException

@Component
class IdeaGenerationComponent(private val ai: AiClient, private val policy: ContentPolicyComponent, private val mapper: ObjectMapper) {
	val source get() = ai.source

	fun key(
		categoryId: String,
		words: List<String>,
		direction: String,
	): String = policy.hash(mapper.writeValueAsString(listOf(categoryId, words.sorted(), direction, ai.cacheVersion)))

	fun generate(
		category: String,
		words: List<String>,
		direction: String,
		variation: String?,
	): GeneratedIdeaDto {
		policy.check(direction)
		return validated(ai.generateIdea(category, words, direction, variation))
	}

	/**
	 * 생성 중인 제목·본문을 onPartial로 넘긴다. 보내기 전에 길이를 자르고 안전 검사를 하며,
	 * 바뀐 내용만 보낸다. 최종 결과는 generate와 같은 검사를 거친다.
	 */
	fun stream(
		category: String,
		words: List<String>,
		direction: String,
		variation: String?,
		onPartial: (String, String) -> Unit,
	): GeneratedIdeaDto {
		policy.check(direction)
		var last = "" to ""
		val result =
			ai.streamIdea(category, words, direction, variation) { title, content ->
				val partial = title.take(160) to content.take(10000)
				if (partial != last) {
					policy.check(partial.first + " " + partial.second)
					last = partial
					onPartial(partial.first, partial.second)
				}
			}
		return validated(result)
	}

	private fun validated(result: GeneratedIdeaDto): GeneratedIdeaDto {
		if (result.title.isBlank() || result.title.length > 160 || result.content.isBlank() || result.content.length > 10000) {
			throw ServerErrorException(
				INTERNAL_ERROR_CODE.AI_RESPONSE_INVALID,
			)
		}
		policy.check(result.title + " " + result.content)
		return result
	}
}
