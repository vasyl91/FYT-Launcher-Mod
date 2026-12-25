package com.android.launcher66;

import android.content.ComponentName;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * The launcher's own icon "Settings", a house with a gear at the corner, in the chosen icon shape and in the two colours of
 * a themed icon (the owner, 2026-12-25: a shape cut the gear).
 *
 * <p>The rules:
 * <ul>
 *   <li><b>The shape is that of the ground under the house. The gear stands over its edge and is never cut</b>, as in the
 *       picture of the app (mipmap/ic_settings), whose places and sizes these are.</li>
 *   <li>Without a shape and without colours of a theme the icon is that picture and nothing here is drawn.</li>
 *   <li>In two colours the gear has a rim in the colour of the ground, so that it is seen apart from the house and on the
 *       wallpaper beside the shape.</li>
 * </ul>
 * It is drawn from lines at any size: no file is read for it and no picture is kept.
 */
final class SettingsIcon extends Drawable {
    /** SettingsActivity by its name, so that asking does not load the settings' classes while the launcher starts. */
    static final String ACTIVITY = "com.android.launcher66.settings.SettingsActivity";

    /** All sizes are in the pixels of the largest picture of the app. */
    private static final float SIDE = 192, MIDDLE = SIDE / 2;
    private static final float DISC = 93;
    private static final float GEAR_X = 143.7f, GEAR_Y = 51;
    private static final int BLUE = 0xFF0087FF;

    /** Made when the icon is first drawn: {@link #is} is asked for every icon while the launcher starts. */
    private static final class Lines {
        static final Path HOUSE = house();
        static final Path GEAR = gear();
    }

    @Nullable
    private static Path sSystem;

    private final State mState;
    private final Path mGround = new Path();
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLayer = new Paint();

    SettingsIcon(@Nullable IconColors colors) {
        this(new State(colors, LegacyIcons.NONE));
    }

    private SettingsIcon(State state) {
        mState = state;
        ground();
    }

    static boolean is(@Nullable ComponentName app) {
        return app != null && ACTIVITY.equals(app.getClassName());
    }

    /** The same icon on a ground of this shape. */
    SettingsIcon in(String shape) {
        return new SettingsIcon(new State(mState.colors, shape));
    }

    /** In two colours; else as the app's own picture, a gear in greys and a blue house on white. */
    boolean themed() {
        return mState.colors != null;
    }

    /** For a sample that follows the picker; an icon that others may share keeps its colours. */
    void recolor(IconColors colors) {
        mState.colors = colors;
        invalidateSelf();
    }

    /** The same for its shape. */
    SettingsIcon reshape(String shape) {
        mState.shape = shape;
        ground();
        invalidateSelf();
        return this;
    }

    private void ground() {
        mGround.reset();
        if (!LegacyIcons.NONE.equals(mState.shape)) {
            // As large as the grounds of the icons beside it: a pack's fill the icon, the app's own leaves a rim
            IconStyle.outline(mGround, mState.shape, MIDDLE, MIDDLE, themed() ? MIDDLE : DISC);
        } else if (themed()) {
            mGround.set(system());
        } else {
            mGround.addCircle(MIDDLE, MIDDLE, DISC, Path.Direction.CW);
        }
    }

    /** The outline the system gives to the icons that have none of their own. */
    private static synchronized Path system() {
        if (sSystem == null) {
            Path mask = new Path(new AdaptiveIconDrawable(new ColorDrawable(Color.WHITE), null).getIconMask());
            if (mask.isEmpty()) mask.addCircle(50, 50, 50, Path.Direction.CW);
            Matrix scale = new Matrix();
            // The system describes it in a square of 100
            scale.setScale(SIDE / 100, SIDE / 100);
            mask.transform(scale);
            sSystem = mask;
        }
        return sSystem;
    }

