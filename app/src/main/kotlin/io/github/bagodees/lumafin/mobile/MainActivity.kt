package io.github.bagodees.lumafin.mobile

import android.app.Application
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import io.github.bagodees.lumafin.mobile.ui.accounts.AccountPicker
import io.github.bagodees.lumafin.mobile.ui.accounts.PinScreen
import io.github.bagodees.lumafin.mobile.ui.shell.MainShell
import io.github.bagodees.lumafin.mobile.ui.signin.PersonalizeScreen
import io.github.bagodees.lumafin.mobile.ui.signin.SignInScreen
import io.github.bagodees.lumafin.mobile.ui.theme.LumaFinTheme
import java.util.UUID

/** View models for one signed-in user. */
private class UserViewModels(application: Application) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
	override val viewModelStore = ViewModelStore()
	override val defaultViewModelProviderFactory: ViewModelProvider.Factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
	override val defaultViewModelCreationExtras: CreationExtras = MutableCreationExtras().apply {
		set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, application)
	}
}

/**
 * Holds the signed-in user's screens for the life of the activity, so the open pages survive the activity
 * being recreated (a font size or dark mode change, for example) and Back keeps working through them.
 * Switching to another user starts them on fresh screens and clears the last user's.
 */
class UserScreens(application: Application) : AndroidViewModel(application) {
	private var key: Pair<String, UUID>? = null
	private var current: UserViewModels? = null

	fun ownerFor(serverUrl: String, userId: UUID): ViewModelStoreOwner {
		val wanted = serverUrl to userId
		current?.takeIf { key == wanted }?.let { return it }
		current?.viewModelStore?.clear()
		key = wanted
		return UserViewModels(getApplication()).also { current = it }
	}

	override fun onCleared() {
		current?.viewModelStore?.clear()
	}
}

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		// Light status and navigation bar icons on the always-dark app
		enableEdgeToEdge(
			statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
			navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
		)
		super.onCreate(savedInstanceState)
		val application = application as LumaFinApplication
		val userScreens = ViewModelProvider(this)[UserScreens::class.java]
		setContent {
			LumaFinTheme {
				// A surface sets the default text color, so plain Text is light on the dark background
				Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
					val session by application.sessions.session.collectAsState()
					val accounts by application.sessions.accounts.collectAsState()
					val adding by application.sessions.adding.collectAsState()
					val personalize by application.setup.personalize.collectAsState()
					val pinRequest by application.accountLock.request.collectAsState()
					val signedIn = session
					when {
						adding -> SignInScreen(onCancel = application.sessions::cancelAdding)
						signedIn == null && accounts.isNotEmpty() -> AccountPicker(application)
						signedIn == null -> SignInScreen()
						// Each user gets their own screens' state, so a switch never shows the last user's pages
						else -> key(signedIn.userId, signedIn.serverUrl) {
							val owner = remember { userScreens.ownerFor(signedIn.serverUrl, signedIn.userId) }
							CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
								Box {
									// Covered by setup or the PIN pad: screen readers skip what's underneath too
									val covered = personalize != null || pinRequest != null
									Box(if (covered) Modifier.clearAndSetSemantics {} else Modifier) { MainShell(application) }
									// Step 4 of the guided first run, or the setup guide from Settings, over Home
									personalize?.let { PersonalizeScreen(application, it) }
								}
							}
						}
					}
					// A user's PIN, over everything (TV #98)
					pinRequest?.let { PinScreen(application, it) }
				}
			}
		}
	}
}
