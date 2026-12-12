package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.navigation.CurrentUnit;

/**
 * Shooter + intake logic shared by every OpMode (TeleOp and Autonomous).
 *
 * What it fixes, from the night-before fix list:
 *  - PIDF is hardcoded and re-applied in init (hub forgets it on power cycle).
 *  - Targets are clamped to 80% of measured max velocity.
 *  - The intake only feeds while the flywheel is at speed (at-speed gate).
 *  - Feeding uses velocity control (encoder) or full power, not 0.8 open loop.
 *  - Optional battery-scaled F on spin-up.
 *
 * Usage, every loop:
 *   shooter.setIntakeRequest(...);   // what the driver wants the intake to do
 *   shooter.update();                // commands both motors
 */
public class ShooterController {

    public enum IntakeRequest {
        /** Intake off. */
        OFF,
        /** Shooter off: collect at INTAKE_COLLECT_POWER. Shooter on: gated feed into the flywheel. */
        IN,
        /** One short pull-back (UNLOAD_REV_FRACTION) per press, then hold still. No encoder: reverse while held. */
        OUT,
        /** Forward at INTAKE_FEED_VELOCITY, ignoring the flywheel speed entirely (driver's RB). Never gated. */
        COLLECT,
        /** Run the intake backwards while held (driver's LT). Never gated. */
        REVERSE
    }

    private final DcMotorEx shooter;
    private final DcMotorEx intake;
    private final VoltageSensor[] voltageSensors;
    private final ElapsedTime clock = new ElapsedTime();

    private double p = ShooterConfig.SHOOTER_P;
    private double i = ShooterConfig.SHOOTER_I;
    private double d = ShooterConfig.SHOOTER_D;
    private double f = ShooterConfig.SHOOTER_F;
    private double appliedF = f;
    private PIDFCoefficients hubPidf;

    private double target = ShooterConfig.PRESET_MID;
    private boolean running = false;
    private boolean wasRunning = false;
    private boolean gateEnabled = true;
    private boolean voltageCompensate = ShooterConfig.VOLTAGE_COMPENSATE_F;

    private IntakeRequest intakeRequest = IntakeRequest.OFF;
    private boolean intakeManaged = true;

    // Last values written to the hub. Each write is a hub round trip, so skip repeats.
    private double lastShooterVelocity = Double.NaN;
    private boolean shooterPowerZeroSent = false;
    private double lastIntakePower = Double.NaN;
    private double lastIntakeVelocity = Double.NaN;
    /** Re-send everything this often anyway, in case a hub reset (the Expansion Hub has been dropping out). */
    private static final double WRITE_REFRESH_MS = 500;
    /**
     * LB pull-back unit. 28 ticks = one turn of the bare motor; behind a gearbox the rollers turn much less.
     * The two fractions below were tuned by feel with 28, so changing this number rescales both.
     */
    private static final double INTAKE_TICKS_PER_REV = 28;
    /** How far LB backs the intake up, in revs. */
    private static final double UNLOAD_REV_FRACTION = 1.0;
    /** Autonomous feed pulse distance in revs (fixed at 2.3 x 0.8 = 1.84 rev; independent of the LB value). */
    private static final double FEED_PULSE_REV_FRACTION = 2.3 * 0.8;
    private static final double UNLOAD_POWER = 0.4;
    private static final double UNLOAD_TIMEOUT_MS = 600;
    private boolean unloading = false;
    private int pulseDir = -1;
    private boolean pendingFeedPulse = false;
    private boolean lastOutRequest = false;
    private double unloadStartMs = 0;
    private double lastRefreshMs = 0;
    private double velocity = 0;
    private boolean atSpeed = false;
    private boolean feeding = false;
    /** Last time the wheel was inside the at-speed band; the push hold counts from here. */
    private double lastAtSpeedMs = -1e9;
    private double intakeOutput = 0;
    private String intakeMode = "power";

    private double voltage = 0;
    private double lastVoltageReadMs = -1e9;

    private int lastIntakePos = 0;
    private int pulseStartTicks = 0;
    private double gapUntilMs = -1e9;
    private double backoffUntilMs = -1e9;
    private int ticksFedThisHold = 0;
    private boolean wantedFeed = false;

    private double intakeCurrent = 0;
    private double lastCurrentReadMs = -1e9;
    private boolean intakeFull = false;

