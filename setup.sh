set -e
# 1) get the detection model (skipped if you added your own nsfw.tflite)
if [ ! -f nsfw.tflite ]; then
  for url in \
    "https://github.com/jenishgathiyawala/nsfw-api/raw/HEAD/nsfw.tflite" \
    "https://download.fr71.com/open/nsfw.tflite" \
    "https://github.com/devzwy/open_nsfw_android/raw/dev/app/src/main/assets/nsfw.tflite"
  do
    echo "Trying $url"
    curl -fL --retry 2 -o nsfw.tflite "$url" && [ "$(wc -c < nsfw.tflite)" -gt 1000000 ] && break || echo "failed: $url"
    rm -f nsfw.tflite
  done
fi
test -f nsfw.tflite || { echo "nsfw.tflite download failed from all sources"; exit 1; }
test "$(wc -c < nsfw.tflite)" -gt 1000000 || { echo "nsfw.tflite too small"; exit 1; }
# 2) put the flat files into the Android layout
mkdir -p app/src/main/java/com/kidshield/app app/src/main/res/drawable app/src/main/res/values app/src/main/res/mipmap-anydpi-v26 app/src/main/assets
mv MainActivity.kt GuardService.kt app/src/main/java/com/kidshield/app/
mv AndroidManifest.xml app/src/main/
mv ic_fg.xml app/src/main/res/drawable/
mv strings.xml colors.xml app/src/main/res/values/
mv ic_launcher.xml app/src/main/res/mipmap-anydpi-v26/
mv nsfw.tflite app/src/main/assets/
mv app-build.gradle app/build.gradle
mv debug.keystore app/
