---
tags: [ftc, software, audit, v2]
branch: v2-turret
commit: 920f3e5
created: 2026-12-11
---
# V2 code audit (2026-12-11)

Back to [[FTC Home]] · Tasks: [[To-Do]] · Axes and start spot: [[Field Coordinates]] · The robot: [[Robot Overview]]

All 21 Java files from the team's v2 zip were checked against the manual, the CAD picture and eight photos of the real robot. Fixes are on branch **`v2-turret`**, commit `920f3e5`, built on PR #3's `5609301`.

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
1. Upload **all 26 `.java` files** from https://github.com/gopsmonkey/ftc_retroraiders_biobuzz/tree/920f3e5 and overwrite the old ones. How: [[OnBot Java Check]].
2. **`RobotConfig.java` is new, and 15 of the other files use it.** Without it the build fails.
3. `ShooterConfig` has no new settings. Keep your tuned copy if it already matches PR #3.

Changed since the zip: `BioBuzzTeleOp`, `BlueTurretTeleOp`, `DriveAndShooterTeleOp`, `DriverTeleOp`, `DrivetrainModuleTest`, `ExampleAuto`, `MainTeleOp`, `MecanumOdometryRobot`, `PollenAutoNav`, `PulseFeedAuto`, `PurePursuitAuto`, `RightModuleTest`, `ShooterController`, `TurretAimTest`, `TurretAimer`, `TurretPodHeadingTest`, `TurretTeleOp`. New: `RobotConfig`. The zip's `ShooterPIDFTuner` and `ShooterVelocityTuner` were the old versions, so the newer PR #3 ones were kept.

## Check on the robot, in this order
1. **Pods.** *Turret Pod Heading Test*: push the robot forward → Y ticks go up. Push it left → X ticks go up. If not, flip `INVERT_Y_POD` or `INVERT_X_POD`.
2. **Pod offsets.** Same test: press X, then turn the robot one full turn counterclockwise by hand. `from Y pod / X pod` should read about +360 for both. −360 means that pod's offset has the wrong sign.
3. **Launcher direction.** Turret at zero: does the ball leave over the intake (front)? If it leaves over the back, set `LAUNCHER_AT_ZERO_DEG = 180` in `TurretAimer`. The photos don't settle this.
4. **Turret ratio.** *Turret Aim Test*, INIT only: turn the turret exactly one turn by hand, read `Turret raw ticks`, divide by 537.7, and put the result in `TURRET_GEAR_RATIO`.
5. **Aim.** Put the robot at its start spot, run *Blue Turret TeleOp*, hold RT. It should swing left to the angle in [[Field Coordinates]].
6. **Front to center.** Measure it and set `FRONT_TO_CENTER_IN`.

## Hardware problems the code can't fix
- **Shooter motor is labeled 312 rpm** (goBILDA 5203-2402-0019, 19.2:1). That's far too slow to launch unless its gearbox was changed. The code can't tell, because it only sees motor-side ticks.
- **No encoder cable is visible on the shooter motor.** Without one there is no speed control, and the at-speed gate never opens.
- **Not enough ports.** 7 motors plus 2 pods need 9 encoder ports, and the hubs have 8. One pod has to share a drive motor's port. Then put that drive motor's name in `Y_POD_NAME` or `X_POD_NAME` in `RobotConfig`.
- **The turret ratio (1.26) doesn't fit** a [2.75:1 goBILDA turret](https://www.gobilda.com/gear-driven-turret-2-75-1-ratio-105mm-id/). Until check 4 is done, aiming angles are wrong.
- **The turret can turn ±170°** and the shooter wires run straight to it. Check that they reach without snagging.
- The Expansion Hub light is blue in the photos. A photo can't show whether it's blinking ([[Sathwik Handoff]]).

## Not done
- **No single TeleOp aims the turret and shoots.** *Blue Turret TeleOp* only aims; *BioBuzz TeleOp* only shoots. Combining them is the next useful step.
- The turret only aims. Shooter speed doesn't change with distance.

## How it was tested
- `onbot-compile-check.sh`: all 26 files compile on SDK 12.0.0 and 11.2.1. On 9.2.0, everything but the two camera files compiles (that SDK has no color-blob classes).
- `tests/run-tests.sh`: 42 checks pass. The new `RobotMathTest` drives a simulated robot with the real classes: odometry, turret angles, Control Hub direction, `drive`, `strafe`, curves and Pure Pursuit.
- The simulation uses pod positions read from the photos and CAD. It proves the math, not those measurements.
