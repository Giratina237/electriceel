/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build.VERSION;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;
import androidx.core.content.ContextCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.leanback.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarHeatmap;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment;

import java.util.ArrayList;
import java.util.List;

import static androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP;

/**
 * Replacement of SeekBar, has two bar heights and two thumb size when focused/not_focused.
 * The widget does not deal with KeyEvent, it's client's responsibility to set a key listener.
 * @hide
 */
@RestrictTo(LIBRARY_GROUP)
public final class SeekBar extends View {
    /**
     * @hide
     */
    @RestrictTo(LIBRARY_GROUP)
    public abstract static class AccessibilitySeekListener {
        /**
         * Called to perform AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD
         */
        public abstract boolean onAccessibilitySeekForward();
        /**
         * Called to perform AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD
         */
        public abstract boolean onAccessibilitySeekBackward();
        /**
         * Touch event handling
         */
        public abstract boolean onAccessibilitySeekProgress(int progress);
    }

    /**
     * Listener for pointer / touch scrubbing on the seek bar.
     */
    public interface OnTouchSeekListener {
        void onTouchSeekStart();
        void onTouchSeekProgress(int progress);
        void onTouchSeekStop(boolean cancelled);
    }

    private static class SeekBarRectangle {
        public final RectF rect = new RectF();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    }

    private final RectF mProgressRect = new RectF();
    private final RectF mSecondProgressRect = new RectF();
    private final RectF mBackgroundRect = new RectF();
    private final Paint mSecondProgressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mProgressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mKnobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int mProgress;
    private int mSecondProgress;
    private int mMax;
    private int mKnobx;

    private int mActiveRadius;
    private int mBarHeight;
    private int mActiveBarHeight;
    private final List<SeekBarRectangle> mSeekBarRectangles = new ArrayList<>();
    /**
     * How sharp the curve of the most replayed graph is between its points (a cardinal spline's): a peak dips a little on either side
     */
    private static final float HEATMAP_TENSION = 0.2f;
    private final Paint mHeatmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mHeatmapPath = new Path();
    @Nullable
    private SeekBarHeatmap mHeatmap;
    private int mHeatmapHeight;

    private AccessibilitySeekListener mAccessibilitySeekListener;
    @Nullable
    private OnTouchSeekListener mOnTouchSeekListener;

