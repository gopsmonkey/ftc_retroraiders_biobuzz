package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.IMU;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;

/**
 * BLUE alliance TeleOp: drivetrain + odometry + turret that only aims when you shoot.
 *
 * Hardware config names: lfMotor, lbMotor, rfMotor, rbMotor (or LF, LB, RF, RB),
 * turret (turret motor), plus the hub's built-in "imu" (already in the default config).
 *
 * Controls (gamepad1):
 *   Left stick  = drive + strafe, right stick X = turn
 *   Hold RIGHT TRIGGER = AIM: turret swings to face the hive (it does not run the shooter or the intake).
 *   Release = turret returns to zero (straight forward).
 *   B = tell the robot the hive TIPPED: switches the target to the other cell (scoring side <-> audience side)
 *   Y = reset robot position + heading to the start pose (do this when the robot is sitting at its start spot)
 *   BACK = re-zero the turret (point it straight forward by hand first)
 *
 * Field coordinates, start spot, HIVE, pod and Control Hub positions are all in RobotConfig.
 * START: tile D1, back touching the audience wall, facing up the field (heading 90). From column D the
 * blue HIVE is almost straight ahead, so the turret starts near zero. Change it in RobotConfig.
 */
@TeleOp(name = "Blue Turret TeleOp", group = "Competition")
public class BlueTurretTeleOp extends LinearOpMode {

    // ---------- drivetrain (same directions as before) ----------
    private static final DcMotorSimple.Direction LF_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction LB_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction RF_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction RB_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final double DRIVE_SCALE = 1.0;

    private static final double SHOOT_TRIGGER_THRESHOLD = 0.3;
    private static final double AIMED_TOLERANCE_DEG = 2.0;

    private DcMotor lf, lb, rf, rb, yPod, xPod;
    private IMU imu;
    private TurretAimer turret;

    private double fieldX = RobotConfig.START_X;
    private double fieldY = RobotConfig.START_Y;
    private double headingOffset = 0;
    private double heading = RobotConfig.START_HEADING_DEG;
    private double lastHeading = RobotConfig.START_HEADING_DEG;
    private int lastYTicks = 0;
    private int lastXTicks = 0;

