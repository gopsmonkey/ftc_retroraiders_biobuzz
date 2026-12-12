package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

@TeleOp(name = "Turret Aim Test", group = "Diagnostic")
public class TurretAimTest extends LinearOpMode {

    @Override
    public void runOpMode() {
        MecanumOdometryRobot robot = new MecanumOdometryRobot(this);
        robot.initialize(false);
        TurretAimer turret = new TurretAimer(hardwareMap);

        while (!isStarted() && !isStopRequested()) {
            telemetry.addLine("Point the launcher straight forward (over the intake) BEFORE pressing INIT.");
            telemetry.addLine("Left stick drive/strafe, right stick turn. A = aim at hive, B = turret forward.");
            telemetry.addData("Turret raw ticks", turret.getRawTicks());
            telemetry.update();
            idle();
        }
        if (isStopRequested()) return;

        robot.resetHeading();
        robot.resetFieldPose(RobotConfig.START_X, RobotConfig.START_Y, RobotConfig.START_HEADING_DEG);
        boolean aiming = true;

        while (opModeIsActive()) {
            robot.readSensors();

            double drive = -gamepad1.left_stick_y;
            double strafe = -gamepad1.left_stick_x;
            double turn = -gamepad1.right_stick_x;
            robot.moveRobot(drive, strafe, turn);

            if (gamepad1.a) aiming = true;
            if (gamepad1.b) aiming = false;

            if (aiming) {
                turret.aimAt(robot.fieldX, robot.fieldY, robot.getHeading(), RobotConfig.BLUE_HIVE_X,
                        RobotConfig.blueCellY(RobotConfig.START_WITH_SCORING_CELL_UP));
            } else {
                turret.holdForward();
            }

            telemetry.addData("Robot", "x %.1f  y %.1f  heading %.1f", robot.fieldX, robot.fieldY, robot.getHeading());
            telemetry.addData("Mode", aiming ? "AIMING at hive" : "FORWARD");
            telemetry.addData("Turret target / actual", "%.1f / %.1f deg", turret.getCommandedDeg(), turret.getTurretAngleDeg());
            telemetry.addData("Error", "%.1f deg %s", turret.getErrorDeg(), turret.isAimed(2) ? "(AIMED)" : "");
            telemetry.addData("Turret raw ticks", turret.getRawTicks());
            if (turret.atLimit()) telemetry.addLine("Hive is behind the turret limit: rotate the robot");
            telemetry.update();
        }

        turret.stop();
        robot.stopRobot();
    }
}
