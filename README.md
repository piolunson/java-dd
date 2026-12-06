# Java DD

An Android front-end for [Java Deobfuscator](https://github.com/gmh5225/Java-decompiler-deobfuscator)
(the `java-deobfuscator/deobfuscator` engine). Pick a JAR on your phone, detect which obfuscator
produced it, run the matching transformers, and get a deobfuscated JAR back that you can share.

**Download:** grab `java-dd-1.0.apk` from the [Releases](../../releases) page and sideload it
(Android 8.0 / API 26 or newer). The APK is signed with a self-signed key, so Android will ask you
to allow installing from unknown sources.

## What it does

* Loads `.jar` files (and anything else that is a ZIP of `.class` files).
* **Detect** runs every detector in the engine and prints the obfuscators it recognises together
  with the transformers it recommends.
* **Choose…** lets you pick transformers by hand, grouped by obfuscator (Stringer, Zelix,
  Allatori, DashO, Smoke, SkidSuite2, ClassGuard, normalizers, peephole/remover passes, …).
* **Run deobfuscation** writes `<name>-deobf.jar` into the app's external files directory and
  offers to share it.

Everything runs on the device; nothing is uploaded.

## Usage tips

* The engine is stack hungry — upstream recommends `-Xss128m`. The app runs every job on a thread
  with a 64 MiB stack, but heavily interleaved obfuscation can still exhaust memory on small phones.
* String-decryption transformers execute code in an embedded JVM emulator (`javavm`), which needs
  the Java 8 runtime classes. Add `rt.jar` (plus `jce.jar`/`jsse.jar` if you have them) through
  **Add Java 8 runtime**; the app stores them under its private `java_home/lib` directory and points
  `java.home` there. Without them those transformers fail with a missing-class error in the log.
* If the classes call into third-party libraries, add those JARs with **Add library JAR** so the
  engine can resolve the hierarchy.
* JAR/class files only. DEX/APK input is a different problem (dex → jar conversion is lossy); use
  [jadx](https://github.com/skylot/jadx), [simplify](https://github.com/CalebFenton/simplify) or
  [dex-oracle](https://github.com/CalebFenton/dex-oracle) for Android APKs.
* Class, method and field names that an obfuscator stripped cannot be recovered by anyone.

The log pane shows the engine's own messages (stdout/stderr and slf4j) plus the app's progress lines.

## Layout

```
app/                  Android app (plain framework views, no AndroidX)
  src/com/javadd/app/ MainActivity, Engine bridge, transformer catalogue, file provider
  assets/             transformers.txt (generated from the engine sources)
engine/               fetched upstream source, patched (created by scripts/fetch-engine.sh)
patches/              android-port.patch against upstream commit 2ed16f8
scripts/              fetch-engine, fetch-deps, gen-catalog, build
tools/IconGen.java    draws the launcher icon (no binaries in the repo)
```

## Building from source

No Gradle: the APK is assembled with `aapt2`, `javac`, `d8`, `zipalign` and `apksigner`.

You need a JDK 17, Android SDK build-tools (34.x) and a platform `android.jar` (API 35 used here),
plus `zip`, `unzip` and `patch`.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_JAR=$ANDROID_HOME/platforms/android-35/android.jar
export BUILD_TOOLS=$ANDROID_HOME/build-tools/34.0.0
bash scripts/build.sh
```

The script downloads the upstream engine at the pinned commit, applies
`patches/android-port.patch`, downloads the Maven/JitPack dependencies into `deps/`, regenerates
`app/assets/transformers.txt`, draws the icon, then builds and signs `java-dd-1.0.apk`.
A keystore is generated at `keystore/java-dd.jks` on first build (`KS_PASS` overrides the default
password); keep it if you want future APKs to upgrade over this one.

Build steps, for reference:

| step | command |
| --- | --- |
| engine | `javac -source 8 -target 8 -classpath deps/*:android.jar engine/src/main/java/**/*.java` |
| resources | `aapt2 compile --dir app/res -o res.zip` then `aapt2 link -I android.jar --manifest app/AndroidManifest.xml -A app/assets --java build/gen res.zip` |
| app | `javac -source 8 -target 8 -classpath engine-classes:deps/*:android.jar app/src/**/*.java build/gen/**/R.java` |
| dex | `d8 --min-api 26 --lib android.jar --output build/dex engine.jar app.jar javavm.jar deps/*.jar` |
| package | add `classes*.dex` to the linked APK, `zipalign -p 4`, `apksigner sign` |

## Why the engine is fetched instead of vendored

The port is two small changes (`sun.misc.Unsafe` and `sun.invoke.util.BytecodeDescriptor` are not
part of the Android API). Keeping the upstream tree out of the repository makes that diff explicit
and keeps this repo small.

## License

Apache License 2.0 — see [LICENSE](LICENSE) and [NOTICE](NOTICE) for the upstream attribution, the
list of changes and the bundled libraries. `javavm` ships no upstream license file; see NOTICE.
