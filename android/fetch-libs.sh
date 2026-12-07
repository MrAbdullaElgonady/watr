#!/bin/bash
# ينزّل مكتبات Media3/ExoPlayer وتبعياتها ويحوّلها لـ jars + res محلية،
# عشان البناء يفضل من غير Gradle.
set -e
cd "$(dirname "$0")"
V="${MEDIA3_VERSION:-1.4.1}"
G=https://dl.google.com/dl/android/maven2
C=https://repo1.maven.org/maven2
mkdir -p libs libs-res .cache

get() { [ -s "$2" ] || curl -sSL --retry 2 -o "$2" "$1"; test -s "$2"; }

unpack() { # $1 = cache name
  rm -rf ".cache/$1" && mkdir -p ".cache/$1" && (cd ".cache/$1" && unzip -o -q "../$1.aar")
}

for a in media3-exoplayer media3-common media3-container media3-datasource media3-decoder media3-extractor media3-database; do
  get "$G/androidx/media3/$a/$V/$a-$V.aar" ".cache/$a.aar"
  unpack "$a"
  cp ".cache/$a/classes.jar" "libs/$a.jar"
  if [ -d ".cache/$a/res" ]; then cp -r ".cache/$a/res/." libs-res/; fi
done
get "$G/androidx/annotation/annotation-jvm/1.7.1/annotation-jvm-1.7.1.jar" libs/annotation.jar
get "$C/com/google/guava/guava/32.1.3-android/guava-32.1.3-android.jar" libs/guava.jar
# تبعيات ناقصة كانت بتخلي المشغل يقفل عند التشغيل (NoClassDefFoundError)
get "$C/com/google/guava/failureaccess/1.0.1/failureaccess-1.0.1.jar" libs/failureaccess.jar
# ملاحظة: androidx.collection.CircularIntArray (اللي media3 بيستخدمها في فك الترميز)
# مكتوبة بنفسنا في app/src/main/java/androidx/collection/CircularIntArray.java
# عشان مانسحبش Kotlin stdlib كلها جوه الـAPK.

echo "libs: $(ls libs | tr '\n' ' ')"
echo "res entries: $(ls libs-res | wc -l)"
