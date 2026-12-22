package io.github.bagodees.lumafin.mobile.ui.accounts

import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.material3.AlertDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bagodees.lumafin.mobile.LumaFinApplication
import io.github.bagodees.lumafin.mobile.R
import io.github.bagodees.lumafin.mobile.ui.common.coversBelow
import io.github.bagodees.lumafin.mobile.data.PinCheck
import io.github.bagodees.lumafin.mobile.data.PinLock
import io.github.bagodees.lumafin.mobile.data.Session
import io.github.bagodees.lumafin.mobile.ui.theme.LumaFinColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.authenticateWithQuickConnect
import org.jellyfin.sdk.api.client.extensions.quickConnectApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.model.api.AuthenticationResult
import kotlin.time.Duration.Companion.seconds

/** A round badge with the user's first letter, as on the sign-in screens. */
@Composable
private fun Avatar(name: String, size: Int = 72) {
	Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size.dp).clip(CircleShape).background(LumaFinColors.Raised)) {
		Text(name.take(1).uppercase(), fontSize = (size * 0.4).sp, fontWeight = FontWeight.SemiBold, color = LumaFinColors.Accent)
	}
}

/** A full-screen page over the app background, one readable column wide. */
@Composable
private fun FullPage(content: @Composable () -> Unit) {
	Box(Modifier.fillMaxSize().coversBelow().background(MaterialTheme.colorScheme.background).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
		Column(
			Modifier.widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
		) { content() }
	}
}

/**
 * The 4-digit pad: the dots fill as you type and the PIN checks itself on the 4th digit. [message]
 * shows under the dots, and [shake] (bumped on a wrong PIN) shakes them.
 */
@Composable
private fun PinPad(
	title: String,
	digits: String,
	enabled: Boolean,
	message: String?,
	shake: Int,
	onDigits: (String) -> Unit,
	onCancel: () -> Unit,
) {
	val offset = remember { Animatable(0f) }
	LaunchedEffect(shake) {
		if (shake == 0) return@LaunchedEffect
		for (x in listOf(18f, -18f, 12f, -12f, 6f, 0f)) offset.animateTo(x)
	}
	Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
	Row(Modifier.padding(top = 20.dp).offset(x = offset.value.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		repeat(PinLock.PIN_LENGTH) { index ->
			Box(Modifier.size(16.dp).clip(CircleShape).background(if (index < digits.length) LumaFinColors.Accent else LumaFinColors.Raised))
		}
	}
	Text(
		message.orEmpty(),
		style = MaterialTheme.typography.bodySmall,
		color = MaterialTheme.colorScheme.error,
		textAlign = TextAlign.Center,
		modifier = Modifier.padding(top = 12.dp).height(36.dp),
	)
	val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "delete", "0", "cancel")
	Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
		keys.chunked(3).forEach { row ->
			Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
				row.forEach { key ->
					val label = when (key) {
						"delete" -> stringResource(R.string.pin_delete)
						"cancel" -> stringResource(R.string.pin_cancel)
						else -> key
					}
					val digit = key.length == 1
					Box(
						Modifier.size(72.dp).clip(CircleShape)
							.background(if (digit) LumaFinColors.Raised else LumaFinColors.Background)
							.clickable(enabled = enabled || key == "cancel") {
								when (key) {
									"delete" -> onDigits(digits.dropLast(1))
									"cancel" -> onCancel()
									else -> if (digits.length < PinLock.PIN_LENGTH) onDigits(digits + key)
								}
							},
						contentAlignment = Alignment.Center,
					) {
						Text(
							label,
							fontSize = if (digit) 28.sp else 14.sp,
							fontWeight = if (digit) FontWeight.Medium else FontWeight.Normal,
							color = if (digit) LumaFinColors.Text else LumaFinColors.Accent,
						)
					}
				}
			}
		}
	}
}

