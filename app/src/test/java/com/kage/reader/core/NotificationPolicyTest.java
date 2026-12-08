package com.kage.reader.core;
import org.junit.Test;import static org.junit.Assert.*;
public class NotificationPolicyTest{
 @Test public void masterControlsEveryOptionalCategory(){assertTrue(NotificationPolicy.optional(true,true));assertFalse(NotificationPolicy.optional(false,true));assertFalse(NotificationPolicy.optional(true,false));assertFalse(NotificationPolicy.optional(false,false));}
 @Test public void androidServiceObligationCannotBeSuppressed(){assertTrue(NotificationPolicy.requiredService(true));assertFalse(NotificationPolicy.requiredService(false));}
}
