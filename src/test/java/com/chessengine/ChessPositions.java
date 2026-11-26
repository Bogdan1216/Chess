package com.chessengine;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.*;

import java.util.HashMap;
import java.util.Map;

/** Compact test fixtures, for example wKe1 is a white king on e1. */
public final class ChessPositions {
    private ChessPositions() {
    }

    public static Board board(String... placements) {
        Map<Position, Piece> pieces = new HashMap<>();
        for (String placement : placements) {
            PieceColor color = switch (placement.charAt(0)) {
                case 'w' -> PieceColor.WHITE;
                case 'b' -> PieceColor.BLACK;
                default -> throw new IllegalArgumentException("Unknown color: " + placement);
            };
            PieceType type = switch (placement.charAt(1)) {
                case 'K' -> PieceType.KING;
                case 'Q' -> PieceType.QUEEN;
                case 'R' -> PieceType.ROOK;
                case 'B' -> PieceType.BISHOP;
                case 'N' -> PieceType.KNIGHT;
                case 'P' -> PieceType.PAWN;
                default -> throw new IllegalArgumentException("Unknown piece: " + placement);
            };
            if (pieces.put(square(placement.substring(2)), new Piece(type, color)) != null) {
                throw new IllegalArgumentException("Duplicate placement: " + placement);
            }
        }
        return Board.fromPieces(pieces);
    }

    public static Position square(String notation) {
        return new Position(notation.charAt(0) - 'a', notation.charAt(1) - '1');
    }

    public static Move move(String source, String destination) {
        return new Move(square(source), square(destination));
    }
}
