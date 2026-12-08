# QuantApex OS (Pure Native Android — ARM64)

**QuantApex OS** is a 100% pure native **Kotlin + Jetpack Compose (Material 3) + ARM64 CPython 3.12 (Chaquopy JNI)** operating environment engineered specifically for the **Samsung Galaxy Tab S7 FE**. It unifies bare-metal Python internals, quantitative mathematics, machine learning/deep learning from scratch, and institutional algorithmic trading (Jane Street / MIT / Bloomberg caliber) with anti-black-box AI code auditing.

---

## Core Architecture & Modules

1. **Open-Access Video Studio (`feature/videostudio`):**
   - 44 open-access institutional lectures across **Bare-Metal Python & CS**, **Quant Math**, **ML/DL From Scratch**, and **Trading & Microstructure** (CS50P, CPython Internals, QuantEcon, MIT 6.006, 3Blue1Brown, MIT 18.06, MIT 6.041SC, Andrej Karpathy *Zero to Hero*, Bloomberg Foundations of ML, Stanford CS229, fast.ai, MIT 18.S096, Jane Street Tech Talks, QuantConnect LEAN).
   - **Android YouTube Error 153 Fix:** Inline player loaded via `loadDataWithBaseURL("https://www.youtube-nocookie.com", ...)` with `referrerpolicy="strict-origin-when-cross-origin"`, third-party cookies enabled, `WebChromeClient` fullscreen dialog, secondary `"Open in YouTube ↗"` fallback, and deterministic `about:blank` + `destroy()` teardown on exit.
   - Eager Coil 3 (`hqdefault.jpg`) thumbnails with pixel-mosaic dissolve and track-themed gradient poster fallbacks.

2. **Bare-Metal Hardware-Accelerated Compose `Canvas` Simulators (`feature/simulators`):**
   - **Integer-Tick Level-2 Limit Order Book (LOB):** Live price-time priority matching, Bid-Ask spread (bps), volume-weighted Microprice, Cont-Kukanov-Stoikov Order Flow Imbalance (OFI), cumulative depth walls, Poisson order-flow stream, and execution tape.
   - **Micrograd Reverse-Mode Autograd DAG:** Live forward activations, MSE loss, analytical reverse-mode gradients, and 1-step / 10-step SGD updates.
   - **CPython 3.12 64-Bit Heap Visualizer:** Exact ARM64 `PyListObject` + 24-byte `PyFloatObject` pointer-chasing layout vs. 8-byte 64B-cache-line-aligned NumPy contiguous `float64` arenas.
   - **Kelly Criterion & Ergodicity Monte Carlo:** Simultaneous Half-Kelly, Full-Kelly, and Over-Kelly multi-path equity fans with fat-tail shock injection.

3. **Quant Code X-Ray & Institutional Backtest Tear-Sheet (`feature/xray`):**
   - Hybrid Kotlin + Python `ast.NodeVisitor` (`quant_ast_auditor.py`) detecting 12 fatal quant bugs (`shift(-k)`, `.bfill()`, `rolling(center=True)`, `shuffle=True`, full-sample `fit_transform`, same-bar close execution, missing fees/slippage, float `==` price checks, `.iterrows()`, $O(N^2)$ loop `concat`, unclipped leverage, multiple-testing $p$-hacking) + 1-click **Copy Antigravity Fix Prompt**.
   - Interactive Tear-Sheet with Net vs. Gross equity, Underwater Drawdown plot, Sharpe, Sortino, CAGR, MaxDD, and **Bailey & López de Prado Deflated Sharpe Ratio (DSR)**.

4. **Bare-Metal Python 3.12 Playground (`feature/playground`):**
   - Native ARM64 CPython 3.12 + NumPy via Chaquopy JNI with `stdout/stderr`, `dis` bytecode opcode disassembler, `sys.getsizeof()` + stride memory inspector, 1-tap lecture lab injection, and automatic GC namespace teardown on exit.

5. **Lazy-Loaded Offline Test Series (`feature/testseries`):**
   - Separate on-disk JSON packs (`assets/test_modules/<id>.json` and `filesDir/installed_tests/`) streamed one module at a time via `loadTestModule(id)` and immediately freed from RAM on exam exit.
   - Supports SAF custom `.json` import, online/expansion pack installation, and export of downloadable `.json` packs and vector printable `.pdf` exam sheets (`android.graphics.pdf.PdfDocument`) directly to `Downloads/QuantApexTests/`.

6. **Jane Street EV & Market-Making Arena (`feature/arena`):**
   - Live Bid/Ask adverse-selection quoting desk benchmarked against Avellaneda-Stoikov reservation skew, plus curated & infinite procedural Bayesian updating, optionality, and Winner's Curse drills.

7. **Live Internet Scout — Paper-to-Code (`feature/scout`):**
   - Periodic `WorkManager` + on-demand OkHttp XML/Markdown engine pulling arXiv (`q-fin.TR`, `q-fin.ST`, `cs.LG`), Jane Street Tech Blog RSS, and open-source GitHub quant `README.md` digests inside a native Compose Markdown reader with 1-tap **Copy Paper→Code Antigravity Prompt**.

8. **Wacom EMR S-Pen Derivation Pad (`feature/spen`):**
   - Galaxy Tab S7 FE `MotionEvent` stylus pressure modulation, 120 Hz historical batching, barrel-button / tail eraser, Stylus-Only palm rejection, dot/graph grid backdrops, per-lecture ink persistence, and PNG proof export (`Downloads/QuantApexNotes/`).

9. **GPU Shader Build Pipeline (`tools/gpu-build-pipeline` & `core/designsystem/ApexLivingEffects.kt`):**
   - Uses [`vercel-labs/vgpu`](https://github.com/vercel-labs/vgpu) (`npx vgpu check`) and [`Jakubantalik/Libraries.dev`](https://github.com/Jakubantalik/Libraries.dev) (`border-beam`, `thinking-orbs`, `metal-fx`, `img-fx`) during CI to validate WGSL render/compute shaders and emit `assets/shaders/vgpu_effects_manifest.json`, powering native 60/120fps Jetpack Compose border beams, AI thinking orbs, brushed-metal badges, and pixel-mosaic thumbnail reveals.

---

## Zero-PC Build & Direct Tablet Installation

1. **Pre-Flight Local Verification:**
   ```bash
   node tools/gpu-build-pipeline/compile-gpu-manifest.mjs
   python3 scripts/verify_assets_and_exclusions.py
   ```
2. **GitHub Actions CI/CD (`.github/workflows/build-apk.yml`):**
   Pushing to `main` runs the WGSL shader check, pre-flight Python/Kotlin/JSON verifier, and JDK 17 + Gradle 8.10.2 build signed with `app/quantapex-signing.p12` (enabling seamless in-place APK upgrades), publishing `QuantApexOS-arm64-release.apk` to Workflow Artifacts and GitHub Releases.
3. **One-Command Tablet CI Watch & Shizuku Install:**
   ```bash
   bash scripts/tablet_ci_install.sh
   ```
