package tv.notch.nowplaying;

import android.accessibilityservice.AccessibilityService;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a glass "notch" at the top centre of the Home screen while a media session is playing:
 * cover art, title, artist and three bouncing bars. Event driven: window changes from accessibility,
 * playback and metadata changes from the media sessions. Nothing polls.
 */
public class NotchService extends AccessibilityService {
    private static final String TAG = "Notch";
    /** The Home screen the notch belongs to. */
    private static final String HOME = "com.gathin.tvhome";
    private static final int SPOTIFY_GREEN = 0xFF1ED760;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<MediaController> controllers = new ArrayList<>();
    private MediaSessionManager sessions;
    private ComponentName listener;
    private WindowManager wm;
    private LinearLayout pill;
    private ImageView art;
    private TextView title, artist;
    private EqualizerView eq;
    /** Starts true: the service connects at boot or while someone sets it up, both on Home.
     *  The next window change corrects it either way. */
    private boolean homeInFront = true;
    private boolean shown;
    /** The clock screensaver is on: the notch shows over it too, centred above the clock. */
    private boolean dreaming;

    private final BroadcastReceiver dreams = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            dreaming = Intent.ACTION_DREAMING_STARTED.equals(i.getAction());
            Log.d(TAG, "dreaming=" + dreaming);
            if (pill.isAttachedToWindow()) wm.updateViewLayout(pill, params());
            refresh();
            if (!dreaming) { main.removeCallbacks(recheck); main.postDelayed(recheck, 700); }
        }
    };
    private String lastKey = "";
    private Bitmap lastArt;

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { main.post(NotchService.this::refresh); }
        @Override public void onMetadataChanged(MediaMetadata metadata) { main.post(NotchService.this::refresh); }
        @Override public void onSessionDestroyed() { main.post(NotchService.this::rebindSessions); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChanged =
            list -> main.post(this::rebindSessions);

    @Override protected void onServiceConnected() {
        wm = getSystemService(WindowManager.class);
        sessions = getSystemService(MediaSessionManager.class);
        listener = new ComponentName(this, NotchListener.class);
        buildPill();
        IntentFilter f = new IntentFilter(Intent.ACTION_DREAMING_STARTED);
        f.addAction(Intent.ACTION_DREAMING_STOPPED);
        registerReceiver(dreams, f);
        try {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, listener, main);
        } catch (SecurityException e) {
            Log.w(TAG, "notification access not granted: cmd notification allow_listener " + listener.flattenToShortString());
        }
        rebindSessions();
        main.postDelayed(recheck, 500);
    }

    /** The app Android last brought to the front, from the usage record (package names only), or null. */
    private String frontPackage(long sinceMs) {
        try {
            UsageStatsManager usm = getSystemService(UsageStatsManager.class);
            long now = System.currentTimeMillis();
            UsageEvents events = usm.queryEvents(now - sinceMs, now);
            UsageEvents.Event e = new UsageEvents.Event();
            String last = null;
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) last = e.getPackageName();
            }
            return last;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Pressing Home on this TV starts the Google TV launcher, which hands over to our Home at once; that
     *  hand-over sends no window event, so after every change the usage record says who really is in front. */
    private final Runnable recheck = () -> {
        String pkg = frontPackage(6L * 60 * 60 * 1000);
        if (pkg == null) return;
        boolean home = pkg.equals(HOME);
        if (home != homeInFront) { homeInFront = home; Log.d(TAG, "recheck " + pkg + " home=" + home); refresh(); }
    };

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        // System UI (volume bar, toasts) and this app's own window say nothing about which screen is in front.
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui")) return;
        // A screensaver already running when this service starts sent no ACTION_DREAMING_STARTED; its window
        // (android.service.dreams.DreamActivity) says so instead.
        CharSequence cls = e.getClassName();
        if (!dreaming && cls != null && cls.toString().endsWith("DreamActivity")) {
            dreaming = true;
            if (pill.isAttachedToWindow()) wm.updateViewLayout(pill, params());
        }
        boolean home = pkg.equals(HOME);
        if (home != homeInFront) { homeInFront = home; Log.d(TAG, "front " + pkg + " home=" + home); refresh(); }
        main.removeCallbacks(recheck);
        main.postDelayed(recheck, 700);
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        main.removeCallbacks(recheck);
        try { unregisterReceiver(dreams); } catch (RuntimeException ignored) { }
        try { sessions.removeOnActiveSessionsChangedListener(sessionsChanged); } catch (RuntimeException ignored) { }
        for (MediaController c : controllers) c.unregisterCallback(callback);
        controllers.clear();
        if (pill != null && pill.isAttachedToWindow()) wm.removeView(pill);
        super.onDestroy();
    }

    private void rebindSessions() {
        for (MediaController c : controllers) c.unregisterCallback(callback);
        controllers.clear();
        try {
            controllers.addAll(sessions.getActiveSessions(listener));
        } catch (SecurityException e) {
            Log.w(TAG, "no media session access yet");
        }
        for (MediaController c : controllers) c.registerCallback(callback, main);
        Log.d(TAG, "sessions " + controllers.size());
        refresh();
    }

    private MediaController playing() {
        for (MediaController c : controllers) {
            PlaybackState s = c.getPlaybackState();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING && c.getMetadata() != null) return c;
        }
        return null;
    }

    private void refresh() {
        MediaController c = playing();
        if (c == null || !(homeInFront || dreaming)) { Log.d(TAG, "hide playing=" + (c != null) + " home=" + homeInFront); hide(); return; }
        MediaMetadata m = c.getMetadata();
        String t = text(m, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        String a = text(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        if (TextUtils.isEmpty(t)) { hide(); return; }
        String key = c.getPackageName() + "|" + t + "|" + a;
        // Spotify sends the title first and the cover a moment later under the same title: take the cover
        // whenever it arrives, not only when the song changes.
        Bitmap b = bitmap(m);
        if (b != null && b != lastArt) { lastArt = b; art.setImageBitmap(b); }
        if (!key.equals(lastKey)) {
            lastKey = key;
            if (b == null) { lastArt = null; art.setImageDrawable(appIcon(c.getPackageName())); }
            title.setText(t);
            artist.setText(a);
            artist.setVisibility(TextUtils.isEmpty(a) ? View.GONE : View.VISIBLE);
            if (shown) { // a new song while showing: a quick soft pulse instead of a full entrance
                pill.animate().cancel();
                pill.setScaleX(0.96f); pill.setScaleY(0.96f);
                pill.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new OvershootInterpolator(2f)).start();
            }
        }
        show();
    }

    private void show() {
        if (!pill.isAttachedToWindow()) wm.addView(pill, params());
        eq.setRunning(true);
        if (shown) return;
        shown = true;
        pill.animate().cancel();
        pill.setVisibility(View.VISIBLE);
        pill.setAlpha(0f);
        pill.setScaleX(0.35f);
        pill.setScaleY(0.7f);
        pill.setTranslationY(-dp(10));
        pill.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(420).setInterpolator(new OvershootInterpolator(1.1f)).start();
    }

    private void hide() {
        if (!shown) return;
        shown = false;
        lastKey = "";
        eq.setRunning(false);
        pill.animate().cancel();
        pill.animate().alpha(0f).scaleX(0.35f).scaleY(0.7f).translationY(-dp(10))
                .setDuration(220).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> { if (!shown) pill.setVisibility(View.GONE); }).start();
    }

    private WindowManager.LayoutParams params() {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        // In the launcher's header row, centred in the gap between the Romanian date ("DUMINICĂ 6 DECEMBRIE"
        // ends near x=840 px of 1920) and the Inputs pill (starts near x=1278 px): its middle sits 50 dp right
        // of the screen's centre, level with the Inputs pill, and the widths below keep it about 160 dp wide.
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.x = dreaming ? 0 : dp(50);
        p.y = dp(37);
        return p;
    }

    private void buildPill() {
        pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(5), dp(5), dp(12), dp(5));
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0xE6141110);              // warm near-black glass
        glass.setCornerRadius(dp(22));
        glass.setStroke(Math.max(1, dp(1) / 2 + 1), 0x2EFFFFFF); // hairline rim
        pill.setBackground(glass);
        pill.setElevation(dp(6));
        pill.setVisibility(View.GONE);

        art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(17)); }
        });
        art.setClipToOutline(true);
        pill.addView(art, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.leftMargin = dp(8);
        tp.rightMargin = dp(8);
        title = label(13, Color.WHITE, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        artist = label(11, 0xB3FFFFFF, Typeface.create("sans-serif", Typeface.NORMAL));
        title.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        title.setMarqueeRepeatLimit(-1);
        title.setHorizontalFadingEdgeEnabled(true);
        title.setSelected(true); // a marquee only runs while selected; the overlay never takes focus
        texts.addView(title);
        texts.addView(artist);
        pill.addView(texts, tp);

        eq = new EqualizerView(this, SPOTIFY_GREEN);
        pill.addView(eq, new LinearLayout.LayoutParams(dp(12), dp(16)));
    }

    private TextView label(int sp, int color, Typeface face) {
        TextView v = new TextView(this);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setMaxWidth(dp(84));
        v.setIncludeFontPadding(false);
        v.setPadding(0, 0, 0, dp(1));
        return v;
    }

    private static String text(MediaMetadata m, String key, String fallback) {
        CharSequence v = m.getText(key);
        if (TextUtils.isEmpty(v)) v = m.getText(fallback);
        return v == null ? "" : v.toString();
    }

    private static Bitmap bitmap(MediaMetadata m) {
        String[] keys = {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON};
        for (String k : keys) {
            Bitmap b = m.getBitmap(k);
            if (b != null) return b;
        }
        return null;
    }

    private Drawable appIcon(String pkg) {
        try { return getPackageManager().getApplicationIcon(pkg); } catch (Exception e) { return null; }
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
