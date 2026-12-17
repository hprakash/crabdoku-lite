package com.achudev.crabdokulite.game;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Loads the level bank from assets/boards.json. The boards are generated and
 * validated offline by tools/gen_boards.js (unique solution only), so nothing
 * is generated on the device.
 */
public final class BoardRepository {

    public static final String ASSET_NAME = "boards.json";

    private static List<Board> cached;

    private BoardRepository() {
    }

    public static synchronized List<Board> load(Context context) {
        if (cached == null) {
            try (InputStream in = context.getAssets().open(ASSET_NAME)) {
                cached = parse(readAll(in));
            } catch (IOException | JSONException e) {
                throw new IllegalStateException("Could not load " + ASSET_NAME, e);
            }
        }
        return cached;
    }

    public static List<Board> parse(String json) throws JSONException {
        JSONArray arr = new JSONArray(json);
        List<Board> boards = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            int id = o.optInt("id", 1000 + i);
            int[] palette = o.has("palette") ? toIntArray(o.getJSONArray("palette")) : null;
            Board board = new Board(id, toIntArray(o.getJSONArray("regionMap")), toIntArray(o.getJSONArray("solution")), palette);
            // "size" is optional (older 8x8 boards lack it); when present it must agree
            if (o.has("size") && o.getInt("size") != board.size()) {
                throw new JSONException("board " + i + ": size " + o.getInt("size") + " does not match its regionMap");
            }
            boards.add(board);
        }
        return Collections.unmodifiableList(boards);
    }

    /** Returns the list index of the board with the given primary key, or -1 if not found. */
    public static int indexOfId(List<Board> boards, int id) {
        if (id < 0) return -1;
        for (int i = 0; i < boards.size(); i++) {
            if (boards.get(i).getId() == id) return i;
        }
        return -1;
    }

    static int[] toIntArray(JSONArray a) throws JSONException {
        int[] out = new int[a.length()];
        for (int i = 0; i < out.length; i++) out[i] = a.getInt(i);
        return out;
    }

    static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
