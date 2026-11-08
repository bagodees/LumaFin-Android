package io.github.bagodees.lumafin.mobile.data

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import java.util.UUID

class PinLockTests : FunSpec({
	val storage = object : PinStorage {
		val values = mutableMapOf<String, String>()
		override fun get(key: String) = values[key]
		override fun put(key: String, value: String?) { if (value == null) values.remove(key) else values[key] = value }
	}
	var now = 1_000_000L
	val lock = PinLock(storage) { now }
	fun account(name: String, server: String = "https://jellyfin.example") = Session(server, "Home", UUID.nameUUIDFromBytes(name.toByteArray()), name, "token")
	val sam = account("Sam")
	beforeEach { storage.values.clear(); now = 1_000_000L }

	test("a PIN is kept as a salted hash, never the digits") {
		lock.setPin(sam, "4821")
		lock.hasPin(sam) shouldBe true
		storage.values.values.joinToString() shouldNotContain "4821"
		lock.check(sam, "4821") shouldBe PinCheck.Correct
		// The same PIN gets a different salt each time
		val first = storage.values.toMap()
		lock.setPin(sam, "4821")
		(storage.values == first) shouldBe false
	}

	test("PINs are per user and per server") {
		lock.setPin(sam, "1111")
		lock.hasPin(account("Alex")) shouldBe false
		lock.hasPin(account("Sam", server = "https://other.example")) shouldBe false
		lock.check(account("Alex"), "0000") shouldBe PinCheck.Correct
	}

	test("five wrong tries lock it for 30 seconds") {
		lock.setPin(sam, "1234")
		lock.check(sam, "0000") shouldBe PinCheck.Wrong(4)
		lock.check(sam, "0000") shouldBe PinCheck.Wrong(3)
		lock.check(sam, "0000") shouldBe PinCheck.Wrong(2)
		lock.check(sam, "0000") shouldBe PinCheck.Wrong(1)
		lock.check(sam, "0000") shouldBe PinCheck.Locked(now + 30_000)
		// Even the right PIN waits while locked
		lock.check(sam, "1234") shouldBe PinCheck.Locked(now + 30_000)
		lock.lockedFor(sam) shouldBe 30
		now += 30_000
		lock.lockedFor(sam) shouldBe 0
		lock.check(sam, "1234") shouldBe PinCheck.Correct
	}

	test("the right PIN starts the count again") {
		lock.setPin(sam, "1234")
		repeat(4) { lock.check(sam, "9999") }
		lock.check(sam, "1234") shouldBe PinCheck.Correct
		lock.check(sam, "9999") shouldBe PinCheck.Wrong(4)
	}

	test("removing a PIN clears it and its tries") {
		lock.setPin(sam, "1234")
		lock.check(sam, "0000")
		lock.removePin(sam)
		lock.hasPin(sam) shouldBe false
		storage.values.isEmpty() shouldBe true
	}

	test("only 4 digits make a PIN") {
		PinLock.isValidPin("1234") shouldBe true
		PinLock.isValidPin("123") shouldBe false
		PinLock.isValidPin("12a4") shouldBe false
		PinLock.isValidPin("12345") shouldBe false
	}

	test("a new sign-in replaces the account's older one") {
		val older = sam.copy(accessToken = "old")
		val alex = account("Alex")
		withAccount(listOf(older, alex), sam.copy(accessToken = "new")).map { it.userName to it.accessToken } shouldBe
			listOf("Alex" to "token", "Sam" to "new")
	}
})