    public ShooterController(HardwareMap hardwareMap) {
        shooter = hardwareMap.get(DcMotorEx.class, ShooterConfig.SHOOTER_MOTOR_NAME);
        intake = hardwareMap.get(DcMotorEx.class, ShooterConfig.INTAKE_MOTOR_NAME);
        int n = 0;
        for (VoltageSensor ignored : hardwareMap.voltageSensor) n++;
        voltageSensors = new VoltageSensor[n];
        n = 0;
        for (VoltageSensor s : hardwareMap.voltageSensor) voltageSensors[n++] = s;

        shooter.setDirection(DcMotorEx.Direction.FORWARD);
        shooter.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        shooter.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        shooter.setMode(DcMotor.RunMode.RUN_USING_ENCODER);

        intake.setDirection(DcMotorEx.Direction.FORWARD);
        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        if (ShooterConfig.INTAKE_HAS_ENCODER) {
            intake.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            intake.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        } else {
            intake.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        }

        // Hardcoded PIDF goes on in init, right after RUN_USING_ENCODER.
        readVoltage();
        applyPidf();
        clock.reset();
    }

    /** Bulk caching AUTO: one hub read per loop instead of one per sensor call. Call once in init. */
    public static void enableBulkCaching(HardwareMap hardwareMap) {
        for (LynxModule hub : hardwareMap.getAll(LynxModule.class)) {
            hub.setBulkCachingMode(LynxModule.BulkCachingMode.AUTO);
        }
    }

    // ---------------- Commands ----------------

    /** Sets the flywheel target in ticks/s (magnitude; sign comes from ShooterConfig). Clamped to 80% of maxV. */
    public void setTarget(double ticksPerSecond) {
        double max = ShooterConfig.maxTarget();
        target = Math.max(-max, Math.min(max, ticksPerSecond));
    }

    public void spinUp() { running = true; }
    public void spinUp(double ticksPerSecond) { setTarget(ticksPerSecond); running = true; }
    public void stop() { running = false; }
    public void setIntakeRequest(IntakeRequest request) { intakeRequest = request; }
    /** Autonomous: push the intake forward one pulse (same distance as the LB pull-back, opposite way). */
    public void requestFeedPulse() { pendingFeedPulse = true; }
    /** True while a pull-back or feed pulse is still moving. */
    public boolean isPulsing() { return unloading || pendingFeedPulse; }
    /** Tuners can turn the gate off to compare. Matches should always leave it on. */
    public void setGateEnabled(boolean enabled) { gateEnabled = enabled; }
    public void setVoltageCompensation(boolean enabled) {
        voltageCompensate = enabled;
        readVoltage();
        applyPidf();
    }

    /** For the PIDF tuner: change gains live (they are NOT saved; copy them into ShooterConfig). */
    public void setPidf(double p, double i, double d, double f) {
        this.p = p;
        this.i = i;
        this.d = d;
        this.f = f;
        applyPidf();
    }

    /** Call once per loop, after setting the requests. */
    public void update() {
        double now = clock.milliseconds();

        // Re-read voltage on spin-up (and every 2 s while running) so scaled F tracks the battery.
        boolean spinUpEdge = running && !wasRunning;
        if (spinUpEdge || now - lastVoltageReadMs > 2000) {
            readVoltage();
            if (voltageCompensate && running) applyPidf();
        }
        wasRunning = running;

        if (now - lastRefreshMs > WRITE_REFRESH_MS) {
            lastRefreshMs = now;
            lastShooterVelocity = Double.NaN;
            shooterPowerZeroSent = false;
            lastIntakePower = Double.NaN;
            lastIntakeVelocity = Double.NaN;
        }

        if (running && target != 0) {
            double cmd = ShooterConfig.SHOOTER_SIGN * target;
            if (cmd != lastShooterVelocity) {
                shooter.setVelocity(cmd);
                lastShooterVelocity = cmd;
                shooterPowerZeroSent = false;
            }
        } else if (!shooterPowerZeroSent) {
            shooter.setPower(0);
            shooterPowerZeroSent = true;
            lastShooterVelocity = Double.NaN;
        }

        velocity = shooter.getVelocity() * ShooterConfig.SHOOTER_SIGN;
        double goal = Math.abs(target);
        atSpeed = running && target > 0
                && Math.abs(goal - velocity) < ShooterConfig.AT_SPEED_TOLERANCE * goal;

        updateIntake(now);
        updateIntakeCurrent(now);
    }

