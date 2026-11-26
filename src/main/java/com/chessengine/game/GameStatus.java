package com.chessengine.game;

public enum GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    STALEMATE;

    public boolean isFinished() {
        return this == CHECKMATE || this == STALEMATE;
    }

    public boolean isDraw() {
        return this == STALEMATE;
    }
}
