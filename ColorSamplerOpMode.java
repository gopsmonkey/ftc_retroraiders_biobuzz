package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import org.firstinspires.ftc.robotcore.external.hardware.camera.WebcamName;
import org.firstinspires.ftc.vision.VisionPortal;
import org.firstinspires.ftc.vision.opencv.ImageRegion;
import org.firstinspires.ftc.vision.opencv.PredominantColorProcessor;
import android.graphics.Color;

/**
 * ColorSamplerOpMode
 * -------------------
 * A throwaway diagnostic tool, NOT part of your real autonomous. Point the camera at your
 * actual pollen (or a stand-in) and this reads out the color values seen in a small box in
 * the center of frame, live, so you can pick real HSV numbers for POLLEN_HUE_RANGE /
 * POLLEN_SAT_RANGE / POLLEN_VAL_RANGE in PollenAutoNav instead of guessing.
 *
 * HOW TO USE
 *  1. Paste this in as its own file: ColorSamplerOpMode.java
 *  2. Run it, hold your pollen (or a same-colored stand-in) centered in the little box shown
 *     on the Driver Station's Camera Stream preview.
 *  3. Read the telemetry - it updates live. Try several distances, angles, and lighting
 *     conditions, and write down the min/max you see across all of them (not just one).
 *  4. Also aim it at a big BROWN object (whatever's been getting misdetected) and note
 *     those values too - that tells you exactly how close brown sits to your pollen range,
 *     which is what you need to know to separate them.
 *  5. Set your real POLLEN_HUE/SAT/VAL_RANGE in PollenAutoNav a little WIDER than what you
 *     observed on real pollen (lighting varies at competition), but narrow enough to clear
 *     whatever you measured on the brown object.
 *
 * NOTE ON THE API
 *  result.rgb is a packed ARGB color int (standard android.graphics.Color format), not an
 *  object - unpack with Color.red()/green()/blue(). This SDK version's Result has no
 *  built-in HSV field, so HSV is computed here via Color.RGBToHSV(), which returns Hue as
 *  0-360 degrees and Saturation/Value as 0.0-1.0 (not 0-255). Keep that scale in mind when
 *  you go to set POLLEN_HUE_RANGE/POLLEN_SAT_RANGE/POLLEN_VAL_RANGE in PollenAutoNav - if
 *  ColorBlobLocatorProcessor's custom ColorRange expects a different scale (e.g. 0-255 for
 *  all three, which is common in OpenCV-based FTC samples), convert accordingly rather than
 *  pasting these numbers in directly.
 */
@TeleOp(name = "Color Sampler (Diagnostic)", group = "Diagnostic")
public class ColorSamplerOpMode extends LinearOpMode {

    private static final String WEBCAM_NAME = "Webcam 1";
    private static final int CAMERA_WIDTH = 320;
    private static final int CAMERA_HEIGHT = 240;

    // Size of the little sample box in the center of frame, as a fraction of the full frame
    // (unity coordinates: -1.0 to 1.0 across the whole image). Smaller = more precise but
    // easier to miss the object; bigger = easier to hit but averages in background pixels.
    private static final double SAMPLE_BOX_HALF_WIDTH = 0.15;
    private static final double SAMPLE_BOX_HALF_HEIGHT = 0.15;

    private VisionPortal visionPortal;
    private PredominantColorProcessor colorSampler;

    @Override
    public void runOpMode() {

        colorSampler = new PredominantColorProcessor.Builder()
                .setRoi(ImageRegion.asUnityCenterCoordinates(
                        -SAMPLE_BOX_HALF_WIDTH, SAMPLE_BOX_HALF_HEIGHT,
                        SAMPLE_BOX_HALF_WIDTH, -SAMPLE_BOX_HALF_HEIGHT))
                // Swatches are just for a rough "closest named color" readout - the real
                // numbers you want are the raw HSV/RGB values printed below, not this.
                .setSwatches(
                        PredominantColorProcessor.Swatch.RED,
                        PredominantColorProcessor.Swatch.ORANGE,
                        PredominantColorProcessor.Swatch.YELLOW,
                        PredominantColorProcessor.Swatch.GREEN,
                        PredominantColorProcessor.Swatch.BLUE,
                        PredominantColorProcessor.Swatch.WHITE,
                        PredominantColorProcessor.Swatch.BLACK
                )
                .build();

        visionPortal = new VisionPortal.Builder()
                .setCamera(hardwareMap.get(WebcamName.class, WEBCAM_NAME))
                .setCameraResolution(new android.util.Size(CAMERA_WIDTH, CAMERA_HEIGHT))
                .addProcessor(colorSampler)
                .build();

        telemetry.addLine("Point camera at pollen (or brown object), hold it centered.");
        telemetry.addLine("Values update live once you press play.");
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {

            PredominantColorProcessor.Result result = colorSampler.getAnalysis();

            // result.rgb is a packed ARGB color int (standard Android format), not an
            // object - unpack it with android.graphics.Color's static helpers.
            int r = Color.red(result.rgb);
            int g = Color.green(result.rgb);
            int b = Color.blue(result.rgb);

            // This SDK version's Result has no built-in HSV field, so compute it ourselves
            // from the unpacked RGB. Color.RGBToHSV gives Hue as 0-360 degrees, Saturation
            // and Value as 0.0-1.0 (NOT 0-255) - keep that in mind when setting a custom
            // ColorRange later, since that class may expect a different numeric scale.
            float[] hsvArr = new float[3];
            Color.RGBToHSV(r, g, b, hsvArr);
            float hue = hsvArr[0]; // 0-360
            float sat = hsvArr[1]; // 0.0-1.0
            float val = hsvArr[2]; // 0.0-1.0

            telemetry.addLine("=== Closest swatch match ===");
            telemetry.addData("Swatch", result.closestSwatch);

            telemetry.addLine("=== RGB (0-255) ===");
            telemetry.addData("R", r);
            telemetry.addData("G", g);
            telemetry.addData("B", b);

            telemetry.addLine("=== HSV (H: 0-360 deg, S/V: 0.0-1.0) ===");
            telemetry.addData("H", "%.1f", hue);
            telemetry.addData("S", "%.3f", sat);
            telemetry.addData("V", "%.3f", val);

            telemetry.addLine();
            telemetry.addLine("Move the object around (distance/angle/lighting) and note");
            telemetry.addLine("the MIN and MAX you see for each value, not just one reading.");

            telemetry.update();
        }

        visionPortal.close();
    }
}
