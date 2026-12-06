package com.javadd.app;

import android.content.Context;

import java.io.File;

/**
 * Upstream's {@code TransformerHelper.newVirtualMachine} looks for {@code rt.jar} and friends under
 * {@code java.home/lib}. Android has no {@code java.home}, so the app points it at a sandbox
 * directory the user can drop a Java 8 runtime into.
 */
public final class RuntimeSupport {

    private RuntimeSupport() {
    }

    public static File javaHome(Context context) {
        File home = new File(context.getFilesDir(), "java_home");
        File security = new File(home, "lib/security");
        security.mkdirs();
        return home;
    }

    public static void installJavaHome(Context context) {
        System.setProperty("java.home", javaHome(context).getAbsolutePath());
    }
}
