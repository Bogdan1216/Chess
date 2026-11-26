package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.PieceColor;

import java.util.Objects;

public record GameState(Board board, PieceColor activePlayer) {
    public GameState {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(activePlayer, "activePlayer must not be null");
    }

    public static GameState initial() {
        return new GameState(Board.initialPosition(), PieceColor.WHITE);
    }
}
