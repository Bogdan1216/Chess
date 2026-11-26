package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.CastlingRights;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.Position;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GameStateTest {
    @Test
    void initialMetadataAndCustomStateDefaultsAreExplicit() {
        GameState initial = GameState.initial();
        assertEquals(CastlingRights.all(), initial.castlingRights());
        assertTrue(initial.enPassantTarget().isEmpty());
        assertEquals(0, initial.halfmoveClock());
        assertEquals(1, initial.currentPositionOccurrences());
        assertTrue(initial.claimedDraw().isEmpty());
        assertEquals(CastlingRights.none(), new GameState(initial.board(), PieceColor.WHITE).castlingRights());
    }

    @Test
    void rejectsInvalidClockAndEnPassantMetadataAndNullRequiredValues() {
        Board board = Board.initialPosition();
        assertThrows(IllegalArgumentException.class,
                () -> new GameState(board, PieceColor.WHITE, CastlingRights.none(), Optional.empty(), -1));
        assertThrows(NullPointerException.class,
                () -> new GameState(board, PieceColor.WHITE, null, Optional.empty(), 0));
        assertThrows(NullPointerException.class,
                () -> new GameState(board, PieceColor.WHITE, CastlingRights.none(), null, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new GameState(board, PieceColor.WHITE, CastlingRights.none(),
                        Optional.of(new Position(3, 5)), 0));
    }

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
