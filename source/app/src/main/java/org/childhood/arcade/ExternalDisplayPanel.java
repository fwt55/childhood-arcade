package org.childhood.arcade;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class ExternalDisplayPanel extends ScrollView {
    private static final int MATCH = LayoutParams.MATCH_PARENT;
    private static final int WRAP = LayoutParams.WRAP_CONTENT;
    private static final int CARD = 0xff13110f;
    private static final int DEVICE = 0xff1b1816;
    private static final int BORDER = 0xff39312a;
    private static final int INK = 0xffded5ca;
    private static final int MUTED = 0xffa99d92;
    private static final int BUTTON = 0xff332720;
    private static final int FOCUS = 0xffd8ab69;

    private final FrameLayout stage;
    private final LinearLayout card;
    private final TextView displayName;
    private final TextView resolution;
    private final LinearLayout footer;
    private final TextView hint;
    private final Button back;

    ExternalDisplayPanel(Context context, View.OnClickListener returnToPhone) {
        super(context);
        setFillViewport(true);
        setFocusableInTouchMode(true);
        setDescendantFocusability(FOCUS_BEFORE_DESCENDANTS);
        setBackgroundColor(Color.BLACK);

        stage = new FrameLayout(context);
        stage.setPadding(dp(20), dp(24), dp(20), dp(24));
        addView(stage, new LayoutParams(MATCH, WRAP));

        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24), dp(20), dp(24), dp(20));
        GradientDrawable surface = rounded(CARD, 24);
        surface.setStroke(dp(1), BORDER);
        card.setBackground(surface);
        stage.addView(card, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER));

        LinearLayout brand = new LinearLayout(context);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(context);
        logo.setImageResource(context.getApplicationInfo().icon);
        logo.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        brand.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView brandName = text("童年游戏厅", 15, MUTED, true);
        LinearLayout.LayoutParams brandLabel = new LinearLayout.LayoutParams(WRAP, WRAP);
        brandLabel.setMarginStart(dp(9));
        brand.addView(brandName, brandLabel);
        addRow(brand, 0);

        addRow(text("正在外接屏显示", 28, INK, true), 14);

        LinearLayout device = new LinearLayout(context);
        device.setGravity(Gravity.CENTER_VERTICAL);
        device.setPadding(dp(14), dp(9), dp(14), dp(9));
        device.setBackground(rounded(DEVICE, 13));
        View connected = new View(context);
        connected.setBackground(rounded(0xff71ad8d, 5));
        connected.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        device.addView(connected, new LinearLayout.LayoutParams(dp(9), dp(9)));
        LinearLayout deviceDetails = new LinearLayout(context);
        deviceDetails.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams details = new LinearLayout.LayoutParams(0, WRAP, 1);
        details.setMarginStart(dp(11));
        device.addView(deviceDetails, details);
        displayName = text("外接显示器", 16, INK, true);
        displayName.setMaxLines(2);
        displayName.setEllipsize(TextUtils.TruncateAt.END);
        deviceDetails.addView(displayName);
        resolution = text("", 13, MUTED, false);
        deviceDetails.addView(resolution);
        addRow(device, 12);

        footer = new LinearLayout(context);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        hint = text("保持此页打开，即可用手柄操作外屏。", 13, MUTED, false);
        footer.addView(hint, new LinearLayout.LayoutParams(0, WRAP, 1));

        back = new Button(context);
        back.setFocusableInTouchMode(true);
        back.setText("切回手机屏幕");
        back.setTextColor(INK);
        back.setTextSize(15);
        back.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        back.setAllCaps(false);
        back.setMinHeight(dp(48));
        back.setMinimumHeight(dp(48));
        back.setPadding(dp(19), dp(8), dp(19), dp(8));
        back.setStateListAnimator(null);
        GradientDrawable focused = rounded(BUTTON, 13);
        focused.setStroke(dp(2), FOCUS);
        StateListDrawable backgrounds = new StateListDrawable();
        backgrounds.addState(new int[] { android.R.attr.state_focused }, focused);
        backgrounds.addState(new int[0], rounded(BUTTON, 13));
        back.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26d8ab69), backgrounds, null));
        back.setOnClickListener(returnToPhone);
        LinearLayout.LayoutParams button = new LinearLayout.LayoutParams(WRAP, WRAP);
        button.setMarginStart(dp(14));
        footer.addView(back, button);
        addRow(footer, 16);
    }

    boolean handleNavigationKey(KeyEvent event, boolean gamepad) {
        int key = event.getKeyCode();
        int action = event.getAction();
        if (!gamepad && key >= KeyEvent.KEYCODE_DPAD_UP && key <= KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (action == KeyEvent.ACTION_DOWN) back.requestFocus();
            return true;
        }
        if (!back.isFocused() || (key != KeyEvent.KEYCODE_DPAD_CENTER
                && key != KeyEvent.KEYCODE_ENTER && key != KeyEvent.KEYCODE_NUMPAD_ENTER
                && key != KeyEvent.KEYCODE_BUTTON_A)) return false;
        if (action == KeyEvent.ACTION_DOWN) back.onKeyDown(KeyEvent.KEYCODE_DPAD_CENTER, event);
        else if (action == KeyEvent.ACTION_UP) back.onKeyUp(KeyEvent.KEYCODE_DPAD_CENTER, event);
        return true;
    }

    void updateDisplay(Display display) {
        String name = display.getName();
        setTextIfChanged(displayName, TextUtils.isEmpty(name) ? "外接显示器" : name);
        Point size = new Point();
        display.getRealSize(size);
        String dimensions = size.x > 0 && size.y > 0 ? size.x + " × " + size.y : "";
        setTextIfChanged(resolution, dimensions);
        resolution.setVisibility(dimensions.isEmpty() ? GONE : VISIBLE);
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int available = MeasureSpec.getSize(widthMeasureSpec) - stage.getPaddingLeft() - stage.getPaddingRight();
        int cardWidth = Math.min(dp(516), Math.max(0, available));
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) cardWidth = dp(516);
        card.getLayoutParams().width = cardWidth;

        boolean stack = cardWidth < dp(365) || getResources().getConfiguration().fontScale >= 1.35f;
        int orientation = stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL;
        if (footer.getOrientation() != orientation) {
            footer.setOrientation(orientation);
            hint.setLayoutParams(new LinearLayout.LayoutParams(stack ? MATCH : 0, WRAP, stack ? 0 : 1));
            LinearLayout.LayoutParams button = new LinearLayout.LayoutParams(stack ? MATCH : WRAP, WRAP);
            button.topMargin = stack ? dp(10) : 0;
            button.setMarginStart(stack ? 0 : dp(14));
            back.setLayoutParams(button);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private void addRow(View view, int gap) {
        LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(MATCH, WRAP);
        row.topMargin = dp(gap);
        card.addView(view, row);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private void setTextIfChanged(TextView view, String value) {
        if (!TextUtils.equals(view.getText(), value)) view.setText(value);
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