    /**
     * Current isn't part of the bulk read (it costs its own hub call), so read it at most
     * every 100 ms, and only while collecting, which is when "full" matters.
     */
    private void updateIntakeCurrent(double now) {
        boolean collecting = intakeManaged && "collect".equals(intakeMode);
        if (!collecting) {
            intakeFull = false;
            return;
        }
        if (now - lastCurrentReadMs < 100) return;
        lastCurrentReadMs = now;
        intakeCurrent = intake.getCurrent(CurrentUnit.AMPS);
        intakeFull = ShooterConfig.INTAKE_FULL_CURRENT_AMPS > 0
                && intakeCurrent >= ShooterConfig.INTAKE_FULL_CURRENT_AMPS;
    }

    /**
     * false = update() leaves the intake motor alone, for OpModes that drive it
     * themselves (the Velocity Tuner's power sweep). They should still check isAtSpeed().
     */
    public void setIntakeManaged(boolean managed) { intakeManaged = managed; }

    private void updateIntake(double now) {
        if (!intakeManaged) return;

        boolean outRequest = intakeRequest == IntakeRequest.OUT;
        boolean unloadEnabled = ShooterConfig.INTAKE_HAS_ENCODER && UNLOAD_REV_FRACTION > 0;
        boolean startPull = outRequest && !lastOutRequest;
        boolean startFeed = pendingFeedPulse;
        if (!unloading) pendingFeedPulse = false;   // asked for during a pull-back: keep it for when that ends
        if ((startPull || startFeed) && unloadEnabled && !unloading) {
            pulseDir = startFeed ? 1 : -1;
            int ticks = (int) Math.round(INTAKE_TICKS_PER_REV * (startFeed ? FEED_PULSE_REV_FRACTION : UNLOAD_REV_FRACTION));
            int goal = intake.getCurrentPosition() + pulseDir * (int) Math.signum(ShooterConfig.INTAKE_FEED_SIGN) * ticks;
            intake.setTargetPosition(goal);
            intake.setTargetPositionTolerance(1);
            intake.setMode(DcMotor.RunMode.RUN_TO_POSITION);
            intake.setPower(UNLOAD_POWER);
            unloading = true;
            unloadStartMs = now;
        }
        lastOutRequest = outRequest;
        if (unloading) {
            if (!intake.isBusy() || now - unloadStartMs > UNLOAD_TIMEOUT_MS) {
                intake.setPower(0);
                intake.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
                unloading = false;
                lastIntakePower = Double.NaN;
                lastIntakeVelocity = Double.NaN;
            } else {
                feeding = false;
                intakeOutput = pulseDir * UNLOAD_POWER;
                intakeMode = pulseDir > 0 ? "FEED PULSE (1.84 rev)" : "UNLOAD (pull back 1.0 rev)";
                return;
            }
        }

        boolean shootingForward = running && target > 0;
        boolean wantFeed = intakeRequest == IntakeRequest.IN
                && (shootingForward || ShooterConfig.FEED_ONLY_AT_SPEED);

        int pos = ShooterConfig.INTAKE_HAS_ENCODER ? intake.getCurrentPosition() : 0;
        if (wantFeed && !wantedFeed) ticksFedThisHold = 0;
        if (feeding) ticksFedThisHold += Math.abs(pos - lastIntakePos);
        lastIntakePos = pos;
        wantedFeed = wantFeed;
        boolean inGap = false;

        if (wantFeed) {
            // Hold counts from the last moment the wheel was at speed, so EVERY ball's contact
            // dip gets the full push, not just the first one after the gate opens.
            // Holding the RB override counts as "at speed" too, so releasing RB mid-ball still gets the push.
            if (atSpeed || !gateEnabled) lastAtSpeedMs = now;
            boolean inPushWindow = feeding && now - lastAtSpeedMs < ShooterConfig.FEED_MIN_PUSH_MS;
            boolean open = shootingForward && (!gateEnabled || atSpeed || inPushWindow);
            // One ball per opening: push FEED_TICKS_PER_BALL, then brake FEED_GAP_MS before the next.
            // Stops the next ball before it reaches the wheel instead of waiting to see the speed dip.
            if (ShooterConfig.INTAKE_HAS_ENCODER && ShooterConfig.FEED_TICKS_PER_BALL > 0 && gateEnabled) {
                if (now < gapUntilMs) {
                    open = false;
                    inGap = true;
                } else if (open && !feeding) {
                    pulseStartTicks = pos;
                } else if (open && Math.abs(pos - pulseStartTicks) >= ShooterConfig.FEED_TICKS_PER_BALL) {
                    open = false;
                    inGap = true;
                    gapUntilMs = now + ShooterConfig.FEED_GAP_MS;
                }
            }
            // Back-off: when feeding stops mid-shooting (shot dip or end of a pulse), reverse briefly
            // so the next ball is pulled off the wheel instead of resting on it while it recovers.
            boolean backingOff = gateEnabled && now < backoffUntilMs;
            if (backingOff) open = false;
            if (feeding && !open && gateEnabled && ShooterConfig.FEED_BACKOFF_MS > 0) {
                backoffUntilMs = now + ShooterConfig.FEED_BACKOFF_MS;
            }
            feeding = open;
        } else {
            feeding = false;
            backoffUntilMs = -1e9;
        }

        if (feeding) {
            if (ShooterConfig.INTAKE_HAS_ENCODER && ShooterConfig.INTAKE_FEED_VELOCITY > 0) {
                double v = ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_FEED_VELOCITY;
                if (v != lastIntakeVelocity) {
                    intake.setVelocity(v);
                    lastIntakeVelocity = v;
                    lastIntakePower = Double.NaN;
                }
                intakeOutput = ShooterConfig.INTAKE_FEED_VELOCITY;
                intakeMode = "feed vel";
            } else {
                setIntakePower(ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_FEED_POWER, "feed pwr");
            }
        } else if (wantFeed && gateEnabled && now < backoffUntilMs) {
            setIntakePower(-ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.FEED_BACKOFF_POWER, "BACKOFF (next ball off the wheel)");
        } else if (wantFeed) {
            // Power 0 + BRAKE (+ RUN_USING_ENCODER when the encoder is in) holds every roller still.
            setIntakePower(0, inGap ? "BRAKED (gap between balls)"
                    : shootingForward ? "BRAKED (wheel not at speed)" : "BRAKED (press A)");
        } else if (intakeRequest == IntakeRequest.IN) {
            setIntakePower(ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_COLLECT_POWER, "collect");
        } else if (intakeRequest == IntakeRequest.COLLECT) {
            runCollect();
        } else if (intakeRequest == IntakeRequest.REVERSE) {
            if (ShooterConfig.INTAKE_HAS_ENCODER && ShooterConfig.INTAKE_FEED_VELOCITY > 0) {
                double v = -ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_FEED_VELOCITY;
                if (v != lastIntakeVelocity) {
                    intake.setVelocity(v);
                    lastIntakeVelocity = v;
                    lastIntakePower = Double.NaN;
                }
                intakeOutput = -ShooterConfig.INTAKE_FEED_VELOCITY;
                intakeMode = "reverse vel";
            } else {
                setIntakePower(-ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_COLLECT_POWER, "reverse");
            }
        } else if (intakeRequest == IntakeRequest.OUT) {
            if (unloadEnabled) {
                setIntakePower(0, "pulled back (release LB)");
            } else {
                setIntakePower(-ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_COLLECT_POWER, "reverse");
            }
        } else {
            setIntakePower(0, "off");
        }
    }

