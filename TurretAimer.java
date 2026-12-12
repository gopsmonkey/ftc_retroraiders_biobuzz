package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;

/**
 * Points the turret. Angles are relative to the robot's front, counterclockwise = positive.
 * Zero is wherever the turret sits at INIT, so point the launcher straight forward (over the intake) first.
 */
public class TurretAimer {

    private static final String TURRET_MOTOR_NAME = "turret";

    // goBILDA 5203 Yellow Jacket, 19.2:1, 312 rpm: 537.7 ticks per output rev (goBILDA spec)
    private static final double MOTOR_TICKS_PER_REV = 537.7;
    // Measured on the robot: 11 bumper clicks (11 x 15 = 165 deg commanded) gave about 360 deg of real turret turn.
    // So real ratio = 2.75 (from the product name) x 165 / 360 = 1.26. Fine-tune this number if it is still off.
    // MEASURE: the turret is geared 2.75:1, so 1.26 can't be right for a 537.7-tick motor. Either the motor is a
    // different one or "about 360" was off. Press INIT (not Start) on Turret Aim Test, turn the turret exactly one
    // full turn by hand, read "Turret raw ticks" and divide it by 537.7. INIT again afterwards to reset the zero.
    private static final double TURRET_GEAR_RATIO = 1.26;
    private static final double MOTOR_REVS_PER_TURRET_REV = TURRET_GEAR_RATIO;

    private static final double TURRET_DIRECTION = 1;
    private static final double MIN_ANGLE_DEG = -170;
    private static final double MAX_ANGLE_DEG = 170;
    /** Where the launcher points when the turret is at zero: 0 = straight forward, 180 = straight back. */
    private static final double LAUNCHER_AT_ZERO_DEG = 0;
    private static final double TURRET_POWER = 0.8;
    private static final double TOLERANCE_TICKS = 6;

    private final DcMotorEx motor;
    private final double ticksPerDeg = MOTOR_TICKS_PER_REV * MOTOR_REVS_PER_TURRET_REV / 360.0;

    private double targetDeg = 0;
    private double commandedDeg = 0;

    public TurretAimer(HardwareMap hardwareMap) {
        motor = hardwareMap.get(DcMotorEx.class, TURRET_MOTOR_NAME);
        motor.setDirection(DcMotorEx.Direction.FORWARD);
        motor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        motor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        motor.setTargetPosition(0);
        motor.setMode(DcMotor.RunMode.RUN_TO_POSITION);
        motor.setTargetPositionTolerance((int) TOLERANCE_TICKS);
        motor.setPower(0);
    }

    public void aimAt(double robotX, double robotY, double robotHeadingDeg, double goalX, double goalY) {
        aimAtBearing(Math.toDegrees(Math.atan2(goalY - robotY, goalX - robotX)), robotHeadingDeg);
    }

    public void aimAtBearing(double fieldBearingDeg, double robotHeadingDeg) {
        targetDeg = RobotConfig.wrap180(fieldBearingDeg - robotHeadingDeg - LAUNCHER_AT_ZERO_DEG);
        commandedDeg = fitToLimits(targetDeg);
        motor.setTargetPosition((int) Math.round(TURRET_DIRECTION * commandedDeg * ticksPerDeg));
        motor.setPower(TURRET_POWER);
    }

    public void holdForward() {
        targetDeg = 0;
        commandedDeg = 0;
        motor.setTargetPosition(0);
        motor.setPower(TURRET_POWER);
    }

    /** Call with the turret pointed straight forward: makes the current position the new zero. */
    public void rezero() {
        motor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        motor.setTargetPosition(0);
        motor.setMode(DcMotor.RunMode.RUN_TO_POSITION);
        motor.setPower(TURRET_POWER);
        targetDeg = 0;
        commandedDeg = 0;
    }

    public void stop() {
        motor.setPower(0);
    }

    public double getTurretAngleDeg() {
        return TURRET_DIRECTION * motor.getCurrentPosition() / ticksPerDeg;
    }

    public int getRawTicks() { return motor.getCurrentPosition(); }
    public double getTargetDeg() { return targetDeg; }
    public double getCommandedDeg() { return commandedDeg; }
    public double getErrorDeg() { return commandedDeg - getTurretAngleDeg(); }
    /** False at the turret's limit: it got as far as it can, but it isn't pointing at the target. */
    public boolean isAimed(double toleranceDeg) { return !atLimit() && Math.abs(getErrorDeg()) <= toleranceDeg; }
    public boolean atLimit() { return Math.abs(commandedDeg - targetDeg) > 0.5; }

    private static double fitToLimits(double deg) {
        if (deg >= MIN_ANGLE_DEG && deg <= MAX_ANGLE_DEG) return deg;
        double alt = deg > 0 ? deg - 360 : deg + 360;
        if (alt >= MIN_ANGLE_DEG && alt <= MAX_ANGLE_DEG) return alt;
        return Math.max(MIN_ANGLE_DEG, Math.min(MAX_ANGLE_DEG, deg));
    }
}
