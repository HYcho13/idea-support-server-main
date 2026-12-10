package com.ideasupport.infra.ai

import org.springframework.stereotype.Component
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.stream.Stream

/** Network boundary: tests replace this component without contacting the provider. */
@Component
class GeminiHttpComponent {
	private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()

	fun send(request: HttpRequest): HttpResponse<String> = client.send(request, HttpResponse.BodyHandlers.ofString())

	/** 스트리밍 응답(SSE)을 줄 단위로 받는다. 호출한 쪽이 Stream을 닫아야 한다. */
	fun stream(request: HttpRequest): HttpResponse<Stream<String>> = client.send(request, HttpResponse.BodyHandlers.ofLines())
}
