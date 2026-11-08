package io.github.bagodees.lumafin.mobile

import android.app.Application
import io.github.bagodees.lumafin.mobile.data.AppSettings
import io.github.bagodees.lumafin.mobile.data.CastManager
import io.github.bagodees.lumafin.mobile.data.DownloadRepository
import io.github.bagodees.lumafin.mobile.data.PinLock
import io.github.bagodees.lumafin.mobile.data.PreferencesPinStorage
import io.github.bagodees.lumafin.mobile.data.SessionRepository
import io.github.bagodees.lumafin.mobile.telemetry.CrashServer
import io.github.bagodees.lumafin.mobile.ui.accounts.AccountLock
import io.github.bagodees.lumafin.mobile.ui.accounts.PinReason
import io.github.bagodees.lumafin.mobile.ui.signin.FirstRunSetup
import io.github.bagodees.lumafin.mobile.ui.theme.AccentColor
import io.github.bagodees.lumafin.mobile.ui.theme.LumaFinColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

class LumaFinApplication : Application() {
	lateinit var sessions: SessionRepository
		private set
	lateinit var settings: AppSettings
		private set
	lateinit var downloads: DownloadRepository
		private set
	lateinit var cast: CastManager
		private set
	lateinit var setup: FirstRunSetup
		private set
	lateinit var pins: PinLock
		private set
	lateinit var accountLock: AccountLock
		private set

	/** For work that must finish even as a screen closes, like saving the playback position. */
	val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

	override fun onCreate() {
		super.onCreate()
		if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
		// Test builds only: store builds have no crash server address
		CrashServer.init(this)
		sessions = SessionRepository(this)
		settings = AppSettings(this)
		// Anyone already signed in before the guided first run existed has set up already
		if (sessions.session.value != null) settings.setupSeen = true
		setup = FirstRunSetup(firstRun = !settings.setupSeen)
		pins = PinLock(PreferencesPinStorage(this))
		accountLock = AccountLock(pins)
		// Opening the app straight into a user with a PIN asks for it first; Cancel goes to "Who's watching?"
		sessions.session.value?.let { account -> accountLock.ask(account, PinReason.START, onCancel = sessions::leave) {} }
		// The signed-in user's accent color; LumaFin cyan while signed out
		sessions.session.value?.let { LumaFinColors.accent = settings.accent(it.userId) }
		appScope.launch { sessions.session.collect { LumaFinColors.accent = it?.let { settings.accent(it.userId) } ?: AccentColor.LUMAFIN } }
		downloads = DownloadRepository(this, sessions, settings, appScope)
		cast = CastManager(this, sessions, appScope)
		// Resume points saved while offline go to the server once it can be reached
		sessions.api?.let { api -> appScope.launch { downloads.sync(api) } }
	}
}
