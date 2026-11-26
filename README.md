# Chess

A Java algorithms and object-oriented programming project building a chess engine
from scratch. The engine supports ordinary legal moves, castling, en passant,
explicit promotion choices, checkmate, stalemate, and the draw rules below.
The JavaFX application supports local Human vs Human and Human vs AI play.

## Technology

- Java 21 toolchain
- JavaFX 21.0.11 (controls module)
- Gradle Wrapper with Groovy build scripts
- JUnit Jupiter 5.13.4

## Build, test, and run

Install JDK 21 and set `JAVA_HOME` to its installation directory. From the project
root in PowerShell:

```powershell
.\gradlew.bat clean build
.\gradlew.bat test
.\gradlew.bat run
```

The first invocation requires internet access for Gradle and dependencies. Running
requires a graphical desktop; close the Chess window to finish the run task.
On macOS/Linux use `./gradlew`.

Tests cover domain invariants, initial placement, movement and attacks, pins,
king safety, Fool's Mate, stalemate, special moves, draw thresholds and claims,
repetition identity, and preservation of earlier states.
Toolkit-free UI-controller tests cover selection, highlights from the engine,
move execution, promotion cancellation/choices, game-over behavior, draw claims,
and New Game. The normal test suite does not require a graphical desktop.

## Playing locally

- White starts at the bottom. Click an active player's piece to see legal moves.
  Gold marks the selection, dots mark empty destinations, and red borders mark
  occupied capture destinations. Click a destination to play the move.
- Click another friendly piece to change selection, or click the selected piece
  again to cancel. Invalid destinations leave the position unchanged.
- Castling uses the king's destination square; en passant uses the highlighted
  empty destination. Both are executed through the existing engine.
- Promotion opens a chooser with Queen, Rook, Bishop, and Knight. No choice is
  applied automatically. Cancel or closing the dialog preserves the position.
- Status below the board shows the active player, check, or terminal result.
  When a current-position draw claim is available, use the Claim Draw menu and
  choose its reason. Claims are never submitted automatically.
- After game over the board stops accepting moves. New Game resets the position,
  turn, selection, highlights, and claims without restarting the application.

The board remains square as the window resizes. Windows uses Segoe UI Symbol
chess glyphs, with ivory white pieces and dark black pieces; rendered snapshots
were inspected at normal, small, and wide window sizes. Each square also exposes
its coordinate, occupant, selection, and legal-destination state to accessibility.

## Playing against the AI

Select **Human vs AI**, then choose your color and difficulty. Easy searches
depth 1, Medium depth 2, and Hard depth 3; these are search depths, not Elo ratings.
White always starts. Choosing Black starts an AI move automatically, while the
board stays White-at-bottom. Changing mode, color, or difficulty starts a fresh
game. New Game keeps those settings and starts the AI again if it controls White.

During AI turns the board rejects human moves and displays a thinking message.
New Game and settings remain available. Search errors preserve the position,
display a recovery message, and log the session, side, depth, and exception.
There are no automatic retries or fallback moves; start a new game to recover.
The AI plays board moves and never submits optional draw claims.

`AiMoveCoordinator` owns one background worker with one queued request at most.
It searches an immutable snapshot using the existing Alpha-Beta API. Completion
is dispatched through `Platform.runLater`; the controller accepts a result only
when its request, session, and snapshot still match, then revalidates the move
through `MoveExecutor`. Reset and shutdown invalidate old results independently
of interruption. The application shuts down the executor on close.

Cancellation is best effort: the existing search does not check interruption.
An old calculation can therefore delay the next queued search, although it cannot
change a new game or block the JavaFX thread. The worker is a daemon so unfinished
search cannot keep the application process alive after the window closes.

## Architecture and API

All packages are under `com.chessengine`:

- `engine.model`: immutable `Piece`, `Position`, `Move`, and `CastlingRights` values.
  Coordinates use `a1 = (0, 0)` and `h8 = (7, 7)`.
- `engine.board`: `Board` encapsulates storage. `initialPosition()` and
  `fromPieces(Map<Position, Piece>)` create boards; `pieceAt(Position)` returns an
  `Optional<Piece>`. Copying transformations are low-level operations requiring
  prior movement validation.
