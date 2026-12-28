package id.sft.ertiga;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.audiofx.AudioEffect;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Base64;
import android.view.KeyEvent;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Jembatan JavaScript ke Android. Dipasang sebagai window.Android dan window.fully
 * (nama metode getAudioVolume/setAudioVolume/startApplication/startIntent kompatibel Fully Kiosk).
 * Metode @JavascriptInterface berjalan di thread latar WebView.
 */
public class Bridge {
    private final MainActivity act;
    private final WebView web;
    private final AudioManager audio;
    private String lastArtKey = "";
    private String lastArtData = "";
    private volatile String cachedAppsJson = null;
    private volatile boolean loadingApps = false;

    Bridge(MainActivity act, WebView web) {
        this.act = act;
        this.web = web;
        this.audio = (AudioManager) act.getSystemService(Context.AUDIO_SERVICE);
    }

    private void toast(final String m) {
        act.runOnUiThread(() -> Toast.makeText(act, m, Toast.LENGTH_SHORT).show());
    }

    // ---------------------------------------------------------------- aplikasi terpasang
    private String buildAppsJson() {
        PackageManager pm = act.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        List<JSONObject> out = new ArrayList<>();
        for (ResolveInfo ri : list) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(act.getPackageName())) continue;
            try {
                JSONObject o = new JSONObject();
                o.put("pkg", pkg);
                o.put("label", String.valueOf(ri.loadLabel(pm)));
                o.put("icon", iconData(ri.loadIcon(pm), 64));
                out.add(o);
            } catch (Exception ignored) { }
        }
        Collections.sort(out, (a, b) -> a.optString("label").compareToIgnoreCase(b.optString("label")));
        JSONArray arr = new JSONArray();
        for (JSONObject o : out) arr.put(o);
        return arr.toString();
    }

    @JavascriptInterface
    public String getApps() {
        if (cachedAppsJson == null) cachedAppsJson = buildAppsJson();
        return cachedAppsJson;
    }

    @JavascriptInterface
    public String getAppsCached() {
        return cachedAppsJson != null ? cachedAppsJson : "[]";
    }

    @JavascriptInterface
    public void loadAppsAsync() {
        if (cachedAppsJson != null) {
            act.runOnUiThread(() -> web.evaluateJavascript("window.__onDevApps&&window.__onDevApps()", null));
            return;
        }
        if (loadingApps) return;
        loadingApps = true;
        new Thread(() -> {
            try {
                cachedAppsJson = buildAppsJson();
            } finally {
                loadingApps = false;
            }
            act.runOnUiThread(() -> web.evaluateJavascript("window.__onDevApps&&window.__onDevApps()", null));
        }).start();
    }

    private static String iconData(Drawable d, int size) {
        if (d == null) return "";
        Bitmap bmp;
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) {
            bmp = Bitmap.createScaledBitmap(((BitmapDrawable) d).getBitmap(), size, size, true);
        } else {
            bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            d.setBounds(0, 0, size, size);
            d.draw(c);
        }
        return webpData(bmp);
    }

    private static String webpData(Bitmap bmp) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.WEBP, 75, bo);
        return "data:image/webp;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
    }

    @JavascriptInterface
    public void startApplication(String pkg) {
        Intent i = act.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) { toast("Aplikasi tidak terpasang: " + pkg); return; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try { act.startActivity(i); } catch (Exception e) { toast("Tidak bisa membuka aplikasi"); }
    }

    // ---------------------------------------------------------------- equalizer / DSP
    @JavascriptInterface
    public void openEqualizer(String pkg) {
        if (pkg != null && !pkg.isEmpty()) {
            Intent custom = act.getPackageManager().getLaunchIntentForPackage(pkg);
            if (custom != null) {
                custom.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                try { act.startActivity(custom); return; } catch (Exception ignored) { }
            }
        }
        try {
            Intent fx = new Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL);
            fx.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(fx);
            return;
        } catch (Exception ignored) { }
        try {
            Intent s = new Intent(Settings.ACTION_SOUND_SETTINGS);
            s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(s);
            toast("Pilih aplikasi DSP/Equalizer Anda lewat tekan lama ikon Equalizer");
        } catch (Exception e) {
            toast("Pilih aplikasi DSP/Equalizer Anda lewat tekan lama ikon Equalizer");
        }
    }

    // ---------------------------------------------------------------- intent & tautan
    @JavascriptInterface
    public void startIntent(String uri) {
        try {
            Intent i = Intent.parseUri(uri, Intent.URI_INTENT_SCHEME);
            // panel volume hanya ada di Android 10+; di Android 8/9 buka pengaturan suara
            if ("android.settings.panel.action.VOLUME".equals(i.getAction()) && Build.VERSION.SDK_INT < 29) {
                i = new Intent(Settings.ACTION_SOUND_SETTINGS);
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast("Pengaturan ini tidak tersedia di head unit");
        } catch (Exception e) {
            toast("Tidak bisa membuka: " + e.getMessage());
        }
    }

    void openUri(String uri) {
        if (uri.startsWith("intent:")) { startIntent(uri); return; }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Exception e) {
            toast("Tidak ada aplikasi untuk membuka tautan ini");
        }
    }

    // ---------------------------------------------------------------- status layar / lampu utama
    @JavascriptInterface
    public String getDisplayState() {
        JSONObject o = new JSONObject();
        try {
            int raw = Settings.System.getInt(act.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, -1);
            int pct = raw < 0 ? -1 : Math.max(0, Math.min(100, Math.round(raw * 100f / 255f)));
            boolean night = (act.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            o.put("brightness", pct);
            o.put("raw", raw);
            o.put("night", night);
        } catch (Exception e) {
            try {
                o.put("brightness", -1);
                o.put("raw", -1);
                o.put("night", false);
            } catch (Exception ignored) { }
        }
        return o.toString();
    }

    void notifyDisplayState() {
        final String st = getDisplayState();
        act.runOnUiThread(() -> {
            if (web != null) web.evaluateJavascript("window.__disp&&window.__disp(" + st + ")", null);
        });
    }

    // ---------------------------------------------------------------- volume media
    @JavascriptInterface
    public int getAudioVolume(int stream) {
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int v = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        return max > 0 ? Math.round(v * 100f / max) : 0;
    }

    @JavascriptInterface
    public void setAudioVolume(int percent, int stream) {
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int target = Math.round(Math.max(0, Math.min(100, percent)) * max / 100f);
        // pastikan setiap ketukan berpindah minimal satu tingkat
        if (target == cur && percent > getAudioVolume(stream)) target = Math.min(max, cur + 1);
        if (target == cur && percent < getAudioVolume(stream)) target = Math.max(0, cur - 1);
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
    }

    // ---------------------------------------------------------------- lagu yang diputar
    private boolean hasNotificationAccess() {
        String flat = Settings.Secure.getString(act.getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(act.getPackageName());
    }

    private MediaController activeController() {
        if (!hasNotificationAccess()) return null;
        try {
            MediaSessionManager msm = (MediaSessionManager) act.getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> list = msm.getActiveSessions(new ComponentName(act, MediaListener.class));
            if (list == null || list.isEmpty()) return null;
            for (MediaController c : list) {
                PlaybackState st = c.getPlaybackState();
                if (st != null && st.getState() == PlaybackState.STATE_PLAYING) return c;
            }
            return list.get(0);
        } catch (SecurityException e) {
            return null;
        }
    }

    @JavascriptInterface
    public String getNowPlaying() {
        JSONObject o = new JSONObject();
        try {
            o.put("granted", hasNotificationAccess());
            MediaController c = activeController();
            if (c == null) return o.toString();
            MediaMetadata md = c.getMetadata();
            PlaybackState st = c.getPlaybackState();
            String pkg = c.getPackageName();
            o.put("pkg", pkg);
            o.put("app", appLabel(pkg));
            o.put("playing", st != null && st.getState() == PlaybackState.STATE_PLAYING);
            if (md != null) {
                o.put("title", nz(md.getString(MediaMetadata.METADATA_KEY_TITLE)));
                String artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
                if (artist == null) artist = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
                o.put("artist", nz(artist));
                Bitmap art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (art != null) {
                    String key = pkg + "|" + o.optString("title") + "|" + art.getWidth() + "x" + art.getHeight();
                    if (!key.equals(lastArtKey)) {
                        lastArtKey = key;
                        lastArtData = webpData(Bitmap.createScaledBitmap(art, 96, 96, true));
                    }
                    o.put("art", lastArtData);
                }
            }
        } catch (Exception ignored) { }
        return o.toString();
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private String appLabel(String pkg) {
        try {
            PackageManager pm = act.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return String.valueOf(pm.getApplicationLabel(ai));
        } catch (Exception e) { return pkg; }
    }

    @JavascriptInterface
    public void mediaControl(String action) {
        MediaController c = activeController();
        if (c == null) {
            // belum ada sesi musik: kirim tombol media ke sistem (membangunkan pemutar terakhir)
            int code = "next".equals(action) ? KeyEvent.KEYCODE_MEDIA_NEXT
                    : "prev".equals(action) ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
            return;
        }
        MediaController.TransportControls t = c.getTransportControls();
        PlaybackState st = c.getPlaybackState();
        switch (action) {
            case "next": t.skipToNext(); break;
            case "prev": t.skipToPrevious(); break;
            default:
                if (st != null && st.getState() == PlaybackState.STATE_PLAYING) t.pause(); else t.play();
        }
    }

    @JavascriptInterface
    public void openNotificationAccess() {
        try {
            Intent i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
            toast("Aktifkan “Ertiga Launcher” lalu tekan kembali");
        } catch (Exception e) {
            toast("Buka Pengaturan -> Akses notifikasi secara manual");
        }
    }
}
