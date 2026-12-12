package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.IMU;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.Range;
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;
import org.firstinspires.ftc.robotcore.external.navigation.AngularVelocity;
import org.firstinspires.ftc.robotcore.external.navigation.YawPitchRollAngles;
import java.util.List;
import java.util.ArrayList;

public class MecanumOdometryRobot {

    private final double ODOM_INCHES_PER_COUNT = 0.0019789;

    private final boolean INVERT_DRIVE_ODOMETRY = false;
    private final boolean INVERT_STRAFE_ODOMETRY = false;

    private final double Y_POD_LEFT_OFFSET_IN = -3.0;
    private final double X_POD_FORWARD_OFFSET_IN = -2.75;

    private static final double DRIVE_GAIN = 0.03;
    private static final double DRIVE_ACCEL = 2.0;
    private static final double DRIVE_TOLERANCE = 0.5;
    private static final double DRIVE_DEADBAND = 0.2;
    private static final double DRIVE_MAX_AUTO = 0.6;

    private static final double STRAFE_GAIN = 0.03;
    private static final double STRAFE_ACCEL = 1.5;
    private static final double STRAFE_TOLERANCE = 0.5;
    private static final double STRAFE_DEADBAND = 0.2;
    private static final double STRAFE_MAX_AUTO = 0.6;

    private static final double YAW_GAIN = 0.018;
    private static final double YAW_ACCEL = 3.0;
    private static final double YAW_TOLERANCE = 1.0;
    private static final double YAW_DEADBAND = 0.25;
    private static final double YAW_MAX_AUTO = 0.6;

    private static final double PATH_LOOKAHEAD = 8.0;
    private static final double PATH_POSITION_TOLERANCE = 1.5;
    private static final double PATH_DRIVE_GAIN = 0.045;
    private static final double BEZIER_HANDLE_FRACTION = 0.35;
    private static final double BEZIER_MIN_HANDLE = 4.0;
    private static final double PATH_POINTS_PER_INCH = 1.0;

    private static final double CURVATURE_SLOWDOWN_GAIN = 15.0;
    private static final double MIN_CURVATURE_SCALE = 0.3;

    public double driveDistance = 0;
    public double strafeDistance = 0;
    public double heading = 0;

    public double fieldX = 0;
    public double fieldY = 0;

    private static final double DRIVE_MIN_POWER = 0.0;
    private static final double STRAFE_MIN_POWER = 0.2;
    private static final double YAW_MIN_POWER = 0.0;

    public ProportionalControl driveController =
            new ProportionalControl(DRIVE_GAIN, DRIVE_ACCEL, DRIVE_MAX_AUTO, DRIVE_TOLERANCE, DRIVE_DEADBAND, false, DRIVE_MIN_POWER);
    public ProportionalControl strafeController =
            new ProportionalControl(STRAFE_GAIN, STRAFE_ACCEL, STRAFE_MAX_AUTO, STRAFE_TOLERANCE, STRAFE_DEADBAND, false, STRAFE_MIN_POWER);
    public ProportionalControl yawController =
            new ProportionalControl(YAW_GAIN, YAW_ACCEL, YAW_MAX_AUTO, YAW_TOLERANCE, YAW_DEADBAND, true, YAW_MIN_POWER);

    private DcMotor lfMotor, rfMotor, lbMotor, rbMotor;
    private DcMotor y_pod;
    private DcMotor x_pod;
    private IMU imu;
    private LinearOpMode myOpMode;
    private ElapsedTime holdTimer = new ElapsedTime();

    private int rawDriveOdometer = 0;
    private int driveOdometerOffset = 0;
    private int rawStrafeOdometer = 0;
    private int strafeOdometerOffset = 0;
    private double rawHeading = 0;
    private double headingOffset = 0;
    private double turnRate = 0;
    private boolean showTelemetry = false;

    private int lastFieldDriveTicks = 0;
    private int lastFieldStrafeTicks = 0;
    private double lastPoseHeadingDeg = 0;

    public MecanumOdometryRobot(LinearOpMode opmode) {
        myOpMode = opmode;
    }

