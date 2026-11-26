package com.chessengine.game;

import com.chessengine.engine.board.Board;
import com.chessengine.engine.model.CastlingRights;
import com.chessengine.engine.model.Piece;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable gameplay state. Custom positions start a fresh repetition record. */
public final class GameState {
    private final Board board;
    private final PieceColor activePlayer;
    private final CastlingRights castlingRights;
    private final Optional<Position> enPassantTarget;
    private final int halfmoveClock;
    private final Map<PositionKey, Integer> repetitions;
    private final Optional<DrawClaim> claimedDraw;

    public GameState(Board board, PieceColor activePlayer) {
        this(board, activePlayer, CastlingRights.none(), Optional.empty(), 0);
    }

    public GameState(Board board, PieceColor activePlayer, CastlingRights castlingRights,
                     Optional<Position> enPassantTarget, int halfmoveClock) {
        this(board, activePlayer, castlingRights, enPassantTarget, halfmoveClock, Map.of(), Optional.empty());
    }

    GameState(Board board, PieceColor activePlayer, CastlingRights castlingRights,
              Optional<Position> enPassantTarget, int halfmoveClock,
              Map<PositionKey, Integer> repetitions, Optional<DrawClaim> claimedDraw) {
        this.board = Objects.requireNonNull(board, "board must not be null");
        this.activePlayer = Objects.requireNonNull(activePlayer, "activePlayer must not be null");
        this.castlingRights = Objects.requireNonNull(castlingRights, "castlingRights must not be null");
        this.enPassantTarget = Objects.requireNonNull(enPassantTarget, "enPassantTarget must not be null");
        if (halfmoveClock < 0) {
            throw new IllegalArgumentException("halfmoveClock must not be negative");
        }
        this.halfmoveClock = halfmoveClock;
        this.claimedDraw = Objects.requireNonNull(claimedDraw, "claimedDraw must not be null");
        enPassantTarget.ifPresent(target -> validateEnPassant(board, activePlayer, target, halfmoveClock));
        this.repetitions = repetitions.isEmpty()
                ? Map.of(positionKey(), 1) : Map.copyOf(repetitions);
    }

    private static void validateEnPassant(Board board, PieceColor activePlayer, Position target, int clock) {
        int direction = activePlayer == PieceColor.WHITE ? 1 : -1;
        PieceColor opponent = activePlayer == PieceColor.WHITE ? PieceColor.BLACK : PieceColor.WHITE;
        int expectedRank = activePlayer == PieceColor.WHITE ? 5 : 2;
        if (target.rank() != expectedRank || clock != 0 || board.pieceAt(target).isPresent()
                || board.pieceAt(new Position(target.file(), target.rank() - direction))
                .filter(piece -> piece.equals(new Piece(PieceType.PAWN, opponent))).isEmpty()
                || board.pieceAt(new Position(target.file(), target.rank() + direction)).isPresent()) {
            throw new IllegalArgumentException("En passant target must follow an opposing two-square pawn advance");
        }
    }

    public static GameState initial() {
        return new GameState(Board.initialPosition(), PieceColor.WHITE, CastlingRights.all(), Optional.empty(), 0);
    }

    public Board board() {
        return board;
    }

    public PieceColor activePlayer() {
        return activePlayer;
    }

    public CastlingRights castlingRights() {
        return castlingRights;
    }

    public Optional<Position> enPassantTarget() {
        return enPassantTarget;
    }

    public int halfmoveClock() {
        return halfmoveClock;
    }

    public Map<PositionKey, Integer> repetitions() {
        return repetitions;
    }

    public Optional<DrawClaim> claimedDraw() {
        return claimedDraw;
    }

    public PositionKey positionKey() {
        return PositionKey.of(board, activePlayer, castlingRights, enPassantTarget);
    }

    public int currentPositionOccurrences() {
        return repetitions.getOrDefault(positionKey(), 0);
    }

    GameState withClaimedDraw(DrawClaim claim) {
        return new GameState(board, activePlayer, castlingRights, enPassantTarget,
                halfmoveClock, repetitions, Optional.of(claim));
    }
}
