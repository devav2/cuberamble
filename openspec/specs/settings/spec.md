# Settings Specification

## Purpose
One place, behind a gear on every main tab, for all the tweaks and for information about the app.

## Requirements

### Requirement: A gear on every main tab
Home, Learn, Speed and Time SHALL show a gear that opens Settings, which SHALL hold playback (speed,
pause after each move, move letters, arrow size), the timer's inspection, progress resets, and About.

#### Scenario: Settings is reachable and complete
- **WHEN** the gear is tapped on Home, Learn, Speed or Time
- **THEN** Settings opens with the Playback, Timer, Your progress and About sections, sharing the same settings as the player's ⋯ sheet
- **Check:** on device (Compose navigation); the shared values are covered by `ViewRulesTest.arrowScaleSnapsToSteps` and `PlayerRulesTest.slowIsSlowerThanNormalIsSlowerThanFast`

### Requirement: Resets need confirming
Resetting lessons, clearing learned algorithms and deleting timed solves SHALL each need a second
tap on the same button within 4 seconds.

#### Scenario: Two taps
- **WHEN** a reset is tapped once, then again
- **THEN** the first tap only asks to confirm, and the second does it
- **Test:** `SettingsRulesTest.resetsNeedTwoTaps`

#### Scenario: A slow or different second tap
- **WHEN** the second tap comes too late, or lands on a different reset
- **THEN** nothing is reset; it only asks to confirm again
- **Test:** `SettingsRulesTest.aSlowSecondTapOnlyArmsAgain`, `SettingsRulesTest.tappingADifferentResetDoesNotConfirmTheFirst`

### Requirement: About the app
About SHALL show the version, what the app does, a privacy note that is true to the app (offline,
no photos kept, no account or tracking), and credits.

#### Scenario: Honest about text
- **WHEN** About is shown
- **THEN** it says the app works offline and keeps no photos, and shows the version or "unknown"
- **Test:** `SettingsRulesTest.aboutTextIsHonestAboutTheApp`

### Requirement: Step demo switches
Playback settings SHALL include "Turn sounds" (on by default) and "Focus in the step demo" (off by
default), the same switches the demo's header shows, kept between launches.

#### Scenario: Switches match the demo
- **WHEN** a switch is changed in Settings or in the demo header
- **THEN** the other place shows the same state, and it is kept after a restart
- **Check:** on device (Compose and saved preferences)

### Requirement: Reset buttons settle back
A reset button waiting for its second tap SHALL turn back to normal when the wait runs out.

#### Scenario: The wait runs out
- **WHEN** a reset is tapped once and four seconds pass
- **THEN** the time left reaches zero and the button is no longer armed
- **Test:** `ScanRulesTest.armedResetCountsDown`
