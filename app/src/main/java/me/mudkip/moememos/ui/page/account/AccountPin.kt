package me.mudkip.moememos.ui.page.account

import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationResult
import androidx.biometric.AuthenticationResultCallback
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.mudkip.moememos.R
import me.mudkip.moememos.data.local.ACCOUNT_PIN_GRACE_SECONDS
import me.mudkip.moememos.data.local.ACCOUNT_PIN_LENGTH
import me.mudkip.moememos.data.local.AccountPinStore
import me.mudkip.moememos.data.local.PinCheck
import me.mudkip.moememos.data.local.isValidAccountPin
import me.mudkip.moememos.data.model.Account
import me.mudkip.moememos.ui.page.settings.SettingItem
import me.mudkip.moememos.ui.page.settings.SettingSwitchItem
import me.mudkip.moememos.ui.security.AccountPinSession
import me.mudkip.moememos.ui.security.AccountPinUnlocks
import me.mudkip.moememos.ui.security.AppLockAuthenticator

/** Asks for an account's PIN before switching to it. */
class AccountPinGate internal constructor(
    private val store: AccountPinStore,
    private val unlocks: AccountPinUnlocks,
) {
    internal class Request(val accountKey: String) {
        val result = CompletableDeferred<Boolean>()
    }

    internal var request by mutableStateOf<Request?>(null)
        private set

    /** Returns true at once if the account has no PIN, and false if the user cancels. */
    suspend fun confirm(accountKey: String): Boolean {
        if (!store.hasPin(accountKey)) return true
        request?.result?.complete(false)
        val current = Request(accountKey)
        request = current
        try {
            // The account is about to be opened; do not ask again there.
            return current.result.await().also { if (it) unlocks.unlock(accountKey) }
        } finally {
            if (request === current) request = null
        }
    }

    /** Signing out of the current account switches to the first one left, which may have a PIN. */
    suspend fun confirmSignOut(accountKey: String, currentKey: String?, accounts: List<Account>): Boolean {
        if (accountKey != currentKey) return true
        val next = accounts.map { it.accountKey() }.firstOrNull { it != accountKey } ?: return true
        return confirm(next)
    }

    fun forget(accountKey: String) = store.removePin(accountKey)
}

@Composable
fun rememberAccountPinGate(): AccountPinGate {
    val context = LocalContext.current
    val store = remember(context) { AccountPinStore(context) }
    val gate = remember(store) { AccountPinGate(store, AccountPinSession.get(context)) }
    gate.request?.let { request ->
        EnterPinDialog(
            store = store,
            accountKey = request.accountKey,
            onResult = { request.result.complete(it) }
        )
    }
    return gate
}

/** Switch on the account page that sets or removes the account's PIN. */
@Composable
fun AccountPinOption(accountKey: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { AccountPinStore(context) }
    val unlocks = remember(context) { AccountPinSession.get(context) }
    val gate = rememberAccountPinGate()
    var graceSeconds by remember(accountKey) { mutableIntStateOf(store.graceSeconds(accountKey)) }
    var enabled by remember(accountKey) { mutableStateOf(store.hasPin(accountKey)) }
    var showSetDialog by remember { mutableStateOf(false) }

    // The current account's PIN covers the whole app, so without a screen lock to recover with, a
    // forgotten PIN would shut its memos away for good.
    val canRecover = remember(context) { AppLockAuthenticator.canAuthenticate(context) }

    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        SettingSwitchItem(
            icon = Icons.Outlined.Pin,
            text = stringResource(R.string.account_pin),
            subtitle = stringResource(
                if (canRecover) R.string.account_pin_summary else R.string.account_pin_needs_screen_lock
            ),
            checked = enabled,
            enabled = enabled || canRecover,
            onCheckedChange = { checked ->
                if (checked) {
                    showSetDialog = true
                } else {
                    scope.launch {
                        if (gate.confirm(accountKey)) store.removePin(accountKey)
                        enabled = store.hasPin(accountKey)
                    }
                }
            }
        )
        if (enabled) {
            GraceTimeItem(graceSeconds) { seconds ->
                scope.launch {
                    if (accountKey in unlocks || gate.confirm(accountKey)) {
                        store.setGraceSeconds(accountKey, seconds)
                        graceSeconds = seconds
                    }
                }
            }
        }
    }

    if (showSetDialog) {
        SetPinDialog(
            onConfirm = { pin ->
                showSetDialog = false
                scope.launch {
                    // First, or setting the current account's PIN would lock the app at once.
                    unlocks.unlock(accountKey)
                    store.setPin(accountKey, pin)
                    graceSeconds = store.graceSeconds(accountKey)
                    enabled = true
                }
            },
            onDismiss = { showSetDialog = false }
        )
    }
}

