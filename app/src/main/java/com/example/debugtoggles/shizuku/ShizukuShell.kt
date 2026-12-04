package com.example.debugtoggles.shizuku

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.example.debugtoggles.BuildConfig
import com.example.debugtoggles.IShellService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

object ShizukuShell {

    enum class Status { NOT_RUNNING, NO_PERMISSION, READY }

    fun status(): Status = when {
        !Shizuku.pingBinder() || Shizuku.isPreV11() -> Status.NOT_RUNNING
        Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> Status.NO_PERMISSION
        else -> Status.READY
    }

    fun requestPermission(requestCode: Int = 1) {
        Shizuku.requestPermission(requestCode)
    }

    /** コマンドを shell 権限で実行する。出力を返す。 */
    suspend fun exec(command: String): Result<String> = runCatching {
        if (!awaitBinder()) error("Shizuku が起動していません")
        if (status() != Status.READY) error("Shizuku の権限がありません（アプリを開いて許可してください）")
        val service = obtainService()
        withContext(Dispatchers.IO) { service.exec(command).orEmpty() }
    }

    // --- 以下 UserService 接続まわり ---

    private val mutex = Mutex()

    @Volatile
    private var service: IShellService? = null
    private var connecting: CompletableDeferred<IShellService>? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, ShellService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder == null || !binder.pingBinder()) return
            val s = IShellService.Stub.asInterface(binder)
            service = s
            connecting?.complete(s)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    private suspend fun obtainService(): IShellService = mutex.withLock {
        service?.takeIf { it.asBinder().pingBinder() }?.let { return@withLock it }

        val deferred = CompletableDeferred<IShellService>()
        connecting = deferred
        try {
            withContext(Dispatchers.Main) { Shizuku.bindUserService(userServiceArgs, connection) }
            withTimeout(5_000) { deferred.await() }
        } finally {
            connecting = null
        }
    }

    /** プロセス起動直後は Shizuku の Binder が届いていないことがあるので少し待つ */
    private suspend fun awaitBinder(timeoutMs: Long = 2_000): Boolean {
        if (Shizuku.pingBinder()) return true
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val listener = object : Shizuku.OnBinderReceivedListener {
                    override fun onBinderReceived() {
                        Shizuku.removeBinderReceivedListener(this)
                        if (cont.isActive) cont.resume(true)
                    }
                }
                Shizuku.addBinderReceivedListenerSticky(listener)
                cont.invokeOnCancellation { Shizuku.removeBinderReceivedListener(listener) }
            }
        } ?: false
    }
}
