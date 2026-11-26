package com.chessengine.game;

import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceType;
import org.junit.jupiter.api.Test;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class GameStatusEvaluatorTest {
    private final GameStatusEvaluator evaluator = new GameStatusEvaluator();
    private final MoveExecutor executor = new MoveExecutor();

    @Test
    void promotionOnlyEscapeCanNowBePlayedWithoutFalseStalemate() {
        GameState state = new GameState(board("wKa1", "bKc3", "bQb3", "wPh7"), WHITE);
        assertEquals(GameStatus.IN_PROGRESS, evaluator.evaluate(state));
        GameState promoted = executor.applyMove(state, new Move(
                square("h7"), square("h8"), PieceType.QUEEN));
        assertEquals(PieceType.QUEEN,
                promoted.board().pieceAt(square("h8")).orElseThrow().type());
        assertEquals(GameStatus.IN_PROGRESS, evaluator.evaluate(state));
    }

    @Test
    void foolsMateEndsGameWithBlackWinnerAndPreservesPreviousState() {
        GameState state = GameState.initial();
        state = executor.applyMove(state, move("f2", "f3"));
        state = executor.applyMove(state, move("e7", "e5"));
        GameState beforeMate = executor.applyMove(state, move("g2", "g4"));
        GameState mate = executor.applyMove(beforeMate, move("d8", "h4"));
        assertEquals(GameStatus.CHECKMATE, evaluator.evaluate(mate));
        assertEquals(BLACK, evaluator.winner(mate).orElseThrow());
        assertTrue(evaluator.evaluate(mate).isFinished());
        assertFalse(evaluator.evaluate(mate).isDraw());
        assertThrows(IllegalStateException.class, () -> executor.applyMove(mate, move("a2", "a3")));
        assertEquals(GameStatus.IN_PROGRESS, evaluator.evaluate(beforeMate));
        assertTrue(beforeMate.board().pieceAt(square("h4")).isEmpty());
        assertEquals(GameStatus.CHECKMATE, evaluator.evaluate(mate));
    }

    @Test
    void stalemateIsDrawWithoutWinnerAndRejectsFurtherMoves() {
        GameState state = new GameState(board("bKa8", "wKc6", "wQb6"), BLACK);
        assertEquals(GameStatus.STALEMATE, evaluator.evaluate(state));
        assertTrue(evaluator.evaluate(state).isDraw());
        assertTrue(evaluator.winner(state).isEmpty());
        assertThrows(IllegalStateException.class, () -> executor.applyMove(state, move("a8", "a7")));
    }

    @Test
    void checkWithEscapeIsNotCheckmateAndSafeEscapeCanBePlayed() {
        GameState state = new GameState(board("wKe1", "bKa8", "bRe8"), WHITE);
        assertEquals(GameStatus.CHECK, evaluator.evaluate(state));
        assertFalse(evaluator.evaluate(state).isFinished());
        assertTrue(evaluator.winner(state).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(state, move("e1", "e2")));
        GameState escaped = executor.applyMove(state, move("e1", "f1"));
        assertEquals(GameStatus.IN_PROGRESS, evaluator.evaluate(escaped));
        assertEquals(WHITE, state.activePlayer());
    }

    @Test
    void whiteWinnerAndInitialStatusAreReportedCorrectly() {
        GameState mate = new GameState(board("bKa8", "wKc6", "wQb7"), BLACK);
        assertEquals(GameStatus.CHECKMATE, evaluator.evaluate(mate));
        assertEquals(WHITE, evaluator.winner(mate).orElseThrow());
        assertEquals(GameStatus.IN_PROGRESS, evaluator.evaluate(GameState.initial()));
        assertTrue(evaluator.winner(GameState.initial()).isEmpty());
        assertThrows(NullPointerException.class, () -> evaluator.evaluate(null));
    }
}
