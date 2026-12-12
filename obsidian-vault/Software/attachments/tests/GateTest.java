package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import java.lang.reflect.Proxy;

public class GateTest {
    static double shooterVel = 0, intakePower = Double.NaN, intakeVelCmd = Double.NaN, shooterCmd = Double.NaN;
    static String intakeMode = "";
    static boolean intakeBusy = false;
    static int intakeGoal = 0;

    static DcMotorEx motor(boolean isShooter) {
        return (DcMotorEx) Proxy.newProxyInstance(GateTest.class.getClassLoader(), new Class[]{DcMotorEx.class},
            (p, m, a) -> {
                switch (m.getName()) {
                    case "getVelocity": return isShooter ? shooterVel : 0.0;
                    case "setPower": if (isShooter) shooterCmd = 0; else { intakePower = (Double) a[0]; intakeVelCmd = Double.NaN; } return null;
                    case "setVelocity": if (isShooter) shooterCmd = (Double) a[0]; else { intakeVelCmd = (Double) a[0]; intakePower = Double.NaN; } return null;
                    case "getPIDFCoefficients": return new PIDFCoefficients(ShooterConfig.SHOOTER_P, ShooterConfig.SHOOTER_I, ShooterConfig.SHOOTER_D, ShooterConfig.SHOOTER_F);
                    case "getCurrent": return 0.0;
                    case "getCurrentPosition": return 0;
                    case "isBusy": return !isShooter && intakeBusy;
                    case "setTargetPosition": if (!isShooter) intakeGoal = (Integer) a[0]; return null;
                    case "hashCode": return System.identityHashCode(p);
                    case "equals": return p == a[0];
                    case "toString": return isShooter ? "shooter" : "intake";
                    default: return null;
                }
            });
    }

    static void check(boolean ok, String what) {
        System.out.println((ok ? "PASS " : "FAIL ") + what + "  [intake power=" + intakePower + " vel=" + intakeVelCmd + " mode=" + intakeMode + "]");
        if (!ok) failures++;
    }
    static int failures = 0;
    static long nowMs() { return System.nanoTime() / 1000000; }   // the wall clock can jump (WSL does)
    static boolean feedingForward() {
        double cmd = !Double.isNaN(intakeVelCmd) ? intakeVelCmd : intakePower;
        return !Double.isNaN(cmd) && cmd != 0 && (cmd > 0) == (ShooterConfig.INTAKE_FEED_SIGN > 0)
                && (ShooterConfig.INTAKE_FEED_VELOCITY <= 0 || intakeVelCmd == ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_FEED_VELOCITY);
    }

    static void step(ShooterController s) { s.update(); intakeMode = s.getIntakeMode(); }

    public static void main(String[] args) {
        final DcMotorEx shooterM = motor(true), intakeM = motor(false);
        HardwareMap hw = new HardwareMap(null, null) {
            @Override @SuppressWarnings("unchecked")
            public <T> T get(Class<? extends T> c, String name) {
                return (T) (name.equals(ShooterConfig.SHOOTER_MOTOR_NAME) ? shooterM : intakeM);
            }
        };
        ShooterController s = new ShooterController(hw);
        double target = ShooterConfig.PRESET_MID;

        s.setTarget(target);
        s.setIntakeRequest(ShooterController.IntakeRequest.IN);
        step(s);
        check(intakePower == 0 && intakeMode.startsWith("BRAKED"), "shooter off + RT: intake braked");

        s.spinUp();
        step(s);
        check(shooterCmd == -1375, "spinUp commands -1375 (got " + shooterCmd + ")");
        shooterVel = -700; step(s);
        check(intakePower == 0 && intakeMode.startsWith("BRAKED"), "spinning up at -700: intake braked");

        shooterVel = -1375; step(s);
        check(feedingForward(), "at -1375: intake feeds (power or velocity)");

        shooterVel = -1300; step(s);
        check(intakePower < 0 && intakeMode.startsWith("BACKOFF"), "ball dips wheel to -1300 (5.5% off): intake backs off at once (pulls next ball off the wheel)");
        long t0 = nowMs();
        while (nowMs() - t0 < ShooterConfig.FEED_BACKOFF_MS + 30) { step(s); try { Thread.sleep(5); } catch (InterruptedException e) {} }
        check(intakePower == 0 && intakeMode.startsWith("BRAKED"), "after FEED_BACKOFF_MS: braked until the wheel recovers");

        shooterVel = -1360; step(s);
        check(feedingForward(), "back within 3% (-1360): intake feeds again");

        shooterVel = 1375; step(s);
        check(intakePower <= 0, "wheel spinning the wrong way (+1375): intake never pushes forward");

        shooterVel = -1375;
        s.setGateEnabled(false); s.stop(); step(s);
        check(intakePower == 0, "RB override with shooter off: still braked (no push into stopped wheel)");
        s.setGateEnabled(true);

        int sign = (int) Math.signum(ShooterConfig.INTAKE_FEED_SIGN);
        intakeBusy = true;
        s.setIntakeRequest(ShooterController.IntakeRequest.OUT); step(s);
        check(intakeGoal == -sign * 28 && intakePower > 0 && s.isPulsing(), "LB with shooter off: one pull-back of 28 ticks (goal " + intakeGoal + ")");
        s.requestFeedPulse(); step(s);
        check(intakeGoal == -sign * 28 && s.isPulsing(), "feed pulse asked for during a pull-back waits");
        intakeBusy = false; step(s);
        intakeBusy = true; step(s);
        check(intakeGoal == sign * 52, "then the feed pulse runs forward 52 ticks (goal " + intakeGoal + ")");
        intakeBusy = false; step(s); step(s);
        check(intakePower == 0 && !s.isPulsing() && intakeMode.startsWith("pulled back"), "LB still held: no second pull-back, intake holds still");

        s.setIntakeRequest(ShooterController.IntakeRequest.COLLECT); step(s);
        check(feedingForward() && intakeMode.equals("collect"), "RB collect with shooter off: runs forward, no gate");

        s.setIntakeRequest(ShooterController.IntakeRequest.REVERSE); step(s);
        check(intakeVelCmd == -ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_FEED_VELOCITY && intakeMode.startsWith("reverse"), "LT: runs backwards while held");

        s.setIntakeRequest(ShooterController.IntakeRequest.OFF); step(s);
        check(intakePower == 0, "no request: intake stopped");

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
