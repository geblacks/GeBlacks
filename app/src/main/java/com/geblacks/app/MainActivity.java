package com.geblacks.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.core.content.FileProvider;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Layar utama GeBlacks.
 * Menampilkan menu CCTV dan Cuaca dari file assets/index.html,
 * dan mengambil thumbnail kamera di latar belakang.
 */
public class MainActivity extends Activity {

    private static final String ALAMAT_LOKAL = "appassets.androidplatform.net";
    private WebView web;
    private PengambilThumbnail pengambil;
    private final AtomicBoolean mengunduh = new AtomicBoolean(false);
    private static final String AWAL_UNDUHAN = "https://github.com/geblacks/GeBlacks/releases/download/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);

        // Layar kecil tersembunyi (tertutup tampilan menu) untuk mengambil thumbnail
        TextureView layarThumb = new TextureView(this);
        root.addView(layarThumb, new FrameLayout.LayoutParams(480, 270));

        web = new WebView(this);
        web.setBackgroundColor(0xFF0F1720);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        File folderThumb = new File(getFilesDir(), "thumbs");
        folderThumb.mkdirs();
        pengambil = new PengambilThumbnail(this, layarThumb, folderThumb, (id, status) ->
                runOnUiThread(() -> web.evaluateJavascript(
                        "window.thumbSelesai && thumbSelesai('" + id + "','" + status + "')", null)));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true); // supaya daftar kamera tersimpan
        // tampilan pas di layar: tidak bisa di-zoom, ukuran huruf tidak ikut setelan HP
        s.setTextZoom(100);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setHorizontalScrollBarEnabled(false);
        web.setVerticalScrollBarEnabled(false);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .addPathHandler("/thumbs/", new WebViewAssetLoader.InternalStoragePathHandler(this, folderThumb))
                .build();

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (ALAMAT_LOKAL.equals(u.getHost())) return false;
                // link luar (BMKG, SIDARMA) dibuka di browser HP
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) { }
                return true;
            }
        });

        web.addJavascriptInterface(new Jembatan(), "Android");
        web.loadUrl("https://" + ALAMAT_LOKAL + "/assets/index.html");
    }

    /** Dipanggil dari halaman lewat objek "Android". */
    private class Jembatan {
        @JavascriptInterface
        public void putar(String nama, String link) {
            Intent i = new Intent(MainActivity.this, PlayerActivity.class);
            i.putExtra("nama", nama);
            i.putExtra("link", link);
            startActivity(i);
        }

        /** Membuka halaman BMKG (radar, prakiraan) di dalam aplikasi. */
        @JavascriptInterface
        public void radar(String judul, String url) {
            Uri u = Uri.parse(url);
            String h = u.getHost() == null ? "" : u.getHost();
            if (!"https".equals(u.getScheme()) || !h.endsWith("bmkg.go.id")) return; // hanya situs BMKG
            Intent i = new Intent(MainActivity.this, RadarActivity.class);
            i.putExtra("judul", judul);
            i.putExtra("url", url);
            startActivity(i);
        }

        /**
         * Mengambil data pesawat dari internet lewat Android (menghindari pembatasan CORS di WebView).
         * Hasil dikirim kembali ke halaman lewat ambilSelesai(id, ok, teks). Hanya situs yang diizinkan.
         */
        @JavascriptInterface
        public void ambilJson(final String id, final String url) {
            final String idAman = id == null ? "0" : id.replaceAll("[^0-9]", "");
            new Thread(() -> {
                String hasil = null;
                try {
                    Uri u = Uri.parse(url);
                    String h = u.getHost() == null ? "" : u.getHost();
                    boolean boleh = "https".equals(u.getScheme())
                            && (h.equals("api.airplanes.live") || h.equals("opendata.adsb.fi") || h.equals("api.adsbdb.com")
                                    || h.equals("data.bmkg.go.id"));
                    if (boleh) {
                        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                        c.setConnectTimeout(8000);
                        c.setReadTimeout(8000);
                        c.setRequestProperty("User-Agent", "GeBlacks/1.0 (aplikasi pantau Purworejo)");
                        c.setRequestProperty("Accept", "application/json");
                        if (c.getResponseCode() == 200) {
                            InputStream in = c.getInputStream();
                            ByteArrayOutputStream out = new ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = in.read(buf)) > 0 && out.size() < 2000000) out.write(buf, 0, n);
                            in.close();
                            hasil = out.toString("UTF-8");
                        }
                        c.disconnect();
                    }
                } catch (Exception ignored) { }
                final String isi = hasil;
                runOnUiThread(() -> web.evaluateJavascript("window.ambilSelesai && ambilSelesai("
                        + idAman + "," + (isi != null) + "," + JSONObject.quote(isi == null ? "" : isi) + ")", null));
            }).start();
        }

        /** Versi aplikasi yang terpasang: {"code":12,"name":"v12"} */
        @JavascriptInterface
        public String versi() {
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                long kode = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
                return new JSONObject().put("code", kode).put("name", pi.versionName == null ? "" : pi.versionName).toString();
            } catch (Exception e) {
                return "{\"code\":0,\"name\":\"\"}";
            }
        }

        /**
         * Memeriksa nomor rilis terbaru lewat halaman github.com/.../releases/latest (pengalihan ke tag),
         * tidak memakai API GitHub sehingga tidak terkena batas permintaan. Hasil: updKabar("rilis", "v15").
         */
        @JavascriptInterface
        public void cekRilis() {
            new Thread(() -> {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL("https://github.com/geblacks/GeBlacks/releases/latest").openConnection();
                    c.setInstanceFollowRedirects(false);
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(10000);
                    c.setRequestProperty("User-Agent", "GeBlacks");
                    int kode = c.getResponseCode();
                    String lokasi = c.getHeaderField("Location");
                    c.disconnect();
                    if (kode >= 300 && kode < 400 && lokasi != null) {
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/tag/([^/?#]+)").matcher(lokasi);
                        if (m.find()) { kabarPembaruan("rilis", m.group(1)); return; }
                        kabarPembaruan("rilis", "");
                        return;
                    }
                    kabarPembaruan("rilis-galat", "kode " + kode);
                } catch (Exception e) {
                    kabarPembaruan("rilis-galat", String.valueOf(e.getMessage()));
                }
            }).start();
        }

        /**
         * Mengunduh APK pembaruan lalu membuka pemasang Android.
         * Hanya alamat rilis resmi repo GeBlacks yang diterima. Android sendiri menolak APK
         * yang tanda tangannya berbeda dari aplikasi terpasang.
         */
        @JavascriptInterface
        public void pasangPembaruan(final String url) {
            if (url == null || !url.startsWith(AWAL_UNDUHAN) || !url.endsWith(".apk")) {
                kabarPembaruan("galat", "Alamat pembaruan tidak dikenal.");
                return;
            }
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                runOnUiThread(() -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                    } catch (Exception ignored) { }
                });
                kabarPembaruan("izin", "Aktifkan \"Izinkan dari sumber ini\" untuk GeBlacks, lalu kembali ke aplikasi dan tekan tombol pasang lagi.");
                return;
            }
            if (!mengunduh.compareAndSet(false, true)) return;
            new Thread(() -> {
                try {
                    File folder = new File(getCacheDir(), "update");
                    folder.mkdirs();
                    File apk = new File(folder, "GeBlacks.apk");
                    if (apk.exists()) apk.delete();
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(20000);
                    c.setInstanceFollowRedirects(true);
                    if (c.getResponseCode() != 200) throw new Exception("kode " + c.getResponseCode());
                    long total = c.getContentLengthLong();
                    long baca = 0;
                    int terakhir = -1;
                    try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(apk)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            out.write(buf, 0, n);
                            baca += n;
                            if (total > 0) {
                                int persen = (int) (baca * 100 / total);
                                if (persen != terakhir) { terakhir = persen; kabarPembaruan("progres", String.valueOf(persen)); }
                            }
                        }
                    }
                    c.disconnect();
                    if (total > 0 && baca != total) throw new Exception("unduhan tidak lengkap");
                    if (baca < 100000) throw new Exception("file terlalu kecil");
                    final Uri uri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".berkas", apk);
                    runOnUiThread(() -> {
                        try {
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setDataAndType(uri, "application/vnd.android.package-archive");
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Exception e) {
                            kabarPembaruan("galat", "Pemasang tidak bisa dibuka.");
                        }
                    });
                    kabarPembaruan("siap", "");
                } catch (Exception e) {
                    kabarPembaruan("galat", "Unduhan gagal (" + e.getMessage() + "). Periksa internet lalu coba lagi.");
                } finally {
                    mengunduh.set(false);
                }
            }).start();
        }

        private void kabarPembaruan(String jenis, String teks) {
            final String js = "window.updKabar && updKabar(" + JSONObject.quote(jenis) + "," + JSONObject.quote(teks) + ")";
            runOnUiThread(() -> web.evaluateJavascript(js, null));
        }

        /** Membuka layar monitor (grid beberapa kamera). json: {"n":4,"patroli":false,"jeda":20,"kamera":[{"nama":"..","link":".."}]} */
        @JavascriptInterface
        public void monitor(String json) {
            Intent i = new Intent(MainActivity.this, MonitorActivity.class);
            i.putExtra("json", json);
            startActivity(i);
        }

        /** json: [{"id":"k123","link":"https://..."}, ...] */
        @JavascriptInterface
        public void perbaruiThumbnail(String json) {
            final List<String[]> daftar = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray(json);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String id = o.optString("id").replaceAll("[^a-z0-9]", "");
                    String link = o.optString("link");
                    if (!id.isEmpty() && !link.isEmpty()) daftar.add(new String[]{id, link});
                }
            } catch (Exception ignored) { }
            runOnUiThread(() -> pengambil.mulai(daftar));
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        // kembali ke aplikasi: halaman memutuskan perlu perbarui thumbnail atau tidak
        web.evaluateJavascript("window.saatKembali && saatKembali()", null);
    }

    @Override
    protected void onStop() {
        super.onStop();
        pengambil.berhenti();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