- `engine.rules`: `MoveGenerator` produces pseudo-legal movement candidates and
  four promotion choices. `AttackDetector` shares its traversal with distinct
  pawn attack and occupied-square semantics. `LegalMoveGenerator` adds eligible
  castling/en passant and filters candidates for king safety. `MoveSimulation`
  applies candidate board changes, including special moves, without game history
  or terminal-game checks; it is not a public gameplay entry point.
- `game`: immutable `GameState` holds the board, active player, castling rights,
  temporary en passant target, halfmove clock, position occurrence counts, and
  an accepted draw claim, if any. `MoveExecutor` validates gameplay moves and
  creates new states. `GameStatusEvaluator` derives status and winner.
  `DrawClaimService` validates and accepts claims.
- `ui`: `ChessApplication` is the bootstrap; `ChessBoardView` renders the board;
  `ChessGameView` owns desktop controls and the promotion dialog. The toolkit-free
  `ChessGameController` owns selection and the current immutable `GameState`,
  delegating legal moves, execution, and outcomes to the engine. A small local
  `chess.css` stylesheet defines colors and highlights. Engine and game logic
  have no JavaFX dependencies.
- `ai`: `PositionEvaluator.evaluate(Board)` returns White's material minus
  Black's material: pawn 100, knight 320, bishop 330, rook 500, queen 900, king 0.
  Positive favors White; zero means equal material, not an objectively equal
  position. Evaluation is deterministic, reads each square once, and never
  changes the board. It ignores the side to move and terminal outcomes.
  `MinimaxSearch.findBestMove(GameState, int depth)` performs plain depth-limited
  search using legal moves and immutable engine transitions. White maximizes;
  Black minimizes. Depth includes the candidate root move and must be at least 1.
  Terminal roots return `Optional.empty()`; null inputs are rejected.
  Checkmate scores use 100,000 minus plies from the root, positive for White wins
  and negative for Black wins; draws score zero. Terminal outcomes are checked
  before the depth cutoff. This prefers earlier wins and later forced losses.
  Equal scores retain the first move in existing legal iteration order, without
  sorting or random tie-breaking. Only board moves are explored: claimable draws
  do not terminate search, and the AI never submits a draw claim. Accepted claims
  and automatic draws still end search through the existing status evaluator.
  `search(state, depth)` retains plain Minimax as the reference;
  `searchWithAlphaBeta(state, depth)` enables Alpha-Beta cutoffs when alpha reaches
  beta. Both return an immutable `SearchResult` containing the best move, exact
  root score, and evaluated-leaf count. Terminal roots count as one evaluated leaf;
  other leaves are non-terminal positions at the depth cutoff. Pruned branches
  are not counted. Counts exclude internal rule-validation and status work.
  Statistics belong to the returned result and never accumulate across searches.
  The two modes share traversal and scoring; plain mode disables cutoffs. Full
  root bounds and strict improvement preserve the first tied move even when a
  later child's returned value is only a cutoff bound, not its exact score.
  A deterministic test position (White: king a1, pawn a2; Black: king h8, pawn h7;
  White to move) at depth 3 evaluates 92 leaves with Minimax and 26 with Alpha-Beta,
  with the same best move and score. This measures pruning, not a fixed speedup.
  Search itself has no caching, move ordering, concurrency, or time limit; use
  small depths
  (tests use 1–3 plies plus one three-piece depth-four mate fixture). Worst-case
  cost still grows exponentially with depth, and
  pruning effectiveness depends on position and move order. The UI uses the
  Alpha-Beta API without changing scoring, tie-breaking, or draw policy.

`GameState.initial()` starts with White to move and all castling rights. Custom
`new GameState(board, color)` starts a fresh repetition record with no castling
rights or en passant target. The five-argument constructor accepts explicit
`CastlingRights`, `Optional<Position>` en passant target, and halfmove clock for
custom positions; board placement alone cannot recover historical rights.
The en passant metadata must be consistent with an opposing two-square advance.

For a current game, use all state metadata when querying legal moves:

