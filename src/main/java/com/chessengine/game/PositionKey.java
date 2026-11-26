package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.CastlingRights;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import com.chessengine.engine.rules.LegalMoveGenerator;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Value identity for repetition; clocks and unusable en passant targets are excluded. */
public record PositionKey(Map<Position, Piece> pieces, PieceColor activePlayer,
                          CastlingRights castlingRights, Optional<Position> enPassantTarget) {
    public PositionKey {
        pieces = Map.copyOf(pieces);
        Objects.requireNonNull(activePlayer, "activePlayer must not be null");
        Objects.requireNonNull(castlingRights, "castlingRights must not be null");
        Objects.requireNonNull(enPassantTarget, "enPassantTarget must not be null");
    }

    public static PositionKey of(Board board, PieceColor activePlayer, CastlingRights rights,
                                  Optional<Position> enPassantTarget) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(enPassantTarget, "enPassantTarget must not be null");
        Map<Position, Piece> pieces = new HashMap<>();
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position position = new Position(file, rank);
                board.pieceAt(position).ifPresent(piece -> pieces.put(position, piece));
            }
        }
        Optional<Position> effectiveTarget = enPassantTarget.filter(target -> board.pieceAt(target).isEmpty()
                && new LegalMoveGenerator().generateMoves(board, activePlayer, rights, enPassantTarget).stream()
                        .anyMatch(move -> move.destination().equals(target)
                                && move.source().file() != target.file()
                                && board.pieceAt(move.source()).orElseThrow().type() == PieceType.PAWN));
        return new PositionKey(pieces, activePlayer, rights, effectiveTarget);
    }
}
