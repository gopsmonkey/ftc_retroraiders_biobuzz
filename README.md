# RetroRaiders / BioBuzz FTC code

The team uses **OnBot Java** (no Android Studio). Upload every `.java` file with OnBot Java's **Upload Files** button (don't paste), overwrite old copies with the same name, then **Build Everything**. Details and build risks: `obsidian-vault/Software/OnBot Java Check.md`.

| File | What it is |
| --- | --- |
| `ShooterConfig.java` | **Every tuned number.** PIDF, maxV, presets, gate tolerance, intake feed. Edit this, nothing else. |
| `RobotConfig.java` | **Where things are:** field axes, start tile, HIVE, odometry pods, Control Hub direction, drive motor names. Most files need it. |
| `ShooterController.java` | Shared shooter + intake logic: PIDF in init, 80% cap, at-speed gate, feed control, battery-scaled F. |
| `BioBuzzTeleOp.java` | Match TeleOp ("Match" group): drive, presets, gated feed, flower servos, live trim, rumble. |
| `ShooterMaxVelocityTest.java` | Step 1: measures maxV and intake ticks/s, prints starting PIDF. |
| `ShooterPIDFTuner.java` | Step 2: live PIDF tuning under ball load, gated feed, CSV logging (B). |
| `ShooterVelocityTuner.java` | Drive + shooter velocity + intake power sweep, now gated with precision drive. |
| `PreloadShootLeaveAuto.java` | Simple AUTO: shoot the 4 preloads, then LEAVE. Tune the `TUNE` numbers first. |
| `PulseFeedAuto.java` | AUTO: spin up, then feed in short pulses. Needs the intake encoder. |
| `ShooterLogger.java` | CSV logs to `/sdcard/FIRST/shooter_logs/` (`adb pull /sdcard/FIRST/shooter_logs`). |
| `TurretAimer.java` | Turns the turret to face a field position. Shared by every turret OpMode. |
| `BlueTurretTeleOp.java` | Drive + turret aiming for the blue alliance. Aims only: it does not run the shooter or the intake. |
| `TurretTeleOp.java` | Simpler version: always aims at the blue cell that starts up, with no button to switch cells. |
| `TurretAimTest.java`, `TurretPodHeadingTest.java` | Turret and odometry checks. Run these before trusting the aiming. |
| `MecanumOdometryRobot.java` | Odometry driving library: `drive`, `strafe`, `turnTo`, `followPath`, `driveBezier`. |
| `ExampleAuto.java`, `PurePursuitAuto.java` | Path-following examples. They need open floor, so don't start them from the match spot. |
| `MainTeleOp.java`, `DriverTeleOp.java`, `DriveAndShooterTeleOp.java` | Older TeleOps. Use BioBuzz TeleOp for matches. |
| `DrivetrainModuleTest.java`, `RightModuleTest.java`, `ShooterVelocityTest.java` | Single-part tests. |
| `PollenAutoNav.java`, `ColorSamplerOpMode.java` | Camera OpModes. No camera was visible on the v2 robot. |

## Field coordinates (`RobotConfig`)
Inches from the field center. +X points at the **blue wall** (tiles A to F), +Y points **away from the audience** (rows 1 to 6). Heading 0 faces the blue wall and counterclockwise is positive. Tile centers are at -60, -36, -12, 12, 36, 60.

- The code starts at **D1**: `(12, -61)`, heading 90, **back** touching the audience wall, facing up the field.
- Column D sits on the blue HIVE's X (D center 12 in, blue cell 12.75 in), so the hive is almost straight ahead and the turret starts near zero. D1 is clear of both LOADING ZONES (G304.E) and touches the perimeter (G304.C).
- Change the spot with `START_COLUMN` / `START_ROW` in `RobotConfig`. `PreloadShootLeaveAuto` leaves **forward** (`LEAVE_POWER = +0.4`) because the back is on the wall; flip the sign if the start spot turns around.
- The HIVE cells open outward. At match start the raised blue cell opens **away** from the audience, so from row 1 you cannot shoot into it until the HIVE tips. Blue Turret TeleOp says so on telemetry ("This cell opens AWAY from you").

## v2 checks on the robot, before trusting the turret
1. Run **Turret Pod Heading Test**. Push the robot forward: the Y ticks must go up. Push it left: the X ticks must go up. (The Y pod is plugged into the LF motor's encoder port and the X pod into LB's. If that changes, edit `Y_POD` / `X_POD` in `RobotConfig`.) If not, flip `INVERT_Y_POD` / `INVERT_X_POD`.
2. Still in that test, press X (turret tracking off), then turn the robot exactly one full turn counterclockwise by hand. The `from Y pod / X pod` line should read about +360 for both. If one reads about -360, that pod's offset has the wrong sign in `RobotConfig`.
3. With the turret at zero, check that the launcher points out of the robot's front (the intake side). If it points out the back, set `LAUNCHER_AT_ZERO_DEG = 180` in `TurretAimer`.
4. Run **Turret Aim Test** and turn the turret by hand during INIT. Use the raw ticks for one turn to set `TURRET_GEAR_RATIO`.
5. Measure from the robot's center to its front-most part and set `FRONT_TO_CENTER_IN`.

## Tuning order (after the mechanical fixes)
1. Fresh battery. Run **Shooter MaxV Test**, hold A. Copy `MAX_VELOCITY`, `SHOOTER_F/P/I` into `ShooterConfig`. Hold B to check the intake encoder.
2. Run **Shooter PIDF Tuner**. Feed balls at match pace (RT). Raise P until the dip recovers fastest without ringing. Copy the final P/I/D/F into `ShooterConfig`.
3. Calibrate `PRESET_CLOSE/MID/FAR` at taped floor spots (all ≤ 80% of maxV).
4. **Power-cycle the hub**, run **BioBuzz TeleOp**, and check init telemetry says `PIDF on hub: OK`.

PIDF set in a tuner is lost on power cycle. Only `ShooterConfig` sticks.

## BioBuzz TeleOp controls
| Input | Action |
| --- | --- |
| gamepad1 left stick / right stick | Drive + strafe / turn |
| hold LT | Run the intake backwards |
| hold RB | Collect: intake forward, ignoring the flywheel (no at-speed gate) |
| A / X | Spin up at preset / stop shooter |
| d-pad left / up / right | CLOSE / MID / FAR preset |
| hold RT | Intake runs only while the flywheel is at speed; otherwise `intakeMotor` is braked (press A first). `FEED_ONLY_AT_SPEED = false` in `ShooterConfig` restores collecting with the shooter off. |
| hold RB + RT | Feed even if not at speed (override) |
| tap LB | Pull the intake back a little, once (clears pollen off the flywheel) |
| tap B | On/off: shooter reverse at 900 ticks/s and intake collect (A or X also ends it) |
| Y | Flower intake down / up (if `flowerServo1/2` are in the config) |
| gamepad2 d-pad up / down, X | Speed trim ±25 on every preset / reset trim |
| Rumble | 1 blip = shooter at speed; long buzz = intake looks full (needs `INTAKE_FULL_CURRENT_AMPS`) |
