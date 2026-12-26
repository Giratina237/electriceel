package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * TV-friendly gradient slider controlled via D-pad Left/Right or pointer drag.
 */
public class GradientSliderView extends View {
    public interface OnValueChangedListener {
        void onValueChanged(int value, boolean fromUser);
    }

    private final Paint mTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mThumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mThumbBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFocusRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mTrackRect = new RectF();
    private final RectF mFocusRect = new RectF();

    private int mMin = 0;
    private int mMax = 100;
    private int mStep = 5;
    private int mValue = 50;
    private int[] mGradientColors;
    private int mAccentColor = 0xFF5865F2;
    private boolean mLightMode;
    private OnValueChangedListener mListener;

    public GradientSliderView(Context context) {
        this(context, null);
    }

    public GradientSliderView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setFocusable(true);

        float dp = context.getResources().getDisplayMetrics().density;
        mThumbBorderPaint.setStyle(Paint.Style.STROKE);
        mThumbBorderPaint.setStrokeWidth(2f * dp);

        mFocusRingPaint.setStyle(Paint.Style.STROKE);
        mFocusRingPaint.setStrokeWidth(2f * dp);
    }

    public void setOnValueChangedListener(@Nullable OnValueChangedListener listener) {
        mListener = listener;
    }

    public void setRange(int min, int max, int step) {
        mMin = min;
        mMax = Math.max(min + 1, max);
        mStep = Math.max(1, step);
        mValue = clamp(mValue);
        invalidate();
    }

    public void setValue(int value) {
        int clamped = clamp(value);
        if (clamped != mValue) {
            mValue = clamped;
            invalidate();
        }
    }

    public int getValue() {
        return mValue;
    }

    public void setGradientColors(@Nullable int[] colors) {
        mGradientColors = colors;
        rebuildShader();
        invalidate();
    }

    public void setAccentColor(int accentColor) {
        mAccentColor = accentColor;
        invalidate();
    }

    public void setLightMode(boolean lightMode) {
        mLightMode = lightMode;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildShader();
    }

    private void rebuildShader() {
        if (getWidth() <= 0 || mGradientColors == null || mGradientColors.length < 2) {
            mTrackPaint.setShader(null);
            return;
        }
        float pad = getResources().getDisplayMetrics().density * 10f;
        mTrackPaint.setShader(new LinearGradient(
                pad, 0, Math.max(pad + 1f, getWidth() - pad), 0,
                mGradientColors, null, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float dp = getResources().getDisplayMetrics().density;
        float hPad = 10f * dp;
        float trackHeight = 10f * dp;
        float cy = h / 2f;
        mTrackRect.set(hPad, cy - trackHeight / 2f, w - hPad, cy + trackHeight / 2f);

        float ratio = (mValue - mMin) / (float) (mMax - mMin);
        float thumbX = mTrackRect.left + ratio * mTrackRect.width();

        if (mGradientColors != null && mGradientColors.length >= 2) {
            canvas.drawRoundRect(mTrackRect, trackHeight / 2f, trackHeight / 2f, mTrackPaint);
        } else {
            mTrackPaint.setColor(mLightMode ? 0x26000000 : 0x2FFFFFFF);
            canvas.drawRoundRect(mTrackRect, trackHeight / 2f, trackHeight / 2f, mTrackPaint);

            mFillPaint.setColor(mAccentColor);
            RectF fill = new RectF(mTrackRect.left, mTrackRect.top, thumbX, mTrackRect.bottom);
            canvas.drawRoundRect(fill, trackHeight / 2f, trackHeight / 2f, mFillPaint);
        }

        if (hasFocus()) {
            mFocusRect.set(mTrackRect.left - 3f * dp, mTrackRect.top - 3f * dp,
                    mTrackRect.right + 3f * dp, mTrackRect.bottom + 3f * dp);
            mFocusRingPaint.setColor(mLightMode ? 0xFF0F0F0F : Color.WHITE);
            canvas.drawRoundRect(mFocusRect, (trackHeight + 6f * dp) / 2f, (trackHeight + 6f * dp) / 2f, mFocusRingPaint);
        }

        float thumbRadius = hasFocus() ? 9f * dp : 7f * dp;
        mThumbPaint.setColor(hasFocus() ? (mLightMode ? 0xFF0F0F0F : Color.WHITE) : mAccentColor);
        // Focused, white (dark when light) in its ring, its edge as at rest: the accent never marks the focus
        mThumbBorderPaint.setColor(mLightMode ? Color.WHITE : 0xFF141414);
        canvas.drawCircle(thumbX, cy, thumbRadius, mThumbPaint);
        canvas.drawCircle(thumbX, cy, thumbRadius, mThumbBorderPaint);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            updateValueFromUser(mValue - mStep);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            updateValueFromUser(mValue + mStep);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestFocus();
                getParent().requestDisallowInterceptTouchEvent(true);
            case MotionEvent.ACTION_MOVE:
                float dp = getResources().getDisplayMetrics().density;
                float hPad = 10f * dp;
                float span = Math.max(1f, getWidth() - 2f * hPad);
                float ratio = Math.max(0f, Math.min(1f, (event.getX() - hPad) / span));
                updateValueFromUser(Math.round(mMin + ratio * (mMax - mMin)));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void updateValueFromUser(int candidate) {
        int clamped = clamp(candidate);
        if (clamped != mValue) {
            mValue = clamped;
            invalidate();
            if (mListener != null) {
                mListener.onValueChanged(mValue, true);
            }
        }
    }

    private int clamp(int value) {
        return Math.max(mMin, Math.min(mMax, value));
    }
}
