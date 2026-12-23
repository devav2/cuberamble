# Scanning Specification

## Purpose
Read a cube's colours with the camera, one side at a time, or let the person type them in. The
reading must survive real lighting and sides held at any angle.

## Requirements

### Requirement: Camera availability
The scan screen SHALL work out whether a camera can be used before starting one, and SHALL
never crash when there is no camera or it fails; it falls back to typing the colours in.

#### Scenario: Device without a camera
- **WHEN** "Scan with camera" is opened on a device with no camera
- **THEN** no permission is asked, no camera feed or torch is shown, and the screen says so and offers typing the colours in
- **Test:** `CameraGateTest.noCameraNeverAsksAndNeverShowsTheFeed`

#### Scenario: Camera allowed
- **WHEN** a camera exists and access is granted
- **THEN** the live feed is shown
- **Test:** `CameraGateTest.cameraWithAccessIsReady`

#### Scenario: Access refused
- **WHEN** the person refuses camera access
- **THEN** the screen explains how to allow it and offers typing the colours in
- **Test:** `CameraGateTest.refusedAccessSaysSo`

#### Scenario: Camera fails to start
- **WHEN** the camera is busy or fails while starting
- **THEN** the screen falls back to typing the colours in instead of crashing
- **Test:** `CameraGateTest.aFailedCameraFallsBackToTyping`

#### Scenario: Only a front camera
- **WHEN** the device has a front camera but no back camera
- **THEN** the front camera is used
- **Test:** `CameraGateTest.lensPrefersBackThenFront`

### Requirement: Each side locks when it is read steadily
The scanner SHALL lock a side only after the same reading holds for several frames, show a tick,
and ask for the next side.

#### Scenario: Steady frames lock a side
- **WHEN** the same colours are read for enough consecutive frames
- **THEN** the side locks; a shaky reading does not
- **Test:** `SolverTest.faceLocksAfterSteadyFramesOnly`

#### Scenario: Wrong side or unturned cube
- **WHEN** the person shows a side already scanned, or forgets to turn the cube
- **THEN** the side is not accepted
- **Test:** `SolverTest.faceRefusesWrongSideAndUnturnedCube`

#### Scenario: Nothing in front of the camera
- **WHEN** the camera sees a plain dark background
- **THEN** it is not read as a cube side
- **Test:** `SolverTest.blackBackgroundIsNotACube`

### Requirement: Colours are read reliably in any light
The engine SHALL classify sticker colours relative to the cube's own centres and whole-cube
statistics, so tinted or dim light does not change the answer.

#### Scenario: Tinted light
- **WHEN** stickers are read under warm, cool or dim light
- **THEN** every colour family is still recognised
- **Test:** `SolverTest.coloursResolveUnderTintedLight`, `SolverTest.classifierReadsEveryColourFamilyInEveryLight`

#### Scenario: Whole cube without anchors
- **WHEN** whole 2×2, 3×3 and 4×4 cubes are read in every test light, using centre anchors only on the 3×3
- **THEN** every sticker resolves to its true colour
- **Test:** `SolverTest.wholeCubeResolvesInEveryLightWithoutAnchors`

### Requirement: Misread scans are repaired into real cubes
When the colours read cannot form a real cube, the engine SHALL find the closest real cube by
assigning whole pieces and trying every angle each side may have been held at, and offer it as
"Fix it for me".

#### Scenario: Sides held at the wrong angle
- **WHEN** top or bottom sides are scanned rotated
- **THEN** the repair finds the right angle for each side
- **Test:** `SolverTest.repairFindsSidesHeldAtTheWrongAngle`, `SolverTest.rotatedIndexMatchesRotatedColours`, `SolverTest.cleanScansRecoverSidesHeldAtAnyAngle`

#### Scenario: A few stickers misread
- **WHEN** some stickers are misread
- **THEN** the repaired cube is a real cube, and the on-screen colours are corrected to match
- **Test:** `SolverTest.misreadScansStillBecomeRealCubes`, `SolverTest.repairFixesImpossibleColoursOnScreen`

### Requirement: Typing colours in by hand
The app SHALL let the person enter or correct every sticker by hand and check the result with
the same rules as a scan.

#### Scenario: Manual entry is checked
- **WHEN** the person finishes entering colours by hand
- **THEN** the cube goes through the same validation as a scan, with the same messages
- **Test:** `SolverTest.rejectsWrongColourCount` (shared validation); the entry screen itself is **Check: on device** (Compose UI)

### Requirement: Sides can be scanned in any order
The scan SHALL go back to any side that was skipped before finishing, SHALL say "Finish" only when
no other side is left, and SHALL only offer Check colours once all six sides are read. On 2×2 and
4×4 cubes only an exact repeat SHALL count as "not turned", and "Fix it for me" SHALL mend a
3×3 whose centre was painted the wrong colour.

#### Scenario: A skipped side is asked for before finishing
- **WHEN** side 1 is skipped and the other five are read
- **THEN** the scan returns to side 1 instead of finishing, and Finish shows only on the last side
- **Test:** `ScanRulesTest.skippedSideIsScannedBeforeFinishing`, `ScanRulesTest.finishOnlyWhenNothingElseIsLeft`

#### Scenario: Red for orange is a new side on cubes without centres
- **WHEN** a 2×2 side differs from the last one only in red and orange
- **THEN** it is read as a new side, while an exact repeat is still "not turned"
- **Test:** `FixesTest.evenCubesDontMistakeRedForOrangeAsUnturned`

#### Scenario: A mis-painted centre can be fixed
- **WHEN** a 3×3 centre was painted the colour of another centre and "Fix it for me" is tapped
- **THEN** a real cube is found with that centre corrected
- **Test:** `FixesTest.repairFixesAMispaintedCentre`, `FixesTest.repairFixesSwappedCentres`, `FixesTest.repairWorksOnEveryCubeSize`

#### Scenario: Camera and screen changes are safe
- **WHEN** the scan screen closes before the camera is ready, the front camera is used, or Back is pressed while a scan is being read
- **THEN** the camera never opens late, the preview matches the frames read, and the result never lands on another screen
- **Check:** on device (CameraX and navigation)
