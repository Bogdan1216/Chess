package com.chessengine.ui;

import com.chessengine.ai.MinimaxSearch;
import com.chessengine.engine.model.Move;
import com.chessengine.game.GameState;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

/** Owner-thread coordination of one search worker; only immutable snapshots reach the worker. */
final class AiMoveCoordinator implements AutoCloseable {
    private final ChessGameController controller;
    private final ExecutorService worker;
    private final Executor completionExecutor;
    private final BiFunction<GameState, Integer, Optional<Move>> search;
    private final Runnable onUpdate;
    private ChessGameController.AiTurnRequest runningRequest;
    private Future<?> pendingWork;
    private volatile boolean closed;

    AiMoveCoordinator(ChessGameController controller, Executor completionExecutor, Runnable onUpdate) {
        this(controller, createWorker(), completionExecutor,
                (state, depth) -> new MinimaxSearch().searchWithAlphaBeta(state, depth).bestMove(), onUpdate);
    }

    // Deterministic executor and search injection keeps lifecycle tests independent of JavaFX and timing.
    AiMoveCoordinator(ChessGameController controller, ExecutorService worker, Executor completionExecutor,
                      BiFunction<GameState, Integer, Optional<Move>> search, Runnable onUpdate) {
        this.controller = Objects.requireNonNull(controller, "controller must not be null");
        this.worker = Objects.requireNonNull(worker, "worker must not be null");
        this.completionExecutor = Objects.requireNonNull(completionExecutor, "completionExecutor must not be null");
        this.search = Objects.requireNonNull(search, "search must not be null");
        this.onUpdate = Objects.requireNonNull(onUpdate, "onUpdate must not be null");
    }

    void requestMove() {
        if (closed) {
            return;
        }
        if (runningRequest != null && !controller.isCurrent(runningRequest)) {
            cancelPending();
        }
        controller.beginAiTurn().ifPresent(request -> {
            runningRequest = request;
            try {
                pendingWork = worker.submit(() -> calculate(request));
            } catch (RejectedExecutionException error) {
                finish(request, null, error);
            }
            onUpdate.run();
        });
    }

    private void calculate(ChessGameController.AiTurnRequest request) {
        Optional<Move> move = null;
        RuntimeException failure = null;
        try {
            move = search.apply(request.snapshot(), request.depth());
        } catch (RuntimeException error) {
            failure = error;
        }
        if (closed) {
            return;
        }
        Optional<Move> result = move;
        RuntimeException error = failure;
        completionExecutor.execute(() -> {
            if (!closed) {
                finish(request, result, error);
            }
        });
    }

    private void finish(ChessGameController.AiTurnRequest request, Optional<Move> move, RuntimeException error) {
        if (controller.completeAiTurn(request, move, error)) {
            runningRequest = null;
            pendingWork = null;
            onUpdate.run();
        }
    }

    private void cancelPending() {
        if (pendingWork != null) {
            pendingWork.cancel(true);
        }
        runningRequest = null;
        pendingWork = null;
        if (worker instanceof ThreadPoolExecutor pool) {
            pool.purge();
        }
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            controller.close();
            cancelPending();
            worker.shutdownNow();
        }
    }

    private static ExecutorService createWorker() {
        return new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(1), task -> {
            Thread thread = new Thread(task, "chess-ai-search");
            // Existing search is not interruptible; a closing window must not keep the JVM alive.
            thread.setDaemon(true);
            return thread;
        });
    }
}