    public SeekBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        mScaledTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        mBackgroundPaint.setColor(Color.GRAY);
        mSecondProgressPaint.setColor(Color.LTGRAY);
        mProgressPaint.setColor(Color.RED);
        mKnobPaint.setColor(Color.WHITE);
        mBarHeight = context.getResources().getDimensionPixelSize(
                R.dimen.lb_playback_transport_progressbar_bar_height);
        mActiveBarHeight = context.getResources().getDimensionPixelSize(
                R.dimen.lb_playback_transport_progressbar_active_bar_height);
        mActiveRadius = context.getResources().getDimensionPixelSize(
                R.dimen.lb_playback_transport_progressbar_active_radius);
        mHeatmapPaint.setColor(ContextCompat.getColor(context, com.liskovsoft.smartyoutubetv2.tv.R.color.player_heatmap));
        mHeatmapHeight = context.getResources().getDimensionPixelSize(com.liskovsoft.smartyoutubetv2.tv.R.dimen.player_heatmap_height);
    }

    /**
     * YouTube's "Most replayed" graph above the bar, from its middle (where it stays, focused or not) up, under the bar, the knob and
     * the segments. Null takes it away.
     */
    public void setHeatmap(@Nullable SeekBarHeatmap heatmap) {
        mHeatmap = heatmap;
        calculateHeatmap();
        invalidate();
    }

    /**
     * Set the height in pixels of the most replayed graph's highest point above the middle of the bar. It may reach past the top of the
     * view: its parents don't clip it.
     */
    public void setHeatmapHeight(int height) {
        mHeatmapHeight = height;
        calculateHeatmap();
        invalidate();
    }

    /**
     * Set radius in pixels for thumb when SeekBar is focused.
     */
    public void setActiveRadius(int radius) {
        mActiveRadius = radius;
        calculate();
        calculateHeatmap();
    }

    /**
     * Set color of the bar background (track).
     */
    public void setTrackColor(int color) {
        mBackgroundPaint.setColor(color);
        invalidate();
    }

    /**
     * Set horizontal bar height in pixels when SeekBar is not focused.
     */
    public void setBarHeight(int barHeight) {
        mBarHeight = barHeight;
        calculate();
    }

    /**
     * Set horizontal bar height in pixels when SeekBar is focused.
     */
    public void setActiveBarHeight(int activeBarHeight) {
        mActiveBarHeight = activeBarHeight;
        calculate();
    }

    @Override
    protected void onFocusChanged(boolean gainFocus,
            int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        calculate();
        //calculateSegments();
    }

    @Override
    protected void onSizeChanged(final int w, final int h, final int oldw, final int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        calculate();
        calculateHeatmap();
    }

    private boolean isActiveVisual() {
        return isFocused() || isHovered() || mIsDragging;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final int radius = isActiveVisual() ? mActiveRadius : mBarHeight / 2;
        // Down to the top of the bar: the bar (translucent in the modern player) doesn't show it through
        if (mHeatmap != null && mBackgroundRect.top > getHeight() / 2f - mHeatmapHeight) {
            canvas.save();
            canvas.clipRect(mBackgroundRect.left, getHeight() / 2f - mHeatmapHeight, mBackgroundRect.right, mBackgroundRect.top);
            canvas.drawPath(mHeatmapPath, mHeatmapPaint);
            canvas.restore();
        }
        canvas.drawRoundRect(mBackgroundRect, radius, radius, mBackgroundPaint);
        if (mSecondProgressRect.right > mSecondProgressRect.left) {
            canvas.drawRoundRect(mSecondProgressRect, radius, radius, mSecondProgressPaint);
        }
        canvas.drawRoundRect(mProgressRect, radius, radius, mProgressPaint);

        for (SeekBarRectangle rectangle : mSeekBarRectangles) {
            canvas.drawRoundRect(rectangle.rect, radius, radius, rectangle.paint);
        }

        canvas.drawCircle(mKnobx, getHeight() / 2, radius, mKnobPaint);
    }

    /**
     * Set progress within 0 and {@link #getMax()}
     */
    public void setProgress(int progress) {
        if (progress > mMax) {
            progress = mMax;
        } else if (progress < 0) {
            progress = 0;
        }
        mProgress = progress;
        calculate();
    }

    /**
     * Set secondary progress within 0 and {@link #getMax()}
     */
    public void setSecondaryProgress(int progress) {
        if (progress > mMax) {
            progress = mMax;
        } else if (progress < 0) {
            progress = 0;
        }
        mSecondProgress = progress;
        calculate();
    }

    /**
     * Get progress within 0 and {@link #getMax()}
     */
    public int getProgress() {
        return mProgress;
    }

    /**
     * Get secondary progress within 0 and {@link #getMax()}
     */
    public int getSecondProgress() {
        return mSecondProgress;
    }

    /**
     * Get max value.
     */
    public int getMax() {
        return mMax;
    }

    /**
     * Set max value.
     */
    public void setMax(int max) {
        this.mMax = max;
        calculate();
    }

    /**
     * Set color for progress.
     */
    public void setProgressColor(int color) {
        mProgressPaint.setColor(color);
    }

    /**
     * Set color for the knob.
     */
    public void setKnobColor(int color) {
        mKnobPaint.setColor(color);
        invalidate();
    }

    /**
     * Set color for second progress which is usually for buffering indication.
     */
    public void setSecondaryProgressColor(int color) {
        mSecondProgressPaint.setColor(color);
    }

    /**
     * Set color for second progress which is usually for buffering indication.
     */
    public int getSecondaryProgressColor() {
        return mSecondProgressPaint.getColor();
    }

    private void calculate() {
        final boolean active = isActiveVisual();
        final int barHeight = active ? mActiveBarHeight : mBarHeight;

        final int width = getWidth();
        final int height = getHeight();
        final int verticalPadding = (height - barHeight) / 2;

        mBackgroundRect.set(mBarHeight / 2, verticalPadding,
                width - mBarHeight / 2, height - verticalPadding);

        final int radius = active ? mActiveRadius : mBarHeight / 2;
        final int progressWidth = width - radius * 2;
        final float progressPixels = mMax > 0 ? mProgress / (float) mMax * progressWidth : 0f;
        mProgressRect.set(mBarHeight / 2, verticalPadding, mBarHeight / 2 + progressPixels,
                height - verticalPadding);

        final float secondProgressPixels = mMax > 0 ? mSecondProgress / (float) mMax * progressWidth : 0f;
        mSecondProgressRect.set(mProgressRect.right, verticalPadding,
                mBarHeight / 2 + secondProgressPixels, height - verticalPadding);

        mKnobx = radius + (int) progressPixels;

        for (SeekBarRectangle seekBarRectangle : mSeekBarRectangles) {
            seekBarRectangle.rect.set(seekBarRectangle.rect.left, verticalPadding, seekBarRectangle.rect.right, height - verticalPadding);
        }

        invalidate();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return SeekBar.class.getName();
    }

    public void setAccessibilitySeekListener(AccessibilitySeekListener listener) {
        mAccessibilitySeekListener = listener;
    }

    public void setOnTouchSeekListener(@Nullable OnTouchSeekListener listener) {
        mOnTouchSeekListener = listener;
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (mAccessibilitySeekListener != null) {
            switch (action) {
                case AccessibilityNodeInfoCompat.ACTION_SCROLL_FORWARD:
                    return mAccessibilitySeekListener.onAccessibilitySeekForward();
                case AccessibilityNodeInfoCompat.ACTION_SCROLL_BACKWARD:
                    return mAccessibilitySeekListener.onAccessibilitySeekBackward();
            }
        }
        return super.performAccessibilityAction(action, arguments);
    }

    public void setSegments(List<SeekBarSegment> segments) {
        calculateSegments(segments);
    }

    /**
     * The outline of the most replayed graph: from the start, at the middle of the bar, through a point at the middle of each part of
     * the video, as high as the part is watched again, to the end. Joined by a smooth curve (a cardinal spline, as YouTube draws it),
     * filled down to the middle of the bar. Along the path of the focused knob (see #calculate): a part is under the knob seeking to it.
     * The same whether focused or not: the graph stays where it is.
     */
    private void calculateHeatmap() {
        mHeatmapPath.reset();

        SeekBarHeatmap heatmap = mHeatmap;
        int width = getWidth();

        if (heatmap == null || width <= 0 || mHeatmapHeight <= 0) {
            return;
        }

        int count = heatmap.x.length + 2;
        float left = mActiveRadius;
        float right = width - mActiveRadius;
        float baseline = getHeight() / 2f;
        float[] x = new float[count];
        float[] y = new float[count];
        x[0] = left;
        y[0] = baseline;
        x[count - 1] = right;
        y[count - 1] = baseline;

        for (int i = 0; i < heatmap.x.length; i++) {
            x[i + 1] = left + heatmap.x[i] * (right - left);
            y[i + 1] = baseline - heatmap.y[i] * mHeatmapHeight;
        }

        mHeatmapPath.moveTo(x[0], y[0]);

        for (int i = 0; i + 1 < count; i++) {
            int before = Math.max(0, i - 1);
            int after = Math.min(count - 1, i + 2);
            mHeatmapPath.cubicTo(
                    x[i] + (x[i + 1] - x[before]) * HEATMAP_TENSION, y[i] + (y[i + 1] - y[before]) * HEATMAP_TENSION,
                    x[i + 1] - (x[after] - x[i]) * HEATMAP_TENSION, y[i + 1] - (y[after] - y[i]) * HEATMAP_TENSION,
                    x[i + 1], y[i + 1]);
        }

        mHeatmapPath.close();
    }

    private void calculateSegments(List<SeekBarSegment> segments) {
        if (segments == null) {
            mSeekBarRectangles.clear();
            //invalidate();
            return;
        }

        final int barHeight = isActiveVisual() ? mActiveBarHeight : mBarHeight;

        final int width = getWidth();
        final int height = getHeight();
        final int verticalPadding = (height - barHeight) / 2;

        //final int radius = isFocused() ? mActiveRadius : mBarHeight / 2;
        //final int progressWidth = width - radius * 2;

        for (SeekBarSegment segment : segments) {
            if (segment.endProgress < 0 || segment.startProgress < 0 || segment.startProgress >= 1) {
                continue;
            }

            if (segment.endProgress > 1) {
                segment.endProgress = 1;
            }

            float rightPixels = segment.endProgress * width;
            float leftPixels = segment.startProgress * width;

            // Bookmark segment (1px width) fix
            float bookmarkWidth = mBarHeight / 2f;
            if (rightPixels - leftPixels < bookmarkWidth) {
                rightPixels += bookmarkWidth;
            }

            SeekBarRectangle rect = new SeekBarRectangle();
            rect.rect.set(leftPixels, verticalPadding, rightPixels, height - verticalPadding);
            rect.paint.setColor(segment.color);
            mSeekBarRectangles.add(rect);
        }

        //invalidate();
    }

    // Touch & hover interceptor

    private final int mScaledTouchSlop;
    private int mTouchProgressOffset;
    private float mTouchDownX;
    private boolean mIsDragging;

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_HOVER_ENTER:
                setHovered(true);
                calculate();
                return true;
            case MotionEvent.ACTION_HOVER_MOVE:
                return true;
            case MotionEvent.ACTION_HOVER_EXIT:
                setHovered(false);
                calculate();
                return true;
            default:
                return super.onHoverEvent(event);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mTouchDownX = event.getX();
                startDrag(event);
                break;

            case MotionEvent.ACTION_MOVE:
                if (mIsDragging) {
                    attemptClaimDrag();
                    trackTouchEvent(event);
                } else {
                    final float x = event.getX();
                    if (Math.abs(x - mTouchDownX) > mScaledTouchSlop) {
                        startDrag(event);
                    }
                }
                break;

            case MotionEvent.ACTION_UP:
                if (mIsDragging) {
                    trackTouchEvent(event);
                    onStopTrackingTouch(false);
                    setPressed(false);
                } else {
                    // Touch up when we never crossed the touch slop threshold should
                    // be interpreted as a tap-seek to that location.
                    onStartTrackingTouch();
                    trackTouchEvent(event);
                    onStopTrackingTouch(false);
                }
                calculate();
                break;

            case MotionEvent.ACTION_CANCEL:
                if (mIsDragging) {
                    onStopTrackingTouch(true);
                    setPressed(false);
                }
                calculate();
                break;
        }
        return true;
    }

    private void startDrag(MotionEvent event) {
        setPressed(true);

        onStartTrackingTouch();
        attemptClaimDrag();
        trackTouchEvent(event);
    }

    private void setHotspot(float x, float y) {
        if (VERSION.SDK_INT < 21) {
            return;
        }

        final Drawable bg = getBackground();
        if (bg != null) {
            bg.setHotspot(x, y);
        }
    }

    private void trackTouchEvent(MotionEvent event) {
        final int x = Math.round(event.getX());
        final int y = Math.round(event.getY());
        final int width = getWidth();
        final int paddingLeft = getPaddingLeft();
        final int paddingRight = getPaddingRight();
        final int availableWidth = width - paddingLeft - paddingRight;

        if (availableWidth <= 0) {
            return;
        }

        final double scale;
        double progress = 0.0;
        if (x < paddingLeft) {
            scale = 0.0;
        } else if (x > width - paddingRight) {
            scale = 1.0;
        } else {
            scale = (x - paddingLeft) / (double) availableWidth;
            progress = mTouchProgressOffset;
        }

        final long range = (long) getMax() - getMin();
        progress += scale * range + getMin();

        setHotspot(x, y);
        setProgress((int) Math.round(progress));
        if (mOnTouchSeekListener != null) {
            mOnTouchSeekListener.onTouchSeekProgress(mProgress);
        } else if (mAccessibilitySeekListener != null) {
            mAccessibilitySeekListener.onAccessibilitySeekProgress(mProgress);
        }
    }

    /**
     * Tries to claim the user's drag motion, and requests disallowing any
     * ancestors from stealing events in the drag.
     */
    private void attemptClaimDrag() {
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
    }

    /**
     * This is called when the user has started touching this widget.
     */
    void onStartTrackingTouch() {
        mIsDragging = true;
        if (mOnTouchSeekListener != null) {
            mOnTouchSeekListener.onTouchSeekStart();
        }
    }

    /**
     * This is called when the user either releases his touch or the touch is
     * canceled.
     */
    void onStopTrackingTouch(boolean cancelled) {
        mIsDragging = false;
        if (mOnTouchSeekListener != null) {
            mOnTouchSeekListener.onTouchSeekStop(cancelled);
        }
    }

    public synchronized int getMin() {
        return 0;
    }
}
