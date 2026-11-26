package com.chessengine.engine.rules;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.CastlingRights;
import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class LegalMoveGenerator {
    private final MoveGenerator moveGenerator = new MoveGenerator();
    private final AttackDetector attackDetector = new AttackDetector();
    private final MoveSimulation simulation = new MoveSimulation();

    /** Board-only queries cannot infer historical castling or en passant rights. */
    public List<Move> generateMoves(Board board, PieceColor activePlayer) {
        return generateMoves(board, activePlayer, CastlingRights.none(), Optional.empty());
    }

    public List<Move> generateMoves(Board board, PieceColor activePlayer,
                                    CastlingRights rights, Optional<Position> enPassantTarget) {
        Objects.requireNonNull(board, "board must not be null");
        Objects.requireNonNull(activePlayer, "activePlayer must not be null");
        Objects.requireNonNull(rights, "rights must not be null");
        Objects.requireNonNull(enPassantTarget, "enPassantTarget must not be null");
        attackDetector.requireKing(board, PieceColor.WHITE);
        attackDetector.requireKing(board, PieceColor.BLACK);
        List<Move> candidates = new ArrayList<>();
        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                Position source = new Position(file, rank);
                Piece piece = board.pieceAt(source).orElse(null);
                if (piece == null || piece.color() != activePlayer) {
                    continue;
                }
                candidates.addAll(moveGenerator.generateMoves(board, source));
                if (piece.type() == PieceType.PAWN) {
                    enPassantTarget.ifPresent(target -> addEnPassant(board, source, piece, target, candidates));
                }
            }
        }
        addCastling(board, activePlayer, rights, candidates);
        return candidates.stream()
                .filter(move -> !attackDetector.isInCheck(simulation.apply(board, move), activePlayer))
                .toList();
    }

    private void addEnPassant(Board board, Position source, Piece pawn, Position target, List<Move> moves) {
        int direction = pawn.color() == PieceColor.WHITE ? 1 : -1;
        int captureRank = pawn.color() == PieceColor.WHITE ? 4 : 3;
        if (source.rank() != captureRank || target.rank() != source.rank() + direction
                || Math.abs(target.file() - source.file()) != 1 || board.pieceAt(target).isPresent()) {
            return;
        }
        Piece captured = board.pieceAt(new Position(target.file(), source.rank())).orElse(null);
        if (captured != null && captured.type() == PieceType.PAWN && captured.color() != pawn.color()) {
            moves.add(new Move(source, target));
        }
    }

    private void addCastling(Board board, PieceColor color, CastlingRights rights, List<Move> moves) {
        int rank = color == PieceColor.WHITE ? 0 : 7;
        Position source = new Position(4, rank);
        if (board.pieceAt(source).filter(piece -> piece.equals(new Piece(PieceType.KING, color))).isEmpty()
                || attackDetector.isInCheck(board, color)) {
            return;
        }
        PieceColor opponent = color == PieceColor.WHITE ? PieceColor.BLACK : PieceColor.WHITE;
        for (boolean kingside : new boolean[]{true, false}) {
            if (!rights.allows(color, kingside)
                    || board.pieceAt(new Position(kingside ? 7 : 0, rank))
                    .filter(piece -> piece.equals(new Piece(PieceType.ROOK, color))).isEmpty()) {
                continue;
            }
            int step = kingside ? 1 : -1;
            boolean clear = true;
            for (int file = 4 + step; file != (kingside ? 7 : 0); file += step) {
                if (board.pieceAt(new Position(file, rank)).isPresent()) {
                    clear = false;
                    break;
                }
            }
            if (!clear) {
                continue;
            }
            Position transit = new Position(4 + step, rank);
            Board transitBoard = board.withPieceMoved(new Move(source, transit));
            if (!attackDetector.isSquareAttacked(transitBoard, transit, opponent)) {
                moves.add(new Move(source, new Position(kingside ? 6 : 2, rank)));
            }
        }
    }
}
