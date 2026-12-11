package com.ideasupport.main.app.word
import com.ideasupport.core.dto.app.word.*
import com.ideasupport.lib.common.annotation.Api
import com.ideasupport.lib.common.annotation.Auths
import com.ideasupport.lib.common.objects.ApiPaths
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.*

@Tag(name = "Word", description = "아이디어 보조 word API")
@Auths
@RestController
class WordController(private val service: WordService) {
	@Api(path = ApiPaths.DRAW_WORDS, method = RequestMethod.POST, summary = "단어 3개 추출", description = "최대 2개 단어를 고정하고 방향성에 맞게 다시 뽑습니다.")
	fun draw(
		@Valid @RequestBody input: DrawWordsInDto,
	) = service.draw(input)

	@Api(
		path = ApiPaths.DRAW_COLLISION_WORDS,
		method = RequestMethod.POST,
		summary = "충돌 조합 단어 3개 추출",
		description = "서로 다른 카테고리 3개에서 단어를 하나씩 뽑고 최대 2개 단어를 고정합니다.",
	)
	fun drawCollision(
		@Valid @RequestBody input: DrawCollisionWordsInDto,
	) = service.drawCollision(input)

	@Api(
		path = ApiPaths.MY_WORDS,
		method = RequestMethod.POST,
		summary = "내 단어 추가",
		description = "직접 입력한 단어(1~20자, 최대 10개)를 내 단어로 저장하고 아이디를 돌려줍니다. 이 아이디는 단어 고정·아이디어 생성에 쓸 수 있습니다.",
	)
	fun addMine(
		@Valid @RequestBody input: AddMyWordInDto,
	) = service.addMine(input)
}
