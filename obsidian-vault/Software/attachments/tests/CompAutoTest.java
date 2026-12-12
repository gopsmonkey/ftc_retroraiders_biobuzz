package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.*;
import java.lang.reflect.*;
import java.util.*;
import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.robotcore.external.navigation.*;

/** Runs the real CompAuto on a simulated robot and field. Usage: CompAutoTest <case>. See run-tests.sh. */
public class CompAutoTest {
    static double x, y, h, yPod, xPod, imuZero, shooterVel, shooterCmd, intakeVel, intakePow, ballTicks, maxShootMove;
    static double maxX = -99, minX = 99, minY = 99, minHiveGap = 99;
    static int balls = 4, scored = 0;
    static long last = System.nanoTime();
    static double shotX, shotY, firstShotS = -1, leftWallS = -1;
    static final long T0 = System.nanoTime();
    static final Map<String, Double> pow = new HashMap<>();
    static final Map<String, Object> dev = new HashMap<>();
    static String mode = "blue";
    static boolean is(String m) { return mode.contains(m); }
    static double sec() { return (System.nanoTime() - T0) / 1e9; }

    static synchronized void sim() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - last) / 1e9);
        last = now;
        double a = pow.getOrDefault("lfMotor", 0.0), c = pow.getOrDefault("rfMotor", 0.0), b = pow.getOrDefault("lbMotor", 0.0), d = pow.getOrDefault("rbMotor", 0.0);
        double f = (a + b + c + d) / 4 * 55 * dt, l = (-a + c + b - d) / 4 * 42 * dt, t = (-a + c - b + d) / 4 * 5 * dt;
        if (is("crooked")) t += (Math.abs(f) + Math.abs(l)) * 0.01;   // drivetrain pulls to one side
        x += f * Math.cos(h) - l * Math.sin(h);
        y += f * Math.sin(h) + l * Math.cos(h);
        h += t;
        yPod += f + 3.91 * t;
        xPod += l + 3.31 * t;
        shooterVel += (shooterCmd - shooterVel) * Math.min(1, dt * 4);
        double iv = intakeVel != 0 ? intakeVel : intakePow * 2000;
        if (balls > 0) ballTicks = Math.max(0, ballTicks + iv * dt);
        if (ballTicks > 250 && balls > 0) {            // a ball reaches the wheel
            ballTicks = 0; balls--;
            if (firstShotS < 0) { firstShotS = sec(); shotX = x; shotY = y; }
            if (Math.abs(shooterVel + 1375) < 80) scored++;
            shooterVel *= 0.9;                          // the shot slows the wheel
        }
        double side = is("red") ? -1 : 1, bx = x * side, by = y * side;   // red is blue turned half way round
        if (leftWallS < 0 && 61 - by > 1) leftWallS = sec();
        maxX = Math.max(maxX, bx); minX = Math.min(minX, bx); minY = Math.min(minY, by);
        // Distance from the robot's 18 in square to the blue HIVE (x 0..26, y -23..23)
        double gx = Math.max(Math.max(0 - (bx + 9), (bx - 9) - 26), 0), gy = Math.max(Math.max(-23 - (by + 9.5), (by - 9.5) - 23), 0);
        minHiveGap = Math.min(minHiveGap, Math.hypot(gx, gy));
    }

    static DcMotorEx motor(final String name) {
        final boolean[] rev = {false};
        return (DcMotorEx) Proxy.newProxyInstance(CompAutoTest.class.getClassLoader(), new Class[]{DcMotorEx.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "setDirection": rev[0] = a[0] == DcMotorSimple.Direction.REVERSE; return null;
                case "getDirection": return rev[0] ? DcMotorSimple.Direction.REVERSE : DcMotorSimple.Direction.FORWARD;
                case "setPower": sim(); if (name.equals("shooterMotor")) shooterCmd = 0; else if (name.equals("intakeMotor")) { intakePow = (Double) a[0]; intakeVel = 0; } else pow.put(name, (Double) a[0]); return null;
                case "setVelocity": sim(); if (name.equals("shooterMotor")) shooterCmd = (Double) a[0]; else { intakeVel = (Double) a[0]; intakePow = 0; } return null;
                case "getVelocity": sim(); return name.equals("shooterMotor") ? (is("noshooterencoder") ? 0.0 : shooterVel) : intakeVel;
                case "getCurrentPosition": {
                    sim();
                    if (is("deadpods")) return 0;
                    String yName = is("swapped") ? "lbMotor" : "lfMotor", xName = is("swapped") ? "lfMotor" : "lbMotor";
                    double in = name.equals(yName) ? yPod : name.equals(xName) ? xPod : 0;
                    if (is("backwards") && name.equals(yName)) in = -in;
                    return (int) Math.round(in * 505.3) * (rev[0] ? -1 : 1);
                }
                case "getPIDFCoefficients": return new PIDFCoefficients(ShooterConfig.SHOOTER_P, ShooterConfig.SHOOTER_I, ShooterConfig.SHOOTER_D, ShooterConfig.SHOOTER_F);
                case "getCurrent": return 0.0;
                case "isBusy": return false;
                case "hashCode": return System.identityHashCode(p);
                case "equals": return p == a[0];
                case "toString": return name;
                default: return null;
            }
        });
    }

    static int fails = 0;
    static void check(boolean ok, String what) { System.out.println((ok ? "PASS " : "FAIL ") + "[" + mode + "] " + what); if (!ok) fails++; }
    static void setStarted(LinearOpMode op) throws Exception {
        for (Class<?> c = op.getClass(); c != Object.class; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields()) if (f.getName().equals("isStarted")) { f.setAccessible(true); f.setBoolean(op, true); }
    }

    public static void main(String[] args) throws Exception {
        mode = args[0];
        boolean red = is("red"), park = is("park"), leave = is("leave");
        x = red ? -12 : 12; y = red ? -61 : 61; h = Math.toRadians(red ? 90 : -90); imuZero = 1.1;
        final IMU imu = (IMU) Proxy.newProxyInstance(CompAutoTest.class.getClassLoader(), new Class[]{IMU.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "initialize": return true;
                case "resetYaw": imuZero = h; return null;
                case "getRobotYawPitchRollAngles": sim(); return new YawPitchRollAngles(AngleUnit.DEGREES, AngleUnit.normalizeDegrees(Math.toDegrees(h - imuZero)), 0, 0, 0);
                default: return null;
            }
        });
        final CompAuto op = new CompAuto();
        op.gamepad1 = new Gamepad();
        op.telemetry = (Telemetry) Proxy.newProxyInstance(CompAutoTest.class.getClassLoader(), new Class[]{Telemetry.class}, (p, m, a) -> {
            if (m.getName().equals("addData") && a.length == 3) String.format((String) a[1], (Object[]) a[2]);   // catches bad format strings
            return m.getReturnType() == boolean.class ? (Object) true : null;
        });
        op.hardwareMap = new HardwareMap(null, null) {
            @Override @SuppressWarnings("unchecked") public <T> T tryGet(Class<? extends T> c, String n) {
                if (c == IMU.class) return (T) imu;
                if (n.length() == 2 || n.equals("turret")) return null;      // no turret in the configuration
                if (!dev.containsKey(n)) dev.put(n, motor(n));
                return (T) dev.get(n);
            }
            @Override public <T> T get(Class<? extends T> c, String n) { T t = tryGet(c, n); if (t == null) throw new IllegalArgumentException("Unable to find " + n); return t; }
            @Override public <T> List<T> getAll(Class<? extends T> c) { return new ArrayList<>(); }
        };
        final Throwable[] err = {null};
        Thread t = new Thread(() -> { try { op.runOpMode(); } catch (Throwable e) { err[0] = e; } });
        t.setDaemon(true);
        t.start();
        Thread.sleep(400);
        check(pow.values().stream().allMatch(v -> v == 0) && shooterCmd == 0 && intakeVel == 0, "nothing moves during INIT");
        int presses = leave ? 2 : park ? 1 : 0;
        for (int i = 0; i < presses; i++) { op.gamepad1.dpad_right = true; Thread.sleep(80); op.gamepad1.dpad_right = false; Thread.sleep(80); }
        check(CompAuto.plan == presses, "gamepad picks the plan");
        double s0 = sec();
        setStarted(op);
        Thread.sleep(30000 - 150);
        double side = red ? -1 : 1, bx = x * side, by = y * side;
        check(err[0] == null, "no crash" + (err[0] == null ? "" : ": " + err[0]));
        check(pow.values().stream().allMatch(v -> Math.abs(v) == 0) && shooterCmd == 0 && intakeVel == 0 && intakePow == 0, "everything is off before AUTO ends");
        check(leftWallS > 0 && by < 59, String.format("LEAVE: off the wall after %.1f s", leftWallS - s0));
        check(minX - 9 > 0, String.format("stays on our side (closest edge %.1f in from the middle)", minX - 9));
        check(minHiveGap > 1, String.format("never touches the HIVE (closest %.1f in)", minHiveGap));
        if (!leave) {
            check(balls == 0, "all 4 preloads fed (left: " + balls + ")");
            check(is("noshooterencoder") || scored >= 3, scored + " of 4 launched at the right speed");
            double off = 61 - shotY * side;
            check(Math.abs(off - 12) < (is("deadpods") ? 4 : 1.5), String.format("shot from %.1f in off the wall (asked for 12), first ball at %.1f s", off, firstShotS - s0));
        }
        if (park) check(bx + 9 > 60 && by + 9.5 > -48 && by - 9.5 < -24 && bx + 9 < 70.5, String.format("PARK: ends in the LOADING ZONE at (%.0f, %.0f)", bx, by));
        System.exit(fails == 0 ? 0 : 1);
    }
}
