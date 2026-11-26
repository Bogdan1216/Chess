package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.PieceColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class AttackDetectorTest {
    private final AttackDetector detector = new AttackDetector();

    @ParameterizedTest
    @CsvSource({"wPd4,WHITE,c5,e5,d5,c3", "bPd5,BLACK,c4,e4,d4,c6"})
    void pawnAttacksDiagonallyButNotForwardOrBackward(String pawn, PieceColor color,
                                                     String left, String right, String ahead, String behind) {
        Board board = board(pawn);
        assertTrue(detector.isSquareAttacked(board, square(left), color));
        assertTrue(detector.isSquareAttacked(board, square(right), color));
        assertFalse(detector.isSquareAttacked(board, square(ahead), color));
        assertFalse(detector.isSquareAttacked(board, square(behind), color));
    }

    @ParameterizedTest
    @CsvSource({"wNd4,f5,f4", "wBd4,h8,h7", "wRd4,d8,e8",
            "wQd4,h8,h7", "wQd4,h4,h5", "wKd4,e5,f5"})
    void attacksFollowEachPiecePattern(String piece, String attacked, String safe) {
        Board board = board(piece);
        assertTrue(detector.isSquareAttacked(board, square(attacked), WHITE));
        assertFalse(detector.isSquareAttacked(board, square(safe), WHITE));
        assertFalse(detector.isSquareAttacked(board, square(attacked), BLACK));
    }

    @ParameterizedTest
    @CsvSource({"wRa1,wPa3,a3,a4", "wBa1,bPc3,c3,d4", "wQa1,wNc3,c3,d4"})
    void occupiedSquaresAreAttackedButBlockSlidingRays(String attacker, String blocker,
                                                       String occupied, String beyond) {
        Board board = board(attacker, blocker);
        assertTrue(detector.isSquareAttacked(board, square(occupied), WHITE));
        assertFalse(detector.isSquareAttacked(board, square(beyond), WHITE));
    }

    @Test
    void pinnedKnightStillAttacksAndJumpsOverPieces() {
        Board board = board("wKe1", "wNe2", "bRe8", "bKa8", "wPd3", "wPf2");
        assertTrue(detector.isSquareAttacked(board, square("f4"), WHITE));
    }

    @Test
    void detectsCheckForBothColorsAndDoubleCheck() {
        assertTrue(detector.isInCheck(board("wKe1", "bKa8", "bRe8"), WHITE));
        assertTrue(detector.isInCheck(board("wKa1", "bKe8", "wRe1"), BLACK));
        Board doubleCheck = board("wKe1", "bKa8", "bRe8", "bBb4");
        assertTrue(detector.isInCheck(doubleCheck, WHITE));
        assertFalse(detector.isInCheck(Board.initialPosition(), WHITE));
        assertFalse(detector.isInCheck(Board.initialPosition(), BLACK));
    }

    @Test
    void adjacentKingsAttackEachOther() {
        Board board = board("wKe1", "bKe2");
        assertTrue(detector.isInCheck(board, WHITE));
        assertTrue(detector.isInCheck(board, BLACK));
    }

    @Test
    void missingOrDuplicateRequiredKingAndNullInputsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> detector.isInCheck(board("bKe8"), WHITE));
        assertThrows(IllegalArgumentException.class, () -> detector.isInCheck(board("wKe1"), BLACK));
        assertThrows(IllegalArgumentException.class,
                () -> detector.isInCheck(board("wKe1", "wKd1"), WHITE));
        assertThrows(NullPointerException.class, () -> detector.isInCheck(null, WHITE));
        assertThrows(NullPointerException.class, () -> detector.isInCheck(board(), null));
        assertThrows(NullPointerException.class, () -> detector.isSquareAttacked(null, square("e1"), WHITE));
        assertThrows(NullPointerException.class, () -> detector.isSquareAttacked(board(), null, WHITE));
        assertThrows(NullPointerException.class, () -> detector.isSquareAttacked(board(), square("e1"), null));
    }
}
