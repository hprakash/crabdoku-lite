package com.achudev.crabdokulite.game;

import android.content.Context;
import android.content.SharedPreferences;

import com.achudev.crabdokulite.util.OLog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Saves the current attempt and the used-board list to SharedPreferences. */
public final class SaveStore {

    private static final String TAG = "SaveStore";
    private static final String PREFS = "aadupuli";
    private static final String KEY_SAVE = "save";

    public static final class Saved {
        public final GameState state;
        public final List<Integer> usedBoards;

        Saved(GameState state, List<Integer> usedBoards) {
            this.state = state;
            this.usedBoards = usedBoards;
        }
    }

    private final SharedPreferences prefs;

    public SaveStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void save(GameState state, List<Integer> usedBoards) {
        try {
            JSONObject o = state.toJson();
            JSONArray used = new JSONArray();
            for (int i : usedBoards) used.put(i);
            o.put("usedBoardIndices", used);
            prefs.edit().putString(KEY_SAVE, o.toString()).apply();
        } catch (JSONException e) {
            OLog.printStkTrace(e);
        }
    }

    /** Returns null when there is no usable save. */
    public Saved load(List<Board> boards) {
        String raw = prefs.getString(KEY_SAVE, null);
        if (raw == null) return null;
        try {
            JSONObject o = new JSONObject(raw);
            GameState state = GameState.fromJson(o, boards);
            List<Integer> used = new ArrayList<>();
            JSONArray arr = o.optJSONArray("usedBoardIndices");
            if (arr != null) for (int i = 0; i < arr.length(); i++) used.add(arr.getInt(i));
            return new Saved(state, used);
        } catch (JSONException e) {
            OLog.w(TAG, "Discarding unreadable save: " + e.getMessage());
            return null;
        }
    }
}
