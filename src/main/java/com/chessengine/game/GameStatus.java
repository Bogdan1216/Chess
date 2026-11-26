package com.chessengine.game;

public enum GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    STALEMATE,
    DRAW_DEAD_POSITION,
    DRAW_FIVEFOLD_REPETITION,
    DRAW_SEVENTY_FIVE_MOVE,
    DRAW_FIFTY_MOVE_CLAIM,
    DRAW_THREEFOLD_REPETITION_CLAIM;

    public boolean isFinished() {
        return this != IN_PROGRESS && this != CHECK;
    }

    public boolean isDraw() {
        return isFinished() && this != CHECKMATE;
    }
}
