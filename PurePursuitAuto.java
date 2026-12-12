package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.IMU;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import java.util.ArrayList;

/**
 * =====================================================================================
 * PURE PURSUIT AUTONOMOUS - No Android Studio / Gradle libraries required.
 * Paste this whole file into OnBot Java as a new file (name it PurePursuitAuto.java,
 * package/class name must match).
 *
 * WHAT THIS REPLICATES (the same ideas RoadRunner / Pedro Pathing use internally):
 *   1. Odometry      -> tracks robot pose (x, y, heading) every loop from encoders + IMU
 *   2. Bezier curves -> smooth path generation between waypoints
 *   3. Pure pursuit  -> every loop, pick a "lookahead" target point on the path ahead
 *                       of the robot and drive toward it, correcting heading via PID
 *
 * Motor names, pod names and positions, and the Control Hub orientation come from RobotConfig.
 * MecanumOdometryRobot.driveBezier() does the same job and is the version the other OpModes use.
 *
 * The path is relative to where the robot starts: x = forward, y = left. It needs 4 x 6 ft of open floor,
 * so don't run it from the match start spot (D1, back against the audience wall).
 * =====================================================================================
 */
@Autonomous(name = "Pure Pursuit Auto (No Gradle)")
public class PurePursuitAuto extends LinearOpMode {

    // ============================== CONFIG - EDIT THIS ==================================
    static double LOOKAHEAD_DISTANCE = 8.0;   // inches - how far ahead pure pursuit looks
    static double POSITION_TOLERANCE = 1.0;   // inches - how close counts as "arrived"
    static double HEADING_TOLERANCE  = Math.toRadians(2); // radians

    // Drive power PID (distance -> forward/strafe power)
    static double DRIVE_KP = 0.035;
    static double DRIVE_MAX_POWER = 0.9;

    // Heading correction PID (heading error -> turn power)
    static double HEADING_KP = 0.8;
    static double HEADING_KI = 0.0;
    static double HEADING_KD = 0.05;
    // ======================================================================================

    private DcMotor fl, fr, bl, br;
    private DcMotor forwardPod, strafePod;
    private IMU imu;

    // Robot pose - updated every loop by odometry
    private double x = 0, y = 0, heading = 0; // inches, inches, radians

    private int lastForwardTicks = 0, lastStrafeTicks = 0;
    private int lookaheadIndex = 0; // only moves forward along the path, so the robot can't be sent back to the start

    private double headingErrorSum = 0, lastHeadingError = 0;

    @Override
    public void runOpMode() {

        // ---- Hardware map ----
        fl = RobotConfig.driveMotor(hardwareMap, RobotConfig.LF);
        fr = RobotConfig.driveMotor(hardwareMap, RobotConfig.RF);
        bl = RobotConfig.driveMotor(hardwareMap, RobotConfig.LB);
        br = RobotConfig.driveMotor(hardwareMap, RobotConfig.RB);

        // Left side reversed, same as every other OpMode.
        fl.setDirection(DcMotor.Direction.REVERSE);
        bl.setDirection(DcMotor.Direction.REVERSE);
        fr.setDirection(DcMotor.Direction.FORWARD);
        br.setDirection(DcMotor.Direction.FORWARD);

        // Odometry pods - wired to spare motor ports, set to run without encoder power
        forwardPod = RobotConfig.driveMotor(hardwareMap, RobotConfig.Y_POD);
        strafePod  = RobotConfig.driveMotor(hardwareMap, RobotConfig.X_POD);
        forwardPod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        strafePod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        forwardPod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        strafePod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        imu = hardwareMap.get(IMU.class, "imu");
        imu.initialize(RobotConfig.imuParameters());
        imu.resetYaw();

        // ---- Build a path using Bezier curves ----
        // Example: S-curve from (0,0) to (48,48) then a straight line to (48,72)
        ArrayList<double[]> pathPoints = new ArrayList<>();
        pathPoints.addAll(generateBezier(
                new double[]{0, 0}, new double[]{24, 0},
                new double[]{24, 48}, new double[]{48, 48}, 40));
        pathPoints.addAll(generateLine(new double[]{48, 48}, new double[]{48, 72}, 15));

        waitForStart();
        if (isStopRequested()) return;

        // Reset odometry baseline right at start
        lastForwardTicks = RobotConfig.yPodTicks(forwardPod);
        lastStrafeTicks = RobotConfig.xPodTicks(strafePod);
        heading = imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.RADIANS);

