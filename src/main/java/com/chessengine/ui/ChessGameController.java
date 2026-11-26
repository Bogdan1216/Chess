package com.chessengine.ui;

import com.chessengine.engine.model.Move;
import com.chessengine.engine.model.PieceColor;
import com.chessengine.engine.model.PieceType;
import com.chessengine.engine.model.Position;
import com.chessengine.engine.rules.LegalMoveGenerator;
import com.chessengine.game.DrawClaim;
import com.chessengine.game.DrawClaimService;
import com.chessengine.game.GameState;
import com.chessengine.game.GameStatus;
import com.chessengine.game.GameStatusEvaluator;
import com.chessengine.game.MoveExecutor;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Toolkit-free interaction state; all chess decisions are delegated to the engine. */
public final class ChessGameController {
    private final LegalMoveGenerator moveGenerator = new LegalMoveGenerator();
    private final MoveExecutor executor = new MoveExecutor();
    private final GameStatusEvaluator evaluator = new GameStatusEvaluator();
    private final DrawClaimService drawClaims = new DrawClaimService();
    private GameState state;
    private Position selected;
    private List<Move> pendingPromotions = List.of();
    private GameMode mode = GameMode.HUMAN_VS_HUMAN;
    private PieceColor humanColor = PieceColor.WHITE;
    private Difficulty difficulty = Difficulty.EASY;
    private long session;
    private AiTurnRequest pendingAiTurn;
    private String aiError;
    private boolean closed;

    record AiTurnRequest(long session, GameState snapshot, int depth) {
    }

    public ChessGameController() {
        this(GameState.initial());
    }

    ChessGameController(GameState state) {
        this(state, GameMode.HUMAN_VS_HUMAN, PieceColor.WHITE, Difficulty.EASY);
    }

    ChessGameController(GameState state, GameMode mode, PieceColor humanColor, Difficulty difficulty) {
        this.state = Objects.requireNonNull(state, "state must not be null");
        this.mode = Objects.requireNonNull(mode, "mode must not be null");
        this.humanColor = Objects.requireNonNull(humanColor, "humanColor must not be null");
        this.difficulty = Objects.requireNonNull(difficulty, "difficulty must not be null");
    }

    public GameState state() {
        return state;
    }

    public GameMode mode() {
        return mode;
    }

    public PieceColor humanColor() {
        return humanColor;
    }

    public Difficulty difficulty() {
        return difficulty;
    }

    /** Any changed setting starts a fresh game, including difficulty changes. */
    public void configure(GameMode mode, PieceColor humanColor, Difficulty difficulty) {
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(humanColor, "humanColor must not be null");
        Objects.requireNonNull(difficulty, "difficulty must not be null");
        if (this.mode != mode || this.humanColor != humanColor || this.difficulty != difficulty) {
            this.mode = mode;
            this.humanColor = humanColor;
            this.difficulty = difficulty;
            newGame();
        }
    }

    public boolean humanInputAllowed() {
        return !closed && aiError == null && pendingAiTurn == null && !status().isFinished()
                && (mode == GameMode.HUMAN_VS_HUMAN || state.activePlayer() == humanColor);
    }

    public boolean aiThinking() {
        return pendingAiTurn != null;
    }

    public Optional<String> aiError() {
        return Optional.ofNullable(aiError);
    }

    Optional<AiTurnRequest> beginAiTurn() {
        if (closed || aiError != null || pendingAiTurn != null || mode != GameMode.HUMAN_VS_AI
                || state.activePlayer() == humanColor || status().isFinished()) {
            return Optional.empty();
        }
        clearSelection();
        pendingAiTurn = new AiTurnRequest(session, state, difficulty.depth());
        return Optional.of(pendingAiTurn);
    }

    boolean isCurrent(AiTurnRequest request) {
        return !closed && pendingAiTurn == request && session == request.session()
                && state == request.snapshot();
    }

    boolean completeAiTurn(AiTurnRequest request, Optional<Move> move, RuntimeException failure) {
        if (!isCurrent(request)) {
            return false;
        }
        pendingAiTurn = null;
        if (failure != null) {
            failAiTurn(request, failure);
            return true;
        }
        if (move == null || move.isEmpty()) {
            failAiTurn(request, new IllegalStateException("AI returned no move for an ongoing position"));
            return true;
        }
        try {
            // Revalidate through the normal engine entry point; never substitute a fallback move.
            state = executor.applyMove(state, move.orElseThrow());
            clearSelection();
        } catch (IllegalArgumentException | IllegalStateException error) {
            failAiTurn(request, error);
        }
        return true;
    }

