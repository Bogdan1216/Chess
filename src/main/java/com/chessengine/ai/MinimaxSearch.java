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

/** Minimax with optional Alpha-Beta cutoffs. Draw claims are not search actions. */
public final class MinimaxSearch {
    private static final int MATE_SCORE = 100_000;
    private final PositionEvaluator positionEvaluator = new PositionEvaluator();
    private final LegalMoveGenerator moveGenerator = new LegalMoveGenerator();
    private final MoveExecutor executor = new MoveExecutor();
    private final GameStatusEvaluator statusEvaluator = new GameStatusEvaluator();

    /** Depth counts plies including the root move; equal scores keep the first legal move. */
    public Optional<Move> findBestMove(GameState state, int depth) {
        return search(state, depth).bestMove();
    }

    /** Plain Minimax reference, with an exact score and isolated leaf count. */
    public SearchResult search(GameState state, int depth) {
        return search(state, depth, false);
    }

    /** Alpha-Beta preserves legal move order and the plain search's first-move tie policy. */
    public SearchResult searchWithAlphaBeta(GameState state, int depth) {
        return search(state, depth, true);
    }

    private SearchResult search(GameState state, int depth, boolean pruningEnabled) {
        Objects.requireNonNull(state, "state must not be null");
        if (depth < 1) {
            throw new IllegalArgumentException("depth must be at least 1");
        }
        return search(state, depth, 0, Integer.MIN_VALUE, Integer.MAX_VALUE, pruningEnabled);
    }

    // Mate distance is measured from the root, not from the remaining-depth cutoff.
    int score(GameState state, int remainingDepth, int plyFromRoot) {
        return search(state, remainingDepth, plyFromRoot, Integer.MIN_VALUE, Integer.MAX_VALUE, false).score();
    }

    private SearchResult search(GameState state, int remainingDepth, int plyFromRoot,
                                int alpha, int beta, boolean pruningEnabled) {
        GameStatus status = statusEvaluator.evaluate(state);
        if (status == GameStatus.CHECKMATE) {
            int score = state.activePlayer() == PieceColor.WHITE
                    ? -MATE_SCORE + plyFromRoot : MATE_SCORE - plyFromRoot;
            return leaf(score);
        }
        if (status.isDraw()) {
            return leaf(0);
        }
        if (remainingDepth == 0) {
            return leaf(positionEvaluator.evaluate(state.board()));
        }

        Move bestMove = null;
        int bestScore = initialScore(state.activePlayer());
        long evaluatedLeaves = 0;
        for (Move move : legalMoves(state)) {
            GameState successor = executor.applyMove(state, move);
            SearchResult result = search(successor, remainingDepth - 1, plyFromRoot + 1,
                    alpha, beta, pruningEnabled);
            evaluatedLeaves += result.evaluatedLeaves();
            // A cutoff bound equal to the incumbent must never replace its earlier root move.
            if (bestMove == null || isBetter(result.score(), bestScore, state.activePlayer())) {
                bestMove = move;
                bestScore = result.score();
            }
            if (pruningEnabled) {
                if (state.activePlayer() == PieceColor.WHITE) {
                    alpha = Math.max(alpha, bestScore);
                } else {
                    beta = Math.min(beta, bestScore);
                }
                if (alpha >= beta) {
                    break;
                }
            }
        }
        return new SearchResult(Optional.ofNullable(bestMove), bestScore, evaluatedLeaves);
    }

    private SearchResult leaf(int score) {
        return new SearchResult(Optional.empty(), score, 1);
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
