package com.kio.corvyn.util

import java.util.concurrent.TimeUnit

data class ShellExecResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val isSuccess: Boolean get() = exitCode == 0
}

object RootShell {

    fun isRootAvailable(): Boolean {
        val res = exec("id")
        return res.isSuccess && res.stdout.contains("uid=0")
    }

    fun exec(vararg commands: String, timeoutSeconds: Long = 15): ShellExecResult {
        return runCatching {
            val process = ProcessBuilder("su")
                .redirectErrorStream(false)
                .start()
            process.outputStream.bufferedWriter().use { writer ->
                for (cmd in commands) {
                    writer.write(cmd)
                    writer.newLine()
                }
                writer.write("exit")
                writer.newLine()
                writer.flush()
            }
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return ShellExecResult(-1, "", "Command timed out")
            }
            val out = process.inputStream.bufferedReader().readText()
            val err = process.errorStream.bufferedReader().readText()
            ShellExecResult(process.exitValue(), out, err)
        }.getOrElse {
            ShellExecResult(-1, "", it.message ?: "su failed")
        }
    }

    fun quoteArg(arg: String): String {
        return "'" + arg.replace("'", "'\"'\"'") + "'"
    }
}
