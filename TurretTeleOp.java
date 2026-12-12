package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.IMU;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;

/**
 * Turret TeleOp: drivetrain + odometry + turret that only aims when you shoot.
 *
 * Hardware config names: LF, LB, RF, RB (drive), y_pod, x_pod (odometry encoders), turret (turret motor),
 * plus the hub's built-in "imu" (already in the default config).
 *
 * Controls (gamepad1):
 *   Left stick  = drive + strafe, right stick X = turn
 *   Hold RIGHT TRIGGER = SHOOT: turret swings to face the hive. Release = turret returns to zero (straight forward).
 *   Y = reset robot position + heading to the start pose (do this when the robot is sitting at its start spot)
 *   BACK = re-zero the turret (point it straight forward by hand first)
 */
@TeleOp(name = "Turret TeleOp", group = "Competition")
public class TurretTeleOp extends LinearOpMode {

    // ---------- hardware names ----------
    private static final String LF_NAME = "LF";
    private static final String LB_NAME = "LB";
    private static final String RF_NAME = "RF";
    private static final String RB_NAME = "RB";
    private static final String Y_POD_NAME = "y_pod";
    private static final String X_POD_NAME = "x_pod";

    // ---------- drivetrain (same directions as before) ----------
    private static final DcMotorSimple.Direction LF_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction LB_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction RF_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction RB_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final double DRIVE_SCALE = 1.0;

    // ---------- odometry pods ----------
    private static final double ODOM_INCHES_PER_COUNT = 0.0019789;
    private static final boolean INVERT_Y_POD = false;
    private static final boolean INVERT_X_POD = false;
    // From the new CAD, measured from robot center (assumes the front is the intake side).
    private static final double Y_POD_LEFT_OFFSET_IN = -3.91;   // + = left of center, - = right
    private static final double X_POD_FORWARD_OFFSET_IN = 3.31; // + = in front of center, - = behind

    // ---------- field setup (CHANGE THESE to your real field coordinates, inches) ----------
    private static final double START_X = 0;
    private static final double START_Y = 0;
    private static final double START_HEADING_DEG = 0;
    private static final double HIVE_X = 72;
    private static final double HIVE_Y = 0;

    private static final double SHOOT_TRIGGER_THRESHOLD = 0.3;
    private static final double AIMED_TOLERANCE_DEG = 2.0;

    private DcMotor lf, lb, rf, rb, yPod, xPod;
    private IMU imu;
    private TurretAimer turret;

    private double fieldX = START_X;
    private double fieldY = START_Y;
    private double headingOffset = 0;
    private double heading = START_HEADING_DEG;
    private double lastHeading = START_HEADING_DEG;
    private int lastYTicks = 0;
    private int lastXTicks = 0;

