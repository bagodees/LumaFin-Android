package io.github.bagodees.lumafin.mobile.ui.signin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bagodees.lumafin.mobile.LumaFinApplication
import io.github.bagodees.lumafin.mobile.data.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.authenticateWithQuickConnect
import org.jellyfin.sdk.api.client.extensions.quickConnectApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.discovery.RecommendedServerInfoScore
import org.jellyfin.sdk.model.api.AuthenticationResult
import org.jellyfin.sdk.model.api.UserDto
import timber.log.Timber
import kotlin.time.Duration.Companion.seconds

data class Server(val url: String, val name: String)

sealed interface SignInStep {
	data class ChooseServer(val address: String = "", val busy: Boolean = false, val failure: ConnectionFailure? = null) : SignInStep
	data class ChooseUser(val server: Server, val users: List<UserDto>) : SignInStep
	data class Password(val server: Server, val username: String, val fixedUser: Boolean, val busy: Boolean = false, val failed: Boolean = false) : SignInStep
	/** [username] when the person is known (picked, or the server's only user), for "as Sam on Jarvis". */
	data class QuickConnect(val server: Server, val code: String?, val username: String? = null) : SignInStep
}

/** Servers found on this network; [searching] until the search ends. */
data class Discovery(val servers: List<Server> = emptyList(), val searching: Boolean = false)

class SignInViewModel(application: Application) : AndroidViewModel(application) {
	private val app = application as LumaFinApplication
	private val sessions = app.sessions
	// Adding a user from Settings starts on the server already in use; another one is still a new address away
	private val _step = MutableStateFlow<SignInStep>(
		SignInStep.ChooseServer(if (sessions.adding.value) sessions.session.value?.serverUrl.orEmpty() else ""),
	)
	val step: StateFlow<SignInStep> = _step.asStateFlow()
	private var quickConnectJob: Job? = null
	private val _discovery = MutableStateFlow(Discovery())
	val discovery: StateFlow<Discovery> = _discovery.asStateFlow()
	private var discoveryJob: Job? = null

	init {
		discover()
	}

	/** Looks for Jellyfin servers on this network; they fill in as they answer. */
	fun discover() {
		discoveryJob?.cancel()
		_discovery.value = Discovery(searching = true)
		discoveryJob = viewModelScope.launch {
			val search = launch(Dispatchers.IO) {
				runCatching {
					sessions.jellyfin.discovery.discoverLocalServers(timeout = DISCOVERY_TIMEOUT_MS).collect { info ->
						val server = Server(info.address, info.name)
						_discovery.value = _discovery.value.copy(servers = (_discovery.value.servers + server).distinctBy { it.url })
					}
				}.onFailure { if (it is CancellationException) throw it; Timber.w(it, "Server search failed") }
			}
			// The search can keep listening on a network where nothing answers, so the page stops waiting on its own
			withTimeoutOrNull(DISCOVERY_TIMEOUT_MS.toLong()) { search.join() }
			_discovery.value = _discovery.value.copy(searching = false)
			search.cancel()
		}
	}

	fun connect(address: String) {
		val trimmed = address.trim()
		if (trimmed.isEmpty()) return
		_step.value = SignInStep.ChooseServer(trimmed, busy = true)
		viewModelScope.launch {
			// The SDK tries http/https and the default port, and scores each address it reaches
			var failure = ConnectionFailure.UNREACHABLE
			val recommended = runCatching {
				withContext(Dispatchers.IO) {
					val candidates = sessions.jellyfin.discovery.getAddressCandidates(trimmed)
					sessions.jellyfin.discovery.getRecommendedServers(candidates).toList()
				}
			}.onFailure {
				if (it is CancellationException) throw it
				Timber.w(it, "Server lookup failed")
				failure = classifyConnectionFailure(it)
			}.getOrDefault(emptyList())
			val best = recommended.firstOrNull { it.score == RecommendedServerInfoScore.GREAT }
				?: recommended.firstOrNull { it.score == RecommendedServerInfoScore.GOOD }
			val info = best?.systemInfo?.getOrNull()
			if (best == null || info == null) {
				// In plain words, judged per address tried
				if (recommended.isNotEmpty()) failure = serverAdditionFailure(recommended.associate { it.address to it.issues })
				_step.value = SignInStep.ChooseServer(trimmed, failure = failure)
				return@launch
			}
			discoveryJob?.cancel()
			val server = Server(best.address, info.serverName ?: "Jellyfin")
			val users = runCatching { withContext(Dispatchers.IO) { sessions.apiFor(server.url).userApi.getPublicUsers().content } }
				.getOrDefault(emptyList())
			// One user or none (a server that hides its users): straight to the Quick Connect code
			usersStep = if (skipsWhoIsWatching(users.size)) null else SignInStep.ChooseUser(server, users)
			usersStep?.let { _step.value = it } ?: startQuickConnect(server, users.singleOrNull()?.name)
		}
	}

