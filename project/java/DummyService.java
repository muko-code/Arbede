/*
Simple DirectMedia Layer
Java source code (C) 2009-2014 Sergii Pylypenko

This software is provided 'as-is', without any express or implied
warranty.  In no event will the authors be held liable for any damages
arising from the use of this software.

Permission is granted to anyone to use this software for any purpose,
including commercial applications, and to alter it and redistribute it
freely, subject to the following restrictions:

1. The origin of this software must not be misrepresented; you must not
   claim that you wrote the original software. If you use this software
   in a product, an acknowledgment in the product documentation would be
   appreciated but is not required. 
2. Altered source versions must be plainly marked as such, and must not be
   misrepresented as being the original software.
3. This notice may not be removed or altered from any source distribution.
*/

package net.sourceforge.clonekeenplus;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import androidx.core.app.NotificationCompat;

public class DummyService extends Service
{
	private static final String CHANNEL_ID = "app_running_ntf";

	static boolean notificationsAllowed(Context context)
	{
		return Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
				== PackageManager.PERMISSION_GRANTED;
	}

	@Override
	public int onStartCommand(Intent intent, int flags, int startId)
	{
		if (!notificationsAllowed(this)) {
			stopSelf(startId);
			return START_NOT_STICKY;
		}
		if (intent != null && Intent.ACTION_DELETE.equals(intent.getAction())) {
			stopSelf(startId);
			System.exit(0);
		}

		if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.O )
		{
			NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
										getString(R.string.notification_app_is_running, getString(getApplicationInfo().labelRes)),
										NotificationManager.IMPORTANCE_LOW);
			NotificationManager mgr = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
			mgr.createNotificationChannel(channel);
		}

		int intentFlags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_CANCEL_CURRENT;
		PendingIntent killIntent = PendingIntent.getService(this, 5,
				new Intent(Intent.ACTION_DELETE, null, this, DummyService.class), intentFlags);
		PendingIntent showIntent = PendingIntent.getActivity(this, 0,
				new Intent(this, MainActivity.class), intentFlags);

		NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
			.setSmallIcon(R.drawable.icon)
			.setTicker(getString(getApplicationInfo().labelRes))
			.setContentText(getString(R.string.notification_app_is_running, getString(getApplicationInfo().labelRes)))
			.setContentIntent(showIntent)
			.addAction(R.drawable.close, getString(R.string.notification_stop), killIntent)
			.setOngoing(true)
			.setAutoCancel(false)
			.setPriority(NotificationCompat.PRIORITY_MIN);

		Notification ntf = builder.build();
		ntf.deleteIntent = killIntent;

		try {
			startForeground(1, ntf);
		} catch (SecurityException | IllegalStateException | IllegalArgumentException denied) {
			Log.w("SDL", "Foreground service unavailable", denied);
			stopSelf(startId);
		}
		return START_NOT_STICKY;
	}

	@Override
	public IBinder onBind(Intent intent)
	{
		return null;
	}
}
