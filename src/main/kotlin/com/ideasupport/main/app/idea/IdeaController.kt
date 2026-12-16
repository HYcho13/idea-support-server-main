package com.ideasupport.main.app.idea
import org.springframework.web.bind.annotation.*
import org.springframework.http.ResponseEntity
import jakarta.validation.Valid
import jakarta.servlet.http.HttpServletResponse
import com.fasterxml.jackson.databind.ObjectMapper
import io.swagger.v3.oas.annotations.tags.Tag
import com.ideasupport.lib.common.annotation.*
import com.ideasupport.lib.common.objects.ApiPaths
import com.ideasupport.core.dto.app.idea.*

@Tag(name = "Idea", description = "아이디어 생성과 재사용")
@Auths
@RestController
class IdeaController(private val service: IdeaService, private val mapper: ObjectMapper) {
	@Api(
		path = ApiPaths.IDEAS,
		method = RequestMethod.POST,
		summary = "아이디어 생성",
		description = "같은 조합은 저장 결과를 반환하고 새 조합만 AI를 호출합니다.",
	)
	fun create(
		@Valid @RequestBody input: CreateIdeaInDto,
	): ResponseEntity<CreateIdeaOutDto> = service.create(input).let { ResponseEntity.status(if (it.cached) 200 else 201).body(it) }

	@Api(
		path = ApiPaths.COLLISION_IDEAS,
		method = RequestMethod.POST,
		summary = "충돌 조합 아이디어 생성",
		description = "서로 다른 카테고리에서 고른 단어 3개로 아이디어를 생성합니다.",
	)
	fun createCollision(
		@Valid @RequestBody input: CreateCollisionIdeaInDto,
	): ResponseEntity<CreateIdeaOutDto> = service.createCollision(input).let { ResponseEntity.status(if (it.cached) 200 else 201).body(it) }

	@Api(
		path = ApiPaths.IDEA,
		summary = "아이디어 조회",
		description = "저장된 결과를 조회합니다.",
	)
	fun get(
		@PathVariable id: String,
	) = service.get(id)

	@Api(
		path = ApiPaths.RECOMBINE_IDEA,
		method = RequestMethod.POST,
		summary = "다시 조합하기",
		description = "같은 단어로 새 아이디어를 생성합니다.",
	)
	fun recombine(
		@PathVariable id: String,
	) = ResponseEntity.status(201).body(service.recombine(id))

	@Api(
		path = ApiPaths.IDEA_NAMES,
		method = RequestMethod.POST,
		summary = "아이디어 이름 만들기",
		description = "선택한 분위기로 신조어·메뉴명·상품명 후보를 3~5개 생성합니다.",
	)
	fun names(
		@PathVariable id: String,
		@Valid @RequestBody input: CreateIdeaNamesInDto,
	) = service.names(id, input)

	@Api(
		path = ApiPaths.IDEAS_STREAM,
		method = RequestMethod.POST,
		summary = "아이디어 생성 (스트리밍)",
		description = "생성 중인 제목·본문을 NDJSON 줄(delta)로 바로 보내고, 마지막 줄(done)에 저장 결과를 보냅니다.",
	)
	fun createStream(
		@Valid @RequestBody input: CreateIdeaInDto,
		response: HttpServletResponse,
	) = IdeaStreamWriter(response, mapper).run { onPartial -> service.create(input, onPartial) }

	@Api(
		path = ApiPaths.COLLISION_IDEAS_STREAM,
		method = RequestMethod.POST,
		summary = "충돌 조합 아이디어 생성 (스트리밍)",
		description = "서로 다른 카테고리 단어 3개의 생성 결과를 NDJSON으로 보냅니다.",
	)
	fun createCollisionStream(
		@Valid @RequestBody input: CreateCollisionIdeaInDto,
		response: HttpServletResponse,
	) = IdeaStreamWriter(response, mapper).run { onPartial -> service.createCollision(input, onPartial) }

	@Api(
		path = ApiPaths.RECOMBINE_IDEA_STREAM,
		method = RequestMethod.POST,
		summary = "다시 조합하기 (스트리밍)",
		description = "같은 단어로 새 아이디어를 생성하며 진행 중인 글을 NDJSON으로 보냅니다.",
	)
	fun recombineStream(
		@PathVariable id: String,
		response: HttpServletResponse,
	) = IdeaStreamWriter(response, mapper).run { onPartial -> service.recombine(id, onPartial) }
}
