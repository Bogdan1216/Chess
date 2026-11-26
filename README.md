# Chess

A chess engine built from scratch as a Java algorithms and object-oriented
programming project. The application opens a JavaFX welcome window. The engine
provides immutable domain values, read-only boards, and pseudo-legal move
generation for all six piece types. Full legal move validation and gameplay
are not implemented yet.

## Technology

- Java 21 (Gradle toolchain)
- JavaFX 21.0.11, using only the controls module
- Gradle Wrapper with Groovy build scripts
- JUnit Jupiter 5.13.4

## Build, test, and run

Install JDK 21 and set `JAVA_HOME` to its installation directory. From the
project root in PowerShell:

```powershell
.\gradlew.bat clean build
.\gradlew.bat test
.\gradlew.bat run
```

The first invocation requires internet access to download Gradle and dependencies.
Running requires a graphical desktop. Close the Chess window to exit the
application and finish the run task. On macOS/Linux use `./gradlew`.

JUnit Jupiter tests cover domain invariants, value equality, the complete
starting position, custom board isolation, and pseudo-legal movement, including
blockers, captures, pawn direction, board edges, and king-capture exclusion.

## Architecture

`com.chessengine` is the base package:

- `engine.model`: immutable `Piece`, `Position`, and `Move` records, `PieceType` and
  `PieceColor` enums
- `engine.board`: `Board.initialPosition()` creates a standard board;
  `fromPieces(Map<Position, Piece>)` copies custom placements;
  `pieceAt(Position)` returns an `Optional<Piece>` (empty for an unoccupied square)
- `ui`: `ChessApplication` handles application launch and window initialization
- `engine.rules`: `MoveGenerator.generateMoves(Board, Position)` returns an
  immutable list of pseudo-legal moves for the source piece, or an empty list
  for an empty square
- Planned `game`: game state and turn management

Coordinates use `a1 = (0, 0)` and `h8 = (7, 7)`, with white on ranks 0 and 1.
Positions outside 0 through 7 and null piece attributes are rejected. Board
storage is private, allocated per board, and never exposed; there is no mutation
API. Returned pieces are immutable. The engine has no JavaFX imports; JavaFX
imports belong in `ui`. Create planned packages when needed.

Move generation respects piece patterns, boundaries, blockers, and captures,
excluding captures of the opponent king. It does not execute moves or check king
safety; king destinations may be attacked. Castling and en passant are excluded.
Pawn destinations on the final rank are generated without a promotion choice.
Future move execution must handle promotion explicitly rather than applying
these as complete ordinary moves; promotion selection is deferred to CHESS-04.

## Milestones

- **V1:** Complete Human vs Human chess, including board, pieces, legal moves,
  rules, turn management, and a playable desktop interface.
- **V2:** Human vs AI using Minimax and Alpha-Beta Pruning.
