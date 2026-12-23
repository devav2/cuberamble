# Cube Model Specification

## Purpose
The sticker-level model of 2×2, 3×3 and 4×4 cubes, move notation, and the checks that a set of
colours is a cube that can really exist. Everything else in the app builds on it.

## Requirements

### Requirement: Moves turn the cube correctly
The engine SHALL model an N×N cube (N = 2, 3, 4) at sticker level, and every face turn SHALL
behave like the real puzzle.

#### Scenario: A face turned four times is back where it started
- **WHEN** any face of a solved 2×2, 3×3 or 4×4 is turned clockwise four times
- **THEN** the cube is solved again
- **Test:** `SolverTest.faceTurnsHaveOrderFour`

#### Scenario: The sexy move has order six
- **WHEN** R U R′ U′ is applied six times to a solved 3×3
- **THEN** the cube is solved
- **Test:** `SolverTest.sexyMoveHasOrderSix`, `AlgorithmsTest.sexyMoveSixTimesIsNothing`

#### Scenario: Piece-level and sticker-level models agree
- **WHEN** a random 3×3 position is converted to pieces and back to stickers
- **THEN** the stickers are unchanged
- **Test:** `SolverTest.cubieRoundTrips`

### Requirement: Cube notation
The engine SHALL read and write cube notation: R U F D L B with ′ and 2, wide turns as Rw, and
lower-case letters as inner slices (the 4×4 meaning).

#### Scenario: Notation round-trips
- **WHEN** "R U' F2 Rw r2 B' L D2" is parsed and written back
- **THEN** the text is identical
- **Test:** `NotationTest.notationRoundTrips`

#### Scenario: Lower case is an inner slice, Rw is two layers
- **WHEN** "r" and "Rw" are parsed
- **THEN** r turns only the second layer and Rw turns the outer two layers
- **Test:** `NotationTest.lowerCaseIsAnInnerSliceInCubeNotation`

#### Scenario: A sequence undoes with its inverse
- **WHEN** a sequence and then its inverse are applied, on a 3×3 and on a 4×4
- **THEN** the cube is solved
- **Test:** `NotationTest.movesUndoWithTheirInverse`

#### Scenario: Bad moves and empty text
- **WHEN** a token such as "R3" is parsed
- **THEN** parsing fails with an error, and blank text gives no moves
- **Test:** `NotationTest.badSuffixIsRejected`, `NotationTest.emptyTextIsNoMoves`

### Requirement: Simplifying move lists
The engine SHALL merge adjacent turns of the same layer before showing a solution.

#### Scenario: Merging and cancelling
- **WHEN** "U U", "R R′", "U2 U" and "R Rw" are simplified
- **THEN** they become "U2", nothing, "U′" and "R Rw" (different layers stay apart)
- **Test:** `SolverTest.simplifyMergesAndCancels`, `NotationTest.simplifyHandlesEveryCase`

### Requirement: Only real cubes are accepted
Before solving, the engine SHALL reject colours that no real cube can show, with a message a
person can act on.

#### Scenario: Wrong number of a colour
- **WHEN** a colour appears more or fewer times than it should
- **THEN** the cube is rejected with a message saying how many it should have
- **Test:** `SolverTest.rejectsWrongColourCount`

#### Scenario: Impossible positions
- **WHEN** a corner is twisted, an edge flipped, or two edges swapped
- **THEN** the cube is rejected as unreachable
- **Test:** `SolverTest.rejectsTwistedCorner`, `SolverTest.rejectsFlippedEdge`, `SolverTest.rejectsSwappedEdges`

#### Scenario: The cube can be held a different way up
- **WHEN** a valid cube is entered after whole-cube rotations (as held, turned, upside down)
- **THEN** it is still accepted and solved
- **Test:** `SolverTest.acceptsEveryHoldingOrientation`

### Requirement: Moves are written for the cube size
On a 3×3 the middle slices SHALL be written M, E and S; on bigger cubes inner slices SHALL be lower
case. Rotations SHALL be described as turning the whole cube, inverting nothing SHALL give nothing,
and solution steps SHALL compare their pieces by content.

#### Scenario: M, E and S on a 3×3
- **WHEN** "M E S M' E2 S'" is written back out for a 3×3
- **THEN** it reads the same, while a 4×4 r and l stay lower case
- **Test:** `FixesTest.middleSlicesAreWrittenMES`

#### Scenario: Rotations and empty inverses
- **WHEN** x, y or z is described, or an empty algorithm is inverted
- **THEN** the rotation turns the whole cube and the inverse is empty
- **Test:** `FixesTest.rotationsAreDescribedAsWholeCube`, `FixesTest.invertingNothingGivesNothing`

#### Scenario: Steps compare by content
- **WHEN** two steps have the same piece in separate arrays
- **THEN** they are equal and hash the same
- **Test:** `FixesTest.stepsCompareTheirPieceByContent`
