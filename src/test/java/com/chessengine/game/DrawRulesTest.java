package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.*;
import com.chessengine.engine.rules.LegalMoveGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class DrawRulesTest {
    private final MoveExecutor executor = new MoveExecutor();
    private final GameStatusEvaluator evaluator = new GameStatusEvaluator();
    private final DrawClaimService claims = new DrawClaimService();

    @Test
    void halfmoveClockIncrementsAndResetsForPawnMovesAndCaptures() {
        GameState state = executor.applyMove(GameState.initial(), move("g1", "f3"));
        assertEquals(1, state.halfmoveClock());
        state = executor.applyMove(state, move("g8", "f6"));
        assertEquals(2, state.halfmoveClock());
        state = executor.applyMove(state, move("e2", "e4"));
        assertEquals(0, state.halfmoveClock());
        GameState capture = new GameState(board("wKe1", "wRa1", "bKe8", "bNa4"),
                WHITE, CastlingRights.none(), Optional.empty(), 42);
        assertEquals(0, executor.applyMove(capture, move("a1", "a4")).halfmoveClock());
    }

    @Test
    void fiftyMoveThresholdAllowsClaimWithoutEndingPlayAutomatically() {
        GameState before = clockState(99);
        assertTrue(evaluator.availableDrawClaims(before).isEmpty());
        GameState eligible = executor.applyMove(before, move("g1", "f3"));
        assertEquals(Set.of(DrawClaim.FIFTY_MOVE), evaluator.availableDrawClaims(eligible));
        assertFalse(evaluator.evaluate(eligible).isFinished());
        assertDoesNotThrow(() -> executor.applyMove(eligible, move("g8", "f6")));
        GameState drawn = claims.claimDraw(eligible, DrawClaim.FIFTY_MOVE);
        assertEquals(GameStatus.DRAW_FIFTY_MOVE_CLAIM, evaluator.evaluate(drawn));
        assertTrue(evaluator.winner(drawn).isEmpty());
        assertThrows(IllegalStateException.class, () -> executor.applyMove(drawn, move("g8", "f6")));
        assertFalse(evaluator.evaluate(eligible).isFinished());
        assertEquals(eligible.positionKey(), drawn.positionKey());
    }

    @Test
    void announcedMoveCanSupportFiftyMoveClaimWithoutBeingPlayed() {
        GameState state = clockState(99);
        assertEquals(Set.of(DrawClaim.FIFTY_MOVE), claims.availableAfter(state, move("g1", "f3")));
        GameState drawn = claims.claimDraw(state, DrawClaim.FIFTY_MOVE, move("g1", "f3"));
        assertEquals(WHITE, drawn.activePlayer());
        assertEquals(99, drawn.halfmoveClock());
        assertTrue(drawn.board().pieceAt(square("g1")).isPresent());
        assertEquals(state.repetitions(), drawn.repetitions());
        assertEquals(GameStatus.DRAW_FIFTY_MOVE_CLAIM, evaluator.evaluate(drawn));
        assertThrows(IllegalArgumentException.class,
                () -> claims.claimDraw(state, DrawClaim.FIFTY_MOVE, move("e2", "e4")));
        assertThrows(IllegalArgumentException.class,
                () -> claims.availableAfter(state, move("e2", "e5")));
    }

    @Test
    void threefoldIsClaimableAndFivefoldIsAutomatic() {
        GameState first = GameState.initial();
        GameState second = knightCycle(first);
        assertEquals(2, second.currentPositionOccurrences());
        assertTrue(evaluator.availableDrawClaims(second).isEmpty());
        GameState third = knightCycle(second);
        assertEquals(3, third.currentPositionOccurrences());
        assertEquals(Set.of(DrawClaim.THREEFOLD_REPETITION), evaluator.availableDrawClaims(third));
        GameState drawn = claims.claimDraw(third, DrawClaim.THREEFOLD_REPETITION);
        assertEquals(GameStatus.DRAW_THREEFOLD_REPETITION_CLAIM, evaluator.evaluate(drawn));
        assertFalse(evaluator.evaluate(third).isFinished());
        GameState fourth = knightCycle(third);
        assertFalse(evaluator.evaluate(fourth).isFinished());
        GameState fifth = knightCycle(fourth);
        assertEquals(GameStatus.DRAW_FIVEFOLD_REPETITION, evaluator.evaluate(fifth));
        assertThrows(IllegalStateException.class, () -> executor.applyMove(fifth, move("g1", "f3")));
        assertEquals(1, first.currentPositionOccurrences());
        assertEquals(3, third.currentPositionOccurrences());
        assertThrows(UnsupportedOperationException.class, () -> third.repetitions().clear());
    }

    @Test
    void repetitionCanBeClaimedByAnnouncingTheThirdOccurrence() {
        GameState state = knightCycle(GameState.initial());
        state = executor.applyMove(state, move("g1", "f3"));
        state = executor.applyMove(state, move("g8", "f6"));
        state = executor.applyMove(state, move("f3", "g1"));
        assertEquals(Set.of(DrawClaim.THREEFOLD_REPETITION), claims.availableAfter(state, move("f6", "g8")));
        GameState drawn = claims.claimDraw(state, DrawClaim.THREEFOLD_REPETITION, move("f6", "g8"));
        assertEquals(BLACK, drawn.activePlayer());
        assertTrue(drawn.board().pieceAt(square("f6")).isPresent());
        assertEquals(GameStatus.DRAW_THREEFOLD_REPETITION_CLAIM, evaluator.evaluate(drawn));
    }

    @Test
    void lostCastlingRightsPreventMatchingEarlierIdenticalPlacement() {
        GameState original = new GameState(board("wKe1", "wRh1", "bKe8", "bRa8"), WHITE,
                CastlingRights.all(), Optional.empty(), 0);
        GameState state = executor.applyMove(original, move("h1", "h2"));
        state = executor.applyMove(state, move("a8", "a7"));
        state = executor.applyMove(state, move("h2", "h1"));
        state = executor.applyMove(state, move("a7", "a8"));
        assertEquals(original.positionKey().pieces(), state.positionKey().pieces());
        assertNotEquals(original.positionKey(), state.positionKey());
        assertEquals(1, state.currentPositionOccurrences());
    }

    @Test
    void positionIdentityIncludesTurnAndOnlyLegallyUsableEnPassant() {
        Board usable = board("wKe1", "bKe8", "wPe5", "bPd5");
        PositionKey withCapture = PositionKey.of(usable, WHITE, CastlingRights.none(), Optional.of(square("d6")));
        assertNotEquals(withCapture, PositionKey.of(usable, WHITE, CastlingRights.none(), Optional.empty()));
        assertNotEquals(PositionKey.of(usable, WHITE, CastlingRights.none(), Optional.empty()),
                PositionKey.of(usable, BLACK, CastlingRights.none(), Optional.empty()));
        Board noCapturer = board("wKe1", "bKe8", "bPd5");
        assertEquals(PositionKey.of(noCapturer, WHITE, CastlingRights.none(), Optional.of(square("d6"))),
                PositionKey.of(noCapturer, WHITE, CastlingRights.none(), Optional.empty()));
        Board pinned = board("wKh5", "bKa8", "bRa5", "wPg5", "bPf5");
        assertEquals(PositionKey.of(pinned, WHITE, CastlingRights.none(), Optional.of(square("f6"))),
                PositionKey.of(pinned, WHITE, CastlingRights.none(), Optional.empty()));
    }

    @Test
    void seventyFiveMovesEndsGameButCheckmateTakesPrecedence() {
        GameState automatic = executor.applyMove(clockState(149), move("g1", "f3"));
        assertEquals(150, automatic.halfmoveClock());
        assertEquals(GameStatus.DRAW_SEVENTY_FIVE_MOVE, evaluator.evaluate(automatic));
        assertThrows(IllegalStateException.class, () -> executor.applyMove(automatic, move("g8", "f6")));
        GameState beforeMate = new GameState(board("wKc6", "wQb6", "bKa8"), WHITE,
                CastlingRights.none(), Optional.empty(), 149);
        GameState mate = executor.applyMove(beforeMate, move("b6", "b7"));
        assertEquals(150, mate.halfmoveClock());
        assertEquals(GameStatus.CHECKMATE, evaluator.evaluate(mate));
        assertEquals(WHITE, evaluator.winner(mate).orElseThrow());
    }

    @ParameterizedTest
    @CsvSource({"'',true", "wBc1,true", "bNb8,true", "wNc1 bNb8,false",
            "wNb1 wNg1,false", "wBc1 bBf8,true", "wBc1 bBc8,false", "wBc1 bNb8,false",
            "wPa2,false", "wRa1,false", "wBc1 wBe3 bBf8,true"})
    void materialDrawDetectionIsConservative(String additionalPieces, boolean expected) {
        String[] extras = additionalPieces.isBlank() ? new String[0] : additionalPieces.split(" ");
        List<String> placements = new ArrayList<>(List.of("wKe1", "bKe8"));
        placements.addAll(List.of(extras));
        GameState state = new GameState(board(placements.toArray(String[]::new)), WHITE);
        assertEquals(expected, new DeadPositionDetector().isDead(state.board()));
        assertEquals(expected, evaluator.evaluate(state) == GameStatus.DRAW_DEAD_POSITION);
        if (expected) {
            assertThrows(IllegalStateException.class, () -> executor.applyMove(state, move("e1", "d1")));
        }
    }

    @Test
    void claimsRejectUnavailableReasonsNullsAndFinishedGames() {
        assertThrows(IllegalArgumentException.class,
                () -> claims.claimDraw(GameState.initial(), DrawClaim.FIFTY_MOVE));
        assertThrows(IllegalArgumentException.class,
                () -> claims.claimDraw(GameState.initial(), DrawClaim.THREEFOLD_REPETITION));
        GameState dead = new GameState(board("wKe1", "bKe8"), WHITE);
        assertTrue(evaluator.availableDrawClaims(dead).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> claims.claimDraw(dead, DrawClaim.FIFTY_MOVE));
        assertThrows(NullPointerException.class, () -> claims.claimDraw(null, DrawClaim.FIFTY_MOVE));
        assertThrows(NullPointerException.class, () -> claims.claimDraw(GameState.initial(), null));
    }

    @Test
    void legalQueriesAndIndependentBranchesNeverChangeOccurrenceCounts() {
        GameState state = GameState.initial();
        var before = state.repetitions();
        new LegalMoveGenerator().generateMoves(state.board(), WHITE, state.castlingRights(), state.enPassantTarget());
        GameState branch = executor.applyMove(state, move("e2", "e4"));
        executor.applyMove(state, move("d2", "d4"));
        assertEquals(before, state.repetitions());
        assertEquals(1, branch.currentPositionOccurrences());
        assertEquals(2, branch.repetitions().size());
    }

    private GameState clockState(int clock) {
        return new GameState(Board.initialPosition(), WHITE, CastlingRights.all(), Optional.empty(), clock);
    }

    private GameState knightCycle(GameState state) {
        state = executor.applyMove(state, move("g1", "f3"));
        state = executor.applyMove(state, move("g8", "f6"));
        state = executor.applyMove(state, move("f3", "g1"));
        return executor.applyMove(state, move("f6", "g8"));
    }
}
