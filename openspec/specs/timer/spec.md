# Timer Specification

## Purpose
Scrambles, a solve timer with inspection, and session statistics for speedcubers, following
competition (WCA) rules.

## Requirements

### Requirement: Competition-style scrambles
Scrambles SHALL be written for a cube held white on top and green in front. The 2×2 and 3×3
SHALL be random-state; the 4×4 SHALL be 40 random turns with no wasted moves.

#### Scenario: Scrambles reach their state
- **WHEN** scrambles are generated for each size
- **THEN** 3×3 scrambles reach a valid, unsolved cube in 2–24 turns, 2×2 scrambles use only R, U and F in 4–11 turns, and 4×4 scrambles are 40 turns
- **Test:** `SolverTest.scramblesAreValidAndReachTheirState`

#### Scenario: 3×3 scrambles are random-state
- **WHEN** 30 3×3 scrambles are generated
- **THEN** a corner shows every possible twist across them, as random positions do
- **Test:** `SolverTest.threeByThreeScramblesAreRandomState`

#### Scenario: 4×4 scrambles have no wasted moves
- **WHEN** 4×4 scrambles are generated
- **THEN** each is 40 turns and never turns the same face twice in a row
- **Test:** `TimerRulesTest.fourByFourScramblesAreFortyTurnsWithNoWastedMoves`

### Requirement: Penalties and inspection
A solve SHALL count its raw time, +2 seconds, or DNF. Inspection over 15 seconds SHALL cost 2
seconds and over 17 seconds SHALL be a DNF.

#### Scenario: Penalties change the result
- **WHEN** a solve is marked +2 or DNF
- **THEN** its result is 2 seconds longer, or no time
- **Test:** `TimerRulesTest.penaltiesChangeTheResult`

#### Scenario: Inspection limits
- **WHEN** inspection lasts 15.000 s, 15.001 s, 17.000 s or 17.001 s
- **THEN** the penalty is none, +2, +2 or DNF
- **Test:** `TimerRulesTest.inspectionOverFifteenSecondsCostsTwoAndOverSeventeenIsDnf`

### Requirement: Averages as competitions count them
Averages of 5 and 12 SHALL drop the best and worst; one DNF SHALL count as the worst, two SHALL
make the average a DNF. Best, mean and best average SHALL be shown.

#### Scenario: Average of 5
- **WHEN** five times are averaged
- **THEN** the best and worst are dropped and the other three averaged
- **Test:** `TimerRulesTest.averageOfFiveDropsBestAndWorst`, `SolverTest.averagesFollowCompetitionRules`

#### Scenario: DNFs in an average
- **WHEN** an average of 5 has one DNF, or two
- **THEN** the DNF is dropped as the worst, or the average is a DNF
- **Test:** `TimerRulesTest.oneDnfIsDroppedAsTheWorstButTwoMakeADnf`

#### Scenario: Too few solves and average of 12
- **WHEN** there are fewer solves than the average needs, or twelve solves
- **THEN** there is no average yet, or one is trimmed from each end
- **Test:** `TimerRulesTest.tooFewSolvesHaveNoAverage`, `TimerRulesTest.averageOfTwelveTrimsOneEachEnd`

#### Scenario: Session statistics
- **WHEN** a session has several solves
- **THEN** best single, mean and best average of 5 are correct
- **Test:** `TimerRulesTest.bestAverageMeanAndBest`

#### Scenario: Times read like a timer
- **WHEN** times are shown
- **THEN** they look like "9.05", "1:05.20", "DNF", or "–" when there is none
- **Test:** `TimerRulesTest.timesFormatLikeATimer`

### Requirement: Averages trim 5%
Averages SHALL drop 5% of solves from each end, rounded up (1 for Ao5 and Ao12, 3 for Ao50), and
none below 5 solves. During inspection or a solve only the pad SHALL respond; Back SHALL keep a
running solve as a DNF instead of leaving, and stats for another size SHALL not change the timer.

#### Scenario: Trim follows the WCA rule
- **WHEN** an Ao50 or a mean of 3 is worked out
- **THEN** 3 solves are dropped from each end of the Ao50, and none from the mean of 3
- **Test:** `FixesTest.averagesTrimTheWcaWay`

#### Scenario: Nothing interrupts a timed attempt
- **WHEN** inspection or a solve is running
- **THEN** scramble, guide, stats, tabs and switches are hidden, and a solve can't start without a scramble
- **Check:** on device (Compose)
