package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.*;
import com.chessengine.engine.rules.LegalMoveGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class CastlingTest {
    private final MoveExecutor executor = new MoveExecutor();
    private final LegalMoveGenerator generator = new LegalMoveGenerator();

    @ParameterizedTest
    @CsvSource({"WHITE,e1,g1,h1,f1", "WHITE,e1,c1,a1,d1",
            "BLACK,e8,g8,h8,f8", "BLACK,e8,c8,a8,d8"})
    void castlesBothSidesAndColorsOnIndependentBoard(PieceColor color, String source,
                                                     String destination, String rookSource, String rookDestination) {
        GameState state = state(board("wKe1", "wRa1", "wRh1", "bKe8", "bRa8", "bRh8"), color);
        PositionKey before = state.positionKey();
        GameState result = executor.applyMove(state, move(source, destination));
        assertEquals(new Piece(PieceType.KING, color), result.board().pieceAt(square(destination)).orElseThrow());
        assertEquals(new Piece(PieceType.ROOK, color), result.board().pieceAt(square(rookDestination)).orElseThrow());
        assertTrue(result.board().pieceAt(square(source)).isEmpty());
        assertTrue(result.board().pieceAt(square(rookSource)).isEmpty());
        assertFalse(result.castlingRights().allows(color, true));
        assertFalse(result.castlingRights().allows(color, false));
        assertEquals(1, result.halfmoveClock());
        assertEquals(before, state.positionKey());
        assertEquals(CastlingRights.all(), state.castlingRights());
        assertEquals(1, state.currentPositionOccurrences());
    }

    @ParameterizedTest
    @CsvSource({"wBf1", "bRe8", "bRf8", "bRg8"})
    void rejectsBlockedPathAndCheckOnStartTransitOrDestination(String obstacle) {
        GameState state = state(board("wKe1", "wRh1", "bKa8", obstacle), WHITE);
        assertFalse(generator.generateMoves(state.board(), WHITE, state.castlingRights(), Optional.empty())
                .contains(move("e1", "g1")));
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(state, move("e1", "g1")));
        assertTrue(state.castlingRights().whiteKingside());
    }

    @Test
    void queensideRequiresBFileEmptyButAllowsAttackedBFileAndAttackedRook() {
        GameState blocked = state(board("wKe1", "wRa1", "wNb1", "bKh8"), WHITE);
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(blocked, move("e1", "c1")));
        GameState attacked = state(board("wKe1", "wRa1", "bKh8", "bRa8", "bRb8"), WHITE);
        assertDoesNotThrow(() -> executor.applyMove(attacked, move("e1", "c1")));
    }

    @Test
    void missingOrWrongColorRookAndAbsentRightsPreventCastling() {
        GameState missing = state(board("wKe1", "bKa8", "wPa2"), WHITE);
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(missing, move("e1", "g1")));
        GameState wrongColor = state(board("wKe1", "bKa8", "bRh1"), WHITE);
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(wrongColor, move("e1", "g1")));
        GameState noRights = new GameState(board("wKe1", "wRh1", "bKa8"), WHITE);
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(noRights, move("e1", "g1")));
    }

    @ParameterizedTest
    @CsvSource({"e1,e2", "h1,h2"})
    void rightsAreNotRestoredWhenKingOrRookReturns(String source, String destination) {
        GameState state = state(board("wKe1", "wRh1", "wRa1", "bKe8", "bRa8"), WHITE);
        state = executor.applyMove(state, move(source, destination));
        state = executor.applyMove(state, move("a8", "a7"));
        state = executor.applyMove(state, move(destination, source));
        state = executor.applyMove(state, move("a7", "a8"));
        assertFalse(state.castlingRights().whiteKingside());
        assertEquals(source.equals("h1"), state.castlingRights().whiteQueenside());
        GameState returned = state;
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(returned, move("e1", "g1")));
    }

    @ParameterizedTest
    @CsvSource({"a8,a1,false", "h8,h1,true"})
    void rookMoveAndCaptureRevokeCorrespondingRights(String source, String destination, boolean kingside) {
        GameState original = state(board("wKe1", "wRa1", "wRh1", "bKe8", "bRa8", "bRh8"), BLACK);
        GameState captured = executor.applyMove(original, move(source, destination));
        assertFalse(captured.castlingRights().allows(WHITE, kingside));
        assertFalse(captured.castlingRights().allows(BLACK, kingside));
        assertTrue(captured.castlingRights().allows(WHITE, !kingside));
        assertTrue(original.castlingRights().allows(WHITE, kingside));
    }

    private GameState state(Board board, PieceColor color) {
        return new GameState(board, color, CastlingRights.all(), Optional.empty(), 0);
    }
}