/** The PIN pad shown over everything for [request], with Forgot PIN below it. */
@Composable
fun PinScreen(application: LumaFinApplication, request: PinRequest) {
	val pins = application.pins
	val lock = application.accountLock
	val account = request.account
	val context = LocalContext.current
	var digits by remember(request) { mutableStateOf("") }
	var message by remember(request) { mutableStateOf<String?>(null) }
	var shake by remember(request) { mutableStateOf(0) }
	var lockedFor by remember(request) { mutableLongStateOf(pins.lockedFor(account)) }
	var forgot by remember(request) { mutableStateOf(false) }
	BackHandler { if (forgot) forgot = false else lock.cancel() }

	// Counts down a lockout, then lets the pad be used again
	LaunchedEffect(lockedFor > 0) {
		while (lockedFor > 0) {
			message = context.getString(R.string.pin_locked, lockedFor)
			delay(1.seconds)
			lockedFor = pins.lockedFor(account)
		}
		if (message != null && pins.lockedFor(account) == 0L && digits.isEmpty()) message = null
	}

	FullPage {
		Avatar(account.userName)
		Text(account.userName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
		Text(account.serverName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
		if (forgot) ForgotPin(application, account, onRecovered = {
			pins.removePin(account)
			Toast.makeText(context, R.string.pin_removed, Toast.LENGTH_SHORT).show()
			lock.unlocked()
		}, onBack = { forgot = false })
		else {
			PinPad(stringResource(R.string.pin_enter), digits, enabled = lockedFor == 0L, message, shake, onDigits = { typed ->
				digits = typed
				if (typed.length < PinLock.PIN_LENGTH) return@PinPad
				when (val result = pins.check(account, typed)) {
					PinCheck.Correct -> lock.unlocked()
					is PinCheck.Wrong -> { message = context.resources.getQuantityString(R.plurals.pin_wrong, result.triesLeft, result.triesLeft); shake++; digits = "" }
					is PinCheck.Locked -> { shake++; digits = ""; lockedFor = pins.lockedFor(account) }
				}
			}, onCancel = lock::cancel)
			TextButton(onClick = { forgot = true }, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.pin_forgot)) }
		}
	}
}

/**
 * Forgot PIN: the user's Jellyfin password, checked by the server, or Quick Connect approved as that
 * user. Either signs in again, so the account keeps working with the fresh sign-in.
 */
@Composable
private fun ForgotPin(application: LumaFinApplication, account: Session, onRecovered: () -> Unit, onBack: () -> Unit) {
	val scope = rememberCoroutineScope()
	val api = remember(account) { application.sessions.apiFor(account.serverUrl) }
	var password by remember { mutableStateOf("") }
	var busy by remember { mutableStateOf(false) }
	var error by remember { mutableStateOf<String?>(null) }
	var quickConnect by remember { mutableStateOf(false) }
	var code by remember { mutableStateOf<String?>(null) }
	val context = LocalContext.current

	fun recovered(result: AuthenticationResult?): Boolean {
		val token = result?.accessToken ?: return false
		if (result.user?.id != account.userId) return false
		application.sessions.updateToken(account.copy(accessToken = token))
		onRecovered()
		return true
	}

	Text(stringResource(R.string.pin_forgot_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
	if (!quickConnect) {
		Text(
			stringResource(R.string.pin_forgot_password, account.userName),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
		)
		fun check() {
			busy = true; error = null
			scope.launch {
				val result = runCatching { withContext(Dispatchers.IO) { api.userApi.authenticateUserByName(account.userName, password).content } }
					.onFailure { if (it is CancellationException) throw it }.getOrNull()
				busy = false
				if (!recovered(result)) error = context.getString(R.string.pin_forgot_wrong)
			}
		}
		OutlinedTextField(
			value = password,
			onValueChange = { password = it },
			label = { Text(stringResource(R.string.signin_password)) },
			supportingText = error?.let { { Text(it) } },
			isError = error != null,
			singleLine = true,
			enabled = !busy,
			visualTransformation = PasswordVisualTransformation(),
			keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
			keyboardActions = KeyboardActions(onDone = { check() }),
			modifier = Modifier.fillMaxWidth(),
		)
		Button(onClick = ::check, enabled = !busy, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(48.dp)) {
			if (busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp)) else Text(stringResource(R.string.pin_forgot_check))
		}
		// For accounts without a password, or when nobody remembers it
		OutlinedButton(onClick = { quickConnect = true }, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp)) {
			Text(stringResource(R.string.pin_forgot_quick_connect))
		}
	} else {
		LaunchedEffect(Unit) {
			val started = runCatching { withContext(Dispatchers.IO) { api.quickConnectApi.initiateQuickConnect().content } }.getOrNull()
			if (started == null) {
				error = context.getString(R.string.pin_forgot_qc_off)
				return@LaunchedEffect
			}
			code = started.code
			while (true) {
				delay(3.seconds)
				val state = runCatching { withContext(Dispatchers.IO) { api.quickConnectApi.getQuickConnectState(started.secret).content } }.getOrNull() ?: continue
				if (!state.authenticated) continue
				val result = runCatching { withContext(Dispatchers.IO) { api.userApi.authenticateWithQuickConnect(state.secret).content } }.getOrNull()
				if (!recovered(result)) error = context.getString(R.string.pin_forgot_qc_other_user, account.userName)
				return@LaunchedEffect
			}
		}
		Text(
			stringResource(R.string.pin_forgot_qc_help, account.userName),
			style = MaterialTheme.typography.bodyMedium,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
		)
		code?.let { Text(it, fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp, color = LumaFinColors.Accent) } ?: CircularProgressIndicator()
		error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }
	}
	TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.back)) }
}

