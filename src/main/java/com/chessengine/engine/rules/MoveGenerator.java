package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Generates movement-pattern moves without checking king safety. */
public final class MoveGenerator {
    private static final int[][] STRAIGHT_DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONAL_DIRECTIONS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[][] KNIGHT_OFFSETS = {
            {1, 2}, {1, -2}, {-1, 2}, {-1, -2}, {2, 1}, {2, -1}, {-2, 1}, {-2, -1}
    };

    /**
     * Returns an immutable list. Final-rank pawn destinations are included, but
     * applying those moves will require promotion handling in a later task.
     */
    public List<Move> generateMoves(Board board, Position source) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(source, "source must not be null");
        Piece piece = board.pieceAt(source).orElse(null);
        if (piece == null) {
            return List.of();
        }

        List<Move> moves = new ArrayList<>();
        switch (piece.type()) {
            case ROOK -> addSlidingMoves(board, source, piece, STRAIGHT_DIRECTIONS, moves);
            case BISHOP -> addSlidingMoves(board, source, piece, DIAGONAL_DIRECTIONS, moves);
            case QUEEN -> {
                addSlidingMoves(board, source, piece, STRAIGHT_DIRECTIONS, moves);
                addSlidingMoves(board, source, piece, DIAGONAL_DIRECTIONS, moves);
            }
            case KNIGHT -> addStepMoves(board, source, piece, KNIGHT_OFFSETS, moves);
            case KING -> {
                addStepMoves(board, source, piece, STRAIGHT_DIRECTIONS, moves);
                addStepMoves(board, source, piece, DIAGONAL_DIRECTIONS, moves);
            }
            case PAWN -> addPawnMoves(board, source, piece, moves);
        }
        return List.copyOf(moves);
    }

    private void addSlidingMoves(Board board, Position source, Piece piece,
                                 int[][] directions, List<Move> moves) {
        for (int[] direction : directions) {
            int file = source.file() + direction[0];
            int rank = source.rank() + direction[1];
            while (isOnBoard(file, rank)) {
                Position destination = new Position(file, rank);
                Piece occupant = board.pieceAt(destination).orElse(null);
                if (occupant == null || canCapture(piece, occupant)) {
                    moves.add(new Move(source, destination));
                }
                if (occupant != null) {
                    break;
                }
                file += direction[0];
                rank += direction[1];
            }
        }
    }

    private void addStepMoves(Board board, Position source, Piece piece,
                              int[][] offsets, List<Move> moves) {
        for (int[] offset : offsets) {
            int file = source.file() + offset[0];
            int rank = source.rank() + offset[1];
            if (isOnBoard(file, rank)) {
                Position destination = new Position(file, rank);
                Piece occupant = board.pieceAt(destination).orElse(null);
                if (occupant == null || canCapture(piece, occupant)) {
                    moves.add(new Move(source, destination));
                }
            }
        }
    }

    private void addPawnMoves(Board board, Position source, Piece piece, List<Move> moves) {
        int direction = piece.color() == PieceColor.WHITE ? 1 : -1;
        int startingRank = piece.color() == PieceColor.WHITE ? 1 : 6;
        int nextRank = source.rank() + direction;
        if (!isOnBoard(source.file(), nextRank)) {
            return;
        }

        Position ahead = new Position(source.file(), nextRank);
        if (board.pieceAt(ahead).isEmpty()) {
            moves.add(new Move(source, ahead));
            if (source.rank() == startingRank) {
                Position twoAhead = new Position(source.file(), nextRank + direction);
                if (board.pieceAt(twoAhead).isEmpty()) {
                    moves.add(new Move(source, twoAhead));
                }
            }
        }

        for (int fileOffset : new int[]{-1, 1}) {
            int file = source.file() + fileOffset;
            if (isOnBoard(file, nextRank)) {
                Position destination = new Position(file, nextRank);
                Piece occupant = board.pieceAt(destination).orElse(null);
                if (occupant != null && canCapture(piece, occupant)) {
                    moves.add(new Move(source, destination));
                }
            }
        }
    }

    private boolean canCapture(Piece piece, Piece occupant) {
        return piece.color() != occupant.color() && occupant.type() != PieceType.KING;
    }

    private boolean isOnBoard(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }
}
