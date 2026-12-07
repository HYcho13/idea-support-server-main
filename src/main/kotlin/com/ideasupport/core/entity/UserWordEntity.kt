package com.ideasupport.core.entity

import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "user_words", uniqueConstraints = [UniqueConstraint(columnNames = ["user_idx", "word_id"])])
class UserWordEntity(
	@Id var id: String = UUID.randomUUID().toString(),
	@Column(name = "user_idx") var userIdx: Long = 0,
	@Column(name = "word_id") var wordId: String = "",
	@Column(name = "created_at") var createdAt: Instant = Instant.now(),
)
