package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Position;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class LegalMoveGeneratorTest {
    private final LegalMoveGenerator generator = new LegalMoveGenerator();

    @Test
    void kingSafetyUsesPawnAttacksRatherThanPawnAdvances() {
        List<Move> moves = generator.generateMoves(board("wKe4", "bKa8", "bPe6"), WHITE);
        assertTrue(moves.contains(move("e4", "e5")));
        assertFalse(moves.contains(move("e4", "d5")));
        assertFalse(moves.contains(move("e4", "f5")));
    }

    @Test
    void movingKingCannotHideBehindItsOriginalSquare() {
        List<Move> moves = generator.generateMoves(board("wKe2", "bKa8", "bRe8"), WHITE);
        assertFalse(moves.contains(move("e2", "e1")));
    }

    @Test
    void blackPinnedPieceAlsoCannotExposeItsKing() {
        List<Move> moves = generator.generateMoves(board("bKe8", "bRe7", "wRe1", "wKa1"), BLACK);
        assertFalse(moves.contains(move("e7", "d7")));
        assertTrue(moves.contains(move("e7", "e1")));
    }

    @Test
    void initialPlayerHasTwentyMovesAndResultsAreImmutable() {
        List<Move> moves = generator.generateMoves(Board.initialPosition(), WHITE);
        assertEquals(20, moves.size());
        assertTrue(moves.contains(move("e2", "e4")));
        assertFalse(moves.contains(move("e7", "e5")));
        assertThrows(UnsupportedOperationException.class, moves::clear);
    }

    @Test
    void kingCannotEnterOrRemainOnAttackedFile() {
        List<Move> moves = generator.generateMoves(board("wKe1", "bKa8", "bRe8"), WHITE);
        assertEquals(Set.of(move("e1", "d1"), move("e1", "f1"),
                move("e1", "d2"), move("e1", "f2")), Set.copyOf(moves));
    }

    @Test
    void kingCannotCaptureDefendedPieceOrApproachEnemyKing() {
        List<Move> moves = generator.generateMoves(board("wKe1", "bKa8", "bRe8", "bNe2"), WHITE);
        assertFalse(moves.contains(move("e1", "e2")));
        moves = generator.generateMoves(board("wKe1", "bKe3"), WHITE);
        assertFalse(moves.contains(move("e1", "d2")));
        assertFalse(moves.contains(move("e1", "e2")));
        assertFalse(moves.contains(move("e1", "f2")));
    }

    @Test
    void pinnedRookCanStayOnPinLineOrCaptureAttackerButCannotExposeKing() {
        List<Move> moves = generator.generateMoves(board("wKe1", "wRe2", "bRe8", "bKa8"), WHITE);
        assertFalse(moves.contains(move("e2", "d2")));
        assertTrue(moves.contains(move("e2", "e3")));
        assertTrue(moves.contains(move("e2", "e8")));
    }

    @Test
    void checkingRayCanBeBlockedOrAttackerCaptured() {
        Board board = board("wKe1", "wBd2", "bRe8", "bKa8", "wRa1");
        List<Move> moves = generator.generateMoves(board, WHITE);
        assertTrue(moves.contains(move("d2", "e3")));
        assertFalse(moves.contains(move("a1", "a2")));
        moves = generator.generateMoves(board("wKe1", "wRa8", "bRe8", "bKh6"), WHITE);
        assertTrue(moves.contains(move("a8", "e8")));
    }

    @Test
    void doubleCheckAllowsOnlyKingMoves() {
        List<Move> moves = generator.generateMoves(
                board("wKe1", "wRa1", "bKa8", "bRe8", "bBb4"), WHITE);
        assertFalse(moves.isEmpty());
        assertTrue(moves.stream().allMatch(move -> move.source().equals(square("e1"))));
    }

    @Test
    void generationAndSimulationLeaveAllOriginalSquaresUnchanged() {
        Board board = board("wKe1", "wRe2", "bKa8", "bRe8");
        Board expected = board("wKe1", "wRe2", "bKa8", "bRe8");
        generator.generateMoves(board, WHITE);
        generator.generateMoves(board, BLACK);
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                assertEquals(expected.pieceAt(position), board.pieceAt(position));
            }
        }
    }

    @Test
    void boardOnlyQueriesCannotInferSpecialRightsAndPromotionsRequireChoice() {
        List<Move> moves = generator.generateMoves(board("wKe1", "wRa1", "wRh1", "bKe8"), WHITE);
        assertFalse(moves.contains(move("e1", "g1")));
        assertFalse(moves.contains(move("e1", "c1")));
        moves = generator.generateMoves(board("wKe1", "bKe8", "wPe5", "bPd5"), WHITE);
        assertFalse(moves.contains(move("e5", "d6")));
        moves = generator.generateMoves(board("wKe1", "bKe8", "wPa7"), WHITE);
        assertFalse(moves.contains(move("a7", "a8")));
        assertEquals(4, moves.stream().filter(move -> move.source().equals(square("a7"))).count());
    }

    @Test
    void malformedPositionsAndNullArgumentsFailFast() {
        assertThrows(IllegalArgumentException.class, () -> generator.generateMoves(board("wKe1"), WHITE));
        assertThrows(NullPointerException.class, () -> generator.generateMoves(null, WHITE));
        assertThrows(NullPointerException.class, () -> generator.generateMoves(Board.initialPosition(), null));
    }
}
