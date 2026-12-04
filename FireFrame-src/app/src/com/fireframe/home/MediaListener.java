package com.fireframe.home;

import android.service.notification.NotificationListenerService;

// FireFrame Custom: does nothing itself. Android lets an app see what other apps are playing (for the
// "Now playing" card) only while it has a notification listener the user allowed. Allowed once over adb:
//   adb shell cmd notification allow_listener com.fireframe.custom/com.fireframe.home.MediaListener
public class MediaListener extends NotificationListenerService {
}
