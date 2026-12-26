package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;

/**
 * Circular frame that draws the focus ring outside of its bounds (parent must not clip children).
 */
public class ModernRingFrame extends FrameLayout {
    private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float mRingInset;
    private OnFocusChangeListener mExtraFocusListener;

    public ModernRingFrame(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);

        mRingPaint.setStyle(Paint.Style.STROKE);
        mRingPaint.setStrokeWidth(getResources().getDimension(R.dimen.modern_focus_ring_width));
        mRingPaint.setColor(ModernColorScheme.focusRing(context));
        mRingInset = getResources().getDimension(R.dimen.modern_focus_ring_inset);
        setWillNotDraw(false);

        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        setClipToOutline(true);
    }

    public void setExtraFocusListener(OnFocusChangeListener listener) {
        mExtraFocusListener = listener;
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, @Nullable Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        if (getParent() instanceof View) {
            ((View) getParent()).invalidate();
        }
        if (mExtraFocusListener != null) {
            mExtraFocusListener.onFocusChange(this, gainFocus);
        }
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_HOVER_ENTER) {
            setHovered(true);
            if (getParent() instanceof View) {
                ((View) getParent()).invalidate();
            }
            return true;
        } else if (action == MotionEvent.ACTION_HOVER_MOVE) {
            return true;
        } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
            setHovered(false);
            if (getParent() instanceof View) {
                ((View) getParent()).invalidate();
            }
            return true;
        }
        return super.onHoverEvent(event);
    }

    /**
     * Drawn by the parent since the frame itself clips to its circle.
     */
    public void drawRing(Canvas canvas) {
        if (!isFocused() && !isHovered()) {
            return;
        }

        float half = mRingPaint.getStrokeWidth() / 2;
        float radius = getWidth() / 2f + mRingInset - half;
        canvas.drawCircle(getLeft() + getWidth() / 2f, getTop() + getHeight() / 2f, radius, mRingPaint);
    }
}
