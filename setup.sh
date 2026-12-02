set -e
# 1) get the detection model (skipped if you uploaded your own nsfw.tflite)
if [ ! -f nsfw.tflite ]; then
  for u in \
    https://github.com/devzwy/open_nsfw_android/raw/master/data/nsfw.tflite \
    https://github.com/devzwy/open_nsfw_android/raw/master/app/src/main/assets/nsfw.tflite \
    https://github.com/devzwy/open_nsfw_android/raw/dev/app/src/main/assets/nsfw.tflite \
    https://github.com/hesiming/open_nsfw_android/raw/master/OpenNSFW/src/main/assets/nsfw.tflite \
    https://download.fr71.com/open/nsfw.tflite ; do
    echo "Trying $u"
    if curl -fL --retry 2 -o nsfw.tflite "$u" && [ "$(wc -c < nsfw.tflite)" -gt 1000000 ] && [ "$(head -c 8 nsfw.tflite | tail -c 4)" = "TFL3" ]; then
      echo "Got the model from $u"; break
    fi
    rm -f nsfw.tflite
  done
fi
[ -f nsfw.tflite ] || { echo "Could not download the model. Upload nsfw.tflite yourself next to the other files."; exit 1; }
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
