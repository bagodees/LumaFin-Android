package io.github.bagodees.lumafin.mobile.ui.accounts

import io.github.bagodees.lumafin.mobile.data.PinLock
import io.github.bagodees.lumafin.mobile.data.PinStorage
import io.github.bagodees.lumafin.mobile.data.Session
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.UUID

class AccountLockTests : FunSpec({
	val storage = object : PinStorage {
		val values = mutableMapOf<String, String>()
		override fun get(key: String) = values[key]
		override fun put(key: String, value: String?) { if (value == null) values.remove(key) else values[key] = value }
	}
	val pins = PinLock(storage)
	fun account(name: String) = Session("https://jellyfin.example", "Home", UUID.nameUUIDFromBytes(name.toByteArray()), name, "token")
	beforeEach { storage.values.clear() }

	test("a user without a PIN goes straight through") {
		val lock = AccountLock(pins)
		var switched = false
		lock.ask(account("Alex"), PinReason.SWITCH) { switched = true }
		switched shouldBe true
		lock.request.value shouldBe null
	}

	test("a user with a PIN waits for it, and Cancel goes nowhere") {
		val lock = AccountLock(pins)
		val sam = account("Sam")
		pins.setPin(sam, "2468")
		var switched = false
		var cancelled = false
		lock.ask(sam, PinReason.START, onCancel = { cancelled = true }) { switched = true }
		switched shouldBe false
		lock.request.value?.account shouldBe sam
		lock.cancel()
		cancelled shouldBe true
		switched shouldBe false
		lock.ask(sam, PinReason.SWITCH) { switched = true }
		lock.unlocked()
		switched shouldBe true
		lock.request.value shouldBe null
	}
})
