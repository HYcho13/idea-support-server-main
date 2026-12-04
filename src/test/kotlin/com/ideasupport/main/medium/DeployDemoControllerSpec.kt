package com.ideasupport.main.medium

import com.ideasupport.lib.common.objects.ApiPaths
import com.ideasupport.main.common.deploy.DeployDemoController
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/** Medium: 3조 배포 확인 API를 실제 MVC 매핑·보안 설정·JSON 변환까지 거쳐 확인한다. */
@WebMvcTest(DeployDemoController::class)
class DeployDemoControllerSpec : MediumWebSupport() {
	@Autowired lateinit var mvc: MockMvc

	@Test fun `로그인 없이 GET 요청하면 버전과 Pod 이름을 JSON으로 돌려준다`() {
		mvc.perform(get(ApiPaths.DEPLOY_DEMO))
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.version").value("team-v1"))
			.andExpect(jsonPath("$.pod").isNotEmpty)
	}

	@Test fun `GET이 아닌 요청에는 배포 정보를 돌려주지 않는다`() {
		// 현재 전역 예외 처리기가 405를 500으로 바꾸므로 상태 코드는 성공이 아니라는 것만 확인한다.
		val response = mvc.perform(post(ApiPaths.DEPLOY_DEMO)).andReturn().response
		assertNotEquals(200, response.status)
		assertFalse(response.contentAsString.contains("team-v1"))
	}
}
