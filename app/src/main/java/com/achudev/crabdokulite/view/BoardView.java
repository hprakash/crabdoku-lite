package com.achudev.crabdokulite.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.achudev.crabdokulite.R;
import com.achudev.crabdokulite.game.Board;
import com.achudev.crabdokulite.game.GameState;

/**
 * Draws the n x n board (n = Board.MIN_SIZE..Board.MAX_SIZE) and turns taps into "mark" (single tap) or
 * "place" (double tap on the same tile) callbacks. The view is always square:
 * it measures itself to the smaller of the width and height it is offered.
 * Void cells are not drawn and ignore taps; the white frame follows the
 * outline of the playable cells, so shaped boards show their shape.
 */
public class BoardView extends View {

    public interface Listener {
        void onTileTap(int tile);

        void onTileDoubleTap(int tile);
    }

    private static final long WRONG_SHAKE_MS = 500;
    private static final long HINT_PULSE_MS = 900;

    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clipPath = new Path();

    private final int[] paletteColors;
    private final Drawable[] creatureIcons; // by colour slot
    private final Drawable markIcon;
    private final Drawable wrongIcon;

    private final float frame;      // white frame around the board
    private final float gap;        // white line between tiles
    private final float cornerRadius; // largest corner rounding of the frame
    private final float tileRadius;

    private GameState state;
    private boolean[] autoMarked = new boolean[0];
    private Listener listener;
    private boolean inputEnabled = true;

    // double-tap detection, per tile (same rules as the web version)
    private final long doubleTapMs = ViewConfiguration.getDoubleTapTimeout();
    private final Runnable[] pendingSingle = new Runnable[Board.MAX_SIZE * Board.MAX_SIZE];
    private int downTile = -1;

    // transient effects
    private int wrongTile = -1;
    private float wrongShake;      // fraction of tile width
    private ValueAnimator wrongAnim;
    private int hintTile = -1;
    private float hintAlpha;
    private ValueAnimator hintAnim;

    public BoardView(Context context) {
        this(context, null);
    }

    public BoardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float d = getResources().getDisplayMetrics().density;
        frame = 3 * d;
        gap = 2 * d;
        cornerRadius = 18 * d;
        tileRadius = 2 * d;

        TypedArray ta = getResources().obtainTypedArray(R.array.region_palette);
        paletteColors = new int[ta.length()];
        for (int i = 0; i < paletteColors.length; i++) paletteColors[i] = ta.getColor(i, Color.LTGRAY);
        ta.recycle();

        creatureIcons = new Drawable[SeaCreatures.count()];
        for (int i = 0; i < creatureIcons.length; i++) {
            creatureIcons[i] = ContextCompat.getDrawable(context, SeaCreatures.iconForSlot(i));
        }
        markIcon = ContextCompat.getDrawable(context, R.drawable.ic_mark);
        wrongIcon = ContextCompat.getDrawable(context, R.drawable.ic_wrong);

        glowPaint.setColor(Color.WHITE);
        setClickable(true);
        setContentDescription(context.getString(R.string.board_desc, 8));
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setInputEnabled(boolean enabled) {
        inputEnabled = enabled;
        if (!enabled) cancelPendingTaps();
    }

    public void setState(GameState state) {
        cancelPendingTaps();
        this.state = state;
        if (state != null) {
            int n = state.getBoard().size();
            setContentDescription(getContext().getString(R.string.board_desc, n));
        }
        refresh();
    }

    /** Recompute auto-marks and redraw after the state changed. */
    public void refresh() {
        autoMarked = state != null ? state.autoMarked() : new boolean[0];
        invalidate();
    }

    public int getPaletteColor(int slot) {
        return paletteColors[Math.floorMod(slot, paletteColors.length)];
    }

    // ------------------------------------------------------------------ effects

    public void showWrong(int tile) {
        wrongTile = tile;
        if (wrongAnim != null) wrongAnim.cancel();
        // keyframes 0, -4%, 4%, -3%, 3%, 0 of the tile width
        wrongAnim = ValueAnimator.ofFloat(0f, -0.04f, 0.04f, -0.03f, 0.03f, 0f);
        wrongAnim.setDuration(WRONG_SHAKE_MS);
        wrongAnim.addUpdateListener(a -> {
            wrongShake = (float) a.getAnimatedValue();
            invalidate();
        });
        wrongAnim.start();
    }

    public void clearWrong() {
        if (wrongAnim != null) wrongAnim.cancel();
        wrongTile = -1;
        wrongShake = 0;
        invalidate();
    }

    public void setHintTile(int tile) {
        if (hintAnim != null) {
            hintAnim.cancel();
            hintAnim = null;
        }
        hintTile = tile;
        if (tile >= 0) {
            hintAnim = ValueAnimator.ofFloat(0.15f, 0.75f);
            hintAnim.setDuration(HINT_PULSE_MS / 2);
            hintAnim.setRepeatMode(ValueAnimator.REVERSE);
            hintAnim.setRepeatCount(ValueAnimator.INFINITE);
            hintAnim.setInterpolator(new LinearInterpolator());
            hintAnim.addUpdateListener(a -> {
                hintAlpha = (float) a.getAnimatedValue();
                invalidate();
            });
            hintAnim.start();
        }
        invalidate();
    }

