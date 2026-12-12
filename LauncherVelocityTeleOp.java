package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;

/*
 * GAMEPAD 1
 *   Left stick ........ drive + strafe        Right stick ... turn
 *   B ................. launcher SHOOT at shoot speed (starts +1450 ticks/sec)
 *   X ................. launcher stop
 *   D-pad up / down ... shoot speed +100 / -100 (live)
 *   TAP A ............. INTAKE MODE on/off: intake pulls pollen in AND launcher spins -900
 *                       (B or X also turns intake mode off)
 *   HOLD right bumper . intake pulls pollen in (launcher not changed)
 *   HOLD left bumper .. OUTTAKE: intake spins the opposite way (pushes pollen out)
 *   Turret ............ braked, never moves
 */
@TeleOp(name = "Launcher Velocity TeleOp", group = "Diagnostic")
public class LauncherVelocityTeleOp extends LinearOpMode {

    private static final String LF_MOTOR_NAME = "lf";
    private static final String LB_MOTOR_NAME = "lb";
    private static final String RF_MOTOR_NAME = "rf";
    private static final String RB_MOTOR_NAME = "rb";
    private static final String SHOOTER_MOTOR_NAME = "launcher";
    private static final String INTAKE_MOTOR_NAME = "intake";
    private static final String TURRET_MOTOR_NAME = "turret";   // braked, never moves

    private static final DcMotorSimple.Direction LF_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction LB_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction RF_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction RB_DIRECTION = DcMotorSimple.Direction.FORWARD;

    private static final double STRAFE_SIGN = -1;
    private static final double TURN_SIGN = 1;
    private static final double SPEED_SCALE = 1.0;

    private static final double SHOOT_VELOCITY_START = -1250;   // ticks/sec (old B speed)
    private static final double INTAKE_LAUNCHER_VELOCITY = 900; // ticks/sec while intaking (old A speed)
    private static final double VELOCITY_STEP = 100;
    private static final double MAX_TARGET_VELOCITY = 6000;

    private static final double INTAKE_POWER = 0.8;   // intake power for both in and out
    private static final int INTAKE_IN_SIGN = -1;      // flip to -1 if right bumper pushes pollen OUT

    private double shootVelocity = SHOOT_VELOCITY_START;
    private boolean shooting = false;

    private boolean intakeMode = false;   // A toggle
    private boolean lastA = false;
    private boolean lastDpadUp = false;
    private boolean lastDpadDown = false;

    @Override
    public void runOpMode() {
        DcMotor lf = hardwareMap.get(DcMotor.class, LF_MOTOR_NAME);
        DcMotor lb = hardwareMap.get(DcMotor.class, LB_MOTOR_NAME);
        DcMotor rf = hardwareMap.get(DcMotor.class, RF_MOTOR_NAME);
        DcMotor rb = hardwareMap.get(DcMotor.class, RB_MOTOR_NAME);
        DcMotorEx shooterMotor = hardwareMap.get(DcMotorEx.class, SHOOTER_MOTOR_NAME);
        DcMotor intakeMotor = hardwareMap.get(DcMotor.class, INTAKE_MOTOR_NAME);
        DcMotor turretMotor = hardwareMap.get(DcMotor.class, TURRET_MOTOR_NAME);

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

        shooterMotor.setDirection(DcMotorEx.Direction.FORWARD);
        shooterMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        shooterMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        shooterMotor.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        intakeMotor.setDirection(DcMotor.Direction.FORWARD);
        intakeMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        intakeMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        // Turret: stays still the whole time, motor braked at zero power
        turretMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        turretMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        turretMotor.setPower(0);

        telemetry.addLine("Ready.");
        telemetry.addLine("DRIVE: left stick = drive + strafe, right stick = turn");
        telemetry.addLine("B = shoot (+1450), X = stop, dpad up/down = shoot speed +/-100");
        telemetry.addLine("TAP A = intake + launcher -900 on/off.  HOLD RB = intake in.  HOLD LB = outtake.");
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {

            turretMotor.setPower(0);   // turret always braked

            // ---------- Drive ----------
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

            // ---------- Launcher shoot on/off ----------
            if (gamepad1.b) {
                shooting = true;
                intakeMode = false;
            } else if (gamepad1.x) {
                shooting = false;
                intakeMode = false;
            }

            // ---------- A: tap = intake mode on, tap again = off ----------
            if (gamepad1.a && !lastA) intakeMode = !intakeMode;
            lastA = gamepad1.a;

            // ---------- Shoot speed +/-100 on D-pad ----------
            boolean up = gamepad1.dpad_up;
            boolean down = gamepad1.dpad_down;
            if (up && !lastDpadUp) {
                shootVelocity = Math.min(MAX_TARGET_VELOCITY, shootVelocity + VELOCITY_STEP);
            }
            if (down && !lastDpadDown) {
                shootVelocity = Math.max(0, shootVelocity - VELOCITY_STEP);
            }
            lastDpadUp = up;
            lastDpadDown = down;

            // ---------- Bumpers: intake / outtake ----------
            boolean outtaking = gamepad1.left_bumper;                       // outtake wins over intake
            boolean intaking = !outtaking && (gamepad1.right_bumper || intakeMode);

            double intakeCommanded;
            String intakeState;
            if (intaking) {
                intakeCommanded = INTAKE_IN_SIGN * INTAKE_POWER;
                intakeState = intakeMode ? "IN (A mode)" : "IN (RB)";
            } else if (outtaking) {
                intakeCommanded = -INTAKE_IN_SIGN * INTAKE_POWER;
                intakeState = "OUT (LB)";
            } else {
                intakeCommanded = 0;
                intakeState = "STOPPED";
            }
            intakeMotor.setPower(intakeCommanded);

            // ---------- Launcher output ----------
            double shooterCommanded;
            String shooterState;
            if (intakeMode) {
                shooterCommanded = INTAKE_LAUNCHER_VELOCITY;
                shooterState = "INTAKE MODE -900 (A)";
            } else if (shooting) {
                shooterCommanded = shootVelocity;
                shooterState = "SHOOTING (B)";
            } else {
                shooterCommanded = 0;
                shooterState = "STOPPED";
            }
            if (shooterCommanded != 0) {
                shooterMotor.setVelocity(shooterCommanded);
            } else {
                shooterMotor.setPower(0);
            }

            // ---------- Telemetry ----------
            double actual = shooterMotor.getVelocity();
            telemetry.addData("Drive / Strafe / Turn", "%.2f / %.2f / %.2f", drive, strafe, turn);

            telemetry.addLine("--- LAUNCHER (velocity) ---");
            telemetry.addData("State", shooterState);
            telemetry.addData("Shoot speed setting", "%.0f ticks/sec", shootVelocity);
            telemetry.addData("Target velocity", "%.0f ticks/sec", shooterCommanded);
            telemetry.addData("Actual velocity", "%.0f ticks/sec", actual);
            telemetry.addData("Error", "%.0f", shooterCommanded - actual);
            telemetry.addData("Encoder position", shooterMotor.getCurrentPosition());

            telemetry.addLine("--- INTAKE ---");
            telemetry.addData("State", intakeState);
            telemetry.addData("Power output", "%.2f", intakeCommanded);

            telemetry.addData("Turret", "BRAKED (static)");
            telemetry.update();
        }

        for (DcMotor m : driveMotors) m.setPower(0);
        shooterMotor.setPower(0);
        intakeMotor.setPower(0);
        turretMotor.setPower(0);
    }
}
