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
* Input is downscaled per model so the result buffers fit the heap: the JNI
  call returns a `byte[]` and the bitmap is a second copy, both `scale²` times
  the input pixels. The finished long edge is capped at 4096 px. A huge photo on
  ×4 used to ask for ~585 MB in one allocation and die; the cap is why it no
  longer does.
* Cloud results are subsampled on download for the same reason.
* R8 is off — the native bridge resolves by class and method name, and the
  models dominate the APK anyway.
* The Replicate token is stored in the app's private preferences and never
  leaves the device except as an `Authorization` header to `api.replicate.com`.
