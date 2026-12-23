# Solving Specification

## Purpose
Turn any valid 2×2, 3×3 or 4×4 into a list of moves that solves it, either as short as possible
(Fastest) or in teachable stages (Teach me).

## Requirements

### Requirement: Fastest solutions
The engine SHALL solve any valid cube with a short solution: an optimal search for the 2×2,
Kociemba's two-phase algorithm for the 3×3, and reduction with parity fixes for the 4×4.

#### Scenario: 2×2 solved quickly and optimally
- **WHEN** 300 random 2×2 positions are solved in Fastest mode
- **THEN** every solution solves its cube in 11 moves or fewer
- **Test:** `SolverTest.solves2x2Fastest`

#### Scenario: 3×3 solved in few moves
- **WHEN** 100 random 3×3 positions are solved in Fastest mode
- **THEN** every solution solves its cube in 24 moves or fewer
- **Test:** `SolverTest.solves3x3Fastest`

#### Scenario: 4×4 solved
- **WHEN** random 4×4 positions are solved in Fastest mode
- **THEN** every solution solves its cube
- **Test:** `SolverTest.solves4x4Fastest`

#### Scenario: 4×4 parity
- **WHEN** a 4×4 is set up to need OLL parity, PLL parity, or both, and solved in either mode
- **THEN** the solution still solves it
- **Test:** `ParityTest.solvesOllParity`, `ParityTest.solvesPllParity`, `ParityTest.solvesBothParities`

### Requirement: Teaching solutions
In Teach me mode the engine SHALL solve layer by layer in named stages a beginner can follow,
with each stage stating its goal.

#### Scenario: Teach mode solves every size
- **WHEN** random 2×2, 3×3 and 4×4 positions are solved in Teach me mode
- **THEN** the stages, played in order, solve the cube
- **Test:** `SolverTest.solves2x2Teach`, `SolverTest.solves3x3Teach`, `SolverTest.solves4x4Teach`

#### Scenario: Coach steps know which piece they move
- **WHEN** a teaching solution is coached step by step
- **THEN** each step names the piece it is placing, so the screen can outline it
- **Test:** `SolverTest.coachStepsKnowTheirPiece`