    private void failAiTurn(AiTurnRequest request, RuntimeException error) {
        aiError = "The AI could not complete its turn. Start a new game to continue.";
        System.getLogger(ChessGameController.class.getName()).log(System.Logger.Level.ERROR,
                "AI turn failed: session=" + request.session() + ", player="
                        + request.snapshot().activePlayer() + ", depth=" + request.depth(), error);
    }

    void close() {
        closed = true;
        session++;
        pendingAiTurn = null;
        clearSelection();
    }

    public Optional<Position> selectedSquare() {
        return Optional.ofNullable(selected);
    }

    public List<Move> selectedMoves() {
        if (selected == null || !humanInputAllowed()) {
            return List.of();
        }
        return moveGenerator.generateMoves(state.board(), state.activePlayer(),
                        state.castlingRights(), state.enPassantTarget()).stream()
                .filter(move -> move.source().equals(selected)).toList();
    }

    public void clickSquare(Position square) {
        Objects.requireNonNull(square, "square must not be null");
        if (!humanInputAllowed() || !pendingPromotions.isEmpty()) {
            return;
        }
        if (square.equals(selected)) {
            clearSelection();
            return;
        }
        List<Move> matching = selectedMoves().stream()
                .filter(move -> move.destination().equals(square)).toList();
        if (!matching.isEmpty()) {
            if (matching.getFirst().promotion().isPresent()) {
                pendingPromotions = matching;
            } else {
                execute(matching.getFirst());
            }
            return;
        }
        if (state.board().pieceAt(square).filter(piece -> piece.color() == state.activePlayer()).isPresent()) {
            selected = square;
        }
    }

    public List<PieceType> promotionChoices() {
        return pendingPromotions.stream().map(move -> move.promotion().orElseThrow()).toList();
    }

    public void choosePromotion(PieceType type) {
        Objects.requireNonNull(type, "type must not be null");
        Move move = pendingPromotions.stream().filter(candidate -> candidate.promotion().orElseThrow() == type)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("No pending promotion for " + type));
        execute(move);
    }

    public void cancelPromotion() {
        pendingPromotions = List.of();
    }

    public Set<DrawClaim> availableDrawClaims() {
        return humanInputAllowed() ? evaluator.availableDrawClaims(state) : Set.of();
    }

    public void claimDraw(DrawClaim claim) {
        if (!humanInputAllowed()) {
            throw new IllegalStateException("Draw claims require an active human turn");
        }
        state = drawClaims.claimDraw(state, claim);
        clearSelection();
    }

    public void newGame() {
        if (closed) {
            throw new IllegalStateException("Game controller is closed");
        }
        session++;
        pendingAiTurn = null;
        aiError = null;
        state = GameState.initial();
        clearSelection();
    }

    public GameStatus status() {
        return evaluator.evaluate(state);
    }

    public String statusText() {
        String text = switch (status()) {
            case IN_PROGRESS -> playerName(state.activePlayer()) + " to move";
            case CHECK -> playerName(state.activePlayer()) + " is in check";
            case CHECKMATE -> "Checkmate — " + playerName(evaluator.winner(state).orElseThrow()) + " wins";
            case STALEMATE -> "Draw — Stalemate";
            case DRAW_DEAD_POSITION -> "Draw — Dead position";
            case DRAW_FIVEFOLD_REPETITION -> "Draw — Fivefold repetition";
            case DRAW_SEVENTY_FIVE_MOVE -> "Draw — Seventy-five-move rule";
            case DRAW_FIFTY_MOVE_CLAIM -> "Draw — Fifty-move rule claimed";
            case DRAW_THREEFOLD_REPETITION_CLAIM -> "Draw — Threefold repetition claimed";
        };
        return aiThinking() ? text + " — AI thinking…" : text;
    }

    private String playerName(PieceColor color) {
        return color == PieceColor.WHITE ? "White" : "Black";
    }

    private void execute(Move move) {
        state = executor.applyMove(state, move);
        clearSelection();
    }

    private void clearSelection() {
        selected = null;
        pendingPromotions = List.of();
    }
}