```java
var moves = new LegalMoveGenerator().generateMoves(
        state.board(), state.activePlayer(), state.castlingRights(), state.enPassantTarget());
var next = new MoveExecutor().applyMove(state, move);
```

The board/color-only legal query assumes no historical special-move rights.
Promotion requires `new Move(source, destination, PieceType.QUEEN)` (or `ROOK`,
`BISHOP`, `KNIGHT`); a missing choice or metadata on an ordinary move is rejected.
All transitions preserve previous boards, metadata, and repetition counts.
Legal filtering and gameplay require exactly one king of each color. Null inputs
and invalid moves fail explicitly. Terminal games reject further moves.

## Outcomes and draw claims

`GameStatusEvaluator.evaluate(state)` distinguishes `IN_PROGRESS`, `CHECK`,
`CHECKMATE`, `STALEMATE`, and terminal draw reasons: dead position, fivefold
repetition, seventy-five moves, and accepted fifty-move/threefold claims.
`GameStatus.isFinished()` and `isDraw()` identify terminal results;
`winner(state)` is present only for checkmate.

- Fifty moves (100 halfmoves without a pawn move or capture) and threefold
  repetition are claimable, not automatic. `availableDrawClaims(state)` exposes
  current claims. `new DrawClaimService().claimDraw(state, reason)` returns a
  terminal state without changing the board or active player.
- Claims based on an announced legal move use `availableAfter(state, intendedMove)`
  and `claimDraw(state, reason, intendedMove)` on `DrawClaimService`. The announced
  move is checked on an independent candidate state and is not played when the
  claim is accepted. An invalid claim throws without changing the state.
- Fivefold repetition and 150 halfmoves automatically draw. Checkmate takes
  precedence if the final move reaches the seventy-five-move threshold.
- Repetition keys include piece placement, turn, castling rights, and en passant
  only when a legal capture exists (including king-safety restrictions).
  Immutable occurrence counts replace a full move history; custom states start
  at one occurrence and do not infer earlier play.

