package com.chessengine.ai;

import com.chessengine.engine.model.CastlingRights;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.game.DrawClaim;
import com.chessengine.game.DrawClaimService;
import com.chessengine.game.GameState;
import com.chessengine.game.GameStatusEvaluator;
import com.chessengine.game.MoveExecutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class AlphaBetaSearchTest {
    private final MinimaxSearch search = new MinimaxSearch();
    private final LegalMoveGenerator generator = new LegalMoveGenerator();
    private final MoveExecutor executor = new MoveExecutor();

    @Test
    void bothStatisticsEntryPointsRejectNullState() {
        assertThrows(NullPointerException.class, () -> search.search(null, 1));
        assertThrows(NullPointerException.class, () -> search.searchWithAlphaBeta(null, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void bothEntryPointsRejectNonPositiveDepth(int depth) {
        assertThrows(IllegalArgumentException.class, () -> search.search(GameState.initial(), depth));
        assertThrows(IllegalArgumentException.class, () -> search.searchWithAlphaBeta(GameState.initial(), depth));
    }

    static Stream<Arguments> comparisonPositions() {
        return Stream.of(
                Arguments.of(new GameState(board("wKh1", "wRa1", "bKh8", "bQa4"), WHITE), 3),
                Arguments.of(new GameState(board("wKh1", "wQa5", "bKh8", "bRa8"), BLACK), 3),
                Arguments.of(new GameState(board("wKg1", "wQb1", "bKg8", "bPb4", "bRb8"), WHITE), 2),
                Arguments.of(new GameState(board("bKg8", "bQb8", "wKg1", "wPb5", "wRb1"), BLACK), 2),
                Arguments.of(new GameState(board("wKe1", "bKa8", "bRe8"), WHITE), 3),
                Arguments.of(new GameState(board("wKa1", "wPa2", "bKh8", "bPh7"), WHITE), 3),
                Arguments.of(new GameState(board("wKa1", "wPa2", "bKh8", "bPh7"), BLACK), 3),
                Arguments.of(new GameState(board("wKe1", "bKe8", "wPa7"), WHITE), 2));
    }

    @ParameterizedTest
    @MethodSource("comparisonPositions")
    void optimizedSearchMatchesPlainScoreAndMoveWithoutEvaluatingMoreLeaves(GameState state, int depth) {
        SearchResult plain = search.search(state, depth);
        SearchResult optimized = search.searchWithAlphaBeta(state, depth);
        assertSameDecision(plain, optimized);
        assertTrue(optimized.evaluatedLeaves() <= plain.evaluatedLeaves());
        assertTrue(legalMoves(state).contains(optimized.bestMove().orElseThrow()));
    }

    @ParameterizedTest
    @CsvSource({"WHITE,wRa1,bQa4,a1,a4,500", "BLACK,bRa8,wQa5,a8,a5,-500"})
    void captureScoresRetainFixedWhitePerspective(PieceColor player, String rook, String queen,
                                                 String source, String target, int expectedScore) {
        GameState state = new GameState(board("wKh1", "bKh8", rook, queen), player);
        SearchResult result = search.searchWithAlphaBeta(state, 1);
        assertEquals(expectedScore, result.score());
        assertEquals(Optional.of(move(source, target)), result.bestMove());
        assertEquals(legalMoves(state).size(), result.evaluatedLeaves());
    }

    @ParameterizedTest
    @CsvSource({"WHITE,wKa1,wPa2,bKh8,bPh7", "BLACK,wKa1,wPa2,bKh8,bPh7"})
    void tiedRootBoundsKeepFirstLegalMoveAndDemonstratePruning(PieceColor player, String whiteKing, String whitePawn,
                                         String blackKing, String blackPawn) {
        GameState state = new GameState(board(whiteKing, whitePawn, blackKing, blackPawn), player);
        SearchResult plain = search.search(state, 3);
        SearchResult optimized = search.searchWithAlphaBeta(state, 3);
        assertEquals(0, optimized.score());
        assertEquals(Optional.of(legalMoves(state).getFirst()), optimized.bestMove());
        assertSameDecision(plain, optimized);
        assertTrue(optimized.evaluatedLeaves() < plain.evaluatedLeaves());
        System.out.printf("Pawn fixture (%s), depth 3: Minimax=%d, Alpha-Beta=%d evaluated leaves%n",
                player, plain.evaluatedLeaves(), optimized.evaluatedLeaves());
    }

    @ParameterizedTest
    @CsvSource({"WHITE,wKg1,wQb2,bKg8,bPb4,bRb8,b2,c3,-600,300",
            "BLACK,bKg8,bQb7,wKg1,wPb5,wRb1,b7,c6,600,-300"})
    void laterWorseMoveCannotReplaceIncumbentUsingAnEqualCutoffBound(
            PieceColor player, String king, String queen, String enemyKing, String pawn, String rook,
            String source, String temptingTarget, int temptingScore, int bestScore) {
        GameState state = new GameState(board(king, queen, enemyKing, pawn, rook), player);
        Move tempting = move(source, temptingTarget);
        // A quiet pawn reply matches the incumbent, but a later diagonal reply wins the queen.
        assertEquals(temptingScore, search.search(executor.applyMove(state, tempting), 1).score());
        SearchResult plain = search.search(state, 2);
        SearchResult optimized = search.searchWithAlphaBeta(state, 2);
        assertEquals(bestScore, optimized.score());
        assertEquals(Optional.of(legalMoves(state).getFirst()), optimized.bestMove());
        assertNotEquals(Optional.of(tempting), optimized.bestMove());
        assertSameDecision(plain, optimized);
    }

    @ParameterizedTest
    @CsvSource({"BLACK,wKc6,wQb7,bKa8,100000", "WHITE,bKc3,bQb2,wKa1,-100000"})
    void terminalMatesUseCorrectScoreAndCountOneLeaf(PieceColor activePlayer, String king,
                                                   String queen, String loser, int expectedScore) {
        GameState state = new GameState(board(king, queen, loser), activePlayer);
        SearchResult optimized = search.searchWithAlphaBeta(state, 3);
        assertEquals(expectedScore, optimized.score());
        assertTrue(optimized.bestMove().isEmpty());
        assertEquals(1, optimized.evaluatedLeaves());
        assertEquals(search.search(state, 3), optimized);
    }

    @ParameterizedTest
    @CsvSource({"WHITE,wKc6,wQb4,bKa8,b4,b7,99999", "BLACK,bKc3,bQb5,wKa1,b5,b2,-99999"})
    void fasterMatePreferenceMatchesPlainSearch(PieceColor player, String king, String queen,
                                               String enemyKing, String source, String destination,
                                               int expectedScore) {
        GameState state = new GameState(board(king, queen, enemyKing), player);
        SearchResult plain = search.search(state, 3);
        SearchResult optimized = search.searchWithAlphaBeta(state, 3);
        assertSameDecision(plain, optimized);
        assertEquals(expectedScore, optimized.score());
        assertEquals(Optional.of(move(source, destination)), optimized.bestMove());
        assertTrue(optimized.evaluatedLeaves() <= plain.evaluatedLeaves());
    }

    @Test
    void visibleMateBeatsMaterialGainAtDepthOne() {
        GameState state = new GameState(board("wKc6", "wQb5", "bKa8", "bRh5"), WHITE);
        SearchResult optimized = search.searchWithAlphaBeta(state, 1);
        assertEquals(99_999, optimized.score());
        assertNotEquals(Optional.of(move("b5", "h5")), optimized.bestMove());
        assertSameDecision(search.search(state, 1), optimized);
    }

    @Test
    void forcedLossIsDelayedWhenBothMateDistancesAreVisible() {
        // Three pieces keep this depth-four fixture small: ...Ka6 loses in two plies,
        // while ...Ka8 postpones the forced mate until the fourth ply.
        GameState state = new GameState(board("wKc6", "wQd5", "bKa7"), BLACK);
        assertEquals(99_998, search.score(executor.applyMove(state, move("a7", "a6")), 3, 1));
        assertEquals(99_996, search.score(executor.applyMove(state, move("a7", "a8")), 3, 1));
        SearchResult plain = search.search(state, 4);
        SearchResult optimized = search.searchWithAlphaBeta(state, 4);
        assertEquals(99_996, optimized.score());
        assertEquals(Optional.of(move("a7", "a8")), optimized.bestMove());
        assertSameDecision(plain, optimized);
        assertTrue(optimized.evaluatedLeaves() <= plain.evaluatedLeaves());
    }

    @Test
    void terminalDrawsScoreZeroAndReturnNoMove() {
        List<GameState> states = List.of(
                new GameState(board("wKc6", "wQb6", "bKa8"), BLACK),
                new GameState(board("wKe1", "bKe8", "wBc1"), WHITE),
                new GameState(board("wKh1", "wRa1", "bKh8"), WHITE,
                        CastlingRights.none(), Optional.empty(), 150),
                new DrawClaimService().claimDraw(new GameState(board("wKh1", "wRa1", "bKh8"), WHITE,
                        CastlingRights.none(), Optional.empty(), 100), DrawClaim.FIFTY_MOVE));
        for (GameState state : states) {
            SearchResult result = search.searchWithAlphaBeta(state, 2);
            assertEquals(0, result.score());
            assertEquals(1, result.evaluatedLeaves());
            assertTrue(result.bestMove().isEmpty());
            assertEquals(search.search(state, 2), result);
        }
    }

    @Test
    void claimableDrawDoesNotTerminateSearchOrCreateClaim() {
        GameState state = new GameState(board("wKh1", "wRa1", "bKh8"), WHITE,
                CastlingRights.none(), Optional.empty(), 100);
        assertFalse(new GameStatusEvaluator().availableDrawClaims(state).isEmpty());
        SearchResult result = search.searchWithAlphaBeta(state, 2);
        assertEquals(500, result.score());
        assertTrue(result.bestMove().isPresent());
        assertTrue(state.claimedDraw().isEmpty());
        assertSameDecision(search.search(state, 2), result);
    }

    @Test
    void searchResultsAndStatisticsAreIndependentAcrossRepeatedCalls() {
        GameState state = new GameState(board("wKa1", "wPa2", "bKh8", "bPh7"), WHITE);
        SearchResult first = search.searchWithAlphaBeta(state, 3);
        search.search(new GameState(board("wKc6", "wQb7", "bKa8"), BLACK), 1);
        SearchResult repeated = search.searchWithAlphaBeta(state, 3);
        assertEquals(first, repeated);
        assertSameDecision(search.search(state, 3), repeated);
    }

    @Test
    void castlingRightsCountersHistoryAndAllSquaresRemainUnchanged() {
        CastlingRights rights = new CastlingRights(true, false, false, true);
        GameState state = new GameState(board("wKe1", "wRh1", "bKe8", "bRa8"), WHITE,
                rights, Optional.empty(), 17);
        var board = state.board();
        var key = state.positionKey();
        var history = state.repetitions();
        SearchResult optimized = search.searchWithAlphaBeta(state, 2);
        assertSameDecision(search.search(state, 2), optimized);
        assertSame(board, state.board());
        assertEquals(key, state.positionKey());
        assertEquals(history, state.repetitions());
        assertEquals(rights, state.castlingRights());
        assertEquals(17, state.halfmoveClock());
        assertEquals(WHITE, state.activePlayer());
    }

    @Test
    void enPassantOpportunityRemainsAvailableAfterSearch() {
        GameState before = new GameState(board("wKe1", "bKe8", "wPe5", "bPd7"), BLACK);
        GameState state = executor.applyMove(before, move("d7", "d5"));
        var key = state.positionKey();
        var history = state.repetitions();
        SearchResult result = search.searchWithAlphaBeta(state, 2);
        assertSameDecision(search.search(state, 2), result);
        assertEquals(Optional.of(move("e5", "d6")), result.bestMove());
        assertEquals(Optional.of(square("d6")), state.enPassantTarget());
        assertEquals(key, state.positionKey());
        assertEquals(history, state.repetitions());
        assertEquals(0, state.halfmoveClock());
    }

    private List<Move> legalMoves(GameState state) {
        return generator.generateMoves(state.board(), state.activePlayer(),
                state.castlingRights(), state.enPassantTarget());
    }

    private void assertSameDecision(SearchResult plain, SearchResult optimized) {
        assertEquals(plain.score(), optimized.score());
        assertEquals(plain.bestMove(), optimized.bestMove());
    }
}
