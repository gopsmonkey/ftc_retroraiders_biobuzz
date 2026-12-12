package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;

/**
 * Example Autonomous OpMode using MecanumOdometryRobot.
 * It drives 24 in FORWARD first, so don't run it from the match start (front against the blue wall). Use open floor.
 * Paste this as a SEPARATE file in OnBot Java: ExampleAuto.java
 * (You need BOTH MecanumOdometryRobot.java and this file for it to build/run.)
 */
@Autonomous(name = "Example Odometry Auto")
public class ExampleAuto extends LinearOpMode {

    @Override
    public void runOpMode() {
        MecanumOdometryRobot robot = new MecanumOdometryRobot(this);
        robot.initialize(true); // true = show telemetry on Driver Station

        waitForStart();
        if (isStopRequested()) return;

        robot.resetHeading();           // lock in 0 degrees as starting heading
        robot.resetFieldPose(0, 0, 0);  // lock in (0,0) as starting field position - do this
                                         // once at the start if you plan to use driveBezier()

        // ---- Example motion sequence (straight-line moves, unchanged) ----
        robot.drive(24, 0.5, 0.3);      // drive forward 24 inches, max power 0.5, hold 0.3s
        robot.strafe(12, 0.5, 0.3);     // strafe left 12 inches
        robot.turnTo(90, 0.4, 0.3);     // turn to face 90 degrees (CCW from start)

        // ---- Example Bezier curve ----
        // Leaves the current position heading in whatever direction the robot is CURRENTLY
        // facing (robot.getHeading()), curves to a point 24" forward + 18" left of where it
        // is right now, and arrives facing 180 degrees. All relative - no field coordinates
        // to calculate by hand.
        robot.driveBezier(
                robot.getHeading(),  // start heading: leave curve in current direction
                180,                 // end heading: arrive facing 180 degrees
                24,                  // 24 inches forward (relative to current position/heading)
                18,                  // 18 inches left  (relative to current position/heading)
                0.5,                 // max power
                0.3                  // hold 0.3s once arrived
        );

        robot.stopRobot();
    }
}
