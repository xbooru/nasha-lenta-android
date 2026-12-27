package ru.nashalenta.app;

import android.app.Activity;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.graphics.SurfaceTexture;
import android.graphics.Matrix;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity implements TextureView.SurfaceTextureListener {
    private final List<Uri> videos = new ArrayList<>();
    private int index = 0;
    private TextureView view;
    private MediaPlayer player;
    private Surface surface;
    private boolean paused = false;
    private boolean ready = false;
    private static final int ASK = 77;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xff000000);
        getWindow().setNavigationBarColor(0xff000000);
        view = new TextureView(this);
        view.setSurfaceTextureListener(this);
        final GestureDetector gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                paused = !paused;
                if (player != null) { if (paused) player.pause(); else player.start(); }
                return true;
            }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vy) > 100 && Math.abs(vy) > Math.abs(vx)) { if (vy < 0) next(); else previous(); return true; }
                return false;
            }
        });
        view.setOnTouchListener(new View.OnTouchListener() {
            private float downX; private float downY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); return true; }
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    float dy = e.getY() - downY;
                    float dx = e.getX() - downX;
                    if (Math.abs(dx) > 100 && Math.abs(dx) > Math.abs(dy)) { if (dx < 0) next(); else previous(); }
                    else if (Math.abs(dy) > 100) { if (dy < 0) next(); else previous(); }
                    return true;
                }
                return true;
            }
        });
        setContentView(view);
        if (hasPermission()) loadGallery(); else requestPermissions(new String[]{permission()}, ASK);
    }
    private String permission() { return Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_VIDEO" : "android.permission.READ_EXTERNAL_STORAGE"; }
    private boolean hasPermission() { return Build.VERSION.SDK_INT < 23 || checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED; }
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == ASK) { if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) loadGallery(); else Toast.makeText(this, "Нужен доступ к видео", Toast.LENGTH_LONG).show(); }
    }
    private void loadGallery() {
        videos.clear();
        try (android.database.Cursor c = getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, new String[]{MediaStore.Video.Media._ID}, null, null, MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (c != null) while (c.moveToNext()) videos.add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0)));
        } catch (Exception e) { Toast.makeText(this, "Ошибка чтения галереи", Toast.LENGTH_SHORT).show(); }
        if (videos.isEmpty()) { Toast.makeText(this, "В галерее нет видео", Toast.LENGTH_LONG).show(); return; }
        index = 0;
        if (ready) play();
    }
    @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { surface = new Surface(st); ready = true; if (!videos.isEmpty()) play(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { updateTransform(); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { releasePlayer(); if (surface != null) { surface.release(); surface = null; } ready = false; return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
    private void releasePlayer() { if (player != null) { try { player.release(); } catch (Exception e) {} player = null; } }
    private void play() {
        if (videos.isEmpty() || surface == null) return;
        releasePlayer(); paused = false;
        try {
            player = new MediaPlayer();
            player.setSurface(surface);
            player.setDataSource(this, videos.get(index));
            player.setVolume(1f, 1f);
            player.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                @Override public void onVideoSizeChanged(MediaPlayer mp, int width, int height) { updateTransform(); }
            });
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    boolean hasAudio = false;
                    android.media.MediaPlayer.TrackInfo[] tracks = mp.getTrackInfo();
                    if (tracks != null) for (android.media.MediaPlayer.TrackInfo track : tracks) if (track != null && track.getTrackType() == android.media.MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) hasAudio = true;
                    if (!hasAudio) { next(); return; }
                    mp.start();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() { @Override public boolean onError(MediaPlayer mp, int what, int extra) { Toast.makeText(MainActivity.this, "Не удалось воспроизвести видео", Toast.LENGTH_SHORT).show(); return true; } });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { @Override public void onCompletion(MediaPlayer mp) { next(); } });
            player.prepareAsync();
        } catch (Exception e) { Toast.makeText(this, "Ошибка видео", Toast.LENGTH_SHORT).show(); }
    }
    private void next() { if (videos.isEmpty()) return; index = (index + 1) % videos.size(); play(); }
    private void previous() { if (videos.isEmpty()) return; index = (index - 1 + videos.size()) % videos.size(); play(); }
    private void updateTransform() {
        if (view == null || player == null || player.getVideoWidth() == 0 || player.getVideoHeight() == 0) return;
        float vw = player.getVideoWidth(), vh = player.getVideoHeight();
        float tw = view.getWidth(), th = view.getHeight();
        if (tw == 0 || th == 0) return;
        float sx = tw / vw, sy = th / vh, scale = Math.max(sx, sy);
        Matrix m = new Matrix();
        m.setScale(scale / sx, scale / sy, tw / 2f, th / 2f);
        view.setTransform(m);
    }
    @Override protected void onPause() { super.onPause(); if (player != null && player.isPlaying()) player.pause(); }
    @Override protected void onResume() { super.onResume(); if (player != null && !paused) { try { player.start(); } catch (Exception e) {} } }
    @Override protected void onDestroy() { super.onDestroy(); releasePlayer(); if (surface != null) surface.release(); }
}
