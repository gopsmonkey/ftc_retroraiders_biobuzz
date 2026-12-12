---
tags: [ftc, software, field, coordinates, index]
created: 2026-12-11
---
# Field coordinates

Back to [[FTC Home]] · In code: `RobotConfig.java` on branch `v2-turret` ([[Repo and Branches]]) · Rules: [[BIOBUZZ Rules and Scoring]]

**The one note for where things are on the field.** Every OpMode reads these numbers from `RobotConfig.java`. Change them there, not in an OpMode.

## Axes
Seen from the audience, in inches from the **center of the field**:
- **+X = toward the blue wall.** Tiles A, B, C, D, E, F (red wall → blue wall).
- **+Y = away from the audience.** Rows 1, 2, 3, 4, 5, 6.
- **Heading 0 = facing the blue wall.** Counterclockwise is positive: 90 = facing away from the audience, 180 = facing the red wall.

| Tile | A / 1 | B / 2 | C / 3 | D / 4 | E / 5 | F / 6 |
| --- | --- | --- | --- | --- | --- | --- |
| Center | −60 | −36 | −12 | 12 | 36 | 60 |

Example: F2 is (60, −36). The walls are at ±70.5 (FTC Docs measure 141 in inside, not 144).

## Our start
- **Tile F2, front touching the blue wall** (Abi, 2026-12-11). In code: **(61, −36), heading 0**. 61 = wall at 70.5 minus 9.5 in from robot center to its front. The 9.5 is a photo estimate, so measure it (`FRONT_TO_CENTER_IN`).

> [!warning] F2 is not a legal match start
> Tile F2 is the **Blue LOADING ZONE**. Rule **G304.E** says a robot may not start in the LOADING ZONE, and G304.C says it must touch the wall. **F3, one tile up, is legal:** set `START_ROW = 3` in `RobotConfig`. Nothing else changes. F2 is fine for practice.

## Blue HIVE
- Pivot at x = 12.75, y = 0, 43.95 in high.
- The raised CELL's opening is at **(12.75, +15.8)** on the side away from the audience, or **(12.75, −15.8)** on the audience side. Its center is about 59.6 in high.
- The **+15.8 CELL starts up** (Event Field Guide 11.1). Every TIP swaps them. In *Blue Turret TeleOp*, press **B** after a TIP.
- **CELLS open outward, away from the field center.** To shoot into the +15.8 CELL, be in **rows 5–6**. For the −15.8 CELL, be in **rows 1–2**.
- So **from F2 or F3 at match start, the raised CELL faces away from us.** The turret can point at it, but a ball would hit its back.

| From | Turret to the +15.8 CELL | Turret to the −15.8 CELL |
| --- | --- | --- |
| F2, heading 0 | 133° left | 157° left |
| F3, heading 0 | 150° left | 175° right, past the ±170° limit: turn the robot |

These are worked out from the manual's drawings, not measured on a field. As a cross-check, 7759's aim points ([[Top Teams Code Deep Dive]]) come out at (12, −16.5) and (12, 14) in these axes.

## Converting
| To | x | y | heading |
| --- | --- | --- | --- |
| Pedro | our X + 72 | our Y + 72 | same |
| FTC official | −our Y | our X | ours + 90° |

## Robot axes
- **Front = intake side. Left = Expansion Hub side. Right = Control Hub side.** Photos: [[Robot Overview]].
- Drive: forward +, strafe **left** +, turn **counterclockwise** +.
- Pod positions and the Control Hub direction: [[Hardware Config Names]].

## Sources
Competition Manual TU13 (G304, figures 9-9 and 9-10): https://ftc-resources.firstinspires.org/ftc/game/manual · Event Field Guide: https://ftc-resources.firstinspires.org/ftc/field/eventfieldguide · Official axes: https://ftc-docs.firstinspires.org/en/latest/game_specific_resources/field_coordinate_system/field-coordinate-system.html
