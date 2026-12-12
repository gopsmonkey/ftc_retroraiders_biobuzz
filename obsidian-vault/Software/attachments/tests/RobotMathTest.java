package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.IMU;
import com.qualcomm.robotcore.hardware.QuaternionBasedImuHelper;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.AngularVelocity;
import org.firstinspires.ftc.robotcore.external.navigation.Quaternion;
import org.firstinspires.ftc.robotcore.external.navigation.YawPitchRollAngles;

/** Laptop tests: the real RobotConfig / turret / odometry classes against a simulated robot. No hardware needed. */
public class RobotMathTest {

    // ---- simulated robot: true pose, and pods where the photos show them (y_pod 3.91 right, x_pod 3.31 ahead) ----
    static final double TRUE_Y_POD_LEFT = -3.91, TRUE_X_POD_FWD = 3.31, TICKS_PER_IN = 1 / 0.0019789;
    static double x, y, h, yPodIn, xPodIn, imuZero;   // h in radians
    static final Map<String, Object> devices = new HashMap<>();
    static final Map<String, Double> power = new HashMap<>();
    static final Map<String, Integer> target = new HashMap<>();
    static boolean liveDrive = false;
    /** true = the configuration calls the drive motors LF, LB, RF, RB. */
    static final boolean SHORT = Boolean.getBoolean("shortNames");
    static long lastNs;

