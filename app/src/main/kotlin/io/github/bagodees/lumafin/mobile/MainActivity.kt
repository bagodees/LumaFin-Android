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
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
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

/** View models for one signed-in user, cleared when they switch away or sign out. */
private class UserViewModels(application: Application) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
	override val viewModelStore = ViewModelStore()
	override val defaultViewModelProviderFactory: ViewModelProvider.Factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
	override val defaultViewModelCreationExtras: CreationExtras = MutableCreationExtras().apply {
		set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, application)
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
							val owner = remember { UserViewModels(application) }
							DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
							CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
								Box {
									MainShell(application)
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
