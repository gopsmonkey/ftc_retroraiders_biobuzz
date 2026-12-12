---
tags: [ftc, software, audit, v2]
branch: v2-turret
commit: 1df0671
created: 2026-12-11
---
# V2 code audit (2026-12-11)

Back to [[FTC Home]] · Tasks: [[To-Do]] · Axes and start spot: [[Field Coordinates]] · The robot: [[Robot Overview]]

All 21 Java files from the team's v2 zip were checked against the manual, the CAD picture and eight photos of the real robot. Fixes are on branch **`v2-turret`**, commit `1df0671`, built on PR #3's `5609301`.

**Status: compiles, and all laptop tests pass. Nothing here has run on the robot yet.**

## Bugs that were fixed
| Where | What was wrong | What it would do |
| --- | --- | --- |
| `PurePursuitAuto` | Imported an `AngleUnit` class that doesn't exist | **Breaks the whole OnBot build**, so no OpModes at all. Replace or delete the old file. |
| `PurePursuitAuto` | Wrong side reversed, wrong wheel signs and ticks per inch, could aim back at the path's start | Drives the wrong way |
| `TurretTeleOp`, `TurretAimTest` | HIVE set to (72, 0), start set to (0, 0) | Aimed at the blue wall, not the HIVE |
| `TurretTeleOp`, `MecanumOdometryRobot`, `PurePursuitAuto` | Control Hub set as logo UP. It's really logo RIGHT, USB UP | Heading is unusable |
| `BlueTurretTeleOp`, `TurretPodHeadingTest` | Both pod offsets had the wrong sign | Position drifted up to 21 in during a short simulated drive |
| `MecanumOdometryRobot` | Old robot's pod offsets. After a pose reset or a curve it turned back to the old heading. Curves across 180° went the long way round | Wrong position, surprise turns |
| `BlueTurretTeleOp` | Started at F3 facing the field (180°) | Didn't match our start ([[Field Coordinates]]) |
| `TurretAimer` | Said AIMED while stuck at its ±170° limit | Shoots at nothing |
| `MainTeleOp` | Flywheel at **+2000**. Launch is negative | Spins backwards |
| `MainTeleOp` | Moved servos during INIT | Breaks G403 |
| `PreloadShootLeaveAuto` | Left the wall by driving **forward** | Drives into the blue wall. It now backs away. |
| `ShooterController` | Feed pulse asked for during an LB pull-back was dropped | One ball not fed in *Pulse Feed Auto* |
| `MainTeleOp`, `DriverTeleOp` | Crashed if the flower servos or viper weren't in the config | OpMode won't start |

Start, HIVE, pods, Control Hub direction and drive names now live in one new file, **`RobotConfig.java`**. Before, each OpMode had its own copy, and they disagreed.

## Loading it into OnBot Java
1. Upload **all 26 `.java` files** from https://github.com/gopsmonkey/ftc_retroraiders_biobuzz/tree/1df0671 and overwrite the old ones. How: [[OnBot Java Check]].
2. **`RobotConfig.java` is new, and 15 of the other files use it.** Without it the build fails.
3. `ShooterConfig` has no new settings. Keep your tuned copy if it already matches PR #3.

Changed since the zip: `BioBuzzTeleOp`, `BlueTurretTeleOp`, `DriveAndShooterTeleOp`, `DriverTeleOp`, `DrivetrainModuleTest`, `ExampleAuto`, `MainTeleOp`, `MecanumOdometryRobot`, `PollenAutoNav`, `PulseFeedAuto`, `PurePursuitAuto`, `RightModuleTest`, `ShooterController`, `TurretAimTest`, `TurretAimer`, `TurretPodHeadingTest`, `TurretTeleOp`. New: `RobotConfig`. The zip's `ShooterPIDFTuner` and `ShooterVelocityTuner` were the old versions, so the newer PR #3 ones were kept.

