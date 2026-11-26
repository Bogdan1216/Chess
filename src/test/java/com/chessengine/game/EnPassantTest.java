package com.chessengine.game;

import com.chessengine.engine.model.*;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.engine.rules.AttackDetector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class EnPassantTest {
    private final MoveExecutor executor = new MoveExecutor();

    @Test
    void enPassantCanRemoveThePawnGivingCheck() {
        GameState state = new GameState(board("wKe4", "bKe8", "wPe5", "bPd7"), BLACK);
        state = executor.applyMove(state, move("d7", "d5"));
        assertEquals(GameStatus.CHECK, new GameStatusEvaluator().evaluate(state));
        GameState escaped = executor.applyMove(state, move("e5", "d6"));
        assertTrue(escaped.board().pieceAt(square("d5")).isEmpty());
        assertFalse(new AttackDetector().isInCheck(escaped.board(), WHITE));
    }

    @ParameterizedTest
    @CsvSource({"BLACK,wPe5,bPd7,d7,d5,e5,d6", "WHITE,bPd4,wPe2,e2,e4,d4,e3"})
    void capturesBothColorsAndPreservesPreviousStates(PieceColor firstPlayer, String capturingPawn,
                                                      String advancingPawn, String from, String to,
                                                      String capturingFrom, String target) {
        GameState beforeAdvance = new GameState(board("wKe1", "bKe8", capturingPawn, advancingPawn), firstPlayer);
        GameState opportunity = executor.applyMove(beforeAdvance, move(from, to));
        var history = opportunity.repetitions();
        assertEquals(square(target), opportunity.enPassantTarget().orElseThrow());
        GameState captured = executor.applyMove(opportunity, move(capturingFrom, target));
        assertTrue(captured.board().pieceAt(square(to)).isEmpty());
        assertTrue(captured.board().pieceAt(square(capturingFrom)).isEmpty());
        assertEquals(new Piece(PieceType.PAWN, opportunity.activePlayer()),
                captured.board().pieceAt(square(target)).orElseThrow());
        assertTrue(captured.enPassantTarget().isEmpty());
        assertEquals(0, captured.halfmoveClock());
        assertTrue(opportunity.board().pieceAt(square(to)).isPresent());
        assertTrue(opportunity.board().pieceAt(square(target)).isEmpty());
        assertEquals(history, opportunity.repetitions());
    }

    @Test
    void opportunityExpiresAfterAnotherMoveAndCannotBeInferredFromPlacement() {
        GameState state = new GameState(board("wKe1", "bKe8", "wPe5", "bPd7"), BLACK);
        state = executor.applyMove(state, move("d7", "d5"));
        GameState identicalPlacementWithoutHistory = new GameState(state.board(), WHITE);
        assertThrows(IllegalArgumentException.class,
                () -> executor.applyMove(identicalPlacementWithoutHistory, move("e5", "d6")));
        state = executor.applyMove(state, move("e1", "f1"));
        assertTrue(state.enPassantTarget().isEmpty());
        state = executor.applyMove(state, move("e8", "f8"));
        GameState expired = state;
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(expired, move("e5", "d6")));
    }

    @Test
    void captureCannotExposeKingAlongRankAndSimulationDoesNotAlterHistory() {
        GameState state = new GameState(board("wKh5", "bKa8", "bRa5", "wPg5", "bPf7"), BLACK);
        GameState opportunity = executor.applyMove(state, move("f7", "f5"));
        var before = opportunity.repetitions();
        assertFalse(new LegalMoveGenerator().generateMoves(opportunity.board(), WHITE,
                opportunity.castlingRights(), opportunity.enPassantTarget()).contains(move("g5", "f6")));
        assertThrows(IllegalArgumentException.class, () -> executor.applyMove(opportunity, move("g5", "f6")));
        assertEquals(before, opportunity.repetitions());
        assertTrue(opportunity.board().pieceAt(square("f5")).isPresent());
    }
}
