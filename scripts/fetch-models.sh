#!/usr/bin/env bash
# Pulls the five Real-ESRGAN ncnn models into app/src/main/assets/models.
#
# The weights are byte-identical to the ones bundled in the Imagine APK, so the
# repo keeps code only and CI fetches the 45 MB of .bin at build time.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
dest="$root/app/src/main/assets/models"
work="${TMPDIR:-/tmp}/realesrgan-ncnn"
zip="$work.zip"
url="https://github.com/xinntao/Real-ESRGAN/releases/download/v0.2.5.0/realesrgan-ncnn-vulkan-20220424-ubuntu.zip"

mkdir -p "$dest"
if [ ! -s "$zip" ]; then
    curl -fsSL --retry 3 -o "$zip" "$url"
fi
unzip -o -q "$zip" 'models/*' -d "$work"
cp "$work"/models/*.bin "$dest"/
cp "$work"/models/*.param "$dest"/

cd "$root"
md5sum -c scripts/models.md5

echo "models ready in app/src/main/assets/models"