## Check on the robot, in this order
1. **Load the new code.** The pod ports are already set in `RobotConfig`: Y pod on LF, X pod on LB. `y_pod` and `x_pod` are no longer needed in the robot configuration.
2. **Pods.** *Turret Pod Heading Test*: push the robot forward → Y ticks go up. Push it left → X ticks go up. If not, flip `INVERT_Y_POD` or `INVERT_X_POD`.
3. **Pod offsets.** Same test: press X, then turn the robot one full turn counterclockwise by hand. `from Y pod / X pod` should read about +360 for both. −360 means that pod's offset has the wrong sign.
4. **Turret ratio.** See the next section.
5. **Aim.** Put the robot at its start spot, run *Blue Turret TeleOp*, hold RT. It should swing left to the angle in [[Field Coordinates]].
6. **Front to center.** Measure it and set `FRONT_TO_CENTER_IN`.

## How to fix the turret ratio
The code needs one number: how many encoder ticks the turret motor counts in **one full turn of the turret**. It assumes 677 (537.7 × 1.26). No goBILDA motor gives 677 on a 2.75:1 turret, so something is off.

> [!warning] Don't hold RT or press Start on *Turret Aim Test* until this is done
> If the real number is below 677, the turret turns **further** than commanded. The ±170° limit then doesn't protect the shooter wires.

**Measure it:**
1. Put one piece of tape across the turret ring and the plate, then cut it at the gap. That's the mark.
2. Turn the launcher by hand to point straight **back**. Mark that spot too.
3. Press **INIT** on *Turret Aim Test*. **Don't press Start.** `Turret raw ticks` should read about 0.
4. Turn the turret by hand one full turn, **through the front**, until it points straight back at the same mark. Going back → front → back keeps the wires from wrapping more than half a turn. It will feel stiff. If it won't move, don't force it; use the backup below.
5. Write down `Turret raw ticks`, ignoring a minus sign. Do it 3 times and average.
6. In `TurretAimer`: **`TURRET_GEAR_RATIO` = that number ÷ 537.7**. Build.

**What you should get** (2.75:1 turret, goBILDA 5203 motor):

| Turret motor's gearbox | Ticks per motor turn | Ticks per turret turn | `TURRET_GEAR_RATIO` |
| --- | --- | --- | --- |
| 1150 rpm (5.2:1) | 145.1 | 399 | 0.742 |
| 435 rpm (13.7:1) | 384.5 | 1057 | 1.967 |
| 312 rpm (19.2:1) | 537.7 | 1479 | 2.75 |

If your number is within a few ticks of a row, use that row's exact ratio. If it's close to none of them, trust your measurement. Don't go by the motor's label: gearboxes on this robot have been swapped.

**Check it:** launcher straight forward, then run *Turret Pod Heading Test*. Press Start, then the **right bumper 6 times** (6 × 15 = 90°). The launcher should point exactly **left**.
- Points **right** instead → set `TURRET_DIRECTION = -1` in `TurretAimer`.
- Wrong angle → new ratio = current ratio × 90 ÷ the angle it really turned.

**Backup if it won't turn by hand:** do only the check above, but press the right bumper **2 times** (30°) and measure the angle. New ratio = current ratio × 30 ÷ measured angle. Build, then repeat with 6 presses.

