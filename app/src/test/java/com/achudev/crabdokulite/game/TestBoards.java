package com.achudev.crabdokulite.game;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;

/** Loads the shipped level bank straight from src/main/assets for JVM tests. */
final class TestBoards {

    private static List<Board> boards;

    private TestBoards() {
    }

    static synchronized List<Board> all() throws Exception {
        if (boards == null) {
            File f = new File("src/main/assets/" + BoardRepository.ASSET_NAME);
            if (!f.exists()) f = new File("app/src/main/assets/" + BoardRepository.ASSET_NAME);
            try (InputStream in = new FileInputStream(f)) {
                boards = BoardRepository.parse(BoardRepository.readAll(in));
            }
        }
        return boards;
    }
}
