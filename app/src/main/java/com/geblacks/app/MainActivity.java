package com.geblacks.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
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

import androidx.webkit.WebViewAssetLoader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Layar utama GeBlacks.
 * Menampilkan menu CCTV dan Cuaca dari file assets/index.html,
 * dan mengambil thumbnail kamera di latar belakang.
 */
public class MainActivity extends Activity {

    private static final String ALAMAT_LOKAL = "appassets.androidplatform.net";
    private WebView web;
    private PengambilThumbnail pengambil;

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
