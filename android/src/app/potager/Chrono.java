package app.potager;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import org.json.JSONObject;

/** Garde l'état du chrono hors de la page, pour sonner même si l'appli est fermée. */
final class Chrono {
    static final int EN_COURS = 1, SONNERIE = 2;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("chrono", Context.MODE_PRIVATE); }

    static void recoit(Context c, String json) {
        prefs(c).edit().putString("etat", json).apply();
        nm(c).cancel(SONNERIE);
        applique(c);
    }

    static JSONObject etat(Context c) {
        try { return new JSONObject(prefs(c).getString("etat", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static long ecoule(JSONObject o) {
        return o.optLong("acc") + Math.max(0, System.currentTimeMillis() - o.optLong("from"));
    }

    static void applique(Context c) {
        JSONObject o = etat(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (!o.optBoolean("on")) { am.cancel(alarme(c, 0)); nm(c).cancel(EN_COURS); return; }
        long e = ecoule(o), objectif = o.optLong("t") * Horaire.MIN;
        long p = Horaire.prochain(e, objectif, o.optLong("rem") * Horaire.MIN);
        if (p > 0) am.setAlarmClock(new AlarmManager.AlarmClockInfo(System.currentTimeMillis() + p - e, ouvre(c)), alarme(c, p));
        else am.cancel(alarme(c, 0));
        nm(c).notify(EN_COURS, new Notification.Builder(c).setSmallIcon(R.drawable.sablier).setColor(0xff8a55f0)
                .setContentTitle(o.optString("nom", "Activité")).setContentText(objectif > 0 ? "Objectif : " + o.optLong("t") + " min" : "Chrono libre")
                .setUsesChronometer(true).setWhen(System.currentTimeMillis() - e).setShowWhen(true)
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(ouvre(c)).setPriority(Notification.PRIORITY_LOW)
                .setVisibility(Notification.VISIBILITY_PUBLIC).build());
    }

    static void sonne(Context c, long palier) {
        JSONObject o = etat(c);
        if (!o.optBoolean("on") || palier <= 0) return;
        nm(c).notify(SONNERIE, new Notification.Builder(c).setSmallIcon(R.drawable.sablier).setColor(0xff8a55f0)
                .setContentTitle(o.optString("nom", "Activité")).setContentText(Horaire.texte(palier, o.optLong("t") * Horaire.MIN))
                .setStyle(new Notification.BigTextStyle().bigText(Horaire.texte(palier, o.optLong("t") * Horaire.MIN)))
                .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setVibrate(new long[]{0, 400, 200, 400}).setLights(0xff8a55f0, 600, 1400)
                .setAutoCancel(true).setContentIntent(ouvre(c)).setPriority(Notification.PRIORITY_MAX)
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).build());
    }

    private static PendingIntent alarme(Context c, long palier) {
        return PendingIntent.getBroadcast(c, 7, new Intent(c, Rappel.class).putExtra("palier", palier), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent ouvre(Context c) {
        return PendingIntent.getActivity(c, 8, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static NotificationManager nm(Context c) { return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); }

    private Chrono() {}
}
