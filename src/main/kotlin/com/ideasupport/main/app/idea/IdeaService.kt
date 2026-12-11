package com.ideasupport.main.app.idea
import org.springframework.stereotype.Service
import org.springframework.dao.DataIntegrityViolationException
import java.util.UUID
import com.ideasupport.core.dto.app.idea.*
import com.ideasupport.main.app.category.CategoryComponent
import com.ideasupport.main.app.word.WordComponent
import com.ideasupport.main.app.user.UserIdentityComponent
import com.ideasupport.lib.common.component.*

@Service
class IdeaService(
	private val storage: IdeaStorageComponent,
	private val generation: IdeaGenerationComponent,
	private val category: CategoryComponent,
	private val word: WordComponent,
	private val identity: UserIdentityComponent,
	private val coordinator: GenerationCoordinatorComponent,
	private val limits: RequestLimitComponent,
	private val policy: ContentPolicyComponent,
	private val nameGeneration: IdeaNameGenerationComponent,
) {
	fun get(id: String) = GetIdeaOutDto(storage.output(storage.get(id)))

	/** onPartial이 있으면 생성 중인 제목·본문을 계속 넘긴다(저장된 조합이면 바로 결과만 반환). */
	fun create(
		input: CreateIdeaInDto,
		onPartial: ((String, String) -> Unit)? = null,
	): CreateIdeaOutDto {
		val user = identity.current()
		val selectedCategory = category.get(input.categoryId)
		val words = word.validate(input.categoryId, input.wordIds, 3, user.idx)
		val direction = policy.normalize(input.direction)
		policy.requireInput(direction.length <= 200)
		policy.check(direction)
		val key = generation.key(input.categoryId, input.wordIds, direction)
		storage.cached(key)?.let { return CreateIdeaOutDto(storage.output(it), true) }
		var created = false
		val result =
			coordinator.execute("idea:$key") {
				storage.cached(key) ?: run {
					limits.check("generation", user.idx!!)
					val generated = generate(selectedCategory.name, words.map { it.text }, direction, null, onPartial)
					try {
						storage.save(input.categoryId, key, direction, generation.source, generated, words, null).also { created = true }
					} catch (ex: DataIntegrityViolationException) {
						storage.cached(key) ?: throw ex
					}
				}
			}
		return CreateIdeaOutDto(storage.output(result), !created)
	}

	fun createCollision(
		input: CreateCollisionIdeaInDto,
		onPartial: ((String, String) -> Unit)? = null,
	): CreateIdeaOutDto {
		val user = identity.current()
		policy.requireInput(input.categoryIds.distinct().size == 3)
		val selectedCategories = input.categoryIds.map(category::get)
		val words = word.validateAcross(input.categoryIds, input.wordIds)
		val direction = policy.normalize(input.direction)
		policy.requireInput(direction.length <= 200)
		policy.check(direction)
		val categoryLabel = selectedCategories.joinToString(" × ") { it.name }
		val key = generation.key("collision:${input.categoryIds.joinToString(",")}", input.wordIds, direction)
		storage.cached(key)?.let { return CreateIdeaOutDto(storage.output(it), true) }
		var created = false
		val result =
			coordinator.execute("idea:$key") {
				storage.cached(key) ?: run {
					limits.check("generation", user.idx!!)
					val generated = generate(categoryLabel, words.map { it.text }, direction, null, onPartial)
					try {
						storage.save(
							input.categoryIds.first(), key, direction, generation.source, generated, words, null,
							mode = "collision", categoryIds = input.categoryIds, categoryLabel = categoryLabel,
						).also { created = true }
					} catch (ex: DataIntegrityViolationException) {
						storage.cached(key) ?: throw ex
					}
				}
			}
		return CreateIdeaOutDto(storage.output(result), !created)
	}

	fun recombine(
		id: String,
		onPartial: ((String, String) -> Unit)? = null,
	): CreateIdeaOutDto {
		val user = identity.current()
		val original = storage.get(id)
		val words = storage.wordEntities(id)
		val categoryLabel = if (original.mode == "collision") original.categoryLabel else category.get(original.categoryId).name
		limits.check("generation", user.idx!!)
		val variation = UUID.randomUUID().toString()
		val generated = generate(categoryLabel, words.map { it.text }, original.direction, variation, onPartial)
		val result =
			storage.save(
				original.categoryId,
				generation.key(
					original.categoryId,
					words.map {
						it.id
					},
					original.direction,
				) + ":" + variation,
				original.direction,
				generation.source,
				generated,
				words,
				id,
				mode = original.mode,
				categoryIds = original.categoryIds.split(',').filter { it.isNotBlank() },
				categoryLabel = original.categoryLabel,
			)
		return CreateIdeaOutDto(storage.output(result), false)
	}

	fun names(
		id: String,
		input: CreateIdeaNamesInDto,
	): CreateIdeaNamesOutDto {
		val user = identity.current()
		val idea = storage.get(id)
		val words = storage.wordEntities(id).map { it.text }
		limits.check("generation", user.idx!!)
		val names = nameGeneration.generate(idea.title, idea.content, words, input.tone, input.variation)
		return CreateIdeaNamesOutDto(input.tone, names, nameGeneration.source)
	}

	private fun generate(
		category: String,
		words: List<String>,
		direction: String,
		variation: String?,
		onPartial: ((String, String) -> Unit)?,
	) = if (onPartial == null) {
		generation.generate(category, words, direction, variation)
	} else {
		generation.stream(category, words, direction, variation, onPartial)
	}
}
