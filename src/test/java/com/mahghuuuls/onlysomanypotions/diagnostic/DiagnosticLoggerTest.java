package com.mahghuuuls.onlysomanypotions.diagnostic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mahghuuuls.onlysomanypotions.OnlySoManyPotionsMod;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.junit.jupiter.api.Test;

class DiagnosticLoggerTest {
    @Test
    void silentWhenDisabledAndEmitsStructuredRecordsWhenEnabled() {
        Logger coreLogger = (Logger) OnlySoManyPotionsMod.LOGGER;
        List<String> captured = new ArrayList<>();
        AbstractAppender appender = new AbstractAppender("OsmpDiagCapture", null, null, false) {
            @Override
            public void append(LogEvent event) {
                captured.add(event.getLevel().name() + ":" + event.getMessage().getFormattedMessage());
            }
        };
        appender.start();
        coreLogger.addAppender(appender);
        try {
            assertFalse(DiagnosticLogger.isEnabled(), "Diagnostic mode must default to disabled");
            DiagnosticLogger.logTransition(false, "Tester", "DRINK_ALLOWED", "occupied=1/2");
            DiagnosticLogger.logWarning(false, "Tester", "NBT_LOAD_ANOMALY", "clamped");
            assertEquals(0, captured.size());

            DiagnosticLogger.logTransition(true, "Tester", "DRINK_ALLOWED", "occupied=1/2");
            DiagnosticLogger.logWarning(true, "Tester", "NBT_LOAD_ANOMALY", "clamped");

            assertEquals(2, captured.size());
            assertTrue(captured.get(0).contains("INFO:[DIAG] player=Tester event=DRINK_ALLOWED occupied=1/2"));
            assertTrue(captured.get(1).contains("WARN:[DIAG] player=Tester event=NBT_LOAD_ANOMALY clamped"));
        } finally {
            coreLogger.removeAppender(appender);
            appender.stop();
        }
    }
}
