package com.geblacks.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Layar monitor: beberapa kamera CCTV sekaligus dalam bentuk grid (1, 2, 4, atau 6),
 * dengan mode patroli yang berganti halaman otomatis.
 * Video diputar tanpa suara. Ketuk satu kamera untuk membukanya layar penuh.
 */
public class MonitorActivity extends Activity {

    private static class Kam {
        String nama;
        String link;
    }

    private static class Petak {
        FrameLayout kotak;
        PlayerView tampil;
        TextView label;
        ExoPlayer pemutar;
        Kam kam;
    }

    private final List<Kam> semua = new ArrayList<>();
    private final Set<String> mati = new HashSet<>();
    private final List<Petak> petak = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout grid;
    private TextView info;
    private TextView tombolPatroli;
    private final List<TextView> tombolUkuran = new ArrayList<>();

    private int n = 4;
    private int jedaDetik = 20;
    private boolean patroli = false;
    private int halaman = 0;
    private boolean aktif = false;
    private int lebar = 0;
    private int tinggi = 0;

    private final Runnable langkahPatroli = new Runnable() {
        @Override
        public void run() {
            if (!aktif || !patroli) return;
            int jumlah = jumlahHalaman();
            halaman++;
            if (halaman >= jumlah) {
                halaman = 0;
                mati.clear(); // di putaran baru, kamera yang tadi mati dicoba lagi
            }
            muatHalaman();
            handler.postDelayed(this, jedaDetik * 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        try {
            JSONObject o = new JSONObject(getIntent().getStringExtra("json"));
            n = o.optInt("n", 4);
            if (n != 1 && n != 2 && n != 4 && n != 6) n = 4;
            patroli = o.optBoolean("patroli", false);
            jedaDetik = Math.max(5, o.optInt("jeda", 20));
            JSONArray arr = o.optJSONArray("kamera");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject k = arr.getJSONObject(i);
                    Kam kam = new Kam();
                    kam.nama = k.optString("nama", "CCTV");
                    kam.link = k.optString("link", "");
                    if (!kam.link.isEmpty()) semua.add(kam);
                }
            }
        } catch (Exception ignored) { }

        float d = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xFF0B1526);
        int pad = (int) (8 * d);
        bar.setPadding(pad, 0, pad, 0);

        TextView tutup = tombol("✕", v -> finish());
        bar.addView(tutup, new LinearLayout.LayoutParams((int) (44 * d), (int) (44 * d)));

        info = new TextView(this);
        info.setTextColor(Color.WHITE);
        info.setTextSize(13);
        info.setSingleLine(true);
        info.setPadding(pad, 0, pad, 0);
        bar.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int[] ukuran = {1, 2, 4, 6};
        for (final int u : ukuran) {
            TextView t = tombol(String.valueOf(u), v -> {
                n = u;
                halaman = 0;
                bangunPetak();
                muatHalaman();
            });
            tombolUkuran.add(t);
            bar.addView(t, new LinearLayout.LayoutParams((int) (38 * d), (int) (38 * d)));
        }

