#!/usr/bin/env bash
# Zero-PC Galaxy Tab S7 FE Helper: Push, Watch GitHub Actions APK Build & Install via Shizuku (rish)
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK_DEST="/storage/emulated/0/Download/QuantApexOS-arm64-release.apk"

echo "[1/5] Validating WGSL shaders & Libraries.dev manifest..."
node "$PROJECT_DIR/tools/gpu-build-pipeline/compile-gpu-manifest.mjs"

echo "[2/5] Running local pre-flight asset, exclusion & Python unit checks..."
python3 "$PROJECT_DIR/scripts/verify_assets_and_exclusions.py"

echo "[3/5] Pushing latest branch to GitHub..."
git -C "$PROJECT_DIR" push -u origin HEAD

echo "[4/5] Waiting for GitHub Actions APK workflow to finish (GODEBUG=netdns=cgo)..."
RUN_ID="$(GODEBUG=netdns=cgo gh run list --workflow=build-apk.yml --limit 1 --json databaseId --jq '.[0].databaseId')"
GODEBUG=netdns=cgo gh run watch "$RUN_ID" --exit-status

TMP_DL="$(mktemp -d "$HOME/tmp/qapex_dl.XXXXXX")"
GODEBUG=netdns=cgo gh run download "$RUN_ID" --name QuantApexOS-arm64-release-apk --dir "$TMP_DL"
cp "$TMP_DL/QuantApexOS-arm64-release.apk" "$APK_DEST"
rm -rf "$TMP_DL"
echo "Downloaded APK -> $APK_DEST"

echo "[5/5] Installing on Samsung Galaxy Tab S7 FE via Shizuku (rish)..."
if command -v rish >/dev/null 2>&1; then
  rish -c "pm install -r '$APK_DEST'" && echo "Installed QuantApex OS successfully!"
else
  echo "Shizuku rish not active. Install directly from Files -> Downloads/QuantApexOS-arm64-release.apk"
fi