    /** Collect forward at INTAKE_FEED_VELOCITY (or INTAKE_COLLECT_POWER without an encoder). Never gated. */
    private void runCollect() {
        if (ShooterConfig.INTAKE_HAS_ENCODER && ShooterConfig.INTAKE_FEED_VELOCITY > 0) {
            double v = ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_FEED_VELOCITY;
            if (v != lastIntakeVelocity) {
                intake.setVelocity(v);
                lastIntakeVelocity = v;
                lastIntakePower = Double.NaN;
            }
            intakeOutput = ShooterConfig.INTAKE_FEED_VELOCITY;
            intakeMode = "collect";
        } else {
            setIntakePower(ShooterConfig.INTAKE_FEED_SIGN * ShooterConfig.INTAKE_COLLECT_POWER, "collect");
        }
    }

    private void setIntakePower(double power, String mode) {
        if (power != lastIntakePower) {
            intake.setPower(power);
            lastIntakePower = power;
            lastIntakeVelocity = Double.NaN;
        }
        intakeOutput = power;
        intakeMode = mode;
    }

    /** Stops both motors. Call at the end of every OpMode. */
    public void shutdown() {
        running = false;
        shooter.setPower(0);
        intake.setPower(0);
        shooterPowerZeroSent = true;
        lastShooterVelocity = Double.NaN;
        lastIntakePower = 0;
        lastIntakeVelocity = Double.NaN;
    }

    // ---------------- PIDF + voltage ----------------

