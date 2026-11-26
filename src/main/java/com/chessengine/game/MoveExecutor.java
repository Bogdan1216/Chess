package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.rules.MoveGenerator;

import java.util.Objects;

/** Applies pseudo-legal moves and alternates turns; king safety is not checked. */
public final class MoveExecutor {
    private final MoveGenerator moveGenerator = new MoveGenerator();

    public GameState applyMove(GameState state, Move move) {
        Objects.requireNonNull(state, "state must not be null");
        Objects.requireNonNull(move, "move must not be null");
        Board board = state.board();
        Piece piece = board.pieceAt(move.source())
                .orElseThrow(() -> new IllegalArgumentException("Source square is empty"));
        if (piece.color() != state.activePlayer()) {
            throw new IllegalArgumentException("Piece does not belong to the active player");
        }
        if (!moveGenerator.generateMoves(board, move.source()).contains(move)) {
            throw new IllegalArgumentException("Move is not pseudo-legal");
        }
        int promotionRank = piece.color() == PieceColor.WHITE ? 7 : 0;
        if (piece.type() == PieceType.PAWN && move.destination().rank() == promotionRank) {
            throw new UnsupportedOperationException("Pawn promotion is not supported yet");
        }

        PieceColor nextPlayer = state.activePlayer() == PieceColor.WHITE
                ? PieceColor.BLACK : PieceColor.WHITE;
        return new GameState(board.withPieceMoved(move), nextPlayer);
    }
}