    @Override
    public void runOpMode() {
        for (LynxModule hub : hardwareMap.getAll(LynxModule.class)) {
            hub.setBulkCachingMode(LynxModule.BulkCachingMode.AUTO);
        }

        lf = hardwareMap.get(DcMotor.class, LF_NAME);
        lb = hardwareMap.get(DcMotor.class, LB_NAME);
        rf = hardwareMap.get(DcMotor.class, RF_NAME);
        rb = hardwareMap.get(DcMotor.class, RB_NAME);
        lf.setDirection(LF_DIRECTION);
        lb.setDirection(LB_DIRECTION);
        rf.setDirection(RF_DIRECTION);
        rb.setDirection(RB_DIRECTION);
        DcMotor[] driveMotors = {lf, lb, rf, rb};
        for (DcMotor m : driveMotors) {
            m.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
            m.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        }

        yPod = hardwareMap.get(DcMotor.class, Y_POD_NAME);
        xPod = hardwareMap.get(DcMotor.class, X_POD_NAME);
        yPod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        xPod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        yPod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        xPod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        imu = hardwareMap.get(IMU.class, "imu");
        imu.initialize(new IMU.Parameters(new RevHubOrientationOnRobot(
                RevHubOrientationOnRobot.LogoFacingDirection.UP,
                RevHubOrientationOnRobot.UsbFacingDirection.FORWARD)));

        turret = new TurretAimer(hardwareMap);

        telemetry.addLine("Point the turret straight forward and put the robot on its start spot, then press Start.");
        telemetry.addLine("Hold RIGHT TRIGGER = shoot (turret aims at hive). Release = turret back to zero.");
        telemetry.update();
        waitForStart();
        if (isStopRequested()) return;

        resetPose();
        boolean lastY = false, lastBack = false;

        while (opModeIsActive()) {
            updateOdometry();

            // ----- drivetrain -----
            double drive = -gamepad1.left_stick_y;
            double strafe = -gamepad1.left_stick_x;
            double turn = -gamepad1.right_stick_x;
            double lfP = drive - strafe - turn;
            double rfP = drive + strafe + turn;
            double lbP = drive + strafe - turn;
            double rbP = drive - strafe + turn;
            double max = Math.max(1.0, Math.max(Math.max(Math.abs(lfP), Math.abs(rfP)),
                    Math.max(Math.abs(lbP), Math.abs(rbP))));
            lf.setPower(lfP / max * DRIVE_SCALE);
            rf.setPower(rfP / max * DRIVE_SCALE);
            lb.setPower(lbP / max * DRIVE_SCALE);
            rb.setPower(rbP / max * DRIVE_SCALE);

            // ----- resets -----
            if (gamepad1.y && !lastY) resetPose();
            lastY = gamepad1.y;
            if (gamepad1.back && !lastBack) turret.rezero();
            lastBack = gamepad1.back;

            // ----- turret: aims only while shooting, otherwise holds zero -----
            boolean shooting = gamepad1.right_trigger > SHOOT_TRIGGER_THRESHOLD;
            if (shooting) {
                turret.aimAt(fieldX, fieldY, heading, HIVE_X, HIVE_Y);
            } else {
                turret.holdForward();
            }

            telemetry.addData("Mode", shooting ? "SHOOTING (aiming at hive)" : "DRIVING (turret at zero)");
            telemetry.addData("Robot X / Y", "%.1f / %.1f in", fieldX, fieldY);
            telemetry.addData("Heading", "%.1f deg", heading);
            telemetry.addData("Turret target / actual", "%.1f / %.1f deg", turret.getCommandedDeg(), turret.getTurretAngleDeg());
            if (shooting) {
                telemetry.addData("Aimed?", turret.isAimed(AIMED_TOLERANCE_DEG) ? "YES - OK TO SHOOT" : "turning...");
                if (turret.atLimit()) telemetry.addLine("Turret at its limit: turn the robot toward the hive");
            }
            telemetry.update();
        }

        turret.stop();
        for (DcMotor m : driveMotors) m.setPower(0);
    }

    private void resetPose() {
        fieldX = START_X;
        fieldY = START_Y;
        headingOffset = imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES) - START_HEADING_DEG;
        heading = START_HEADING_DEG;
        lastHeading = START_HEADING_DEG;
        lastYTicks = yPodTicks();
        lastXTicks = xPodTicks();
    }

    private void updateOdometry() {
        heading = normalize(imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES) - headingOffset);
        int yTicks = yPodTicks();
        int xTicks = xPodTicks();
        double deltaForwardIn = (yTicks - lastYTicks) * ODOM_INCHES_PER_COUNT;
        double deltaLeftIn = (xTicks - lastXTicks) * ODOM_INCHES_PER_COUNT;
        lastYTicks = yTicks;
        lastXTicks = xTicks;

        double dTheta = Math.toRadians(normalize(heading - lastHeading));
        lastHeading = heading;
        double forwardIn = deltaForwardIn + Y_POD_LEFT_OFFSET_IN * dTheta;
        double leftIn = deltaLeftIn - X_POD_FORWARD_OFFSET_IN * dTheta;

        double h = Math.toRadians(heading);
        fieldX += forwardIn * Math.cos(h) - leftIn * Math.sin(h);
        fieldY += forwardIn * Math.sin(h) + leftIn * Math.cos(h);
    }

    private int yPodTicks() { return yPod.getCurrentPosition() * (INVERT_Y_POD ? -1 : 1); }
    private int xPodTicks() { return xPod.getCurrentPosition() * (INVERT_X_POD ? -1 : 1); }

    private static double normalize(double deg) {
        while (deg > 180) deg -= 360;
        while (deg <= -180) deg += 360;
        return deg;
    }
}
