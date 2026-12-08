"""
QuantApex OS — Anti-Black-Box Python AST Static Quant Code Auditor.
Audits AI-generated trading strategies for lookahead bias, temporal leakage,
missing transaction costs, float tick bugs, and O(N^2) Python loop anti-patterns.
"""
from __future__ import annotations

import ast
import json
from typing import Any


class _QuantAstVisitor(ast.NodeVisitor):
    def __init__(self, lines: list[str]) -> None:
        self.lines = lines
        self.findings: list[dict[str, Any]] = []
        self.loop_depth = 0
        self.has_cost_term = False
        self.has_backtest_signal = False
        self.has_grid_loop = False
        self.has_dsr_or_oos = False
        self.has_position_clip = False

    def _add(self, rule_id: str, severity: str, lineno: int, title: str, detail: str, fix_hint: str) -> None:
        key = (rule_id, lineno)
        if any((f["ruleId"], f["line"]) == key for f in self.findings):
            return
        self.findings.append(
            {
                "ruleId": rule_id,
                "severity": severity,
                "line": max(1, lineno),
                "title": title,
                "detail": detail,
                "fixHint": fix_hint,
            }
        )

    def visit_For(self, node: ast.For) -> Any:
        self.loop_depth += 1
        if self.loop_depth >= 2:
            self.has_grid_loop = True
        self.generic_visit(node)
        self.loop_depth -= 1

    def visit_While(self, node: ast.While) -> Any:
        self.loop_depth += 1
        self.generic_visit(node)
        self.loop_depth -= 1

    def visit_Name(self, node: ast.Name) -> Any:
        ident = node.id.lower()
        if any(tok in ident for tok in ("fee", "comm", "slippage", "cost", "bps", "spread")):
            self.has_cost_term = True
        if any(tok in ident for tok in ("signal", "position", "weight", "pnl", "strat_ret")):
            self.has_backtest_signal = True
        if any(tok in ident for tok in ("deflated", "dsr", "embargo", "purged", "oos")):
            self.has_dsr_or_oos = True
        if ident in ("clip", "clamp"):
            self.has_position_clip = True
        self.generic_visit(node)

    def visit_Compare(self, node: ast.Compare) -> Any:
        src_line = self.lines[node.lineno - 1] if 0 < node.lineno <= len(self.lines) else ""
        if any(isinstance(op, ast.Eq) for op in node.ops):
            lowered = src_line.lower()
            if any(p in lowered for p in ("price", "limit", "vwap", "bid", "ask")):
                self._add(
                    "FLOAT_PRICE_EQUALITY",
                    "WARNING",
                    node.lineno,
                    "IEEE-754 Float Equality on Price",
                    "Comparing floating-point prices with `==` silently misses fills due to binary rounding (0.1 + 0.2 != 0.3).",
                    "Represent prices as integer ticks (`price_ticks: int`) or compare with `abs(p1 - p2) <= 1e-8` / directional `<=` / `>=`.",
                )
        self.generic_visit(node)

    def visit_Call(self, node: ast.Call) -> Any:
        func_name = ""
        if isinstance(node.func, ast.Attribute):
            func_name = node.func.attr
        elif isinstance(node.func, ast.Name):
            func_name = node.func.id

        # 1. Negative shift lookahead: .shift(-1)
        if func_name == "shift" and node.args:
            arg0 = node.args[0]
            is_neg = isinstance(arg0, ast.UnaryOp) and isinstance(arg0.op, ast.USub)
            if isinstance(arg0, ast.Constant) and isinstance(arg0.value, (int, float)) and arg0.value < 0:
                is_neg = True
            if is_neg:
                self._add(
                    "LOOKAHEAD_NEGATIVE_SHIFT",
                    "CRITICAL",
                    node.lineno,
                    "Direct Lookahead Bias (`shift(-k)`)",
                    "Negative `.shift(-k)` pulls future bar values into timestamp `t`. If mixed into features or filters, live trading will collapse.",
                    "Shift signals forward causally (`signal.shift(1) * returns`) and strictly isolate target labels from feature construction.",
                )

        # 2. Backfill lookahead: .bfill() or fillna(method='bfill'/'backfill')
        if func_name in ("bfill", "backfill"):
            self._add(
                "LOOKAHEAD_BFILL",
                "CRITICAL",
                node.lineno,
                "Future Data Leakage via `.bfill()`",
                "Backward-filling missing ticks propagates future market observations backward across halted or illiquid intervals.",
                "Use causal `.ffill()` (last observed price) with an explicit staleness mask.",
            )
        if func_name == "fillna":
            for kw in node.keywords:
                if kw.arg == "method" and isinstance(kw.value, ast.Constant) and str(kw.value.value) in ("bfill", "backfill"):
                    self._add(
                        "LOOKAHEAD_BFILL",
                        "CRITICAL",
                        node.lineno,
                        "Future Data Leakage via `fillna(method='bfill')`",
                        "Backward-filling leaks future observations across missing timestamps.",
                        "Replace with `.ffill()` and drop initial warm-up NaNs.",
                    )

        # 3. Centered rolling window: .rolling(..., center=True)
        if func_name == "rolling":
            for kw in node.keywords:
                if kw.arg == "center" and isinstance(kw.value, ast.Constant) and kw.value.value is True:
                    self._add(
                        "LOOKAHEAD_CENTERED_WINDOW",
                        "CRITICAL",
                        node.lineno,
                        "Centered Rolling Window Lookahead (`center=True`)",
                        "`rolling(..., center=True)` averages future bars `t+1..t+W/2` into timestamp `t`.",
                        "Use causal trailing windows (`center=False`, the default).",
                    )

        # 4. Time-series shuffle leakage: train_test_split(..., shuffle=True) or omitted shuffle=False
        if func_name in ("train_test_split", "KFold", "StratifiedKFold"):
            shuffle_false = any(
                kw.arg == "shuffle" and isinstance(kw.value, ast.Constant) and kw.value.value is False
                for kw in node.keywords
            )
            if not shuffle_false or func_name in ("KFold", "StratifiedKFold"):
                self._add(
                    "TIMESERIES_SHUFFLE_LEAK",
                    "CRITICAL",
                    node.lineno,
                    "Temporal Autocorrelation Leakage (`shuffle` on Time Series)",
                    "Randomly shuffling overlapping financial bars places future neighbors into the training set, inflating validation R^2 and Sharpe.",
                    "Use `TimeSeriesSplit` or Purged + Embargoed Walk-Forward splits (`shuffle=False`).",
                )

        # 5. Global fit_transform leakage
        if func_name == "fit_transform":
            self._add(
                "GLOBAL_SCALER_LEAK",
                "HIGH",
                node.lineno,
                "Potential Full-Sample `fit_transform()` Leakage",
                "Fitting a scaler/PCA across the entire dataset leaks future mean, volatility, and eigen-structure into early bars.",
                "Fit strictly on `X_train` (`scaler.fit(X_train)`), then `scaler.transform(X_test)` or use expanding/rolling z-scores.",
            )

        # 6. Slow row iteration
        if func_name in ("iterrows", "itertuples"):
            self._add(
                "SLOW_ROW_ITERATION",
                "HIGH",
                node.lineno,
                f"Boxed Python Row Iteration (`.{func_name}()`)",
                f"`.{func_name}()` boxes every row into heap-allocated Python objects (~100-300x slower than contiguous NumPy vectorization).",
                "Extract contiguous `.to_numpy(dtype=np.float64)` arrays or compile stateful loops with Numba `@njit`.",
            )

        if func_name == "apply":
            for kw in node.keywords:
                if kw.arg == "axis" and isinstance(kw.value, ast.Constant) and kw.value.value in (1, "columns"):
                    self._add(
                        "SLOW_ROW_ITERATION",
                        "HIGH",
                        node.lineno,
                        "Row-Wise Python Callback (`.apply(axis=1)`)",
                        "`.apply(axis=1)` invokes the Python interpreter loop per bar, destroying SIMD throughput.",
                        "Rewrite using vectorized NumPy broadcasting or `np.where`.",
                    )

        # 7. Quadratic allocation inside loop
        if self.loop_depth > 0 and func_name in ("concat", "append") and isinstance(node.func, ast.Attribute):
            owner = getattr(node.func.value, "id", "")
            if owner in ("pd", "np", "df"):
                self._add(
                    "QUADRATIC_CONCAT_LOOP",
                    "HIGH",
                    node.lineno,
                    f"O(N^2) Buffer Reallocation (`{owner}.{func_name}` in Loop)",
                    "Repeatedly concatenating DataFrames or NumPy arrays inside a loop copies the entire contiguous buffer every iteration.",
                    "Pre-allocate `out = np.empty(n, dtype=np.float64)` before the loop and assign by index.",
                )

        if func_name == "clip":
            self.has_position_clip = True

        self.generic_visit(node)