    private void applyPidf() {
        appliedF = f;
        if (voltageCompensate && voltage > 1) {
            double scale = Math.min(ShooterConfig.MAX_VOLTAGE_SCALE, ShooterConfig.NOMINAL_VOLTAGE / voltage);
            appliedF = f * Math.max(1.0 / ShooterConfig.MAX_VOLTAGE_SCALE, scale);
        }
        shooter.setVelocityPIDFCoefficients(p, i, d, appliedF);
        // Read back what the hub actually holds, so telemetry proves the values loaded.
        hubPidf = shooter.getPIDFCoefficients(DcMotor.RunMode.RUN_USING_ENCODER);
    }

    private void readVoltage() {
        double min = Double.POSITIVE_INFINITY;
        for (VoltageSensor s : voltageSensors) {
            double v = s.getVoltage();
            if (v > 0) min = Math.min(min, v);
        }
        voltage = min == Double.POSITIVE_INFINITY ? 0 : min;
        lastVoltageReadMs = clock.milliseconds();
    }

    // ---------------- Readouts ----------------

    public boolean isRunning() { return running; }
    public boolean isAtSpeed() { return atSpeed; }
    public boolean isFeeding() { return feeding; }
    public double getTarget() { return target; }
    /** Flywheel speed in ticks/s, positive = shooting direction. */
    public double getVelocity() { return velocity; }
    public double getVoltage() { return voltage; }
    public double getIntakeOutput() { return intakeOutput; }
    /** Amps, refreshed every 100 ms while collecting (0 otherwise until the next read). */
    public double getIntakeCurrent() { return intakeCurrent; }
    /** True while collecting and the current is over INTAKE_FULL_CURRENT_AMPS (off when that is 0). */
    public boolean isIntakeFull() { return intakeFull; }
    public String getIntakeMode() { return intakeMode; }
    public double getP() { return p; }
    public double getI() { return i; }
    public double getD() { return d; }
    public double getF() { return f; }
    public double getAppliedF() { return appliedF; }
    public PIDFCoefficients getHubPidf() { return hubPidf; }

    /** True if the hub holds the gains this controller sent (the pre-match "PIDF matches" check). */
    public boolean hubPidfMatches() {
        if (hubPidf == null) return false;
        return Math.abs(hubPidf.p - p) < 1e-3 && Math.abs(hubPidf.i - i) < 1e-3
                && Math.abs(hubPidf.d - d) < 1e-3 && Math.abs(hubPidf.f - appliedF) < 1e-3;
    }

    /** Standard shooter telemetry block. */
    public void addTelemetry(org.firstinspires.ftc.robotcore.external.Telemetry telemetry) {
        telemetry.addLine("--- SHOOTER ---");
        telemetry.addData("State", running ? "RUNNING" : "STOPPED");
        telemetry.addData("At speed", atSpeed ? "YES" : "no");
        telemetry.addData("Target / Actual", "%.0f / %.0f ticks/s", running ? target : 0.0, velocity);
        telemetry.addData("Error", "%.0f (gate %.0f)", (running ? Math.abs(target) : 0) - velocity,
                ShooterConfig.AT_SPEED_TOLERANCE * Math.abs(target));
        telemetry.addData("Battery", "%.2f V", voltage);
        telemetry.addData("PIDF sent", "P %.3f I %.3f D %.3f F %.3f", p, i, d, appliedF);
        if (hubPidf != null) {
            telemetry.addData("PIDF on hub", "P %.3f I %.3f D %.3f F %.3f %s",
                    hubPidf.p, hubPidf.i, hubPidf.d, hubPidf.f, hubPidfMatches() ? "(OK)" : "(MISMATCH!)");
        }
        telemetry.addLine("--- INTAKE ---");
        telemetry.addData("Intake", "%s %.2f", intakeMode, intakeOutput);
        telemetry.addData("Intake current", "%.2f A%s", intakeCurrent, intakeFull ? "  FULL (4 balls?)" : "");
        if (ShooterConfig.INTAKE_HAS_ENCODER) {
            boolean velFeed = "feed vel".equals(intakeMode);
            telemetry.addData("Intake speed (actual / target)", "%.0f / %s ticks/s",
                    Math.abs(intake.getVelocity()),
                    velFeed ? String.format("%.0f", ShooterConfig.INTAKE_FEED_VELOCITY) : "- (not feeding by velocity)");
            telemetry.addData("Intake distance fed (this RT hold)", "%d ticks  (per ball: %d)",
                    ticksFedThisHold, ShooterConfig.FEED_TICKS_PER_BALL);
        }
    }
}
