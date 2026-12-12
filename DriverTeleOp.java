package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.util.Range;

/**
 * Basic mecanum TeleOp, reusing MecanumOdometryRobot's moveRobot() so the wheel
 * mixing math (and motor names/directions) stays identical between auto and teleop.
 * Also drives a goBILDA 4-stage Viper Slide on a yellow jacket motor + encoder.
 *
 * Controls (gamepad1):
 *   Left stick Y  -> drive forward/back
 *   Left stick X  -> strafe left/right
 *   Right stick X -> turn left/right
 *   Right trigger -> viper slide UP while held (manual)
 *   Left trigger  -> viper slide DOWN while held (manual)
 *   D-pad Up      -> viper slide to HIGH preset
 *   D-pad Right   -> viper slide to MID preset
 *   D-pad Down    -> viper slide to LOW preset (all the way down)
 *
 * Paste as a separate file in OnBot Java: DriverTeleOp.java
 */
@TeleOp(name = "Driver TeleOp")
public class DriverTeleOp extends LinearOpMode {

    // Turn down if turning feels too twitchy/sensitive
    static double TURN_SENSITIVITY = 0.8;
    // Overall speed cap - lower this for a "slow mode" build, or wire it to a button (see below)
    static double SPEED_LIMIT = 1.0;

    // ================= VIPER SLIDE CONFIG - EDIT THESE =================
    // Hardware config name for the slide's yellow jacket motor (with encoder cable plugged in).
    static final String VIPER_MOTOR_NAME = "viperMotor";

    // Encoder tick presets for each dpad position. MEASURE THESE on your robot:
    // run the slide manually (or push it by hand with the motor unpowered) to each position
    // and read getCurrentPosition() in telemetry, then plug those numbers in here.
    static int VIPER_LOW_POS = 0;      // all the way down
    static int VIPER_MID_POS = 900;    // placeholder - measure and replace
    static int VIPER_HIGH_POS = 2100;  // placeholder - measure and replace

    // Soft limits so manual trigger control can't drive the slide past its physical travel
    // even without a preset - set these to a little beyond LOW/HIGH once measured.
    static int VIPER_MIN_POS = 0;
    static int VIPER_MAX_POS = 2200;

    static double VIPER_MANUAL_POWER = 0.8; // max speed for trigger-controlled manual movement
    static double VIPER_PRESET_POWER = 1.0; // speed used when driving to a dpad preset
    static double TRIGGER_DEADZONE = 0.05;  // ignore tiny/accidental trigger presses
    // =====================================================================

    private DcMotorEx viperMotor;
    private boolean lastDpadUp = false, lastDpadRight = false, lastDpadDown = false;
    private boolean viperInManualMode = true; // starts in manual (no preset commanded yet)

    @Override
    public void runOpMode() {
        MecanumOdometryRobot robot = new MecanumOdometryRobot(this);
        robot.initialize(false); // false = skip auto telemetry spam during teleop

        viperMotor = hardwareMap.tryGet(DcMotorEx.class, VIPER_MOTOR_NAME);   // no viper slide seen on the v2 robot
        if (viperMotor != null) {
            viperMotor.setDirection(DcMotorEx.Direction.FORWARD); // flip to REVERSE if slide moves backward from what you expect
            viperMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            viperMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
            viperMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        waitForStart();
        if (isStopRequested()) return;

        while (opModeIsActive()) {

            // ---- Drivetrain (unchanged) ----
            double drive  = -gamepad1.left_stick_y;
            double strafe = -gamepad1.left_stick_x;
            double turn   = -gamepad1.right_stick_x * TURN_SENSITIVITY;

            drive  *= SPEED_LIMIT;
            strafe *= SPEED_LIMIT;
            turn   *= SPEED_LIMIT;

            robot.moveRobot(drive, strafe, turn);

            // ---- Viper slide ----
            if (viperMotor != null) handleViperSlide();

            telemetry.addData("Drive", "%.2f", drive);
            telemetry.addData("Strafe", "%.2f", strafe);
            telemetry.addData("Turn", "%.2f", turn);
            telemetry.addData("Viper pos", viperMotor == null ? "not in config" : viperMotor.getCurrentPosition());
            telemetry.addData("Viper mode", viperInManualMode ? "manual" : "preset");
            telemetry.update();
        }
    }

    private void handleViperSlide() {
        double up = gamepad1.right_trigger;
        double down = gamepad1.left_trigger;

        boolean dpadUpPressed = gamepad1.dpad_up && !lastDpadUp;
        boolean dpadRightPressed = gamepad1.dpad_right && !lastDpadRight;
        boolean dpadDownPressed = gamepad1.dpad_down && !lastDpadDown;
        lastDpadUp = gamepad1.dpad_up;
        lastDpadRight = gamepad1.dpad_right;
        lastDpadDown = gamepad1.dpad_down;

        if (up > TRIGGER_DEADZONE || down > TRIGGER_DEADZONE) {
            // Manual trigger control takes priority over any preset movement.
            if (viperMotor.getMode() != DcMotor.RunMode.RUN_WITHOUT_ENCODER) {
                viperMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
            }
            viperInManualMode = true;

            double power = (up - down) * VIPER_MANUAL_POWER;
            int pos = viperMotor.getCurrentPosition();

            // Soft limits: stop driving further once past the travel range, but still allow
            // moving back the other way if it's already past a limit somehow.
            if (pos >= VIPER_MAX_POS && power > 0) power = 0;
            if (pos <= VIPER_MIN_POS && power < 0) power = 0;

            viperMotor.setPower(power);

        } else if (dpadUpPressed) {
            goToViperPosition(VIPER_HIGH_POS);
        } else if (dpadRightPressed) {
            goToViperPosition(VIPER_MID_POS);
        } else if (dpadDownPressed) {
            goToViperPosition(VIPER_LOW_POS);

        } else if (viperInManualMode) {
            // No trigger input and no new preset command - hold position with brake (zero
            // power in RUN_WITHOUT_ENCODER mode relies on ZeroPowerBehavior.BRAKE above).
            viperMotor.setPower(0);
        }
        // else: currently running to a preset (RUN_TO_POSITION) - leave it alone, the motor's
        // own internal control loop drives it there and holds once it arrives.
    }

    private void goToViperPosition(int targetTicks) {
        targetTicks = (int) Range.clip(targetTicks, VIPER_MIN_POS, VIPER_MAX_POS);
        viperMotor.setTargetPosition(targetTicks);
        viperMotor.setMode(DcMotor.RunMode.RUN_TO_POSITION);
        viperMotor.setPower(VIPER_PRESET_POWER);
        viperInManualMode = false;
    }
}