Rule reference: [FIDE Laws of Chess, Articles 3, 5, and 9](https://handbook.fide.com/chapter/e012023).

Dead-position detection is deliberately conservative: king vs king, one bishop
or knight vs king, and kings plus bishops all on the same square color.
Other dead positions, including arbitrary locked pawn structures or fortresses,
are not detected. Two knights and opposite-colored minor pieces are not broadly
classified as draws. This is not a claim of exhaustive dead-position detection.
Tournament procedures involving clocks, arbiters, touch-move, draw offers, and
penalties for invalid claims are outside this engine API.
The UI currently exposes current-position claims; announced-move claims remain
available through the engine API described above.

## GUI verification

The application was launched with the Windows wrapper. A temporary JavaFX smoke
check exercised the actual board controls and promotion dialog: initial layout,
selection changes, moves/captures, turns, checkmate and disabled board, castling,
en passant, all four promotions and cancellation, draw claims, and New Game.
It passed 32 checks. JavaFX-rendered snapshots verified glyph appearance,
highlights, result messages, the promotion dialog, and multiple window sizes.
The smoke check and snapshots are temporary build artifacts, not required by
normal builds. Native desktop screenshot capture timed out; manual mouse
hit-testing and a complete manual play-through still need verification.

### CHESS-06 verification

The final engine/controller suite passes 179 JUnit cases. Eight additional
gameplay scenarios cover an opening with exchanges, Scholar's Mate, both players
castling kingside and queenside from the initial position, a real en passant
sequence, both players reaching capture underpromotion, a transition into
stalemate, and discovered check. They also verify deterministic transitions and
preservation of earlier positions and metadata. Existing tests retain coverage
of Fool's Mate, special-move restrictions, draw rules, and UI-controller reset.

Windows `clean build` and `test` both passed. `run` launched the Chess window.
Code review found no confirmed production defect requiring a fix: board storage
and repetition maps remain encapsulated, dependencies remain minimal, engine
packages have no JavaFX imports, and simulation does not call public execution.
No gameplay code was changed for this verification task.

The native desktop capture attempt failed with `FrameArrived timed out`; the
retry was stopped by the user with Escape. No further desktop inputs or GUI
checks were performed afterward. CHESS-05's rendered-control checks above are
previous evidence, not a completed CHESS-06 manual verification pass.

**Release recommendation: not ready for final V1 sign-off until the manual GUI
checklist is completed.** Confirm mouse selection/cancellation, illegal clicks,
highlights clearing, resizing, moves/captures, both mates, castling, en passant,
promotion choices/cancellation, stalemate and automatic draw messages, draw
claims, and New Game after a terminal result. The existing conservative
dead-position detector and engine-only announced-move claims remain documented
limitations; neither was expanded during verification.

### CHESS-10 verification

Windows `clean build` and `test` passed with 267 JUnit cases, including 21 new
AI integration cases. Tests cover both sides and modes, depths, turn ownership,
terminal roots and AI checkmate, failure recovery, duplicate completion, resets,
and shutdown. Controllable executors and latches verify stale results even when
a running search ignores interruption; no sleep-based synchronization is used.
The production coordinator is also exercised with real Alpha-Beta search.

The Windows `run` task launched successfully and completed successfully after
closing the window. Accessibility inspection exposed mode/color/difficulty
controls, a Black-to-move position, and the AI thinking message. Desktop capture
failed with `FrameArrived timed out` and then `window capture timed out` on retry.
Consequently this is not a completed manual GUI pass: visual layout, mouse
interaction, responsiveness under search, resets during search, and the full
Human vs Human/AI gameplay checklist still require human verification. Earlier
rendered-control checks above predate this integration.

### CHESS-11 release review

**NOT READY FOR RELEASE:** critical manual gameplay and responsiveness checks
remain unverified. Automated checks passed; they do not replace desktop sign-off.

- Windows `clean build --warning-mode all` and `test` passed: **274 tests**,
  zero failures, errors, or skipped cases. Seven added cases exercise six plies
  with real Alpha-Beta for both human colors at every difficulty, and shutdown
  during a deliberately non-interruptible search. Existing evaluation, mate
  distance, draw, special-move, immutability, and stale-result tests were reused.
- Measured again from test output: with White king a1/pawn a2 and Black king
  h8/pawn h7 at depth 3, plain Minimax evaluates **92 leaves**, Alpha-Beta **26**.
  Both return the same score and move. The counts are also 92/26 for Black to
  move; comparison tests verify agreement and deterministic tie-breaking.
- Review found no confirmed production defect requiring a change. No production
  code or dependencies were modified. Search remains independent of JavaFX;
  immutable snapshots cross the worker boundary and accepted results go through
  engine validation on the owner thread. Cancellation remains best effort as
  documented above.
- `run --warning-mode all` launched the Chess window. Accessibility confirmed
  the initial Human vs Human position and keyboard selection of Human vs AI
  with White to move. Screenshot capture timed out twice; attempting a square
  click failed with `coordinate input geometry is unavailable`. This is a
  partial desktop check, not a successful manual gameplay pass. Window closure
  succeeded and the run task exited successfully; closure during active search
  was not verified through the desktop.
- Release blockers: manually complete moves in both modes and human colors,
  all difficulties, responsiveness and rejected board input during search,
  New Game/settings changes during search with no stale moves, special moves,
  checkmate/draw messages, New Game after termination, and close during active
  AI computation. Automated concurrency evidence covers the underlying lifecycle
  but does not establish these desktop interactions.
- Build warning: the JavaFX run task uses `Task.extensions` during execution,
  deprecated for Gradle 10. The current wrapper succeeds; this is a future build
  compatibility concern, not a test failure. Git also reports normal LF-to-CRLF
  conversion for the edited test source.

Known scope limits remain material-only evaluation, no search time limit or
cooperative interruption, conservative dead-position detection, AI declining
optional draw claims, and announced-move claims available only through the API.
Leave the branch for human review; no push or merge is part of this task.

## Milestones

- **V1:** Human vs Human chess with a playable JavaFX board and interaction.
  Core gameplay, the documented draw rules, and the local click-to-move UI are implemented.
- **V2:** Human vs AI using Minimax and Alpha-Beta Pruning.
  Mode, human color, depth selection, background search, and stale-result protection
  are implemented. Evaluation remains material-only.
