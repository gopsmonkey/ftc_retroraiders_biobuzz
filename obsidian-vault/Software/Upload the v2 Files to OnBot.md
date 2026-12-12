---
tags: [ftc, software, onbot-java, upload, v2]
source: Abraar's upload instructions, 2026-12-11
branch: v2-turret
created: 2026-12-11
---
# Upload the v2 files to OnBot Java

Back to [[FTC Home]] · What the code does: [[V2 Code Audit]] · Build risks: [[OnBot Java Check]] · Start spot: [[Field Coordinates]]

The 26 files that make up the v2 robot code, as Abraar listed them. Get them from the repo, branch **`v2-turret`**: https://github.com/gopsmonkey/ftc_retroraiders_biobuzz/tree/v2-turret

> [!quote] Abraar's instructions, as given
> Upload all 26 files together, overwrite the old ones, then press Build Everything.
>
> You can leave out 17 and 26, since I saw no camera on the robot. If you do, delete any old copies of them from OnBot Java too, because one broken old file stops the whole build.

## The 26 files

**Shared files** (the others depend on these)
1. `RobotConfig.java` (new)
2. `ShooterConfig.java` (if you tuned yours on the robot, keep your copy)
3. `ShooterController.java`
4. `ShooterLogger.java`
5. `TurretAimer.java`
6. `MecanumOdometryRobot.java`

**TeleOps**

7. `BioBuzzTeleOp.java` (shooting and intake)
8. `BlueTurretTeleOp.java` (turret aiming)
9. `TurretTeleOp.java`
10. `MainTeleOp.java`
11. `DriverTeleOp.java`
12. `DriveAndShooterTeleOp.java`

**Autos**

13. `PreloadShootLeaveAuto.java`
14. `PulseFeedAuto.java`
15. `PurePursuitAuto.java`
16. `ExampleAuto.java`
17. `PollenAutoNav.java` (needs a camera)

**Tests and tuners**

18. `TurretAimTest.java` (use this to measure the turret ratio)
19. `TurretPodHeadingTest.java` (use this to check the pods)
20. `ShooterMaxVelocityTest.java`
21. `ShooterPIDFTuner.java`
22. `ShooterVelocityTuner.java`
23. `ShooterVelocityTest.java`
24. `DrivetrainModuleTest.java`
25. `RightModuleTest.java`
26. `ColorSamplerOpMode.java` (needs a camera)

## How to upload
1. Use OnBot Java's **Upload Files** button, not copy-paste. Pasting can mangle indentation.
2. Overwrite old copies with the same name. Never keep two files with the same class name, or the build fails with "duplicate class".
3. Don't upload `README.md`.
4. Press **Build Everything** and wait for "Build succeeded".
5. If the build fails, read the **file name** in the error. It is usually a leftover old file, not one of these 26 ([[OnBot Java Check]]).

## Checked before you upload (Prajin, 2026-12-11)
- **All 26 files compile** against the real FTC SDK at Java 8 on SDK 12.0.0, 0 errors, and 63 of 63 laptop tests pass ([[V2 Code Audit]]).
- Files 17 and 26 (the camera ones) compile too, but nothing else references them, so leaving them out is safe. The robot has no camera ([[Robot Overview]]).
- `ShooterConfig` is unchanged from what v1 ran, so the intake brake, back-off and 600 ticks/s feed from [[PR 3 - Intake Brake and One-Ball Feed]] are all still in. Keep your tuned copy if you changed numbers on the robot.

> [!warning] Upload 1 and 8 together
> `BlueTurretTeleOp` (8) reads `START_COLUMN`, which only exists in the new `RobotConfig` (1). The new TeleOp with an old config gives `cannot find symbol`, which has broken this build twice. If unsure, upload all 26 from one commit.

> [!warning] `v2-turret` still has the illegal F2 start
> Branch `v2-turret` starts the robot on tile **F2, the Blue LOADING ZONE**, which rule **G304.E** forbids. The fix (tile **D1**) is in [PR #4](https://github.com/gopsmonkey/ftc_retroraiders_biobuzz/pull/4) and is not merged yet.
> - For a match: merge PR #4 first, or upload from branch **`start-d1`** instead, which is the same 26 files plus the D1 fix.
> - PR #4 also flips `LEAVE_POWER` to **+0.4** in `PreloadShootLeaveAuto` (13). Without it the AUTO reverses into the wall from D1.

## After it builds
Run the robot checks before trusting the turret, then tune the shooter: both lists are in [[V2 Code Audit]]. Controls for *BioBuzz TeleOp* are in the repo `README.md` on the branch, and the match-day routine is in [[Pre-Match Checklist]].
