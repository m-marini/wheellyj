/*
 * Copyright (c) 2022-2026 Marco Marini, marco.marini@mmarini.org
 *
 *  Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 *
 *    END OF TERMS AND CONDITIONS
 *
 */

package org.mmarini.wheelly.apps;

import com.fasterxml.jackson.databind.JsonNode;
import hu.akarnokd.rxjava3.swing.SwingSchedulers;
import io.github.raghultech.markdown.swing.preview.SwingMarkdownWindowPreview;
import net.sourceforge.argparse4j.ArgumentParsers;
import net.sourceforge.argparse4j.impl.Arguments;
import net.sourceforge.argparse4j.inf.ArgumentParser;
import net.sourceforge.argparse4j.inf.ArgumentParserException;
import net.sourceforge.argparse4j.inf.Namespace;
import org.jetbrains.annotations.NotNull;
import org.mmarini.swing.Messages;
import org.mmarini.wheelly.control.ControllerApi;
import org.mmarini.wheelly.control.RobotStatus;
import org.mmarini.wheelly.mqtt.MqttRobot;
import org.mmarini.wheelly.robots.HeadStatus;
import org.mmarini.wheelly.robots.MotionStatus;
import org.mmarini.wheelly.robots.RobotApi;
import org.mmarini.wheelly.robots.RobotSpec;
import org.mmarini.wheelly.swing.ComMonitor;
import org.mmarini.wheelly.swing.ControllerStatusMapper;
import org.mmarini.wheelly.swing.SensorMonitor;
import org.mmarini.wheelly.swing.SensorsPanel;
import org.mmarini.wheelly.utils.Angle;
import org.mmarini.wheelly.utils.AppYaml;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.lang.Math.*;
import static java.lang.String.format;
import static org.mmarini.wheelly.robots.RobotSpec.DISTANCE_PER_PULSE;
import static org.mmarini.wheelly.robots.RobotSpec.ROBOT_TRACK;
import static org.mmarini.wheelly.swing.Utils.createFrame;
import static org.mmarini.wheelly.swing.Utils.layHorizontally;
import static org.mmarini.wheelly.utils.Angle.DEG0;
import static org.mmarini.yaml.Utils.fromFile;

/**
 * Executes a checkup of robot by
 * <ul>
 *     <li>scanning the lidar field of view from left to right,</li>
 *     <li>turning around clockwise and counterclockwise the robot,</li>
 *     <li>for directions 0, 90, 180, 270 DEG turn the robot in direction and move ahead and back</li>
 * </ul>
 * The final report shows
 * <ul>
 *     <li>the average front and rear distances of the lidars on three samples for each direction,</li>
 *     <li>the rotation required direction, the effective rotation, the rotation time and the angle and location error</li>
 *     <li>the move required direction, the effective rotation, the move power the angle and location error</li>
 * </ul>
 */
public class RobotCheckUp {
    public static final String CHECKUP_SCHEMA_YML = "https://mmarini.org/wheelly/checkup-schema-1.0";
    public static final long SCANNER_CHECK_TIMEOUT = 10000;
    public static final int SCANNER_CHECK_SAMPLES = 3;
    public static final int SCANNER_CHECK_NUMBER = 9;
    public static final int MAX_ROTATION_SPEED = 15;
    public static final long EXTENSION_DURATION = 5000;
    public static final long ROTATION_TIMEOUT = round(PI * ROBOT_TRACK / DISTANCE_PER_PULSE / MAX_ROTATION_SPEED * 1000) + EXTENSION_DURATION;
    public static final long HALT_TIMEOUT = 500;
    public static final Angle ROTATION_TOLERANCE = Angle.fromDeg(6);
    public static final int TEST_SPEED = RobotSpec.MAX_PPS / 2;
    public static final float MOVEMENT_DISTANCE = 0.6f;
    public static final long MOVEMENT_DURATION = round(MOVEMENT_DISTANCE / DISTANCE_PER_PULSE / TEST_SPEED * 1000) + EXTENSION_DURATION;
    public static final float DISTANCE_TOLERANCE = 0.25f;
    public static final float THRESHOLD_DISTANCE = 0.2f;
    private static final Logger logger = LoggerFactory.getLogger(RobotCheckUp.class);
    private static final Point2D.Float CENTRE_TARGET = new Point2D.Float();
    private static final Point2D.Float NORTH_TARGET = new Point2D.Float(0, MOVEMENT_DISTANCE);
    private static final Point2D.Float EAST_TARGET = new Point2D.Float(MOVEMENT_DISTANCE, 0);
    private static final Point2D.Float SOUTH_TARGET = new Point2D.Float(0, -MOVEMENT_DISTANCE);
    private static final Point2D.Float WEST_TARGET = new Point2D.Float(-MOVEMENT_DISTANCE, 0);

