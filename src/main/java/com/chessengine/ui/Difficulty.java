package com.chessengine.ui;

import java.util.Locale;

public enum Difficulty {
    EASY(1),
    MEDIUM(2),
    HARD(3);

    private final int depth;

    Difficulty(int depth) {
        this.depth = depth;
    }

    public int depth() {
        return depth;
    }

    @Override
    public String toString() {
        return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT) + " (depth " + depth + ")";
    }
}
