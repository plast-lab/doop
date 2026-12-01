package org.clyze.doop.common.android;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import org.apache.commons.io.FileUtils;
import org.apache.log4j.Logger;
import org.clyze.doop.common.*;
import org.clyze.doop.util.Resource;
import org.clyze.utils.ContainerUtils;
import org.clyze.utils.JHelper;

import static org.clyze.doop.util.Resource.APKTOOL_JAR;

public abstract class AndroidSupport {

    private static final String DECODE_DIR = "decoded";

    protected final Parameters parameters;
    protected final BasicJavaSupport java;

    private final Collection<String> appServices = new HashSet<>();
    private final Collection<String> appActivities = new HashSet<>();
    private final Collection<String> appContentProviders = new HashSet<>();
    private final Collection<String> appBroadcastReceivers = new HashSet<>();
    private final Collection<String> appCallbackMethods = new HashSet<>();
    private final Set<LayoutControl> appUserControls = new HashSet<>();
    private final Map<String, AppResources> computedResources = new HashMap<>();

    private final Logger logger;

    // Released when processInputs() finishes. The Soot front end runs it
    // concurrently with fact generation, and the APK's decoded XML (its manifest
    // and resources) is only on disk once it is done.
    private final CountDownLatch inputsProcessed = new CountDownLatch(1);
    // Why processInputs() failed (it runs on another thread), or null.
    private volatile Throwable inputsFailure = null;

    protected AndroidSupport(Parameters parameters, BasicJavaSupport java) {
        this.parameters = parameters;
        this.java = java;
        this.logger = Logger.getLogger(getClass());
    }

    public void processInputs(Set<String> tmpDirs) {
        try {
            processInputs0(tmpDirs);
        } catch (Throwable t) {
            inputsFailure = t;
        } finally {
            inputsProcessed.countDown();
        }
    }

    /**
     * Wait until processInputs() has finished (it may run on another thread).
     */
    public void awaitInputsProcessed() {
        try {
            inputsProcessed.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while waiting for Android inputs to be processed", ex);
        }
        // Without the decoded manifest and resources the facts have no
        // components or layout controls: fail instead of going on without them.
        if (inputsFailure != null)
            throw new RuntimeException("Android input processing failed: " + inputsFailure.getMessage(), inputsFailure);
    }

    private void processInputs0(Set<String> tmpDirs) {
        logger.debug("Processing inputs...");

        List<String> allInputs = parameters.getAllInputs();
        // Map AAR files to their package name.
        Map<String, String> pkgs = new HashMap<>();

        // R class linker used for AAR inputs.
        RLinker rLinker = RLinker.getInstance();

        String decodeDir = parameters.getOutputDir() + File.separator + DECODE_DIR;

        // We merge the information from all resource files, not just
        // the application's. There are Android apps that use
        // components (e.g. activities) from AAR libraries.
        for (String i : allInputs) {
            boolean isApk = i.endsWith(".apk");
            if (isApk || i.endsWith(".aar")) {
                logger.info("Processing application resources in " + i);
                if (isApk && parameters.getDecodeApk()) {
                    logger.debug("Decoding...");
                    java.xmlRoots.add(decodeDir);
                    decodeApk(new File(i), decodeDir);
                }
                if (parameters._legacyAndroidProcessing) {
                    try {
                        AppResources resources = processAppResources(i);
                        computedResources.put(i, resources);
                        processAppResources(i, resources, pkgs, rLinker);
                        resources.printManifestInfo();
                    } catch (Exception ex) {
                        System.err.println("Resource processing failed: " + ex.getMessage());
                    }
                }
            }
        }

        if (parameters._legacyAndroidProcessing)
            printCollectedComponents();

        // Produce a JAR of the missing R classes.
        String generatedR = rLinker.linkRs(parameters._rOutDir, tmpDirs);
        if (generatedR != null) {
            logger.info("Adding " + generatedR + "...");
            parameters.getDependencies().add(generatedR);
        }

        // Process AAR inputs.
        parameters.processFatArchives(tmpDirs);

        List<String> inputs = parameters.getInputs();
        int inputsSize = inputs.size();
        if (inputsSize > 1) {
            logger.warn("WARNING: only the first input will be analyzed.");
            inputs.subList(1, inputsSize).clear();
        }
    }

    protected void processAppResources(String input, AppResources manifest, Map<String, String> pkgs, RLinker rLinker) {
        String appPackageName = manifest.getPackageName();
        pkgs.put(input, appPackageName);

        appServices.addAll(manifest.getServices());
        appActivities.addAll(manifest.getActivities());
        appContentProviders.addAll(manifest.getProviders());
        appBroadcastReceivers.addAll(manifest.getReceivers());
        try {
            appCallbackMethods.addAll(manifest.getCallbackMethods());
        } catch (IOException ex) {
            logger.error("Error while reading callbacks:");
            ex.printStackTrace();
        }

        // Read R ids and then read controls. The
        // order is important (controls read R ids).
        if (rLinker != null)
            rLinker.readRConstants(input, pkgs.get(input));

        appUserControls.addAll(manifest.getUserControls());
    }

