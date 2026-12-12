---
tags: [ftc, questions]
created: 2026-11-20
updated: 2026-12-11
---
# Open questions

Back to [[FTC Home]] · Context: [[Code Check - Night Before]], [[Second Video Analysis (30 fps)]]

Answer these tonight if you can. Write the answer under each one.

## Code
1. **Which TeleOp and AUTO will we actually run tomorrow, and are they in the repo?** If it's a different file, none of tonight's fixes are in it.
    - **Answer:** TeleOp is still undecided. `MainTeleOp` (Sathwik's laptop only) has no fixes. `BioBuzz TeleOp` has the fixes and, since 2026-11-20 9 pm, the flower servos on Y. AUTO: only Shresht's `PreloadShootLeaveAuto` ([[Sathwik Handoff]], [[To-Do]]).
2. Android Studio or OnBot Java? That decides how the branch gets onto the Control Hub.
    - **Answer:** OnBot Java only ([[OnBot Java Check]]).
3. Has *BioBuzz TeleOp* run on the robot even once? Did `PIDF on hub` say OK?
4. Is PR #1 merged, and which branch is on the Control Hub right now?
    - **Answer (2026-11-21):** PRs #1–#3 are all open. The hub runs PR #3's `ShooterConfig` / `ShooterController` / `BioBuzzTeleOp`. The AUTO, MaxV Test and Logger are missing, and the tuners are old ([[OnBot Java Check]]).
5. Did `At speed` turn YES with the placeholder PIDF? If not, what did *Shooter MaxV Test* measure?

## Robot
6. Exactly which shooter motor (6000 rpm Yellow Jacket 1:1?) and what flywheel diameter? That sets maxV and the presets.
    - **Answer:** Partly. One gecko-wheel flywheel, no turret ([[Robot Overview]]). Motor model and wheel diameter still unconfirmed.
    - **v2 (photos, 2026-12-11):** the label reads goBILDA 5203-2402-0019, 312 rpm, and there is now a turret. **Answer (Abi, 2026-12-11):** the gearbox was swapped, so the motor is 6000 rpm. Wheel diameter is still unconfirmed.
7. Is the intake motor's encoder cable plugged in?
    - **Answer (2026-11-21):** Yes. An encoder cable was added on 2026-11-20 (Prajin), so `INTAKE_HAS_ENCODER = true` (PR #3).
8. Can the hood gap be adjusted, or is it fixed by the print?
9. Is anything besides the intake pushing balls into the flywheel (a feeder servo or a second motor)?
    - **Answer (Prajin, 2026-11-20):** No. `intakeMotor` drives every roller through one chain, including the two small wheels under the flywheel.
14. **Camera:** the robot has no camera (Abi, 2026-11-20), but the handoff lists `ColorSamplerOpMode` as "working" and `PollenAutoNav` as color-blob vision. Was a camera used for testing and then removed? Until it's answered, treat the robot as camera-free ([[Robot Overview]]).
    - **v2 photos (2026-12-11):** no camera visible.
15. Is the viper slide still mounted on the robot? It decides whether `viperMotor` belongs in the config.
    - **v2 photos (2026-12-11):** no slide visible. The code now works without it.

## Video
10. The 240 fps clip ([[Shooter Video Evidence]]) and the 30 fps clip ([[Second Video Analysis (30 fps)]]): same shooter speed (1450 ticks/s) and same hood setting? Was anything changed between them? Someone adjusts the shooter by hand at 1:38 in the 30 fps clip.
    - **Partly answered (frame-by-frame, 2026-11-20):** after the adjustment (1:36–1:57) the ball waited 0.93–1.13 s in the hood instead of 0.50–0.67 s, so the adjustment made it worse. What exactly was changed is still unknown. Whoever did it: write it here ([[Second Video Analysis (30 fps)]]).

## Match plan
11. Where does the robot start in AUTO, and can it hit the up CELL from there?
    - **Answer (team, 2026-12-11, PR #4):** tile **D1**, back on the audience wall, heading 90. Was F2, which is the Blue LOADING ZONE and illegal under G304.E. From D1 the turret starts 0.6° off zero. The note below still applies to the raised CELL. Earlier answer (Abi): tile F2, facing the blue wall. But F2 is not a legal start, and from there the raised CELL faces away from us ([[Field Coordinates]]). Use F3 instead?
12. How many charged batteries do we have?
13. Who drives, and who is coach / human player?

## Added 2026-11-20 (Shresht's review)
16. Which way does the AUTO LEAVE (forward or back), and does the partner know? ([[Preload Shoot + Leave Auto]])
    - **Answer (2026-12-11):** backward, because v2 starts facing the wall.
17. Which taped floor spots match CLOSE / MID / FAR for **both** ends of the HIVE?
18. Has the driver practiced RB + RT (feed override) and the unjam buttons? ([[Code Check - Night Before]])

## Added 2026-12-11 (v2)
19. Does the ball leave over the front (intake) or the back when the turret is at zero? 
    - **Answer (Abi, 2026-12-11):** over the intake (front).
20. Which drive names does the v2 configuration use, `lfMotor`… or `LF`…? The code accepts both, but one set is easier to live with.
21. Which pod shares a drive motor's encoder port, and which motor's?
    - **Answer (Abi, 2026-12-11):** both do. Y pod on LF, X pod on LB.
22. Can the shooter wires reach when the turret turns 170° either way?
