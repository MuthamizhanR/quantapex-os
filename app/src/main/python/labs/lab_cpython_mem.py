LAB_SOURCE = '''# Lab 1: Bare-Metal CPython 3.12 Memory Layout vs Contiguous NumPy Buffers
import sys
import time
import numpy as np

N = 50_000

# 1. Boxed Python list[float]: PyListObject + N * 8B pointers + N * 24B PyFloatObjects
py_ticks = [100.0 + i * 0.01 for i in range(N)]
list_ptr_bytes = sys.getsizeof(py_ticks)
float_obj_bytes = sys.getsizeof(py_ticks[0])
total_py_bytes = list_ptr_bytes + N * float_obj_bytes

# 2. Contiguous C-order float64 NumPy buffer: 8 bytes per tick, 64B cache-line friendly
np_ticks = np.linspace(100.0, 100.0 + (N - 1) * 0.01, N, dtype=np.float64)

t0 = time.perf_counter()
py_vwap_num = sum(p * 1.5 for p in py_ticks)
t_py = (time.perf_counter() - t0) * 1000.0

t1 = time.perf_counter()
np_vwap_num = float(np.sum(np_ticks * 1.5))
t_np = (time.perf_counter() - t1) * 1000.0

print(f"Ticks N               : {N:,}")
print(f"Single PyFloatObject  : {float_obj_bytes} bytes (16B PyObject header + 8B IEEE-754 double)")
print(f"Python list[float]    : {total_py_bytes:,} bytes ({total_py_bytes / N:.1f} B/tick)")
print(f"NumPy float64 buffer  : {np_ticks.nbytes:,} bytes ({np_ticks.nbytes / N:.1f} B/tick)")
print(f"RAM Compression Ratio : {total_py_bytes / np_ticks.nbytes:.2f}x smaller")
print(f"Interpreter Loop Time : {t_py:.3f} ms vs NumPy SIMD {t_np:.3f} ms ({t_py / max(t_np, 1e-4):.1f}x speedup)")
'''