    public void printCollectedComponents() {
        logger.info("Collected components:");
        logger.info("activities: " + appActivities);
        logger.info("content providers: " + appContentProviders);
        logger.info("broadcast receivers: " + appBroadcastReceivers);
        logger.info("services: " + appServices);
        logger.info("callbacks: " + appCallbackMethods);
        logger.info("possible layout controls: " + appUserControls.size());
    }

    public void writeComponents(JavaFactWriter writer) {
        for (String appInput : parameters.getInputs()) {
            AppResources processMan = computedResources.get(appInput);
            if (processMan == null) {
                System.err.println("WARNING: missing resources for " + appInput);
                continue;
            }

            if (processMan.getApplicationName() != null)
                writer.writeApplication(processMan.expandClassName(processMan.getApplicationName()));
            else {
                // If no application name, use Android's Application:
                // "The fully qualified name of an Application subclass
                // implemented for the application. ... In the absence of a
                // subclass, Android uses an instance of the base
                // Application class."
                // https://developer.android.com/guide/topics/manifest/application-element.html
                writer.writeApplication("android.app.Application");
            }
            String appPackageName = processMan.getPackageName();
            if (appPackageName != null)
                writer.writeAppPackage(appPackageName);

            for (String s : appActivities)
                writer.writeActivity(processMan.expandClassName(s));
            for (String s : appServices)
                writer.writeService(processMan.expandClassName(s));
            for (String s : appContentProviders)
                writer.writeContentProvider(processMan.expandClassName(s));
            for (String s : appBroadcastReceivers)
                writer.writeBroadcastReceiver(processMan.expandClassName(s));
            for (String callbackMethod : appCallbackMethods)
                writer.writeAndroidCallbackMethodName(callbackMethod);

            for (LayoutControl control : appUserControls) {
                writer.writeLayoutControl(control.getID(), control.getViewClassName(), control.getParentID(), control.getAppRId(), control.getAndroidRId());
                if (control.isSensitive()) {
                    writer.writeSensitiveLayoutControl(control.getID(), control.getViewClassName(), control.getParentID());
                }
            }
        }
    }

    // Parses Android manifests. Supports binary and plain-text XML
    // files (found in .apk and .aar files respectively).
    protected AppResources processAppResources(String archiveLocation) throws Exception {
        logger.debug("Processing app resources in " + archiveLocation);
        String path = archiveLocation.toLowerCase();
        if (path.endsWith(".apk"))
            return AppResourcesXML.fromAPK(archiveLocation);
        else if (path.endsWith(".aar"))
            return AppResourcesXML.fromAAR(archiveLocation);
        else
            throw new RuntimeException("Unknown archive format: " + archiveLocation);

    }

    /**
     * Decode an APK input using apktool.
     *
     * @param apk                        the APK
     * @param decodeDir                  the target directory to use as root
     */
    private void decodeApk(File apk, String decodeDir) {
        if (new File(decodeDir).mkdirs())
            logger.debug("Created " + decodeDir);

        String apkPath;
        String outDir;
        String[] cmdArgs;
        try {
            apkPath = apk.getCanonicalPath();
            outDir = decodeDir + File.separator + apkBaseName(apk.getName()) + "-sources";
            // Don't use "-f" option of apktool, delete manually.
            FileUtils.deleteDirectory(new File(outDir));
            cmdArgs = new String[] { "d", apkPath, "-o", outDir };
        } catch (IOException ex) {
            throw new RuntimeException("Could not initialize inputs for apktool: " + ex.getMessage(), ex);
        }

        logger.debug("Decoding " + apkPath + " using apktool...");
        // First, check if the environment overrides the bundled apktool.
        final String APKTOOL_HOME_ENV_VAR = "APKTOOL_HOME";
        // Prefix for output lines of apktool.
        final String TAG = "APKTOOL";
        String apktoolHome = System.getenv(APKTOOL_HOME_ENV_VAR);
        try {
            if (apktoolHome != null) {
                logger.debug("Trying to use apktool in: " + apktoolHome);
                String[] cmd = new String[cmdArgs.length + 1];
                cmd[0] = apktoolHome + File.separator + "apktool";
                System.arraycopy(cmdArgs, 0, cmd, 1, cmdArgs.length);
                // Only show output in debug mode.
                JHelper.runWithOutput(cmd, parameters._debug ? TAG : null);
            } else {
                Resource.invokeResourceJar(AndroidSupport.class, logger, "APKTOOL", null, APKTOOL_JAR, cmdArgs);
            }
        } catch (IOException ex) {
            throw new RuntimeException("Could not run apktool on " + apkPath + ": " + ex.getMessage(), ex);
        }
        // apktool may fail without an exception here (an external apktool's exit
        // status is not checked): the decoded manifest is what the facts need.
        if (!new File(outDir, "AndroidManifest.xml").isFile())
            throw new RuntimeException("apktool did not decode " + apkPath + ": no AndroidManifest.xml in " + outDir);
    }

    private static String apkBaseName(String apkName) {
        if (!apkName.endsWith(".apk"))
            throw new RuntimeException("Cannot find base name of " + apkName);
         return apkName.substring(0, apkName.length()-4);
    }
}
