---
tags: [ftc, software, auto]
file: CompAuto.java
branch: comp-auto
created: 2026-12-12
---
# Comp Auto

Back to [[FTC Home]] · Field axes: [[Field Coordinates]] · Points: [[BIOBUZZ Rules and Scoring]]

The team asked Claude for this AUTO on competition day (Abi, 2026-12-12). It doesn't use the turret. On the Driver Station: **Comp Auto** (group Match). It preselects *BioBuzz TeleOp*.

File: https://raw.githubusercontent.com/gopsmonkey/ftc_retroraiders_biobuzz/60e1ef3145b301c0139328c0edfbed38248c2dcc/CompAuto.java
It needs `RobotConfig`, `ShooterConfig` and `ShooterController` from `v2-turret` or newer.

**Status: compiles and passes a simulated 30 s AUTO in 10 situations. Not run on the robot yet.**

## Where to start
| Alliance | Tile | Back touches | Launcher faces |
| --- | --- | --- | --- |
| **Blue** | **D6** | Far wall | The HIVE (toward the audience) |
| **Red** | **C1** | Audience wall | The HIVE (away from the audience) |

**Not D1.** The raised cell opens away from D1, so preloads can't go in from there. The red field is the blue field turned half way round, so the same program works for both.

## What it does
1. Drives 12 in off the wall (LEAVE, 3 points) while the flywheel spins up.
2. Feeds the 4 preloads through the same gate as RT in TeleOp. The raised cell already holds 3 NECTAR, so 3 balls in should TIP it (20 points).
3. Stops. With the PARK plan it drives on to our LOADING ZONE (5 points).

## Buttons during INIT (gamepad1)
| Button | Changes |
| --- | --- |
| d-pad left / right | Plan: SHOOT + LEAVE (default), SHOOT + LEAVE + PARK, LEAVE ONLY |
| d-pad up / down | Shooting spot, inches from the wall to the robot's back |
| Bumpers | Shooter speed, ±25 |
| Y / A | Wait before moving, ±1 s (lets the partner go first) |

The numbers stay until the robot is powered off or the code is rebuilt. **Write the final numbers into the top of `CompAuto.java`.**

## Set it up
1. In TeleOp, line the robot up straight in front of the raised cell and find a spot where shots go in.
2. Measure from the wall to the **back** of the robot. That's the shooting spot (0 to 26 in). Note the preset's speed.
3. Enter both during INIT, run it, adjust.
4. Use PARK only after it has worked on a practice field, and only if the partner stays out of columns E and F.

## If something is wrong
- **"PODS ARE NOT COUNTING"**: it still runs, by time. Distances are rougher. Check the LF and LB encoder ports.
- **Never at speed**: it shoots anyway after 3 s.
- **Anything else**: choose LEAVE ONLY.
