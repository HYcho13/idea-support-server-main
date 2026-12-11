package com.ideasupport.main.app.word
import org.springframework.stereotype.Component
import com.ideasupport.core.entity.WordEntity
import com.ideasupport.infra.repository.WordRepository
import com.ideasupport.lib.common.component.ContentPolicyComponent
import com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE
import com.ideasupport.lib.common.exception.ServerErrorException

@Component
class WordComponent(private val words: WordRepository, private val policy: ContentPolicyComponent) {
	fun all(): List<WordEntity> = words.findPoolWords()

	fun inCategory(categoryId: String): List<WordEntity> = words.findCategoryWords(categoryId)

	fun validate(
		categoryId: String,
		ids: List<String>,
		required: Int? = null,
		userIdx: Long? = null,
	): List<WordEntity> {
		policy.requireInput(ids.distinct().size == ids.size && (required == null || ids.size == required))
		// 카테고리 단어 + (로그인한 사용자의) 내 단어
		val mine = if (userIdx == null) emptyList() else words.findUserWords(userIdx)
		val found = (inCategory(categoryId) + mine).associateBy { it.id }
		policy.requireInput(ids.all { it in found })
		return ids.map { found.getValue(it) }
	}

	fun validateAcross(
		categoryIds: List<String>,
		ids: List<String>,
	): List<WordEntity> {
		policy.requireInput(categoryIds.size == 3 && categoryIds.distinct().size == 3)
		policy.requireInput(ids.size == 3 && ids.distinct().size == 3)
		return categoryIds.zip(ids).map { (categoryId, wordId) ->
			validate(categoryId, listOf(wordId), required = 1).single()
		}
	}

	fun drawAcross(
		categoryIds: List<String>,
		locked: Map<String, WordEntity>,
		previous: List<String>,
	): List<Pair<String, WordEntity>> {
		val selected = mutableSetOf<String>()
		return categoryIds.map { categoryId ->
			val word =
				locked[categoryId] ?: run {
					val candidates = inCategory(categoryId).filter { it.id !in selected }
					val preferred = candidates.filter { it.id !in previous }.shuffled()
					val fallback = candidates.filter { it.id in previous }.shuffled()
					(preferred + fallback).firstOrNull()
						?: throw ServerErrorException(INTERNAL_ERROR_CODE.WORDS_INSUFFICIENT)
				}
			policy.requireInput(word.id !in selected)
			selected += word.id
			categoryId to word
		}
	}

	fun draw(
		pool: List<WordEntity>,
		locked: List<WordEntity>,
		previous: List<String>,
	): List<WordEntity> {
		val candidates = pool.filter { candidate -> locked.none { it.id == candidate.id } }
		val needed = 3 - locked.size
		if (candidates.size < needed) throw ServerErrorException(INTERNAL_ERROR_CODE.WORDS_INSUFFICIENT)
		val preferred = candidates.filter { it.id !in previous }.shuffled()
		val rest = candidates.filter { it.id in previous }.shuffled()
		return locked + (preferred + rest).take(needed)
	}
}
