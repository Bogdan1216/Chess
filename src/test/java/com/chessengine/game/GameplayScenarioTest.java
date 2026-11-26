package com.chessengine.game;

import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.rules.AttackDetector;
import org.junit.jupiter.api.Test;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class GameplayScenarioTest {
    private final MoveExecutor executor = new MoveExecutor();
    private final GameStatusEvaluator evaluator = new GameStatusEvaluator();

    @Test
    void openingWithExchangesIsDeterministicAndPreservesInitialState() {
        GameState initial = GameState.initial();
        String sequence = "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5c6 d7c6 d2d4 e5d4 d1d4";
        GameState first = play(initial, sequence);
        GameState second = play(initial, sequence);
        assertEquals(first.positionKey(), second.positionKey());
        assertEquals(first.repetitions(), second.repetitions());
        assertEquals(first.halfmoveClock(), second.halfmoveClock());
        assertPiece(first, "d4", PieceType.QUEEN, WHITE);
        assertPiece(first, "c6", PieceType.PAWN, BLACK);
        assertEquals(28, first.positionKey().pieces().size());
        assertEquals(BLACK, first.activePlayer());
        assertEquals(GameState.initial().positionKey(), initial.positionKey());
        assertEquals(1, initial.currentPositionOccurrences());
    }

    @Test
    void scholarsMateIdentifiesWhiteWinnerAndRejectsFurtherPlay() {
        GameState mate = play(GameState.initial(), "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7");
        assertEquals(GameStatus.CHECKMATE, evaluator.evaluate(mate));
        assertEquals(WHITE, evaluator.winner(mate).orElseThrow());
        assertThrows(IllegalStateException.class, () -> executor.applyMove(mate, move("a7", "a6")));
    }

    @Test
    void bothPlayersCanCastleKingsideDuringAnOpening() {
        GameState state = play(GameState.initial(),
                "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 e1g1 f8c5 d2d3 e8g8");
        assertPiece(state, "g1", PieceType.KING, WHITE);
        assertPiece(state, "f1", PieceType.ROOK, WHITE);
        assertPiece(state, "g8", PieceType.KING, BLACK);
        assertPiece(state, "f8", PieceType.ROOK, BLACK);
        assertFalse(state.castlingRights().whiteQueenside());
        assertFalse(state.castlingRights().blackQueenside());
    }

    @Test
    void bothPlayersCanCastleQueensideDuringAnOpening() {
        GameState state = play(GameState.initial(),
                "d2d4 d7d5 b1c3 b8c6 c1f4 c8f5 d1d2 d8d7 e1c1 e8c8");
        assertPiece(state, "c1", PieceType.KING, WHITE);
        assertPiece(state, "d1", PieceType.ROOK, WHITE);
        assertPiece(state, "c8", PieceType.KING, BLACK);
        assertPiece(state, "d8", PieceType.ROOK, BLACK);
        assertTrue(state.board().pieceAt(square("a1")).isEmpty());
        assertTrue(state.board().pieceAt(square("a8")).isEmpty());
    }

    @Test
    void openingCreatesRealEnPassantOpportunity() {
        GameState before = play(GameState.initial(), "e2e4 a7a6 e4e5 d7d5");
        GameState after = executor.applyMove(before, move("e5", "d6"));
        assertPiece(after, "d6", PieceType.PAWN, WHITE);
        assertTrue(after.board().pieceAt(square("d5")).isEmpty());
        assertTrue(after.enPassantTarget().isEmpty());
        assertPiece(before, "d5", PieceType.PAWN, BLACK);
    }

    @Test
    void bothPlayersCanReachCaptureUnderpromotionFromInitialPosition() {
        GameState before = play(GameState.initial(), "a2a4 h7h5 a4a5 h5h4 a5a6 h4h3 a6b7 h3g2");
        GameState whitePromoted = executor.applyMove(before,
                new Move(square("b7"), square("a8"), PieceType.KNIGHT));
        GameState bothPromoted = executor.applyMove(whitePromoted,
                new Move(square("g2"), square("h1"), PieceType.KNIGHT));
        assertPiece(bothPromoted, "a8", PieceType.KNIGHT, WHITE);
        assertPiece(bothPromoted, "h1", PieceType.KNIGHT, BLACK);
        assertPiece(before, "a8", PieceType.ROOK, BLACK);
        assertPiece(whitePromoted, "h1", PieceType.ROOK, WHITE);
        assertEquals(WHITE, bothPromoted.activePlayer());
    }

    @Test
    void quietMoveCanReachStalemateAndPreservePreviousPlayableState() {
        GameState before = new GameState(board("bKa8", "wKc6", "wQc7"), WHITE);
        GameState stalemate = executor.applyMove(before, move("c7", "b6"));
        assertEquals(GameStatus.IN_PROGRESS, evaluator.evaluate(before));
        assertEquals(GameStatus.STALEMATE, evaluator.evaluate(stalemate));
        assertTrue(evaluator.winner(stalemate).isEmpty());
        assertThrows(IllegalStateException.class, () -> executor.applyMove(stalemate, move("a8", "a7")));
    }

    @Test
    void discoveredCheckMustBeAnsweredAndRejectedReplyPreservesAllMetadata() {
        GameState before = new GameState(board("wKa1", "wRe1", "wBe2", "bKe8", "bPa7"), WHITE);
        GameState checked = executor.applyMove(before, move("e2", "d3"));
        assertTrue(new AttackDetector().isInCheck(checked.board(), BLACK));
        assertEquals(GameStatus.CHECK, evaluator.evaluate(checked));
        var key = checked.positionKey();
        var repetitions = checked.repetitions();
        int clock = checked.halfmoveClock();
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(checked, move("a7", "a6")));
        assertEquals(key, checked.positionKey());
        assertEquals(repetitions, checked.repetitions());
        assertEquals(clock, checked.halfmoveClock());
        assertEquals(BLACK, checked.activePlayer());
    }

    private GameState play(GameState state, String sequence) {
        for (String notation : sequence.split(" ")) {
            state = executor.applyMove(state, move(notation.substring(0, 2), notation.substring(2, 4)));
        }
        return state;
    }

    private void assertPiece(GameState state, String square, PieceType type, PieceColor color) {
        assertEquals(new Piece(type, color), state.board().pieceAt(square(square)).orElseThrow());
    }
}
