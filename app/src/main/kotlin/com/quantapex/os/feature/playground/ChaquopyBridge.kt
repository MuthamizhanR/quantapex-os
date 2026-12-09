package com.quantapex.os.feature.playground

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.util.concurrent.Executors

@Serializable
data class PythonExecResult(
    val ok: Boolean,
    val stdout: String = "",
    val stderr: String = "",
    val bytecode: String = "",
    val memory_report: String = "",
    val elapsed_ms: Double = 0.0,
    val peak_kb: Double = 0.0
)

@Serializable
data class AstAuditFinding(
    val ruleId: String,
    val severity: String,
    val line: Int,
    val title: String,
    val detail: String,
    val fixHint: String
)

@Serializable
data class AstAuditResponse(
    val ok: Boolean,
    val findings: List<AstAuditFinding> = emptyList()
)

/**
 * Thread-confined JNI bridge to native ARM64 CPython 3.12 + NumPy via Chaquopy.
 * All execution and workspace cleanup tasks are serialized on a single daemon thread
 * to prevent executor thread leaks and JNI race conditions.
 */
object ChaquopyBridge {
    private val pythonDispatcher: CoroutineDispatcher =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "QuantApex-CPython312").apply { isDaemon = true }
        }.asCoroutineDispatcher()

    private val pythonScope = CoroutineScope(SupervisorJob() + pythonDispatcher)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun ensureStarted(appContext: Context) {
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(appContext.applicationContext))
        }
    }

    suspend fun executePython(
        appContext: Context,
        sourceCode: String,
        mode: String = "run"
    ): PythonExecResult {
        val result = withTimeoutOrNull(8000L) {
            withContext(pythonDispatcher) {
                runCatching {
                    ensureStarted(appContext)
                    val py = Python.getInstance()
                    val runner = py.getModule("quantapex_runner")
                    val rawJson = runner.callAttr("execute_code", sourceCode, mode).toString()
                    json.decodeFromString<PythonExecResult>(rawJson)
                }.getOrElse { err ->
                    PythonExecResult(
                        ok = false,
                        stderr = "CPython Runtime Error: ${err.message}"
                    )
                }
            }
        }
        return result ?: PythonExecResult(
            ok = false,
            stderr = "Execution timed out (>8.0s guard). Avoid unbounded infinite loops."
        )
    }

    suspend fun loadPresetLab(appContext: Context, labKey: String): String =
        withContext(pythonDispatcher) {
            runCatching {
                ensureStarted(appContext)
                Python.getInstance()
                    .getModule("quantapex_runner")
                    .callAttr("get_preset_lab", labKey)
                    .toString()
            }.getOrElse {
                "import sys\nprint('CPython 3.12 Ready:', sys.version)"
            }
        }

    suspend fun auditStrategyAst(appContext: Context, code: String): List<AstAuditFinding> =
        withContext(pythonDispatcher) {
            runCatching {
                ensureStarted(appContext)
                val raw = Python.getInstance()
                    .getModule("quant_ast_auditor")
                    .callAttr("audit_python_strategy", code)
                    .toString()
                json.decodeFromString<AstAuditResponse>(raw).findings
            }.getOrElse {
                emptyList()
            }
        }

    fun releaseWorkspaceAsync(appContext: Context) {
        if (!Python.isStarted()) return
        pythonScope.launch {
            runCatching {
                ensureStarted(appContext)
                Python.getInstance().getModule("quantapex_runner").callAttr("reset_workspace")
            }
        }
    }
}
