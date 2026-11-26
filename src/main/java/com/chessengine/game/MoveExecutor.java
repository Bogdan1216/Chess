package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.CastlingRights;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.engine.rules.MoveGenerator;
import com.chessengine.engine.rules.MoveSimulation;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Validates gameplay moves before creating an independent state transition. */
public final class MoveExecutor {
    private final MoveGenerator moveGenerator = new MoveGenerator();
    private final LegalMoveGenerator legalMoveGenerator = new LegalMoveGenerator();
    private final MoveSimulation simulation = new MoveSimulation();
    private final GameStatusEvaluator statusEvaluator = new GameStatusEvaluator();

    public GameState applyMove(GameState state, Move move) {
        Objects.requireNonNull(state, "state must not be null");
        Objects.requireNonNull(move, "move must not be null");
        if (statusEvaluator.evaluate(state).isFinished()) {
            throw new IllegalStateException("Game is already finished");
        }
        Board board = state.board();
        Piece piece = board.pieceAt(move.source())
                .orElseThrow(() -> new IllegalArgumentException("Source square is empty"));
        if (piece.color() != state.activePlayer()) {
            throw new IllegalArgumentException("Piece does not belong to the active player");
        }
        boolean promotionRequired = piece.type() == PieceType.PAWN
                && move.destination().rank() == (piece.color() == PieceColor.WHITE ? 7 : 0);
        if (promotionRequired != move.promotion().isPresent()) {
            throw new IllegalArgumentException(promotionRequired
                    ? "Promotion choice is required" : "Promotion choice is only allowed for a final-rank pawn move");
        }
        if (!legalMoveGenerator.generateMoves(board, state.activePlayer(),
                state.castlingRights(), state.enPassantTarget()).contains(move)) {
            String reason = moveGenerator.generateMoves(board, move.source()).contains(move)
                    ? "Move leaves the king in check" : "Move is not pseudo-legal";
            throw new IllegalArgumentException(reason);
        }
        return transition(state, move, piece);
    }

    private GameState transition(GameState state, Move move, Piece piece) {
        Board board = state.board();
        Piece captured = board.pieceAt(move.destination()).orElse(null);
        boolean capture = captured != null || (piece.type() == PieceType.PAWN
                && move.source().file() != move.destination().file());
        CastlingRights rights = state.castlingRights();
        if (piece.type() == PieceType.KING) {
            rights = rights.without(piece.color());
        }
        rights = revokeRookRight(rights, piece, move.source());
        rights = revokeRookRight(rights, captured, move.destination());
        Optional<Position> target = Optional.empty();
        if (piece.type() == PieceType.PAWN && Math.abs(move.destination().rank() - move.source().rank()) == 2) {
            target = Optional.of(new Position(move.source().file(),
                    (move.source().rank() + move.destination().rank()) / 2));
        }
        int clock = piece.type() == PieceType.PAWN || capture ? 0 : state.halfmoveClock() + 1;
        PieceColor nextPlayer = piece.color() == PieceColor.WHITE ? PieceColor.BLACK : PieceColor.WHITE;
        Board nextBoard = simulation.apply(board, move);
        PositionKey key = PositionKey.of(nextBoard, nextPlayer, rights, target);
        Map<PositionKey, Integer> repetitions = new HashMap<>(state.repetitions());
        repetitions.merge(key, 1, Integer::sum);
        return new GameState(nextBoard, nextPlayer, rights, target, clock, repetitions, Optional.empty());
    }

    private CastlingRights revokeRookRight(CastlingRights rights, Piece piece, Position position) {
        if (piece != null && piece.type() == PieceType.ROOK
                && position.rank() == (piece.color() == PieceColor.WHITE ? 0 : 7)) {
            if (position.file() == 0 || position.file() == 7) {
                return rights.withoutRook(piece.color(), position.file() == 7);
            }
        }
        return rights;
    }
}
