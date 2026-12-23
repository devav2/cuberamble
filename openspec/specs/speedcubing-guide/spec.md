# Speedcubing Guide Specification

## Purpose
A path from beginner to pro for each cube size, a CFOP method page, an OLL/PLL trainer with every
case, and a drill that times recognising and solving cases.

## Requirements

### Requirement: Methods from beginner to pro
The Speed tab SHALL list methods for 2×2, 3×3 and 4×4 at four levels (beginner, intermediate,
advanced, pro), with algorithm counts, typical times and the person's progress.

#### Scenario: Every size covers every level
- **WHEN** the guide for 2×2, 3×3 or 4×4 is opened
- **THEN** it has methods at all four levels and an introduction
- **Test:** `GuideTest.everySizeRunsBeginnerToPro`

#### Scenario: Progress counts learned cases
- **WHEN** some cases are marked learned
- **THEN** 4-look CFOP shows n of 16 and full CFOP n of 78; untracked methods (Roux) show none
- **Test:** `GuideTest.cfopProgressCountsLearnedCases`, `GuideTest.everyTrackedIdExists`

### Requirement: 3D samples on the Speed tab
Each method SHALL show a looping 3D sample of a real algorithm from it when expanded, each CFOP
stage SHALL offer "See it in 3D", and the trainer SHALL loop the selected case on a 3D cube.

#### Scenario: Method samples are real and end solved
- **WHEN** each method's sample is played from its start
- **THEN** it starts scrambled and ends solved; most methods (10 or more) have one, and full CFOP shows T-perm
- **Test:** `GuidedMovesTest.everyMethodSampleEndsSolved`, `GuidedMovesTest.mostMethodsHaveASample`

#### Scenario: CFOP stage samples
- **WHEN** the sample for Cross, F2L, OLL or PLL is played, in 4-look or full mode
- **THEN** it ends solved
- **Test:** `GuidedMovesTest.everyCfopStageHasASampleThatSolves`

#### Scenario: Trainer loops the case
- **WHEN** a case is selected in the trainer
- **THEN** it plays on a 3D cube from its diagram and ends solved, over and over
- **Test:** `AlgorithmsTest.playingAPllFromItsDiagramEndsSolved` (the moves); the looping view is **Check: on device**

### Requirement: Algorithm notation for speedcubing
Algorithms SHALL be read in 3×3 speedcubing notation: wide turns as r or Rw, slices M E S, and
rotations x y z.

#### Scenario: Wide turns, slices and rotations behave like the real cube
- **WHEN** "r R′ M", "M2 E2 S2 M2 E2 S2" and "x y z y′" are applied
- **THEN** wide turns equal an outer turn plus the slice, slices undo themselves, and rotations leave the cube looking solved
- **Test:** `AlgorithmsTest.wideTurnIsOuterPlusSlice`, `AlgorithmsTest.slicesUndoThemselves`, `AlgorithmsTest.rotationsKeepTheCubeSolvedLooking`

#### Scenario: Inverses and bad tokens
- **WHEN** an algorithm is followed by its inverse, or contains a bad token
- **THEN** the cube is solved, or parsing fails
- **Test:** `AlgorithmsTest.inverseUndoes`, `AlgorithmsTest.badTokenIsRejected`, `NotationTest.rotationsAreWrittenAsXYZ`

### Requirement: Every OLL case is correct
The trainer SHALL hold all 57 OLL cases. Each algorithm SHALL keep the first two layers solved
and make the top one colour, and no two SHALL be the same case.

#### Scenario: All 57 work and are different
- **WHEN** each OLL algorithm is applied to its case
- **THEN** the top is all yellow, the first two layers are intact, and the 57 cases are distinct
- **Test:** `AlgorithmsTest.thereAre57Oll`, `AlgorithmsTest.everyOllKeepsTheFirstTwoLayersAndOrientsTheTop`, `AlgorithmsTest.all57OllCasesAreDifferent`

#### Scenario: Odds and groups are worked out, not typed in
- **WHEN** each case's odds and shape group are computed
- **THEN** the odds plus the skip add up to 1 (OLL 20 is 1 in 216, OLL 21 1 in 108, Sune 1 in 54), and groups are Dot, Line, L shape and Cross with 8 Dot and 7 Cross cases
- **Test:** `AlgorithmsTest.ollOddsAddUpWithTheSkip`, `AlgorithmsTest.ollGroups`

