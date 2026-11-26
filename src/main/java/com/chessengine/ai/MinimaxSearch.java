package com.chessengine.ai;

import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.game.GameState;
import com.chessengine.game.GameStatus;
import com.chessengine.game.GameStatusEvaluator;
import com.chessengine.game.MoveExecutor;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Plain Minimax over legal board moves. Draw claims are not search actions. */
public final class MinimaxSearch {
    private static final int MATE_SCORE = 100_000;
    private final PositionEvaluator positionEvaluator = new PositionEvaluator();
    private final LegalMoveGenerator moveGenerator = new LegalMoveGenerator();
    private final MoveExecutor executor = new MoveExecutor();
    private final GameStatusEvaluator statusEvaluator = new GameStatusEvaluator();

    /** Depth counts plies including the root move; equal scores keep the first legal move. */
    public Optional<Move> findBestMove(GameState state, int depth) {
        Objects.requireNonNull(state, "state must not be null");
        if (depth < 1) {
            throw new IllegalArgumentException("depth must be at least 1");
        }
        if (statusEvaluator.evaluate(state).isFinished()) {
            return Optional.empty();
        }

        Move bestMove = null;
        int bestScore = initialScore(state.activePlayer());
        for (Move move : legalMoves(state)) {
            GameState successor = executor.applyMove(state, move);
            int score = score(successor, depth - 1, 1);
            if (bestMove == null || isBetter(score, bestScore, state.activePlayer())) {
                bestMove = move;
                bestScore = score;
            }
        }
        return Optional.ofNullable(bestMove);
    }

    // Mate distance is measured from the root, not from the remaining-depth cutoff.
    int score(GameState state, int remainingDepth, int plyFromRoot) {
        GameStatus status = statusEvaluator.evaluate(state);
        if (status == GameStatus.CHECKMATE) {
            return state.activePlayer() == PieceColor.WHITE
                    ? -MATE_SCORE + plyFromRoot : MATE_SCORE - plyFromRoot;
        }
        if (status.isDraw()) {
            return 0;
        }
        if (remainingDepth == 0) {
            return positionEvaluator.evaluate(state.board());
        }

        int bestScore = initialScore(state.activePlayer());
        for (Move move : legalMoves(state)) {
            GameState successor = executor.applyMove(state, move);
            int score = score(successor, remainingDepth - 1, plyFromRoot + 1);
            if (isBetter(score, bestScore, state.activePlayer())) {
                bestScore = score;
            }
        }
        return bestScore;
    }

    private List<Move> legalMoves(GameState state) {
        return moveGenerator.generateMoves(state.board(), state.activePlayer(),
                state.castlingRights(), state.enPassantTarget());
    }

    private int initialScore(PieceColor player) {
        return player == PieceColor.WHITE ? Integer.MIN_VALUE : Integer.MAX_VALUE;
    }

    private boolean isBetter(int score, int bestScore, PieceColor player) {
        return player == PieceColor.WHITE ? score > bestScore : score < bestScore;
    }
}