        // ---- Follow the path ----
        followPath(pathPoints, Math.toRadians(0)); // final desired heading = 0 degrees

        // Example second path segment (uncomment / add more as needed):
        // ArrayList<double[]> path2 = generateLine(new double[]{48,72}, new double[]{0,72}, 20);
        // followPath(path2, Math.toRadians(90));

        stopDrive();
    }

    // =====================================================================================
    // ODOMETRY - call every loop to keep x, y, heading current
    // =====================================================================================
    private void updateOdometry() {
        int currentForwardTicks = RobotConfig.yPodTicks(forwardPod);
        int currentStrafeTicks = RobotConfig.xPodTicks(strafePod);

        int deltaForwardTicks = currentForwardTicks - lastForwardTicks;
        int deltaStrafeTicks = currentStrafeTicks - lastStrafeTicks;

        lastForwardTicks = currentForwardTicks;
        lastStrafeTicks = currentStrafeTicks;

        // Heading straight from IMU (more reliable than integrating dead wheels)
        double newHeading = imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.RADIANS);
        double dTheta = normalizeAngle(newHeading - heading);
        heading = newHeading;

        // Pods aren't at the robot's center, so turning alone also rolls them. Take that part out.
        double deltaForward = deltaForwardTicks * RobotConfig.ODOM_INCHES_PER_COUNT
                + RobotConfig.Y_POD_LEFT_OFFSET_IN * dTheta;
        double deltaStrafe = deltaStrafeTicks * RobotConfig.ODOM_INCHES_PER_COUNT
                - RobotConfig.X_POD_FORWARD_OFFSET_IN * dTheta;

        // Rotate the local (forward, left) movement into field-centric (x, y), halfway through the turn
        double h = heading - dTheta / 2;
        double dx = deltaForward * Math.cos(h) - deltaStrafe * Math.sin(h);
        double dy = deltaForward * Math.sin(h) + deltaStrafe * Math.cos(h);

        x += dx;
        y += dy;
    }

    // =====================================================================================
    // BEZIER PATH GENERATION - samples a cubic Bezier curve into a list of points
    // =====================================================================================
    private ArrayList<double[]> generateBezier(double[] p0, double[] p1, double[] p2, double[] p3, int numPoints) {
        ArrayList<double[]> points = new ArrayList<>();
        for (int i = 0; i <= numPoints; i++) {
            double t = (double) i / numPoints;
            double mt = 1 - t;
            double px = mt*mt*mt*p0[0] + 3*mt*mt*t*p1[0] + 3*mt*t*t*p2[0] + t*t*t*p3[0];
            double py = mt*mt*mt*p0[1] + 3*mt*mt*t*p1[1] + 3*mt*t*t*p2[1] + t*t*t*p3[1];
            points.add(new double[]{px, py});
        }
        return points;
    }

    private ArrayList<double[]> generateLine(double[] start, double[] end, int numPoints) {
        ArrayList<double[]> points = new ArrayList<>();
        for (int i = 0; i <= numPoints; i++) {
            double t = (double) i / numPoints;
            points.add(new double[]{
                    start[0] + t * (end[0] - start[0]),
                    start[1] + t * (end[1] - start[1])
            });
        }
        return points;
    }

    // =====================================================================================
    // PURE PURSUIT FOLLOWER - drives along a list of path points until it reaches the end
    // =====================================================================================
    private void followPath(ArrayList<double[]> pathPoints, double finalHeading) {
        double[] finalPoint = pathPoints.get(pathPoints.size() - 1);
        headingErrorSum = 0;
        lastHeadingError = 0;
        lookaheadIndex = 0;

        while (opModeIsActive()) {
            updateOdometry();

            double distToEnd = Math.hypot(finalPoint[0] - x, finalPoint[1] - y);
            double finalHeadingError = normalizeAngle(finalHeading - heading);

            // Stop condition: close to final point AND facing the right way
            if (distToEnd < POSITION_TOLERANCE && Math.abs(finalHeadingError) < HEADING_TOLERANCE) {
                stopDrive();
                return;
            }

            // Find the lookahead target point along the path
            double[] target = findLookaheadPoint(pathPoints);

            // If we're near the very end of the path, target the final point directly
            // (prevents circling when the lookahead radius overshoots a short path)
            if (distToEnd < LOOKAHEAD_DISTANCE) {
                target = finalPoint;
            }

            driveToward(target, finalHeading);

            telemetry.addData("x", x);
            telemetry.addData("y", y);
            telemetry.addData("heading(deg)", Math.toDegrees(heading));
            telemetry.addData("target", "(%.1f, %.1f)", target[0], target[1]);
            telemetry.addData("distToEnd", distToEnd);
            telemetry.update();
        }
    }

    // Finds the point on the path that is LOOKAHEAD_DISTANCE ahead of the robot.
    // Scans forward from the last target and returns the first point at/after that
    // distance from the robot's current position. (Good enough for point-dense paths;
    // for very sparse waypoints, increase numPoints in generateBezier/generateLine.)
    private double[] findLookaheadPoint(ArrayList<double[]> pathPoints) {
        while (lookaheadIndex < pathPoints.size() - 1) {
            double[] pt = pathPoints.get(lookaheadIndex);
            if (Math.hypot(pt[0] - x, pt[1] - y) >= LOOKAHEAD_DISTANCE) break;
            lookaheadIndex++;
        }
        return pathPoints.get(lookaheadIndex);
    }

    // Drives the robot toward a target field point, correcting heading toward desiredHeading
    private void driveToward(double[] target, double desiredHeading) {
        double errX = target[0] - x;
        double errY = target[1] - y;

        // Rotate field-centric error into robot-centric (forward, strafe) frame
        double robotForward = errX * Math.cos(-heading) - errY * Math.sin(-heading);
        double robotStrafe  = errX * Math.sin(-heading) + errY * Math.cos(-heading);

        double forwardPower = clamp(robotForward * DRIVE_KP, -DRIVE_MAX_POWER, DRIVE_MAX_POWER);
        double strafePower  = clamp(robotStrafe * DRIVE_KP, -DRIVE_MAX_POWER, DRIVE_MAX_POWER);

        // Heading PID
        double headingError = normalizeAngle(desiredHeading - heading);
        headingErrorSum += headingError;
        double headingDeriv = headingError - lastHeadingError;
        lastHeadingError = headingError;
        double turnPower = clamp(
                HEADING_KP * headingError + HEADING_KI * headingErrorSum + HEADING_KD * headingDeriv,
                -1, 1);

        // Mecanum mixing with strafe + = left and turn + = counterclockwise, same as MecanumOdometryRobot.moveRobot()
        double flPower = forwardPower - strafePower - turnPower;
        double frPower = forwardPower + strafePower + turnPower;
        double blPower = forwardPower + strafePower - turnPower;
        double brPower = forwardPower - strafePower + turnPower;

        double max = Math.max(1.0, Math.max(Math.abs(flPower),
                Math.max(Math.abs(frPower), Math.max(Math.abs(blPower), Math.abs(brPower)))));

        fl.setPower(flPower / max);
        fr.setPower(frPower / max);
        bl.setPower(blPower / max);
        br.setPower(brPower / max);
    }

    private void stopDrive() {
        fl.setPower(0);
        fr.setPower(0);
        bl.setPower(0);
        br.setPower(0);
    }

    private double normalizeAngle(double angle) {
        while (angle > Math.PI) angle -= 2 * Math.PI;
        while (angle < -Math.PI) angle += 2 * Math.PI;
        return angle;
    }

    private double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }
}

