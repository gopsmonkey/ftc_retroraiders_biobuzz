package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.IMU;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.Range;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;

/**
 * Competition AUTO: drive off the wall, shoot the 4 preloads into the raised cell, optionally PARK. No turret.
 *
 * START (back touching the wall, intake and launcher facing the HIVE, launcher in line with our cell):
 *   BLUE = tile D6, against the FAR wall.        RED = tile C1, against the AUDIENCE wall.
 * These are the only sides where the raised cell faces the robot. The field is the same turned half way round,
 * so one program works for both alliances. Nothing has to be changed between them.
 *
 * During INIT, gamepad1 changes the plan. The numbers stay until the robot is powered off or the code is rebuilt:
 *   d-pad left / right = plan        d-pad up / down = shooting spot, inches off the wall
 *   bumpers = shooter speed -/+25    Y / A = wait before moving, +/-1 s
 */
@Autonomous(name = "Comp Auto", group = "Match", preselectTeleOp = "BioBuzz TeleOp")
public class CompAuto extends LinearOpMode {

    // ---------------- TUNE: the values it starts with ----------------
    static final int SHOOT = 0, SHOOT_AND_PARK = 1, LEAVE_ONLY = 2;
    static int plan = SHOOT;
    /** Inches from the wall to the back of the robot when it shoots. Use the spot where TeleOp hits. */
    static double shootSpotIn = 12;
    static double shootSpeed = ShooterConfig.PRESET_MID;
    static double waitS = 0;

    private static final double FEED_TIME_S = 7.0;       // long enough for all 4 balls
    private static final double SPINUP_TIMEOUT_S = 3.0;  // not at speed by then: shoot anyway
    private static final double GATE_STUCK_S = 2.0;      // wheel off target this long while feeding: shoot anyway
    private static final double DRIVE_POWER = 0.4;
    private static final double PARK_POWER = 0.5;
    private static final double MAX_SHOOT_SPOT_IN = 26;  // further and the robot's front is under the HIVE

    // PARK, from the shooting spot: sideways clear of the HIVE, along it, then sideways into our LOADING ZONE.
    private static final double PARK_SIDE_1_IN = 28;
    private static final double PARK_ALONG_IN = 97;      // measured from the wall; the shooting spot is subtracted
    private static final double PARK_SIDE_2_IN = 15;

    // Only used if the odometry pods don't count: inches per second at full power.
    private static final double FORWARD_IN_PER_S = 60;
    private static final double STRAFE_IN_PER_S = 48;

    private static final double TURN_GAIN = 0.018;       // same as MecanumOdometryRobot
    private static final String[] PLAN_NAMES = {"SHOOT + LEAVE", "SHOOT + LEAVE + PARK", "LEAVE ONLY"};

    private DcMotor lf, lb, rf, rb, yPod, xPod;
    private IMU imu;
    private ShooterController shooter;
    private boolean podsDead = false;                    // only for the warning on the screen

