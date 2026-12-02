package com.ideasupport.main.large.common.deploy

import com.ideasupport.lib.common.objects.ApiPaths
import com.ideasupport.main.large.app.idea.MySqlApiTestSupport
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Large: 애플리케이션 전체와 실제 MySQL 테스트 DB를 띄운 상태에서 배포 확인용 API를 호출한다. */
class DeployDemoApiTest : MySqlApiTestSupport() {
	@Test fun `배포 확인 API는 전체 서버에서 로그인 없이 버전을 돌려준다`() {
		val body = request("GET", ApiPaths.DEPLOY_DEMO)
		assertEquals("team-v1", body["version"].asText())
		assertFalse(body["pod"].asText().isBlank())
	}

	@Test fun `배포 후 상태 확인은 실제 MySQL과 시드 데이터를 정상으로 본다`() {
		val body = request("GET", ApiPaths.HEALTH)
		assertEquals("ok", body["status"].asText())
		assertEquals("up", body["database"].asText())
		assertTrue(body["seedReady"].asBoolean())
	}

	@Test fun `로그인한 학생 토큰이 있어도 배포 확인 결과는 같다`() {
		val (accessToken, _) = member()
		assertEquals("team-v1", request("GET", ApiPaths.DEPLOY_DEMO, token = accessToken)["version"].asText())
	}
}
