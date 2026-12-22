package io.github.bagodees.lumafin.mobile.ui.signin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.bagodees.lumafin.mobile.LumaFinApplication
import io.github.bagodees.lumafin.mobile.R
import io.github.bagodees.lumafin.mobile.ui.theme.LumaFinColors

@Composable
fun SignInScreen(viewModel: SignInViewModel = viewModel(), onCancel: (() -> Unit)? = null) {
	val step by viewModel.step.collectAsState()
	val discovery by viewModel.discovery.collectAsState()
	// Step labels only on a fresh install's guided first run
	val guided = (LocalContext.current.applicationContext as LumaFinApplication).setup.guided
	BackHandler(enabled = step !is SignInStep.ChooseServer || onCancel != null) {
		if (step is SignInStep.ChooseServer) onCancel?.invoke() else viewModel.back()
	}

	Box(
		contentAlignment = Alignment.TopCenter,
		modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(),
	) {
		// One readable column on every screen size; wide screens get margins, not stretched fields
		Column(
			horizontalAlignment = Alignment.CenterHorizontally,
			modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
		) {
			// The launcher icon is an adaptive icon, which Compose can't draw; its artwork sits on the brand's black
			Image(
				painterResource(R.drawable.app_icon_foreground),
				contentDescription = null,
				modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color.Black),
			)
			Spacer(Modifier.height(16.dp))
			when (val current = step) {
				is SignInStep.ChooseServer -> ServerStep(current, discovery, guided, adding = onCancel != null, viewModel)
				is SignInStep.ChooseUser -> UserStep(current, guided, viewModel)
				is SignInStep.Password -> PasswordStep(current, guided, viewModel)
				is SignInStep.QuickConnect -> QuickConnectStep(current, guided, viewModel)
			}
			// Adding a user from Settings: back to the user already signed in
			if (onCancel != null) TextButton(onClick = onCancel, modifier = Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.accounts_cancel_add)) }
		}
	}
}

/** "Step 2 of 4" above a heading, on the guided first run. */
@Composable
private fun StepLabel(guided: Boolean, step: Int) {
	if (!guided) return
	Text(
		stringResource(R.string.first_run_step, step, FirstRunSetup.STEP_COUNT),
		style = MaterialTheme.typography.labelLarge,
		fontWeight = FontWeight.SemiBold,
		color = LumaFinColors.Accent,
	)
	Spacer(Modifier.height(4.dp))
}

@Composable
private fun Heading(text: String, detail: String? = null) {
	Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
	if (detail != null) {
		Spacer(Modifier.height(8.dp))
		Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
	}
	Spacer(Modifier.height(24.dp))
}

