package com.chessengine.ui;

import com.chessengine.ai.MinimaxSearch;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.game.GameState;
import com.chessengine.game.GameStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;

import static com.chessengine.ChessPositions.*;
import static com.chessengine.engine.model.PieceColor.*;
import static org.junit.jupiter.api.Assertions.*;

class AiMoveCoordinatorTest {
    @ParameterizedTest
    @CsvSource({"WHITE,EASY", "WHITE,MEDIUM", "WHITE,HARD",
            "BLACK,EASY", "BLACK,MEDIUM", "BLACK,HARD"})
    void realSearchAndHumanMovesStaySynchronizedAcrossSeveralTurns(PieceColor humanColor, Difficulty difficulty) {
        GameState initial = new GameState(board("wKa1", "wPa2", "bKh8", "bPh7"), WHITE);
        var initialKey = initial.positionKey();
        var initialHistory = initial.repetitions();
        ChessGameController controller = new ChessGameController(initial, GameMode.HUMAN_VS_AI,
                humanColor, difficulty);
        MinimaxSearch search = new MinimaxSearch();
        try (Rig rig = new Rig(controller, (state, depth) -> {
            Move chosen = search.searchWithAlphaBeta(state, depth).bestMove().orElseThrow();
            assertNotEquals(humanColor, state.activePlayer());
            assertTrue(new LegalMoveGenerator().generateMoves(state.board(), state.activePlayer(),
                    state.castlingRights(), state.enPassantTarget()).contains(chosen));
            return Optional.of(chosen);
        })) {
            for (int ply = 0; ply < 6; ply++) {
                assertFalse(controller.status().isFinished());
                GameState before = controller.state();
                if (before.activePlayer() == humanColor) {
                    assertTrue(controller.humanInputAllowed());
                    Move move = firstLegalMove(before, 1).orElseThrow();
                    controller.clickSquare(move.source());
                    controller.clickSquare(move.destination());
                } else {
                    rig.coordinator.requestMove();
                    assertFalse(controller.humanInputAllowed());
                    rig.finishOne();
                }
                assertNotSame(before, controller.state());
                assertNotEquals(before.activePlayer(), controller.state().activePlayer());
                assertTrue(controller.aiError().isEmpty());
                assertFalse(controller.aiThinking());
            }
            assertEquals(List.of(difficulty.depth(), difficulty.depth(), difficulty.depth()), rig.depths);
            assertEquals(initialKey, initial.positionKey());
            assertEquals(initialHistory, initial.repetitions());
        }
    }

