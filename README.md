# HixelS Lab
# HixelS Lab 2.1

Aplikasi Android untuk mengolah gambar dan melakukan upscale GPU atau AI. Source proyek tersedia langsung di repo.

## Build APK

Buka proyek di Android Studio dengan JDK 17 dan Android SDK 35, lalu jalankan **Build > Build APK(s)** atau:

```sh
gradle assembleDebug
```

Workflow **Build APK** membuat model Real-ESRGAN ONNX dan APK debug saat ada push ke `main`, atau bisa dijalankan manual dari tab **Actions**. APK dapat diunduh dari artifact `HixelSLab-apk`. Model juga dapat dibuat lokal dengan Python, PyTorch, dan ONNX:

```sh
python export.py
```

APK debug berada di `app/build/outputs/apk/debug/app-debug.apk` dan mendukung Android 10 atau lebih baru.
