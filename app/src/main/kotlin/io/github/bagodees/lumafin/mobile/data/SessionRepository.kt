package io.github.bagodees.lumafin.mobile.data

import android.content.Context
import io.github.bagodees.lumafin.mobile.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jellyfin.sdk.android.androidDevice
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.json.JSONArray
import org.json.JSONObject
import io.github.bagodees.lumafin.mobile.ui.home.HomeCache
import timber.log.Timber
import java.util.UUID

/** Who is signed in, to which server. */
data class Session(
	val serverUrl: String,
	val serverName: String,
	val userId: UUID,
	val userName: String,
	val accessToken: String,
) {
	/** The same person on the same server, whatever the token. */
	fun sameAccount(other: Session) = userId == other.userId && serverUrl == other.serverUrl
}

/** [accounts] with [session] added, or put in place of its older sign-in. */
fun withAccount(accounts: List<Session>, session: Session): List<Session> =
	accounts.filterNot { it.sameAccount(session) } + session

/**
 * The accounts signed in on this device and which one is in use (TV #98 needs switching between them).
 * Signing out removes only the account in use; the others stay for "Who's watching?".
 */
class SessionRepository(context: Context) {
	private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
	private val cacheDir = context.cacheDir

	val jellyfin = createJellyfin {
		this.context = context
		clientInfo = ClientInfo(
			name = if (BuildConfig.DEBUG) "LumaFin for Android (debug)" else "LumaFin for Android",
			version = BuildConfig.VERSION_NAME,
		)
		deviceInfo = androidDevice(context)
	}

	private val _accounts = MutableStateFlow(loadAccounts())
	val accounts: StateFlow<List<Session>> = _accounts.asStateFlow()

	private val _session = MutableStateFlow(loadCurrent())
	/** The account in use; null on sign-in or "Who's watching?". */
	val session: StateFlow<Session?> = _session.asStateFlow()

	private val _adding = MutableStateFlow(false)
	/** True while someone signs in another account from Settings; the current one stays until they finish. */
	val adding: StateFlow<Boolean> = _adding.asStateFlow()

	/** The signed-in API client; null when nobody is signed in. */
	var api: ApiClient? = _session.value?.let(::apiFor)
		private set

	fun apiFor(serverUrl: String): ApiClient = jellyfin.createApi(baseUrl = serverUrl)

	fun apiFor(session: Session): ApiClient = jellyfin.createApi(baseUrl = session.serverUrl, accessToken = session.accessToken)

	/** A new sign-in: saved with the other accounts and put in use. */
	fun signIn(session: Session) {
		_accounts.value = withAccount(_accounts.value, session)
		_adding.value = false
		use(session)
	}

	/** Puts a saved account in use (after its PIN, when it has one). */
	fun switchTo(session: Session) {
		val saved = _accounts.value.firstOrNull { it.sameAccount(session) } ?: return
		use(saved)
	}

	/** A fresh token for a saved account, such as after Forgot PIN signs in again. */
	fun updateToken(session: Session) {
		if (_accounts.value.none { it.sameAccount(session) }) return
		_accounts.value = withAccount(_accounts.value, session)
		if (_session.value?.sameAccount(session) == true) use(session) else save()
	}

	/** Leaves the account in use without signing it out, for "Who's watching?". */
	fun leave() {
		api = null
		_session.value = null
		save()
	}

	fun startAdding() {
		_adding.value = true
	}

	fun cancelAdding() {
		_adding.value = false
	}

	suspend fun signOut() {
		val current = _session.value
		// Ends the session on the server too, so it disappears from the server's device list
		runCatching { api?.sessionApi?.reportSessionEnded() }.onFailure { Timber.w(it, "Couldn't end the session on the server") }
		if (current != null) {
			_accounts.value = _accounts.value.filterNot { it.sameAccount(current) }
			// Nothing of theirs stays on the device: the Home rows saved for a quick start go too
			HomeCache.forget(HomeCache.dirFor(cacheDir), current.serverUrl, current.userId)
		}
		leave()
	}

	private fun use(session: Session) {
		api = apiFor(session)
		_session.value = session
		save()
	}

	private fun save() {
		val array = JSONArray()
		_accounts.value.forEach { array.put(it.toJson()) }
		prefs.edit().clear()
			.putString(KEY_ACCOUNTS, array.toString())
			.apply { _session.value?.let { putString(KEY_CURRENT, it.toJson().toString()) } }
			.apply()
	}

	private fun loadAccounts(): List<Session> {
		prefs.getString(KEY_ACCOUNTS, null)?.let { saved ->
			return runCatching { JSONArray(saved).let { array -> (0 until array.length()).mapNotNull { array.getJSONObject(it).toSession() } } }
				.getOrDefault(emptyList())
		}
		// Before several accounts: the one saved session becomes the first account
		return listOfNotNull(loadSingle())
	}

	private fun loadCurrent(): Session? {
		val current = prefs.getString(KEY_CURRENT, null)?.let { runCatching { JSONObject(it).toSession() }.getOrNull() }
			?: if (prefs.contains(KEY_ACCOUNTS)) null else loadSingle()
		return current?.let { saved -> _accounts.value.firstOrNull { it.sameAccount(saved) } }
	}

	private fun loadSingle(): Session? = Session(
		serverUrl = prefs.getString(KEY_SERVER_URL, null) ?: return null,
		serverName = prefs.getString(KEY_SERVER_NAME, null).orEmpty(),
		userId = prefs.getString(KEY_USER_ID, null)?.toUUIDOrNull() ?: return null,
		userName = prefs.getString(KEY_USER_NAME, null).orEmpty(),
		accessToken = prefs.getString(KEY_TOKEN, null) ?: return null,
	)

	private fun Session.toJson() = JSONObject()
		.put(KEY_SERVER_URL, serverUrl)
		.put(KEY_SERVER_NAME, serverName)
		.put(KEY_USER_ID, userId.toString())
		.put(KEY_USER_NAME, userName)
		.put(KEY_TOKEN, accessToken)

	private fun JSONObject.toSession(): Session? = Session(
		serverUrl = optString(KEY_SERVER_URL).ifEmpty { return null },
		serverName = optString(KEY_SERVER_NAME),
		userId = optString(KEY_USER_ID).toUUIDOrNull() ?: return null,
		userName = optString(KEY_USER_NAME),
		accessToken = optString(KEY_TOKEN).ifEmpty { return null },
	)

	private companion object {
		const val KEY_ACCOUNTS = "accounts"
		const val KEY_CURRENT = "current"
		const val KEY_SERVER_URL = "server_url"
		const val KEY_SERVER_NAME = "server_name"
		const val KEY_USER_ID = "user_id"
		const val KEY_USER_NAME = "user_name"
		const val KEY_TOKEN = "access_token"
	}
}