        tombolPatroli = tombol("", v -> {
            patroli = !patroli;
            handler.removeCallbacks(langkahPatroli);
            halaman = 0;
            muatHalaman();
            if (patroli) handler.postDelayed(langkahPatroli, jedaDetik * 1000L);
            perbaruiBar();
        });
        tombolPatroli.setPadding((int) (10 * d), 0, (int) (10 * d), 0);
        bar.addView(tombolPatroli, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, (int) (38 * d)));

        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (48 * d)));

        grid = new FrameLayout(this);
        grid.setBackgroundColor(Color.BLACK);
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        grid.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - t;
            if (w != lebar || h != tinggi) {
                lebar = w;
                tinggi = h;
                aturLetak();
            }
        });

        setContentView(root);
    }

    private TextView tombol(String teks, View.OnClickListener klik) {
        TextView t = new TextView(this);
        t.setText(teks);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(klik);
        return t;
    }

    @Override
    protected void onStart() {
        super.onStart();
        aktif = true;
        bangunPetak();
        muatHalaman();
        handler.removeCallbacks(langkahPatroli);
        if (patroli) handler.postDelayed(langkahPatroli, jedaDetik * 1000L);
    }

    @Override
    protected void onStop() {
        super.onStop();
        aktif = false;
        handler.removeCallbacksAndMessages(null);
        lepasSemua();
    }

    // ---------------------------------------------------------------- petak

    private void bangunPetak() {
        lepasSemua();
        grid.removeAllViews();
        petak.clear();
        int pad = (int) (6 * getResources().getDisplayMetrics().density);

        for (int i = 0; i < n; i++) {
            final Petak p = new Petak();
            p.kotak = new FrameLayout(this);
            p.kotak.setBackgroundColor(0xFF0A1220);

            p.tampil = new PlayerView(this);
            p.tampil.setUseController(false);
            p.kotak.addView(p.tampil, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            p.label = new TextView(this);
            p.label.setTextColor(Color.WHITE);
            p.label.setTextSize(n >= 4 ? 11 : 13);
            p.label.setBackgroundColor(0x99000000);
            p.label.setPadding(pad, pad / 2, pad, pad / 2);
            p.label.setSingleLine(true);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.START);
            p.kotak.addView(p.label, lp);

            p.kotak.setOnClickListener(v -> {
                if (p.kam == null) return;
                Intent it = new Intent(MonitorActivity.this, PlayerActivity.class);
                it.putExtra("nama", p.kam.nama);
                it.putExtra("link", p.kam.link);
                startActivity(it);
            });

            DefaultLoadControl buffer = new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(1500, 5000, 700, 1000)
                    .build();
            p.pemutar = new ExoPlayer.Builder(this).setLoadControl(buffer).build();
            if (n >= 4) {
                // banyak video sekaligus: pakai kualitas paling rendah supaya ringan
                p.pemutar.setTrackSelectionParameters(p.pemutar.getTrackSelectionParameters()
                        .buildUpon()
                        .setForceLowestBitrate(true)
                        .build());
            }
            p.pemutar.setVolume(0f);
            p.tampil.setPlayer(p.pemutar);
            pasangPendengar(p);

            grid.addView(p.kotak);
            petak.add(p);
        }
        aturLetak();
    }

    private void pasangPendengar(final Petak p) {
        p.pemutar.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (p.kam == null) return;
                if (state == Player.STATE_READY) {
                    mati.remove(p.kam.link);
                    p.label.setTextColor(Color.WHITE);
                    p.label.setText("● " + p.kam.nama);
                    perbaruiBar();
                } else if (state == Player.STATE_BUFFERING) {
                    p.label.setTextColor(0xFFCCCCCC);
                    p.label.setText("Memuat: " + p.kam.nama);
                }
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                if (p.kam == null) return;
                mati.add(p.kam.link);
                p.label.setTextColor(0xFFFF8A80);
                p.label.setText("Offline: " + p.kam.nama);
                perbaruiBar();
                handler.postDelayed(() -> {
                    if (aktif && p.pemutar != null && p.kam != null) p.pemutar.prepare();
                }, 10000);
            }
        });
    }

    private void aturLetak() {
        if (lebar <= 0 || tinggi <= 0 || petak.isEmpty()) return;
        boolean mendatar = lebar > tinggi;
        int kolom, baris;
        switch (n) {
            case 1: kolom = 1; baris = 1; break;
            case 2: kolom = mendatar ? 2 : 1; baris = mendatar ? 1 : 2; break;
            case 6: kolom = mendatar ? 3 : 2; baris = mendatar ? 2 : 3; break;
            default: kolom = 2; baris = 2; break;
        }
        int w = lebar / kolom, h = tinggi / baris;
        for (int i = 0; i < petak.size(); i++) {
            int r = i / kolom, c = i % kolom;
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w - 2, h - 2);
            lp.leftMargin = c * w + 1;
            lp.topMargin = r * h + 1;
            petak.get(i).kotak.setLayoutParams(lp);
        }
    }

    private void lepasSemua() {
        for (Petak p : petak) {
            if (p.tampil != null) p.tampil.setPlayer(null);
            if (p.pemutar != null) {
                p.pemutar.release();
                p.pemutar = null;
            }
        }
    }

    // ------------------------------------------------------------- halaman

    /** Saat patroli, kamera yang tadi offline dilewati. */
    private List<Kam> daftarSekarang() {
        if (!patroli) return semua;
        List<Kam> hasil = new ArrayList<>();
        for (Kam k : semua) if (!mati.contains(k.link)) hasil.add(k);
        return hasil.isEmpty() ? semua : hasil;
    }

    private int jumlahHalaman() {
        int total = daftarSekarang().size();
        return Math.max(1, (total + n - 1) / n);
    }

    private void muatHalaman() {
        List<Kam> daftar = daftarSekarang();
        if (halaman >= jumlahHalaman()) halaman = 0;
        for (int i = 0; i < petak.size(); i++) {
            Petak p = petak.get(i);
            if (p.pemutar == null) continue;
            int idx = halaman * n + i;
            p.kam = idx < daftar.size() ? daftar.get(idx) : null;
            if (p.kam == null) {
                p.pemutar.stop();
                p.pemutar.clearMediaItems();
                p.label.setTextColor(0xFF8EA3C2);
                p.label.setText("—");
            } else {
                p.label.setTextColor(0xFFCCCCCC);
                p.label.setText("Memuat: " + p.kam.nama);
                p.pemutar.setMediaItem(new MediaItem.Builder()
                        .setUri(p.kam.link)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .build());
                p.pemutar.setPlayWhenReady(true);
                p.pemutar.prepare();
            }
        }
        perbaruiBar();
    }

    private void perbaruiBar() {
        if (info == null) return;
        if (semua.isEmpty()) {
            info.setText("Tidak ada kamera dipilih");
        } else {
            String s = "Monitor · " + (halaman + 1) + "/" + jumlahHalaman();
            if (!mati.isEmpty()) s += " · " + mati.size() + " offline";
            info.setText(s);
        }
        tombolPatroli.setText(patroli ? "⏸ Patroli" : "▶ Patroli");
        tombolPatroli.setTextColor(patroli ? 0xFF7DD3A8 : Color.WHITE);
        int[] ukuran = {1, 2, 4, 6};
        for (int i = 0; i < tombolUkuran.size(); i++) {
            boolean pilih = ukuran[i] == n;
            tombolUkuran.get(i).setBackgroundColor(pilih ? 0xFF2563EB : 0x00000000);
        }
    }
}