Motor specs: [312 rpm](https://www.gobilda.com/5203-series-yellow-jacket-planetary-gear-motor-19-2-1-ratio-24mm-length-8mm-rex-shaft-312-rpm-3-3-5v-encoder/), [435 rpm](https://www.gobilda.com/5203-series-yellow-jacket-planetary-gear-motor-13-7-1-ratio-24mm-length-8mm-rex-shaft-435-rpm-3-3-5v-encoder/), [1150 rpm](https://www.gobilda.com/5203-series-yellow-jacket-planetary-gear-motor-5-2-1-ratio-24mm-length-8mm-rex-shaft-1150-rpm-3-3-5v-encoder/)

## Hardware answers (Abi, 2026-12-11)
- **Shooter motor: 6000 rpm.** The gearbox was swapped, so its 312 rpm label is out of date. This matches `ShooterConfig` (28 ticks per turn, presets 1300–1600).
- **The shooter motor has an encoder.** It just isn't visible in the photos.
- **Both pods use drive motor encoder ports:** Y pod on **LF**, X pod on **LB**. Drive motors don't need their own encoder cables; the code runs them without encoders. Tested in simulation with this wiring.
- **The launcher points over the intake when the turret is at zero**, so `LAUNCHER_AT_ZERO_DEG = 0` is right.

## Hardware still to check
- **Turret wires:** the turret can turn ±170° and the shooter wires run straight to it. Check that they reach without snagging.
- The Expansion Hub light is blue in the photos. A photo can't show whether it's blinking ([[Sathwik Handoff]]).

## Changed after the audit: the start spot (PR #4, `ce05a76`)
The audit left `START_ROW = 2` (tile F2) in the code with a warning in the README. The team chose **tile D1** instead, so it is now fixed in code, on branch `start-d1` → [PR #4](https://github.com/gopsmonkey/ftc_retroraiders_biobuzz/pull/4) into `v2-turret`.

| File | Change |
| --- | --- |
| `RobotConfig` | `START_COLUMN 'D'` + `START_ROW 1`; `START_X` from `tileX`, `START_Y` from the wall minus the new `BACK_TO_CENTER_IN`; `START_HEADING_DEG 90` |
| `PreloadShootLeaveAuto` | `LEAVE_POWER` −0.4 → **+0.4**. The back is on the wall now, so backward would reverse into it. |
| `BlueTurretTeleOp` | Start-tile telemetry reads the column and heading instead of a hardcoded `F%d` |
| `RobotMathTest` | The three F2-hardcoded checks now read `START_COLUMN` / `START_ROW` / `START_HEADING_DEG`, so the next start change won't turn the suite red |

Why D1: column D sits on the blue HIVE's X, so the turret starts **0.6° off zero**. Legality and the numbers: [[Field Coordinates]].

> [!warning] Paste `RobotConfig` and `BlueTurretTeleOp` together
> `BlueTurretTeleOp` now reads `START_COLUMN`, which only exists in the new `RobotConfig`. The new TeleOp with the old config is the same `cannot find symbol` build failure that hit the team twice.

## Not done
- **No single TeleOp aims the turret and shoots.** *Blue Turret TeleOp* only aims; *BioBuzz TeleOp* only shoots. Combining them is the next useful step.
- The turret only aims. Shooter speed doesn't change with distance.

## How it was tested
- `onbot-compile-check.sh`: all 26 files compile on SDK 12.0.0 and 11.2.1. On 9.2.0, everything but the two camera files compiles (that SDK has no color-blob classes).
- `tests/run-tests.sh`: 63 checks pass (the math tests run twice, once for each set of drive motor names). The new `RobotMathTest` drives a simulated robot with the real classes: odometry, turret angles, Control Hub direction, `drive`, `strafe`, curves and Pure Pursuit.
- The simulation uses pod positions read from the photos and CAD. It proves the math, not those measurements.
- **Re-checked independently on 2026-12-11 (Prajin's session) with the D1 change applied:** all 26 files compile on SDK 12.0.0, and `run-tests.sh` gives 63 passes, 0 failures, across all four suites.

> [!tip] Phantom camera-file errors = a stale cache
> Running `onbot-compile-check.sh` with a temp dir left over from an earlier session reported `android.util.Size` and `ColorBlobLocatorProcessor` errors in the two camera files on SDK 12.0.0. They are **not real**: a clean `TMPDIR` compiles all 26 with 0 errors. If those errors appear, delete the cached dir (`$TMPDIR/onbot-check`) and run again.
