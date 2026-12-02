set -e
# 1) get the detection model (skipped if you added your own nsfw.tflite)
[ -f nsfw.tflite ] || curl -fL -o nsfw.tflite https://github.com/devzwy/open_nsfw_android/raw/dev/app/src/main/assets/nsfw.tflite
test "$(wc -c < nsfw.tflite)" -gt 1000000 || { echo "nsfw.tflite download failed"; exit 1; }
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
