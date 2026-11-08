package io.github.bagodees.lumafin.mobile.ui.accounts

import io.github.bagodees.lumafin.mobile.data.PinLock
import io.github.bagodees.lumafin.mobile.data.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Why the PIN pad is up (TV #98). */
enum class PinReason {
	/** Switching to a user with a PIN, from "Who's watching?" or Settings. */
	SWITCH,
	/** Opening the app straight into a user with a PIN. */
	START,
	/** Opening Settings > Sign-in and users, so nobody changes who signs in without the PIN. */
	SETTINGS,
	/** Changing or removing the PIN. */
	CHANGE,
}

data class PinRequest(val account: Session, val reason: PinReason, val onUnlocked: () -> Unit, val onCancel: () -> Unit)

/**
 * Asks for a user's PIN before what [PinReason] covers, and only when that user has one: switching to a
 * user without a PIN, or coming back to the app from the background, never asks.
 */
class AccountLock(private val pins: PinLock) {
	private val _request = MutableStateFlow<PinRequest?>(null)
	/** The PIN pad to show over everything, if any. */
	val request: StateFlow<PinRequest?> = _request.asStateFlow()

	fun ask(account: Session, reason: PinReason, onCancel: () -> Unit = {}, onUnlocked: () -> Unit) {
		if (!pins.hasPin(account)) return onUnlocked()
		_request.value = PinRequest(account, reason, onUnlocked, onCancel)
	}

	fun unlocked() {
		val request = _request.value ?: return
		_request.value = null
		request.onUnlocked()
	}

	fun cancel() {
		val request = _request.value ?: return
		_request.value = null
		request.onCancel()
	}
}
