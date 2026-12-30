package com.android.launcher3;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.animation.OvershootInterpolator;

import com.android.launcher3.celllayout.CellLayoutLayoutParams;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.views.ActivityContext;
import com.android.launcher3.views.BaseDragLayer;

/** Drag handle that resizes a home screen icon from 1x1 up to 5x5. */
public class IconResizeFrame extends AbstractFloatingView {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect mRect = new Rect();
    private final float mDp = getResources().getDisplayMetrics().density;
    private final Launcher mLauncher;
    private final BubbleTextView mIcon;

    private IconResizeFrame(Launcher launcher, BubbleTextView icon) {
        super(launcher, null);
        mLauncher = launcher;
        mIcon = icon;
        setWillNotDraw(false);
    }

    public static void show(BubbleTextView icon) {
        Launcher launcher = (Launcher) ActivityContext.lookupContext(icon.getContext());
        ItemInfo info = (ItemInfo) icon.getTag();
        if (info == null || info.container != LauncherSettings.Favorites.CONTAINER_DESKTOP) return;
        icon.post(() -> {
            IconResizeFrame frame = new IconResizeFrame(launcher, icon);
            BaseDragLayer.LayoutParams lp = new BaseDragLayer.LayoutParams(-1, -1);
            lp.ignoreInsets = true;
            launcher.getDragLayer().addView(frame, lp);
            frame.mIsOpen = true;
        });
    }

    @Override
    protected void onDraw(Canvas canvas) {
        mLauncher.getDragLayer().getDescendantRectRelativeToSelf(mIcon, mRect);
        mPaint.setColor(0xFFFFFFFF);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(2 * mDp);
        canvas.drawRoundRect(mRect.left, mRect.top, mRect.right, mRect.bottom,
                24 * mDp, 24 * mDp, mPaint);
        mPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(mRect.right - 6 * mDp, mRect.bottom - 6 * mDp, 12 * mDp, mPaint);
    }

    @Override
    public boolean onControllerInterceptTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_DOWN) return false;
        mLauncher.getDragLayer().getDescendantRectRelativeToSelf(mIcon, mRect);
        if (Math.hypot(ev.getX() - mRect.right, ev.getY() - mRect.bottom) < 36 * mDp) {
            AbstractFloatingView.closeOpenViews(mLauncher, false, TYPE_ACTION_POPUP);
            return true;
        }
        close(false);
        return false;
    }

    @Override
    public boolean onControllerTouchEvent(MotionEvent ev) {
        if (ev.getAction() != MotionEvent.ACTION_MOVE) return true;
        CellLayout layout = (CellLayout) mIcon.getParent().getParent();
        CellLayoutLayoutParams lp = (CellLayoutLayoutParams) mIcon.getLayoutParams();
        mLauncher.getDragLayer().getDescendantRectRelativeToSelf(mIcon, mRect);
        float cellW = mRect.width() / (float) lp.cellHSpan;
        float cellH = mRect.height() / (float) lp.cellVSpan;
        int x = clamp(Math.round((ev.getX() - mRect.left) / cellW),
                Math.min(5, layout.getCountX() - lp.getCellX()));
        int y = clamp(Math.round((ev.getY() - mRect.top) / cellH),
                Math.min(5, layout.getCountY() - lp.getCellY()));
        if (x != lp.cellHSpan || y != lp.cellVSpan) resize(layout, lp, x, y);
        return true;
    }

    private static int clamp(int value, int max) {
        return Math.max(1, Math.min(value, max));
    }

    private void resize(CellLayout layout, CellLayoutLayoutParams lp, int x, int y) {
        float oldW = mIcon.getWidth();
        float oldH = mIcon.getHeight();
        layout.markCellsAsUnoccupiedForView(mIcon);
        if (layout.createAreaForResize(lp.getCellX(), lp.getCellY(), x, y, mIcon,
                new int[] {1, 1}, true)) {
            lp.cellHSpan = x;
            lp.cellVSpan = y;
            ItemInfo info = (ItemInfo) mIcon.getTag();
            mLauncher.getModelWriter().modifyItemInDatabase(info, info.container,
                    info.screenId, lp.getCellX(), lp.getCellY(), x, y);
            mIcon.requestLayout();
            mIcon.post(() -> {
                mIcon.setPivotX(0);
                mIcon.setPivotY(0);
                mIcon.setScaleX(oldW / mIcon.getWidth());
                mIcon.setScaleY(oldH / mIcon.getHeight());
                mIcon.animate().scaleX(1).scaleY(1).setDuration(320)
                        .setInterpolator(new OvershootInterpolator(1.4f))
                        .withEndAction(() -> {
                            mIcon.resetPivot();
                            invalidate();
                        });
                invalidate();
            });
        }
        layout.markCellsAsOccupiedForView(mIcon);
    }

    @Override
    protected void handleClose(boolean animate) {
        mIsOpen = false;
        mLauncher.getDragLayer().removeView(this);
    }

    @Override
    protected boolean isOfType(int type) {
        return (type & TYPE_WIDGET_RESIZE_FRAME) != 0;
    }
}
