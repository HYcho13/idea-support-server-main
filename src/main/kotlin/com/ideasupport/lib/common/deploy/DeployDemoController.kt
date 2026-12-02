package com.ideasupport.main.common.deploy

import com.ideasupport.lib.common.annotation.Api
import com.ideasupport.lib.common.objects.ApiPaths
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Deploy Demo", description = "배포 버전 확인")
@RestController
class DeployDemoController {

	@Api(
		path = ApiPaths.DEPLOY_DEMO,
		method = RequestMethod.GET,
		summary = "배포 버전 확인",
		description = "현재 배포 버전과 Pod 이름을 조회합니다.",
	)
	fun deployDemo(): ResponseEntity<Map<String, String>> {
		val podName = System.getenv("HOSTNAME") ?: "local"

		return ResponseEntity.ok(
			mapOf(
				"version" to "team-v1",
				"pod" to podName,
			),
		)
	}
}
