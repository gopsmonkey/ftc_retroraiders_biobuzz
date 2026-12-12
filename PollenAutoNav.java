package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.hardware.DcMotor;
import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.opencv.ColorBlobLocatorProcessor;
import org.firstinspires.ftc.vision.opencv.ColorRange;
import org.firstinspires.ftc.vision.opencv.ImageRegion;

import java.util.List;

/**
 * PollenAutoNav (drivetrain-only version)
 * ----------------------------------------
 * Drives a bare mecanum chassis (four drive motors, no intake yet) toward
 * whichever "pollen" the camera can see, using the SDK's built-in
 * ColorBlobLocatorProcessor. It searches, turns to center the ball, drives
 * up to it, stops at a set distance, then goes back to searching for the
 * next one. No intake/grab logic — this is purely "find it and get to it."
 *
 * HOW TO USE THIS FILE
 *  1. Drop it in your TeamCode module (org.firstinspires.ftc.teamcode).
 *  2. In your Robot Controller configuration, name your webcam "Webcam 1"
 *     (or change WEBCAM_NAME below to match).
 *  3. Motor names are already set to match your chassis config: lfMotor,
 *     rfMotor, lbMotor, rbMotor (same as MecanumOdometryRobot/DriverTeleOp).
 *  4. Tune the constants in the CONFIG block — especially the color range
 *     for pollen, which you can't know for certain until you have the
 *     real game piece or the manual (kickoff Sept 12). Use FTC Dashboard
 *     or the live camera preview to dial it in rather than guessing.
 *
 * ASSUMPTIONS
 *  - Mecanum drivetrain: lfMotor, rfMotor, lbMotor, rbMotor, with the same
 *    direction convention (left side reversed) and yaw sign convention
 *    (left(+)/right(-)) used throughout MecanumOdometryRobot/DriverTeleOp,
 *    so this drives identically to the rest of your codebase.
 *  - A single USB webcam (e.g. Logitech C270) mounted facing forward.
 *
 * NOTE ON EXACT SDK METHOD NAMES
 *  ColorBlobLocatorProcessor's exact builder/accessor method names have
 *  shifted slightly between SDK releases, and this is written before the
 *  2026-2027 season's SDK update is public. Cross-check method names
 *  against the current "ConceptVisionColorLocator" sample that ships with
 *  the FTC SDK -- the overall structure/control logic below still applies
 *  even if a method name moves.
 */
@Autonomous(name = "Pollen Auto Nav (Drivetrain Only)", group = "Pollen")
public class PollenAutoNav extends LinearOpMode {

    // ======================= CONFIG / TUNABLES =======================

    private static final String WEBCAM_NAME = "Webcam 1";

    // Camera working resolution used for vision processing.
    private static final int CAMERA_WIDTH = 320;
    private static final int CAMERA_HEIGHT = 240;

    // TODO: TUNE THIS once you have real pollen or the color spec from the
    // manual. Start broad, then narrow it down with live telemetry /
    // FTC Dashboard rather than redeploying code every time.
    private static final float[] POLLEN_HUE_RANGE = {20f, 35f};   // hue degrees
    private static final float[] POLLEN_SAT_RANGE = {80f, 255f};  // saturation
    private static final float[] POLLEN_VAL_RANGE = {80f, 255f};  // value/brightness

    // Blob filtering -- reject anything that isn't plausibly a round pollen.
    private static final double MIN_BLOB_AREA_PX = 60;
    private static final double MAX_BLOB_AREA_PX = 25000;
    private static final double MIN_CIRCULARITY = 0.65; // 1.0 == perfect circle

    // Alignment control (turning to center the blob horizontally).
    private static final double ALIGN_KP = 0.0035;      // power per pixel of error (bumped up - was too slow)
    private static final double ALIGN_TOLERANCE_PX = 12;
    private static final double MAX_TURN_POWER = 0.55;  // bumped up - was too slow

