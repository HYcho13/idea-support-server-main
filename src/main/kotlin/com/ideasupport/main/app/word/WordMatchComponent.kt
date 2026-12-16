package com.ideasupport.main.app.word
import org.springframework.stereotype.Component
import com.ideasupport.core.entity.*
import com.ideasupport.core.dto.app.word.WordOutDto
import com.ideasupport.infra.ai.AiClient
import com.ideasupport.lib.common.component.*

@Component
class WordMatchComponent(
	private val ai: AiClient,
	private val policy: ContentPolicyComponent,
	private val cache: WordMatchCacheComponent,
	private val coordinator: GenerationCoordinatorComponent,
	private val limits: RequestLimitComponent,
) {
	fun match(
		input: String,
		pool: List<WordEntity>,
		minimum: Int,
		userIdx: Long,
		fillInMock: Boolean = false,
	): WordMatchResult {
		policy.check(input)
		val tokens = policy.normalize(input).split(" ").filter { it.isNotBlank() }.map { policy.key(it) }
		val ranked =
			pool.map {
					word ->
				word to
					tokens.count {
							token ->
						policy.key(word.text + " " + word.keywords).contains(token)
					}
			}.filter { it.second > 0 }.sortedWith(compareByDescending<Pair<WordEntity, Int>> { it.second }.thenBy { it.first.id })
		val best = ranked.filter { it.second == ranked.firstOrNull()?.second }
		val direct = (if (best.size >= minimum) best else ranked).map { it.first }.take(40)
		if (ai.source == "mock" && fillInMock && direct.size < minimum) {
			// 사용자 카테고리 만들기 전용: mock 모드에는 단어를 골라 줄 AI가 없으므로, 키워드 일치 단어 뒤를
			// 주제 이름으로 고정한 순서의 공통 단어로 채운다. 같은 주제는 항상 같은 단어 묶음을 받는다.
			return WordMatchResult((direct + filler(input, pool)).distinctBy { it.id }.take(40), "mock")
		}
		if (direct.size >= minimum || ai.source == "mock") return WordMatchResult(direct, if (ai.source == "mock") "mock" else "keyword")
		val key =
			policy.hash(
				"match-v2|${ai.cacheVersion}|${policy.key(input)}|" +
					pool.sortedBy {
						it.id
					}.joinToString { it.id + ":" + it.text + ":" + it.keywords },
			)

		fun read(): WordMatchResult? = cache.get(key)?.let { ids -> WordMatchResult(pool.filter { it.id in ids }, "cache") }
		val picked =
			read() ?: coordinator.execute("match:$key") {
				read() ?: run {
					limits.check("preview", userIdx)
					val candidates = (direct + pool.sortedBy { it.id }).distinctBy { it.id }.take(400)
					val selected = ai.selectWords(input, candidates.map { WordOutDto(it.id, it.text) })
					if (selected.distinct().size != selected.size || selected.size > 40) throw com.ideasupport.lib.common.exception.ServerErrorException(com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE.AI_RESPONSE_INVALID)
					if (selected.any {
								id ->
							candidates.none { it.id == id }
						}
					) {
						throw com.ideasupport.lib.common.exception.ServerErrorException(com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE.AI_RESPONSE_INVALID)
					}
					cache.put(key, input, selected)
					WordMatchResult(candidates.filter { it.id in selected }, "ai")
				}
			}
		if (fillInMock && picked.words.size < minimum) {
			// 사용자 카테고리: 공통 단어 풀(음식·프로그램·공모전)과 먼 분야는 AI가 고른 단어가 10개보다 적을 수 있다.
			// 강제 결합 발상이라 관련이 덜한 단어도 재료가 되므로, 고른 단어 뒤를 주제별로 고정된 공통 단어로 채운다.
			return WordMatchResult((picked.words + filler(input, pool)).distinctBy { it.id }.take(40), picked.source)
		}
		return picked
	}

	/** 같은 주제는 항상 같은 순서가 되도록 주제 이름으로 섞은 공통 단어. */
	private fun filler(
		input: String,
		pool: List<WordEntity>,
	): List<WordEntity> = pool.sortedBy { it.id }.shuffled(java.util.Random(policy.key(input).hashCode().toLong()))
}
