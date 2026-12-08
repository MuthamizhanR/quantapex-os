package com.quantapex.os.core.prompt

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Generates Anti-Black-Box, invariant-checked Antigravity Engineering Prompts
 * pairing theoretical concepts, X-Ray code findings, and arXiv/Jane Street research
 * directly with bare-metal implementation specs.
 */
object AntigravitySpecGenerator {

    fun copyToClipboard(context: Context, label: String, prompt: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, prompt))
        Toast.makeText(context, "Copied $label to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareToAntigravity(context: Context, title: String, prompt: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, prompt)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Send Spec to Antigravity"))
    }

    fun buildCodeXRayFixPrompt(
        originalCode: String,
        findingsSummary: List<String>
    ): String = buildString {
        appendLine("# Antigravity Institutional Quant Refactor & De-Biasing Spec")
        appendLine()
        appendLine("## Context")
        appendLine("Audit and refactor the Python trading strategy below to eliminate every quant bug flagged by QuantApex OS X-Ray.")
        appendLine()
        appendLine("## Detected Quant Bugs to Eliminate")
        if (findingsSummary.isEmpty()) {
            appendLine("- Verify strict causal signal alignment, transaction cost deduction, and NumPy vectorization.")
        } else {
            findingsSummary.forEach { appendLine("- $it") }
        }
        appendLine()
        appendLine("## Mandatory Invariants & Constraints")
        appendLine("1. **Strict Causality (Zero Lookahead):** Signals computed at bar `t` close must execute at bar `t+1` open/VWAP using `.shift(1)`. Never use `.shift(-k)`, `.bfill()`, or `center=True`.")
        appendLine("2. **Zero Temporal Leakage:** Fit all scalers/estimators strictly inside walk-forward or Purged + Embargoed TimeSeriesSplit folds (`shuffle=False`).")
        appendLine("3. **Realistic Microstructure Friction:** Deduct explicit turnover fees (`bps`) + half-spread + square-root market impact from net returns.")
        appendLine("4. **Bare-Metal Vectorization:** Replace all `.iterrows()` / `.apply(axis=1)` / loop `pd.concat` calls with contiguous `float64` NumPy array operations.")
        appendLine("5. **Verification Suite:** Include deterministic `pytest` unit tests proving altering future bars `t+1..T` changes signal at bar `t` by `0.0`.")
        appendLine()
        appendLine("## Strategy Code Under Audit")
        appendLine("```python")
        appendLine(originalCode.trim())
        appendLine("```")
    }

    fun buildPaperToCodePrompt(
        source: String,
        title: String,
        authorsOrRepo: String,
        digest: String,
        url: String
    ): String = buildString {
        appendLine("# Antigravity Paper-to-Code Implementation Blueprint")
        appendLine()
        appendLine("- **Source:** $source ($authorsOrRepo)")
        appendLine("- **Title:** $title")
        appendLine("- **Reference:** $url")
        appendLine()
        appendLine("## Abstract / Technical Digest")
        appendLine(digest.trim())
        appendLine()
        appendLine("## Required Bare-Metal Implementation")
        appendLine("1. Implement a self-contained, dependency-minimal Python 3.12 + NumPy module reproducing the core mathematical model / algorithm above.")
        appendLine("2. Document exact tensor/array shapes, time complexity per tick update, and numerical stability guards (log-domain / Cholesky jitter / integer ticks).")
        appendLine("3. Include a synthetic regime-switching market generator and an out-of-sample backtest harness reporting Sharpe, Sortino, Max Drawdown, turnover bps cost, and Deflated Sharpe Ratio.")
        appendLine("4. Add unit tests verifying zero lookahead leakage and edge-case numerical stability.")
    }
}