/** Set PIN: choose 4 digits, then enter them again. */
@Composable
fun PinSetupScreen(account: Session, onDone: (String) -> Unit, onCancel: () -> Unit) {
	var first by remember { mutableStateOf<String?>(null) }
	var digits by remember { mutableStateOf("") }
	var message by remember { mutableStateOf<String?>(null) }
	var shake by remember { mutableStateOf(0) }
	val context = LocalContext.current
	BackHandler(onBack = onCancel)
	FullPage {
		Avatar(account.userName)
		Text(account.userName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
		PinPad(stringResource(if (first == null) R.string.pin_new else R.string.pin_confirm), digits, enabled = true, message, shake, onDigits = { typed ->
			digits = typed
			if (typed.length < PinLock.PIN_LENGTH) return@PinPad
			val chosen = first
			when {
				chosen == null -> { first = typed; digits = ""; message = null }
				chosen == typed -> onDone(typed)
				else -> { first = null; digits = ""; message = context.getString(R.string.pin_mismatch); shake++ }
			}
		}, onCancel = onCancel)
	}
}

/** Settings > Sign-in and users: switch, add, sign out and the PIN lock for the user in use. */
@Composable
fun AccountSettingsScreen(application: LumaFinApplication) {
	val sessions = application.sessions
	val pins = application.pins
	val lock = application.accountLock
	val current by sessions.session.collectAsState()
	val accounts by sessions.accounts.collectAsState()
	val scope = rememberCoroutineScope()
	val context = LocalContext.current
	val signedIn = current ?: return
	var hasPin by remember(signedIn) { mutableStateOf(pins.hasPin(signedIn)) }
	var settingPin by remember { mutableStateOf(false) }
	var confirmingSignOut by remember { mutableStateOf(false) }

	if (settingPin) return PinSetupScreen(signedIn, onDone = { pin ->
		pins.setPin(signedIn, pin)
		hasPin = true
		settingPin = false
		Toast.makeText(context, R.string.pin_saved, Toast.LENGTH_SHORT).show()
	}, onCancel = { settingPin = false })

	if (confirmingSignOut) SignOutDialog(
		userName = signedIn.userName,
		onConfirm = { confirmingSignOut = false; scope.launch { sessions.signOut() } },
		onDismiss = { confirmingSignOut = false },
	)

	Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
		Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp)) {
			Text(stringResource(R.string.accounts_settings), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)

			Section {
				Text(stringResource(R.string.accounts_on_device), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
				accounts.forEach { account ->
					val inUse = account.sameAccount(signedIn)
					Row(
						Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
							.clickable(enabled = !inUse) { lock.ask(account, PinReason.SWITCH) { sessions.switchTo(account) } }
							.padding(vertical = 8.dp),
						verticalAlignment = Alignment.CenterVertically,
					) {
						Avatar(account.userName, size = 40)
						Column(Modifier.weight(1f).padding(start = 12.dp)) {
							Text(account.userName, style = MaterialTheme.typography.titleSmall)
							Text(account.serverName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
						}
						if (inUse) Text(stringResource(R.string.accounts_in_use), style = MaterialTheme.typography.labelMedium, color = LumaFinColors.Accent)
					}
				}
				Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					OutlinedButton(onClick = sessions::startAdding) { Text(stringResource(R.string.accounts_add)) }
					OutlinedButton(onClick = { confirmingSignOut = true }) { Text(stringResource(R.string.settings_sign_out)) }
				}
			}

			Section {
				Text(stringResource(R.string.pin_lock), style = MaterialTheme.typography.titleSmall)
				Text(
					stringResource(R.string.pin_lock_description, signedIn.userName),
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 2.dp),
				)
				Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					if (!hasPin) Button(onClick = { settingPin = true }) { Text(stringResource(R.string.pin_set)) }
					else {
						// Both ask for the current PIN first
						OutlinedButton(onClick = { lock.ask(signedIn, PinReason.CHANGE) { settingPin = true } }) { Text(stringResource(R.string.pin_change)) }
						OutlinedButton(onClick = {
							lock.ask(signedIn, PinReason.CHANGE) {
								pins.removePin(signedIn)
								hasPin = false
								Toast.makeText(context, R.string.pin_removed, Toast.LENGTH_SHORT).show()
							}
						}) { Text(stringResource(R.string.pin_remove)) }
					}
				}
			}
		}
	}
}

