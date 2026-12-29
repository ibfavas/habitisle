package com.ibfavas.habitisle

import android.Manifest
import android.app.NotificationManager
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

const val EXTRA_GOAL_ID = "com.ibfavas.habitisle.GOAL_ID"
const val EXTRA_OPEN_CHECKIN = "com.ibfavas.habitisle.OPEN_CHECKIN"

class MainActivity : ComponentActivity(), FileActions, ReminderScheduler {
    private var checkIn by mutableStateOf<CheckInRequest?>(null)
    private var resumed by mutableStateOf(false)
    private var previous: Goals? = null
    private var permission: CompletableDeferred<Boolean>? = null
    private val notifications = registerForActivityResult(RequestPermission()) { permission?.complete(it) }
    private var result: CompletableDeferred<Uri?>? = null
    private val open = registerForActivityResult(OpenDocument()) { result?.complete(it) }
    private val backup = registerForActivityResult(CreateDocument("application/json")) { result?.complete(it) }
    private val imageDocument = registerForActivityResult(CreateDocument("image/png")) { result?.complete(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readCheckIn(intent)
        val storage = fileStorage(filesDir.absolutePath)
        setContent {
            App(storage, this@MainActivity, isDebugBuild = BuildConfig.DEBUG, reminders = this@MainActivity,
                hostActive = resumed, checkIn = checkIn, onCheckInHandled = { checkIn = null })
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readCheckIn(intent)
    }

    private fun readCheckIn(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_OPEN_CHECKIN, false)) {
            checkIn = intent.getStringExtra(EXTRA_GOAL_ID)?.let(::CheckInRequest)
        }
    }

    override fun sync(goals: Goals) {
        val removed = previous?.worlds.orEmpty().map { it.id }.toSet() - goals.worlds.map { it.id }.toSet()
        previous = goals
        applicationContext.calendarChanged(removed)
    }

    override fun notificationsAllowed(): Boolean {
        val manager = getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(REMINDER_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)
    }

    override suspend fun requestPermission(): Boolean {
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) return notificationsAllowed()
        val pending = CompletableDeferred<Boolean>()
        permission = pending
        return try {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            pending.await() && notificationsAllowed()
        } finally {
            permission = null
        }
    }

    override fun openNotificationSettings() {
        val settings = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        startActivity(settings)
    }

    private suspend fun pick(launch: () -> Unit): Uri? {
        val pending = CompletableDeferred<Uri?>()
        result = pending
        return try {
            launch()
            pending.await()
        } finally {
            result = null
        }
    }

    override suspend fun openBackup(): String? {
        val uri = pick { open.launch(arrayOf("application/json", "text/plain")) } ?: return null
        return withContext(Dispatchers.IO) {
            checkNotNull(contentResolver.openInputStream(uri)).bufferedReader().use { reader ->
                val buffer = CharArray(8192)
                buildString {
                    while (true) {
                        val n = reader.read(buffer)
                        if (n < 0) break
                        require(length + n <= 16 * 1024 * 1024)
                        appendRange(buffer, 0, n)
                    }
                }
            }
        }
    }

    override suspend fun saveBackup(json: String): Boolean {
        val uri = pick { backup.launch("habitisle-backup-${today()}.json") } ?: return false
        withContext(Dispatchers.IO) {
            checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(json.encodeToByteArray()) }
        }
        return true
    }

    override val imageSavedMessage get() =
        if (Build.VERSION.SDK_INT >= 29) "Saved to Pictures/HabitIsle" else "Image saved."

    override suspend fun saveCard(image: ImageBitmap, share: Boolean): Boolean {
        fun write(stream: OutputStream) = stream.use {
            check(image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        if (!share) {
            val name = "HabitIsle-${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT < 29) {
                val uri = pick { imageDocument.launch(name) } ?: return false
                withContext(Dispatchers.IO) { write(checkNotNull(contentResolver.openOutputStream(uri, "wt"))) }
            } else withContext(Dispatchers.IO) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/HabitIsle")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = checkNotNull(contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
                try {
                    write(checkNotNull(contentResolver.openOutputStream(uri)))
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    check(contentResolver.update(uri, values, null, null) == 1)
                } catch (e: Exception) {
                    contentResolver.delete(uri, null, null)
                    throw e
                }
            }
            return true
        }
        val file = withContext(Dispatchers.IO) {
            val directory = File(cacheDir, "shared_cards").apply { mkdirs() }
            directory.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000 }
                ?.forEach { it.delete() }
            File.createTempFile("HabitIsle-", ".png", directory).also { write(it.outputStream()) }
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(contentResolver, "HabitIsle", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(send, "Share island").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        return false
    }
}
