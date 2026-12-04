package com.ideasupport.infra.repository
import com.ideasupport.core.entity.UserWordEntity
import org.springframework.data.jpa.repository.*

interface UserWordRepository : JpaRepository<UserWordEntity, String> {
	fun countByUserIdx(userIdx: Long): Long

	fun findByUserIdxAndWordId(
		userIdx: Long,
		wordId: String,
	): UserWordEntity?
}
