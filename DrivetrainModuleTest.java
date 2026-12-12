package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;

/**
 * DrivetrainModuleTest
 * ---------------------
 * Normal mecanum driving TeleOp for the 4-motor drivetrain.
 * Top view, robot facing forward: LF = left front, LB = left back, RF = right front, RB = right back.
 *
 * Controls (gamepad1):
 *   Left stick up/down    -> drive forward / backward
 *   Left stick left/right -> strafe left / right
 *   Right stick left/right -> turn left / right
 *
 * IF SOMETHING IS BACKWARD
 *  - A wheel spins the wrong way: flip that motor's direction in the EDIT section.
 *  - Strafe is backward: set STRAFE_SIGN to -1 (or back to 1).
 *  - Turning is backward: set TURN_SIGN to -1 (or back to 1).
 */
@TeleOp(name = "Drivetrain Module Test", group = "Diagnostic")
public class DrivetrainModuleTest extends LinearOpMode {

    // ============ EDIT THESE ============
    private static final String LF_MOTOR_NAME = "lfMotor"; // must match your hardware config
    private static final String LB_MOTOR_NAME = "lbMotor";
    private static final String RF_MOTOR_NAME = "rfMotor";
    private static final String RB_MOTOR_NAME = "rbMotor";

    // Left motors face the opposite way, so they usually need REVERSE.
    private static final DcMotorSimple.Direction LF_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction LB_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction RF_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction RB_DIRECTION = DcMotorSimple.Direction.FORWARD;

    private static final double STRAFE_SIGN = 1;  // set to -1 if strafing goes the wrong way
    private static final double TURN_SIGN = 1;    // set to -1 if turning goes the wrong way
    private static final double SPEED_SCALE = 1.0; // lower (like 0.6) for slow testing
    // ====================================

    @Override
    public void runOpMode() {
        DcMotor lf = hardwareMap.get(DcMotor.class, LF_MOTOR_NAME);
        DcMotor lb = hardwareMap.get(DcMotor.class, LB_MOTOR_NAME);
        DcMotor rf = hardwareMap.get(DcMotor.class, RF_MOTOR_NAME);
        DcMotor rb = hardwareMap.get(DcMotor.class, RB_MOTOR_NAME);

        lf.setDirection(LF_DIRECTION);
        lb.setDirection(LB_DIRECTION);
        rf.setDirection(RF_DIRECTION);
        rb.setDirection(RB_DIRECTION);

        DcMotor[] all = {lf, lb, rf, rb};
        for (DcMotor m : all) {
            m.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
            m.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            m.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        telemetry.addLine("Ready. Left stick = drive + strafe, right stick = turn.");
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {
            double drive = -gamepad1.left_stick_y;                 // up = forward
            double strafe = STRAFE_SIGN * -gamepad1.left_stick_x;  // right stick-push = strafe right
            double turn = TURN_SIGN * -gamepad1.right_stick_x;     // right stick-push = turn right

            // Mecanum mixing (strafe and turn here are positive = left)
            double lfP = drive - strafe - turn;
            double rfP = drive + strafe + turn;
            double lbP = drive + strafe - turn;
            double rbP = drive - strafe + turn;

            // Keep the ratios the same if any value goes over 1
            double max = Math.max(1.0, Math.max(Math.max(Math.abs(lfP), Math.abs(rfP)),
                    Math.max(Math.abs(lbP), Math.abs(rbP))));
            lfP = lfP / max * SPEED_SCALE;
            rfP = rfP / max * SPEED_SCALE;
            lbP = lbP / max * SPEED_SCALE;
            rbP = rbP / max * SPEED_SCALE;

            lf.setPower(lfP);
            lb.setPower(lbP);
            rf.setPower(rfP);
            rb.setPower(rbP);

            telemetry.addData("Drive / Strafe / Turn", "%.2f / %.2f / %.2f", drive, strafe, turn);
            telemetry.addData("LF / RF", "%.2f / %.2f", lfP, rfP);
            telemetry.addData("LB / RB", "%.2f / %.2f", lbP, rbP);
            telemetry.update();
        }

        for (DcMotor m : all) m.setPower(0);
    }
}
