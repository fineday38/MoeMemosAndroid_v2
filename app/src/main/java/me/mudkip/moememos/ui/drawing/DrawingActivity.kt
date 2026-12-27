package me.mudkip.moememos.ui.drawing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.viewModels
import me.mudkip.moememos.ui.security.AppLockGate
import me.mudkip.moememos.ui.theme.MoeMemosTheme
import me.mudkip.moememos.util.AppLanguage

/** Opens the drawing page. Returns the PNG drawn, or null if it was closed without saving. */
class DrawMemo : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) = Intent(context, DrawingActivity::class.java)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}

class DrawingActivity : ComponentActivity() {
    private val viewModel: DrawingViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MoeMemosTheme {
                AppLockGate {
                    DrawingPage(
                        viewModel = viewModel,
                        onSaved = { uri ->
                            setResult(RESULT_OK, Intent().setData(uri))
                            finish()
                        },
                        onClose = ::finish
                    )
                }
            }
        }
    }
}
