# Chess

A Java algorithms and object-oriented programming project building a chess engine
from scratch. The engine supports ordinary legal moves, castling, en passant,
explicit promotion choices, checkmate, stalemate, and the draw rules below.
The JavaFX application currently opens only a welcome window.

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
- `ui`: JavaFX bootstrap. Engine and game logic have no JavaFX dependencies.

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

## Milestones

- **V1:** Human vs Human chess with a playable JavaFX board and interaction.
  Core gameplay and the documented draw rules are implemented; the UI is pending.
- **V2:** Human vs AI using Minimax and Alpha-Beta Pruning.
