package com.ideasupport.main.medium

import com.ideasupport.core.entity.CategoryEntity
import com.ideasupport.core.entity.CategoryWordEntity
import com.ideasupport.core.entity.WordEntity
import com.ideasupport.infra.repository.CategoryRepository
import com.ideasupport.infra.repository.CategoryWordRepository
import com.ideasupport.infra.repository.WordRepository
import com.ideasupport.lib.annotation.MediumTest
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

/** Medium: JPA 슬라이스와 H2 인메모리 DB로 직접 작성한 조회·수정 쿼리를 확인한다. */
@MediumTest
class CategoryWordRepositorySpec(
	@Autowired private val categories: CategoryRepository,
	@Autowired private val words: WordRepository,
	@Autowired private val categoryWords: CategoryWordRepository,
	@Autowired private val em: EntityManager,
) {
	@Test fun `정규화 키로 카테고리와 단어를 찾는다`() {
		categories.save(CategoryEntity(name = "Food Dev", nameKey = "food dev"))
		words.save(WordEntity(text = "Kimchi", textKey = "kimchi"))

		assertEquals("Food Dev", categories.findByNameKey("food dev")?.name)
		assertEquals("Kimchi", words.findByTextKey("kimchi")?.text)
		assertNull(categories.findByNameKey("없는 키"))
	}

	@Test fun `카테고리에 연결된 단어만 id 순서로 조회한다`() {
		val food = categories.save(CategoryEntity(id = "c-food", name = "음식", nameKey = "음식"))
		val travel = categories.save(CategoryEntity(id = "c-travel", name = "여행", nameKey = "여행"))
		val b = words.save(WordEntity(id = "w-b", text = "비빔밥", textKey = "비빔밥"))
		val a = words.save(WordEntity(id = "w-a", text = "김치", textKey = "김치"))
		val c = words.save(WordEntity(id = "w-c", text = "기차", textKey = "기차"))
		categoryWords.saveAll(
			listOf(
				CategoryWordEntity(categoryId = food.id, wordId = b.id),
				CategoryWordEntity(categoryId = food.id, wordId = a.id),
				CategoryWordEntity(categoryId = travel.id, wordId = c.id),
			),
		)

		assertEquals(listOf("w-a", "w-b"), words.findCategoryWords(food.id).map { it.id })
		assertEquals(listOf("w-c"), words.findCategoryWords(travel.id).map { it.id })
	}

	@Test fun `사용 횟수 증가 쿼리는 해당 카테고리만 1 올린다`() {
		val target = categories.save(CategoryEntity(name = "A", nameKey = "a", useCount = 2))
		val other = categories.save(CategoryEntity(name = "B", nameKey = "b", useCount = 5))
		em.flush()

		assertEquals(1, categories.incrementUseCount(target.id))
		em.clear()

		assertEquals(3, categories.findById(target.id).get().useCount)
		assertEquals(5, categories.findById(other.id).get().useCount)
	}

	@Test fun `기본 카테고리가 먼저 오고 같은 종류는 많이 쓴 순서로 정렬한다`() {
		categories.saveAll(
			listOf(
				CategoryEntity(id = "u1", name = "u1", nameKey = "u1", kind = "user", useCount = 9),
				CategoryEntity(id = "d1", name = "d1", nameKey = "d1", kind = "default", useCount = 1),
				CategoryEntity(id = "d2", name = "d2", nameKey = "d2", kind = "default", useCount = 7),
			),
		)

		assertEquals(listOf("d2", "d1", "u1"), categories.findAllByOrderByKindAscUseCountDescIdAsc().map { it.id })
	}
}
