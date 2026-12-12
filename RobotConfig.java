package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.IMU;

/**
 * Where things are: the field, the start spot, the HIVE, the odometry pods and the Control Hub.
 * Every OpMode reads these from here, so they can't disagree. Shooter numbers stay in ShooterConfig.
 *
 * FIELD FRAME (inches, degrees), seen from the audience:
 *   origin = field center, +X = toward the BLUE wall (tiles A -> F), +Y = away from the audience (rows 1 -> 6)
 *   heading 0 = robot front faces the BLUE wall, counterclockwise = positive
 * ROBOT FRAME: front = the intake side, left = the Expansion Hub side, right = the Control Hub side.
 *
 * MEASURE = not confirmed on the real robot yet.
 */
public final class RobotConfig {

    private RobotConfig() {}

    // ---------------- Field ----------------
    public static final double TILE_IN = 24.0;
    /** Inside face of the wall. The manual rounds the field to 144 in; FTC Docs gives 3580 mm = 141 in. */
    public static final double WALL_IN = 70.5;

    /** X of a tile column's center: 'A' = -60 ... 'F' = +60. */
    public static double tileX(char column) { return (column - 'A' - 2.5) * TILE_IN; }
    /** Y of a tile row's center: 1 = -60 (audience) ... 6 = +60. */
    public static double tileY(int row) { return (row - 3.5) * TILE_IN; }

    // ---------------- Start spot: tile D1, back touching the audience wall, facing up the field ----------------
    /**
     * Column D sits on the blue HIVE's X (D center = 12 in, blue cell = 12.75 in), so the hive is
     * almost straight ahead of the robot and the turret starts near zero.
     */
    public static final char START_COLUMN = 'D';
    /** 1 = the audience row. D1 is clear of both LOADING ZONES, so G304.E is satisfied. */
    public static final int START_ROW = 1;
    /** MEASURE: robot center to the front-most part (about 9.5 in from photos). */
    public static final double FRONT_TO_CENTER_IN = 9.5;
    /** MEASURE: robot center to the back-most part. Sets how far off the wall the start pose sits. */
    public static final double BACK_TO_CENTER_IN = 9.5;

    public static final double START_X = tileX(START_COLUMN);
    /** G304.C wants a part touching the perimeter, so the back sits against the audience wall. */
    public static final double START_Y = -(WALL_IN - BACK_TO_CENTER_IN);
    /** 90 = front faces away from the audience, straight up the field at the blue HIVE. */
    public static final double START_HEADING_DEG = 90;

    // ---------------- Blue HIVE (manual figures 9-9 and 9-10) ----------------
    /** Half of the 25.5 in between the two HIVE centers. */
    public static final double BLUE_HIVE_X = 12.75;
    /** Center of the raised cell's opening, measured from the pivot line. */
    public static final double CELL_OPENING_Y = 15.8;
    /** Event Field Guide 11.1: the blue cell on the side away from the audience starts up. */
    public static final boolean START_WITH_SCORING_CELL_UP = true;

    public static double blueCellY(boolean scoringSide) { return scoringSide ? CELL_OPENING_Y : -CELL_OPENING_Y; }

    /** Cells open outward, away from the field center, so a robot has to be further out than the cell to see in. */
    public static boolean cellFacesRobot(double robotY, boolean scoringSide) {
        return scoringSide ? robotY > CELL_OPENING_Y : robotY < -CELL_OPENING_Y;
    }

    // ---------------- Drive motors ----------------
    // Two names each, because the team's files used both. Whichever one is in the Robot Configuration is found.
    public static final String[] LF = {ShooterConfig.LF_MOTOR_NAME, "LF"};
    public static final String[] LB = {ShooterConfig.LB_MOTOR_NAME, "LB"};
    public static final String[] RF = {ShooterConfig.RF_MOTOR_NAME, "RF"};
    public static final String[] RB = {ShooterConfig.RB_MOTOR_NAME, "RB"};

    public static DcMotor driveMotor(HardwareMap map, String[] names) {
        for (String name : names) {
            DcMotor motor = map.tryGet(DcMotor.class, name);
            if (motor != null) return motor;
        }
        return map.get(DcMotor.class, names[0]);   // not found: throws the usual "unable to find" error
    }

    // ---------------- Odometry pods ----------------
    // Each pod is plugged into a drive motor's encoder port, so it is read through that motor's name.
    // That drive motor must stay in RUN_WITHOUT_ENCODER. If a pod moves to another port, change it here.
    public static final String[] Y_POD = LF;   // rolls forward / back
    public static final String[] X_POD = LB;   // rolls left / right
    /** 2000 counts per turn, 32 mm wheel (about 505.3 counts per inch). */
    public static final double ODOM_INCHES_PER_COUNT = 0.0019789;
    /** Pushing the robot FORWARD must make y_pod go up. If it goes down, set true. */
    public static final boolean INVERT_Y_POD = false;
    /** Pushing the robot LEFT must make x_pod go up. If it goes down, set true. */
    public static final boolean INVERT_X_POD = false;
    /** + = left of center. Photos: y_pod is inside the RIGHT (Control Hub) side plate. Size from the CAD. */
    public static final double Y_POD_LEFT_OFFSET_IN = -3.91;
    /** + = ahead of center. Photos: x_pod is ahead of the front drive motors. Size from the CAD. */
    public static final double X_POD_FORWARD_OFFSET_IN = 3.31;

    public static int yPodTicks(DcMotor pod) { return podTicks(pod, INVERT_Y_POD); }
    public static int xPodTicks(DcMotor pod) { return podTicks(pod, INVERT_X_POD); }

    /** A pod may share a drive motor's port. The SDK flips the count of a REVERSE motor, so flip it back. */
    private static int podTicks(DcMotor pod, boolean invert) {
        boolean flipped = pod.getDirection() == DcMotorSimple.Direction.REVERSE;
        return flipped != invert ? -pod.getCurrentPosition() : pod.getCurrentPosition();
    }

    // ---------------- Control Hub: on the right side plate, logo facing out, USB ports up ----------------
    public static IMU.Parameters imuParameters() {
        return new IMU.Parameters(new RevHubOrientationOnRobot(
                RevHubOrientationOnRobot.LogoFacingDirection.RIGHT,
                RevHubOrientationOnRobot.UsbFacingDirection.UP));
    }

    /** Wraps an angle to -180 (not included) ... 180. */
    public static double wrap180(double deg) {
        while (deg > 180) deg -= 360;
        while (deg <= -180) deg += 360;
        return deg;
    }
}
