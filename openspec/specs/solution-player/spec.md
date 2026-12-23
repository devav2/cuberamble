# Solution Player Specification

## Purpose
Play a solution on a 3D cube so a person can follow it on their own cube: minimal on screen, one
instruction at a time, with turn arrows on the layer that moves.

## Requirements

### Requirement: Minimal player
The player SHALL show only the cube, one plain instruction, a thin progress line and previous /
play / next. All playback settings SHALL live in a sheet behind the ⋯ button.

#### Scenario: Counter and instruction
- **WHEN** move 1 of 8 is next, or the solution has finished
- **THEN** the top shows "1 / 8", or "SOLVED" at the end
- **Test:** `PlayerRulesTest.counterShowsTheMoveOrSolved`

#### Scenario: The line under the instruction
- **WHEN** the player is at the start, playing, turning, waiting for the person, or finished
- **THEN** it shows the holding instruction, "Follow the arrows", "Watch it turn", "Your turn…" or the move count
- **Test:** `PlayerRulesTest.hintFollowsWhatIsHappening`

#### Scenario: Tapping the progress line
- **WHEN** a segment of the progress line is tapped, or previous is pressed at the start
- **THEN** the player jumps to that move and never past the start or the end
- **Test:** `PlayerRulesTest.jumpsStayInsideTheSolution`

#### Scenario: Settings are in the sheet, not on the screen
- **WHEN** the person opens ⋯
- **THEN** speed, Fewest moves / Teach me, "Pause after each move", "Show move letters" and arrow size are there, and none of them are on the player
- **Check:** on device (Compose layout)

### Requirement: Beginner pace
The player SHALL offer Slow, Normal and Fast, default to Slow, and optionally wait after each
move until the person taps next.

#### Scenario: Speeds are ordered
- **WHEN** the three speeds are compared
- **THEN** Slow pauses and turns longer than Normal, and Normal longer than Fast
- **Test:** `PlayerRulesTest.slowIsSlowerThanNormalIsSlowerThanFast`

#### Scenario: Pause after each move
- **WHEN** "Pause after each move" is on and a turn finishes before the end
- **THEN** playback stops and waits for the person; with it off, playback continues
- **Test:** `PlayerRulesTest.pausesAfterEachMoveWhenAsked`

#### Scenario: The end is always the end
- **WHEN** the last turn finishes
- **THEN** playback finishes, whether or not pausing is on
- **Test:** `PlayerRulesTest.stopsAtTheEndEvenWhenPausing`

### Requirement: Turn arrows on the moving layer
The cube SHALL show the next turn with decal arrows: a faint strip on each outer side of the
layers that move, with white chevrons (dark-outlined) sliding the way they turn, sky blue for
clockwise and rose for anticlockwise. Sticker colours SHALL stay visible under the arrows.

#### Scenario: Arrows sit on the layers that move
- **WHEN** the next move is an outer turn, a slice (M), a wide turn (r) or a rotation (y)
- **THEN** the arrows are centred on exactly the layers that move
- **Test:** `ViewRulesTest.arrowsSitOnTheLayersThatMove`

#### Scenario: Only the right pieces turn
- **WHEN** an outer turn, a slice or a whole-cube rotation plays
- **THEN** exactly the pieces in those layers rotate
- **Test:** `ViewRulesTest.outerTurnMovesOnlyItsLayer`, `ViewRulesTest.sliceMovesOnlyTheMiddle`, `ViewRulesTest.rotationMovesEverything`, `ViewRulesTest.shaderBandCoversTheTurningLayers`

#### Scenario: Colours stay visible
- **WHEN** a layer is highlighted
- **THEN** it stays at full brightness and the rest dims only slightly (85% or more)
- **Test:** `ViewRulesTest.otherLayersDimOnlyALittle`; the faint strip and outlines are **Check: on device** (shader output)

### Requirement: Arrow size setting
The person SHALL be able to set arrow size and thickness from 0.85× to 1.55× in steps of
0.05, starting at 1.15×, saved between sessions.

#### Scenario: Values snap to the range and steps
- **WHEN** a value below, above, between steps or not a number is chosen or loaded
- **THEN** it becomes the nearest allowed value (or 1.15× if not a number), and the slider has 13 stops between the ends
- **Test:** `ViewRulesTest.arrowScaleSnapsToSteps`

### Requirement: The view swings round only for hidden sides
The view SHALL stay steady while the person follows along, and swing round only when the next
turn is on a side hidden from the resting view (left, back or bottom), then settle back.

#### Scenario: Steady for visible sides, swings for hidden ones
- **WHEN** the next turn is on the top, right or front; or on the left, back or bottom
- **THEN** the view stays at rest; or it turns to show that side
- **Test:** `ViewRulesTest.viewStaysSteadyExceptForHiddenSides`

#### Scenario: Dragging to look around
- **WHEN** the person drags the cube and lets go
- **THEN** it eases back to the view after a moment; double-tap resets at once
- **Check:** on device (touch input)
