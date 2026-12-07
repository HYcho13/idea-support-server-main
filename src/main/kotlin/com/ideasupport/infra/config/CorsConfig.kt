package com.ideasupport.infra.config
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.cors.*

@Configuration
class CorsConfig(
	@Value("\${app.cors.origins}") private val origins: String,
	// 배포 주소(프론트를 같은 서버가 서빙하는 곳). 브라우저는 같은 주소의 POST에도 Origin을 보내는데,
	// 프록시 뒤의 서버는 자기 주소를 http://내부주소로 알기 때문에 교차 출처로 판단해 403을 낸다.
	// CORS_ORIGINS 환경변수를 바꿔도 빠지지 않도록 따로 둔다.
	@Value("\${app.cors.served-origins:}") private val servedOrigins: String,
) {
	@Bean fun corsConfigurationSource(): CorsConfigurationSource =
		UrlBasedCorsConfigurationSource().also { source ->
			val config = CorsConfiguration()
			config.allowedOrigins = "$origins,$servedOrigins".split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
			config.allowedMethods = listOf("GET", "POST", "PUT", "OPTIONS")
			config.allowedHeaders = listOf("Authorization", "Content-Type", "Accept")
			config.exposedHeaders = listOf("Retry-After")
			config.allowCredentials = false
			source.registerCorsConfiguration("/**", config)
		}
}
