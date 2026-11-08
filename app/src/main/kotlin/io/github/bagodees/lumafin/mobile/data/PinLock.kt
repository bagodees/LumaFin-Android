package io.github.bagodees.lumafin.mobile.data

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Where PIN hashes and tries are kept; on the device it's a preferences file left out of backups. */
interface PinStorage {
	fun get(key: String): String?
	fun put(key: String, value: String?)
}

class PreferencesPinStorage(context: Context) : PinStorage {
	// Excluded from Android backup and device transfer in res/xml, so PINs never leave this device
	private val prefs = context.getSharedPreferences("pin_locks", Context.MODE_PRIVATE)
	override fun get(key: String) = prefs.getString(key, null)
	override fun put(key: String, value: String?) = prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
}

sealed interface PinCheck {
	data object Correct : PinCheck
	data class Wrong(val triesLeft: Int) : PinCheck
	/** Too many wrong tries: no more until [untilMillis]. */
	data class Locked(val untilMillis: Long) : PinCheck
}

/**
 * The PIN lock for switching users (TV #98): a 4-digit PIN per user and server, kept only as a salted
 * hash. Five wrong tries lock it for 30 seconds. It keeps family members apart; it isn't strong security,
 * and clearing the app's data removes every PIN.
 */
class PinLock(private val storage: PinStorage, private val clock: () -> Long = System::currentTimeMillis) {
	private fun key(session: Session) = "${session.serverUrl}|${session.userId}"

	fun hasPin(session: Session) = storage.get("pin|${key(session)}") != null

	fun setPin(session: Session, pin: String) {
		require(isValidPin(pin)) { "A PIN is 4 digits" }
		val salt = ByteArray(16).also(SecureRandom()::nextBytes)
		storage.put("pin|${key(session)}", "${encode(salt)}:${encode(hash(pin, salt))}")
		resetTries(session)
	}

	fun removePin(session: Session) {
		storage.put("pin|${key(session)}", null)
		resetTries(session)
	}

	/** Seconds still locked, or 0. */
	fun lockedFor(session: Session): Long {
		val until = storage.get("locked|${key(session)}")?.toLongOrNull() ?: return 0
		return ((until - clock() + 999) / 1000).coerceAtLeast(0)
	}

	fun check(session: Session, pin: String): PinCheck {
		val k = key(session)
		storage.get("locked|$k")?.toLongOrNull()?.let { until -> if (clock() < until) return PinCheck.Locked(until) }
		val saved = storage.get("pin|$k") ?: return PinCheck.Correct
		val (salt, expected) = saved.split(":").let { decode(it[0]) to decode(it[1]) }
		if (isValidPin(pin) && MessageDigest.isEqual(hash(pin, salt), expected)) {
			resetTries(session)
			return PinCheck.Correct
		}
		val fails = (storage.get("fails|$k")?.toIntOrNull() ?: 0) + 1
		if (fails >= MAX_TRIES) {
			val until = clock() + LOCK_MILLIS
			storage.put("locked|$k", until.toString())
			storage.put("fails|$k", null)
			return PinCheck.Locked(until)
		}
		storage.put("fails|$k", fails.toString())
		storage.put("locked|$k", null)
		return PinCheck.Wrong(MAX_TRIES - fails)
	}

	private fun resetTries(session: Session) {
		storage.put("fails|${key(session)}", null)
		storage.put("locked|${key(session)}", null)
	}

	// PBKDF2 with SHA-1 is the variant every supported Android version has (SHA-256 needs Android 8)
	private fun hash(pin: String, salt: ByteArray): ByteArray =
		SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)).encoded

	private fun encode(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
	private fun decode(text: String) = ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

	companion object {
		const val PIN_LENGTH = 4
		const val MAX_TRIES = 5
		const val LOCK_MILLIS = 30_000L
		private const val ITERATIONS = 20_000

		fun isValidPin(pin: String) = pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }
	}
}