    public int getHintTile() {
        return hintTile;
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int side;
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) side = h;
        else if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) side = w;
        else side = Math.min(w, h);
        setMeasuredDimension(side, side);
    }

    private float cellSize() {
        if (state == null) return 0;
        return (Math.min(getWidth(), getHeight()) - 2 * frame) / state.getBoard().size();
    }

    /** Playable tile under the point, or -1 (outside the board or a void cell). */
    private int tileAt(float x, float y) {
        float cell = cellSize();
        if (cell <= 0) return -1;
        Board board = state.getBoard();
        int n = board.size();
        int c = (int) Math.floor((x - frame) / cell);
        int r = (int) Math.floor((y - frame) / cell);
        if (r < 0 || r >= n || c < 0 || c >= n) return -1;
        int tile = board.idx(r, c);
        return board.isPlayable(tile) ? tile : -1;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (state == null) return;
        Board board = state.getBoard();
        float cell = cellSize();
        if (cell <= 0) return;

        // Round the outer corners, but never by more than about half a tile,
        // or the corner tiles of the largest boards would be cut off.
        float radius = Math.min(cornerRadius, cell * 0.5f + frame);
        int side = Math.min(getWidth(), getHeight());
        clipPath.reset();
        clipPath.addRoundRect(0, 0, side, side, radius, radius, Path.Direction.CW);
        int save = canvas.save();
        canvas.clipPath(clipPath);

        // White frame: each playable cell grown by the frame width. Neighbours
        // overlap, so a full square board gets one solid white square and a
        // shaped board gets a frame that follows its outline.
        tilePaint.setColor(Color.WHITE);
        for (int i = 0; i < board.tiles(); i++) {
            if (!board.isPlayable(i)) continue;
            float left = frame + board.col(i) * cell;
            float top = frame + board.row(i) * cell;
            rect.set(left - frame, top - frame, left + cell + frame, top + cell + frame);
            canvas.drawRoundRect(rect, frame * 2, frame * 2, tilePaint);
        }

        float half = gap / 2f;
        for (int i = 0; i < board.tiles(); i++) {
            if (!board.isPlayable(i)) continue;
            float left = frame + board.col(i) * cell;
            float top = frame + board.row(i) * cell;
            rect.set(left + half, top + half, left + cell - half, top + cell - half);
            int slot = state.colorSlotOfTile(i);
            tilePaint.setColor(getPaletteColor(slot));
            canvas.drawRoundRect(rect, tileRadius, tileRadius, tilePaint);

            if (state.hasPiece(i)) {
                drawIcon(canvas, creatureIcons[slot % creatureIcons.length], left, top, cell, 0.07f, 0);
            } else if (i == wrongTile) {
                drawIcon(canvas, wrongIcon, left, top, cell, 0.10f, wrongShake * cell);
            } else if ((i < autoMarked.length && autoMarked[i]) || state.hasManualMark(i)) {
                drawIcon(canvas, markIcon, left, top, cell, 0.22f, 0);
            }

            if (i == hintTile) {
                glowPaint.setAlpha((int) (255 * 0.55f * hintAlpha));
                canvas.drawRoundRect(rect, tileRadius, tileRadius, glowPaint);
            }
        }
        canvas.restoreToCount(save);
    }

    private void drawIcon(Canvas canvas, Drawable d, float left, float top, float cell, float inset, float dx) {
        if (d == null) return;
        int in = Math.round(cell * inset);
        int l = Math.round(left + dx);
        int t = Math.round(top);
        int s = Math.round(cell);
        d.setBounds(l + in, t + in, l + s - in, t + s - in);
        d.draw(canvas);
    }

    // ------------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downTile = inputEnabled ? tileAt(event.getX(), event.getY()) : -1;
                return true;
            case MotionEvent.ACTION_UP:
                int upTile = tileAt(event.getX(), event.getY());
                if (inputEnabled && upTile >= 0 && upTile == downTile) {
                    performClick();
                    handleTap(upTile);
                }
                downTile = -1;
                return true;
            case MotionEvent.ACTION_CANCEL:
                downTile = -1;
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    /**
     * First tap waits for the double-tap window; a second tap on the same tile
     * inside it places a piece, otherwise the wait ends in a mark toggle. A
     * double tap never leaves a stray mark.
     */
    private void handleTap(final int tile) {
        if (state == null || state.hasPiece(tile)) return;
        Runnable pending = pendingSingle[tile];
        if (pending != null) {
            removeCallbacks(pending);
            pendingSingle[tile] = null;
            if (listener != null) listener.onTileDoubleTap(tile);
            return;
        }
        Runnable single = new Runnable() {
            @Override
            public void run() {
                pendingSingle[tile] = null;
                if (inputEnabled && listener != null) listener.onTileTap(tile);
            }
        };
        pendingSingle[tile] = single;
        postDelayed(single, doubleTapMs);
    }

    private void cancelPendingTaps() {
        for (int i = 0; i < pendingSingle.length; i++) {
            if (pendingSingle[i] != null) {
                removeCallbacks(pendingSingle[i]);
                pendingSingle[i] = null;
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelPendingTaps();
        if (wrongAnim != null) wrongAnim.cancel();
        if (hintAnim != null) hintAnim.cancel();
        super.onDetachedFromWindow();
    }
}