    // Approach control (driving forward once roughly aligned).
    private static final double APPROACH_POWER = 0.32;
    private static final double APPROACH_KP_CORRECTION = 0.002; // smaller gain while rolling
    // Blob radius (in pixels) at which we consider ourselves "arrived."
    // Calibrate by placing a real pollen ball at the distance you want the
    // robot to stop at, and reading the radius the processor reports there.
    private static final double TARGET_BLOB_RADIUS_PX = 55;

    // Timeouts (milliseconds) so autonomous never gets stuck.
    private static final long SEARCH_ROTATE_TIMEOUT_MS = 4000;
    private static final long APPROACH_TIMEOUT_MS = 3000;
    private static final long ARRIVED_PAUSE_MS = 500;   // brief stop/confirm at target
    private static final long BACKOFF_TIME_MS = 400;

    private static final double SEARCH_TURN_POWER = 0.35; // bumped up - was too slow
    private static final double BACKOFF_POWER = -0.25;

    // Directional recovery: if the blob disappears (e.g. it rolls out of frame), turn the
    // SAME direction it was last seen drifting toward, rather than immediately falling back
    // to a generic full-speed scan - this re-centers it in view much faster in the common
    // case where it just rolled slightly out of the edge of the camera's FOV.
    private static final double RECOVER_TURN_POWER = 0.45;
    private static final long RECOVER_TIMEOUT_MS = 700; // give up and do a full scan after this

    // ======================= STATE ===================================

    private enum State { SEARCHING, ALIGNING, APPROACHING, RECOVERING, ARRIVED, BACKING_OFF }

    // ======================= HARDWARE =================================

    private DcMotor lfMotor, rfMotor, lbMotor, rbMotor;

    private VisionPortal visionPortal;
    private ColorBlobLocatorProcessor pollenLocator;

    private int pollenReached = 0;
    // Remembers which way the blob was drifting before it disappeared, so RECOVERING knows
    // which direction to turn (updated any time a blob is visible, in any state).
    private double lastKnownErrorPx = 0;
    // Where to fall back to if RECOVERING times out without reacquiring the blob - SEARCHING
    // (from ALIGNING, do a full scan) or ARRIVED (from APPROACHING, treat as close enough).
    private State recoverFallbackState = State.SEARCHING;

