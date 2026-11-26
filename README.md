# Chess

A chess engine built from scratch as a Java algorithms and object-oriented
programming project. The current application opens a JavaFX welcome window;
no chess logic is implemented yet.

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

JUnit Platform and Jupiter are configured. There are no permanent unit tests:
the bootstrap only initializes JavaFX UI and has no independent unit-testable
behavior. With no test sources, `test` reports `NO-SOURCE`. Add behavior tests
as domain logic is introduced.

## Architecture

`com.chessengine` is the base package. The only current class,
`ui.ChessApplication`, handles application launch and window initialization.
Future responsibilities are:

- `engine.model`: chess domain objects
- `engine.board`: board representation
- `engine.rules`: legal moves and chess rules
- `game`: game state and turn management
- `ui`: JavaFX interface

Create these packages when needed. The future engine must remain independent of
JavaFX; JavaFX imports belong in `ui`.

## Milestones

- **V1:** Complete Human vs Human chess, including board, pieces, legal moves,
  rules, turn management, and a playable desktop interface.
- **V2:** Human vs AI using Minimax and Alpha-Beta Pruning.

Setup verification used a temporary Jupiter test to confirm discovery and Java 21
execution; it passed and was removed afterward.
