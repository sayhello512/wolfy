package com.example

import android.content.Context
import com.example.data.BrowserStore
import com.example.engine.DownloadEngine
import com.example.engine.YtDlpEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WolfyAppContainer private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val browserStore = BrowserStore(appContext)
    val downloadEngine = DownloadEngine(appContext, browserStore)

    fun contextForYtDlp(): Context = appContext

    init {
        initScope.launch {
            com.example.engine.NewPipeEngine.warmUp(downloadEngine.httpClient)
            if (YtDlpEngine.ensureInitialized(appContext)) {
                maybeAutoUpdateYtDlp()
            }
        }
    }

    private suspend fun maybeAutoUpdateYtDlp() {
        val prefs = appContext.getSharedPreferences("wolfy_maintenance", Context.MODE_PRIVATE)
        val lastCheckMs = prefs.getLong("last_ytdlp_update_ms", 0L)
        val now = System.currentTimeMillis()
        val weekMs = 7L * 24L * 60L * 60L * 1000L
        if (now - lastCheckMs >= weekMs) {
            prefs.edit().putLong("last_ytdlp_update_ms", now).apply()
            runCatching {
                val res = YtDlpEngine.updateExtractor(appContext)
                android.util.Log.i("WolfyYtDlp", "Weekly auto-update: ${res.getOrElse { it.message }}")
            }
        }
    }

    companion object {
        @Volatile
        private var instance: WolfyAppContainer? = null

        fun get(context: Context): WolfyAppContainer {
            return instance ?: synchronized(this) {
                instance ?: WolfyAppContainer(context.applicationContext).also { instance = it }
            }
        }
    }
}
