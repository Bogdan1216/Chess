package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.Objects;

/** Conservative material-only detection; does not attempt arbitrary blocked positions. */
public final class DeadPositionDetector {
    public boolean isDead(Board board) {
        Objects.requireNonNull(board, "board must not be null");
        int minors = 0;
        int knights = 0;
        Integer bishopSquareColor = null;
        boolean sameBishopColor = true;
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Piece piece = board.pieceAt(new Position(file, rank)).orElse(null);
                if (piece == null || piece.type() == PieceType.KING) {
                    continue;
                }
                if (piece.type() != PieceType.BISHOP && piece.type() != PieceType.KNIGHT) {
                    return false;
                }
                minors++;
                if (piece.type() == PieceType.KNIGHT) {
                    knights++;
                } else {
                    int squareColor = (file + rank) % 2;
                    if (bishopSquareColor != null && bishopSquareColor != squareColor) {
                        sameBishopColor = false;
                    }
                    bishopSquareColor = squareColor;
                }
            }
        }
        return minors <= 1 || (knights == 0 && sameBishopColor);
    }
}
