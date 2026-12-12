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
- **Tile D1, back touching the audience wall, facing up the field** (team, 2026-12-11; PR #4). In code: **(12, −61), heading 90**. Set by `START_COLUMN = 'D'` and `START_ROW = 1` in `RobotConfig`.
- −61 = the audience wall at −70.5 plus 9.5 in from robot center to its back. The 9.5 is a photo estimate copied from the front, so **measure `BACK_TO_CENTER_IN`**.
- **Why column D:** its center X is 12 in and the blue CELL is at 12.75 in, so the HIVE is 89.4° away while the robot faces 90°. The turret starts **0.6° off zero**, so no big swing before the first shot.
- Legal: D1 is clear of both LOADING ZONES (**G304.E**), tile D sits fully on the blue half (x 0…24), and the back edge lands exactly on the perimeter (**G304.C**). Still check no FLOWER occupies D1 on the real field (**G304.D**).

> [!warning] It was F2 before, which was illegal
> The first v2 code shipped `START_ROW = 2` = tile **F2**, the Blue LOADING ZONE, which **G304.E** forbids. Fixed in PR #4. If anyone sets the start back to column F, remember `PreloadShootLeaveAuto` leaves **away from whichever wall the robot touches**: `LEAVE_POWER` is **+0.4** now (forward, off the audience wall) and was −0.4.

## Blue HIVE
- Pivot at x = 12.75, y = 0, 43.95 in high.
- The raised CELL's opening is at **(12.75, +15.8)** on the side away from the audience, or **(12.75, −15.8)** on the audience side. Its center is about 59.6 in high.
- The **+15.8 CELL starts up** (Event Field Guide 11.1). Every TIP swaps them. In *Blue Turret TeleOp*, press **B** after a TIP.
- **CELLS open outward, away from the field center.** To shoot into the +15.8 CELL, be in **rows 5–6**. For the −15.8 CELL, be in **rows 1–2**.
- So **from any row 1–2 or row 3 spot at match start, including D1, the raised CELL faces away from us.** The turret can point at it, but a ball would hit its back. Drive to rows 5–6 to score in it, or wait for a TIP to bring the −15.8 CELL up, which D1 *can* reach. *Blue Turret TeleOp* says "This cell opens AWAY from you" on telemetry.

| From | Turret to the +15.8 CELL | Turret to the −15.8 CELL |
| --- | --- | --- |
| **D1, heading 90 (ours)** | **0.6° right** | **1.0° right** |
| F2, heading 0 | 133° left | 157° left |
| F3, heading 0 | 150° left | 175° right, past the ±170° limit: turn the robot |

From D1 both CELLS sit almost straight ahead, because column D lines up with the HIVE. `RobotMathTest` checks the 0.6° figure against the real classes.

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
