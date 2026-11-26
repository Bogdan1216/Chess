package com.chessengine.game;

import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.rules.AttackDetector;
import com.chessengine.engine.rules.LegalMoveGenerator;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class GameStatusEvaluator {
    private static final int FIFTY_MOVE_HALFMOVES = 100;
    private static final int SEVENTY_FIVE_MOVE_HALFMOVES = 150;
    private final LegalMoveGenerator legalMoveGenerator = new LegalMoveGenerator();
    private final AttackDetector attackDetector = new AttackDetector();
    private final DeadPositionDetector deadPositionDetector = new DeadPositionDetector();

    public GameStatus evaluate(GameState state) {
        Objects.requireNonNull(state, "state must not be null");
        if (state.claimedDraw().isPresent()) {
            return state.claimedDraw().orElseThrow() == DrawClaim.FIFTY_MOVE
                    ? GameStatus.DRAW_FIFTY_MOVE_CLAIM : GameStatus.DRAW_THREEFOLD_REPETITION_CLAIM;
        }
        boolean hasMoves = !legalMoveGenerator.generateMoves(state.board(), state.activePlayer(),
                state.castlingRights(), state.enPassantTarget()).isEmpty();
        boolean inCheck = attackDetector.isInCheck(state.board(), state.activePlayer());
        if (!hasMoves) {
            return inCheck ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        }
        if (deadPositionDetector.isDead(state.board())) {
            return GameStatus.DRAW_DEAD_POSITION;
        }
        if (state.currentPositionOccurrences() >= 5) {
            return GameStatus.DRAW_FIVEFOLD_REPETITION;
        }
        if (state.halfmoveClock() >= SEVENTY_FIVE_MOVE_HALFMOVES) {
            return GameStatus.DRAW_SEVENTY_FIVE_MOVE;
        }
        return inCheck ? GameStatus.CHECK : GameStatus.IN_PROGRESS;
    }

    public Set<DrawClaim> availableDrawClaims(GameState state) {
        if (evaluate(state).isFinished()) {
            return Set.of();
        }
        return claimConditions(state);
    }

    // Also used for announced-move claims, before that move is played.
    Set<DrawClaim> claimConditions(GameState state) {
        EnumSet<DrawClaim> claims = EnumSet.noneOf(DrawClaim.class);
        if (state.halfmoveClock() >= FIFTY_MOVE_HALFMOVES) {
            claims.add(DrawClaim.FIFTY_MOVE);
        }
        if (state.currentPositionOccurrences() >= 3) {
            claims.add(DrawClaim.THREEFOLD_REPETITION);
        }
        return Set.copyOf(claims);
    }

    public Optional<PieceColor> winner(GameState state) {
        if (evaluate(state) != GameStatus.CHECKMATE) {
            return Optional.empty();
        }
        return Optional.of(state.activePlayer() == PieceColor.WHITE ? PieceColor.BLACK : PieceColor.WHITE);
    }
}
