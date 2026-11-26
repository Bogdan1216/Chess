package com.chessengine.game;

import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.rules.AttackDetector;
import com.chessengine.engine.rules.LegalMoveGenerator;

import java.util.Objects;
import java.util.Optional;

public final class GameStatusEvaluator {
    private final LegalMoveGenerator legalMoveGenerator = new LegalMoveGenerator();
    private final AttackDetector attackDetector = new AttackDetector();

    public GameStatus evaluate(GameState state) {
        Objects.requireNonNull(state, "state must not be null");
        boolean hasMoves = !legalMoveGenerator.generateMoves(state.board(), state.activePlayer()).isEmpty();
        boolean inCheck = attackDetector.isInCheck(state.board(), state.activePlayer());
        if (!hasMoves) {
            return inCheck ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        }
        return inCheck ? GameStatus.CHECK : GameStatus.IN_PROGRESS;
    }

    public Optional<PieceColor> winner(GameState state) {
        if (evaluate(state) != GameStatus.CHECKMATE) {
            return Optional.empty();
        }
        return Optional.of(state.activePlayer() == PieceColor.WHITE ? PieceColor.BLACK : PieceColor.WHITE);
    }
}
