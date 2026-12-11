# GeBlacks

Aplikasi Android untuk memantau kota Purworejo: CCTV (link m3u8) dan cuaca pusat kota.

## Mengisi link CCTV
Buka `app/src/main/assets/index.html`, cari `KAMERA_AWAL`, lalu isi:

```js
{ nama: "Alun-alun Purworejo", link: "https://.../index.m3u8" },
```

Kamera juga bisa ditambah langsung dari dalam aplikasi (form "Tambah kamera").

## Mengambil APK
1. Setiap kali ada perubahan di repo, GitHub otomatis membuat APK (tab **Actions**).
2. Buka run teratas yang bercentang hijau, gulir ke bawah ke **Artifacts**, unduh **GeBlacks-apk**.
3. Ekstrak zip-nya, pasang `app-debug.apk` di HP (izinkan "instal dari sumber tidak dikenal").
