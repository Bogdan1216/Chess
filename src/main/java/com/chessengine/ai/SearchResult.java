package com.chessengine.ai;

import com.chessengine.engine.model.Move;

import java.util.Objects;
import java.util.Optional;

/** Exact root score and per-search count of terminal or depth-cutoff evaluations. */
public record SearchResult(Optional<Move> bestMove, int score, long evaluatedLeaves) {
    public SearchResult {
        Objects.requireNonNull(bestMove, "bestMove must not be null");
        if (evaluatedLeaves < 1) {
            throw new IllegalArgumentException("evaluatedLeaves must be at least 1");
        }
    }
}
