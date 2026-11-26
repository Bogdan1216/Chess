package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.Position;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GameStateTest {
    @Test
    void initialStateHasStandardBoardWithWhiteToMove() {
        GameState state = GameState.initial();
        Board expected = Board.initialPosition();
        assertEquals(PieceColor.WHITE, state.activePlayer());
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                assertEquals(expected.pieceAt(position), state.board().pieceAt(position));
            }
        }
    }

    @Test
    void rejectsNullBoardAndActivePlayer() {
        assertThrows(NullPointerException.class, () -> new GameState(null, PieceColor.WHITE));
        assertThrows(NullPointerException.class, () -> new GameState(Board.initialPosition(), null));
    }
}
