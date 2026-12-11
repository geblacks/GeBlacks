package com.geblacks.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.TextureView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayDeque;
import java.util.List;

/**
 * Mengambil satu gambar terbaru dari tiap kamera CCTV, bergiliran satu per satu.
 * Video diputar tanpa suara di layar tersembunyi, lalu gambarnya disimpan
 * ke folder "thumbs" sebagai file JPG.
 */
class PengambilThumbnail {

    interface Laporan {
        /** status: "ok", "gagal", atau "batal" */
        void selesai(String id, String status);
    }

    private static final int BATAS_WAKTU_MS = 15000; // maksimal 15 detik per kamera
    private static final int JEDA_SETELAH_GAMBAR_MS = 300;

    private final Context ctx;
    private final TextureView layar;
    private final File folder;
    private final Laporan laporan;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayDeque<String[]> antrean = new ArrayDeque<>();

    private ExoPlayer player;
    private String[] sekarang; // {id, link}

    PengambilThumbnail(Context ctx, TextureView layar, File folder, Laporan laporan) {
        this.ctx = ctx;
        this.layar = layar;
        this.folder = folder;
        this.laporan = laporan;
        folder.mkdirs();
    }

    /** Masukkan daftar kamera {id, link} ke antrean. */
    void mulai(List<String[]> daftar) {
        for (String[] k : daftar) {
            boolean sudahAda = sekarang != null && sekarang[0].equals(k[0]);
            for (String[] a : antrean) if (a[0].equals(k[0])) sudahAda = true;
            if (!sudahAda) antrean.add(k);
        }
        if (sekarang == null) berikutnya();
    }

    /** Hentikan semua (misalnya saat layar pemutar dibuka). */
    void berhenti() {
        handler.removeCallbacksAndMessages(null);
        if (sekarang != null) laporan.selesai(sekarang[0], "batal");
        for (String[] a : antrean) laporan.selesai(a[0], "batal");
        antrean.clear();
        sekarang = null;
        lepasPlayer();
    }

    private void berikutnya() {
        lepasPlayer();
        sekarang = antrean.poll();
        if (sekarang == null) return;
        final String[] item = sekarang;

        // buffer kecil supaya hemat kuota
        DefaultLoadControl buffer = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(1000, 3000, 500, 500)
                .build();
        player = new ExoPlayer.Builder(ctx).setLoadControl(buffer).build();
        // pilih kualitas video paling rendah
        player.setTrackSelectionParameters(player.getTrackSelectionParameters()
                .buildUpon()
                .setForceLowestBitrate(true)
                .build());
        player.setVolume(0f);
        player.setVideoTextureView(layar);

        player.addListener(new Player.Listener() {
            @Override
            public void onRenderedFirstFrame() {
                // hentikan video supaya tidak membebani tampilan, gambar pertama sudah cukup
                if (player != null) player.setPlayWhenReady(false);
                handler.postDelayed(() -> ambilGambar(item), JEDA_SETELAH_GAMBAR_MS);
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                lapor(item, "gagal");
            }
        });

        player.setMediaItem(new MediaItem.Builder()
                .setUri(item[1])
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build());
        player.setPlayWhenReady(true);
        player.prepare();

        handler.postDelayed(() -> lapor(item, "gagal"), BATAS_WAKTU_MS);
    }

    private void ambilGambar(String[] item) {
        if (item != sekarang) return;
        Bitmap gambar = layar.getBitmap(480, 270);
        if (gambar == null) {
            lapor(item, "gagal");
            return;
        }
        File sementara = new File(folder, item[0] + ".tmp");
        File tujuan = new File(folder, item[0] + ".jpg");
        try (FileOutputStream out = new FileOutputStream(sementara)) {
            gambar.compress(Bitmap.CompressFormat.JPEG, 75, out);
        } catch (Exception e) {
            lapor(item, "gagal");
            return;
        } finally {
            gambar.recycle();
        }
        if (!sementara.renameTo(tujuan)) {
            lapor(item, "gagal");
            return;
        }
        lapor(item, "ok");
    }

    private void lapor(String[] item, String status) {
        if (item != sekarang) return; // sudah dilaporkan
        handler.removeCallbacksAndMessages(null);
        sekarang = null;
        laporan.selesai(item[0], status);
        handler.post(this::berikutnya);
    }

    private void lepasPlayer() {
        if (player != null) {
            player.clearVideoTextureView(layar);
            player.release();
            player = null;
        }
    }
}
