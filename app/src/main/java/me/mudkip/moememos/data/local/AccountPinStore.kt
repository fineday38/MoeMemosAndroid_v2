package me.mudkip.moememos.data.local

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val ACCOUNT_PIN_LENGTH = 4

/** Seconds the app may be away before the current account's PIN is asked for again. */
val ACCOUNT_PIN_GRACE_SECONDS = listOf(0, 10, 30, 60, 300)
private const val DEFAULT_GRACE_SECONDS = 60
private const val GRACE_PREFIX = "grace:"
private const val FREE_ATTEMPTS = 5
private const val LOCK_MILLIS = 30_000L
private const val HASH_ITERATIONS = 100_000
private const val HASH_BITS = 256

fun isValidAccountPin(pin: String): Boolean = pin.length == ACCOUNT_PIN_LENGTH && pin.all { it in '0'..'9' }

/** A stored PIN: salted hash and the wrong attempts since it was last entered correctly. */
class AccountPinRecord private constructor(
    private val salt: ByteArray,
    private val hash: ByteArray,
    val failures: Int = 0,
    private val lockedUntil: Long = 0,
) {
    fun matches(pin: String): Boolean = MessageDigest.isEqual(hash, hash(pin, salt))

    /** From the fifth wrong attempt on, each one starts another wait. */
    fun afterFailure(now: Long): AccountPinRecord {
        val count = failures + 1
        return AccountPinRecord(salt, hash, count, if (count >= FREE_ATTEMPTS) now + LOCK_MILLIS else 0)
    }

    fun afterSuccess() = AccountPinRecord(salt, hash)

    /** Never longer than one wait, even if the clock was set back. */
    fun lockRemainingMillis(now: Long): Long = (lockedUntil - now).coerceIn(0, LOCK_MILLIS)

    fun encode(): String {
        val base64 = Base64.getEncoder()
        return listOf(base64.encodeToString(salt), base64.encodeToString(hash), failures, lockedUntil).joinToString(":")
    }

    companion object {
        fun create(pin: String): AccountPinRecord {
            require(isValidAccountPin(pin))
            val salt = ByteArray(16).also(SecureRandom()::nextBytes)
            return AccountPinRecord(salt, hash(pin, salt))
        }

        fun parse(encoded: String): AccountPinRecord? {
            val parts = encoded.split(':')
            if (parts.size != 4) return null
            return try {
                val base64 = Base64.getDecoder()
                AccountPinRecord(base64.decode(parts[0]), base64.decode(parts[1]), parts[2].toInt(), parts[3].toLong())
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun hash(pin: String, salt: ByteArray): ByteArray =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(PBEKeySpec(pin.toCharArray(), salt, HASH_ITERATIONS, HASH_BITS))
                .encoded
    }
}

sealed interface PinCheck {
    data object Correct : PinCheck
    data object Wrong : PinCheck
    data class Locked(val remainingMillis: Long) : PinCheck
}

/** PINs asked for when switching or returning to an account, by account key. */
class AccountPinStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences("account_pins", Context.MODE_PRIVATE)

    fun hasPin(accountKey: String): Boolean = preferences.contains(accountKey)

    suspend fun setPin(accountKey: String, pin: String) = withContext(Dispatchers.Default) {
        save(accountKey, AccountPinRecord.create(pin))
    }

    fun removePin(accountKey: String) = preferences.edit {
        remove(accountKey)
        remove(GRACE_PREFIX + accountKey)
    }

    fun graceSeconds(accountKey: String): Int =
        preferences.getInt(GRACE_PREFIX + accountKey, DEFAULT_GRACE_SECONDS)

    fun setGraceSeconds(accountKey: String, seconds: Int) =
        preferences.edit { putInt(GRACE_PREFIX + accountKey, seconds) }

    suspend fun check(accountKey: String, pin: String): PinCheck = withContext(Dispatchers.Default) {
        // Unreadable data stays locked rather than letting anyone in.
        val record = preferences.getString(accountKey, null)?.let(AccountPinRecord::parse)
            ?: return@withContext PinCheck.Wrong
        val now = System.currentTimeMillis()
        val wait = record.lockRemainingMillis(now)
        if (wait > 0) return@withContext PinCheck.Locked(wait)
        if (record.matches(pin)) {
            save(accountKey, record.afterSuccess())
            return@withContext PinCheck.Correct
        }
        val failed = record.afterFailure(now)
        save(accountKey, failed)
        failed.lockRemainingMillis(now).let { if (it > 0) PinCheck.Locked(it) else PinCheck.Wrong }
    }

    private fun save(accountKey: String, record: AccountPinRecord) =
        preferences.edit(commit = true) { putString(accountKey, record.encode()) }
}
