package ru.ily.messenger;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Map;

public class IlyApi {

    public static final String CHANNEL = "ily_messages";
    public static final String CHANNEL_BADGE = "ily_badge";
    public static final int SUMMARY_ID = 9001;
    public static final int MSG_ID = 1001;

    public static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("ily_native", Context.MODE_PRIVATE);
    }

    public static String getDt(Context c) { return prefs(c).getString("device_token", ""); }
    public static void setDt(Context c, String v) { prefs(c).edit().putString("device_token", v == null ? "" : v).apply(); }
    public static String getTok(Context c) { return prefs(c).getString("club_token", ""); }
    public static void setTok(Context c, String v) { prefs(c).edit().putString("club_token", v == null ? "" : v).apply(); }
    public static String getPush(Context c) { return prefs(c).getString("push_token", ""); }
    public static int getBadge(Context c) { return prefs(c).getInt("badge_last", 0); }
    public static void setBadgeStored(Context c, int n) { prefs(c).edit().putInt("badge_last", Math.max(0, n)).apply(); }
    public static boolean getDeviceOk(Context c) { return prefs(c).getBoolean("device_ok", false); }
    public static void setDeviceOk(Context c, boolean v) { prefs(c).edit().putBoolean("device_ok", v).apply(); }

    public static void channel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Сообщения клуба", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Чаты, кружки, Сердца, Круг Дара, Перекрёстки");
            ch.enableVibration(true);
            ch.setShowBadge(true);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CHANNEL_BADGE) == null) {
            NotificationChannel b = new NotificationChannel(CHANNEL_BADGE, "Значок непрочитанных", NotificationManager.IMPORTANCE_LOW);
            b.setDescription("Сводное уведомление: число непрочитанных на иконке");
            b.setShowBadge(true);
            b.enableVibration(false);
            b.setSound(null, null);
            nm.createNotificationChannel(b);
        }
    }

    /* ---------- ЗНАЧОК НА ИКОНКЕ ---------- */
    public static void applyBadge(Context c, int n) {
        n = Math.max(0, Math.min(999, n));
        setBadgeStored(c, n);
        channel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (n <= 0) {
            if (nm != null) nm.cancel(SUMMARY_ID);
            shortcutBadge(c, 0);
            return;
        }
        shortcutBadge(c, n);
        if (nm == null) return;
        Intent open = new Intent(c, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra("url", "#unread");
        PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL_BADGE)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Клуб ILY")
                .setContentText(n + " непрочитанных · нажмите, чтобы открыть список")
                .setNumber(n)
                .setColor(Color.parseColor("#D4AF37"))
                .setContentIntent(pi)
                .setAutoCancel(false)
                .setOngoing(false)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSound(null)
                .setVibrate(null);
        android.app.Notification nf = b.build();
        nf.extras.putInt("android.app.extra.NOTIFICATION_COUNT", n);
        nf.extras.putInt("miui.notificationCount", n);
        nm.notify(SUMMARY_ID, nf);
    }

    public static void postMessage(Context c, String title, String body, int count, String url, String tag) {
        channel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Intent i = new Intent(c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra("url", url == null ? "" : url);
        PendingIntent pi = PendingIntent.getActivity(c, (int) System.currentTimeMillis(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setColor(Color.parseColor("#D4AF37"))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVibrate(new long[]{0, 220, 110, 220})
                .setContentIntent(pi);
        if (count > 0) b.setNumber(count);
        android.app.Notification nf = b.build();
        nf.extras.putInt("android.app.extra.NOTIFICATION_COUNT", Math.max(1, count));
        if (tag == null || tag.length() == 0) tag = "ily-" + System.currentTimeMillis();
        nm.notify(tag, MSG_ID, nf);
        if (count > 0) applyBadge(c, count);
    }

    private static void shortcutBadge(Context c, int n) {
        String[][] targets = {
                {"me.leolin.shortcutbadger", "me.leolin.shortcutbadger.ShortcutBadgeReceiver"},
                {"com.miui.home", "com.miui.home.launcher.MiuiHomeBroadcastReceiver"},
                {"com.sec.android.app.launcher", "com.sec.android.app.launcher.badge.BadgeReceiver"},
                {"com.huawei.android.launcher", "com.huawei.android.launcher.LauncherProvider"},
                {"com.sonyericsson.home", "com.sonymobile.home.permission.PROVIDER_INSERT_BADGE"},
                {"com.sonymobile.home", "com.sonymobile.home.permission.PROVIDER_INSERT_BADGE"},
                {"me.everything.badger", "me.everything.badger.BADGE_COUNT_UPDATE"},
                {"com.oppo.launcher", "com.oppo.launcher.readWritePermission"},
                {"com.vivo.launcher", "com.vivo.launcher.badge"},
                {"com.asus.launcher", "com.asus.launcher.badge"},
                {"com.htc.launcher", "com.htc.launcher.action.UPDATE_SHORTCUT"},
                {"com.lge.launcher", "com.lge.launcher.badge"},
                {"com.android.launcher", "com.android.launcher.action.INSTALL_SHORTCUT"}
        };
        for (String[] t : targets) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(t[0], t[1]));
                i.setAction("android.intent.action.BADGE_COUNT_UPDATE");
                i.putExtra("badge_count", n);
                i.putExtra("badge_count_package_name", c.getPackageName());
                i.putExtra("badge_count_class_name", MainActivity.class.getName());
                c.sendBroadcast(i);
            } catch (Throwable ignored) {
            }
        }
        try {
            Intent miui = new Intent("android.intent.action.APPLICATION_MESSAGE_UPDATE");
            miui.putExtra("android.intent.extra.application_component_name",
                    new ComponentName(c, MainActivity.class).flattenToString());
            miui.putExtra("android.intent.extra.application_message", String.valueOf(n));
            c.sendBroadcast(miui);
        } catch (Throwable ignored) {
        }
    }

    /* ---------- HTTP (только https) ---------- */
    public static JSONObject post(Context c, String action, Map<String, String> fields) {
        HttpURLConnection conn = null;
        try {
            Map<String, String> all = new LinkedHashMap<>();
            all.put("action", action);
            all.put("contract", "messenger-app-v1");
            String dt = getDt(c);
            String tok = getTok(c);
            if (dt.length() > 0) all.put("device_token", dt);
            if (tok.length() > 0) all.put("token", tok);
            if (fields != null) all.putAll(fields);

            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : all.entrySet()) {
                if (sb.length() > 0) sb.append('&');
                sb.append(URLEncoder.encode(e.getKey(), "UTF-8"));
                sb.append('=');
                sb.append(URLEncoder.encode(e.getValue() == null ? "" : e.getValue(), "UTF-8"));
            }

            URL u = new URL(BuildConfig.API_BASE + "/api-messenger-app.php");
            conn = (HttpURLConnection) u.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(25000);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setRequestProperty("X-ILY-Contract", "messenger-app-v1");
            if (dt.length() > 0) conn.setRequestProperty("X-ILY-Device", dt);

            OutputStream os = conn.getOutputStream();
            os.write(sb.toString().getBytes("UTF-8"));
            os.flush();
            os.close();

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) out.append(line);
            br.close();
            return new JSONObject(out.toString());
        } catch (Throwable e) {
            JSONObject err = new JSONObject();
            try {
                err.put("success", false);
                err.put("message", String.valueOf(e.getMessage()));
            } catch (Throwable ignored) {
            }
            return err;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void registerPush(final Context c, final String token) {
        if (token == null || token.length() == 0) return;
        prefs(c).edit().putString("push_token", token).apply();
        if (getDt(c).length() == 0 && getTok(c).length() == 0) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                Map<String, String> f = new LinkedHashMap<>();
                f.put("platform", "android");
                f.put("token", token);
                f.put("app_version", BuildConfig.VERSION_NAME);
                f.put("device", Build.MODEL == null ? "Android" : Build.MODEL);
                JSONObject r = post(c, "app_register_device", f);
                setDeviceOk(c, r.optBoolean("success", false));
            }
        }).start();
    }

    public static void ensureDevice(final Context c) {
        if (getDeviceOk(c)) return;
        String tok = getPush(c);
        if (tok.length() == 0) return;
        if (getDt(c).length() == 0 && getTok(c).length() == 0) return;
        registerPush(c, tok);
    }
}
