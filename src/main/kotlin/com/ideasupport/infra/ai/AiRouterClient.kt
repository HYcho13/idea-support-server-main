package com.ideasupport.infra.ai
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Component
import com.ideasupport.core.dto.app.idea.GeneratedIdeaDto
import com.ideasupport.core.dto.app.idea.GeneratedIdeaNamesDto
import com.ideasupport.core.dto.app.recipe.GeneratedRecipeDto
import com.ideasupport.core.dto.app.word.WordOutDto
import com.ideasupport.core.dto.app.guide.GeneratedGuideDto

/**
 * 요청마다 쓸 AI를 고른다. 서비스들은 이 클래스(@Primary)를 AiClient로 받는다.
 * - AI_MODE=gemini: 기존처럼 Gemini (키는 환경변수 또는 등록된 키)
 * - 관리자 API로 등록한 키가 있으면: 재시작 없이 Gemini로 바뀐다 (수업 서버가 AI_MODE=mock이어도)
 * - 그 밖에는 시연(mock)
 */
@Primary
@Component
class AiRouterClient(
	private val mock: MockAiClient,
	private val gemini: GeminiAiClient,
	private val keys: AiKeyComponent,
	@Value("\${app.ai.mode:mock}") private val mode: String,
) : AiClient {
	private fun active(): AiClient = if (mode == "gemini" || keys.hasRegisteredKey()) gemini else mock

	override val source get() = active().source
	override val cacheVersion get() = active().cacheVersion

	override fun generateIdea(
		category: String,
		words: List<String>,
		direction: String,
		variation: String?,
	) = active().generateIdea(category, words, direction, variation)

	override fun streamIdea(
		category: String,
		words: List<String>,
		direction: String,
		variation: String?,
		onPartial: (String, String) -> Unit,
	): GeneratedIdeaDto = active().streamIdea(category, words, direction, variation, onPartial)

	override fun generateRecipe(
		category: String,
		title: String,
		content: String,
	): GeneratedRecipeDto = active().generateRecipe(category, title, content)

	override fun generateGuide(
		category: String,
		title: String,
		content: String,
		kind: String,
	): GeneratedGuideDto = active().generateGuide(category, title, content, kind)

	override fun generateNames(
		title: String,
		content: String,
		words: List<String>,
		tone: String,
		variation: Int,
	): GeneratedIdeaNamesDto = active().generateNames(title, content, words, tone, variation)

	override fun selectWords(
		input: String,
		candidates: List<WordOutDto>,
	): List<String> = active().selectWords(input, candidates)
}
