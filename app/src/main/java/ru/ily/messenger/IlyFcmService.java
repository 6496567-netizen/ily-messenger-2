package ru.ily.messenger;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

public class IlyFcmService extends FirebaseMessagingService {

    @Override
    public void onNewToken(String token) {
        IlyApi.registerPush(this, token);
    }

    @Override
    public void onMessageReceived(RemoteMessage msg) {
        IlyApi.channel(this);
        Map<String, String> d = msg.getData();
        String title = d.get("title");
        String body = d.get("body");
        String url = d.get("url");
        String tag = d.get("tag");
        String type = d.get("type");
        String close = d.get("close");

        if ((title == null || title.length() == 0) && msg.getNotification() != null) title = msg.getNotification().getTitle();
        if ((body == null || body.length() == 0) && msg.getNotification() != null) body = msg.getNotification().getBody();
        if (title == null || title.length() == 0) title = "Клуб ILY";
        if (body == null) body = "Новое сообщение";
        if (url == null) url = "";
        if (type == null) type = "";

        int count = 0;
        String[] ks = {"total", "unread", "badge", "count"};
        for (String k : ks) {
            String v = d.get(k);
            if (v != null && v.length() > 0) {
                try { count = Integer.parseInt(v); break; } catch (Throwable ignored) {}
            }
        }

        boolean isClose = "1".equals(close) || "true".equalsIgnoreCase(close);
        boolean isSummary = "badge_sync".equals(type);

        if (isClose || (isSummary && count <= 0)) {
            IlyApi.applyBadge(this, 0);
            MainActivity.forwardPush(title, body, url, 0);
            return;
        }
        if (isSummary) {
            IlyApi.applyBadge(this, count);
            MainActivity.forwardPush(title, body, url, count);
            return;
        }

        IlyApi.postMessage(this, title, body, count, url, tag);
        MainActivity.forwardPush(title, body, url, count);
    }
}
