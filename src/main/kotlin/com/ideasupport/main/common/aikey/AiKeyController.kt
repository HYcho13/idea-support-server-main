package com.ideasupport.main.common.aikey
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.*
import com.ideasupport.core.dto.common.aikey.*
import com.ideasupport.infra.ai.AiClient
import com.ideasupport.infra.ai.AiKeyComponent
import com.ideasupport.lib.common.annotation.Api
import com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE
import com.ideasupport.lib.common.exception.ServerErrorException
import com.ideasupport.lib.common.objects.ApiPaths

/**
 * 관리자 전용 Gemini 키 등록. 수업 서버 환경변수를 바꿀 수 없어서, 배포 워크플로(GitHub Actions)가
 * GitHub Secret의 키를 HTTPS로 이 API에 보낸다. X-Admin-Token 헤더의 등록 토큰이 맞아야 한다.
 */
@Tag(name = "Admin", description = "관리자 전용")
@RestController
class AiKeyController(private val keys: AiKeyComponent, private val ai: AiClient) {
	@Api(
		path = ApiPaths.ADMIN_AI_KEY,
		method = RequestMethod.PUT,
		summary = "Gemini 키 등록",
		description = "키를 암호화해 저장하고 바로 Gemini 모드로 바꿉니다. 키는 응답에 포함하지 않습니다.",
	)
	fun register(
		@RequestHeader("X-Admin-Token", required = false) token: String?,
		@Valid @RequestBody input: RegisterAiKeyInDto,
		request: HttpServletRequest,
	): AiKeyStatusOutDto {
		authorize(token, request)
		keys.register(input.key)
		return status()
	}

	@Api(path = ApiPaths.ADMIN_AI_KEY, summary = "Gemini 키 상태", description = "키가 설정됐는지와 출처만 알려 줍니다.")
	fun get(
		@RequestHeader("X-Admin-Token", required = false) token: String?,
		request: HttpServletRequest,
	): AiKeyStatusOutDto {
		authorize(token, request)
		return status()
	}

	@Api(path = ApiPaths.ADMIN_AI_KEY, method = RequestMethod.DELETE, summary = "Gemini 키 삭제", description = "등록한 키를 지우고 시연(mock) 모드로 돌아갑니다.")
	fun delete(
		@RequestHeader("X-Admin-Token", required = false) token: String?,
		request: HttpServletRequest,
	): AiKeyStatusOutDto {
		authorize(token, request)
		keys.clear()
		return status()
	}

	private fun status() = keys.status().let { AiKeyStatusOutDto(it.configured, it.source, ai.source, it.updatedAt) }

	private fun authorize(
		token: String?,
		request: HttpServletRequest,
	) {
		// 프록시가 마지막에 붙인 주소가 실제 접속 주소다(앞쪽 값은 요청자가 꾸밀 수 있다).
		val ip = request.getHeader("X-Forwarded-For")?.split(",")?.lastOrNull()?.trim()?.ifBlank { null } ?: request.remoteAddr
		when (keys.checkToken(token, ip)) {
			null -> return
			"locked" -> throw ServerErrorException(INTERNAL_ERROR_CODE.RATE_LIMITED, 600)
			"disabled" -> throw ServerErrorException(INTERNAL_ERROR_CODE.RESOURCE_NOT_FOUND)
			else -> throw ServerErrorException(INTERNAL_ERROR_CODE.NOT_ADMIN)
		}
	}
}