@Composable
private fun GraceTimeItem(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    SettingItem(
        icon = Icons.Outlined.Timer,
        text = stringResource(R.string.account_pin_grace),
        subtitle = stringResource(R.string.account_pin_grace_summary),
        trailingIcon = {
            Box {
                Text(stringResource(R.string.account_pin_grace_seconds, selected))
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    ACCOUNT_PIN_GRACE_SECONDS.forEach { seconds ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.account_pin_grace_seconds, seconds)) },
                            onClick = {
                                expanded = false
                                onSelect(seconds)
                            }
                        )
                    }
                }
            }
        },
        onClick = { expanded = true }
    )
}

@Composable
internal fun EnterPinDialog(
    store: AccountPinStore,
    accountKey: String,
    dismissOnClickOutside: Boolean = true,
    onResult: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    var lockedMillis by remember { mutableLongStateOf(0L) }
    val canUseScreenLock = remember(context) { AppLockAuthenticator.canAuthenticate(context) }
    val recoveryTitle = stringResource(R.string.account_pin_forgot)

    val recoveryLauncher = rememberAuthenticationLauncher(
        resultCallback = object : AuthenticationResultCallback {
            override fun onAuthResult(result: AuthenticationResult) {
                if (result is AuthenticationResult.Success) {
                    store.removePin(accountKey)
                    onResult(true)
                }
            }
        }
    )

    LaunchedEffect(lockedMillis) {
        if (lockedMillis > 0) {
            val step = minOf(lockedMillis, 1000L)
            delay(step)
            lockedMillis -= step
        }
    }

    PinDialog(
        title = stringResource(R.string.account_pin_enter),
        pin = pin,
        enabled = !checking && lockedMillis == 0L,
        error = when {
            lockedMillis > 0 -> stringResource(R.string.account_pin_locked, (lockedMillis + 999) / 1000)
            wrong -> stringResource(R.string.account_pin_wrong)
            else -> null
        },
        onPinChange = { entered ->
            pin = entered
            wrong = false
            if (isValidAccountPin(entered)) {
                checking = true
                scope.launch {
                    when (val check = store.check(accountKey, entered)) {
                        PinCheck.Correct -> onResult(true)
                        PinCheck.Wrong -> wrong = true
                        is PinCheck.Locked -> lockedMillis = check.remainingMillis
                    }
                    pin = ""
                    checking = false
                }
            }
        },
        onDismiss = { onResult(false) },
        dismissOnClickOutside = dismissOnClickOutside,
        extraButton = if (canUseScreenLock) {
            {
                TextButton(onClick = {
                    recoveryLauncher.launch(
                        AuthenticationRequest.biometricRequest(
                            title = recoveryTitle,
                            AuthenticationRequest.Biometric.Fallback.DeviceCredential,
                        ) {
                            setSubtitle(context.getString(R.string.account_pin_forgot_summary))
                            setMinStrength(AuthenticationRequest.Biometric.Strength.Class2)
                        }
                    )
                }) { Text(recoveryTitle) }
            }
        } else {
            null
        }
    )
}

@Composable
private fun SetPinDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }

    PinDialog(
        title = stringResource(if (first == null) R.string.account_pin_new else R.string.account_pin_repeat),
        pin = pin,
        error = if (mismatch) stringResource(R.string.account_pin_mismatch) else null,
        onPinChange = { entered ->
            pin = entered
            mismatch = false
            if (isValidAccountPin(entered)) {
                when (first) {
                    null -> first = entered
                    entered -> onConfirm(entered)
                    else -> {
                        first = null
                        mismatch = true
                    }
                }
                pin = ""
            }
        },
        onDismiss = onDismiss
    )
}

/** Reports each edit; the PIN is complete at [ACCOUNT_PIN_LENGTH] digits, without a button. */
@Composable
private fun PinDialog(
    title: String,
    pin: String,
    onPinChange: (String) -> Unit,
    onDismiss: () -> Unit,
    enabled: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    error: String? = null,
    extraButton: @Composable (() -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = dismissOnClickOutside),
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { value ->
                        val digits = value.filter { it in '0'..'9' }.take(ACCOUNT_PIN_LENGTH)
                        // Not disabled while checking, which would close the keyboard.
                        if (enabled && digits != pin) onPinChange(digits)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    label = { Text(stringResource(R.string.account_pin_digits)) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = { Text(error.orEmpty()) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                extraButton?.invoke()
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
