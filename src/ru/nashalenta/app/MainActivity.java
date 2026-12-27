package ru.nashalenta.app;

import android.app.Activity;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.VideoView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private final List<Uri> videos = new ArrayList<>();
    private int index = 0;
    private VideoView player;
    private boolean paused = false;
    private static final int ASK = 77;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        player = new VideoView(this);
        player.setBackgroundColor(0xff000000);
        player.setZOrderOnTop(true);
        player.getHolder().setFormat(android.graphics.PixelFormat.TRANSLUCENT);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff000000);
        root.addView(player, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        final GestureDetector gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                paused = !paused;
                if (paused) player.pause(); else player.start();
                return true;
            }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vy) > 120 && Math.abs(vy) > Math.abs(vx)) { if (vy < 0) next(); else previous(); return true; }
                return false;
            }
        });
        player.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) { gestures.onTouchEvent(e); return true; }
        });
        player.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
            @Override public boolean onError(android.media.MediaPlayer mp, int what, int extra) { Toast.makeText(MainActivity.this, "Не удалось воспроизвести видео", Toast.LENGTH_SHORT).show(); return true; }
        });
        player.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
            @Override public void onCompletion(android.media.MediaPlayer mp) { next(); }
        });
        if (hasPermission()) loadGallery(); else requestPermissions(new String[]{permission()}, ASK);
    }

    private String permission() { return Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_VIDEO" : "android.permission.READ_EXTERNAL_STORAGE"; }
    private boolean hasPermission() { return Build.VERSION.SDK_INT < 23 || checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED; }
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == ASK) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) loadGallery();
            else Toast.makeText(this, "Нужен доступ к видео в галерее", Toast.LENGTH_LONG).show();
        }
    }
    private void loadGallery() {
        videos.clear();
        String[] cols = new String[]{MediaStore.Video.Media._ID};
        try (android.database.Cursor c = getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cols, null, null, MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (c != null) while (c.moveToNext()) {
                long id = c.getLong(0);
                videos.add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id));
            }
        } catch (Exception e) { Toast.makeText(this, "Ошибка чтения галереи", Toast.LENGTH_SHORT).show(); }
        if (videos.isEmpty()) { Toast.makeText(this, "В галерее нет видео", Toast.LENGTH_LONG).show(); return; }
        index = 0; play();
    }
    private void play() {
        if (videos.isEmpty()) return;
        paused = false;
        player.stopPlayback();
        player.setVideoURI(videos.get(index));
        player.start();
    }
    private void next() { if (videos.isEmpty()) return; index = (index + 1) % videos.size(); play(); }
    private void previous() { if (videos.isEmpty()) return; index = (index - 1 + videos.size()) % videos.size(); play(); }
    @Override protected void onPause() { super.onPause(); if (player != null) player.pause(); }
    @Override protected void onResume() { super.onResume(); if (player != null && !paused && videos.size() > 0) player.start(); }
}