    public void initialize(boolean showTelemetry) {

        lfMotor = setupDriveMotor("lfMotor", DcMotor.Direction.REVERSE);
        rfMotor = setupDriveMotor("rfMotor", DcMotor.Direction.FORWARD);
        lbMotor = setupDriveMotor("lbMotor", DcMotor.Direction.REVERSE);
        rbMotor = setupDriveMotor("rbMotor", DcMotor.Direction.FORWARD);

        imu = myOpMode.hardwareMap.get(IMU.class, "imu");

        y_pod = myOpMode.hardwareMap.get(DcMotor.class, "y_pod");
        x_pod = myOpMode.hardwareMap.get(DcMotor.class, "x_pod");

        List<LynxModule> allHubs = myOpMode.hardwareMap.getAll(LynxModule.class);
        for (LynxModule module : allHubs) {
            module.setBulkCachingMode(LynxModule.BulkCachingMode.AUTO);
        }

        RevHubOrientationOnRobot orientationOnRobot =
                new RevHubOrientationOnRobot(
                        RevHubOrientationOnRobot.LogoFacingDirection.UP,
                        RevHubOrientationOnRobot.UsbFacingDirection.FORWARD);
        imu.initialize(new IMU.Parameters(orientationOnRobot));

        lastFieldDriveTicks = y_pod.getCurrentPosition() * (INVERT_DRIVE_ODOMETRY ? -1 : 1);
        lastFieldStrafeTicks = x_pod.getCurrentPosition() * (INVERT_STRAFE_ODOMETRY ? -1 : 1);
        lastPoseHeadingDeg = imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES);

