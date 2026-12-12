package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;

@TeleOp(name = "Drive And Shooter", group = "Main")
public class DriveAndShooterTeleOp extends LinearOpMode {

    private static final String LF_MOTOR_NAME = "lfMotor";
    private static final String LB_MOTOR_NAME = "lbMotor";
    private static final String RF_MOTOR_NAME = "rfMotor";
    private static final String RB_MOTOR_NAME = "rbMotor";
    private static final String SHOOTER_MOTOR_NAME = "shooterMotor";

    private static final DcMotorSimple.Direction LF_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction LB_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction RF_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction RB_DIRECTION = DcMotorSimple.Direction.FORWARD;

    private static final double STRAFE_SIGN = 1;
    private static final double TURN_SIGN = 1;
    private static final double SPEED_SCALE = 1.0;

    private static final double VELOCITY_STEP = 100;
    private static final double MAX_TARGET_VELOCITY = 6000;

    private boolean shooterRunning = false;
    private int shooterDirection = 1;
    private double targetVelocity = 0;
    private boolean lastRightBumper = false;
    private boolean lastLeftBumper = false;

    @Override
    public void runOpMode() {
        DcMotor lf = hardwareMap.get(DcMotor.class, LF_MOTOR_NAME);
        DcMotor lb = hardwareMap.get(DcMotor.class, LB_MOTOR_NAME);
        DcMotor rf = hardwareMap.get(DcMotor.class, RF_MOTOR_NAME);
        DcMotor rb = hardwareMap.get(DcMotor.class, RB_MOTOR_NAME);
        DcMotorEx shooter = hardwareMap.get(DcMotorEx.class, SHOOTER_MOTOR_NAME);

        lf.setDirection(LF_DIRECTION);
        lb.setDirection(LB_DIRECTION);
        rf.setDirection(RF_DIRECTION);
        rb.setDirection(RB_DIRECTION);

        DcMotor[] driveMotors = {lf, lb, rf, rb};
        for (DcMotor m : driveMotors) {
            m.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
            m.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            m.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        shooter.setDirection(DcMotorSimple.Direction.FORWARD);
        shooter.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        shooter.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        shooter.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        telemetry.addLine("Ready. Sticks = drive. Shooter: A = +, B = -, X = stop.");
        telemetry.addLine("Right bumper +100, left bumper -100 velocity.");
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {

            double drive = -gamepad1.left_stick_y;
            double strafe = STRAFE_SIGN * -gamepad1.left_stick_x;
            double turn = TURN_SIGN * -gamepad1.right_stick_x;

            double lfP = drive - strafe - turn;
            double rfP = drive + strafe + turn;
            double lbP = drive + strafe - turn;
            double rbP = drive - strafe + turn;

            double max = Math.max(1.0, Math.max(Math.max(Math.abs(lfP), Math.abs(rfP)),
                    Math.max(Math.abs(lbP), Math.abs(rbP))));
            lf.setPower(lfP / max * SPEED_SCALE);
            rf.setPower(rfP / max * SPEED_SCALE);
            lb.setPower(lbP / max * SPEED_SCALE);
            rb.setPower(rbP / max * SPEED_SCALE);

            boolean rbBumper = gamepad1.right_bumper;
            boolean lbBumper = gamepad1.left_bumper;
            if (rbBumper && !lastRightBumper) {
                targetVelocity = Math.min(MAX_TARGET_VELOCITY, targetVelocity + VELOCITY_STEP);
            }
            if (lbBumper && !lastLeftBumper) {
                targetVelocity = Math.max(0, targetVelocity - VELOCITY_STEP);
            }
            lastRightBumper = rbBumper;
            lastLeftBumper = lbBumper;

            if (gamepad1.a) {
                shooterDirection = 1;
                shooterRunning = true;
            } else if (gamepad1.b) {
                shooterDirection = -1;
                shooterRunning = true;
            } else if (gamepad1.x) {
                shooterRunning = false;
            }

            double commanded = shooterRunning ? shooterDirection * targetVelocity : 0.0;
            if (shooterRunning) {
                shooter.setVelocity(commanded);
            } else {
                shooter.setPower(0);
            }

            telemetry.addData("Drive / Strafe / Turn", "%.2f / %.2f / %.2f", drive, strafe, turn);
            telemetry.addData("Shooter", shooterRunning
                    ? (shooterDirection > 0 ? "POSITIVE (A)" : "NEGATIVE (B)") : "STOPPED");
            telemetry.addData("Target velocity", "%.0f ticks/sec", commanded);
            telemetry.addData("Actual velocity", "%.0f ticks/sec", shooter.getVelocity());
            telemetry.addData("Error", "%.0f", commanded - shooter.getVelocity());
            telemetry.update();
        }

        for (DcMotor m : driveMotors) m.setPower(0);
        shooter.setPower(0);
    }
}