@Composable
private fun ServerStep(step: SignInStep.ChooseServer, discovery: Discovery, guided: Boolean, adding: Boolean, viewModel: SignInViewModel) {
	var address by rememberSaveable(step.address) { mutableStateOf(step.address) }
	StepLabel(guided, FirstRunSetup.STEP_SERVER)
	Heading(
		stringResource(when { guided -> R.string.first_run_find_title; adding -> R.string.accounts_add_title; else -> R.string.signin_welcome }),
		stringResource(R.string.first_run_find_caption),
	)

	// Servers that answered a search of this network, filling in as they're found
	Text(
		stringResource(R.string.first_run_on_network).uppercase(),
		style = MaterialTheme.typography.labelMedium,
		fontWeight = FontWeight.SemiBold,
		color = MaterialTheme.colorScheme.onSurfaceVariant,
		modifier = Modifier.fillMaxWidth(),
	)
	Spacer(Modifier.height(8.dp))
	discovery.servers.forEach { server ->
		Row(
			Modifier.padding(bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LumaFinColors.Surface)
				.clickable(enabled = !step.busy) { viewModel.connect(server.url) }.padding(horizontal = 16.dp, vertical = 12.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Column(Modifier.weight(1f)) {
				Text(server.name, style = MaterialTheme.typography.titleSmall)
				Text(server.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
			}
		}
	}
	when {
		discovery.searching -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
			CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
			Text(stringResource(R.string.first_run_searching), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
		}
		discovery.servers.isEmpty() -> Column(Modifier.fillMaxWidth()) {
			Text(stringResource(R.string.first_run_none_found), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
			TextButton(onClick = viewModel::discover, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.first_run_search_again)) }
		}
	}
	Spacer(Modifier.height(20.dp))

	OutlinedTextField(
		value = address,
		onValueChange = { address = it },
		label = { Text(stringResource(R.string.signin_server_address)) },
		supportingText = { if (step.failure == null) Text(stringResource(R.string.first_run_address_caption)) },
		isError = step.failure != null,
		singleLine = true,
		enabled = !step.busy,
		keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
		keyboardActions = KeyboardActions(onGo = { viewModel.connect(address) }),
		modifier = Modifier.fillMaxWidth(),
	)
	// What went wrong and what to try, in plain words
	step.failure?.let { failure ->
		Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
			Text(stringResource(failure.title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
			Text(stringResource(failure.message), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
	}
	Spacer(Modifier.height(16.dp))
	Button(onClick = { viewModel.connect(address) }, enabled = !step.busy && address.isNotBlank(), modifier = Modifier.fillMaxWidth().height(48.dp)) {
		if (step.busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
		else Text(stringResource(R.string.signin_connect))
	}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserStep(step: SignInStep.ChooseUser, guided: Boolean, viewModel: SignInViewModel) {
	StepLabel(guided, FirstRunSetup.STEP_USER)
	Heading(stringResource(R.string.signin_who), step.server.name)
	FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(20.dp)) {
		step.users.forEach { user -> UserTile(user.name.orEmpty()) { viewModel.chooseUser(step.server, user) } }
		UserTile(stringResource(R.string.signin_other_user), initials = "+") { viewModel.chooseUser(step.server, null) }
	}
	Spacer(Modifier.height(28.dp))
	TextButton(onClick = viewModel::back) { Text(stringResource(R.string.signin_change_server)) }
}

@Composable
private fun UserTile(name: String, initials: String = name.take(1).uppercase(), onClick: () -> Unit) {
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		modifier = Modifier.width(88.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
	) {
		Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp).clip(CircleShape).background(LumaFinColors.Raised)) {
			Text(initials, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = LumaFinColors.Accent)
		}
		Spacer(Modifier.height(8.dp))
		Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
	}
}

@Composable
private fun PasswordStep(step: SignInStep.Password, guided: Boolean, viewModel: SignInViewModel) {
	var username by rememberSaveable(step.server.url) { mutableStateOf(step.username) }
	var password by rememberSaveable(step.server.url, step.username) { mutableStateOf("") }
	StepLabel(guided, FirstRunSetup.STEP_SIGN_IN)
	Heading(if (step.fixedUser) step.username else stringResource(R.string.signin_sign_in), step.server.name)
	if (!step.fixedUser) {
		OutlinedTextField(
			value = username,
			onValueChange = { username = it },
			label = { Text(stringResource(R.string.signin_username)) },
			singleLine = true,
			enabled = !step.busy,
			keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
			modifier = Modifier.fillMaxWidth(),
		)
		Spacer(Modifier.height(12.dp))
	}
	OutlinedTextField(
		value = password,
		onValueChange = { password = it },
		label = { Text(stringResource(R.string.signin_password)) },
		supportingText = if (step.failed) ({ Text(stringResource(R.string.signin_failed)) }) else null,
		isError = step.failed,
		singleLine = true,
		enabled = !step.busy,
		visualTransformation = PasswordVisualTransformation(),
		keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
		keyboardActions = KeyboardActions(onDone = { viewModel.signIn(step.server, username, password) }),
		modifier = Modifier.fillMaxWidth(),
	)
	Spacer(Modifier.height(16.dp))
	Button(
		onClick = { viewModel.signIn(step.server, username, password) },
		enabled = !step.busy && username.isNotBlank(),
		modifier = Modifier.fillMaxWidth().height(48.dp),
	) {
		if (step.busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
		else Text(stringResource(R.string.signin_sign_in))
	}
	OutlinedButton(
		onClick = { viewModel.startQuickConnect(step.server, step.username.takeIf { step.fixedUser }) },
		modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp),
	) {
		Text(stringResource(R.string.signin_quick_connect))
	}
	TextButton(onClick = viewModel::back) { Text(stringResource(R.string.back)) }
}

@Composable
private fun QuickConnectStep(step: SignInStep.QuickConnect, guided: Boolean, viewModel: SignInViewModel) {
	StepLabel(guided, FirstRunSetup.STEP_SIGN_IN)
	Heading(
		stringResource(R.string.signin_sign_in),
		step.username?.let { stringResource(R.string.first_run_sign_in_as, it, step.server.name) }
			?: stringResource(R.string.first_run_sign_in_to, step.server.name),
	)
	Column(
		Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LumaFinColors.Surface).padding(20.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(stringResource(R.string.first_run_qc_code_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
		Spacer(Modifier.height(8.dp))
		if (step.code == null) CircularProgressIndicator(modifier = Modifier.padding(8.dp))
		else Text(step.code, fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp, color = LumaFinColors.Accent)
		Spacer(Modifier.height(12.dp))
		Text(stringResource(R.string.first_run_qc_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
		if (step.code != null) Text(
			stringResource(R.string.signin_quick_connect_waiting),
			style = MaterialTheme.typography.bodyMedium,
			modifier = Modifier.padding(top = 8.dp),
		)
	}
	Spacer(Modifier.height(16.dp))
	Button(onClick = { viewModel.usePassword(step.server, step.username) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
		Text(stringResource(R.string.first_run_use_password))
	}
	TextButton(onClick = viewModel::back) { Text(stringResource(R.string.back)) }
}