    @Override
    public void runOpMode() {
        ShooterController.enableBulkCaching(hardwareMap);
        shooter = new ShooterController(hardwareMap);
        shooter.setIntakeRequest(ShooterController.IntakeRequest.OFF);

        lf = driveMotor(RobotConfig.LF, DcMotorSimple.Direction.REVERSE);
        lb = driveMotor(RobotConfig.LB, DcMotorSimple.Direction.REVERSE);
        rf = driveMotor(RobotConfig.RF, DcMotorSimple.Direction.FORWARD);
        rb = driveMotor(RobotConfig.RB, DcMotorSimple.Direction.FORWARD);
        yPod = RobotConfig.driveMotor(hardwareMap, RobotConfig.Y_POD);
        xPod = RobotConfig.driveMotor(hardwareMap, RobotConfig.X_POD);
        imu = hardwareMap.get(IMU.class, "imu");
        imu.initialize(RobotConfig.imuParameters());

        chooseDuringInit();
        if (isStopRequested()) return;

        imu.resetYaw();
        ElapsedTime t = new ElapsedTime();
        while (opModeIsActive() && t.seconds() < waitS) show("waiting for partner");

        if (plan == LEAVE_ONLY) {
            go(Math.max(shootSpotIn, 6), 0, DRIVE_POWER, "leaving");
        } else {
            shooter.spinUp(shootSpeed);                      // spins up while driving
            go(shootSpotIn, 0, DRIVE_POWER, "driving to the shooting spot");
            shootPreloads();
            if (shootSpotIn < 6) go(6 - shootSpotIn, 0, DRIVE_POWER, "leaving");
            if (plan == SHOOT_AND_PARK) {
                go(0, PARK_SIDE_1_IN, PARK_POWER, "park 1/3");
                go(PARK_ALONG_IN - Math.max(shootSpotIn, 6), 0, PARK_POWER, "park 2/3");
                go(0, PARK_SIDE_2_IN, PARK_POWER, "park 3/3");
            }
        }

        power(0, 0, 0);
        shooter.shutdown();
        while (opModeIsActive()) show("done");               // everything stays off until TELEOP (G403)
    }

    private void chooseDuringInit() {
        boolean last = false;
        while (!isStarted() && !isStopRequested()) {
            boolean any = gamepad1.dpad_left || gamepad1.dpad_right || gamepad1.dpad_up || gamepad1.dpad_down
                    || gamepad1.left_bumper || gamepad1.right_bumper || gamepad1.y || gamepad1.a;
            if (any && !last) {
                if (gamepad1.dpad_right) plan = (plan + 1) % 3;
                if (gamepad1.dpad_left) plan = (plan + 2) % 3;
                if (gamepad1.dpad_up) shootSpotIn += 1;
                if (gamepad1.dpad_down) shootSpotIn -= 1;
                if (gamepad1.right_bumper) shootSpeed += 25;
                if (gamepad1.left_bumper) shootSpeed -= 25;
                if (gamepad1.y) waitS += 1;
                if (gamepad1.a) waitS -= 1;
                shootSpotIn = Range.clip(shootSpotIn, 0, MAX_SHOOT_SPOT_IN);
                shootSpeed = Range.clip(shootSpeed, 0, ShooterConfig.maxTarget());
                waitS = Range.clip(waitS, 0, 10);
            }
            last = any;

            telemetry.addLine("BLUE: tile D6, back on the FAR wall.  RED: tile C1, back on the AUDIENCE wall.");
            telemetry.addLine("Launcher faces the HIVE, in line with our raised cell.");
            telemetry.addData("PLAN (d-pad left/right)", PLAN_NAMES[plan]);
            telemetry.addData("Shoot from (d-pad up/down)", "%.0f in off the wall", shootSpotIn);
            telemetry.addData("Shooter speed (bumpers)", "%.0f", shootSpeed);
            telemetry.addData("Wait first (Y/A)", "%.0f s", waitS);
            telemetry.addData("PIDF on hub", shooter.hubPidfMatches() ? "OK" : "MISMATCH, re-init!");
            telemetry.addData("Battery", "%.2f V %s", shooter.getVoltage(), shooter.getVoltage() < 12.5 ? "<- swap it" : "OK");
            telemetry.addData("Pods Y / X (push the robot, they must change)", "%d / %d",
                    RobotConfig.yPodTicks(yPod), RobotConfig.xPodTicks(xPod));
            telemetry.addData("Heading (turn the robot, it must change)", "%.0f", yaw());
            telemetry.update();
            idle();
        }
    }