#### Scenario: 2-look OLL
- **WHEN** the 2-look route is chosen
- **THEN** 3 edge algorithms make a cross and the 7 cross cases (including Sune) finish the top
- **Test:** `AlgorithmsTest.twoLookOllEdgeStepMakesACross`, `AlgorithmsTest.twoLookOllCornerStepIsTheSevenCrossCases`

### Requirement: Every PLL case is correct
The trainer SHALL hold all 21 PLL cases. Each algorithm SHALL solve its case, the cases SHALL be
distinct, and each name SHALL match what it moves.

#### Scenario: All 21 work and are different
- **WHEN** each PLL algorithm is applied to its case
- **THEN** the cube is solved (allowing a final top turn), and the 21 cases are distinct
- **Test:** `AlgorithmsTest.thereAre21Pll`, `AlgorithmsTest.everyPllKeepsTheTopYellowAndSolvesTheCube`, `AlgorithmsTest.all21PllCasesAreDifferent`

#### Scenario: Names match what moves
- **WHEN** the moving pieces of each case are found
- **THEN** Ua, Ub, H and Z move only edges, Aa, Ab and E only corners, T swaps the side edges and right corners, H swaps opposite edges, and Ua and Ub are mirror images
- **Test:** `AlgorithmsTest.pllNamesMatchWhatMoves`, `AlgorithmsTest.tPermSwapsTheSideEdgesAndRightCorners`, `AlgorithmsTest.hPermSwapsOppositeEdges`, `AlgorithmsTest.uPermsAreMirrorImages`

#### Scenario: Odds match known values
- **WHEN** each PLL's odds are computed
- **THEN** H, Na and Nb are 1 in 72, E and Z 1 in 36, the rest 1 in 18, adding up to 1 with the skip
- **Test:** `AlgorithmsTest.pllOddsMatchTheKnownValues`

#### Scenario: Diagrams and playback
- **WHEN** a PLL is drawn and then played on the cube from its diagram
- **THEN** it is drawn with the fewest pieces out of place and ends fully solved
- **Test:** `AlgorithmsTest.pllDiagramsMoveAsFewPiecesAsPossible`, `AlgorithmsTest.playingAPllFromItsDiagramEndsSolved`, `AlgorithmsTest.topViewShowsTheCase`

#### Scenario: 4-look CFOP
- **WHEN** the 4-look set is listed
- **THEN** it is 16 algorithms, 6 of them PLL
- **Test:** `AlgorithmsTest.fourLookCfopIsSixteenAlgorithms`

### Requirement: Drill
The drill SHALL show random cases from those the person has learned (or the 2-look ones if none),
each with the top turned at random, time recognising and solving separately, and report the
averages and slowest case after 12.

#### Scenario: Twelve rounds, no repeats back to back
- **WHEN** a drill of 12 runs
- **THEN** it ends after 12 answers, never shows the same case twice in a row, and averages the times
- **Test:** `GuideTest.drillRunsTwelveRoundsAndNeverRepeatsBackToBack`

#### Scenario: Slowest case and shown state
- **WHEN** one case takes far longer than the others
- **THEN** it is reported as the slowest, and every shown cube is a real last-layer case
- **Test:** `GuideTest.drillFindsTheSlowestCase`, `GuideTest.drillShowsTheCaseWithTheTopTurned`

#### Scenario: What gets drilled
- **WHEN** some cases are learned, or none
- **THEN** only learned cases are drilled, or the 2-look ones; an empty pool is refused
- **Test:** `GuideTest.drillPoolUsesLearnedCasesOrTheTwoLookOnes`, `GuideTest.emptyDrillIsRejected`, `GuideTest.secondsReadLikeATimer`

### Requirement: Honest progress
A PLL SHALL finish with one turn of the top, beginner methods SHALL be done only when every lesson
of their size is done, and the trainer SHALL count the cases it shows.

#### Scenario: One finishing turn
- **WHEN** any PLL is played
- **THEN** it ends with at most one extra top turn and the cube solved
- **Test:** `FixesTest.pllFinishesWithOneTopTurn`

#### Scenario: Beginner methods aren't done on a fresh install
- **WHEN** no lessons are done
- **THEN** Layer by layer is not done, and it is once every 3×3 lesson is
- **Test:** `ScanRulesTest.beginnerMethodsNeedTheirLessons`
