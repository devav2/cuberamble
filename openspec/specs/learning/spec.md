# Learning Specification

## Purpose
Teach beginners without algorithms first: plain-language moves, lessons for the layer method, and
"Watch a piece travel" journeys that show how one piece moves from A to B.

## Requirements

### Requirement: Moves in plain words
Every move SHALL have plain words and an arrow matching what the person sees, so letters can be
hidden by default.

#### Scenario: Words match where the stickers go
- **WHEN** each face turn is described in words
- **THEN** the direction in the words matches where the front stickers actually move
- **Test:** `SolverTest.plainDirectionsMatchWhereFrontStickersGo`

#### Scenario: Rotations say "whole cube"
- **WHEN** x, y or z is described
- **THEN** the words say to turn the whole cube, and a wide turn does not
- **Test:** `NotationTest.rotationsUseWholeCubeWords`

### Requirement: Watch a piece travel
The app SHALL show journeys in which one piece starts away from home and travels there, with the
piece tracked through every move. The list and the legend SHALL use the same look as the 3D view:
the piece in full colour, its home with a dashed outline, everything else faint.

#### Scenario: List icons are small cubes in the 3D view's style
- **WHEN** the journey list is shown
- **THEN** each journey has a mini cube (top, front and right) with its piece bright and its home outlined, built from that journey's real start
- **Test:** `MiniCubeTest.showsTopFrontAndRight`, `MiniCubeTest.pieceIsBrightAndHomeIsOutlined`, `MiniCubeTest.topIsAboveFrontAndRightIsRightOfFront`, `MiniCubeTest.everyJourneyShowsItsPieceOrItsHome`

#### Scenario: Journeys start away and end home
- **WHEN** each built-in journey is played
- **THEN** its piece starts away from home and ends home
- **Test:** `SolverTest.everyJourneyStartsAwayAndEndsHome`

#### Scenario: Tracking agrees with the stickers
- **WHEN** a piece is tracked through a sequence of moves
- **THEN** the tracked position matches where its stickers really are
- **Test:** `SolverTest.trackerAgreesWithStickerColours`

### Requirement: Continue learning only after leaving part-way
Home SHALL offer "Continue learning" only for a lesson the person started and left part-way, and
SHALL open it at the move where they stopped. A fresh start SHALL show nothing there.

#### Scenario: Fresh start
- **WHEN** the app is opened with no lesson started
- **THEN** Home shows no "Continue learning" card
- **Test:** `LearningRulesTest.freshInstallOffersNothing`

#### Scenario: Left part-way
- **WHEN** the person leaves a lesson at move 4 of 8
- **THEN** Home offers that lesson and it reopens at move 4
- **Test:** `LearningRulesTest.lessonLeftPartWayIsOffered`, `LearningRulesTest.onlyPartWayProgressIsRemembered`

#### Scenario: Finished or never really started
- **WHEN** the lesson was finished, never moved past its first move, or no longer exists
- **THEN** nothing is offered
- **Test:** `LearningRulesTest.finishedOrUnstartedLessonsAreNotOffered`

### Requirement: How to read moves, as a guided lesson
"How to read moves" SHALL be a guided lesson with one move per page, each shown turning on its own
3D cube with the turn arrows, the plain words and a short explanation, covering every face,
primes, doubles, a slice, a wide turn, rotations and the 4×4 wide and inner-slice turns.

#### Scenario: Every page turns its cube
- **WHEN** each page is shown
- **THEN** its move is a single real turn that changes the cube, with words and an explanation
- **Test:** `GuidedMovesTest.everyMovePageTurnsTheCube`

#### Scenario: The guide covers every kind of move
- **WHEN** the pages are listed
- **THEN** all six faces, a prime, a double, a slice, a wide turn, a rotation, and 4×4 Rw and r appear
- **Test:** `GuidedMovesTest.guideCoversFacesPrimesDoublesSlicesRotationsAndBigCubes`

