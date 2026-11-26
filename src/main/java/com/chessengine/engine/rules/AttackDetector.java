package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.Objects;

/** Attacks are geometric: a pinned piece still attacks its target squares. */
public final class AttackDetector {
    private final MoveGenerator moveGenerator = new MoveGenerator();

    public boolean isSquareAttacked(Board board, Position target, PieceColor attackingColor) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(attackingColor, "attackingColor must not be null");
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position source = new Position(file, rank);
                Piece piece = board.pieceAt(source).orElse(null);
                if (piece != null && piece.color() == attackingColor
                        && moveGenerator.attacksSquare(board, source, target)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isInCheck(Board board, PieceColor color) {
        Position king = requireKing(board, color);
        PieceColor opponent = color == PieceColor.WHITE ? PieceColor.BLACK : PieceColor.WHITE;
        return isSquareAttacked(board, king, opponent);
    }

    Position requireKing(Board board, PieceColor color) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(color, "color must not be null");
        Position king = null;
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                Piece piece = board.pieceAt(position).orElse(null);
                if (piece != null && piece.type() == PieceType.KING && piece.color() == color) {
                    if (king != null) {
                        throw new IllegalArgumentException("Multiple kings for " + color);
                    }
                    king = position;
                }
            }
        }
        if (king == null) {
            throw new IllegalArgumentException("Missing king for " + color);
        }
        return king;
    }
}
