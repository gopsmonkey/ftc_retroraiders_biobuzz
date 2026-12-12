package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.Servo;

@TeleOp(name = "Main TeleOp", group = "Main")
public class MainTeleOp extends LinearOpMode {

    private static final String INTAKE_MOTOR_NAME = "intakeMotor";
    private static final String SHOOTER_MOTOR_NAME = "shooterMotor";
    private static final String FLOWER_SERVO_1_NAME = "flowerServo1";
    private static final String FLOWER_SERVO_2_NAME = "flowerServo2";

    private static final DcMotorSimple.Direction LF_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction LB_DIRECTION = DcMotorSimple.Direction.REVERSE;
    private static final DcMotorSimple.Direction RF_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction RB_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction INTAKE_DIRECTION = DcMotorSimple.Direction.FORWARD;
    private static final DcMotorSimple.Direction SHOOTER_DIRECTION = DcMotorSimple.Direction.FORWARD;

    private static final double STRAFE_SIGN = 1;
    private static final double TURN_SIGN = 1;
    private static final double SPEED_SCALE = 1.0;

    private static final double INTAKE_POWER = 1.0;
    private static final double SHOOTER_VELOCITY = ShooterConfig.SHOOTER_SIGN * ShooterConfig.PRESET_MID;

    private static final Servo.Direction FLOWER_SERVO_1_DIRECTION = Servo.Direction.FORWARD;
    private static final Servo.Direction FLOWER_SERVO_2_DIRECTION = Servo.Direction.REVERSE;
    private static final double FLOWER_SERVO_1_UP = 0.0;
    private static final double FLOWER_SERVO_1_DOWN = 0.5;
    private static final double FLOWER_SERVO_2_UP = 0.0;
    private static final double FLOWER_SERVO_2_DOWN = 0.5;

    @Override
    public void runOpMode() {
        DcMotor lf = RobotConfig.driveMotor(hardwareMap, RobotConfig.LF);
        DcMotor lb = RobotConfig.driveMotor(hardwareMap, RobotConfig.LB);
        DcMotor rf = RobotConfig.driveMotor(hardwareMap, RobotConfig.RF);
        DcMotor rb = RobotConfig.driveMotor(hardwareMap, RobotConfig.RB);
        DcMotor intake = hardwareMap.get(DcMotor.class, INTAKE_MOTOR_NAME);
        DcMotorEx shooter = hardwareMap.get(DcMotorEx.class, SHOOTER_MOTOR_NAME);
        Servo flower1 = hardwareMap.tryGet(Servo.class, FLOWER_SERVO_1_NAME);
        Servo flower2 = hardwareMap.tryGet(Servo.class, FLOWER_SERVO_2_NAME);

        lf.setDirection(LF_DIRECTION);
        lb.setDirection(LB_DIRECTION);
        rf.setDirection(RF_DIRECTION);
        rb.setDirection(RB_DIRECTION);
        intake.setDirection(INTAKE_DIRECTION);
        shooter.setDirection(SHOOTER_DIRECTION);
        if (flower1 != null) flower1.setDirection(FLOWER_SERVO_1_DIRECTION);   // none seen on the v2 robot
        if (flower2 != null) flower2.setDirection(FLOWER_SERVO_2_DIRECTION);

        DcMotor[] driveMotors = {lf, lb, rf, rb};
        for (DcMotor m : driveMotors) {
            m.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
            m.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            m.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        intake.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        shooter.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        shooter.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        shooter.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        double intakePower = 0;
        boolean shooterOn = false;
        boolean flowerDown = false;

        telemetry.addLine("Ready.");
        telemetry.addLine("Dpad up/down/left = intake in/out/stop");
        telemetry.addLine("RB/LB = shooter on/off | A = drop flower intake | X or Y = lift it");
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

            if (gamepad1.dpad_up) {
                intakePower = INTAKE_POWER;
            } else if (gamepad1.dpad_down) {
                intakePower = -INTAKE_POWER;
            } else if (gamepad1.dpad_left) {
                intakePower = 0;
            }
            intake.setPower(intakePower);

            if (gamepad1.right_bumper) {
                shooterOn = true;
            } else if (gamepad1.left_bumper) {
                shooterOn = false;
            }
            if (shooterOn) {
                shooter.setVelocity(SHOOTER_VELOCITY);
            } else {
                shooter.setPower(0);
            }

            if (gamepad1.a) {
                flowerDown = true;
            } else if (gamepad1.x || gamepad1.y) {
                flowerDown = false;
            }
            if (flower1 != null) flower1.setPosition(flowerDown ? FLOWER_SERVO_1_DOWN : FLOWER_SERVO_1_UP);
            if (flower2 != null) flower2.setPosition(flowerDown ? FLOWER_SERVO_2_DOWN : FLOWER_SERVO_2_UP);

            telemetry.addData("Drive / Strafe / Turn", "%.2f / %.2f / %.2f", drive, strafe, turn);
            telemetry.addData("Intake power", "%.2f", intakePower);
            telemetry.addData("Shooter", shooterOn ? "ON" : "OFF");
            telemetry.addData("Shooter velocity", "%.0f / %.0f", shooter.getVelocity(), SHOOTER_VELOCITY);
            telemetry.addData("Flower intake", flowerDown ? "DOWN" : "UP");
            telemetry.update();
        }

        for (DcMotor m : driveMotors) m.setPower(0);
        intake.setPower(0);
        shooter.setPower(0);
    }
}
