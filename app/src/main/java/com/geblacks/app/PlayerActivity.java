package com.geblacks.app;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

/**
 * Layar pemutar CCTV (link m3u8), layar penuh.
 * Kalau sambungan putus, otomatis mencoba lagi tiap 5 detik.
 */
public class PlayerActivity extends Activity {

    private ExoPlayer player;
    private PlayerView view;
    private TextView label;
    private String nama;
    private String link;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        nama = getIntent().getStringExtra("nama");
        link = getIntent().getStringExtra("link");
        if (nama == null) nama = "CCTV";
        if (link == null) link = "";

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        view = new PlayerView(this);
        root.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        label = new TextView(this);
        label.setTextColor(Color.WHITE);
        label.setTextSize(14);
        label.setBackgroundColor(0x99000000);
        label.setPadding(pad, pad / 2, pad, pad / 2);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        lp.setMargins(pad, pad * 2, pad, pad);
        root.addView(label, lp);

        setContentView(root);
        label.setText("● Menyambung: " + nama);
    }

    @Override
    protected void onStart() {
        super.onStart();
        player = new ExoPlayer.Builder(this).build();
        view.setPlayer(player);

        MediaItem item = new MediaItem.Builder()
                .setUri(link)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build();
        player.setMediaItem(item);

        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) {
                    label.setText("● LIVE  " + nama);
                    label.setTextColor(0xFFFF5A4E);
                } else if (state == Player.STATE_BUFFERING) {
                    label.setText("● Memuat: " + nama);
                    label.setTextColor(Color.WHITE);
                }
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                label.setTextColor(Color.WHITE);
                label.setText("Kamera tidak bisa dibuka. Mencoba lagi…\n"
                        + "(kamera mati, atau link m3u8 sudah berubah)");
                handler.removeCallbacksAndMessages(null);
                handler.postDelayed(() -> {
                    if (player != null) player.prepare();
                }, 5000);
            }
        });

        player.setPlayWhenReady(true);
        player.prepare();
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            view.setPlayer(null);
            player.release();
            player = null;
        }
    }
}
