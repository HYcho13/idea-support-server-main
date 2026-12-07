package com.ideasupport.main.small

import com.ideasupport.lib.common.objects.ApiPaths
import com.ideasupport.main.common.deploy.DeployDemoController
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Small: Spring·서버·DB 없이 3조 배포 확인 컨트롤러의 함수만 직접 호출한다. */
class DeployDemoTest {
	private val controller = DeployDemoController()

	@Test fun `배포 확인 경로는 common 아래 deploy-demo다`() {
		assertEquals("/common/deploy-demo", ApiPaths.DEPLOY_DEMO)
	}

	@Test fun `배포 확인은 200과 팀 버전을 반환한다`() {
		val response = controller.deployDemo()
		assertEquals(200, response.statusCode.value())
		assertEquals("team-v1", response.body!!["version"])
	}

	@Test fun `Pod 이름은 HOSTNAME 환경변수를 쓰고 없으면 local이다`() {
		val expected = System.getenv("HOSTNAME") ?: "local"
		assertEquals(expected, controller.deployDemo().body!!["pod"])
	}

	@Test fun `응답에는 version과 pod 두 값만 담는다`() {
		assertEquals(setOf("version", "pod"), controller.deployDemo().body!!.keys)
	}
}
