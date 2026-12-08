#!/usr/bin/env bash
# One-time setup for a fresh Codespace: Java 17 check, Android SDK, Gradle wrapper, release key.
set -e
cd "$(dirname "$0")"

# 1. Java 17+
JV=$(java -version 2>&1 | awk -F'"' '/version/{print $2}' | cut -d. -f1 || true)
if [ -z "$JV" ] || [ "$JV" -lt 17 ]; then
  if [ -s "$HOME/.sdkman/bin/sdkman-init.sh" ]; then
    source "$HOME/.sdkman/bin/sdkman-init.sh"
    sdk install java 17.0.12-tem < /dev/null || true
    sdk use java 17.0.12-tem
  else
    echo "Java 17 is needed. Install it, then run ./setup.sh again."; exit 1
  fi
fi
echo "✔ Java $(java -version 2>&1 | head -1)"

# 2. Android SDK
SDK="${ANDROID_HOME:-$HOME/android-sdk}"
if [ ! -d "$SDK/platforms/android-35" ]; then
  echo "Installing Android SDK into $SDK ..."
  mkdir -p "$SDK/cmdline-tools"
  curl -sSL -o /tmp/cmdtools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  rm -rf "$SDK/cmdline-tools/latest" /tmp/cmdtools
  unzip -q /tmp/cmdtools.zip -d /tmp/cmdtools
  mv /tmp/cmdtools/cmdline-tools "$SDK/cmdline-tools/latest"
  yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null || true
  "$SDK/cmdline-tools/latest/bin/sdkmanager" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
fi
echo "sdk.dir=$SDK" > local.properties
echo "✔ Android SDK at $SDK"

# 3. Gradle wrapper
if [ ! -f gradle/wrapper/gradle-wrapper.jar ]; then
  mkdir -p gradle/wrapper
  curl -sSL -o gradlew     https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradlew
  curl -sSL -o gradlew.bat https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradlew.bat
  curl -sSL -o gradle/wrapper/gradle-wrapper.jar https://raw.githubusercontent.com/gradle/gradle/v8.9.0/gradle/wrapper/gradle-wrapper.jar
fi
chmod +x gradlew
echo "✔ Gradle wrapper ready"

# 4. Release signing key (created once — reuse it for every future update)
if [ ! -f release.jks ]; then
  PASS=$(openssl rand -hex 12)
  keytool -genkeypair -keystore release.jks -alias sudarshan -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$PASS" -keypass "$PASS" -dname "CN=Sudarshan XII" > /dev/null 2>&1
  printf "storeFile=release.jks\nstorePassword=%s\nkeyAlias=sudarshan\nkeyPassword=%s\n" "$PASS" "$PASS" > keystore.properties
  echo "✔ Created release.jks and keystore.properties — download both and keep them safe"
else
  echo "✔ Release key already exists"
fi

echo
echo "Done. Build with:  ./gradlew assembleRelease"
