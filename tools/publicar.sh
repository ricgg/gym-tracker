#!/usr/bin/env bash
# Publishes a version on GitHub, which is what makes installed apps offer it.
# Usage: tools/publicar.sh 0.3.0 "- What is new"
set -euo pipefail
cd "$(dirname "$0")/.."
version=${1:?version, e.g. 0.3.0}; notes=${2:?what is new}
gradle=app/build.gradle.kts; repo=ricgg/gym-tracker; apk=app/build/outputs/apk/release/app-release.apk
export JAVA_HOME=${JAVA_HOME:-C:/Users/ricar/.bubblewrap/jdk/jdk-17.0.21.1+2}

[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "La versión tiene que ser como 0.3.0"; exit 1; }
[ "$(git branch --show-current)" = main ] || { echo "Hay que estar en main"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Hay cambios sin guardar en Git"; exit 1; }
git fetch -q --tags origin
git merge-base --is-ancestor origin/main HEAD || { echo "GitHub tiene cambios que aquí faltan"; exit 1; }
! git rev-parse -q --verify "refs/tags/v$version" >/dev/null || { echo "La $version ya existe"; exit 1; }

current=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' $gradle); code=$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' $gradle)
[ "$(printf '%s\n%s\n' "$current" "$version" | sort -V | tail -1)" = "$version" ] || { echo "Ya va por la $current"; exit 1; }
if [ "$version" != "$current" ]; then
    trap 'git checkout -q -- '$gradle EXIT
    sed -i "s/versionCode = $code/versionCode = $((code + 1))/; s/versionName = \"$current\"/versionName = \"$version\"/" $gradle
fi
./gradlew testDebugUnitTest assembleRelease -q

# Android only accepts an update signed like the installed app.
sdk=$(sed -n 's/^sdk.dir=//p' local.properties | sed 's/\\\\/\//g; s/\\:/:/g'); signer=$(ls -d "$sdk"/build-tools/*/lib/apksigner.jar | sort -V | tail -1)
signature=$("$JAVA_HOME/bin/java" -jar "$signer" verify --print-certs $apk | sed -n 's/.*SHA-256 digest: //p' | head -1)
[ "$signature" = "$(cat tools/firma.txt)" ] || { echo "La firma no es la de siempre: no se publica"; exit 1; }

trap - EXIT
[ -z "$(git status --porcelain)" ] || git commit -qam "chore: version $version"
mkdir -p build/release && cp $apk build/release/Gym-Tracker.apk
git push -q origin main
gh release create "v$version" build/release/Gym-Tracker.apk --repo $repo --target "$(git rev-parse HEAD)" --title "Gym Tracker $version" --notes "$notes"