    @Override
    public void runOpMode() {
        initHardware();
        initVision();

        telemetry.addLine("Ready. Waiting for start...");
        telemetry.update();
        waitForStart();

        State state = State.SEARCHING;
        long stateStartTime = System.currentTimeMillis();

        while (opModeIsActive()) {

            List<ColorBlobLocatorProcessor.Blob> blobs = pollenLocator.getBlobs();
            ColorBlobLocatorProcessor.Blob best = pickBestBlob(blobs);

            if (best != null) {
                lastKnownErrorPx = blobCenterX(best) - (CAMERA_WIDTH / 2.0);
            }

            switch (state) {

                case SEARCHING: {
                    if (best != null) {
                        stopDrive();
                        state = State.ALIGNING;
                        stateStartTime = System.currentTimeMillis();
                        break;
                    }
                    // No pollen visible yet -- rotate slowly to scan for one.
                    driveMecanum(0, 0, SEARCH_TURN_POWER);
                    if (elapsed(stateStartTime) > SEARCH_ROTATE_TIMEOUT_MS) {
                        // Completed a scan without finding anything. In a
                        // real autonomous you'd probably drive to a new
                        // part of the field here before scanning again,
                        // rather than spin in place forever.
                        stateStartTime = System.currentTimeMillis();
                    }
                    break;
                }

                case ALIGNING: {
                    if (best == null) {
                        recoverFallbackState = State.SEARCHING;
                        state = State.RECOVERING;
                        stateStartTime = System.currentTimeMillis();
                        break;
                    }
                    double errorPx = blobCenterX(best) - (CAMERA_WIDTH / 2.0);
                    // Negative sign: yaw is left(+)/right(-) in driveMecanum, so a blob to the
                    // RIGHT of center (errorPx > 0) needs a right turn, i.e. negative yaw. If
                    // the robot turns the wrong way when testing, flip this sign.
                    double turnPower = clamp(-ALIGN_KP * errorPx, -MAX_TURN_POWER, MAX_TURN_POWER);
                    driveMecanum(0, 0, turnPower);

                    if (Math.abs(errorPx) < ALIGN_TOLERANCE_PX) {
                        stopDrive();
                        state = State.APPROACHING;
                        stateStartTime = System.currentTimeMillis();
                    }
                    break;
                }

                case APPROACHING: {
                    if (best == null) {
                        // Lost the blob mid-approach - it may have rolled sideways out of
                        // frame rather than gone out of reach, so try a quick directional
                        // recovery turn first before assuming we've arrived.
                        recoverFallbackState = State.ARRIVED;
                        state = State.RECOVERING;
                        stateStartTime = System.currentTimeMillis();
                        break;
                    }

                    double errorPx = blobCenterX(best) - (CAMERA_WIDTH / 2.0);
                    // Same sign convention as the ALIGNING state above - flip if it turns wrong.
                    double turnCorrection = clamp(-APPROACH_KP_CORRECTION * errorPx,
                            -MAX_TURN_POWER, MAX_TURN_POWER);
                    driveMecanum(APPROACH_POWER, 0, turnCorrection);

                    double radius = blobRadius(best);
                    if (radius >= TARGET_BLOB_RADIUS_PX) {
                        stopDrive();
                        state = State.ARRIVED;
                        stateStartTime = System.currentTimeMillis();
                    } else if (elapsed(stateStartTime) > APPROACH_TIMEOUT_MS) {
                        // Took too long to close the distance -- bail out
                        // rather than risk driving into a wall.
                        stopDrive();
                        state = State.BACKING_OFF;
                        stateStartTime = System.currentTimeMillis();
                    }
                    break;
                }

                case RECOVERING: {
                    if (best != null) {
                        // Reacquired it - re-check alignment from scratch rather than
                        // assuming we're still lined up after however far it drifted.
                        stopDrive();
                        state = State.ALIGNING;
                        stateStartTime = System.currentTimeMillis();
                        break;
                    }

                    // Turn the SAME direction the blob was last seen drifting toward - if it
                    // exited to the right of frame (lastKnownErrorPx > 0), turning right is
                    // the fastest way to bring it back into view. Same sign convention as
                    // ALIGNING/APPROACHING above (yaw is left(+)/right(-)) - flip if needed.
                    double recoverTurn = (lastKnownErrorPx > 0 ? -1 : 1) * RECOVER_TURN_POWER;
                    driveMecanum(0, 0, recoverTurn);

                    if (elapsed(stateStartTime) > RECOVER_TIMEOUT_MS) {
                        // Didn't find it quickly by turning that way - give up on the
                        // targeted recovery and fall back to the original behavior.
                        stopDrive();
                        state = recoverFallbackState;
                        stateStartTime = System.currentTimeMillis();
                    }
                    break;
                }

                case ARRIVED: {
                    stopDrive();
                    if (elapsed(stateStartTime) > ARRIVED_PAUSE_MS) {
                        pollenReached++;
                        telemetry.addData("Pollen reached", pollenReached);
                        state = State.SEARCHING;
                        stateStartTime = System.currentTimeMillis();
                    }
                    break;
                }

                case BACKING_OFF: {
                    driveMecanum(BACKOFF_POWER, 0, 0);
                    if (elapsed(stateStartTime) > BACKOFF_TIME_MS) {
                        stopDrive();
                        state = State.SEARCHING;
                        stateStartTime = System.currentTimeMillis();
                    }
                    break;
                }
            }

            telemetry.addData("State", state);
            telemetry.addData("Blobs seen", blobs.size());
            if (best != null) {
                telemetry.addData("Best blob center X", blobCenterX(best));
                telemetry.addData("Best blob radius", blobRadius(best));
            }
            telemetry.update();
        }

        visionPortal.close();
    }

    // ======================= INIT HELPERS =============================

