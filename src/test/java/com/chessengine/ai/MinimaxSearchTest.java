package com.chessengine.ai;

import com.chessengine.engine.model.CastlingRights;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.game.DrawClaim;
import com.chessengine.game.DrawClaimService;
import com.chessengine.game.GameState;
import com.chessengine.game.GameStatus;
import com.chessengine.game.GameStatusEvaluator;
import com.chessengine.game.MoveExecutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class MinimaxSearchTest {
    private final MinimaxSearch search = new MinimaxSearch();
    private final MoveExecutor executor = new MoveExecutor();
    private final GameStatusEvaluator evaluator = new GameStatusEvaluator();
    private final LegalMoveGenerator moveGenerator = new LegalMoveGenerator();

    @Test
    void rejectsNullState() {
        assertThrows(NullPointerException.class, () -> search.findBestMove(null, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveDepth(int depth) {
        assertThrows(IllegalArgumentException.class, () -> search.findBestMove(GameState.initial(), depth));
    }

    @Test
    void whiteMaximizesByCapturingAnUnprotectedQueen() {
        GameState state = new GameState(board("wKh1", "wRa1", "bKh8", "bQa4"), WHITE);
        assertEquals(move("a1", "a4"), search.findBestMove(state, 1).orElseThrow());
        assertEquals(500, search.score(state, 1, 0));
    }

    @Test
    void blackMinimizesByCapturingAnUnprotectedQueen() {
        GameState state = new GameState(board("wKh1", "wQa5", "bKh8", "bRa8"), BLACK);
        assertEquals(move("a8", "a5"), search.findBestMove(state, 1).orElseThrow());
        assertEquals(-500, search.score(state, 1, 0));
    }

    @Test
    void secondPlyAvoidsPawnCaptureThatLosesQueenToRecapture() {
        GameState state = new GameState(board("wKg1", "wQb1", "bKg8", "bPb4", "bRb8"), WHITE);
        Move poisonedPawn = move("b1", "b4");
        assertEquals(poisonedPawn, search.findBestMove(state, 1).orElseThrow());
        Move safeMove = search.findBestMove(state, 2).orElseThrow();
        assertNotEquals(poisonedPawn, safeMove);
        assertTrue(legalMoves(state).contains(safeMove));
        assertEquals(300, search.score(state, 2, 0));
        assertEquals(-500, search.score(executor.applyMove(state, poisonedPawn), 1, 1));
    }

    @Test
    void equalScoresKeepFirstLegalMoveInExistingOrderForEitherPlayer() {
        for (PieceColor color : PieceColor.values()) {
            GameState state = new GameState(board("wKa1", "wPa2", "bKh8", "bPh7"), color);
            Move first = legalMoves(state).getFirst();
            assertEquals(first, search.findBestMove(state, 1).orElseThrow());
            assertEquals(first, search.findBestMove(state, 1).orElseThrow());
        }
    }

    @Test
    void terminalScoringPrecedesMaterialAndDepthCutoff() {
        GameState whiteWin = new GameState(board("wKc6", "wQb7", "bKa8"), BLACK);
        GameState blackWin = new GameState(board("bKc3", "bQb2", "wKa1"), WHITE);
        assertEquals(99_997, search.score(whiteWin, 0, 3));
        assertEquals(-99_997, search.score(blackWin, 0, 3));
        assertTrue(search.findBestMove(whiteWin, 1).isEmpty());
        assertTrue(search.findBestMove(blackWin, 1).isEmpty());
        // A win sooner scores higher; postponing a loss also scores higher.
        assertTrue(search.score(whiteWin, 0, 1) > search.score(whiteWin, 0, 3));
        assertTrue(search.score(blackWin, 0, 3) > search.score(blackWin, 0, 1));
    }

    @Test
    void terminalDrawsScoreZeroEvenWithUnequalMaterial() {
        List<GameState> draws = List.of(
                new GameState(board("wKc6", "wQb6", "bKa8"), BLACK),
                new GameState(board("wKe1", "bKe8", "wBc1"), WHITE),
                new GameState(board("wKh1", "wRa1", "bKh8"), WHITE,
                        CastlingRights.none(), Optional.empty(), 150),
                new DrawClaimService().claimDraw(new GameState(board("wKh1", "wRa1", "bKh8"), WHITE,
                        CastlingRights.none(), Optional.empty(), 100), DrawClaim.FIFTY_MOVE));
        for (GameState state : draws) {
            assertTrue(evaluator.evaluate(state).isDraw());
            assertEquals(0, search.score(state, 0, 2));
            assertTrue(search.findBestMove(state, 2).isEmpty());
        }
    }

    @Test
    void checkWithLegalResponsesIsStillSearched() {
        GameState state = new GameState(board("wKe1", "bKa8", "bRe8"), WHITE);
        assertEquals(GameStatus.CHECK, evaluator.evaluate(state));
        Move response = search.findBestMove(state, 1).orElseThrow();
        assertTrue(legalMoves(state).contains(response));
        assertEquals(-500, search.score(state, 1, 0));
    }

    @Test
    void immediateMateBeatsWinningRookAndIsDetectedAtHorizon() {
        GameState state = new GameState(board("wKc6", "wQb5", "bKa8", "bRh5"), WHITE);
        Move best = search.findBestMove(state, 1).orElseThrow();
        assertEquals(GameStatus.CHECKMATE, evaluator.evaluate(executor.applyMove(state, best)));
        assertNotEquals(move("b5", "h5"), best);
        assertEquals(99_999, search.score(state, 1, 0));
    }

    @ParameterizedTest
    @CsvSource({"WHITE,wKc6,wQb4,bKa8,b4,b5,b7", "BLACK,bKc3,bQb5,wKa1,b5,b4,b2"})
    void fasterMateBeatsEarlierSlowerForcedMate(PieceColor player, String king, String queen,
                                               String enemyKing, String source, String slowTarget,
                                               String fastTarget) {
        GameState state = new GameState(board(king, queen, enemyKing), player);
        Move slowMate = move(source, slowTarget);
        Move fastMate = move(source, fastTarget);
        List<Move> moves = legalMoves(state);
        assertTrue(moves.indexOf(slowMate) < moves.indexOf(fastMate));
        assertEquals(player == WHITE ? 99_997 : -99_997,
                search.score(executor.applyMove(state, slowMate), 2, 1));
        assertEquals(fastMate, search.findBestMove(state, 3).orElseThrow());
        assertEquals(player == WHITE ? 99_999 : -99_999, search.score(state, 3, 0));
    }

    @Test
    void threefoldRemainsPlayableButFivefoldEndsSearch() {
        GameState state = new GameState(board("wKa1", "wRa2", "bKh8", "bRh7"), WHITE);
        for (int cycle = 0; cycle < 4; cycle++) {
            state = executor.applyMove(state, move("a1", "b1"));
            state = executor.applyMove(state, move("h8", "g8"));
            state = executor.applyMove(state, move("b1", "a1"));
            state = executor.applyMove(state, move("g8", "h8"));
            if (cycle == 1) {
                assertTrue(evaluator.availableDrawClaims(state).contains(DrawClaim.THREEFOLD_REPETITION));
                assertTrue(search.findBestMove(state, 1).isPresent());
                assertEquals(3, state.currentPositionOccurrences());
                assertTrue(state.claimedDraw().isEmpty());
            }
        }
        assertEquals(GameStatus.DRAW_FIVEFOLD_REPETITION, evaluator.evaluate(state));
        assertEquals(0, search.score(state, 0, 0));
        assertTrue(search.findBestMove(state, 1).isEmpty());
    }

    @Test
    void merelyClaimableDrawsAreNotTerminalOrAutomaticallyClaimed() {
        GameState state = new GameState(board("wKh1", "wRa1", "bKh8"), WHITE,
                CastlingRights.none(), Optional.empty(), 100);
        assertFalse(evaluator.availableDrawClaims(state).isEmpty());
        assertEquals(500, search.score(state, 0, 0));
        assertTrue(search.findBestMove(state, 1).isPresent());
        assertTrue(state.claimedDraw().isEmpty());
    }

    @Test
    void searchPreservesBoardCastlingCountersAndHistoryAcrossBranches() {
        CastlingRights rights = new CastlingRights(true, false, false, true);
        GameState state = new GameState(board("wKe1", "wRh1", "bKe8", "bRa8"), WHITE,
                rights, Optional.empty(), 17);
        var originalBoard = state.board();
        var key = state.positionKey();
        var history = state.repetitions();
        Move first = search.findBestMove(state, 2).orElseThrow();
        assertEquals(first, search.findBestMove(state, 2).orElseThrow());
        assertTrue(legalMoves(state).contains(first));
        assertSame(originalBoard, state.board());
        assertEquals(key, state.positionKey());
        assertEquals(history, state.repetitions());
        assertEquals(17, state.halfmoveClock());
        assertEquals(rights, state.castlingRights());
        assertEquals(WHITE, state.activePlayer());
        assertTrue(state.enPassantTarget().isEmpty());
    }

    @Test
    void searchCanChooseEnPassantWithoutConsumingInputOpportunity() {
        GameState before = new GameState(board("wKe1", "bKe8", "wPe5", "bPd7"), BLACK);
        GameState state = executor.applyMove(before, move("d7", "d5"));
        var history = state.repetitions();
        assertEquals(move("e5", "d6"), search.findBestMove(state, 1).orElseThrow());
        assertEquals(Optional.of(square("d6")), state.enPassantTarget());
        assertEquals(history, state.repetitions());
        assertTrue(state.board().pieceAt(square("d5")).isPresent());
    }

    @Test
    void searchUsesExplicitPromotionChoicesFromEngine() {
        GameState state = new GameState(board("wKe1", "bKe8", "wPa7"), WHITE);
        assertEquals(new Move(square("a7"), square("a8"), PieceType.QUEEN),
                search.findBestMove(state, 1).orElseThrow());
    }

    private List<Move> legalMoves(GameState state) {
        return moveGenerator.generateMoves(state.board(), state.activePlayer(),
                state.castlingRights(), state.enPassantTarget());
    }
}
