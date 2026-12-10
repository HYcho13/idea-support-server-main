package com.ideasupport.core.dto.common.aikey
import jakarta.validation.constraints.Pattern
import java.time.Instant

/** Gemini API 키. 형식만 확인하고 응답·로그에는 절대 내보내지 않는다. */
data class RegisterAiKeyInDto(
	@field:Pattern(regexp = "[A-Za-z0-9_\\-]{30,200}") val key: String,
)

/** 키 값 대신 설정 여부만 알려 준다. source: env(환경변수) | registered(관리자 API) | none */
data class AiKeyStatusOutDto(val configured: Boolean, val source: String, val aiMode: String, val updatedAt: Instant?)
