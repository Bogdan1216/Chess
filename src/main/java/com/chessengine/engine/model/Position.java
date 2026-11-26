package com.chessengine.engine.model;

/** A board square using zero-based coordinates: a1 = (0, 0), h8 = (7, 7). */
public record Position(int file, int rank) {
    public Position {
        if (file < 0 || file > 7 || rank < 0 || rank > 7) {
            throw new IllegalArgumentException("File and rank must be between 0 and 7");
        }
    }
}
