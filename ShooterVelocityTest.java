package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;

/**
 * ShooterVelocityTest
 * --------------------
 * Bare-bones test OpMode for spinning up your re-geared shooter motor and reading its
 * live encoder velocity, so you can find the right speed for launching pollen into the HIVE.
 *
 * Controls (gamepad1):
 *   A -> run motor forward at TEST_POWER
 *   B -> run motor in reverse at TEST_POWER
 *   X -> stop motor
 *   Right bumper / Left bumper -> nudge TEST_POWER up/down while testing (optional, see below)
 *
 * HOW TO USE
 *  1. Paste as its own file: ShooterVelocityTest.java
 *  2. Set SHOOTER_MOTOR_NAME below to match your hardware config.
 *  3. Run it, hold A, watch the "Velocity (ticks/sec)" telemetry while it spins up to find
 *     the speed that actually launches pollen the right distance. Write that number down -
 *     that's what you'll use as a target velocity in your real shooter code later.
 */
@TeleOp(name = "Shooter Velocity Test", group = "Diagnostic")
public class ShooterVelocityTest extends LinearOpMode {

    private static final String SHOOTER_MOTOR_NAME = "shooterMotor";
    private static final double TEST_POWER_STEP = 0.05; // how much bumpers nudge power per press

    private DcMotorEx shooterMotor;
    private double testPower = 0.6; // starting power - adjust with bumpers once running
    private boolean lastRightBumper = false, lastLeftBumper = false;

    @Override
    public void runOpMode() {
        shooterMotor = hardwareMap.get(DcMotorEx.class, SHOOTER_MOTOR_NAME);
        shooterMotor.setDirection(DcMotorEx.Direction.FORWARD); // flip to REVERSE if it spins backward from what you expect
        shooterMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT); // let it spin down freely, not brake-slam
        shooterMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        shooterMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER); // we're reading velocity, not commanding it via PID here

        telemetry.addLine("Ready. A = forward, B = reverse, X = stop.");
        telemetry.addLine("Bumpers nudge test power up/down while spinning.");
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {

            // Bumpers adjust the test power (edge-triggered so holding doesn't spam-adjust)
            boolean rb = gamepad1.right_bumper, lb = gamepad1.left_bumper;
            if (rb && !lastRightBumper) testPower = Math.min(1.0, testPower + TEST_POWER_STEP);
            if (lb && !lastLeftBumper) testPower = Math.max(0.0, testPower - TEST_POWER_STEP);
            lastRightBumper = rb;
            lastLeftBumper = lb;

            if (gamepad1.a) {
                shooterMotor.setPower(testPower);
            } else if (gamepad1.b) {
                shooterMotor.setPower(-testPower);
            } else if (gamepad1.x) {
                shooterMotor.setPower(0);
            }
            // If none of A/B/X are pressed, motor keeps doing whatever it was last told -
            // press X explicitly to stop it rather than just releasing A/B.

            telemetry.addData("Test power", "%.2f", testPower);
            telemetry.addData("Velocity (ticks/sec)", "%.1f", shooterMotor.getVelocity());
            telemetry.addData("Encoder position", shooterMotor.getCurrentPosition());
            telemetry.update();
        }
    }
}
