/*
 * This source file is part of Itemel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md for the full license text.
 */

import java.lang.instrument.Instrumentation;

/**
 * Runs a fixture installed in a copy of an external verification host.
 * @since 1.0.0
 */
public final class FixtureAgent {
    public static void premain(String host, Instrumentation instrumentation) {
        var thread = new Thread(() -> {
            try {
                while (true) {
                    for (var type : instrumentation.getAllLoadedClasses()) {
                        if (!type.getName().equals(host)) continue;
                        var fixture = type.getClassLoader().loadClass("verification.Probe");
                        fixture.getMethod("schedule", Class.class).invoke(null, type);
                        return;
                    }
                    Thread.sleep(1000);
                }
            } catch (ReflectiveOperationException | InterruptedException failure) {
                failure.printStackTrace();
            }
        }, "itemel-verification");
        thread.setDaemon(true);
        thread.start();
    }
}
