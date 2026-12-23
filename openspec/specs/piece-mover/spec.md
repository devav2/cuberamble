# Piece Mover Specification

## Purpose
After a scan, let the person pick one or two pieces, choose where each should go, and get a
guided route that takes them there, keeping finished pieces in place when asked.

## Requirements

### Requirement: Route to the chosen places
The engine SHALL find a sequence of turns that puts each chosen piece in its chosen place,
searching single turns first and falling back to known move sets.

#### Scenario: Pieces reach their targets and finished pieces stay
- **WHEN** one or two pieces are sent to chosen places with "keep finished pieces" on
- **THEN** the route puts them there and leaves the finished pieces where they were
- **Test:** `SolverTest.pieceMoverPlacesPiecesAndKeepsFinishedOnes`

#### Scenario: Nearly solved cubes
- **WHEN** the cube is almost solved and a piece is moved
- **THEN** a route is still found
- **Test:** `SolverTest.pieceMoverWorksOnNearlySolvedCubes`

### Requirement: Fair goals and 4×4 centres
Two pieces SHALL never be sent to the same spot, and keeping finished pieces on a 4×4 SHALL keep
each centre spot's colour without tying it to one centre piece.

#### Scenario: Same spot twice
- **WHEN** two pieces are given the same destination
- **THEN** the plan is refused at once with a message
- **Test:** `FixesTest.twoPiecesCantShareADestination`

#### Scenario: 4×4 centres keep their colour
- **WHEN** a 4×4 route keeps finished pieces
- **THEN** every finished centre spot shows the same colour afterwards
- **Test:** `FixesTest.fourByFourKeepsCentreColours`, `FixesTest.keptCountIncludesFourByFourCentres`
