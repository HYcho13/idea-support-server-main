package com.ideasupport.infra.ai

/**
 * 스트리밍 중인(아직 닫히지 않은) JSON 텍스트에서 문자열 필드 값을 지금까지 받은 만큼 꺼낸다.
 * 예: {"title":"감자 캠핑","content":"캠핑장에서 → title="감자 캠핑", content="캠핑장에서"
 * 끝까지 받은 뒤에는 정식 JSON 파서로 다시 해석하므로, 여기서는 화면 미리보기용으로만 쓴다.
 */
internal object PartialJson {
	fun stringField(
		text: String,
		field: String,
	): String? {
		val start = Regex("\"" + Regex.escape(field) + "\"\\s*:\\s*\"").find(text) ?: return null
		val out = StringBuilder()
		var i = start.range.last + 1
		while (i < text.length) {
			val c = text[i]
			if (c == '"') return out.toString()
			if (c != '\\') {
				out.append(c)
				i++
				continue
			}
			// 이스케이프가 잘려서 도착했으면 다음 조각을 기다린다.
			if (i + 1 >= text.length) break
			when (val escaped = text[i + 1]) {
				'n' -> out.append('\n')
				't' -> out.append('\t')
				'r' -> out.append('\r')
				'b' -> out.append('\b')
				'f' -> out.append('\u000C')
				'u' -> {
					val hex = if (i + 6 <= text.length) text.substring(i + 2, i + 6) else break
					out.append(hex.toIntOrNull(16)?.toChar() ?: break)
					i += 6
					continue
				}
				else -> out.append(escaped)
			}
			i += 2
		}
		return out.toString()
	}
}
