package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;

@TeleOp(name = "Turret Pod Heading Test", group = "Diagnostic")
public class TurretPodHeadingTest extends LinearOpMode {

    private static final double ODOM_INCHES_PER_COUNT = RobotConfig.ODOM_INCHES_PER_COUNT;
    private static final double Y_POD_LEFT_OFFSET_IN = RobotConfig.Y_POD_LEFT_OFFSET_IN;
    private static final double X_POD_FORWARD_OFFSET_IN = RobotConfig.X_POD_FORWARD_OFFSET_IN;

    private static final int HEADING_SOURCE = 0;
    private static final double HEADING_SCALE = 1.0;
    private static final double DISAGREE_WARN_DEG = 4.0;

    private static final double BEARING_STEP_DEG = 15;

    @Override
    public void runOpMode() {
        for (LynxModule hub : hardwareMap.getAll(LynxModule.class)) {
            hub.setBulkCachingMode(LynxModule.BulkCachingMode.AUTO);
        }

        DcMotor yPod = hardwareMap.get(DcMotor.class, RobotConfig.Y_POD_NAME);
        DcMotor xPod = hardwareMap.get(DcMotor.class, RobotConfig.X_POD_NAME);
        yPod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        xPod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        yPod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        xPod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        TurretAimer turret = new TurretAimer(hardwareMap);

        int yZero = 0;
        int xZero = 0;
        double targetBearing = 0;
        boolean tracking = true;
        boolean lastA = false, lastX = false, lastB = false, lastRB = false, lastLB = false;
        int calYStart = 0, calXStart = 0;
        double calSuggest = Double.NaN;
        boolean calibrating = false;

        telemetry.addLine("Point the launcher straight forward (over the intake) BEFORE pressing INIT.");
        telemetry.addLine("No drivetrain code. Heading comes ONLY from the two odometry pods. Turn the robot by hand.");
        telemetry.addLine("A = lock turret on the way the robot faces now (zero heading)");
        telemetry.addLine("X = tracking on/off, bumpers = bearing +/-15, B = scale calibration");
        telemetry.update();
        waitForStart();
        if (isStopRequested()) return;

        yZero = RobotConfig.yPodTicks(yPod);
        xZero = RobotConfig.xPodTicks(xPod);

        while (opModeIsActive()) {

            double yIn = (RobotConfig.yPodTicks(yPod) - yZero) * ODOM_INCHES_PER_COUNT;
            double xIn = (RobotConfig.xPodTicks(xPod) - xZero) * ODOM_INCHES_PER_COUNT;
            double headingFromY = Math.toDegrees(-yIn / Y_POD_LEFT_OFFSET_IN) * HEADING_SCALE;
            double headingFromX = Math.toDegrees(xIn / X_POD_FORWARD_OFFSET_IN) * HEADING_SCALE;
            double heading;
            if (HEADING_SOURCE == 1) heading = headingFromY;
            else if (HEADING_SOURCE == 2) heading = headingFromX;
            else heading = (headingFromY + headingFromX) / 2.0;
            double disagree = Math.abs(headingFromY - headingFromX);

            if (gamepad1.a && !lastA) {
                yZero = RobotConfig.yPodTicks(yPod);
                xZero = RobotConfig.xPodTicks(xPod);
                targetBearing = 0;
                heading = 0;
                headingFromY = 0;
                headingFromX = 0;
                tracking = true;
            }
            lastA = gamepad1.a;

            if (gamepad1.x && !lastX) tracking = !tracking;
            lastX = gamepad1.x;

            if (gamepad1.right_bumper && !lastRB) targetBearing += BEARING_STEP_DEG;
            if (gamepad1.left_bumper && !lastLB) targetBearing -= BEARING_STEP_DEG;
            lastRB = gamepad1.right_bumper;
            lastLB = gamepad1.left_bumper;

            if (gamepad1.b && !lastB) {
                if (!calibrating) {
                    calYStart = RobotConfig.yPodTicks(yPod);
                    calXStart = RobotConfig.xPodTicks(xPod);
                    calibrating = true;
                } else {
                    double yDeg = Math.toDegrees(-((RobotConfig.yPodTicks(yPod) - calYStart) * ODOM_INCHES_PER_COUNT) / Y_POD_LEFT_OFFSET_IN);
                    double xDeg = Math.toDegrees(((RobotConfig.xPodTicks(xPod) - calXStart) * ODOM_INCHES_PER_COUNT) / X_POD_FORWARD_OFFSET_IN);
                    double avg = (yDeg + xDeg) / 2.0;
                    calSuggest = avg != 0 ? 360.0 / Math.abs(avg) : Double.NaN;
                    calibrating = false;
                }
            }
            lastB = gamepad1.b;

            if (tracking) {
                turret.aimAtBearing(targetBearing, heading);
            } else {
                turret.holdForward();
            }

            telemetry.addData("Heading (pods)", "%.1f deg", RobotConfig.wrap180(heading));
            telemetry.addData("  from Y pod / X pod", "%.1f / %.1f deg", headingFromY, headingFromX);
            telemetry.addData("  pods agree?", disagree <= DISAGREE_WARN_DEG ? "yes (diff %.1f)" : "NO, diff %.1f (robot is sliding, or a pod sign/offset is wrong)", disagree);
            telemetry.addData("Raw ticks Y / X", "%d / %d", RobotConfig.yPodTicks(yPod) - yZero, RobotConfig.xPodTicks(xPod) - xZero);
            telemetry.addData("Turret mode", tracking ? "TRACKING bearing %.0f deg" : "FORWARD", targetBearing);
            telemetry.addData("Turret target / actual", "%.1f / %.1f deg", turret.getCommandedDeg(), turret.getTurretAngleDeg());
            telemetry.addData("Turret error", "%.1f deg %s", turret.getErrorDeg(), turret.isAimed(2) ? "(AIMED)" : "");
            if (turret.atLimit()) telemetry.addLine("Turret at its limit: turn the robot back");
            if (calibrating) {
                telemetry.addLine("CALIBRATING: spin the robot exactly 1 full turn by hand (either way), then press B");
            } else if (!Double.isNaN(calSuggest)) {
                telemetry.addData("Suggested HEADING_SCALE (multiply your current)", "%.3f", calSuggest);
            }
            telemetry.update();
        }

        turret.stop();
    }
}
