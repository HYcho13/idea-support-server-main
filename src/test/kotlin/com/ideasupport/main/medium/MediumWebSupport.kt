package com.ideasupport.main.medium

import com.ideasupport.infra.config.CorsConfig
import com.ideasupport.infra.config.SecurityConfig
import com.ideasupport.lib.common.component.AuthComponent
import com.ideasupport.lib.common.util.Etc
import com.ideasupport.lib.common.util.Logger
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

/**
 * Medium 웹 슬라이스 공통 설정.
 * - 컨트롤러·MVC·보안 필터·예외 처리기만 띄우고, 서비스와 로그 의존성은 Mock으로 대체한다.
 * - 실제 서버 포트와 MySQL은 사용하지 않는다.
 */
@ActiveProfiles("test")
@Import(SecurityConfig::class, CorsConfig::class)
abstract class MediumWebSupport {
	@MockBean lateinit var logger: Logger

	@MockBean lateinit var authComponent: AuthComponent

	@MockBean lateinit var etc: Etc
}
