package com.ideasupport.core.dto.app.idea
import jakarta.validation.constraints.*
import java.time.Instant
import com.ideasupport.core.dto.app.word.WordOutDto

data class CreateIdeaInDto(
	@field:NotBlank val categoryId: String,
	@field:Size(min = 3, max = 3) val wordIds: List<String>,
	@field:Size(max = 200) val direction: String = "",
)

data class CreateCollisionIdeaInDto(
	@field:Size(min = 3, max = 3) val categoryIds: List<String>,
	@field:Size(min = 3, max = 3) val wordIds: List<String>,
	@field:Size(max = 200) val direction: String = "",
)

data class IdeaOutDto(val id: String, val categoryId: String, val words: List<WordOutDto>, val direction: String, val title: String, val content: String, val parentIdeaId: String?, val source: String, val hasRecipe: Boolean, val createdAt: Instant, val supportsRecipe: Boolean = false, val guideType: String = "general", val guideLabel: String = "실행 계획", val hasGuide: Boolean = false, val mode: String = "normal", val categoryIds: List<String> = emptyList(), val categoryLabel: String = "")

data class GetIdeaOutDto(val idea: IdeaOutDto)

data class CreateIdeaOutDto(val idea: IdeaOutDto, val cached: Boolean)

data class GeneratedIdeaDto(val title: String, val content: String)

data class CreateIdeaNamesInDto(
	@field:Pattern(regexp = "base|cute|hip|premium") val tone: String = "base",
	@field:Min(0) @field:Max(10000) val variation: Int = 0,
)

data class CreateIdeaNamesOutDto(val tone: String, val names: List<String>, val source: String)

data class GeneratedIdeaNamesDto(val names: List<String>)
