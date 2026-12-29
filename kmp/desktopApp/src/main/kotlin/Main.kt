import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.ibfavas.habitisle.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.imageio.ImageIO

fun main() = application {
    val icon = remember {
        val resource = requireNotNull(DesktopFiles::class.java.getResource("/habitisle-app-icon-512.png"))
        BitmapPainter(ImageIO.read(resource).toComposeImageBitmap())
    }
    Window(onCloseRequest = ::exitApplication, title = "HabitIsle", icon = icon,
        state = rememberWindowState(width = 412.dp, height = 915.dp)) {
        val storage = remember {
            val config = System.getenv("XDG_CONFIG_HOME")?.takeIf(String::isNotBlank)
                ?: File(System.getProperty("user.home"), ".config").path
            fileStorage(File(config, "habitisle").path)
        }
        App(storage, remember { DesktopFiles(window) })
    }
}

private class DesktopFiles(private val owner: Frame) : FileActions {
    // Dispatch after Compose finishes handling the click. FileDialog starts a nested AWT event loop.
    private suspend fun pick(title: String, name: String? = null): File? = withContext(Dispatchers.Swing) {
        val dialog = FileDialog(owner, title, if (name == null) FileDialog.LOAD else FileDialog.SAVE)
        try {
            dialog.file = name
            dialog.isVisible = true
            dialog.file?.let { File(dialog.directory, it) }
        } finally {
            dialog.dispose()
        }
    }

    override suspend fun openBackup(): String? {
        val file = pick("Open HabitIsle backup") ?: return null
        return withContext(Dispatchers.IO) {
            require(file.length() <= 16 * 1024 * 1024)
            file.readText()
        }
    }

    override suspend fun saveBackup(json: String): Boolean {
        val file = pick("Export backup", "HabitIsle.json") ?: return false
        withContext(Dispatchers.IO) { file.writeText(json) }
        return true
    }

    override suspend fun saveCard(image: ImageBitmap, share: Boolean): Boolean {
        val file = pick(if (share) "Save a copy to share" else "Save PNG", "HabitIsle.png") ?: return false
        withContext(Dispatchers.IO) { check(ImageIO.write(image.toAwtImage(), "png", file)) }
        return true
    }
}