	/** Sign-in opens on the Quick Connect code; a password is one button away. */
	fun chooseUser(server: Server, user: UserDto?) = startQuickConnect(server, user?.name)

	fun usePassword(server: Server, username: String?) {
		quickConnectJob?.cancel()
		_step.value = SignInStep.Password(server, username.orEmpty(), fixedUser = username != null)
	}

	fun signIn(server: Server, username: String, password: String) {
		val current = _step.value as? SignInStep.Password ?: return
		_step.value = current.copy(username = username, busy = true, failed = false)
		viewModelScope.launch {
			val result = runCatching {
				withContext(Dispatchers.IO) { sessions.apiFor(server.url).userApi.authenticateUserByName(username, password).content }
			}.onFailure { if (it is CancellationException) throw it; Timber.w(it, "Sign in failed") }.getOrNull()
			if (result == null || !finish(server, result)) _step.value = current.copy(username = username, busy = false, failed = true)
		}
	}

	fun startQuickConnect(server: Server, username: String? = null) {
		quickConnectJob?.cancel()
		_step.value = SignInStep.QuickConnect(server, code = null, username = username)
		quickConnectJob = viewModelScope.launch {
			val api = sessions.apiFor(server.url)
			val started = runCatching { withContext(Dispatchers.IO) { api.quickConnectApi.initiateQuickConnect().content } }
				.onFailure { if (it is CancellationException) throw it; Timber.w(it, "Quick Connect unavailable") }.getOrNull()
			// Quick Connect turned off on the server: the password screen comes straight up
			if (started == null) return@launch usePassword(server, username)
			_step.value = SignInStep.QuickConnect(server, started.code, username)
			// Checks every few seconds until someone approves the code on a signed-in device
			var failures = 0
			while (true) {
				delay(3.seconds)
				val state = runCatching { withContext(Dispatchers.IO) { api.quickConnectApi.getQuickConnectState(started.secret).content } }.getOrNull()
				if (state == null) {
					// Codes expire after a few minutes; the server then no longer knows the secret, so get a new code
					if (++failures >= 2) return@launch startQuickConnect(server, username)
					continue
				}
				failures = 0
				if (state.authenticated) {
					val result = runCatching { withContext(Dispatchers.IO) { api.userApi.authenticateWithQuickConnect(state.secret).content } }.getOrNull()
					if (result != null && finish(server, result)) return@launch
					return@launch usePassword(server, username)
				}
			}
		}
	}

	// The user list for the current server, so Back from a password or Quick Connect returns to it
	private var usersStep: SignInStep.ChooseUser? = null

	fun back() {
		quickConnectJob?.cancel()
		_step.value = when (val current = _step.value) {
			is SignInStep.ChooseServer -> current
			is SignInStep.ChooseUser -> SignInStep.ChooseServer(current.server.url)
			is SignInStep.Password -> usersStep?.takeIf { it.server == current.server } ?: SignInStep.ChooseServer(current.server.url)
			is SignInStep.QuickConnect -> usersStep?.takeIf { it.server == current.server } ?: SignInStep.ChooseServer(current.server.url)
		}
		if (_step.value is SignInStep.ChooseServer && _discovery.value.servers.isEmpty() && !_discovery.value.searching) discover()
	}

	private fun finish(server: Server, result: AuthenticationResult): Boolean {
		val token = result.accessToken ?: return false
		val user = result.user ?: return false
		sessions.signIn(Session(server.url, server.name, user.id, user.name.orEmpty(), token))
		// The guided path ends with "Make it yours"; signing in again later doesn't show it
		if (app.setup.guided) app.setup.showPersonalize()
		app.settings.setupSeen = true
		// After signing out, sign-in starts again from this server's users
		_step.value = usersStep ?: SignInStep.ChooseServer(server.url)
		return true
	}

	override fun onCleared() {
		quickConnectJob?.cancel()
		discoveryJob?.cancel()
	}

	private companion object {
		const val DISCOVERY_TIMEOUT_MS = 5_000
	}
}

