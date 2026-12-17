package com.achudev.crabdokulite;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.Keyframe;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.ImageViewCompat;

import com.achudev.crabdokulite.game.Board;
import com.achudev.crabdokulite.game.BoardRepository;
import com.achudev.crabdokulite.game.GameState;
import com.achudev.crabdokulite.game.Haptics;
import com.achudev.crabdokulite.game.SaveStore;
import com.achudev.crabdokulite.view.BoardView;
import com.achudev.crabdokulite.view.SeaCreatures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Crabdoku game screen (sea-creature theme). Native port of the jssrc/index.html puzzle. */
public class GameActivity extends AppCompatActivity implements BoardView.Listener {

    private static final long CHOMP_MS = 900;
    private static final long SUCCESS_SHEET_DELAY_MS = 350;
    private static final long FAILED_SHEET_DELAY_MS = 200;
    private static final long HINT_MS = 1600;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private List<Board> boards;
    private SaveStore saveStore;
    private Haptics haptics;
    private GameState state;
    private boolean animating;

    private BoardView boardView;
    private TextView levelValue;
    private TextView progressValue;
    private View mistakesRow;
    private ImageView[] mistakeViews;
    private View undoBtn, hintBtn, restartBtn, solveBtn;
    private View prevLevelBtn, nextLevelBtn;
    private View chompOverlay;
    private ImageView chompCreature, chompShark;
    private View resultOverlay, resultSheet;
    private TextView resultEmoji, resultTitle, resultSub;
    private Button resultBtn;

    private AnimatorSet chompAnim;
    private Runnable clearHint;

    private static final class LevelEntry {
        final int level;
        final int boardIndex;

        LevelEntry(int level, int boardIndex) {
            this.level = level;
            this.boardIndex = boardIndex;
        }
    }