/*
 * =====================================================================================
 * TUNING GUIDE
 * =====================================================================================
 * 1. RobotConfig.ODOM_INCHES_PER_COUNT:
 *    - Push the robot exactly 48 inches forward by hand, read y_pod ticks, and divide 48 by
 *      the ticks. Repeat sideways for x_pod.
 *
 * 2. Sign/axis check:
 *    - Run a simple test OpMode that just prints x, y, heading while you manually push
 *      the robot forward, then sideways, then rotate it. Confirm x/y move the direction
 *      you expect. If backwards, flip INVERT_Y_POD / INVERT_X_POD in RobotConfig.
 *
 * 3. DRIVE_KP:
 *    - Start low (0.02-0.04). Too high = overshoot/oscillation approaching the target.
 *
 * 4. HEADING_KP/KI/KD:
 *    - Start with just KP (0.5-1.0), KI=0, KD=0. Add small KD (0.02-0.1) if it oscillates.
 *      Only add KI if there's a persistent steady-state heading error.
 *
 * 5. LOOKAHEAD_DISTANCE:
 *    - Smaller = more accurately follows the exact path but can be jittery/slow.
 *    - Larger = smoother/faster but "cuts corners" more.
 *    - 6-12 inches is a typical starting range for FTC-sized robots.
 * =====================================================================================
 */
