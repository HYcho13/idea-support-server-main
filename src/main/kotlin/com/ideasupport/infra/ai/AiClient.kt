package com.ideasupport.infra.ai
import com.ideasupport.core.dto.app.idea.GeneratedIdeaDto
import com.ideasupport.core.dto.app.idea.GeneratedIdeaNamesDto
import com.ideasupport.core.dto.app.recipe.GeneratedRecipeDto
import com.ideasupport.core.dto.app.word.WordOutDto
import com.ideasupport.core.dto.app.guide.GeneratedGuideDto

interface AiClient {
	val source: String
	val cacheVersion: String

	fun generateIdea(
		category: String,
		words: List<String>,
		direction: String,
		variation: String?,
	): GeneratedIdeaDto

	/**
	 * 생성 중인 제목·본문을 onPartial(title, content)로 계속 알려 준다(누적 스냅샷).
	 * 기본 구현은 한 번에 만든 뒤 한 번 알린다.
	 */
	fun streamIdea(
		category: String,
		words: List<String>,
		direction: String,
		variation: String?,
		onPartial: (String, String) -> Unit,
	): GeneratedIdeaDto = generateIdea(category, words, direction, variation).also { onPartial(it.title, it.content) }

	fun generateRecipe(
		category: String,
		title: String,
		content: String,
	): GeneratedRecipeDto

	fun generateGuide(
		category: String,
		title: String,
		content: String,
		kind: String,
	): GeneratedGuideDto

	fun generateNames(
		title: String,
		content: String,
		words: List<String>,
		tone: String,
		variation: Int,
	): GeneratedIdeaNamesDto

	fun selectWords(
		input: String,
		candidates: List<WordOutDto>,
	): List<String>
}
