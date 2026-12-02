package org.apache.logging.log4j;

public interface Logger {
    void trace(String message, Object... params);
    void debug(String message, Object... params);
    void info(String message, Object... params);
    void warn(String message, Object... params);
    void error(String message, Object... params);
    void debug(String message, Throwable t);
    void info(String message, Throwable t);
    void warn(String message, Throwable t);
    void error(String message, Throwable t);
    void debug(String message);
    void info(String message);
    void warn(String message);
    void error(String message);
    boolean isDebugEnabled();
}
