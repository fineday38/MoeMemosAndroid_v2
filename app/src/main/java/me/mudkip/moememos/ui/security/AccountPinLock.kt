package me.mudkip.moememos.ui.security

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import me.mudkip.moememos.data.local.AccountPinStore
import me.mudkip.moememos.ui.page.account.EnterPinDialog
import me.mudkip.moememos.ui.theme.MoeMemosTheme

/** Accounts whose PIN was entered, until the app has been away for longer than their grace time. */
class AccountPinUnlocks(private val graceMillis: (String) -> Long) {
    private var unlocked by mutableStateOf(emptySet<String>())
    private var leftAt: Long? = null

    operator fun contains(accountKey: String) = accountKey in unlocked

    fun unlock(accountKey: String) {
        unlocked = unlocked + accountKey
    }

    fun onLeave(now: Long) {
        leftAt = now
    }

    fun onReturn(now: Long) {
        val away = now - (leftAt ?: return)
        leftAt = null
        unlocked = unlocked.filterTo(mutableSetOf()) { away < graceMillis(it) }
    }
}

/** Lives as long as the process, so a restarted app asks for the PIN again. */
object AccountPinSession {
    private var instance: AccountPinUnlocks? = null

    /** Call on the main thread. */
    fun get(context: Context): AccountPinUnlocks = instance ?: run {
        val store = AccountPinStore(context)
        AccountPinUnlocks(graceMillis = { store.graceSeconds(it) * 1000L }).also { unlocks ->
            instance = unlocks
            ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    // The app lock's own prompt may cover the app; that is not leaving it.
                    if (!AppLockSession.isAuthenticating) unlocks.onLeave(SystemClock.elapsedRealtime())
                }

                override fun onStart(owner: LifecycleOwner) = unlocks.onReturn(SystemClock.elapsedRealtime())
            })
        }
    }
}

/**
 * Covers [content] while the current account's PIN is needed. The content stays composed, so an
 * unsaved memo and a photo or drawing being returned to it are kept.
 */
@Composable
fun AccountPinLock(accountKey: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { AccountPinStore(context) }
    val unlocks = remember(context) { AccountPinSession.get(context) }

    content()

    if (accountKey in unlocks || !store.hasPin(accountKey)) return
    MoeMemosTheme {
        // A window of its own, to be above any dialog or menu the content has open.
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            )
        ) {
            Surface(Modifier.fillMaxSize()) {}
        }
        EnterPinDialog(
            store = store,
            accountKey = accountKey,
            dismissOnClickOutside = false,
            onResult = { correct ->
                if (correct) unlocks.unlock(accountKey) else context.findActivity()?.moveTaskToBack(true)
            }
        )
    }
}