        resetOdometry();
        this.showTelemetry = showTelemetry;
    }

    private DcMotor setupDriveMotor(String deviceName, DcMotor.Direction direction) {
        DcMotor motor = myOpMode.hardwareMap.get(DcMotor.class, deviceName);
        motor.setDirection(direction);
        motor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        motor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        motor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        return motor;
    }

    public boolean readSensors() {
        rawDriveOdometer = y_pod.getCurrentPosition() * (INVERT_DRIVE_ODOMETRY ? -1 : 1);
        rawStrafeOdometer = x_pod.getCurrentPosition() * (INVERT_STRAFE_ODOMETRY ? -1 : 1);

        driveDistance = (rawDriveOdometer - driveOdometerOffset) * ODOM_INCHES_PER_COUNT;
        strafeDistance = (rawStrafeOdometer - strafeOdometerOffset) * ODOM_INCHES_PER_COUNT;

        YawPitchRollAngles orientation = imu.getRobotYawPitchRollAngles();
        AngularVelocity angularVelocity = imu.getRobotAngularVelocity(AngleUnit.DEGREES);
        rawHeading = orientation.getYaw(AngleUnit.DEGREES);
        heading = rawHeading - headingOffset;
        turnRate = angularVelocity.zRotationRate;

        int deltaFieldDriveTicks = rawDriveOdometer - lastFieldDriveTicks;
        int deltaFieldStrafeTicks = rawStrafeOdometer - lastFieldStrafeTicks;
        lastFieldDriveTicks = rawDriveOdometer;
        lastFieldStrafeTicks = rawStrafeOdometer;

        double deltaForwardIn = deltaFieldDriveTicks * ODOM_INCHES_PER_COUNT;
        double deltaLeftIn = deltaFieldStrafeTicks * ODOM_INCHES_PER_COUNT;

        double deltaHeadingDeg = normalizeDeg(heading - lastPoseHeadingDeg);
        lastPoseHeadingDeg = heading;
        double deltaThetaRad = Math.toRadians(deltaHeadingDeg);

        double correctedForwardIn = deltaForwardIn + Y_POD_LEFT_OFFSET_IN * deltaThetaRad;
        double correctedLeftIn = deltaLeftIn - X_POD_FORWARD_OFFSET_IN * deltaThetaRad;

        double headingRad = Math.toRadians(heading);

        fieldX += correctedForwardIn * Math.cos(headingRad) - correctedLeftIn * Math.sin(headingRad);
        fieldY += correctedForwardIn * Math.sin(headingRad) + correctedLeftIn * Math.cos(headingRad);

        if (showTelemetry) {
            myOpMode.telemetry.addData("Odom Y:X", "%6d %6d",
                    rawDriveOdometer - driveOdometerOffset, rawStrafeOdometer - strafeOdometerOffset);
            myOpMode.telemetry.addData("Dist Y:X", "%5.2f %5.2f", driveDistance, strafeDistance);
            myOpMode.telemetry.addData("Heading:Rate", "%5.2f %5.2f", heading, turnRate);
            myOpMode.telemetry.addData("Field X:Y", "%5.2f %5.2f", fieldX, fieldY);
        }
        return true;
    }

    public void drive(double distanceInches, double power, double holdTime) {
        resetOdometry();
        driveController.reset(distanceInches, power);
        strafeController.reset(0);
        yawController.reset();
        holdTimer.reset();

        while (myOpMode.opModeIsActive() && readSensors()) {
            moveRobot(driveController.getOutput(driveDistance),
                    strafeController.getOutput(strafeDistance),
                    yawController.getOutput(heading));

            if (driveController.inPosition() && yawController.inPosition()) {
                if (holdTimer.time() > holdTime) break;
            } else {
                holdTimer.reset();
            }
            myOpMode.sleep(10);
        }
        stopRobot();
    }

    public void strafe(double distanceInches, double power, double holdTime) {
        resetOdometry();
        driveController.reset(0);
        strafeController.reset(distanceInches, power);
        yawController.reset();
        holdTimer.reset();

        while (myOpMode.opModeIsActive() && readSensors()) {
            moveRobot(driveController.getOutput(driveDistance),
                    strafeController.getOutput(strafeDistance),
                    yawController.getOutput(heading));

            if (strafeController.inPosition() && yawController.inPosition()) {
                if (holdTimer.time() > holdTime) break;
            } else {
                holdTimer.reset();
            }
            myOpMode.sleep(10);
        }
        stopRobot();
    }

    public void turnTo(double headingDeg, double power, double holdTime) {
        yawController.reset(headingDeg, power);
        holdTimer.reset();

        while (myOpMode.opModeIsActive() && readSensors()) {
            moveRobot(0, 0, yawController.getOutput(heading));

            if (yawController.inPosition()) {
                if (holdTimer.time() > holdTime) break;
            } else {
                holdTimer.reset();
            }
            myOpMode.sleep(10);
        }
        stopRobot();
    }

    public void resetFieldPose(double x, double y, double headingDeg) {
        readSensors();
        fieldX = x;
        fieldY = y;
        headingOffset = rawHeading - headingDeg;
        heading = headingDeg;
        lastFieldDriveTicks = rawDriveOdometer;
        lastFieldStrafeTicks = rawStrafeOdometer;
        lastPoseHeadingDeg = headingDeg;
    }

    public void driveBezier(double startHeadingDeg, double endHeadingDeg,
                             double forwardInches, double leftInches,
                             double power, double holdTime) {
        readSensors();

        double startX = fieldX;
        double startY = fieldY;
        double currentHeadingRad = Math.toRadians(heading);

        double endX = startX + (forwardInches * Math.cos(currentHeadingRad) - leftInches * Math.sin(currentHeadingRad));
        double endY = startY + (forwardInches * Math.sin(currentHeadingRad) + leftInches * Math.cos(currentHeadingRad));

        double straightDist = Math.hypot(endX - startX, endY - startY);
        double handleLen = Math.max(straightDist * BEZIER_HANDLE_FRACTION, BEZIER_MIN_HANDLE);

        double startHeadingRad = Math.toRadians(startHeadingDeg);
        double endHeadingRad = Math.toRadians(endHeadingDeg);

        double[] p0 = {startX, startY};
        double[] p3 = {endX, endY};

        double[] p1 = {startX + handleLen * Math.cos(startHeadingRad), startY + handleLen * Math.sin(startHeadingRad)};
        double[] p2 = {endX - handleLen * Math.cos(endHeadingRad), endY - handleLen * Math.sin(endHeadingRad)};

        int numPoints = (int) Math.max(20, straightDist * PATH_POINTS_PER_INCH);
        ArrayList<double[]> pathPoints = generateBezier(p0, p1, p2, p3, numPoints);

        followPath(pathPoints, startHeadingDeg, endHeadingDeg, power, holdTime);
    }

    private ArrayList<double[]> generateBezier(double[] p0, double[] p1, double[] p2, double[] p3, int numPoints) {
        ArrayList<double[]> points = new ArrayList<>();
        for (int i = 0; i <= numPoints; i++) {
            double t = (double) i / numPoints;
            double mt = 1 - t;
            double px = mt*mt*mt*p0[0] + 3*mt*mt*t*p1[0] + 3*mt*t*t*p2[0] + t*t*t*p3[0];
            double py = mt*mt*mt*p0[1] + 3*mt*mt*t*p1[1] + 3*mt*t*t*p2[1] + t*t*t*p3[1];
            points.add(new double[]{px, py});
        }
        return points;
    }

    private void followPath(ArrayList<double[]> pathPoints, double startHeadingDeg, double endHeadingDeg,
                             double power, double holdTime) {
        double[] endPoint = pathPoints.get(pathPoints.size() - 1);
        holdTimer.reset();

        int searchStartIndex = 0;

        while (myOpMode.opModeIsActive() && readSensors()) {
            double distToEnd = Math.hypot(endPoint[0] - fieldX, endPoint[1] - fieldY);
            double headingErrorToEnd = normalizeDeg(endHeadingDeg - heading);

            if (distToEnd < PATH_POSITION_TOLERANCE && Math.abs(headingErrorToEnd) < YAW_TOLERANCE) {
                if (holdTimer.time() > holdTime) break;
            } else {
                holdTimer.reset();
            }

            double[] target = endPoint;
            double progress = 1.0;
            int targetIndex = pathPoints.size() - 1;
            for (int i = searchStartIndex; i < pathPoints.size(); i++) {
                double[] pt = pathPoints.get(i);
                double dist = Math.hypot(pt[0] - fieldX, pt[1] - fieldY);
                if (dist >= PATH_LOOKAHEAD) {
                    target = pt;
                    progress = (double) i / (pathPoints.size() - 1);
                    targetIndex = i;
                    break;
                }
            }

            if (distToEnd < PATH_LOOKAHEAD) {
                target = endPoint;
                progress = 1.0;
                targetIndex = pathPoints.size() - 1;
            }
            searchStartIndex = targetIndex;

            double desiredHeading = startHeadingDeg + (endHeadingDeg - startHeadingDeg) * progress;
            double curvature = estimateCurvature(pathPoints, targetIndex);
            driveTowardFieldPoint(target, desiredHeading, power, curvature);

            if (showTelemetry) {
                myOpMode.telemetry.addData("Path target", "(%.1f, %.1f)", target[0], target[1]);
                myOpMode.telemetry.addData("Path distToEnd", "%.2f", distToEnd);
                myOpMode.telemetry.addData("Path desiredHeading", "%.1f", desiredHeading);
                myOpMode.telemetry.addData("Path curvature", "%.4f", curvature);
            }
            myOpMode.sleep(10);
        }
        stopRobot();
    }

    private double estimateCurvature(ArrayList<double[]> pathPoints, int index) {
        int prevIndex = Math.max(index - 1, 0);
        int nextIndex = Math.min(index + 1, pathPoints.size() - 1);
        if (prevIndex == nextIndex) return 0;

        double[] pPrev = pathPoints.get(prevIndex);
        double[] pCurr = pathPoints.get(index);
        double[] pNext = pathPoints.get(nextIndex);

        double v1x = pCurr[0] - pPrev[0], v1y = pCurr[1] - pPrev[1];
        double v2x = pNext[0] - pCurr[0], v2y = pNext[1] - pCurr[1];

        double len1 = Math.hypot(v1x, v1y);
        double len2 = Math.hypot(v2x, v2y);
        if (len1 < 1e-6 || len2 < 1e-6) return 0;

        double angle1 = Math.atan2(v1y, v1x);
        double angle2 = Math.atan2(v2y, v2x);
        double deltaAngle = normalizeDeg(Math.toDegrees(angle2 - angle1));
        double avgSegLen = (len1 + len2) / 2.0;

        return Math.toRadians(deltaAngle) / avgSegLen;
    }

    private void driveTowardFieldPoint(double[] target, double desiredHeadingDeg, double maxPower, double curvature) {
        double errX = target[0] - fieldX;
        double errY = target[1] - fieldY;
        double headingRad = Math.toRadians(heading);

        double robotForward = errX * Math.cos(headingRad) + errY * Math.sin(headingRad);
        double robotLeft = -errX * Math.sin(headingRad) + errY * Math.cos(headingRad);

        double headingErrorDeg = normalizeDeg(desiredHeadingDeg - heading);

        double headingErrorFraction = Math.min(Math.abs(headingErrorDeg) / 90.0, 1.0);
        double headingScale = 1.0 - 0.8 * headingErrorFraction;

        double curvatureScale = 1.0 / (1.0 + CURVATURE_SLOWDOWN_GAIN * Math.abs(curvature));
        curvatureScale = Math.max(curvatureScale, MIN_CURVATURE_SCALE);

        double translationScale = headingScale * curvatureScale;

        double forwardPower = Range.clip(robotForward * PATH_DRIVE_GAIN * translationScale, -maxPower, maxPower);
        double leftPower = Range.clip(robotLeft * PATH_DRIVE_GAIN * translationScale, -maxPower, maxPower);
        double turnPower = Range.clip(headingErrorDeg * YAW_GAIN, -maxPower, maxPower);

        moveRobot(forwardPower, leftPower, turnPower);
    }

    private double normalizeDeg(double angleDeg) {
        while (angleDeg > 180) angleDeg -= 360;
        while (angleDeg <= -180) angleDeg += 360;
        return angleDeg;
    }

    public void moveRobot(double drive, double strafe, double yaw) {
        double lf = drive - strafe - yaw;
        double rf = drive + strafe + yaw;
        double lb = drive + strafe - yaw;
        double rb = drive - strafe + yaw;

        double max = Math.max(Math.abs(lf), Math.abs(rf));
        max = Math.max(max, Math.abs(lb));
        max = Math.max(max, Math.abs(rb));
        if (max > 1.0) {
            lf /= max; rf /= max; lb /= max; rb /= max;
        }

        lfMotor.setPower(lf);
        rfMotor.setPower(rf);
        lbMotor.setPower(lb);
        rbMotor.setPower(rb);

        if (showTelemetry) {
            myOpMode.telemetry.addData("Axes D:S:Y", "%5.2f %5.2f %5.2f", drive, strafe, yaw);
            myOpMode.telemetry.addData("Wheels lf:rf:lb:rb", "%5.2f %5.2f %5.2f %5.2f", lf, rf, lb, rb);
            myOpMode.telemetry.update();
        }
    }

    public void stopRobot() {
        moveRobot(0, 0, 0);
    }

    public void resetOdometry() {
        readSensors();
        driveOdometerOffset = rawDriveOdometer;
        driveDistance = 0.0;
        driveController.reset(0);

        strafeOdometerOffset = rawStrafeOdometer;
        strafeDistance = 0.0;
        strafeController.reset(0);
    }

    public void resetHeading() {
        readSensors();
        headingOffset = rawHeading;
        yawController.reset(0);
        heading = 0;
    }

    public double getHeading() { return heading; }
    public double getTurnRate() { return turnRate; }
    public void showTelemetry(boolean show) { showTelemetry = show; }
}