    /**
     * Returns the command line arguments parser
     */
    @NotNull
    private static ArgumentParser createParser() {
        ArgumentParser parser = ArgumentParsers.newFor(RobotCheckUp.class.getName()).build()
                .defaultHelp(true)
                .version(Messages.getString("Wheelly.title"))
                .description("Run manual control robot.");
        parser.addArgument("--version")
                .action(Arguments.version())
                .help("show the current version");
        parser.addArgument("-c", "--config")
                .setDefault("checkup.yml")
                .help("specify the yaml configuration file");
        parser.addArgument("-v", "--verbose")
                .action(Arguments.storeTrue())
                .help("print verbose output");
        return parser;
    }

    /**
     * Runs the checks
     *
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        try {
            new RobotCheckUp().init(args).run();
        } catch (Throwable e) {
            logger.error(e.getMessage(), e);
        }
    }

    private final ComMonitor comMonitor;
    private final JFrame frame;
    private final JFrame monitorFrame;
    private final JFrame sensorFrame;
    private final SensorMonitor sensorMonitor;
    private final SensorsPanel sensorPanel;
    private Function<RobotStatus, FinalResult> checkupProcess;
    private ControllerApi controller;
    private Namespace parseArgs;
    private RobotApi robot;

    /**
     * Creates the check
     */
    public RobotCheckUp() {
        this.sensorPanel = new SensorsPanel();
        this.comMonitor = new ComMonitor();
        this.sensorMonitor = new SensorMonitor();
        comMonitor.setPrintTimestamp(true);
        this.frame = createFrame(Messages.getString("RobotCheckUp.title"), sensorPanel);
        this.monitorFrame = comMonitor.createFrame();
        this.sensorFrame = sensorMonitor.createFrame();
        layHorizontally(frame, sensorFrame, monitorFrame);
        WindowAdapter windowAdapter = new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                onWindowClose(e);
            }
        };
        frame.addWindowListener(windowAdapter);
        sensorFrame.addWindowListener(windowAdapter);
        monitorFrame.addWindowListener(windowAdapter);

        sensorPanel.scanButton().addActionListener(this::onStartScan);
        sensorPanel.moveButton().addActionListener(this::onStartMove);
        sensorPanel.rotateButton().addActionListener(this::onStartRotate);
    }

    /**
     * Returns the checkup process
     *
     * @param checkUpScanner the checkup scanner function
     */
    private CompositeCheckupProcess createCheckUpProcess(Function<RobotStatus, List<ScannerResult>> checkUpScanner) {
        return new CompositeCheckupProcess(checkUpScanner);
    }

    /**
     * Returns the polling process for a scanner test.
     * <p>
     * Measures the signal for the scanner direction between -90 and 90 by 15 DEG
     * Each test takes 1.5 sec and tracks the direction and distance of each single measure
     *
     * @param directions the test directions
     */
    private Function<RobotStatus, List<ScannerResult>> createCheckUpScanner(Angle... directions) {
        return new Function<>() {
            private final List<ScannerResult> results = new ArrayList<>();
            private int currentTest = -1;
            private int measureFrontCount;
            private int measureRearCount;
            private long measureStart;
            private int sampleCount;
            private long scannerMoveTime;
            private float totFrontDistance;
            private float totRearDistance;

            @Override
            public List<ScannerResult> apply(RobotStatus status) {
                long time = status.robotTime();
                // Check for first sample
                if (currentTest < 0) {
                    // First sample
                    currentTest = 0;
                    // Check for no test required
                    if (currentTest == directions.length) {
                        // Execute a halt move command
                        controller.motionStatus(MotionStatus.halt());
                        controller.headStatus(HeadStatus.lookStraight());

                        sensorPanel.setInfo("");
                        return results;
                    }
                    // move head
                    controller.headStatus(HeadStatus.scan(directions[currentTest]));

                    // clean measures (time, counter, accumulator)
                    measureStart = time;
                    totFrontDistance = totRearDistance = 0;
                    sampleCount = 0;
                    measureFrontCount = measureRearCount = 0;
                    scannerMoveTime = 0;
                    // set scan command to the current test direction
                    controller.headStatus(HeadStatus.scan(directions[currentTest]));
                    logger.atInfo().log("Checking sensor to {} DEG ...", directions[currentTest].toIntDeg());
                    sensorPanel.setInfo(format("Checking sensor to %d DEG ...", directions[currentTest].toIntDeg()));
                }
                Angle sensDir = directions[currentTest];
                Angle dir = status.headDirection();
                // Check for head to the required direction
                if (dir.isCloseTo(sensDir)) {
                    // Increase scan counter
                    sampleCount++;
                    // Set head move time measure
                    if (scannerMoveTime == 0) {
                        scannerMoveTime = time - measureStart;
                    }
                    // add distance accumulator and increase the measure counter
                    float sensorFrontDistance = status.frontDistance();
                    if (sensorFrontDistance > 0) {
                        totFrontDistance += sensorFrontDistance;
                        measureFrontCount++;
                    }
                    float sensorRearDistance = status.rearDistance();
                    if (sensorRearDistance > 0) {
                        totRearDistance += sensorRearDistance;
                        measureRearCount++;
                    }
                    logger.atInfo().log("Sample measure counter {} ...", sampleCount);
                }
                // Check for scan completion
                if (sampleCount >= SCANNER_CHECK_SAMPLES || time >= measureStart + SCANNER_CHECK_TIMEOUT) {
                    // Computes the results
                    results.add(new ScannerResult(sensDir,
                            time - measureStart,
                            sampleCount > 0, scannerMoveTime,
                            measureFrontCount > 0 ? totFrontDistance / measureFrontCount : 0,
                            measureRearCount > 0 ? totRearDistance / measureRearCount : 0,
                            status.imuFailure()));
                    // step to next test
                    currentTest++;
                    // Check for last direction test
                    if (currentTest >= directions.length) {
                        controller.headStatus(HeadStatus.lookStraight());
                        sensorPanel.setInfo("");
                        return results;
                    }
                    // Move head the next direction
                    controller.headStatus(HeadStatus.scan(directions[currentTest]));

                    logger.atInfo().log("Checking sensor to {} ...", directions[currentTest].toIntDeg());
                    sensorPanel.setInfo(format("Checking sensor to %d ...", directions[currentTest].toIntDeg()));
                    // reset all measures
                    measureStart = time;
                    totFrontDistance = totRearDistance = 0;
                    sampleCount = 0;
                    measureFrontCount = measureRearCount = 0;
                    scannerMoveTime = 0;
                }
                return null;
            }
        };
    }

    /**
     * Initialises the check
     *
     * @param args the command line arguments
     * @throws ArgumentParserException in case of error
     */
    private RobotCheckUp init(String[] args) throws ArgumentParserException {
        parseArgs = createParser().parseArgs(args);
        this.sensorPanel.verbose(parseArgs.getBoolean("verbose"));
        return this;
    }

    private void onControlStatus(String status) {
        comMonitor.onControllerStatus(status);
        sensorMonitor.onControllerStatus(status);
    }

    /**
     * Handles the controller errors
     *
     * @param err the error
     */
    private void onControllerError(Throwable err) {
        comMonitor.onError(err);
        logger.atError().setCause(err).log("Controller error");
    }

    /**
     * Handles the flow error
     *
     * @param error the error
     */
    private void onFlowError(Throwable error) {
        logger.atError().setCause(error).log("Flow error");
    }

    /**
     * Processes and safely forwards sensor head orientation commands to the monitor subsystem.
     * <p>
     * This method schedules the dispatch of the command payload onto the Swing Event Dispatch Thread (EDT)
     * using {@link SwingUtilities#invokeLater(Runnable)}. This ensures thread-safe updates when synchronising
     * tracking alignment profiles with the user interface components.
     * </p>
     *
     * @param headStatus the new tracking and alignment command payload for the sensor head
     */
    private void onHeadStatusCommand(HeadStatus headStatus) {
        SwingUtilities.invokeLater(() ->
                sensorMonitor.onHeadStatusCommand(headStatus)
        );
    }

    /**
     * Handle inference
     *
     * @param status the status
     */
    private void onInference(RobotStatus status) {
        Function<RobotStatus, FinalResult> cp = checkupProcess;
        if (cp != null) {
            FinalResult result = cp.apply(status);
            if (result != null) {
                checkupProcess = null;
                SwingUtilities.invokeLater(() -> {
                    processResult(result);
                    sensorPanel.enableButtons(true);
                    sensorPanel.setStatus(status);
                    sensorMonitor.onStatus(status);
                });
            }
        }
    }

    /**
     * Processes and safely forwards locomotion commands to the monitor subsystem.
     * <p>
     * This method schedules the dispatch of the motion status payload onto the Swing Event Dispatch Thread (EDT)
     * using {@link SwingUtilities#invokeLater(Runnable)}. This ensures thread-safe updates when synchronising
     * movement profiles with the user interface components.
     * </p>
     *
     * @param motionStatus the new movement and locomotion command payload
     */
    private void onMotionStatusCommand(MotionStatus motionStatus) {
        SwingUtilities.invokeLater(() ->
                sensorMonitor.onMotionStatus(motionStatus)
        );
    }

    /**
     * Handles shutdown event (when controller has shut down)
     */
    private void onShutdown() {
        frame.dispose();
        monitorFrame.dispose();
        sensorFrame.dispose();
        System.exit(0);
    }

    /**
     * Handles start movement checkup
     *
     * @param actionEvent the event
     */
    private void onStartMove(ActionEvent actionEvent) {
        sensorPanel.enableButtons(false);
        startMoveCheckup();
    }

    /**
     * Handles start rotation checkup
     *
     * @param actionEvent the event
     */
    private void onStartRotate(ActionEvent actionEvent) {
        sensorPanel.enableButtons(false);
        startRotateCheckup();
    }

    /**
     * Handles start button event
     *
     * @param actionEvent the event
     */
    private void onStartScan(ActionEvent actionEvent) {
        sensorPanel.enableButtons(false);
        startScanCheckup();
    }

    /**
     * Handles the windows close
     *
     * @param ignoredWindowEvent the event
     */
    private void onWindowClose(WindowEvent ignoredWindowEvent) {
        if (controller != null) {
            controller.shutdown();
        }
    }

    /**
     * Process the result creating report frame
     *
     * @param result the result
     */
    private void processResult(FinalResult result) {
        List<String> lines = sensorPanel.verbose()
                ? result.getDetailsStream()
                : result.getSummaryStream();
        lines.forEach(line ->
                logger.atInfo().log("{}", line));
        String doc = lines.stream()
                .reduce((a, b) ->
                        a + b + System.lineSeparator())
                .orElse("");

        SwingUtilities.invokeLater(() -> {
            JEditorPane pane = new JEditorPane();
            pane.setContentType("text/html");
            pane.setEditable(false);
            pane.addHyperlinkListener(e -> {
                if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                    try {
                        Desktop.getDesktop().browse(e.getURL().toURI());
                    } catch (Exception ex) {
                        logger.atError().setCause(ex).log("Error opening browser");
                    }
                }
            });

            SwingMarkdownWindowPreview preview = new SwingMarkdownWindowPreview(doc);

            preview.setWindowTitle(Messages.getString("RobotCheckUp.result.title"));
            preview.setWindowSize(900, 700);
            preview.launchPreview();
        });
    }

    /**
     * Runs the check
     */
    private void run() throws Throwable {
        logger.info("Robot check started.");
        Path configFile = Path.of(parseArgs.getString("config"));
        JsonNode config = fromFile(configFile);
        WheellyJsonSchemas.instance().validateOrThrow(config, CHECKUP_SCHEMA_YML);

        logger.info("Creating robot ...");
        robot = AppYaml.robotFromJson(config);

        logger.info("Creating controller ...");
        controller = AppYaml.controllerFromJson(config);
        controller.init(robot);

        if (robot instanceof MqttRobot mqttRobot) {
            comMonitor.addRobot(mqttRobot);
        }
        controller.readErrors()
                .observeOn(SwingSchedulers.edt())
                .subscribe(
                        this::onControllerError,
                        this::onFlowError);

        // Create flow
        controller.readControllerStatus()
                .map(ControllerStatusMapper::map)
                .distinct()
                .observeOn(SwingSchedulers.edt())
                .subscribe(
                        this::onControlStatus,
                        this::onFlowError);
        controller.readShutdown()
                .subscribe(this::onShutdown,
                        this::onFlowError);
        controller.addOnRobotStatus(status ->
                SwingUtilities.invokeLater(() -> {
                            sensorMonitor.onStatus(status);
                            sensorPanel.setStatus(status);
                        }
                )
        );

        if (robot instanceof MqttRobot mqttRobot) {
            comMonitor.addRobot(mqttRobot);
        }
        controller.onInference(this::onInference);
        controller.onHeadStatus(this::onHeadStatusCommand);
        controller.onMotionStatus(this::onMotionStatusCommand);
        frame.setVisible(true);
        sensorFrame.setVisible(true);
        monitorFrame.setVisible(true);
        monitorFrame.setState(JFrame.ICONIFIED);

        controller.start();
        sensorPanel.setInfo("Controller started");
    }

    /**
     * Runs the check-up
     */
    private void startMoveCheckup() {

        checkupProcess = createCheckUpProcess(
                createCheckUpScanner())
                // turn the robot in directions 0, 90, 180, 20 DEG and move ahead and back in each step
                .addForwardTest(NORTH_TARGET)
                .addBackwardTest(CENTRE_TARGET)

                .addRotateTest(Angle.DEG90)
                .addForwardTest(EAST_TARGET)
                .addBackwardTest(CENTRE_TARGET)

                .addRotateTest(Angle.DEG180)
                .addForwardTest(SOUTH_TARGET)
                .addBackwardTest(CENTRE_TARGET)

                .addRotateTest(Angle.DEG270)
                .addForwardTest(WEST_TARGET)
                .addBackwardTest(CENTRE_TARGET)

                .addRotateTest(DEG0);
    }

    /**
     * Runs the check-up
     */
    private void startRotateCheckup() {
        checkupProcess = createCheckUpProcess(
                // Scan from left to right for the head field of view
                createCheckUpScanner())
                // Rotate clockwise and counterclockwise the robot
                .addRotateTest(DEG0)
                .addRotateTest(Angle.DEG90)
                .addRotateTest(Angle.DEG180)
                .addRotateTest(Angle.DEG270)
                .addRotateTest(DEG0)
                .addRotateTest(Angle.DEG270)
                .addRotateTest(Angle.DEG180)
                .addRotateTest(Angle.DEG90)
                .addRotateTest(DEG0);
    }

    /**
     * Runs the check-up
     */
    private void startScanCheckup() {
        float headRangeRad = robot.robotSpec().headFOV().toDeg() / 2;
        checkupProcess = createCheckUpProcess(
                // Scan from left to right for the head field of view
                createCheckUpScanner(
                        IntStream.range(0, SCANNER_CHECK_NUMBER)
                                .mapToObj(i ->
                                        Angle.fromDeg(round(headRangeRad * 2 * i / (SCANNER_CHECK_NUMBER - 1) - headRangeRad))
                                ).toArray(Angle[]::new))
        );
    }

    record FinalResult(List<ScannerResult> scannerResults, List<RotateResult> rotateResults,
                       List<MovementResult> moveResults) {

        public List<String> getDetailsStream() {
            long imuFailure = scannerResults.stream().filter(r -> r.imuFailure != 0).count() +
                    rotateResults.stream().filter(r -> r.imuFailure != 0).count() +
                    moveResults.stream().filter(r -> r.imuFailure != 0).count();
            long numScannerFailures = scannerResults.stream()
                    .filter(Predicate.not(ScannerResult::valid))
                    .count();
            long numRotationFailure = rotateResults.stream()
                    .filter(Predicate.not(RotateResult::valid))
                    .count();
            long numMovementFailure = moveResults.stream()
                    .filter(Predicate.not(MovementResult::valid))
                    .count();

            Stream.Builder<String> builder = Stream.builder();
            builder.add("# Check up details")
                    .add("")
                    .add(imuFailure > 0
                            ? format("**%d imu failure**", imuFailure)
                            : "No imu failure");
            if (!scannerResults.isEmpty()) {
                builder.add("")
                        .add("---")
                        .add("## Scanner checks")
                        .add("")
                        .add(numScannerFailures > 0
                                ? format("**Scanner check failures: %d/%d**", numScannerFailures, scannerResults.size())
                                : format("No failed scanner checks out of %d performed", scannerResults.size()))
                        .add("")
                        .add("| Direction | Result | Duration | Move time | Avg. front distance | Avg. rear distance |")
                        .add("|:-:|:-:|:-:|:-:|:-:|:-:|");
                for (ScannerResult scannerResult : scannerResults) {
                    builder.add(format(scannerResult.valid
                                    ? "| %d DEG | valid | %d ms | %d ms | %.3f m | %.3f m |"
                                    : "| **%d DEG** | **failed** | **%d ms** | **%d ms** | **%.3f m** | **%.3f m** |",
                            scannerResult.direction().toIntDeg(),
                            scannerResult.testDuration(),
                            scannerResult.moveTime(),
                            scannerResult.averageFrontDistance(),
                            scannerResult.averageRearDistance()));
                }
            }
            if (!rotateResults.isEmpty()) {
                builder.add("")
                        .add("---")
                        .add("## Rotation checks")
                        .add("")
                        .add(numRotationFailure > 0
                                ? format("**Rotation check failures: %d/%d**", numRotationFailure, rotateResults.size())
                                : format("No failed rotation checks out of %d performed", rotateResults.size()))
                        .add("")
                        .add(format("Rotation tolerance %d DEG", ROTATION_TOLERANCE.toIntDeg()))
                        .add(format("Centre tolerance %.2f m", DISTANCE_TOLERANCE))
                        .add("")
                        .add("| Direction | Result | Rotation | Duration | Direction Error | Centre Error | Rotation Speed |")
                        .add("|:-:|:-:|:-:|:-:|:-:|:-:|:-:|");
                for (RotateResult result : rotateResults) {
                    builder.add(format(result.valid()
                                    ? "| %d DEG | valid | %d DEG | %d ms | %d DEG | %.2f m | %.2f DEG/s |"
                                    : "| **%d DEG** | **failed** | **%d DEG** | **%d ms** | **%d DEG** | **%.2f m** | **%.2f DEG/s** |",
                            result.targetDir.toIntDeg(),
                            result.rotationAngle.toIntDeg(),
                            result.testDuration,
                            result.directionError.toIntDeg(),
                            result.locationError,
                            result.speed()));
                }
            }
            if (!moveResults.isEmpty()) {
                builder.add("")
                        .add("---")
                        .add("## Movement checks")
                        .add("")
                        .add(numMovementFailure > 0
                                ? format("**Movement checks failures: %d/%d**", numMovementFailure, moveResults.size())
                                : format("No failed movement checks out of %d performed", moveResults.size()))
                        .add("")
                        .add(format("Distance tolerance %.2f m", DISTANCE_TOLERANCE))
                        .add("")
                        .add("| Movement | Result | Target | Duration | Distance error |")
                        .add("|:-:|:-:|:-:|:-:|:-:|");
                for (MovementResult result : moveResults) {
                    builder.add(format(result.valid()
                                    ? "| %s | valid | %.1f, %.1f | %d ms | %.2f m |"
                                    : "| **%s** | **failed** | **%.1f, %.1f** | **%d ms** | **%.2f m** |",
                            result.forwardDirection ? "forward" : "backward",
                            result.target.getX(), result.target.getY(),
                            result.testDuration,
                            result.distanceError));
                }
            }
            return builder.build().toList();
        }

        public List<String> getSummaryStream() {
            long maxMoveDuration = scannerResults.stream()
                    .mapToLong(r -> r.moveTime)
                    .max()
                    .orElse(0);

            float minFrontDistance = Float.MAX_VALUE;
            Angle minFrontDistanceDirection = DEG0;
            float maxFrontDistance = 0;
            Angle maxFrontDistanceDirection = DEG0;
            boolean validFrontSamples = false;
            float minRearDistance = Float.MAX_VALUE;
            Angle minRearDistanceDirection = DEG0;
            float maxRearDistance = 0;
            Angle maxRearDistanceDirection = DEG0;
            boolean validRearSamples = false;
            for (int i = 1; i < scannerResults.size(); i++) {
                ScannerResult r = scannerResults.get(i);
                if (r.valid) {
                    if (r.averageFrontDistance > 0) {
                        validFrontSamples = true;
                        if (r.averageFrontDistance < minFrontDistance) {
                            minFrontDistance = r.averageFrontDistance;
                            minFrontDistanceDirection = r.direction;
                        }
                        if (r.averageFrontDistance > maxFrontDistance) {
                            maxFrontDistance = r.averageFrontDistance;
                            maxFrontDistanceDirection = r.direction;
                        }
                    }
                    if (r.averageRearDistance > 0) {
                        validRearSamples = true;
                        if (r.averageRearDistance < minRearDistance) {
                            minRearDistance = r.averageRearDistance;
                            minRearDistanceDirection = r.direction;
                        }
                        if (r.averageRearDistance > maxRearDistance) {
                            maxRearDistance = r.averageRearDistance;
                            maxRearDistanceDirection = r.direction;
                        }
                    }
                }
            }

            long imuFailure = scannerResults.stream().filter(r -> r.imuFailure != 0).count() +
                    rotateResults.stream().filter(r -> r.imuFailure != 0).count() +
                    moveResults.stream().filter(r -> r.imuFailure != 0).count();
            long numScannerFailures = scannerResults.stream()
                    .filter(Predicate.not(ScannerResult::valid))
                    .count();
            long numRotationFailure = rotateResults.stream()
                    .filter(Predicate.not(RotateResult::valid))
                    .count();
            Angle maxDirectionError = DEG0;
            float maxLocationError = 0;
            float maxRotationSpeed = 0;
            for (RotateResult r : rotateResults) {
                if (r.imuFailure == 0) {
                    if (r.directionError.sub(maxDirectionError).positive()) {
                        maxDirectionError = r.directionError;
                    }
                    if (r.locationError > maxLocationError) {
                        maxLocationError = r.locationError;
                    }
                    if (r.testDuration > 0) {
                        maxRotationSpeed = max(maxRotationSpeed, r.speed());
                    }
                }
            }

            long numMovementFailure = moveResults.stream()
                    .filter(Predicate.not(MovementResult::valid))
                    .count();
            float maxMoveDistanceError = 0;
            for (MovementResult r : moveResults) {
                if (r.imuFailure == 0) {
                    if (r.distanceError > maxMoveDistanceError) {
                        maxMoveDistanceError = r.distanceError;
                    }
                }
            }

            Stream.Builder<String> builder = Stream.<String>builder()
                    .add("# Check summary")
                    .add("")
                    .add(imuFailure > 0
                            ? format("**%d imu failure**", imuFailure)
                            : "No imu failure");

            if (!scannerResults.isEmpty()) {
                builder.add("")
                        .add("---")
                        .add("## Scanner checks")
                        .add("")
                        .add(numScannerFailures > 0
                                ? format("**Scanner check failures: %d/%d**", numScannerFailures, scannerResults.size())
                                : format("No failed scanner checks out of %d performed", scannerResults.size()))
                        .add("")
                        .add(format("Move local time <= %d ms", maxMoveDuration))
                        .add("")
                        .add("| Min. front distance | Max. front distance |")
                        .add("|:-:|:-:|")
                        .add(validFrontSamples
                                ? format("| %.3f m at %d DEG | %.3f m at %d DEG |",
                                minFrontDistance,
                                maxFrontDistanceDirection.toIntDeg(),
                                maxFrontDistance,
                                minFrontDistanceDirection.toIntDeg())
                                : "| ? | ? |")
                        .add("")
                        .add("| Min. rear distance | Max. rear distance |")
                        .add("|:-:|:-:|")
                        .add(validRearSamples
                                ? format("| %.3f m at %d DEG | %.3f m at %d DEG |",
                                minRearDistance,
                                minRearDistanceDirection.toIntDeg(),
                                maxRearDistance,
                                maxRearDistanceDirection.toIntDeg())
                                : "| ? | ? |");
            }
            if (!rotateResults.isEmpty()) {
                builder.add("")
                        .add("---")
                        .add("## Rotation checks")
                        .add("")
                        .add(numRotationFailure > 0
                                ? format("**Rotation check failures: %d/%d**", numRotationFailure, rotateResults.size())
                                : format("No failed rotation checks out of %d performed", rotateResults.size()))
                        .add("")
                        .add("| Direction error | Location error | Rotation speed |")
                        .add("|:-:|:-:|:-:|")
                        .add(format("| <= %d DEG | <= %.2f m | %.2f DEG/s |",
                                maxDirectionError.toIntDeg(), maxLocationError, maxRotationSpeed));
            }
            if (!moveResults.isEmpty()) {
                builder.add("")
                        .add("---")
                        .add("## Movement checks")
                        .add("")
                        .add(numMovementFailure > 0
                                ? format("**Movement checks failures: %d/%d**", numMovementFailure, moveResults.size())
                                : format("No failed movement checks out of %d performed", moveResults.size()))
                        .add("")
                        .add("|:-:|")
                        .add(format("| <= %.2f m |", maxMoveDistanceError));
            }
            return builder.build().toList();
        }
    }

    record MovementResult(Point2D target, boolean forwardDirection, long testDuration, float distanceError,
                          int imuFailure) {
        public boolean valid() {
            return distanceError <= DISTANCE_TOLERANCE
                    || imuFailure != 0;
        }
    }

    /**
     * Rotation result
     */
    record RotateResult(long testDuration, Angle targetDir, Angle directionError, float locationError,
                        Angle rotationAngle, int imuFailure) {
        public float speed() {
            return abs(rotationAngle.toDeg()) / testDuration * 1000;
        }

        public boolean valid() {
            return directionError.isFront(ROTATION_TOLERANCE)
                    && locationError <= DISTANCE_TOLERANCE
                    && imuFailure == 0;
        }

    }

    /**
     * Scanner result
     */
    record ScannerResult(Angle direction, long testDuration, boolean valid, long moveTime,
                         float averageFrontDistance,
                         float averageRearDistance, int imuFailure) {
    }

    class CompositeCheckupProcess implements Function<RobotStatus, FinalResult> {
        private final List<Predicate<RobotStatus>> checkList;
        private final Function<RobotStatus, List<ScannerResult>> checkUpScanner;
        private final List<MovementResult> moveResults;
        private final List<RotateResult> rotateResults;
        private int currentCheck;
        private List<ScannerResult> scannerResults;

        CompositeCheckupProcess(Function<RobotStatus, List<ScannerResult>> checkUpScanner) {
            this.checkUpScanner = checkUpScanner;
            rotateResults = new ArrayList<>();
            moveResults = new ArrayList<>();
            checkList = new ArrayList<>();
        }

        /**
         * Adds the forward test
         * Move the robot forward to the given target location
         * until the test distance has reached or a frontal or rear obstacle has found or test time elapsed
         *
         * @param target the target location
         */
        public CompositeCheckupProcess addBackwardTest(Point2D.Float target) {
            checkList.add(new Predicate<>() {
                private long moveStart;
                private Point2D startLocation;

                @Override
                public boolean test(RobotStatus status) {
                    long time = status.robotTime();
                    if (startLocation == null) {
                        // store start location
                        startLocation = status.location();
                        moveStart = time;
                        controller.motionStatus(MotionStatus.backward(target));
                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo(format("Checking movement to %f,%f ...", target.getX(), target.getY()))
                        );
                    }
                    // Check for maximum distance travelled or test timeout or obstacle found
                    Point2D pos = status.location();
                    float distance = (float) pos.distance(target);
                    if (distance <= THRESHOLD_DISTANCE
                            || time >= moveStart + MOVEMENT_DURATION
                            || !(status.canMoveForward() || status.canMoveBackward())) {
                        // Test completed
                        // computes the direction error
                        sensorPanel.setInfo("");
                        moveResults.add(new MovementResult(target, false,
                                time - moveStart,
                                distance,
                                status.imuFailure()));
                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo("")
                        );
                        controller.motionStatus(MotionStatus.halt());
                        return true;
                    }
                    return false;
                }
            });
            return this;
        }

        /**
         * Adds the forward test
         * Move the robot forward to the given target location
         * until the test distance has reached or a frontal or rear obstacle has found or test time elapsed
         *
         * @param target the target location
         */
        public CompositeCheckupProcess addForwardTest(Point2D.Float target) {
            checkList.add(new Predicate<>() {
                private long moveStart;
                private Point2D.Float startLocation;

                @Override
                public boolean test(RobotStatus status) {
                    long time = status.robotTime();
                    if (startLocation == null) {
                        // store start location
                        startLocation = status.location();
                        moveStart = time;
                        controller.motionStatus(MotionStatus.forward(target));
                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo(format("Checking movement to %f,%f ...", target.getX(), target.getY()))
                        );
                    }
                    // Check for maximum distance travelled or test timeout or obstacle found
                    Point2D pos = status.location();
                    float distance = (float) pos.distance(target);
                    if (distance <= THRESHOLD_DISTANCE
                            || time >= moveStart + MOVEMENT_DURATION
                            || !(status.canMoveForward() || status.canMoveBackward())) {
                        // Test completed
                        // computes the direction error
                        moveResults.add(new MovementResult(target, true,
                                time - moveStart,
                                distance,
                                status.imuFailure()));
                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo("")
                        );
                        controller.motionStatus(MotionStatus.halt());
                        return true;
                    }
                    return false;
                }
            });
            return this;
        }

        /**
         * Adds rotation test
         *
         * @param direction the direction
         */
        public CompositeCheckupProcess addRotateTest(Angle direction) {
            checkList.add(new Predicate<>() {
                private long haltTime;
                private long rotationStart;
                private Angle startAngle;
                private Point2D startLocation;

                @Override
                public boolean test(RobotStatus status) {
                    long time = status.robotTime();
                    Angle dir = status.direction();
                    if (startLocation == null) {
                        // store start location, time, rotation at the beginning of test
                        startLocation = status.location();
                        rotationStart = time;
                        startAngle = dir;
                        // Rotate to the desired direction
                        controller.motionStatus(MotionStatus.rotate(direction));
                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo(format("Checking rotation to %d DEG ...", direction.toIntDeg()))
                        );
                    }
                    // Check for rotation max duration
                    if (time >= rotationStart + ROTATION_TIMEOUT) {
                        // Rotation timeout: compute the direction error
                        Angle directionError = dir.sub(direction);
                        Angle rotationAngle = dir.sub(startAngle);
                        // Computes distance error
                        float distanceError = (float) status.location().distance(startLocation);
                        // Create the test result
                        rotateResults.add(new RotateResult(time - rotationStart, direction, directionError, distanceError, rotationAngle, status.imuFailure()));
                        // Stop robot
                        controller.motionStatus(MotionStatus.halt());

                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo("")
                        );
                        return true;
                    }
                    // Check for robot moving
                    if (!status.halt()) {
                        // The robot is moving
                        haltTime = 0;
                        return false;
                    }
                    if (haltTime == 0) {
                        // Store halt time
                        haltTime = time;
                    }
                    Angle directionError = dir.sub(direction);
                    Angle rotationAngle = dir.sub(startAngle);
                    float distanceError = (float) status.location().distance(startLocation);
                    // Check for direction
                    if (directionError.isFront(robot.robotSpec().directionRange())) {
                        // Rotation completed: generate the test result
                        rotateResults.add(new RotateResult(time - rotationStart, direction, directionError, distanceError, rotationAngle, status.imuFailure()));
                        controller.motionStatus(MotionStatus.halt());
                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo("")
                        );
                        return true;
                    }
                    // Check for robot halt duration
                    if (time >= haltTime + HALT_TIMEOUT) {
                        // Halt timeout: generate test result
                        rotateResults.add(new RotateResult(time - rotationStart, direction, directionError, distanceError, rotationAngle, status.imuFailure()));
                        controller.motionStatus(MotionStatus.halt());
                        SwingUtilities.invokeLater(() ->
                                sensorPanel.setInfo("")
                        );
                        return true;
                    }
                    return false;
                }
            });
            return this;
        }

        @Override
        public FinalResult apply(RobotStatus status) {
            if (scannerResults == null) {
                scannerResults = checkUpScanner.apply(status);
                return null;
            }
            if (currentCheck >= checkList.size()) {
                return new FinalResult(scannerResults, rotateResults, moveResults);
            }
            if (checkList.get(currentCheck).test(status)) {
                currentCheck++;
                if (currentCheck >= checkList.size()) {
                    return new FinalResult(scannerResults, rotateResults, moveResults);
                }
            }
            return null;
        }
    }
}
