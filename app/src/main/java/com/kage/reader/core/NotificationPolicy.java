package com.kage.reader.core;
/** Separate content preferences from Android's unskippable foreground-service requirement. */
public final class NotificationPolicy {
 private NotificationPolicy(){}
 public static boolean optional(boolean master,boolean category){return master&&category;}
 public static boolean requiredService(boolean taskRunning){return taskRunning;}
}
