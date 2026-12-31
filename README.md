# HixelS Lab

Aplikasi Android untuk upscale dan mengolah gambar. Source proyek tersedia langsung di repo, tidak lagi di dalam ZIP.

## Build APK

Build APK debug bisa dijalankan di Android Studio atau dari terminal dengan JDK 17 dan Android SDK 35:

```sh
gradle assembleDebug
```

APK hasil build berada di `app/build/outputs/apk/debug/app-debug.apk`. APK debug ini siap dipasang di perangkat Android 10 atau lebih baru; jika diminta, izinkan pemasangan dari sumber yang tidak dikenal.

Workflow **Build APK** berjalan otomatis saat ada push ke `main`, atau bisa dijalankan manual dari tab **Actions**. Unduh artifact `HixelSLab-apk` dari hasil workflow.

## Upscale AI

Model Real-ESRGAN ONNX tidak disertakan. Untuk mengaktifkan fitur Upscale AI, tambahkan `realesrgan_x4.onnx` di `app/src/main/assets/` sebelum build. Fitur lain tetap dapat digunakan tanpa model tersebut.
