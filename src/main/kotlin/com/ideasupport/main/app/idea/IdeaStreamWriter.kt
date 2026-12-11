package com.ideasupport.main.app.idea
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletResponse
import com.ideasupport.core.dto.app.idea.CreateIdeaOutDto
import com.ideasupport.lib.common.exception.ServerErrorException

/**
 * 아이디어 생성 과정을 NDJSON(한 줄에 JSON 하나)으로 바로바로 내보낸다.
 * - {"type":"delta","title":..,"content":..}: 지금까지 생성된 제목·본문 전체(누적)
 * - {"type":"done","idea":{..},"cached":bool}: 저장된 최종 결과
 * - {"type":"error","code":..,"name":..,"message":..}: 이미 스트림을 시작한 뒤 실패
 * 첫 줄을 쓰기 전의 오류(입력·인증·요청 제한)는 그대로 던져서 일반 JSON 오류 응답이 되게 한다.
 * 요청 스레드에서 쓰므로 로그인 사용자 정보(요청 컨텍스트)를 그대로 쓸 수 있다.
 */
class IdeaStreamWriter(private val response: HttpServletResponse, private val mapper: ObjectMapper) {
	private var started = false

	fun run(block: (onPartial: (String, String) -> Unit) -> CreateIdeaOutDto) {
		try {
			val out = block { title, content -> emit(mapOf("type" to "delta", "title" to title, "content" to content)) }
			emit(mapOf("type" to "done", "idea" to out.idea, "cached" to out.cached))
		} catch (ex: Exception) {
			if (!started) throw ex
			val error = ex as? ServerErrorException
			// 사용자가 연결을 끊었다면 쓰기도 실패한다. 그때는 조용히 끝낸다.
			runCatching {
				emit(
					mapOf(
						"type" to "error",
						"code" to (error?.errorCode ?: 9997),
						"name" to (error?.errorName ?: "INTERNAL_SERVER_ERROR"),
						"message" to (error?.errorMessage ?: "서버 오류가 발생했습니다."),
						"retryAfter" to error?.retryAfterSeconds,
					),
				)
			}
		}
	}

	private fun emit(event: Map<String, Any?>) {
		if (!started) {
			started = true
			response.status = HttpServletResponse.SC_OK
			response.contentType = "application/x-ndjson"
			response.characterEncoding = "UTF-8"
			response.setHeader("Cache-Control", "no-cache")
			// nginx 같은 프록시가 모아서 보내지 않도록 한다.
			response.setHeader("X-Accel-Buffering", "no")
		}
		val out = response.outputStream
		out.write(mapper.writeValueAsBytes(event))
		out.write('\n'.code)
		out.flush()
	}
}