@Composable
private fun Section(content: @Composable () -> Unit) = Column(
	Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LumaFinColors.Surface).padding(20.dp),
) { content() }

/** "Who's watching?": the users signed in on this device, after a sign-out or Cancel on a PIN at start. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountPicker(application: LumaFinApplication) {
	val sessions = application.sessions
	val accounts by sessions.accounts.collectAsState()
	FullPage {
		// Sits a little lower than the top, so a single user or two don't look lost on a tall screen
		Spacer(Modifier.height(72.dp))
		Text(stringResource(R.string.accounts_who), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
		Spacer(Modifier.height(24.dp))
		FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(20.dp)) {
			accounts.forEach { account ->
				Tile(account.userName, account.serverName) { application.accountLock.ask(account, PinReason.SWITCH) { sessions.switchTo(account) } }
			}
			Tile(stringResource(R.string.accounts_add), null, initials = "+", onClick = sessions::startAdding)
		}
	}
}

@Composable
private fun Tile(name: String, detail: String?, initials: String? = null, onClick: () -> Unit) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier.width(96.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
	) {
		if (initials != null) Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp).clip(CircleShape).background(LumaFinColors.Raised)) {
			Text(initials, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = LumaFinColors.Accent)
		} else Avatar(name)
		Spacer(Modifier.height(8.dp))
		Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
		if (detail != null) Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
	}
}

/** "Sign out Sam?" before a user leaves the device. Cancel has the focus, so a stray press keeps them. */
@Composable
private fun SignOutDialog(userName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
	val cancel = remember { FocusRequester() }
	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.accounts_sign_out_title, userName)) },
		text = { Text(stringResource(R.string.accounts_sign_out_message, userName)) },
		confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.settings_sign_out)) } },
		dismissButton = {
			TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(cancel)) { Text(stringResource(R.string.cancel)) }
			// Inside the dialog, so the button exists when it asks for the focus
			LaunchedEffect(Unit) { runCatching { cancel.requestFocus() } }
		},
	)
}