#### Scenario: Small r means different things on 3×3 and 4×4
- **WHEN** the r pages for 3×3 and 4×4 are compared
- **THEN** the 3×3 r is a wide turn and the 4×4 r is the inner slice only
- **Test:** `GuidedMovesTest.smallRMeansWideOnThreeButInnerSliceOnFour`

### Requirement: Lessons
The Learn tab SHALL hold the layer-by-layer lessons for each size, each playable on the 3D cube,
and each SHALL offer "See it in the 3D demo", which opens the layer demo at the matching step.

#### Scenario: Lessons open and play
- **WHEN** a lesson is opened
- **THEN** its steps play on the cube with the same pace and arrow settings as the player
- **Check:** on device (Compose screens); the moves they play are covered by `SolverTest.solves3x3Teach`

### Requirement: Layer-by-layer demo
The Learn tab SHALL open a step demo for 2×2 (3 steps), 3×3 (7 steps) and 4×4 (7 steps) on one
3D cube that carries on from step to step: each step starts where the one before it ends and the
last step ends solved. Each step SHALL show its title, cases, move chips and a "What to watch" tip.

#### Scenario: Steps chain into each other and the last one solves
- **WHEN** each step is played from its start
- **THEN** it ends exactly where the next step starts, the last step ends solved, and every case of a step ends in the same place
- **Test:** `StepDemoTest.stepsChainIntoEachOtherAndEndSolved`, `StepDemoTest.everyCaseEndsWhereTheStepEnds`

#### Scenario: Each step does what it says
- **WHEN** a step starts
- **THEN** every earlier step's goal holds, its own goal does not yet, and it does once the moves are played
- **Test:** `StepDemoTest.eachStepReachesItsGoalAndKeepsEarlierOnes`

#### Scenario: Tips are true to the cube on screen
- **WHEN** a step's tip names where a piece waits or which pieces are already home
- **THEN** that is where they are on the step's starting cube, including the 4×4 parity cases
- **Test:** `StepDemoTest.tipsMatchTheStartingCube`, `StepDemoTest.fourByFourParityStepsShowTheRightPairs`, `FixesTest.noParityNeedsMatchingTopPieces`

#### Scenario: Focus follows the step's pieces
- **WHEN** focus is on
- **THEN** the bright stickers are the pieces the step is about, wherever they are, and focus is off for whole-cube steps
- **Test:** `StepDemoTest.focusFollowsTheStepsPieces`

#### Scenario: Lessons open the matching step
- **WHEN** "See it in the 3D demo" is tapped on any lesson
- **THEN** a real step of that size opens
- **Test:** `StepDemoTest.lessonsMapToRealSteps`

### Requirement: Layer demo player
The demo player SHALL have reset, undo, play/pause/replay, next move, a 0.5× to 2.5× speed slider,
a status pill, view buttons (3D, white below, yellow above, front), optional focus and optional sounds.

#### Scenario: Player words, buttons and speed
- **WHEN** the demo is ready, playing, done, or solved on the last step
- **THEN** the pill, the play label, the next-move line, the counter and the buttons match, and the speed slider scales each turn
- **Test:** `DemoRulesTest.statusPillFollowsThePlayer`, `DemoRulesTest.buttonsAndLinesMatchThePosition`, `DemoRulesTest.speedSliderScalesTurns`, `DemoRulesTest.cameraButtonsPointWhereTheySay`

#### Scenario: Sounds made in code
- **WHEN** turn sounds are on
- **THEN** each turn plays a click under 50 ms and solving plays a chime, neither clipped
- **Test:** `DemoRulesTest.soundsAreShortAndUnclipped`

#### Scenario: The demo screen plays on the cube
- **WHEN** the demo screen is used
- **THEN** chips light up as each move turns, undo turns back, and the view buttons swing the camera
- **Check:** on device (Compose screen and OpenGL view)
