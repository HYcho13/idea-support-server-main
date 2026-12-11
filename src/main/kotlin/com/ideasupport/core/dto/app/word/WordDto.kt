package com.ideasupport.core.dto.app.word
import jakarta.validation.constraints.*

data class WordOutDto(val id: String, val text: String)

data class DrawWordsInDto(
	@field:NotBlank val categoryId: String,
	@field:Size(max = 2) val lockedWordIds: List<String> = emptyList(),
	@field:Size(max = 3) val previousWordIds: List<String> = emptyList(),
	@field:Size(max = 200) val direction: String = "",
)

data class DrawWordOutDto(val id: String, val text: String, val locked: Boolean)

data class DrawWordsOutDto(val words: List<DrawWordOutDto>, val direction: String, val matchSource: String)

data class CollisionLockedWordInDto(
	@field:NotBlank val categoryId: String,
	@field:NotBlank val wordId: String,
)

data class DrawCollisionWordsInDto(
	@field:Size(min = 3, max = 3) val categoryIds: List<String>,
	@field:Size(max = 2) val lockedWords: List<CollisionLockedWordInDto> = emptyList(),
	@field:Size(max = 3) val previousWordIds: List<String> = emptyList(),
)

data class CollisionDrawWordOutDto(
	val id: String,
	val text: String,
	val categoryId: String,
	val categoryName: String,
	val locked: Boolean,
)

data class DrawCollisionWordsOutDto(val words: List<CollisionDrawWordOutDto>)

// 내 단어 직접 입력 (기획 Should). 1~20자, 최대 10개.
data class AddMyWordInDto(
	@field:NotBlank @field:Size(max = 20) val text: String,
)

data class AddMyWordOutDto(val word: WordOutDto, val count: Long)
