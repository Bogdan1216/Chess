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

    /** Returns immutable candidates, including four choices for each promotion destination. */
    public List<Move> generateMoves(Board board, Position source) {
        return generateMoves(board, source, false);
    }

    // Attacks include defended friendly pieces and kings, and pawn diagonals only.
    boolean attacksSquare(Board board, Position source, Position target) {
        return generateMoves(board, source, true).stream()
                .anyMatch(move -> move.destination().equals(target));
    }

    private List<Move> generateMoves(Board board, Position source, boolean attacks) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(source, "source must not be null");
        Piece piece = board.pieceAt(source).orElse(null);
        if (piece == null) {
            return List.of();
        }

        List<Move> moves = new ArrayList<>();
        switch (piece.type()) {
            case ROOK -> addSlidingMoves(board, source, piece, STRAIGHT_DIRECTIONS, moves, attacks);
            case BISHOP -> addSlidingMoves(board, source, piece, DIAGONAL_DIRECTIONS, moves, attacks);
            case QUEEN -> {
                addSlidingMoves(board, source, piece, STRAIGHT_DIRECTIONS, moves, attacks);
                addSlidingMoves(board, source, piece, DIAGONAL_DIRECTIONS, moves, attacks);
            }
            case KNIGHT -> addStepMoves(board, source, piece, KNIGHT_OFFSETS, moves, attacks);
            case KING -> {
                addStepMoves(board, source, piece, STRAIGHT_DIRECTIONS, moves, attacks);
                addStepMoves(board, source, piece, DIAGONAL_DIRECTIONS, moves, attacks);
            }
            case PAWN -> addPawnMoves(board, source, piece, moves, attacks);
        }
        if (!attacks && piece.type() == PieceType.PAWN) {
            List<Move> promotions = new ArrayList<>();
            for (Move move : moves) {
                if (move.destination().rank() == 0 || move.destination().rank() == 7) {
                    for (PieceType type : List.of(PieceType.QUEEN, PieceType.ROOK,
                            PieceType.BISHOP, PieceType.KNIGHT)) {
                        promotions.add(new Move(source, move.destination(), type));
                    }
                } else {
                    promotions.add(move);
                }
            }
            return List.copyOf(promotions);
        }
        return List.copyOf(moves);
    }

    private void addSlidingMoves(Board board, Position source, Piece piece,
                                 int[][] directions, List<Move> moves, boolean attacks) {
        for (int[] direction : directions) {
            int file = source.file() + direction[0];
            int rank = source.rank() + direction[1];
            while (isOnBoard(file, rank)) {
                Position destination = new Position(file, rank);
                Piece occupant = board.pieceAt(destination).orElse(null);
                if (attacks || occupant == null || canCapture(piece, occupant)) {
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
                              int[][] offsets, List<Move> moves, boolean attacks) {
        for (int[] offset : offsets) {
            int file = source.file() + offset[0];
            int rank = source.rank() + offset[1];
            if (isOnBoard(file, rank)) {
                Position destination = new Position(file, rank);
                Piece occupant = board.pieceAt(destination).orElse(null);
                if (attacks || occupant == null || canCapture(piece, occupant)) {
                    moves.add(new Move(source, destination));
                }
            }
        }
    }

    private void addPawnMoves(Board board, Position source, Piece piece, List<Move> moves, boolean attacks) {
        int direction = piece.color() == PieceColor.WHITE ? 1 : -1;
        int startingRank = piece.color() == PieceColor.WHITE ? 1 : 6;
        int nextRank = source.rank() + direction;
        if (!isOnBoard(source.file(), nextRank)) {
            return;
        }

        Position ahead = new Position(source.file(), nextRank);
        if (!attacks && board.pieceAt(ahead).isEmpty()) {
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
                if (attacks || occupant != null && canCapture(piece, occupant)) {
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
