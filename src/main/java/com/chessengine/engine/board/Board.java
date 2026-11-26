package com.chessengine.engine.board;

import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Read-only board whose storage is indexed by file, then rank. */
public final class Board {
    private final Piece[][] squares = new Piece[8][8];

    private Board() {
    }

    /** Copies placements into a new board; absent positions are empty. */
    public static Board fromPieces(Map<Position, Piece> pieces) {
        Objects.requireNonNull(pieces, "pieces must not be null");
        Board board = new Board();
        pieces.forEach((position, piece) -> {
            Objects.requireNonNull(position, "position must not be null");
            Objects.requireNonNull(piece, "piece must not be null");
            board.squares[position.file()][position.rank()] = piece;
        });
        return board;
    }

    public static Board initialPosition() {
        Board board = new Board();
        PieceType[] backRank = {
                PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
                PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
        };
        for (int file = 0; file < 8; file++) {
            board.squares[file][0] = new Piece(backRank[file], PieceColor.WHITE);
            board.squares[file][1] = new Piece(PieceType.PAWN, PieceColor.WHITE);
            board.squares[file][6] = new Piece(PieceType.PAWN, PieceColor.BLACK);
            board.squares[file][7] = new Piece(backRank[file], PieceColor.BLACK);
        }
        return board;
    }

    public Optional<Piece> pieceAt(Position position) {
        Objects.requireNonNull(position, "position must not be null");
        return Optional.ofNullable(squares[position.file()][position.rank()]);
    }
}
