package io.github.bagodees.lumafin.mobile.ui.signin

import io.github.bagodees.lumafin.mobile.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.SecureConnectionException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.discovery.RecommendedServerIssue
import java.io.IOException
import javax.net.ssl.SSLException

/**
 * The guided first run (TV #88): find a server, choose who's watching, sign in, then make it yours.
 * Only a fresh install gets the step labels and "Make it yours"; anyone who has signed in before
 * keeps the plain sign-in screens.
 */
class FirstRunSetup(firstRun: Boolean) {
	/** True from a fresh install until "Make it yours" closes. */
	var guided = firstRun
		private set

	private val _personalize = MutableStateFlow<PersonalizeRequest?>(null)
	/** "Make it yours", to show over Home, if open. */
	val personalize = _personalize.asStateFlow()

	/** After signing in on the guided path, or from Settings at any time. */
	fun showPersonalize(fromSettings: Boolean = false) {
		_personalize.value = PersonalizeRequest(guided = guided && !fromSettings)
	}

	fun closePersonalize() {
		_personalize.value = null
		guided = false
	}

	companion object {
		const val STEP_SERVER = 1
		const val STEP_USER = 2
		const val STEP_SIGN_IN = 3
		const val STEP_PERSONALIZE = 4
		const val STEP_COUNT = 4
	}
}

data class PersonalizeRequest(val guided: Boolean)

/** "Who's watching?" is skipped when a server shows one user or none: sign-in opens on the Quick Connect code. */
fun skipsWhoIsWatching(publicUsers: Int) = publicUsers <= 1

/** Plain-language reasons a connection failed, the same kinds as the TV app; never exception text or addresses. */
enum class ConnectionFailure(val title: Int, val message: Int) {
	UNREACHABLE(R.string.connection_unreachable_title, R.string.connection_unreachable_message),
	SIGN_IN(R.string.connection_sign_in_title, R.string.connection_sign_in_message),
	PERMISSION(R.string.connection_permission_title, R.string.connection_permission_message),
	SECURE_CONNECTION(R.string.connection_secure_title, R.string.connection_secure_message),
	ADDRESS(R.string.connection_address_title, R.string.connection_address_message),
	SERVER(R.string.connection_server_title, R.string.connection_server_message),
	RATE_LIMIT(R.string.connection_rate_title, R.string.connection_rate_message),
	VERSION(R.string.connection_version_title, R.string.connection_version_message),
	UNKNOWN(R.string.connection_unknown_title, R.string.connection_unknown_message),
}

fun classifyConnectionFailure(error: Throwable?): ConnectionFailure {
	val causes = mutableListOf<Throwable>()
	var current = error
	while (current != null && causes.size < 8 && causes.none { it === current }) {
		causes += current
		current = current.cause
	}
	val status = causes.filterIsInstance<InvalidStatusException>().firstOrNull()?.status
	return when {
		status == 401 -> ConnectionFailure.SIGN_IN
		status == 403 -> ConnectionFailure.PERMISSION
		status == 404 || status == 410 -> ConnectionFailure.ADDRESS
		status == 429 -> ConnectionFailure.RATE_LIMIT
		status != null && status in 500..599 -> ConnectionFailure.SERVER
		causes.any { it is SecureConnectionException || it is SSLException } -> ConnectionFailure.SECURE_CONNECTION
		causes.any { it is TimeoutException || it is IOException } -> ConnectionFailure.UNREACHABLE
		else -> ConnectionFailure.UNKNOWN
	}
}

/** Most telling first; an address that couldn't be reached at all says the least. */
private val failurePriority = listOf(
	ConnectionFailure.SIGN_IN,
	ConnectionFailure.PERMISSION,
	ConnectionFailure.ADDRESS,
	ConnectionFailure.SERVER,
	ConnectionFailure.RATE_LIMIT,
	ConnectionFailure.SECURE_CONNECTION,
	ConnectionFailure.UNREACHABLE,
)

/**
 * Why a server address didn't work. Each address tried is judged on its own, then the most telling
 * reason wins, as in the TV app. A server version Jellyfin's SDK doesn't support is [ConnectionFailure.VERSION].
 */
fun serverAdditionFailure(candidates: Map<String, Collection<RecommendedServerIssue>>): ConnectionFailure {
	val issues = candidates.values.flatten()
	if (issues.any { it is RecommendedServerIssue.UnsupportedServerVersion || it is RecommendedServerIssue.OutdatedServerVersion }) return ConnectionFailure.VERSION
	val failures = candidates.values.map(::candidateFailure)
	return failurePriority.firstOrNull { it in failures } ?: ConnectionFailure.UNREACHABLE
}

private fun candidateFailure(issues: Collection<RecommendedServerIssue>): ConnectionFailure {
	// An address that didn't answer also has no version or product name; those aren't the cause
	issues.filterIsInstance<RecommendedServerIssue.MissingSystemInfo>().firstOrNull()?.let {
		return classifyConnectionFailure(it.throwable).takeUnless { failure -> failure == ConnectionFailure.UNKNOWN }
			?: ConnectionFailure.UNREACHABLE
	}
	return when {
		issues.any { it is RecommendedServerIssue.SecureConnectionFailed } -> ConnectionFailure.SECURE_CONNECTION
		issues.any { it is RecommendedServerIssue.ServerUnreachable || it is RecommendedServerIssue.SlowResponse } -> ConnectionFailure.UNREACHABLE
		issues.any { it is RecommendedServerIssue.InvalidProductName || it == RecommendedServerIssue.MissingVersion } -> ConnectionFailure.ADDRESS
		else -> ConnectionFailure.UNREACHABLE
	}
}
