package com.ideasupport.main.app.word
import org.springframework.stereotype.Service
import com.ideasupport.core.dto.app.word.*
import com.ideasupport.main.app.category.CategoryComponent
import com.ideasupport.main.app.user.UserIdentityComponent
import com.ideasupport.lib.common.component.ContentPolicyComponent
import com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE
import com.ideasupport.lib.common.exception.ServerErrorException
import com.ideasupport.core.entity.UserWordEntity
import com.ideasupport.core.entity.WordEntity
import com.ideasupport.infra.repository.UserWordRepository
import com.ideasupport.infra.repository.WordRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional

@Service
class WordService(
	private val words: WordComponent,
	private val wordRepository: WordRepository,
	private val userWords: UserWordRepository,
	private val match: WordMatchComponent,
	private val categories: CategoryComponent,
	private val identity: UserIdentityComponent,
	private val policy: ContentPolicyComponent,
) {
	fun draw(input: DrawWordsInDto): DrawWordsOutDto {
		val user = identity.current()
		categories.get(input.categoryId)
		policy.requireInput(input.lockedWordIds.size <= 2 && input.previousWordIds.size <= 3)
		val locked = words.validate(input.categoryId, input.lockedWordIds, userIdx = user.idx)
		words.validate(input.categoryId, input.previousWordIds, userIdx = user.idx)
		val direction = policy.normalize(input.direction)
		policy.requireInput(direction.length <= 200)
		val pool = words.inCategory(input.categoryId)
		val selected = if (direction.isBlank()) WordMatchResult(pool, "random") else match.match(direction, pool, 3 - locked.size, user.idx!!)
		if (direction.isNotBlank() && selected.words.count {
					candidate ->
				locked.none { it.id == candidate.id }
			} < 3 - locked.size
		) {
			throw ServerErrorException(INTERNAL_ERROR_CODE.DIRECTION_TOO_NARROW)
		}
		val result = words.draw(selected.words, locked, input.previousWordIds)
		categories.recordUse(input.categoryId)
		return DrawWordsOutDto(result.map { DrawWordOutDto(it.id, it.text, it.id in input.lockedWordIds) }, direction, selected.source)
	}

	fun drawCollision(input: DrawCollisionWordsInDto): DrawCollisionWordsOutDto {
		identity.current()
		policy.requireInput(input.categoryIds.distinct().size == 3)
		policy.requireInput(input.lockedWords.map { it.categoryId }.distinct().size == input.lockedWords.size)
		policy.requireInput(input.lockedWords.map { it.wordId }.distinct().size == input.lockedWords.size)
		policy.requireInput(input.lockedWords.all { it.categoryId in input.categoryIds })
		policy.requireInput(input.previousWordIds.distinct().size == input.previousWordIds.size)
		val categoryById = input.categoryIds.associateWith { categories.get(it) }
		val locked =
			input.lockedWords.associate { item ->
				item.categoryId to words.validate(item.categoryId, listOf(item.wordId), required = 1).single()
			}
		val selected = words.drawAcross(input.categoryIds, locked, input.previousWordIds)
		input.categoryIds.forEach(categories::recordUse)
		return DrawCollisionWordsOutDto(
			selected.map { (categoryId, word) ->
				CollisionDrawWordOutDto(
					id = word.id,
					text = word.text,
					categoryId = categoryId,
					categoryName = categoryById.getValue(categoryId).name,
					locked = categoryId in locked,
				)
			},
		)
	}

	@Transactional
	fun addMine(input: AddMyWordInDto): AddMyWordOutDto {
		val user = identity.current()
		val text = policy.normalize(input.text)
		policy.requireInput(text.length in 1..20)
		policy.check(text)
		val key = policy.key(text)
		val word =
			wordRepository.findByTextKey(key) ?: try {
				wordRepository.saveAndFlush(WordEntity(text = text, textKey = key))
			} catch (ex: DataIntegrityViolationException) {
				wordRepository.findByTextKey(key) ?: throw ex
			}
		if (userWords.findByUserIdxAndWordId(user.idx!!, word.id) == null) {
			policy.requireInput(userWords.countByUserIdx(user.idx!!) < MY_WORDS_LIMIT)
			userWords.save(UserWordEntity(userIdx = user.idx!!, wordId = word.id))
		}
		return AddMyWordOutDto(WordOutDto(word.id, word.text), userWords.countByUserIdx(user.idx!!))
	}

	companion object {
		// 화면은 10개까지 보여 주지만, 화면에서 지운 단어도 서버에는 남으므로 넉넉히 둔다 (남용 방지용 상한).
		const val MY_WORDS_LIMIT = 30L
	}
}
