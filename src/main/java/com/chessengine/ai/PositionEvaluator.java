package com.chessengine.ai;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.Objects;

/**
 * Material only, from White's perspective: white material minus black material.
 * Zero means equal material, not necessarily an equal position. Turn, placement,
 * checkmate, and draw outcomes do not affect this score.
 */
public final class PositionEvaluator {
    private static final int BOARD_SIZE = 8;
    private static final int PAWN_VALUE = 100;
    private static final int KNIGHT_VALUE = 320;
    private static final int BISHOP_VALUE = 330;
    private static final int ROOK_VALUE = 500;
    private static final int QUEEN_VALUE = 900;

    public int evaluate(Board board) {
        Objects.requireNonNull(board, "board must not be null");
        int score = 0;
        for (int file = 0; file < BOARD_SIZE; file++) {
            for (int rank = 0; rank < BOARD_SIZE; rank++) {
                Piece piece = board.pieceAt(new Position(file, rank)).orElse(null);
                if (piece != null) {
                    int value = pieceValue(piece.type());
                    score += piece.color() == PieceColor.WHITE ? value : -value;
                }
            }
        }
        return score;
    }

    private int pieceValue(PieceType type) {
        return switch (type) {
            case PAWN -> PAWN_VALUE;
            case KNIGHT -> KNIGHT_VALUE;
            case BISHOP -> BISHOP_VALUE;
            case ROOK -> ROOK_VALUE;
            case QUEEN -> QUEEN_VALUE;
            case KING -> 0;
        };
    }
}
