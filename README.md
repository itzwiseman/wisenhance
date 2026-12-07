# Wisenhance

Upscaler for Android with an iOS-flavoured interface. Same engine, same models,
same cloud flow as the app it was forked from — the shell is new.

## What it does

* **On device** — Real-ESRGAN running through ncnn + Vulkan, five bundled models
  (AnimeVideo ×2/×3/×4, Real-ESRGAN Anime ×4, Real-ESRGAN Photo ×4).
* **Cloud** — Replicate models (`nightmareai/real-esrgan`, `sczhou/codeformer`,
  `tencentarc/gfpgan`) using your own API token.
* Before/after comparison slider, save to `Pictures/Wisenhance`, share sheet.

## Building

The APK is built by GitHub Actions on every push to `main`
(`.github/workflows/build.yml`). Each successful build is uploaded as an
artifact and attached to the rolling `latest` release.

Locally:

```bash
./scripts/fetch-models.sh          # downloads the five ncnn models (45 MB)
./gradlew :app:assembleRelease
```

Only code and the native libraries live in git. The model weights are
byte-identical to the ones in the original APK and are pulled from the upstream
Real-ESRGAN release, then checked against `scripts/models.md5`. The build fails
if they are missing.

Requires JDK 17 and the Android SDK (compileSdk 34). The release APK is signed
with the key in `keystore/wisenhance.jks`, so consecutive builds install over
each other.

## Layout

```
app/src/main/java/com/kaminari/imagine/Engine.kt   JNI bridge (package is fixed
                                                   by the shipped .so symbols)
app/src/main/java/com/wisenhance/app/              app, view model, UI
app/src/main/assets/models/                        ncnn model pairs
app/src/main/jniLibs/{arm64-v8a,armeabi-v7a}/      ncnn, engine_jni, libc++
```

`libengine_jni.so` exports `Java_com_kaminari_imagine_Engine_*`, so that class
cannot be renamed or moved. Everything else lives under `com.wisenhance.app`.

## Notes

* `minSdk 26`, `targetSdk 34`, arm64-v8a + armeabi-v7a.
* The engine runs 512 px tiles with a 32 px halo and stitches them onto one
  canvas, so a 4096 px photo keeps its real detail instead of being shrunk to
  2048 first. Adjacent tiles land on the same pixel boundary because the
  destination grid is computed from the source size, not accumulated.
* The finished canvas is capped at 8192 px (256 MB of native bitmap memory) —
  the same ceiling the engine's own 256 MB input guard implies.
* "Custom size" resamples the finished image to a `WxH` you type, matching the
  original's custom-resolution setting. Unparseable or over-256 MB values are
  ignored.
* Save format is PNG or JPEG (q95); JPEG is the sane default for an 8192 px
  result.
* The UI never draws the full result. An 8192 px bitmap is a 256 MB texture and
  stalls the frame it lands on, so Compose gets a 1600 px preview while save and
  share use the full-resolution bitmap.
* A tiled run can take minutes, so the screen is kept awake while it runs and
  the Cancel button stops it between tiles.
* Cloud results are subsampled on download to 4096 px, same as before.
* R8 is off — the native bridge resolves by class and method name, and the
  models dominate the APK anyway.
* The Replicate token is stored in the app's private preferences and never
  leaves the device except as an `Authorization` header to `api.replicate.com`.
