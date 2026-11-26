package com.chessengine.ai;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Position;
import com.chessengine.game.GameState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.chessengine.ChessPositions.board;
import static com.chessengine.engine.model.PieceColor.BLACK;
import static com.chessengine.engine.model.PieceColor.WHITE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PositionEvaluatorTest {
    private final PositionEvaluator evaluator = new PositionEvaluator();

    @Test
    void initialPositionHasEqualMaterial() {
        assertEquals(0, evaluator.evaluate(Board.initialPosition()));
    }

    @Test
    void twoKingsAndEmptyBoardHaveNoMaterialValue() {
        assertEquals(0, evaluator.evaluate(board("wKe1", "bKe8")));
        assertEquals(0, evaluator.evaluate(board()));
    }

    @ParameterizedTest
    @CsvSource({"wPa2,100", "bPa7,-100", "wNb1,320", "bNb8,-320",
            "wBc1,330", "bBc8,-330", "wRa1,500", "bRa8,-500",
            "wQd1,900", "bQd8,-900"})
    void extraMaterialUsesRequestedValuesAndColorSign(String extraPiece, int expected) {
        assertEquals(expected, evaluator.evaluate(board("wKe1", "bKe8", extraPiece)));
    }

    @Test
    void multipleMaterialDifferencesAreSummed() {
        Board position = board("wKe1", "bKe8", "wQd4", "wRa1", "wBc1", "wNb1", "wPa2", "wPb2",
                "bQd8", "bRa8", "bRh8", "bBf8", "bNg8", "bPa7");
        // White has 2250 and Black has 2650; the extra black rook outweighs one white pawn.
        assertEquals(-400, evaluator.evaluate(position));
    }

    @Test
    void equalMaterialScoresZeroRegardlessOfSquares() {
        Board position = board("wKe1", "bKe8", "wQa1", "wNb2", "wBc3", "wRd4", "wPe5",
                "bQh8", "bNg7", "bBf6", "bRe4", "bPd3");
        assertEquals(0, evaluator.evaluate(position));
    }

    @Test
    void kingPlacementDoesNotAffectScore() {
        assertEquals(900, evaluator.evaluate(board("wKe1", "bKe8", "wQc4")));
        assertEquals(900, evaluator.evaluate(board("wKa8", "bKh1", "wQc4")));
    }

    @Test
    void sideToMoveDoesNotChangeFixedWhitePerspective() {
        Board position = board("wKe1", "bKe8", "wPa2");
        GameState whiteToMove = new GameState(position, WHITE);
        GameState blackToMove = new GameState(position, BLACK);
        assertEquals(100, evaluator.evaluate(whiteToMove.board()));
        assertEquals(100, evaluator.evaluate(blackToMove.board()));
    }

    @Test
    void mateAndStalematePositionsStillReceiveMaterialScores() {
        assertEquals(900, evaluator.evaluate(board("bKa8", "wKc6", "wQb7")));
        assertEquals(900, evaluator.evaluate(board("bKa8", "wKc6", "wQb6")));
    }

    @Test
    void repeatedEvaluationIsDeterministicAndLeavesEverySquareUnchanged() {
        Board position = board("wKe1", "bKe8", "wQh8", "bRa1", "wNb4");
        Board expected = board("wKe1", "bKe8", "wQh8", "bRa1", "wNb4");
        assertEquals(720, evaluator.evaluate(position));
        assertEquals(720, evaluator.evaluate(position));
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position square = new Position(file, rank);
                assertEquals(expected.pieceAt(square), position.pieceAt(square));
            }
        }
    }

    @Test
    void nullBoardIsRejected() {
        assertThrows(NullPointerException.class, () -> evaluator.evaluate(null));
    }
}