class ProportionalControl {
    double lastOutput;
    double gain;
    double accelLimit;
    double defaultOutputLimit;
    double liveOutputLimit;
    double setPoint;
    double tolerance;
    double deadband;
    boolean circular;
    boolean inPosition;
    double minPower;
    ElapsedTime cycleTime = new ElapsedTime();

    public ProportionalControl(double gain, double accelLimit, double outputLimit,
                                double tolerance, double deadband, boolean circular, double minPower) {
        this.gain = gain;
        this.accelLimit = accelLimit;
        this.defaultOutputLimit = outputLimit;
        this.liveOutputLimit = outputLimit;
        this.tolerance = tolerance;
        this.deadband = deadband;
        this.circular = circular;
        this.minPower = minPower;
        reset(0.0);
    }

    public double getOutput(double input) {
        double error = setPoint - input;
        double dV = cycleTime.seconds() * accelLimit;
        double output;

        if (circular) {
            while (error > 180) error -= 360;
            while (error <= -180) error += 360;
        }

        inPosition = (Math.abs(error) < tolerance);

        if (Math.abs(error) <= deadband) {
            output = 0;
        } else {
            output = error * gain;
            output = Range.clip(output, -liveOutputLimit, liveOutputLimit);

            if (Math.abs(output) < minPower) {
                output = Math.copySign(minPower, error);
            }

            if ((output - lastOutput) > dV) {
                output = lastOutput + dV;
            } else if ((output - lastOutput) < -dV) {
                output = lastOutput - dV;
            }
        }
        lastOutput = output;
        cycleTime.reset();
        return output;
    }

    public boolean inPosition() { return inPosition; }
    public double getSetpoint() { return setPoint; }

    public void reset(double setPoint, double powerLimit) {
        liveOutputLimit = Math.abs(powerLimit);
        this.setPoint = setPoint;
        reset();
    }

    public void reset(double setPoint) {
        liveOutputLimit = defaultOutputLimit;
        this.setPoint = setPoint;
        reset();
    }

    public void reset() {
        cycleTime.reset();
        inPosition = false;
        lastOutput = 0.0;
    }
}
