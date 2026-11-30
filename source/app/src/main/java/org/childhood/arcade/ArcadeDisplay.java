package org.childhood.arcade;

import android.app.Presentation;
import android.content.Context;
import android.content.DialogInterface;
import android.content.MutableContextWrapper;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Display;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;
import org.json.JSONException;
import org.json.JSONObject;

final class ArcadeDisplay implements DisplayManager.DisplayListener {
    private static final int MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT;

    private final MainActivity activity;
    private final DisplayManager displays;
    private final FrameLayout phone;
    private final MutableContextWrapper contentContext;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable retry = new Runnable() {
        @Override public void run() { refresh(false); }
    };
    private FrameLayout content;
    private ExternalDisplayPanel phonePanel;
    private ExternalWindow external;
    private int displayKeptOnPhone = Display.INVALID_DISPLAY;
    private boolean contentReady;
    private boolean hdmiAudio;
    private boolean closed;
    private volatile String status = "{}";
    private final View.OnLayoutChangeListener contentLayout = new View.OnLayoutChangeListener() {
        @Override public void onLayoutChange(View view, int left, int top, int right, int bottom,
                int oldLeft, int oldTop, int oldRight, int oldBottom) {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                updateStatus(availableDisplay());
            }
        }
    };

    ArcadeDisplay(MainActivity activity) {
        this.activity = activity;
        displays = (DisplayManager) activity.getSystemService(Context.DISPLAY_SERVICE);
        hdmiAudio = HdmiAudio.outputAvailable(activity);
        contentContext = new MutableContextWrapper(activity);
        phone = new FrameLayout(activity);
        phone.setBackgroundColor(Color.rgb(16, 15, 12));
        activity.setContentView(phone);
        refresh();
        displays.registerDisplayListener(this, null);
    }

    Context contentContext() { return contentContext; }
    boolean isExternal() { return external != null; }
    boolean handlePhoneKey(KeyEvent event, boolean gamepad) {
        return phonePanel != null && phonePanel.handleNavigationKey(event, gamepad);
    }
    String status() { return status; }
    boolean awaitingExternalWindow() {
        Display available = availableDisplay();
        return external == null && available != null && automaticallyUses(available);
    }

    void setContent(FrameLayout content) {
        this.content = content;
        content.addOnLayoutChangeListener(contentLayout);
        try {
            attachContent();
        } catch (RuntimeException error) {
            if (external == null) throw error;
            Log.w("ArcadeDisplay", "Unable to attach content to the external screen", error);
            moveContent(null);
            updateStatus(availableDisplay());
        }
    }

    void contentReady() {
        contentReady = true;
        refresh();
    }

    void setPreferExternal(boolean enabled) {
        Display display = external == null ? availableDisplay() : external.getDisplay();
        displayKeptOnPhone = enabled || display == null ? Display.INVALID_DISPLAY : display.getDisplayId();
        refresh();
    }

    private boolean automaticallyUses(Display display) {
        return display == null || display.getDisplayId() != displayKeptOnPhone;
    }

    void refresh() { refresh(true); }

    private void refresh(boolean retryIfNeeded) {
        if (closed) return;
        main.removeCallbacks(retry);
        Display available = availableDisplay();
        Display target = automaticallyUses(available) ? available : null;
        int current = external == null ? Display.INVALID_DISPLAY : external.getDisplay().getDisplayId();
        int next = target == null ? Display.INVALID_DISPLAY : target.getDisplayId();
        // When the first attempt cannot open the external window, let the local WebView draw before moving it.
        boolean canMove = content == null || contentReady;
        if (current != next && (target == null || canMove)) switchDisplay(target);
        updateStatus(available);
        // The display service can report a newly connected screen before WindowManager accepts a window.
        if (retryIfNeeded && canMove && target != null && external == null) main.postDelayed(retry, 750);
    }

    private Display availableDisplay() {
        for (Display display : displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            if (display.getDisplayId() != Display.DEFAULT_DISPLAY && display.isValid()
                    && display.getState() != Display.STATE_OFF) return display;
        }
        return null;
    }

    private void switchDisplay(Display target) {
        Display previous = external == null ? null : external.getDisplay();
        ExternalWindow next = target == null ? null : showExternal(target);
        if (external == null && next == null) return;
        if (content != null) activity.pauseForDisplayChange();
        try {
            moveContent(next);
        } catch (RuntimeException error) {
            if (next == null) throw error;
            Log.w("ArcadeDisplay", "Unable to move content to " + target.getName(), error);
            if (external != next) dismissWindow(next);
            moveContent(null);
        }
        if (content != null && previous != null && external == null
                && (!previous.isValid() || previous.getState() == Display.STATE_OFF)) {
            Toast.makeText(activity, "外接屏已断开，已切回手机屏幕", Toast.LENGTH_SHORT).show();
        }
    }

    private ExternalWindow showExternal(Display target) {
        ExternalWindow next = null;
        try {
            final ExternalWindow window = new ExternalWindow(target);
            next = window;
            window.show();
            window.getWindow().setLayout(MATCH_PARENT, MATCH_PARENT);
            window.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface dialog) {
                    if (external != window) return;
                    switchDisplay(null);
                    updateStatus(availableDisplay());
                }
            });
            return window;
        } catch (RuntimeException error) {
            Log.w("ArcadeDisplay", "Unable to show on " + target.getName(), error);
            if (next != null) dismissWindow(next);
            return null;
        }
    }

    private void moveContent(ExternalWindow next) {
        detachContent();
        dismissExternal();
        external = next;
        contentContext.setBaseContext(external == null ? activity : external.getContext());
        if (content != null) {
            activity.prepareWebViewForDisplayChange();
            attachContent();
        }
    }

    private void attachContent() {
        phone.removeAllViews();
        phonePanel = null;
        FrameLayout target = external == null ? phone : external.container;
        target.addView(content, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        if (external == null) return;

        phonePanel = new ExternalDisplayPanel(activity, new View.OnClickListener() {
            @Override public void onClick(View view) { setPreferExternal(false); }
        });
        phonePanel.updateDisplay(external.getDisplay());
        phone.addView(phonePanel, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        phonePanel.requestFocus();
    }

    private void detachContent() {
        if (content != null && content.getParent() instanceof ViewGroup) {
            ((ViewGroup) content.getParent()).removeView(content);
        }
    }

    private void dismissExternal() {
        if (external == null) return;
        ExternalWindow window = external;
        external = null;
        dismissWindow(window);
    }

    private void dismissWindow(ExternalWindow window) {
        window.setOnDismissListener(null);
        try {
            window.dismiss();
        } catch (RuntimeException error) {
            Log.w("ArcadeDisplay", "Unable to dismiss the external window", error);
        }
    }

    void audioDevicesChanged() {
        if (closed) return;
        hdmiAudio = HdmiAudio.outputAvailable(activity);
        updateStatus(availableDisplay());
    }

    private void updateStatus(Display available) {
        if (closed) return;
        if (phonePanel != null && external != null) phonePanel.updateDisplay(external.getDisplay());
        try {
            String updated = new JSONObject()
                    .put("enabled", automaticallyUses(available))
                    .put("available", available != null)
                    .put("active", isExternal())
                    .put("name", isExternal() ? external.getDisplay().getName()
                            : available == null ? "" : available.getName())
                    .put("width", content == null ? 0 : content.getWidth())
                    .put("height", content == null ? 0 : content.getHeight())
                    .put("density", contentContext.getResources().getDisplayMetrics().density)
                    .put("hdmiAudio", hdmiAudio)
                    .toString();
            if (!updated.equals(status)) {
                status = updated;
                if (content != null) activity.displayStatusChanged(isExternal());
            }
        } catch (JSONException error) {
            Log.w("ArcadeDisplay", "Unable to report display status", error);
        }
    }

    @Override public void onDisplayAdded(int id) { refresh(); }
    @Override public void onDisplayRemoved(int id) {
        if (displayKeptOnPhone == id) displayKeptOnPhone = Display.INVALID_DISPLAY;
        refresh();
    }
    @Override public void onDisplayChanged(int id) {
        if (id != Display.DEFAULT_DISPLAY) refresh();
    }

    void close() {
        closed = true;
        main.removeCallbacks(retry);
        displays.unregisterDisplayListener(this);
        if (content != null) content.removeOnLayoutChangeListener(contentLayout);
        detachContent();
        dismissExternal();
    }

    private final class ExternalWindow extends Presentation {
        private FrameLayout container;

        ExternalWindow(Display target) {
            super(activity, target, android.R.style.Theme_Material_Light_NoActionBar);
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            Window window = getWindow();
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            window.setVolumeControlStream(AudioManager.STREAM_MUSIC);
            MainActivity.hideSystemUI(window);
            container = new FrameLayout(getContext());
            container.setBackgroundColor(Color.BLACK);
            setContentView(container);
        }

        @Override public boolean dispatchKeyEvent(KeyEvent event) {
            return activity.handleArcadeKey(event) || super.dispatchKeyEvent(event);
        }

        @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
            return activity.handleArcadeMotion(event) || super.dispatchGenericMotionEvent(event);
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (external != this) return;
            if (focused) MainActivity.hideSystemUI(getWindow());
            else activity.releaseExternalInput();
        }
    }
}