    private final List<LevelEntry> boardHistory = new ArrayList<>();
    private int historyIndex = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_game);
        bindViews();
        applyInsets();

        // The board always uses light, fixed colours: keep system bar icons dark.
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);

        boards = BoardRepository.load(this);
        saveStore = new SaveStore(this);
        haptics = new Haptics(this);

        boardView.setListener(this);
        undoBtn.setOnClickListener(v -> doUndo());
        hintBtn.setOnClickListener(v -> doHint());
        restartBtn.setOnClickListener(v -> doRestart());
        solveBtn.setOnClickListener(v -> doSolve());
        prevLevelBtn.setOnClickListener(v -> doPrevBoard());
        nextLevelBtn.setOnClickListener(v -> doNextBoard());

        // While the result sheet is up, Back does nothing (as in the web version).
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (resultOverlay.getVisibility() == View.VISIBLE) return;
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });

        SaveStore.Saved saved = saveStore.load(boards);
        if (saved != null) {
            boardHistory.add(new LevelEntry(saved.state.getLevel(), saved.state.getBoardIndex()));
            historyIndex = 0;
            showState(saved.state);
            if (state.getStatus() == GameState.Status.SUCCESS) {
                handler.postDelayed(this::showSuccess, 200);
            } else if (state.getStatus() == GameState.Status.FAILED) {
                handler.postDelayed(this::showFailed, 200);
            }
        } else {
            advanceToLevel(1);
        }
    }

    private void bindViews() {
        boardView = findViewById(R.id.boardView);
        levelValue = findViewById(R.id.levelValue);
        progressValue = findViewById(R.id.progressValue);
        mistakesRow = findViewById(R.id.mistakesRow);
        mistakeViews = new ImageView[]{
                findViewById(R.id.mistake1), findViewById(R.id.mistake2), findViewById(R.id.mistake3)};
        undoBtn = findViewById(R.id.undoBtn);
        hintBtn = findViewById(R.id.hintBtn);
        restartBtn = findViewById(R.id.restartBtn);
        solveBtn = findViewById(R.id.solveBtn);
        prevLevelBtn = findViewById(R.id.prevLevelBtn);
        nextLevelBtn = findViewById(R.id.nextLevelBtn);
        chompOverlay = findViewById(R.id.chompOverlay);
        chompCreature = findViewById(R.id.chompCreature);
        chompShark = findViewById(R.id.chompShark);
        resultOverlay = findViewById(R.id.resultOverlay);
        resultSheet = findViewById(R.id.resultSheet);
        resultEmoji = findViewById(R.id.resultEmoji);
        resultTitle = findViewById(R.id.resultTitle);
        resultSub = findViewById(R.id.resultSub);
        resultBtn = findViewById(R.id.resultBtn);
    }

    private void applyInsets() {
        View content = findViewById(R.id.content);
        final int sheetBottom = resultSheet.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            content.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            resultSheet.setPadding(resultSheet.getPaddingLeft(), resultSheet.getPaddingTop(),
                    resultSheet.getPaddingRight(), sheetBottom + bars.bottom);
            return insets;
        });
    }

    // ------------------------------------------------------------------ level flow

    private int boardIndexForLevel(int level) {
        return Math.floorMod(level - 1, boards.size());
    }

    private void advanceToLevel(int level) {
        int boardIndex = boardIndexForLevel(level);
        while (boardHistory.size() > historyIndex + 1) {
            boardHistory.remove(boardHistory.size() - 1);
        }
        boardHistory.add(new LevelEntry(level, boardIndex));
        historyIndex = boardHistory.size() - 1;
        startLevel(level, boardIndex);
    }

    private void startLevel(int level, int boardIndex) {
        showState(GameState.newGame(boards.get(boardIndex), boardIndex, level));
        save();
    }

    private void showState(GameState newState) {
        cancelTransientEffects();
        state = newState;
        hideResult();
        boardView.setState(state);
        render();
    }

    private void cancelTransientEffects() {
        handler.removeCallbacksAndMessages(null);
        if (chompAnim != null) chompAnim.cancel();
        chompOverlay.setVisibility(View.GONE);
        animating = false;
        boardView.clearWrong();
        boardView.setHintTile(-1);
        boardView.setInputEnabled(true);
    }

    private void save() {
        if (state != null) saveStore.save(state, Collections.emptyList());
    }

    // ------------------------------------------------------------------ rendering

    private void render() {
        boardView.refresh();
        levelValue.setText(String.valueOf(state.getLevel()));
        progressValue.setText(getString(R.string.hud_progress, state.getPlacedCount(), state.getBoard().size()));
        int red = ContextCompat.getColor(this, R.color.red);
        int gray = ContextCompat.getColor(this, R.color.gray);
        for (int i = 0; i < mistakeViews.length; i++) {
            ImageViewCompat.setImageTintList(mistakeViews[i],
                    ColorStateList.valueOf(i < state.getMistakes() ? red : gray));
        }
        mistakesRow.setContentDescription(getString(R.string.mistakes_desc, state.getMistakes()));

        boolean playing = state.isPlaying() && !animating;
        setButtonEnabled(undoBtn, playing && state.canUndo());
        setButtonEnabled(hintBtn, playing);
        setButtonEnabled(restartBtn, playing);
        setButtonEnabled(solveBtn, playing);
        setButtonEnabled(prevLevelBtn, !animating && (historyIndex > 0 || state.getLevel() > 1));
        setButtonEnabled(nextLevelBtn, !animating);
    }

    private static void setButtonEnabled(View v, boolean enabled) {
        v.setEnabled(enabled);
        v.setAlpha(enabled ? 1f : 0.45f);
    }

    // ------------------------------------------------------------------ board input

    @Override
    public void onTileTap(int tile) {
        if (animating || !state.isPlaying()) return;
        if (state.toggleMark(tile)) {
            haptics.mark();
            render();
            save();
        }
    }

    @Override
    public void onTileDoubleTap(int tile) {
        if (animating || !state.isPlaying()) return;
        switch (state.place(tile)) {
            case CORRECT:
                clearHintIfOn(tile);
                haptics.place();
                render();
                save();
                break;
            case SOLVED:
                clearHintIfOn(tile);
                boardView.setHintTile(-1);
                haptics.success();
                render();
                save();
                handler.postDelayed(this::showSuccess, SUCCESS_SHEET_DELAY_MS);
                break;
            case WRONG:
            case FAILED:
                onMistake(tile);
                break;
            case IGNORED:
            default:
                break;
        }
    }

    private void clearHintIfOn(int tile) {
        if (boardView.getHintTile() >= 0) {
            if (clearHint != null) handler.removeCallbacks(clearHint);
            boardView.setHintTile(-1);
        }
    }

    private void onMistake(int tile) {
        // The mistake is already counted in the state: save it now, so closing
        // the app during the animation cannot undo it.
        save();
        animating = true;
        boardView.setInputEnabled(false);
        haptics.mistake();
        boardView.showWrong(tile);
        render();
        playChomp(state.colorSlotOfTile(tile));

        handler.postDelayed(() -> {
            animating = false;
            boardView.setInputEnabled(true);
            boardView.clearWrong();
            render();
            if (state.getStatus() == GameState.Status.FAILED) {
                handler.postDelayed(this::showFailed, FAILED_SHEET_DELAY_MS);
            }
        }, CHOMP_MS);
    }

    /** The wrong tile's creature, on a bubble of its region colour, is gulped by the shark. */
    private void playChomp(int colorSlot) {
        chompCreature.setImageResource(SeaCreatures.iconForSlot(colorSlot));
        Drawable bubble = ContextCompat.getDrawable(this, R.drawable.bg_chomp_bubble);
        if (bubble instanceof GradientDrawable) {
            GradientDrawable g = (GradientDrawable) bubble.mutate();
            g.setColor(boardView.getPaletteColor(colorSlot));
            chompCreature.setBackground(g);
        }

        if (chompAnim != null) chompAnim.cancel();
        chompOverlay.setVisibility(View.VISIBLE);

        // creature: shrinks and fades into the shark's mouth
        ObjectAnimator creature = ObjectAnimator.ofPropertyValuesHolder(chompCreature,
                keyframes(View.SCALE_X, new float[]{0f, .55f, .75f, 1f}, new float[]{1f, .9f, .45f, .1f}),
                keyframes(View.SCALE_Y, new float[]{0f, .55f, .75f, 1f}, new float[]{1f, .9f, .45f, .1f}),
                keyframes(View.ALPHA, new float[]{0f, .55f, .75f, 1f}, new float[]{1f, 1f, .6f, 0f}));
        creature.setInterpolator(new AccelerateInterpolator());

        // shark: pops in, wobbles, fades out
        float[] t = {0f, .3f, .55f, .8f, 1f};
        ObjectAnimator shark = ObjectAnimator.ofPropertyValuesHolder(chompShark,
                keyframes(View.ALPHA, t, new float[]{0f, 1f, 1f, 1f, 0f}),
                keyframes(View.SCALE_X, t, new float[]{.5f, 1.05f, .92f, 1f, .85f}),
                keyframes(View.SCALE_Y, t, new float[]{.5f, 1.05f, .92f, 1f, .85f}),
                keyframes(View.ROTATION, t, new float[]{-6f, 3f, -4f, 0f, 0f}));

        chompAnim = new AnimatorSet();
        chompAnim.playTogether(creature, shark);
        chompAnim.setDuration(CHOMP_MS);
        chompAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                chompOverlay.setVisibility(View.GONE);
            }
        });
        chompAnim.start();
    }

    private static PropertyValuesHolder keyframes(android.util.Property<View, Float> prop, float[] at, float[] values) {
        Keyframe[] k = new Keyframe[at.length];
        for (int i = 0; i < at.length; i++) k[i] = Keyframe.ofFloat(at[i], values[i]);
        return PropertyValuesHolder.ofKeyframe(prop, k);
    }

    // ------------------------------------------------------------------ controls

    private void doUndo() {
        if (animating) return;
        if (state.undo()) {
            render();
            save();
        }
    }

    private void doHint() {
        if (animating || !state.isPlaying()) return;
        final int tile = state.findHintTile(random);
        if (tile < 0) return;
        if (clearHint != null) handler.removeCallbacks(clearHint);
        boardView.setHintTile(tile);
        clearHint = () -> {
            if (boardView.getHintTile() == tile) boardView.setHintTile(-1);
        };
        handler.postDelayed(clearHint, HINT_MS);
    }

    private void doRestart() {
        if (animating || !state.isPlaying()) return;
        startLevel(state.getLevel(), state.getBoardIndex());
    }

    private void doSolve() {
        if (animating || !state.isPlaying()) return;
        boardView.setHintTile(-1);
        if (state.solve()) {
            render();
            save();
            handler.postDelayed(this::showSuccess, SUCCESS_SHEET_DELAY_MS);
        }
    }

    private void doPrevBoard() {
        if (animating) return;
        if (historyIndex > 0) {
            historyIndex--;
            LevelEntry entry = boardHistory.get(historyIndex);
            startLevel(entry.level, entry.boardIndex);
        } else if (state.getLevel() > 1) {
            int prevLevel = state.getLevel() - 1;
            int boardIndex = boardIndexForLevel(prevLevel);
            boardHistory.add(0, new LevelEntry(prevLevel, boardIndex));
            historyIndex = 0;
            startLevel(prevLevel, boardIndex);
        }
    }

    private void doNextBoard() {
        if (animating) return;
        if (historyIndex + 1 < boardHistory.size()) {
            historyIndex++;
            LevelEntry entry = boardHistory.get(historyIndex);
            startLevel(entry.level, entry.boardIndex);
        } else {
            advanceToLevel(state.getLevel() + 1);
        }
    }

    // ------------------------------------------------------------------ result sheet

    private void showSuccess() {
        if (state.isAutoSolved()) {
            showResult("🧩", R.string.solved_title, R.string.solved_sub);
        } else {
            showResult("🦀", R.string.success_title, R.string.success_sub);
        }
        resultBtn.setText(R.string.btn_next_level);
        resultBtn.setOnClickListener(v -> advanceToLevel(state.getLevel() + 1));
    }

    private void showFailed() {
        showResult("🦈", R.string.failed_title, R.string.failed_sub);
        resultBtn.setText(R.string.btn_retry);
        resultBtn.setOnClickListener(v -> startLevel(state.getLevel(), state.getBoardIndex()));
    }

    private void showResult(String emoji, int titleRes, int subRes) {
        resultEmoji.setText(emoji);
        resultTitle.setText(titleRes);
        resultSub.setText(subRes);
        resultOverlay.setVisibility(View.VISIBLE);
        resultSheet.post(() -> {
            resultSheet.setTranslationY(resultSheet.getHeight());
            resultSheet.animate().translationY(0).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator()).start();
        });
        resultBtn.requestFocus();
    }

    private void hideResult() {
        resultSheet.animate().cancel();
        resultOverlay.setVisibility(View.GONE);
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (chompAnim != null) chompAnim.cancel();
        super.onDestroy();
    }
}