    static void move(double fwd, double left, double turn) {
        int n = 40;
        for (int i = 0; i < n; i++) {
            double f = fwd / n, l = left / n, t = turn / n, mid = h + t / 2;
            x += f * Math.cos(mid) - l * Math.sin(mid);
            y += f * Math.sin(mid) + l * Math.cos(mid);
            h += t;
            yPodIn += f - TRUE_Y_POD_LEFT * t;
            xPodIn += l + TRUE_X_POD_FWD * t;
        }
    }
    /** Wheel powers -> body motion. Power > 0 rolls that wheel forward. 60 in/s and 300 deg/s at full power. */
    static void simulate() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastNs) / 1e9);
        lastNs = now;
        if (!liveDrive) return;
        double lf = power.getOrDefault("lfMotor", 0.0), rf = power.getOrDefault("rfMotor", 0.0);
        double lb = power.getOrDefault("lbMotor", 0.0), rb = power.getOrDefault("rbMotor", 0.0);
        move((lf + rf + lb + rb) / 4 * 60 * dt, (-lf + rf + lb - rb) / 4 * 60 * dt,
                (-lf + rf - lb + rb) / 4 * Math.toRadians(300) * dt);
    }
    static void place(double nx, double ny, double deg) { x = nx; y = ny; h = Math.toRadians(deg); imuZero = h - 0.7; }

    static DcMotorEx motor(final String name) {
        final DcMotorSimple.Direction[] dir = {DcMotorSimple.Direction.FORWARD};
        return (DcMotorEx) Proxy.newProxyInstance(RobotMathTest.class.getClassLoader(), new Class[]{DcMotorEx.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "setDirection": dir[0] = (DcMotorSimple.Direction) a[0]; return null;
                case "getDirection": return dir[0];
                case "setPower": power.put(name.length() == 2 ? name.toLowerCase() + "Motor" : name, (Double) a[0]); return null;
                case "setTargetPosition": target.put(name, (Integer) a[0]); return null;
                case "getCurrentPosition":
                    // A pod may be plugged into a drive motor's port. The SDK flips the count of a REVERSE motor.
                    int flip = dir[0] == DcMotorSimple.Direction.REVERSE ? -1 : 1;
                    if (Arrays.asList(RobotConfig.Y_POD).contains(name)) { simulate(); return flip * (int) Math.round(yPodIn * TICKS_PER_IN); }
                    if (Arrays.asList(RobotConfig.X_POD).contains(name)) return flip * (int) Math.round(xPodIn * TICKS_PER_IN);
                    return target.getOrDefault(name, 0);   // turret: pretend it got there
                case "isBusy": return false;
                case "hashCode": return System.identityHashCode(p);
                case "equals": return p == a[0];
                case "toString": return name;
                default: return null;
            }
        });
    }
    static final IMU IMU_SIM = (IMU) Proxy.newProxyInstance(RobotMathTest.class.getClassLoader(), new Class[]{IMU.class}, (p, m, a) -> {
        switch (m.getName()) {
            case "initialize": return true;
            case "resetYaw": imuZero = h; return null;
            case "getRobotYawPitchRollAngles":
                return new YawPitchRollAngles(AngleUnit.DEGREES, AngleUnit.normalizeDegrees(Math.toDegrees(h - imuZero)), 0, 0, 0);
            case "getRobotAngularVelocity": return new AngularVelocity(AngleUnit.DEGREES, 0, 0, 0, 0);
            default: return null;
        }
    });
    static final Telemetry TELEMETRY = (Telemetry) Proxy.newProxyInstance(RobotMathTest.class.getClassLoader(), new Class[]{Telemetry.class},
            (p, m, a) -> m.getReturnType() == boolean.class ? (Object) true : null);

    static HardwareMap hw(final boolean shortNames) {
        return new HardwareMap(null, null) {
            @Override @SuppressWarnings("unchecked") public <T> T tryGet(Class<? extends T> c, String name) {
                if (c == IMU.class) return (T) IMU_SIM;
                boolean isShort = name.equals("LF") || name.equals("LB") || name.equals("RF") || name.equals("RB");
                boolean isLong = name.equals("lfMotor") || name.equals("lbMotor") || name.equals("rfMotor") || name.equals("rbMotor");
                if (isShort && !shortNames || isLong && shortNames) return null;
                if (!devices.containsKey(name)) devices.put(name, motor(name));
                return (T) devices.get(name);
            }
            @Override public <T> T get(Class<? extends T> c, String name) {
                T t = tryGet(c, name);
                if (t == null) throw new IllegalArgumentException("Unable to find " + name);
                return t;
            }
            @Override public <T> List<T> getAll(Class<? extends T> c) { return new ArrayList<>(); }
        };
    }

    static int failures = 0;
    static void check(boolean ok, String what) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failures++; }
    static boolean near(double a, double b, double tol) { return Math.abs(a - b) <= tol; }
    static void set(Object o, Class<?> c, String field, Object v) throws Exception { Field f = c.getDeclaredField(field); f.setAccessible(true); f.set(o, v); }
    static double num(Object o, String field) throws Exception { Field f = o.getClass().getDeclaredField(field); f.setAccessible(true); return f.getDouble(o); }
    static void call(Object o, String method) throws Exception { Method m = o.getClass().getDeclaredMethod(method); m.setAccessible(true); m.invoke(o); }

    /** Marks a LinearOpMode as started, the way the Driver Station would. */
    static void start(LinearOpMode op, HardwareMap map) throws Exception {
        op.hardwareMap = map;
        op.telemetry = TELEMETRY;
        for (Class<?> c = op.getClass(); c != Object.class; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields())
                if (f.getName().equals("isStarted")) { f.setAccessible(true); f.setBoolean(op, true); }
    }

    /** Odometry of one of the turret TeleOps: spin, push, and drive while spinning. Returns the worst error in inches. */
    static double teleOpOdometryError(LinearOpMode op) throws Exception {
        HardwareMap map = hw(SHORT);
        RobotConfig.driveMotor(map, RobotConfig.LF).setDirection(DcMotorSimple.Direction.REVERSE);   // as the TeleOps do
        RobotConfig.driveMotor(map, RobotConfig.LB).setDirection(DcMotorSimple.Direction.REVERSE);
        set(op, op.getClass(), "yPod", RobotConfig.driveMotor(map, RobotConfig.Y_POD));
        set(op, op.getClass(), "xPod", RobotConfig.driveMotor(map, RobotConfig.X_POD));
        set(op, op.getClass(), "imu", IMU_SIM);
        place(0, 0, 0);
        call(op, "resetPose");
        double sx = num(op, "fieldX"), sy = num(op, "fieldY"), sh = num(op, "heading");
        place(sx, sy, sh);
        call(op, "resetPose");
        double worst = 0;
        double[][] moves = {{0, 0, Math.PI}, {20, 0, 0}, {0, 15, 0}, {-30, 10, -2.5}, {25, -20, 4}};
        for (double[] m : moves)
            for (int i = 0; i < 50; i++) {
                move(m[0] / 50, m[1] / 50, m[2] / 50);
                call(op, "updateOdometry");
                worst = Math.max(worst, Math.hypot(num(op, "fieldX") - x, num(op, "fieldY") - y));
            }
        return worst;
    }

    public static void main(String[] args) throws Exception {
        newCodeTests();
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** {yaw change, pitch} the SDK reports for a 70 deg left spin, with the hub mounted as in the photos. */
    static double[] hubYaw(RevHubOrientationOnRobot.LogoFacingDirection logo, RevHubOrientationOnRobot.UsbFacingDirection usb) {
        QuaternionBasedImuHelper sdk = new QuaternionBasedImuHelper(new RevHubOrientationOnRobot(logo, usb));
        Quaternion hubOnRobot = new Quaternion(0.5f, 0.5f, 0.5f, 0.5f, 0);   // logo -> robot right, USB -> up
        Quaternion chip = hubOnRobot.multiply(QuaternionBasedImuHelper.quaternionFromZAxisRotation(-90, AngleUnit.DEGREES), 0);
        double[] yaw = new double[2];
        double pitch = 0;
        for (int i = 0; i < 2; i++) {
            final Quaternion raw = QuaternionBasedImuHelper.quaternionFromZAxisRotation(20 + 70 * i, AngleUnit.DEGREES).multiply(chip, 0);
            YawPitchRollAngles a = sdk.getRobotYawPitchRollAngles("test", () -> raw);
            yaw[i] = a.getYaw(AngleUnit.DEGREES);
            pitch = a.getPitch(AngleUnit.DEGREES);
        }
        return new double[]{AngleUnit.normalizeDegrees(yaw[1] - yaw[0]), pitch};
    }

    static void newCodeTests() throws Exception {
        // ---- field frame ----
        check(RobotConfig.tileX('A') == -60 && RobotConfig.tileX('F') == 60, "columns A..F run -60..+60 in X");
        check(RobotConfig.tileY(1) == -60 && RobotConfig.tileY(6) == 60, "rows 1..6 run -60..+60 in Y");
        // Derived from RobotConfig, so changing the start spot does not make these fail.
        boolean inCol = Math.abs(RobotConfig.START_X - RobotConfig.tileX(RobotConfig.START_COLUMN)) <= RobotConfig.TILE_IN / 2;
        boolean inRow = Math.abs(RobotConfig.START_Y - RobotConfig.tileY(RobotConfig.START_ROW)) <= RobotConfig.TILE_IN / 2;
        check(inCol && inRow, String.format("start: inside tile %c%d at (%.0f, %.0f), heading %.0f deg",
                RobotConfig.START_COLUMN, RobotConfig.START_ROW, RobotConfig.START_X, RobotConfig.START_Y, RobotConfig.START_HEADING_DEG));
        check(near(Math.abs(RobotConfig.START_Y) + RobotConfig.BACK_TO_CENTER_IN, RobotConfig.WALL_IN, 1e-9),
                "start: back touches the audience wall (G304.C)");

        // ---- HIVE, recomputed from the manual: arm 42.91/2 long, 30 deg, opening 14 tall, bottom edge at 53.5, pivot at 43.95 ----
        double c30 = Math.cos(Math.toRadians(30)), arm = 42.91 / 2;
        double below = (53.5 - 43.95 - arm * 0.5) / c30;           // floor of the cell relative to the pivot line
        double bottomY = arm * c30 - below * 0.5, topY = bottomY - 14 * 0.5, topZ = 53.5 + 14 * c30;
        check(near(topZ, 65.6, 0.1), String.format("cell opens outward: top edge works out to %.1f in (manual: 65.6)", topZ));
        check(near((bottomY + topY) / 2, RobotConfig.CELL_OPENING_Y, 0.1), String.format("cell opening center is %.1f in from the pivot line", (bottomY + topY) / 2));
        check(!RobotConfig.cellFacesRobot(RobotConfig.START_Y, true) && RobotConfig.cellFacesRobot(RobotConfig.START_Y, false),
                "from the start spot the far (up at start) cell faces away, the audience cell faces the robot");

        // ---- Control Hub: really on the right plate, logo out, USB up. Spin the robot 70 deg and ask the SDK for the yaw. ----
        double[] good = hubYaw(RevHubOrientationOnRobot.LogoFacingDirection.RIGHT, RevHubOrientationOnRobot.UsbFacingDirection.UP);
        double[] old = hubYaw(RevHubOrientationOnRobot.LogoFacingDirection.UP, RevHubOrientationOnRobot.UsbFacingDirection.FORWARD);
        check(near(good[0], 70, 0.5) && near(good[1], 0, 0.5), String.format("hub logo RIGHT / USB UP: a 70 deg spin reads %.1f deg, pitch %.1f", good[0], good[1]));
        check(near(Math.abs(old[1]), 90, 1), String.format("old setting (logo UP / USB FORWARD) is wrong: reads pitch %.0f on a flat floor, so yaw is undefined (read %.1f for a 70 deg spin)", old[1], old[0]));

        // ---- odometry in the two turret TeleOps ----
        double e1 = teleOpOdometryError(new BlueTurretTeleOp()), e2 = teleOpOdometryError(new TurretTeleOp());
        check(e1 < 0.3 && e2 < 0.3, String.format("turret TeleOp odometry, spin + push + both: worst error %.2f / %.2f in", e1, e2));

        // ---- turret ----
        TurretAimer turret = new TurretAimer(hw(SHORT));
        turret.aimAt(RobotConfig.START_X, RobotConfig.START_Y, RobotConfig.START_HEADING_DEG,
                RobotConfig.BLUE_HIVE_X, RobotConfig.blueCellY(true));
        double bearing = Math.toDegrees(Math.atan2(RobotConfig.blueCellY(true) - RobotConfig.START_Y,
                RobotConfig.BLUE_HIVE_X - RobotConfig.START_X));
        double expect = RobotConfig.wrap180(bearing - RobotConfig.START_HEADING_DEG);
        check(near(turret.getCommandedDeg(), expect, 0.01) && turret.isAimed(2),
                String.format("from the start spot the turret turns %.1f deg to face the far cell", expect));
        turret.aimAtBearing(90, 30);
        check(near(turret.getCommandedDeg(), 60, 1e-9), "target straight up (+90), robot at 30: turret 60 left");
        turret.aimAtBearing(-170, 100);
        check(near(turret.getCommandedDeg(), 90, 1e-9), "wraps the short way (-170 seen from 100 = +90)");
        turret.aimAtBearing(180, 0);
        check(turret.atLimit() && !turret.isAimed(2), "target straight behind: at the limit, and NOT reported as aimed");

        // ---- both sets of motor names ----
        check(RobotConfig.driveMotor(hw(false), RobotConfig.LF).toString().equals("lfMotor")
                && RobotConfig.driveMotor(hw(true), RobotConfig.LF).toString().equals("LF"), "finds lfMotor or LF, whichever is in the config");

        // ---- library, closed loop: the simulated robot goes where the code sends it ----
        LinearOpMode op = new LinearOpMode() { @Override public void runOpMode() {} };
        start(op, hw(SHORT));
        place(0, 0, 0); lastNs = System.nanoTime(); liveDrive = true;
        MecanumOdometryRobot r = new MecanumOdometryRobot(op);
        r.initialize(false);
        r.resetHeading();
        place(10, -20, 90); r.resetFieldPose(10, -20, 90);
        r.drive(24, 0.6, 0.1);
        check(near(x, 10, 1) && near(y, 4, 1.2) && near(Math.toDegrees(h), 90, 2), String.format("drive(24) after a pose reset at 90 deg: goes +Y and keeps 90 (%.1f, %.1f, %.0f)", x, y, Math.toDegrees(h)));
        r.strafe(12, 0.6, 0.1);
        check(near(x, -2, 1.2) && near(y, 4, 1.2), String.format("strafe(12) at 90 deg goes left = -X (%.1f, %.1f)", x, y));
        r.turnTo(170, 0.6, 0.1);
        double before = h;
        r.driveBezier(r.getHeading(), -170, -24, 0, 0.6, 0.1);
        check(near(Math.toDegrees(h - before), 20, 4), String.format("curve from 170 to -170 turns 20 deg the short way (turned %.0f)", Math.toDegrees(h - before)));
        double hx = x, hy = y, hh = h;
        r.drive(12, 0.6, 0.1);
        check(near(Math.toDegrees(h - hh), 0, 3) && near(Math.hypot(x - hx, y - hy), 12, 1.2), "drive() after a curve keeps the curve's final heading");
        check(Math.hypot(r.fieldX - x, r.fieldY - y) < 0.5, String.format("library position after all that: off by %.2f in", Math.hypot(r.fieldX - x, r.fieldY - y)));

        // ---- Pure Pursuit, closed loop ----
        PurePursuitAuto pp = new PurePursuitAuto();
        start(pp, hw(SHORT));
        place(0, 0, 0); imuZero = h;
        final boolean[] done = {false};
        Thread t = new Thread(() -> { try { pp.runOpMode(); done[0] = true; } catch (Throwable e) { System.out.println("PurePursuit: " + e); } });
        t.setDaemon(true); t.start(); t.join(25000);
        check(done[0] && near(x, 48, 1.5) && near(y, 72, 1.5), String.format("PurePursuitAuto reaches its end point (48, 72): (%.1f, %.1f)%s", x, y, done[0] ? "" : " but never finished"));
        liveDrive = false;
    }
}
