package com.geblacks.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Halaman radar cuaca (SIDARMA BMKG) di dalam aplikasi.
 * Punya tombol kembali, muat ulang, dan pesan kalau internet bermasalah.
 */
public class RadarActivity extends Activity {

    private WebView web;
    private ProgressBar bar;
    private TextView pesan;
    private String alamat;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private TextView tombol(String teks) {
        TextView t = new TextView(this);
        t.setText(teks);
        t.setTextColor(Color.WHITE);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String judul = getIntent().getStringExtra("judul");
        alamat = getIntent().getStringExtra("url");
        if (judul == null) judul = "Radar Cuaca";
        if (alamat == null) alamat = "https://sidarma.bmkg.go.id/";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF07101F);
        root.setFitsSystemWindows(true);

        // ---- bilah atas ----
        LinearLayout atas = new LinearLayout(this);
        atas.setOrientation(LinearLayout.HORIZONTAL);
        atas.setGravity(Gravity.CENTER_VERTICAL);
        atas.setBackgroundColor(0xFF0F1C33);
        atas.setPadding(dp(6), dp(4), dp(6), dp(4));

        TextView kembali = tombol("‹  Kembali");
        kembali.setOnClickListener(v -> finish());
        atas.addView(kembali);

        TextView tJudul = new TextView(this);
        tJudul.setText(judul);
        tJudul.setTextColor(Color.WHITE);
        tJudul.setTextSize(16);
        tJudul.setTypeface(Typeface.DEFAULT_BOLD);
        tJudul.setSingleLine(true);
        tJudul.setGravity(Gravity.CENTER);
        atas.addView(tJudul, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView muat = tombol("⟳");
        muat.setTextSize(20);
        muat.setOnClickListener(v -> muatUlang());
        atas.addView(muat);

        root.addView(atas, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));

        // ---- isi halaman ----
        FrameLayout isi = new FrameLayout(this);
        web = new WebView(this);
        web.setBackgroundColor(0xFF07101F);
        isi.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        pesan = new TextView(this);
        pesan.setTextColor(0xFFC9D6EC);
        pesan.setTextSize(15);
        pesan.setGravity(Gravity.CENTER);
        pesan.setPadding(dp(28), dp(28), dp(28), dp(28));
        pesan.setVisibility(View.GONE);
        pesan.setOnClickListener(v -> muatUlang());
        isi.addView(pesan, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(isi, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        // ---- pengaturan WebView ----
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);          // peta radar perlu dicubit untuk zoom
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int p) {
                bar.setProgress(p);
                bar.setVisibility(p >= 100 ? View.INVISIBLE : View.VISIBLE);
            }
        });

        web.setWebViewClient(new WebViewClient() {
            private boolean gagal;

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                gagal = false;
                pesan.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (!req.isForMainFrame()) return; // abaikan gambar/file kecil yang gagal
                gagal = true;
                pesan.setText("Halaman radar tidak bisa dibuka.\nPeriksa internet kamu.\n\nKetuk di sini untuk mencoba lagi.");
                pesan.setVisibility(View.VISIBLE);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String h = u.getHost() == null ? "" : u.getHost();
                if (h.endsWith("bmkg.go.id")) return false; // tetap di dalam aplikasi
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception ignored) { }
                return true;
            }
        });

        web.loadUrl(alamat);
    }

    private void muatUlang() {
        pesan.setVisibility(View.GONE);
        if (web.getUrl() == null) web.loadUrl(alamat);
        else web.reload();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }
}