    private static Path house() {
        Path house = new Path();
        house.moveTo(49.5f, 91);
        house.lineTo(96, 53);
        house.lineTo(142.5f, 91);
        house.moveTo(64, 58.5f);
        house.lineTo(64, 79);
        house.moveTo(64, 110.5f);
        house.lineTo(64, 134.5f);
        house.lineTo(128, 134.5f);
        house.lineTo(128, 110.5f);
        return house;
    }

    /** Six teeth round a body, its middle at 0, 0. */
    private static Path gear() {
        float body = 34, top = 47.5f, foot = 9.9f, tip = 8.7f;
        android.graphics.RectF round = new android.graphics.RectF(-body, -body, body, body);
        float half = (float) Math.toDegrees(Math.asin(foot / body));
        Path gear = new Path();
        for (int i = 0; i < 6; i++) {
            float middle = -90 + 60 * i;
            double angle = Math.toRadians(middle);
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            if (i == 0) gear.arcTo(round, middle - half, 0.01f, true);
            gear.lineTo(top * cos + tip * sin, top * sin - tip * cos);
            gear.lineTo(top * cos - tip * sin, top * sin + tip * cos);
            gear.arcTo(round, middle + half, 60 - 2 * half);
        }
        gear.close();
        return gear;
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect bounds = getBounds();
        if (bounds.isEmpty()) return;
        int side = Math.min(bounds.width(), bounds.height());
        boolean layer = mLayer.getAlpha() < 255 || mLayer.getColorFilter() != null;
        int kept = layer ? canvas.saveLayer(bounds.left, bounds.top, bounds.right, bounds.bottom, mLayer) : canvas.save();
        canvas.translate(bounds.exactCenterX() - side / 2f, bounds.exactCenterY() - side / 2f);
        canvas.scale(side / SIDE, side / SIDE);
        IconColors colors = mState.colors;
        int paper = colors == null ? Color.WHITE : colors.paper();
        fill(paper);
        canvas.drawPath(mGround, mPaint);
        line(colors == null ? BLUE : colors.ink(), 12.5f);
        canvas.drawPath(Lines.HOUSE, mPaint);
        canvas.translate(GEAR_X, GEAR_Y);
        if (colors == null) {
            // A soft shadow, and the edge that sets the light gear off from the white ground
            line(0x14000000, 5);
            canvas.drawPath(Lines.GEAR, mPaint);
            line(0x59606060, 1.6f);
            canvas.drawPath(Lines.GEAR, mPaint);
            fill(Color.WHITE);
            mPaint.setShader(new LinearGradient(0, -48, 0, 48, 0xFFC6C6C6, 0xFF9B9B9B, Shader.TileMode.CLAMP));
            canvas.drawPath(Lines.GEAR, mPaint);
            mPaint.setShader(null);
        } else {
            line(paper, 7);
            canvas.drawPath(Lines.GEAR, mPaint);
            fill(colors.ink());
            canvas.drawPath(Lines.GEAR, mPaint);
        }
        line(paper, 6.3f);
        canvas.drawCircle(0, 0, 24.7f, mPaint);
        fill(paper);
        canvas.drawCircle(0, 0, 9.7f, mPaint);
        canvas.restoreToCount(kept);
    }

    private void fill(int color) {
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
    }

    private void line(int color, float width) {
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(width);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        mPaint.setStrokeJoin(Paint.Join.ROUND);
        mPaint.setColor(color);
    }

    @Override
    public void setAlpha(int alpha) {
        mLayer.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return mLayer.getAlpha();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter filter) {
        mLayer.setColorFilter(filter);
        invalidateSelf();
    }

    @Nullable
    @Override
    public ColorFilter getColorFilter() {
        return mLayer.getColorFilter();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public ConstantState getConstantState() {
        return mState;
    }

    private static final class State extends ConstantState {
        @Nullable
        private IconColors colors;
        private String shape;

        State(@Nullable IconColors colors, String shape) {
            this.colors = colors;
            this.shape = shape;
        }

        @NonNull
        @Override
        public Drawable newDrawable() {
            return new SettingsIcon(new State(colors, shape));
        }

        @Override
        public int getChangingConfigurations() {
            return 0;
        }
    }
}
