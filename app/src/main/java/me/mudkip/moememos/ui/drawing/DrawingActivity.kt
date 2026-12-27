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
import java.io.File

/**
 * Opens the drawing page, blank or with an existing image file to edit. Returns the PNG drawn, or
 * null if it was closed without saving. The existing file is not changed.
 */
class DrawMemo : ActivityResultContract<File?, Uri?>() {
    override fun createIntent(context: Context, input: File?) =
        Intent(context, DrawingActivity::class.java).putExtra(DrawingActivity.EXTRA_IMAGE_PATH, input?.path)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}

class DrawingActivity : ComponentActivity() {
    private val viewModel: DrawingViewModel by viewModels()

    companion object {
        const val EXTRA_IMAGE_PATH = "image_path"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent.getStringExtra(EXTRA_IMAGE_PATH)?.let { viewModel.load(File(it)) }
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
