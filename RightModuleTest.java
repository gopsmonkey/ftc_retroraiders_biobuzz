package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;

/**
 * RightModuleTest
 * ----------------
 * Checks that the RIGHT side drive module (2 motors) is chained to the wheels correctly.
 * Top view, robot facing forward: RF = right front, RB = right back.
 *
 * Controls (gamepad1):
 *   Left stick Y -> drive BOTH motors together (push up = both wheels should roll FORWARD)
 *   Y (hold)     -> RF motor only, forward
 *   A (hold)     -> RB motor only, forward
 *   Dpad up (hold)   -> both forward at TEST_POWER
 *   Dpad down (hold) -> both backward at TEST_POWER
 *
 * WHAT TO LOOK FOR
 *  - Push the stick up: both wheels should roll toward the FRONT of the robot.
 *  - If one wheel goes backward, flip its direction in the EDIT section below.
 *  - Y and A let you check which motor drives which wheel (RF should move the front wheel,
 *    RB should move the back wheel). If they are swapped, the names in your config are swapped.
 *  - Telemetry shows each encoder: it should go UP when the wheel rolls forward.
 */
@TeleOp(name = "Right Module Test", group = "Diagnostic")
public class RightModuleTest extends LinearOpMode {

    // ============ EDIT THESE ============
    private static final String RF_MOTOR_NAME = "rfMotor"; // must match your hardware config
    private static final String RB_MOTOR_NAME = "rbMotor"; // must match your hardware config
    private static final double TEST_POWER = 0.4;          // power for the buttons

    // Flip to REVERSE if that wheel rolls backward when it should go forward
    private static final DcMotorSimple.Direction RF_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction RB_DIRECTION = DcMotorSimple.Direction.FORWARD;
    // ====================================

    @Override
    public void runOpMode() {
        DcMotor rf = hardwareMap.get(DcMotor.class, RF_MOTOR_NAME);
        DcMotor rb = hardwareMap.get(DcMotor.class, RB_MOTOR_NAME);

        rf.setDirection(RF_DIRECTION);
        rb.setDirection(RB_DIRECTION);

        rf.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        rb.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        rf.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        rb.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        rf.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        rb.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        telemetry.addLine("Right module test ready.");
        telemetry.addLine("Stick up = both forward | Y = RF only | A = RB only");
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {
            double rfPower = 0;
            double rbPower = 0;

            if (gamepad1.y) {
                rfPower = TEST_POWER;            // RF alone
            } else if (gamepad1.a) {
                rbPower = TEST_POWER;            // RB alone
            } else if (gamepad1.dpad_up) {
                rfPower = TEST_POWER;
                rbPower = TEST_POWER;
            } else if (gamepad1.dpad_down) {
                rfPower = -TEST_POWER;
                rbPower = -TEST_POWER;
            } else {
                double stick = -gamepad1.left_stick_y; // up on the stick = positive
                rfPower = stick;
                rbPower = stick;
            }

            rf.setPower(rfPower);
            rb.setPower(rbPower);

            telemetry.addData("RF power", "%.2f", rfPower);
            telemetry.addData("RB power", "%.2f", rbPower);
            telemetry.addData("RF encoder", rf.getCurrentPosition());
            telemetry.addData("RB encoder", rb.getCurrentPosition());
            telemetry.update();
        }

        rf.setPower(0);
        rb.setPower(0);
    }
}
