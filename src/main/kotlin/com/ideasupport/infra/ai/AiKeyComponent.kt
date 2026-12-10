package com.ideasupport.infra.ai

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Timestamp
import java.time.Clock
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Gemini 키를 환경변수 없이 쓰기 위한 보관소.
 *
 * - 키는 관리자 API(PUT /admin/ai-key)로만 받는다. 관리자 확인은 등록 토큰으로 한다.
 *   서버에는 토큰의 SHA-256 해시만 있다(배포 워크플로가 GitHub Secret에서 계산해 이미지에 넣은
 *   ai-admin-token.sha256). 해시는 공개돼도 토큰을 되돌릴 수 없다.
 * - 받은 키는 서버의 AES_KEY(수업 서버가 넣는 비밀값)에서 만든 키로 AES-GCM 암호화해 DB(ai_settings)에 둔다.
 *   키는 응답·로그 어디에도 내보내지 않는다.
 * - 환경변수 GEMINI_API_KEY가 있으면 그것을 먼저 쓴다(기존 방식과 호환).
 */
@Component
class AiKeyComponent(
	private val jdbc: JdbcTemplate,
	@Value("\${aes.key}") aesKey: String,
	@Value("\${app.ai.key:}") private val envKey: String,
	// 테스트·로컬용. 비우면 이미지에 들어간 ai-admin-token.sha256을 읽는다.
	@Value("\${app.ai.admin-token-sha256:}") configuredHash: String,
	private val clock: Clock = Clock.systemUTC(),
) {
	private val log = LoggerFactory.getLogger(javaClass)
	private val secretKey = SecretKeySpec(sha256Bytes("ai-key:$aesKey"), "AES")
	private val tokenHash: ByteArray? =
		configuredHash.ifBlank { readHashResource() }.trim().lowercase().takeIf { it.matches(HEX_64) }?.let { hex ->
			ByteArray(32) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
		}
	private val random = SecureRandom()
	private val failures = ConcurrentHashMap<String, MutableList<Instant>>()

	@Volatile private var cached: Cached? = null

	private data class Cached(val key: String?, val updatedAt: Instant?, val at: Instant)

	data class Status(val configured: Boolean, val source: String, val updatedAt: Instant?, val registrationEnabled: Boolean)

	/** 지금 쓸 키: 환경변수 → 등록된 키 순서. 없으면 null. */
	fun current(): String? = envKey.ifBlank { registered().key ?: "" }.ifBlank { null }

	/** 관리자 API로 등록된 키가 있는지 (환경변수 키는 제외). */
	fun hasRegisteredKey(): Boolean = registered().key != null

	fun status(): Status {
		val stored = registered()
		val source =
			if (envKey.isNotBlank()) {
				"env"
			} else if (stored.key != null) {
				"registered"
			} else {
				"none"
			}
		return Status(source != "none", source, stored.updatedAt, tokenHash != null)
	}

	fun register(key: String) {
		val now = Timestamp.from(clock.instant())
		val cipher = encrypt(key)
		if (jdbc.update("UPDATE ai_settings SET value_cipher=?, updated_at=? WHERE name=?", cipher, now, NAME) == 0) {
			jdbc.update("INSERT INTO ai_settings(name, value_cipher, updated_at) VALUES (?,?,?)", NAME, cipher, now)
		}
		cached = null
	}

	fun clear() {
		jdbc.update("DELETE FROM ai_settings WHERE name=?", NAME)
		cached = null
	}

	/**
	 * 등록 토큰 확인. 해시를 상수 시간으로 비교하고, 같은 IP에서 10분에 5번 틀리면 잠시 막는다.
	 * @return null이면 통과, 아니면 거절 사유("disabled" | "locked" | "invalid")
	 */
	fun checkToken(
		token: String?,
		ip: String,
	): String? {
		val expected = tokenHash ?: return "disabled"
		val now = clock.instant()
		val recent =
			failures.compute(ip) { _, list ->
				(list ?: mutableListOf()).apply {
					removeIf { it.isBefore(now.minusSeconds(LOCK_SECONDS)) }
				}
			}!!
		if (recent.size >= MAX_FAILURES) return "locked"
		if (token != null && MessageDigest.isEqual(sha256Bytes(token), expected)) {
			failures.remove(ip)
			return null
		}
		recent.add(now)
		return "invalid"
	}

	private fun registered(): Cached {
		val now = clock.instant()
		cached?.takeIf { it.at.isAfter(now.minusSeconds(CACHE_SECONDS)) }?.let { return it }
		val loaded =
			try {
				jdbc.query("SELECT value_cipher, updated_at FROM ai_settings WHERE name=?", { rs, _ ->
					Cached(decrypt(rs.getString(1)), rs.getTimestamp(2)?.toInstant(), now)
				}, NAME).firstOrNull() ?: Cached(null, null, now)
			} catch (ex: Exception) {
				// 테이블이 아직 없거나 AES_KEY가 바뀌어 풀 수 없으면 키가 없는 것으로 본다. 값은 로그에 남기지 않는다.
				log.warn("Registered AI key unavailable ({})", ex.javaClass.simpleName)
				Cached(null, null, now)
			}
		cached = loaded
		return loaded
	}

	internal fun encrypt(plain: String): String {
		val iv = ByteArray(12).also { random.nextBytes(it) }
		val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv)) }
		return Base64.getEncoder().encodeToString(iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
	}

	internal fun decrypt(value: String): String {
		val bytes = Base64.getDecoder().decode(value)
		val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, bytes, 0, 12)) }
		return String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
	}

	private fun readHashResource(): String =
		ClassPathResource(HASH_RESOURCE).takeIf { it.exists() }?.inputStream?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty()

	companion object {
		const val NAME = "gemini-api-key"
		const val HASH_RESOURCE = "ai-admin-token.sha256"
		private const val CACHE_SECONDS = 30L
		private const val LOCK_SECONDS = 600L
		private const val MAX_FAILURES = 5
		private val HEX_64 = Regex("[0-9a-f]{64}")

		fun sha256Bytes(value: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
	}
}
