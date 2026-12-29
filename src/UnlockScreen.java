package in.kaushik.spendtap;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.IntConsumer;

final class UnlockScreen extends ScrollView {
    private static final int WHITE = 0xfff5f2ff;
    private final LinearLayout themePicker;
    private final ThemeIconButton sun;
    private final ThemeIconButton moon;
    private final TextView heading;
    private final TextView subtitle;
    private final TextView authenticationHint;

    UnlockScreen(Context context, Runnable unlock, IntConsumer chooseTheme) {
        super(context);
        setFillViewport(true);
        setClipToPadding(false);

        LinearLayout page = column();
        page.setPadding(dp(22), dp(12), dp(22), dp(28));
        addView(page, new FrameLayout.LayoutParams(-1, -2));

        themePicker = new LinearLayout(context);
        themePicker.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams pickerParams = new LinearLayout.LayoutParams(-2, -2);
        pickerParams.gravity = Gravity.END;
        page.addView(themePicker, pickerParams);
        sun = new ThemeIconButton(context, true, "Light mode", () -> chooseTheme.accept(1));
        moon = new ThemeIconButton(context, false, "Dark mode", () -> chooseTheme.accept(2));
        themePicker.addView(sun, new LinearLayout.LayoutParams(dp(46), dp(42)));
        themePicker.addView(moon, new LinearLayout.LayoutParams(dp(46), dp(42)));

        LinearLayout center = column();
        center.setGravity(Gravity.CENTER);
        center.setPadding(0, dp(24), 0, dp(16));
        page.addView(center, new LinearLayout.LayoutParams(-1, -2, 1));

        heading = label("SpendTap", 34, true);
        subtitle = label("Your private spending tracker", 15, false);
        center.addView(heading);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
        subParams.topMargin = dp(4);
        center.addView(subtitle, subParams);

        LinearLayout card = column();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(24), dp(28), dp(24), dp(24));
        GradientDrawable gradient = new GradientDrawable(
                GradientDrawable.Orientation.TR_BL, new int[]{0xff504286, 0xff242648, 0xff171a35});
        gradient.setCornerRadius(dp(30));
        gradient.setStroke(Math.max(1, dp(1)), 0x26ffffff);
        card.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x33ffffff), gradient, rounded(0xffffffff, 30)));
        card.setElevation(dp(8));
        card.setFocusable(true);
        card.setContentDescription("Retry authentication");
        card.setFilterTouchesWhenObscured(true);
        card.setOnClickListener(view -> unlock.run());
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                Math.min(dp(392), context.getResources().getDisplayMetrics().widthPixels - dp(52)), -2);
        cardParams.topMargin = dp(26);
        center.addView(card, cardParams);

        ImageView brand = new ImageView(context);
        brand.setImageResource(computeIcon(context));
        brand.setBackground(rounded(0xff232656, 20));
        brand.setClipToOutline(true);
        card.addView(brand, new LinearLayout.LayoutParams(dp(72), dp(72)));

        TextView cardTitle = label("Private ledger", 22, true);
        cardTitle.setTextColor(WHITE);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(20);
        card.addView(cardTitle, titleParams);

        authenticationHint = label("Use fingerprint or screen lock", 14, false);
        authenticationHint.setTextColor(0xffd9d5f1);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.topMargin = dp(4);
        card.addView(authenticationHint, hintParams);

        TextView badge = label("AES-256  ·  Offline only", 11, true);
        badge.setTextColor(0xffc0f59f);
        badge.setLetterSpacing(0.06f);
        badge.setBackground(rounded(0x1fc0f59f, 20));
        badge.setPadding(dp(12), dp(5), dp(12), dp(5));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(-2, -2);
        badgeParams.topMargin = dp(18);
        card.addView(badge, badgeParams);
    }

    void showAuthenticationRetry() {
        authenticationHint.setText("Tap to try again");
    }

    void setDarkMode(boolean dark) {
        themePicker.setBackground(rounded(dark ? 0xff25283c : 0xffe9e7f5, 25));
        styleThemeButton(sun, !dark, dark);
        styleThemeButton(moon, dark, dark);
        heading.setTextColor(dark ? WHITE : 0xff1b203b);
        subtitle.setTextColor(dark ? 0xffb3b6cd : 0xff565b77);
    }

    private void styleThemeButton(ThemeIconButton button, boolean selected, boolean dark) {
        int fill = selected ? (dark ? 0xffcbc1f9 : 0xffffffff) : 0x00000000;
        button.setBackground(ripple(fill, 21));
        button.setIconColor(selected || !dark ? 0xff29254a : 0xffe5dfff);
        button.setSelected(selected);
    }

    private final class ThemeIconButton extends View {
        private final boolean isSun;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path moonPath = new Path();

        ThemeIconButton(Context context, boolean isSun, String description, Runnable action) {
            super(context);
            this.isSun = isSun;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setContentDescription(description);
            setClickable(true);
            setFocusable(true);
            setFilterTouchesWhenObscured(true);
            setOnClickListener(view -> action.run());
        }

        void setIconColor(int color) {
            paint.setColor(color);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float size = Math.min(w, h) * 0.48f;
            float cx = w / 2f, cy = h / 2f;
            float s = size / 24f;
            paint.setStrokeWidth(Math.max(1.8f, 1.9f * s * getResources().getDisplayMetrics().density / 1.15f));
            canvas.save();
            canvas.translate(cx - 12f * s, cy - 12f * s);
            if (isSun) {
                canvas.drawCircle(12f * s, 12f * s, 4.6f * s, paint);
                float[][] rays = {
                        {12, 2.2f, 12, 4.4f}, {12, 19.6f, 12, 21.8f},
                        {2.2f, 12, 4.4f, 12}, {19.6f, 12, 21.8f, 12},
                        {5.1f, 5.1f, 6.6f, 6.6f}, {17.4f, 17.4f, 18.9f, 18.9f},
                        {5.1f, 18.9f, 6.6f, 17.4f}, {17.4f, 6.6f, 18.9f, 5.1f}
                };
                for (float[] r : rays) {
                    canvas.drawLine(r[0] * s, r[1] * s, r[2] * s, r[3] * s, paint);
                }
            } else {
                moonPath.reset();
                moonPath.moveTo(20.6f * s, 13.6f * s);
                moonPath.arcTo(3.2f * s, 3.2f * s, 21.0f * s, 21.0f * s, 10f, 255f, false);
                moonPath.arcTo(10.8f * s, 1.8f * s, 23.8f * s, 14.8f * s, 200f, -110f, false);
                moonPath.close();
                canvas.drawPath(moonPath, paint);
            }
            canvas.restore();
        }
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView label(String text, int size, boolean bold) {
        TextView label = new TextView(getContext());
        label.setText(text);
        label.setTextSize(size);
        label.setGravity(Gravity.CENTER);
        label.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return label;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private RippleDrawable ripple(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x337872ba), rounded(color, radius),
                rounded(0xffffffff, radius));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // The build does not generate an R class. Use the existing launcher icon.
    private static int computeIcon(Context context) {
        return context.getApplicationInfo().icon;
    }
}