    private void shootPreloads() {
        ElapsedTime t = new ElapsedTime();
        shooter.setGateEnabled(true);
        while (opModeIsActive() && !shooter.isAtSpeed() && t.seconds() < SPINUP_TIMEOUT_S) show("spinning up");

        shooter.setIntakeRequest(ShooterController.IntakeRequest.IN);   // same gated feed as RT in TeleOp
        t.reset();
        ElapsedTime sinceAtSpeed = new ElapsedTime();
        if (!shooter.isAtSpeed()) shooter.setGateEnabled(false);
        while (opModeIsActive() && t.seconds() < FEED_TIME_S) {
            if (shooter.isAtSpeed()) sinceAtSpeed.reset();
            if (sinceAtSpeed.seconds() > GATE_STUCK_S) shooter.setGateEnabled(false);
            show("shooting");
        }
        shooter.setIntakeRequest(ShooterController.IntakeRequest.OFF);
        shooter.stop();
        shooter.setGateEnabled(true);
    }

    /**
     * Drives straight forward OR straight left (+) without turning. Measures with both pods together, so a pod that
     * counts backwards or two swapped pod cables don't matter. If the pods don't count at all, it goes by time.
     */
    private void go(double forwardIn, double leftIn, double maxPower, String step) {
        double inches = Math.hypot(forwardIn, leftIn);
        if (inches < 0.5) return;
        boolean strafing = leftIn != 0;
        double minPower = strafing ? 0.3 : 0.18;
        double speed = strafing ? STRAFE_IN_PER_S : FORWARD_IN_PER_S;
        double timeoutS = 2 + inches / (maxPower * speed * 0.4);
        int y0 = RobotConfig.yPodTicks(yPod), x0 = RobotConfig.xPodTicks(xPod);
        double timedIn = 0, lastS = 0;
        boolean timed = false;
        ElapsedTime t = new ElapsedTime();

        while (opModeIsActive() && t.seconds() < timeoutS) {
            double now = t.seconds();
            double podIn = Math.hypot(RobotConfig.yPodTicks(yPod) - y0, RobotConfig.xPodTicks(xPod) - x0)
                    * RobotConfig.ODOM_INCHES_PER_COUNT;
            if (now > 0.5 && podIn < 0.25) timed = podsDead = true;
            double left = inches - (timed ? timedIn : podIn);
            if (left <= 0.5) break;

            double p = Math.min(maxPower, Math.max(minPower, left * 0.035));   // slow down near the end
            p = Math.min(p, minPower + now);                                   // and start gently
            timedIn += p * speed * (now - lastS);
            lastS = now;
            power(p * forwardIn / inches, p * leftIn / inches, Range.clip(-yaw() * TURN_GAIN, -0.25, 0.25));
            telemetry.addData("Distance", "%.1f of %.0f in%s", inches - left, inches, timed ? "  (by time)" : "");
            show(step);
        }
        power(0, 0, 0);
        t.reset();
        while (opModeIsActive() && t.seconds() < 0.2) show(step);              // let it stop
    }

    private void show(String step) {
        shooter.update();
        telemetry.addData("Step", step);
        if (podsDead) telemetry.addLine("PODS ARE NOT COUNTING: check the LF and LB encoder ports");
        telemetry.addData("Heading", "%.1f", yaw());
        shooter.addTelemetry(telemetry);
        telemetry.update();
    }

    private void power(double forward, double left, double turn) {
        double a = forward - left - turn, b = forward + left - turn, c = forward + left + turn, d = forward - left + turn;
        double max = Math.max(1, Math.max(Math.max(Math.abs(a), Math.abs(b)), Math.max(Math.abs(c), Math.abs(d))));
        lf.setPower(a / max);
        lb.setPower(b / max);
        rf.setPower(c / max);
        rb.setPower(d / max);
    }

    private double yaw() { return imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES); }

    private DcMotor driveMotor(String[] names, DcMotorSimple.Direction direction) {
        DcMotor m = RobotConfig.driveMotor(hardwareMap, names);
        m.setDirection(direction);
        m.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        m.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);      // the pods are plugged into two of these ports
        return m;
    }
}