    @Test
    void closingDuringNonInterruptibleSearchSuppressesDispatchAndReleasesWorker() throws Exception {
        ChessGameController controller = aiWhiteController(GameState.initial());
        GameState before = controller.state();
        CountDownLatch started = new CountDownLatch(1);
        CompletableFuture<Void> releaseSearch = new CompletableFuture<>();
        Queue<Runnable> completions = new ConcurrentLinkedQueue<>();
        var worker = Executors.newSingleThreadExecutor();
        try (AiMoveCoordinator coordinator = new AiMoveCoordinator(controller, worker, completions::add,
                (state, depth) -> {
                    started.countDown();
                    releaseSearch.join();
                    return firstLegalMove(state, depth);
                }, () -> { })) {
            coordinator.requestMove();
            assertTrue(started.await(5, TimeUnit.SECONDS));
            coordinator.close();
            assertTrue(worker.isShutdown());
            assertFalse(controller.humanInputAllowed());
            releaseSearch.complete(null);
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS));
            assertTrue(completions.isEmpty());
            assertSame(before, controller.state());
            assertFalse(controller.aiThinking());
        } finally {
            releaseSearch.complete(null);
            worker.shutdownNow();
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void humanVsHumanNeverRequestsAiForEitherPlayer() {
        ChessGameController controller = new ChessGameController();
        try (Rig rig = new Rig(controller, (state, depth) -> {
            throw new AssertionError("Human vs Human must not call search");
        })) {
            rig.coordinator.requestMove();
            play(controller, "e2", "e4");
            rig.coordinator.requestMove();
            play(controller, "e7", "e5");
            rig.coordinator.requestMove();
            assertEquals(WHITE, controller.state().activePlayer());
            assertTrue(rig.worker.tasks.isEmpty());
            assertTrue(controller.humanInputAllowed());
        }
    }

    @Test
    void aiCheckmateEndsPlayWithoutRequestingAnotherSearch() {
        ChessGameController controller = aiWhiteController(
                new GameState(board("wKc6", "wQb5", "bKa8"), WHITE));
        try (Rig rig = new Rig(controller, (state, depth) -> Optional.of(move("b5", "b7")))) {
            rig.coordinator.requestMove();
            rig.finishOne();
            assertEquals(GameStatus.CHECKMATE, controller.status());
            assertEquals("Checkmate — White wins", controller.statusText());
            assertFalse(controller.humanInputAllowed());
            rig.coordinator.requestMove();
            assertTrue(rig.worker.tasks.isEmpty());
        }
    }

    @Test
    void defaultCoordinatorUsesRealAlphaBetaAndDispatchesCompletionToOwner() throws Exception {
        ChessGameController controller = aiWhiteController(GameState.initial());
        GameState initial = controller.state();
        Queue<Runnable> completions = new ConcurrentLinkedQueue<>();
        CountDownLatch posted = new CountDownLatch(1);
        try (AiMoveCoordinator coordinator = new AiMoveCoordinator(controller, action -> {
            completions.add(action);
            posted.countDown();
        }, () -> { })) {
            coordinator.requestMove();
            assertTrue(posted.await(5, TimeUnit.SECONDS));
            assertSame(initial, controller.state());
            assertTrue(controller.aiThinking());
            completions.remove().run();
            assertEquals(BLACK, controller.state().activePlayer());
            assertNotSame(initial, controller.state());
            assertTrue(controller.humanInputAllowed());
            assertTrue(controller.aiError().isEmpty());
        }
    }

    @Test
    void humanWhiteMovesFirstAndOnlyOneAiRequestIsQueuedAfterHumanMove() {
        ChessGameController controller = new ChessGameController();
        controller.configure(GameMode.HUMAN_VS_AI, WHITE, Difficulty.EASY);
        try (Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove)) {
            rig.coordinator.requestMove();
            assertTrue(rig.worker.tasks.isEmpty());
            assertTrue(controller.humanInputAllowed());
            play(controller, "e2", "e4");
            GameState beforeAi = controller.state();
            assertFalse(controller.humanInputAllowed());
            rig.coordinator.requestMove();
            rig.coordinator.requestMove();
            assertEquals(1, rig.worker.tasks.size());
            assertTrue(controller.aiThinking());
            assertTrue(controller.statusText().contains("AI thinking"));
            play(controller, "e7", "e5");
            assertSame(beforeAi, controller.state());
            rig.worker.runNext();
            assertSame(beforeAi, controller.state());
            rig.completions.remove().run();
            assertEquals(WHITE, controller.state().activePlayer());
            assertTrue(controller.humanInputAllowed());
            assertFalse(controller.aiThinking());
            assertEquals(1, rig.depths.size());
        }
    }

    @Test
    void aiWhiteStartsWithoutAHumanMoveAndHumanCannotSelectItsPieces() {
        ChessGameController controller = new ChessGameController();
        controller.configure(GameMode.HUMAN_VS_AI, BLACK, Difficulty.EASY);
        try (Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove)) {
            GameState initial = controller.state();
            controller.clickSquare(square("e2"));
            assertTrue(controller.selectedSquare().isEmpty());
            rig.coordinator.requestMove();
            assertEquals(1, rig.worker.tasks.size());
            rig.finishOne();
            assertNotSame(initial, controller.state());
            assertEquals(BLACK, controller.state().activePlayer());
            assertTrue(controller.humanInputAllowed());
            controller.clickSquare(square("e2"));
            assertTrue(controller.selectedSquare().isEmpty());
            controller.clickSquare(square("e7"));
            assertEquals(Optional.of(square("e7")), controller.selectedSquare());
        }
    }

    @ParameterizedTest
    @CsvSource({"EASY,1", "MEDIUM,2", "HARD,3"})
    void selectedDifficultyReachesSearch(Difficulty difficulty, int depth) {
        ChessGameController controller = new ChessGameController();
        controller.configure(GameMode.HUMAN_VS_AI, BLACK, difficulty);
        try (Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove)) {
            rig.coordinator.requestMove();
            rig.finishOne();
            assertEquals(depth, difficulty.depth());
            assertEquals(List.of(depth), rig.depths);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"newGame", "mode", "color", "difficulty"})
    void changesInvalidateAlreadyComputedResultsBeforeCompletion(String change) {
        ChessGameController controller = new ChessGameController();
        controller.configure(GameMode.HUMAN_VS_AI, BLACK, Difficulty.EASY);
        try (Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove)) {
            rig.coordinator.requestMove();
            rig.worker.runNext();
            Runnable staleCompletion = rig.completions.remove();
            switch (change) {
                case "newGame" -> controller.newGame();
                case "mode" -> controller.configure(GameMode.HUMAN_VS_HUMAN, BLACK, Difficulty.EASY);
                case "color" -> controller.configure(GameMode.HUMAN_VS_AI, WHITE, Difficulty.EASY);
                case "difficulty" -> controller.configure(GameMode.HUMAN_VS_AI, BLACK, Difficulty.HARD);
                default -> throw new AssertionError(change);
            }
            GameState fresh = controller.state();
            rig.coordinator.requestMove();
            boolean thinking = controller.aiThinking();
            staleCompletion.run();
            assertSame(fresh, controller.state());
            assertEquals(thinking, controller.aiThinking());
            assertTrue(controller.aiError().isEmpty());
            if (thinking) {
                rig.finishOne();
                assertEquals(BLACK, controller.state().activePlayer());
            }
        }
    }

    @Test
    void completionCannotApplyAnAiMoveTwice() {
        ChessGameController controller = aiWhiteController(GameState.initial());
        try (Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove)) {
            rig.coordinator.requestMove();
            rig.worker.runNext();
            Runnable completion = rig.completions.remove();
            completion.run();
            GameState after = controller.state();
            completion.run();
            assertSame(after, controller.state());
            assertTrue(controller.aiError().isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"exception", "empty", "illegal", "null"})
    void failuresPreservePositionAndPreventAutomaticRetries(String kind) {
        ChessGameController controller = aiWhiteController(GameState.initial());
        BiFunction<GameState, Integer, Optional<Move>> failingSearch = (state, depth) -> switch (kind) {
            case "exception" -> throw new IllegalStateException("Deliberate test failure");
            case "empty" -> Optional.empty();
            case "illegal" -> Optional.of(move("e2", "e5"));
            case "null" -> null;
            default -> throw new AssertionError(kind);
        };
        try (Rig rig = new Rig(controller, failingSearch)) {
            GameState before = controller.state();
            rig.coordinator.requestMove();
            rig.finishOne();
            assertSame(before, controller.state());
            assertTrue(controller.aiError().isPresent());
            assertFalse(controller.humanInputAllowed());
            assertFalse(controller.aiThinking());
            rig.coordinator.requestMove();
            assertTrue(rig.worker.tasks.isEmpty());
            assertEquals(1, rig.depths.size());
            controller.newGame();
            assertTrue(controller.aiError().isEmpty());
            rig.coordinator.requestMove();
            assertEquals(1, rig.worker.tasks.size());
        }
    }

    @Test
    void terminalPositionsDoNotStartSearch() {
        for (GameState terminal : List.of(
                new GameState(board("wKc6", "wQb7", "bKa8"), BLACK),
                new GameState(board("wKc6", "wQb6", "bKa8"), BLACK),
                new GameState(board("wKe1", "bKe8"), WHITE))) {
            var humanColor = terminal.activePlayer() == WHITE ? BLACK : WHITE;
            ChessGameController controller = new ChessGameController(terminal, GameMode.HUMAN_VS_AI,
                    humanColor, Difficulty.EASY);
            try (Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove)) {
                rig.coordinator.requestMove();
                assertTrue(rig.worker.tasks.isEmpty());
                assertFalse(controller.aiThinking());
            }
        }
    }

    @Test
    void shutdownInvalidatesQueuedCompletionAndShutsDownOwnedWorker() {
        ChessGameController controller = aiWhiteController(GameState.initial());
        Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove);
        GameState before = controller.state();
        rig.coordinator.requestMove();
        rig.worker.runNext();
        rig.close();
        rig.completions.remove().run();
        assertSame(before, controller.state());
        assertTrue(rig.worker.isShutdown());
        assertFalse(controller.humanInputAllowed());
        assertFalse(controller.aiThinking());
        rig.coordinator.requestMove();
        assertTrue(rig.worker.tasks.isEmpty());
    }

    @Test
    void workerRejectionIsReportedAsFailureWithoutChangingState() {
        ChessGameController controller = aiWhiteController(GameState.initial());
        try (Rig rig = new Rig(controller, AiMoveCoordinatorTest::firstLegalMove)) {
            GameState before = controller.state();
            rig.worker.shutdown();
            rig.coordinator.requestMove();
            assertSame(before, controller.state());
            assertTrue(controller.aiError().isPresent());
            assertFalse(controller.aiThinking());
        }
    }

    @Test
    void searchThatIgnoresInterruptionStillCannotChangeANewGame() throws Exception {
        ChessGameController controller = aiWhiteController(GameState.initial());
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch posted = new CountDownLatch(1);
        CompletableFuture<Void> releaseSearch = new CompletableFuture<>();
        Queue<Runnable> completions = new ConcurrentLinkedQueue<>();
        AtomicReference<Thread> searchThread = new AtomicReference<>();
        Thread owner = Thread.currentThread();
        var worker = Executors.newSingleThreadExecutor();
        try (AiMoveCoordinator coordinator = new AiMoveCoordinator(controller, worker, action -> {
            completions.add(action);
            posted.countDown();
        }, (state, depth) -> {
            searchThread.set(Thread.currentThread());
            started.countDown();
            releaseSearch.join(); // Deliberately non-interruptible, like the existing search.
            return firstLegalMove(state, depth);
        }, () -> { })) {
            coordinator.requestMove();
            assertTrue(started.await(5, TimeUnit.SECONDS));
            assertNotSame(owner, searchThread.get());
            controller.configure(GameMode.HUMAN_VS_HUMAN, WHITE, Difficulty.EASY);
            GameState fresh = controller.state();
            coordinator.requestMove();
            releaseSearch.complete(null);
            assertTrue(posted.await(5, TimeUnit.SECONDS));
            completions.remove().run();
            assertSame(fresh, controller.state());
            assertFalse(controller.aiThinking());
        } finally {
            releaseSearch.complete(null);
            worker.shutdownNow();
            assertTrue(worker.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private static ChessGameController aiWhiteController(GameState state) {
        return new ChessGameController(state, GameMode.HUMAN_VS_AI, BLACK, Difficulty.EASY);
    }

    private static Optional<Move> firstLegalMove(GameState state, int depth) {
        return new LegalMoveGenerator().generateMoves(state.board(), state.activePlayer(),
                state.castlingRights(), state.enPassantTarget()).stream().findFirst();
    }

    private static void play(ChessGameController controller, String from, String to) {
        controller.clickSquare(square(from));
        controller.clickSquare(square(to));
    }

    private static final class Rig implements AutoCloseable {
        final ManualWorker worker = new ManualWorker();
        final Queue<Runnable> completions = new ArrayDeque<>();
        final List<Integer> depths = new ArrayList<>();
        final AiMoveCoordinator coordinator;

        Rig(ChessGameController controller, BiFunction<GameState, Integer, Optional<Move>> search) {
            coordinator = new AiMoveCoordinator(controller, worker, completions::add, (state, depth) -> {
                depths.add(depth);
                return search.apply(state, depth);
            }, () -> { });
        }

        void finishOne() {
            worker.runNext();
            completions.remove().run();
        }

        @Override
        public void close() {
            coordinator.close();
        }
    }

    private static final class ManualWorker extends AbstractExecutorService {
        final Queue<Runnable> tasks = new ArrayDeque<>();
        private boolean shutdown;

        void runNext() {
            tasks.remove().run();
        }

        @Override
        public void execute(Runnable command) {
            if (shutdown) {
                throw new RejectedExecutionException("Worker is shut down");
            }
            tasks.add(command);
        }

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            List<Runnable> remaining = List.copyOf(tasks);
            tasks.clear();
            return remaining;
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown && tasks.isEmpty();
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return isTerminated();
        }
    }
}
