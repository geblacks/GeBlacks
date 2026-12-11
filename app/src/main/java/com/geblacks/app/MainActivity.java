package com.geblacks.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

/**
 * Layar utama GeBlacks.
 * Menampilkan menu CCTV dan Cuaca dari file assets/index.html.
 */
public class MainActivity extends Activity {

    private static final String ALAMAT_LOKAL = "appassets.androidplatform.net";
    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true); // supaya daftar kamera tersimpan

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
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

    /** Dipanggil dari halaman: Android.putar(nama, link) */
    private class Jembatan {
        @JavascriptInterface
        public void putar(String nama, String link) {
            Intent i = new Intent(MainActivity.this, PlayerActivity.class);
            i.putExtra("nama", nama);
            i.putExtra("link", link);
            startActivity(i);
        }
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
