package com.example.debugtoggles.shizuku

import com.example.debugtoggles.IShellService
import kotlin.system.exitProcess

/**
 * Shizuku の UserService として shell 権限のプロセスで動く。
 * `settings put` など adb shell 相当のコマンドを実行する。
 */
class ShellService : IShellService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(command: String?): String {
        val process = ProcessBuilder("sh", "-c", command.orEmpty())
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        return if (exitCode == 0) output else "exit=$exitCode\n$output"
    }
}