    private void initHardware() {
        lfMotor = hardwareMap.get(DcMotor.class, "lfMotor");
        rfMotor = hardwareMap.get(DcMotor.class, "rfMotor");
        lbMotor = hardwareMap.get(DcMotor.class, "lbMotor");
        rbMotor = hardwareMap.get(DcMotor.class, "rbMotor");

        // Same direction convention as MecanumOdometryRobot/DriverTeleOp: left side
        // reversed so positive power on all four motors drives straight forward.
        lfMotor.setDirection(DcMotor.Direction.REVERSE);
        lbMotor.setDirection(DcMotor.Direction.REVERSE);
    }

    private void initVision() {
        // Build the color-blob processor tuned for pollen. Exact builder
        // method names: verify against the SDK's ConceptVisionColorLocator
        // sample for your installed SDK version.
        pollenLocator = new ColorBlobLocatorProcessor.Builder()
                .setTargetColorRange(ColorRange.YELLOW)   // start with a preset;
                                                           // swap for a custom
                                                           // HSV range once tuned
                .setContourMode(ColorBlobLocatorProcessor.ContourMode.EXTERNAL_ONLY)
                .setRoi(ImageRegion.asUnityCenterCoordinates(-0.9, 0.9, 0.9, -0.9))
                .setDrawContours(true)
                .setBlurSize(5)
                .build();

        visionPortal = new VisionPortal.Builder()
                .setCamera(hardwareMap.get(WebcamName.class, WEBCAM_NAME))
                .setCameraResolution(new android.util.Size(CAMERA_WIDTH, CAMERA_HEIGHT))
                .addProcessor(pollenLocator)
                .build();
    }

    // ======================= VISION HELPERS ============================

    /** Pick the largest blob that passes our area/circularity filters. */
    private ColorBlobLocatorProcessor.Blob pickBestBlob(List<ColorBlobLocatorProcessor.Blob> blobs) {
        ColorBlobLocatorProcessor.Blob best = null;
        double bestArea = -1;

        for (ColorBlobLocatorProcessor.Blob b : blobs) {
            double area = b.getContourArea();
            double circularity = b.getCircularity();

            if (area < MIN_BLOB_AREA_PX || area > MAX_BLOB_AREA_PX) continue;
            if (circularity < MIN_CIRCULARITY) continue;

            if (area > bestArea) {
                bestArea = area;
                best = b;
            }
        }
        return best;
    }

    private double blobCenterX(ColorBlobLocatorProcessor.Blob b) {
        // Depending on SDK version this may be b.getBoxFit().center.x or a
        // dedicated circleFit accessor -- verify against current docs.
        return b.getBoxFit().center.x;
    }

    private double blobRadius(ColorBlobLocatorProcessor.Blob b) {
        // Prefer a circle-fit radius when available; falls back to an
        // approximation from area if your SDK version doesn't expose one.
        return Math.sqrt(b.getContourArea() / Math.PI);
    }

    // ======================= DRIVE HELPERS =============================

    /**
     * Mecanum drive mixing. axial = forward(+)/back(-), lateral =
     * left(+)/right(-), yaw = left(+)/right(-) - same sign convention as
     * MecanumOdometryRobot.moveRobot() so this matches your teleop/auto exactly.
     */
    private void driveMecanum(double axial, double lateral, double yaw) {
        double lf = axial - lateral - yaw;
        double rf = axial + lateral + yaw;
        double lb = axial + lateral - yaw;
        double rb = axial - lateral + yaw;

        double max = Math.max(1.0, Math.max(Math.abs(lf),
                Math.max(Math.abs(rf), Math.max(Math.abs(lb), Math.abs(rb)))));

        lfMotor.setPower(lf / max);
        rfMotor.setPower(rf / max);
        lbMotor.setPower(lb / max);
        rbMotor.setPower(rb / max);
    }

    private void stopDrive() {
        driveMecanum(0, 0, 0);
    }

    // ======================= MISC HELPERS ===============================

    private long elapsed(long since) {
        return System.currentTimeMillis() - since;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
