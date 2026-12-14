package com.nutritrack.app.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nutritrack.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Contenuto di version.json pubblicato dalla CI nella release "latest". */
@Serializable
data class RemoteVersion(
    val versionCode: Int,
    val versionName: String,
    val releaseApk: String,
    val debugApk: String,
    val notes: String? = null,
)

/**
 * Aggiornamenti in-app: legge version.json dalla release GitHub "latest", scarica l'APK
 * nella cache, lo verifica (stesso package, versione più nuova) e avvia l'installer di sistema.
 */
class AppUpdater(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    val installedVersionCode: Long get() = versionCodeOf(context.packageManager.getPackageInfo(context.packageName, 0))
    val installedVersionName: String get() = BuildConfig.VERSION_NAME

    private fun versionCodeOf(p: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()

    private val dir: File get() = File(context.cacheDir, "updates").apply { mkdirs() }
    private fun apkFile(code: Int) = File(dir, "NutriTrack-$code.apk")

    /** Restituisce la versione remota se più nuova di quella installata, altrimenti null. */
    suspend fun check(): RemoteVersion? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$BASE_URL/version.json?t=${System.currentTimeMillis()}")
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code}")
            val remote = json.decodeFromString(RemoteVersion.serializer(), res.body!!.string())
            cleanup(keep = remote.versionCode)
            if (remote.versionCode > installedVersionCode) remote else null
        }
    }

    fun isDownloaded(v: RemoteVersion): Boolean = isValid(apkFile(v.versionCode), v.versionCode)

    /** Scarica l'APK della variante installata (debug o release), con avanzamento 0..1. */
    suspend fun download(v: RemoteVersion, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val target = apkFile(v.versionCode)
        if (isValid(target, v.versionCode)) return@withContext
        val part = File(dir, "NutriTrack-${v.versionCode}.part")
        val name = if (BuildConfig.DEBUG) v.debugApk else v.releaseApk
        val req = Request.Builder().url("$BASE_URL/$name?v=${v.versionCode}").build()
        try {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code}")
                val body = res.body ?: throw IllegalStateException("Risposta vuota")
                val total = body.contentLength()
                var read = 0L
                body.byteStream().use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            read += n
                            if (total > 0) onProgress(read.toFloat() / total)
                        }
                    }
                }
                if (total > 0 && read != total) throw IllegalStateException("Download incompleto")
            }
            if (!part.renameTo(target)) throw IllegalStateException("Salvataggio non riuscito")
            if (!isValid(target, v.versionCode)) {
                target.delete()
                throw IllegalStateException("APK non valido")
            }
        } finally {
            part.delete()
        }
    }

    private fun isValid(f: File, code: Int): Boolean {
        if (!f.exists() || f.length() == 0L) return false
        val info = context.packageManager.getPackageArchiveInfo(f.absolutePath, 0) ?: return false
        return info.packageName == context.packageName && versionCodeOf(info) == code.toLong() && code > installedVersionCode
    }

    private fun cleanup(keep: Int) {
        dir.listFiles()?.forEach { if (it.name != "NutriTrack-$keep.apk") it.delete() }
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Intent per l'installer di sistema; i dati dell'app restano (stessa firma). */
    fun installIntent(v: RemoteVersion): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile(v.versionCode))
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    companion object {
        const val BASE_URL = "https://github.com/SimracingDaRagionieri/nutrition-tracker/releases/download/latest"
    }
}
