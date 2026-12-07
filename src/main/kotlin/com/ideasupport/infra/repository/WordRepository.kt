package com.ideasupport.infra.repository
import com.ideasupport.core.entity.WordEntity
import org.springframework.data.jpa.repository.*
import org.springframework.data.repository.query.Param

interface WordRepository : JpaRepository<WordEntity, String> {
	fun findByTextKey(textKey: String): WordEntity?

	@Query("select w from WordEntity w, CategoryWordEntity cw where cw.wordId = w.id and cw.categoryId = :categoryId order by w.id")
	fun findCategoryWords(
		@Param("categoryId") categoryId: String,
	): List<WordEntity>

	// 카테고리에 연결된 단어만 공통 풀로 쓴다. 사용자가 넣은 내 단어는 다른 사람의 카테고리에 섞이지 않는다.
	@Query("select w from WordEntity w where exists (select 1 from CategoryWordEntity cw where cw.wordId = w.id) order by w.id")
	fun findPoolWords(): List<WordEntity>

	@Query("select w from WordEntity w, UserWordEntity uw where uw.wordId = w.id and uw.userIdx = :userIdx order by uw.createdAt")
	fun findUserWords(
		@Param("userIdx") userIdx: Long,
	): List<WordEntity>
}
