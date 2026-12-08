"""
QuantApex OS — Bare-Metal CPython 3.12 Execution, Bytecode Disassembler & Memory Inspector.
Invoked natively on ARM64 Android via Chaquopy JNI.
"""
from __future__ import annotations

import dis
import gc
import io
import json
import sys
import time
import traceback
import tracemalloc
from contextlib import redirect_stderr, redirect_stdout
from typing import Any

_SANDBOX_GLOBALS: dict[str, Any] = {}


def _fresh_globals() -> dict[str, Any]:
    g: dict[str, Any] = {"__name__": "__main__", "__builtins__": __builtins__}
    return g


def reset_workspace() -> str:
    """Releases all user-allocated objects and NumPy buffers on tab exit."""
    global _SANDBOX_GLOBALS
    _SANDBOX_GLOBALS.clear()
    collected = gc.collect()
    return json.dumps({"ok": True, "gc_collected": collected})


def _inspect_namespace(ns: dict[str, Any]) -> str:
    lines = [
        f"CPython {sys.version.split()[0]} ({sys.platform} / 64-bit={sys.maxsize > 2**32})",
        "-" * 66,
        f"{'SYMBOL':<16} {'TYPE':<16} {'SHALLOW(B)':>11} {'BUFFER/INFO'}",
        "-" * 66,
    ]
    ignored = {"__name__", "__builtins__", "__doc__", "__package__", "__loader__", "__spec__"}
    for name, val in list(ns.items()):
        if name in ignored or name.startswith("_"):
            continue
        if isinstance(val, type) or callable(val) or hasattr(val, "__spec__"):
            continue
        tname = type(val).__name__
        shallow = sys.getsizeof(val)
        extra = ""
        if hasattr(val, "__array_interface__") and hasattr(val, "nbytes"):
            c_contig = getattr(val, "flags", None)
            contig_str = "C_CONTIG" if (c_contig is not None and c_contig["C_CONTIGUOUS"]) else "STRIDED"
            extra = f"nbytes={val.nbytes:,}B shape={val.shape} strides={val.strides} [{contig_str}]"
        elif isinstance(val, (list, tuple)):
            elem_bytes = sum(sys.getsizeof(x) for x in val[:2000])
            scale = (len(val) / min(len(val), 2000)) if len(val) > 0 else 0
            est_deep = int(shallow + elem_bytes * scale)
            extra = f"len={len(val):,} est_deep={est_deep:,}B (boxed pointers)"
        elif isinstance(val, dict):
            extra = f"keys={len(val):,}"
        else:
            extra = repr(val)[:36]
        lines.append(f"{name:<16} {tname:<16} {shallow:>11,} {extra}")
    return "\n".join(lines)


def execute_code(source_code: str, mode: str = "run") -> str:
    """
    Executes or disassembles Python 3.12 code in-memory.
    mode: 'run' | 'dis' | 'mem'
    """
    global _SANDBOX_GLOBALS
    stdout_buf = io.StringIO()
    stderr_buf = io.StringIO()
    bytecode_text = ""
    memory_report = ""
    ok = True

    t0 = time.perf_counter()
    tracemalloc.start()
    try:
        compiled = compile(source_code, "<quantapex_lab>", "exec")
        if mode == "dis":
            dis_buf = io.StringIO()
            dis.dis(compiled, file=dis_buf)
            bytecode_text = dis_buf.getvalue()

        _SANDBOX_GLOBALS = _fresh_globals()
        if mode in ("run", "mem"):
            with redirect_stdout(stdout_buf), redirect_stderr(stderr_buf):
                exec(compiled, _SANDBOX_GLOBALS)
        if mode == "mem" or mode == "run":
            memory_report = _inspect_namespace(_SANDBOX_GLOBALS)
    except Exception:
        ok = False
        stderr_buf.write(traceback.format_exc())
    finally:
        _, peak_bytes = tracemalloc.get_traced_memory()
        tracemalloc.stop()

    elapsed_ms = (time.perf_counter() - t0) * 1000.0
    out_str = stdout_buf.getvalue()
    if len(out_str) > 32000:
        out_str = out_str[:32000] + "\n...[stdout truncated at 32 KB for Low-RAM safety]..."

    return json.dumps(
        {
            "ok": ok,
            "stdout": out_str,
            "stderr": stderr_buf.getvalue(),
            "bytecode": bytecode_text,
            "memory_report": memory_report,
            "elapsed_ms": round(elapsed_ms, 2),
            "peak_kb": round(peak_bytes / 1024.0, 2),
        }
    )


def get_preset_lab(lab_key: str) -> str:
    from labs import lab_cpython_mem, lab_kelly_statarb, lab_lob_matching, lab_micrograd

    mapping = {
        "cpython_mem": lab_cpython_mem.LAB_SOURCE,
        "micrograd": lab_micrograd.LAB_SOURCE,
        "lob_matching": lab_lob_matching.LAB_SOURCE,
        "kelly_statarb": lab_kelly_statarb.LAB_SOURCE,
    }
    return mapping.get(lab_key, lab_cpython_mem.LAB_SOURCE)