def audit_python_strategy(code: str) -> str:
    """Runs AST + domain heuristics on Python trading code and returns JSON findings."""
    lines = code.splitlines()
    try:
        tree = ast.parse(code)
    except SyntaxError as exc:
        return json.dumps(
            {
                "ok": False,
                "findings": [
                    {
                        "ruleId": "PYTHON_SYNTAX_ERROR",
                        "severity": "CRITICAL",
                        "line": exc.lineno or 1,
                        "title": "Python Syntax Error",
                        "detail": f"{exc.msg}",
                        "fixHint": "Fix Python syntax before running AST causal verification.",
                    }
                ],
            }
        )

    visitor = _QuantAstVisitor(lines)
    visitor.visit(tree)

    # Check same-bar close signal execution heuristic
    for idx, raw_line in enumerate(lines, start=1):
        stripped = raw_line.replace(" ", "")
        if ("signal*ret" in stripped or "pos*ret" in stripped or "position*df['ret" in stripped) and "shift(1)" not in code:
            visitor._add(
                "SAME_BAR_EXECUTION",
                "CRITICAL",
                idx,
                "Same-Bar Close Execution Without `.shift(1)`",
                "Multiplying bar `t` signal by bar `t` return assumes trading at bar `t-1` close using bar `t` close knowledge.",
                "Lag execution by at least 1 bar: `net_ret = signal.shift(1) * asset_ret - cost_bps * signal.diff().abs()`.",
            )

    if visitor.has_backtest_signal and not visitor.has_cost_term:
        visitor._add(
            "UNMODELED_FRICTION",
            "HIGH",
            1,
            "Unmodeled Fees, Spread & Market Impact",
            "Strategy computes signals/PnL with zero transaction fees, bid-ask half-spread, or turnover slippage.",
            "Deduct `turnover = np.abs(np.diff(pos, prepend=0.0))` multiplied by `(fee_bps + half_spread_bps) * 1e-4`.",
        )

    if visitor.has_backtest_signal and not visitor.has_position_clip:
        visitor._add(
            "UNBOUNDED_LEVERAGE_NO_CLIP",
            "WARNING",
            1,
            "Unclipped Position Size / Gross Leverage",
            "Raw z-score or Kelly weights without hard exposure bounds risk catastrophic tail liquidation on fat-tailed spikes.",
            "Apply explicit leverage caps: `pos = np.clip(raw_weight, -max_leverage, max_leverage)`.",
        )

    if visitor.has_grid_loop and not visitor.has_dsr_or_oos:
        visitor._add(
            "MULTIPLE_TESTING_NO_DSR",
            "WARNING",
            1,
            "Grid-Search Parameter Sweep Without Deflated Sharpe (DSR)",
            "Nested parameter loops select lucky in-sample Sharpe maxima (selection bias / multiple-testing p-hacking).",
            "Compute Bailey & Lopez de Prado Deflated Sharpe Ratio across all `K` trials and evaluate on untouched out-of-sample data.",
        )

    severity_rank = {"CRITICAL": 0, "HIGH": 1, "WARNING": 2}
    visitor.findings.sort(key=lambda f: (severity_rank.get(f["severity"], 3), f["line"]))
    return json.dumps({"ok": True, "findings": visitor.findings})
