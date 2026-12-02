package com.ideasupport.main.medium

import com.ideasupport.core.dto.common.basic.HealthOutDto
import com.ideasupport.lib.common.objects.ApiPaths
import com.ideasupport.main.common.health.HealthController
import com.ideasupport.main.common.health.HealthService
import org.junit.jupiter.api.Test
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/** Medium: 서비스는 Mock으로 두고 상태값에 따른 HTTP 코드 변환만 확인한다. */
@WebMvcTest(HealthController::class)
class HealthControllerSpec : MediumWebSupport() {
	@Autowired lateinit var mvc: MockMvc

	@MockBean lateinit var service: HealthService

	@Test fun `서비스가 ok면 200을 반환한다`() {
		whenever(service.status()).thenReturn(HealthOutDto("ok", "up", "mock", true))
		mvc.perform(get(ApiPaths.HEALTH))
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.status").value("ok"))
			.andExpect(jsonPath("$.database").value("up"))
	}

	@Test fun `서비스가 degraded면 503을 반환한다`() {
		whenever(service.status()).thenReturn(HealthOutDto("degraded", "down", "mock", false))
		mvc.perform(get(ApiPaths.HEALTH))
			.andExpect(status().isServiceUnavailable)
			.andExpect(jsonPath("$.database").value("down"))
	}
}
