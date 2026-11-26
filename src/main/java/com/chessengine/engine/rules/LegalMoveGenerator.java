package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class LegalMoveGenerator {
    private final MoveGenerator moveGenerator = new MoveGenerator();
    private final AttackDetector attackDetector = new AttackDetector();

    /**
     * Filters moves for king safety. Castling and en passant are absent.
     * Final-rank pawn candidates have no promotion choice and remain unsupported
     * by execution; they are retained so promotion escapes do not imply mate.
     */
    public List<Move> generateMoves(Board board, PieceColor activePlayer) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(activePlayer, "activePlayer must not be null");
        attackDetector.requireKing(board, PieceColor.WHITE);
        attackDetector.requireKing(board, PieceColor.BLACK);
        List<Move> legalMoves = new ArrayList<>();
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position source = new Position(file, rank);
                Piece piece = board.pieceAt(source).orElse(null);
                if (piece == null || piece.color() != activePlayer) {
                    continue;
                }
                for (Move move : moveGenerator.generateMoves(board, source)) {
                    Board candidate = board.withPieceMoved(move);
                    if (!attackDetector.isInCheck(candidate, activePlayer)) {
                        legalMoves.add(move);
                    }
                }
            }
        }
        return List.copyOf(legalMoves);
    }
}
