package com.chessengine.game;

import com.chessengine.engine.model.Move;

import java.util.Objects;
import java.util.Set;

/** Claims end the current position; an announced move is validated but not played. */
public final class DrawClaimService {
    private final GameStatusEvaluator evaluator = new GameStatusEvaluator();

    public GameState claimDraw(GameState state, DrawClaim claim) {
        Objects.requireNonNull(claim, "claim must not be null");
        if (!evaluator.availableDrawClaims(state).contains(claim)) {
            throw new IllegalArgumentException("Draw claim is not available: " + claim);
        }
        return state.withClaimedDraw(claim);
    }

    public Set<DrawClaim> availableAfter(GameState state, Move intendedMove) {
        GameState candidate = new MoveExecutor().applyMove(state, intendedMove);
        return evaluator.claimConditions(candidate);
    }

    public GameState claimDraw(GameState state, DrawClaim claim, Move intendedMove) {
        Objects.requireNonNull(claim, "claim must not be null");
        if (!availableAfter(state, intendedMove).contains(claim)) {
            throw new IllegalArgumentException("Intended move does not permit draw claim: " + claim);
        }
        return state.withClaimedDraw(claim);
    }
}
