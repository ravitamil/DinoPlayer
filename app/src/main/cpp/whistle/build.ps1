$base=$PSScriptRoot
$jni="$base/../../jniLibs/arm64-v8a"
New-Item -ItemType Directory -Force $jni | Out-Null
$ndk="$env:LOCALAPPDATA\Android\Sdk\ndk\28.2.13676358\toolchains\llvm\prebuilt\windows-x86_64\bin"
& "$ndk\clang++.exe" --target=aarch64-linux-android26 -O2 -fPIC -shared -static-libstdc++ "-Wl,--no-undefined" "-Wl,-z,max-page-size=16384" "-Wl,--exclude-libs,ALL" "$base/bridge.cpp" "$base/libcactus.a" -llog -ldl -lm -o "$jni/libdinowhistle.so"
if($LASTEXITCODE -eq 0){ & "$ndk\llvm-readelf.exe" -d "$jni/libdinowhistle.so" | Select-String NEEDED }