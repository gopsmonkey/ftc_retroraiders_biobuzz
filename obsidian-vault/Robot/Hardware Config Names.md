---
tags: [ftc, robot, hardware]
updated: 2026-12-11
---
# Hardware config names

Back to [[FTC Home]] · What the robot is built from: [[Robot Overview]]

The Robot Configuration on the Driver Station must use exactly these names (from `ShooterConfig.java` and `RobotConfig.java`).

| Name | Device | Direction | Mode | Notes |
| --- | --- | --- | --- | --- |
| `shooterMotor` | Flywheel, 6000 rpm Yellow Jacket (28 CPR). Its label still says 312 rpm; the gearbox was swapped | FORWARD | RUN_USING_ENCODER, FLOAT | Encoder required. Launch velocity **−1375** (`SHOOTER_SIGN = -1`, PR #3) |
| `intakeMotor` | **One motor, all rollers chained** (big intake + the two mini wheels under the flywheel) | FORWARD | RUN_USING_ENCODER (encoder added 2026-11-20) | BRAKE |
| `turret` | Turret motor (v2) | FORWARD | RUN_TO_POSITION | BRAKE. Zero is wherever it points at INIT |
| `lfMotor` | Drive, left front | REVERSE | RUN_WITHOUT_ENCODER | BRAKE |
| `lbMotor` | Drive, left back | REVERSE | RUN_WITHOUT_ENCODER | BRAKE |
| `rfMotor` | Drive, right front | FORWARD | RUN_WITHOUT_ENCODER | BRAKE |
| `rbMotor` | Drive, right back | FORWARD | RUN_WITHOUT_ENCODER | BRAKE |
| `flowerServo1`, `flowerServo2` | Not seen on v2. Flower intake drop/lift (in `MainTeleOp`, and in `BioBuzz TeleOp` via Y; optional there) | servo 2 REVERSED | Servo | Up 0.0 / down 0.5 are guesses, measure |
| `viperMotor` | Not seen on v2. goBILDA 4-stage viper slide (older `DriverTeleOp`) | – | DC motor | Presets LOW 0 / MID 900 / HIGH 2100 / max 2200 are placeholders |
| no name of their own | goBILDA 4-bar odometry pods: `y_pod` (forward), `x_pod` (strafe) | `INVERT_Y_POD`, `INVERT_X_POD` | encoder | See below |
| `imu` | Control Hub's built-in IMU | logo RIGHT, USB UP | – | Already in the default config |

- **Drive names:** the v2 code accepts `lfMotor` `lbMotor` `rfMotor` `rbMotor` **or** `LF` `LB` `RF` `RB`, because the team's files used both. The rest must match exactly.
- **Pod positions on v2** (`RobotConfig`): `y_pod` is **3.91 in right** of center (`Y_POD_LEFT_OFFSET_IN = -3.91`); `x_pod` is **3.31 in ahead** of center (`X_POD_FORWARD_OFFSET_IN = 3.31`). Sides come from the photos, distances from the CAD. Both pods: 2000 counts/rev, 32 mm wheel, 0.0019789 in per count.
- **Pod ports:** Y pod in the **LF** motor's encoder port, X pod in **LB**'s. The code reads them through those motors' names (`Y_POD`, `X_POD` in `RobotConfig`), so those motors must stay in RUN_WITHOUT_ENCODER.
- On v1, all 4 drive motors were on the **Expansion Hub**. If they aren't detected, see the blinking-blue section of [[Sathwik Handoff]].
- If the Driver Station config literally uses names like "RB motor", change the name constants at the top of each file.

- **Encoder cable added to `intakeMotor` (2026-11-20).** `INTAKE_HAS_ENCODER = true` on branch `intake-gate-at-speed` (PR #3), which keeps `intakeMotor` braked until the flywheel is at launch speed (-1375).
- Open question: is there a feeder motor or servo gate outside the repo? The handoff lists none; the flower servos only drop and lift the intake.
