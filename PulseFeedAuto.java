package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.util.ElapsedTime;

@Autonomous(name = "Pulse Feed Auto", group = "Match")
public class PulseFeedAuto extends LinearOpMode {

    private static final double SHOOT_VELOCITY = ShooterConfig.PRESET_MID;
    private static final double SPINUP_TIMEOUT_S = 3.0;
    private static final int PULSES = 6;
    private static final double BREAK_MS = 750;

    @Override
    public void runOpMode() {
        ShooterController.enableBulkCaching(hardwareMap);
        ShooterController shooter = new ShooterController(hardwareMap);
        shooter.setIntakeRequest(ShooterController.IntakeRequest.OFF);

        telemetry.addLine("Ready. Spins up, waits for speed, then pulses the intake forward.");
        if (!ShooterConfig.INTAKE_HAS_ENCODER) telemetry.addLine("WON'T FEED: pulses need INTAKE_HAS_ENCODER = true");
        telemetry.update();
        waitForStart();
        if (isStopRequested()) return;

        ElapsedTime timer = new ElapsedTime();
        shooter.spinUp(SHOOT_VELOCITY);
        while (opModeIsActive() && !shooter.isAtSpeed() && timer.seconds() < SPINUP_TIMEOUT_S) {
            shooter.update();
            telemetry.addData("Step", "spinning up");
            shooter.addTelemetry(telemetry);
            telemetry.update();
        }

        for (int n = 1; n <= PULSES && opModeIsActive(); n++) {
            shooter.requestFeedPulse();
            shooter.update();
            while (opModeIsActive() && shooter.isPulsing()) {
                shooter.update();
                telemetry.addData("Step", "pulse %d / %d", n, PULSES);
                shooter.addTelemetry(telemetry);
                telemetry.update();
            }
            ElapsedTime wait = new ElapsedTime();
            while (opModeIsActive() && wait.milliseconds() < BREAK_MS) {
                shooter.update();
                telemetry.addData("Step", "break after pulse %d", n);
                shooter.addTelemetry(telemetry);
                telemetry.update();
            }
        }

        shooter.shutdown();
    }
}
