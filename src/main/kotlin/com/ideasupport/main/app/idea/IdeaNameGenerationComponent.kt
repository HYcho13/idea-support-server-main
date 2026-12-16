package com.ideasupport.main.app.idea

import com.ideasupport.infra.ai.AiClient
import com.ideasupport.lib.common.component.ContentPolicyComponent
import com.ideasupport.lib.common.enum.INTERNAL_ERROR_CODE
import com.ideasupport.lib.common.exception.ServerErrorException
import org.springframework.stereotype.Component

@Component
class IdeaNameGenerationComponent(
	private val ai: AiClient,
	private val policy: ContentPolicyComponent,
) {
	val source get() = ai.source

	fun generate(
		title: String,
		content: String,
		words: List<String>,
		tone: String,
		variation: Int,
	): List<String> {
		if (tone !in TONES) throw ServerErrorException(INTERNAL_ERROR_CODE.INVALID_INPUT)
		val names = ai.generateNames(title, content, words, tone, variation).names.map(policy::normalize)
		val valid =
			names.size in 3..5 && names.all { it.isNotBlank() && it.length <= 40 } &&
				names.map(policy::key).distinct().size == names.size
		if (!valid) throw ServerErrorException(INTERNAL_ERROR_CODE.AI_RESPONSE_INVALID)
		policy.check(names.joinToString(" "))
		return names
	}

	private companion object {
		val TONES = setOf("base", "cute", "hip", "premium")
	}
}