    @Override
    public void runOpMode() {
        for (LynxModule hub : hardwareMap.getAll(LynxModule.class)) {
            hub.setBulkCachingMode(LynxModule.BulkCachingMode.AUTO);
        }

        lf = RobotConfig.driveMotor(hardwareMap, RobotConfig.LF);
        lb = RobotConfig.driveMotor(hardwareMap, RobotConfig.LB);
        rf = RobotConfig.driveMotor(hardwareMap, RobotConfig.RF);
        rb = RobotConfig.driveMotor(hardwareMap, RobotConfig.RB);
        lf.setDirection(LF_DIRECTION);
        lb.setDirection(LB_DIRECTION);
        rf.setDirection(RF_DIRECTION);
        rb.setDirection(RB_DIRECTION);
        DcMotor[] driveMotors = {lf, lb, rf, rb};
        for (DcMotor m : driveMotors) {
            m.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
            m.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        }

        yPod = RobotConfig.driveMotor(hardwareMap, RobotConfig.Y_POD);
        xPod = RobotConfig.driveMotor(hardwareMap, RobotConfig.X_POD);
        yPod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        xPod.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        yPod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        xPod.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        imu = hardwareMap.get(IMU.class, "imu");
        imu.initialize(RobotConfig.imuParameters());

        turret = new TurretAimer(hardwareMap);

        telemetry.addLine("Point the launcher straight forward (over the intake) BEFORE INIT. Robot on its start spot, then Start.");
        telemetry.addLine("Hold RIGHT TRIGGER = shoot. B = hive tipped. Release = turret back to zero.");
        telemetry.update();
        waitForStart();
        if (isStopRequested()) return;

        resetPose();
        boolean lastY = false, lastBack = false, lastB = false;
        boolean scoringCellUp = RobotConfig.START_WITH_SCORING_CELL_UP;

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
            if (gamepad1.b && !lastB) scoringCellUp = !scoringCellUp;
            lastB = gamepad1.b;
            if (gamepad1.back && !lastBack) turret.rezero();
            lastBack = gamepad1.back;

            // ----- turret: aims only while shooting, otherwise holds zero -----
            boolean shooting = gamepad1.right_trigger > SHOOT_TRIGGER_THRESHOLD;
            if (shooting) {
                turret.aimAt(fieldX, fieldY, heading, RobotConfig.BLUE_HIVE_X, RobotConfig.blueCellY(scoringCellUp));
            } else {
                turret.holdForward();
            }

            telemetry.addData("Start tile", "%c%d, heading %.0f deg",
                    RobotConfig.START_COLUMN, RobotConfig.START_ROW, RobotConfig.START_HEADING_DEG);
            telemetry.addData("Mode", shooting ? "SHOOTING (aiming at hive)" : "DRIVING (turret at zero)");
            telemetry.addData("Upward cell", scoringCellUp ? "SCORING side (+Y)" : "AUDIENCE side (-Y)");
            telemetry.addData("Robot X / Y", "%.1f / %.1f in", fieldX, fieldY);
            telemetry.addData("Heading", "%.1f deg", heading);
            telemetry.addData("Turret target / actual", "%.1f / %.1f deg", turret.getCommandedDeg(), turret.getTurretAngleDeg());
            if (shooting) {
                telemetry.addData("Aimed?", turret.isAimed(AIMED_TOLERANCE_DEG) ? "YES - OK TO SHOOT" : "turning...");
                if (turret.atLimit()) telemetry.addLine("Turret at its limit: turn the robot toward the hive");
                if (!RobotConfig.cellFacesRobot(fieldY, scoringCellUp)) {
                    telemetry.addLine(scoringCellUp ? "This cell opens AWAY from you: shoot from rows 5-6"
                            : "This cell opens AWAY from you: shoot from rows 1-2");
                }
            }
            telemetry.update();
        }

        turret.stop();
        for (DcMotor m : driveMotors) m.setPower(0);
    }

    private void resetPose() {
        fieldX = RobotConfig.START_X;
        fieldY = RobotConfig.START_Y;
        headingOffset = imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES) - RobotConfig.START_HEADING_DEG;
        heading = RobotConfig.START_HEADING_DEG;
        lastHeading = RobotConfig.START_HEADING_DEG;
        lastYTicks = RobotConfig.yPodTicks(yPod);
        lastXTicks = RobotConfig.xPodTicks(xPod);
    }

    private void updateOdometry() {
        heading = RobotConfig.wrap180(imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES) - headingOffset);
        int yTicks = RobotConfig.yPodTicks(yPod);
        int xTicks = RobotConfig.xPodTicks(xPod);
        double deltaForwardIn = (yTicks - lastYTicks) * RobotConfig.ODOM_INCHES_PER_COUNT;
        double deltaLeftIn = (xTicks - lastXTicks) * RobotConfig.ODOM_INCHES_PER_COUNT;
        lastYTicks = yTicks;
        lastXTicks = xTicks;

        double dTheta = Math.toRadians(RobotConfig.wrap180(heading - lastHeading));
        lastHeading = heading;
        double forwardIn = deltaForwardIn + RobotConfig.Y_POD_LEFT_OFFSET_IN * dTheta;
        double leftIn = deltaLeftIn - RobotConfig.X_POD_FORWARD_OFFSET_IN * dTheta;

        double h = Math.toRadians(heading) - dTheta / 2;   // halfway through the turn, so driving while turning stays accurate
        fieldX += forwardIn * Math.cos(h) - leftIn * Math.sin(h);
        fieldY += forwardIn * Math.sin(h) + leftIn * Math.cos(h);
    }
}
