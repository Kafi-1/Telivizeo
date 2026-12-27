# TelevizoPremium Android 4.4.4 (API 19) rebuild

## Ki kore
1. `AndroidManifest.xml`: minSdkVersion 21 -> 19
2. `classes.dex`: androidx.multidex add kore `MyApplication` main dex e niye ashe (MultiDexApplication extend) — 4.4 e classes2.dex load er jonno
3. APK repack + v1 sign (Android 4.4 compatible)

## GitHub e kivabe build korbe
1. GitHub e notun repo banao (public/private jeta iccha)
2. Ei folder er shob file repo te upload koro:
   - `TelevizoPremium.apk`
   - `scripts/build.sh`
   - `scripts/patch_manifest.js`
   - `.github/workflows/build.yml`
3. Push korlei Actions auto run hobe (ba Actions tab -> "Build Televizo API19" -> Run workflow)
4. Run shesh hole artifact download koro: `TelevizoPremium-API19.zip` -> bhitore `TelevizoPremium-API19.apk`
5. TV te install koro

## Note
- UI/UX same, shudhu API 19 support add kora.
- Jodi install er por crash hoy, logcat/error pathao — API 21+ code path gula check kore thik korte hobe.
