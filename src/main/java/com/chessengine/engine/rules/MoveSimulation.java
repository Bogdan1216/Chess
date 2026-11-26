package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.Objects;

/** Board-only application of a candidate already validated for movement/eligibility. */
public final class MoveSimulation {
    public Board apply(Board board, Move move) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(move, "move must not be null");
        Piece piece = board.pieceAt(move.source())
                .orElseThrow(() -> new IllegalArgumentException("Source square is empty"));
        Board result = board.withPieceMoved(move);
        if (piece.type() == PieceType.PAWN && move.source().file() != move.destination().file()
                && board.pieceAt(move.destination()).isEmpty()) {
            result = result.withoutPiece(new Position(move.destination().file(), move.source().rank()));
        }
        if (piece.type() == PieceType.KING && Math.abs(move.destination().file() - move.source().file()) == 2) {
            boolean kingside = move.destination().file() > move.source().file();
            result = result.withPieceMoved(new Move(new Position(kingside ? 7 : 0, move.source().rank()),
                    new Position(kingside ? 5 : 3, move.source().rank())));
        }
        return result;
    }
}
