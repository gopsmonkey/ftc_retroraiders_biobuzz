---
tags: [ftc, robot, hardware, cad, index]
updated: 2026-12-11
---
# Robot overview (how our bot is built)

Back to [[FTC Home]] · Names in the config: [[Hardware Config Names]] · Source for most of this: [[Sathwik Handoff]]

**The one note for what our robot physically has and doesn't have.** Check it before writing or running any code. If something here is wrong, fix it here first.

**This is v2, from eight photos and the CAD picture taken 2026-12-11.** Where the CAD and the real robot differ, the real robot is right. "Not seen" means it isn't visible in the photos; the team should confirm.

## What it does NOT have (read before running anything)
| Not on the robot | So… |
| --- | --- |
| **No camera** (none seen on v2 either) | No vision, no AprilTags, no color-blob tracking. `PollenAutoNav` and `ColorSamplerOpMode` can't run on this robot ([[Open Questions]] #14). |
| **Our own AUTO isn't finished** | The team writes its AUTO itself. Claude must not add AUTO or path-following code. In the repo: Shresht's [[Preload Shoot + Leave Auto]], the team's `PulseFeedAuto`, and two path examples. Pedro Pathing is on hold: [[Pedro Pathing Plan]]. |
| **No flower servos and no viper slide seen on v2** | The code treats both as optional. |
| No hood adjuster | Distance is set by preset speed and taped spots. |
| No separate feeder motor or gate servo | The intake motor also pushes balls into the flywheel, so the at-speed gate pauses the intake. |
| No ball-count sensor | Driver must not hold more than 4 balls (G407). The intake-current warning can help once `INTAKE_FULL_CURRENT_AMPS` is set. |
| Only one flywheel motor | Top teams use two ([[Top Teams Shooter Reference]]); on [[Post-Competition Redesigns]]. |

## What it has
**Front = the intake side.** Left and right are as seen from behind the robot, looking forward.

| Subsystem | Build | Code |
| --- | --- | --- |
| Control | **Control Hub on the RIGHT side plate**, logo facing out, USB ports up. **Expansion Hub on the LEFT side plate**, logo facing out. The wiring meets at the back. | `RobotConfig.imuParameters()` |
| Drivetrain | Mecanum, 4 motors in two chained side modules | [[Hardware Config Names]] |
| Odometry | Two goBILDA 4-bar pods. `y_pod` (forward) is inside the right plate; `x_pod` (sideways) is on the left, ahead of the front drive motors. | `RobotConfig`, `MecanumOdometryRobot` |
| **Turret (new)** | goBILDA 105 mm gear-driven turret on the top plate, behind the intake. The small drive gear is on the right. Zero = launcher pointing straight forward. | `turret`, `TurretAimer` |
| Launcher | One flywheel on the turret, inside a printed cup. 6000 rpm motor with encoder (the label says 312 rpm, but the gearbox was swapped). | `shooterMotor`, at-speed gate ([[PR 3 - Intake Brake and One-Ball Feed]]) |
| Intake | Full-width roller across the front, then two shafts of small wheels up to the turret. One motor drives it all by chain. | `intakeMotor`, with encoder |
| Sensors | Encoders only. Battery voltage via the hubs. | — |

**What "reinforced" means on v2:** the flywheel is now held on both sides (bearing on the side away from the motor), a metal standoff ties the two flywheel plates together at the top, and the wheel has two steel discs. That targets the bending listed below.

**Real robot vs CAD:** the CAD's arm with the flat pink plate above the intake isn't on the real robot, and the CAD shows no hubs or wiring.

Budget: 7 of 8 motors (4 drive + shooter + intake + turret). Both odometry pods use drive motor encoder ports: [[Hardware Config Names]]. Size: 18 in cube at the start, 18 × 24 × 29 in extended ([[BIOBUZZ Rules and Scoring]]).

### Photos (2026-12-11)
![[v2-right-side-control-hub-2026-12-11.jpg]]
*Right side. Control Hub: logo out, USB up. Front is to the right.*

![[v2-left-side-expansion-hub-2026-12-11.jpg]]
*Left side. Expansion Hub. Front is to the left.*

![[v2-back-wiring-2026-12-11.jpg]]
*Back: wiring, turret and flywheel. The turret drive gear is on the right.*

![[v2-intake-and-odometry-pods-2026-12-11.jpg]]
*From the front, looking in. Odometry pods at the bottom: `y_pod` on the left of the picture (robot's right), `x_pod` on the right (robot's left).*

![[v2-shooter-top-2026-12-11.jpg]]
*Flywheel from above, with the new top standoff, the far-side plate and the steel discs.*

![[v2-cad-2026-12-11.jpg]]
*CAD. Front is to the left.*

## Known mechanical problems (v1 shooter, before the rebuild)
Not re-tested on v2 yet.

From the 240 fps video ([[Shooter Video Evidence]]):
- The flywheel mount bends 1.5–3 mm on every shot.
- The ball stalls 54–83 ms before the wheel grabs it.
- The hood squeeze isn't locked.

From the 30 fps video ([[Second Video Analysis (30 fps)]]):
- The ball waits 0.5–0.67 s in the purple ring before the wheel grabs it (0.9–1.1 s after a hand adjustment).
- The flywheel is mounted straight on the motor shaft, with no bearing on the far side. The motor moves ~2 mm per shot.
- Exit speed is steady (±5%). The launch direction varies by ~14°.

Fixes: [[Shooter Fix List - Night Before Competition]], [[Small Fixes Without Reprinting]].

## CAD
- **Fusion 360**, project **"Admin Project"** (Sathwik's account).
- v1 chassis: 14-hole U-channel sides, 10-hole back. Mecanum wheels aligned to the 3rd/last hole, spacers, low guard channel.
- Printed parts: flywheel motor bracket, hood (PLA/PETG layer lines on the ball path; tape or polycarbonate strip recommended).
- Belt/pulley rules and the worked example: [[Sathwik Handoff]], "Belts instead of chains".
- Top view of **v1** (from the 30 fps video):

![[robot-top-view-2026-11-20.jpg]]
*Left to right: backstop board, flywheel (yellow motor, black wheel on the motor shaft), purple ring hood, orange star transfer wheels, clear roller intake. Brown 3D-printed truss side frames.*
- Still to add: flywheel diameter and gear/belt ratios. Paste images into `Robot/attachments/`.
