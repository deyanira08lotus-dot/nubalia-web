package com.nubalia.juego;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.util.Log;
import java.util.List;
import org.json.JSONObject;

/** Revisa cada 15 minutos o más, aunque el juego esté cerrado. Solo funciona si el jugador activó los avisos. */
public class Vigia extends JobService {
    static final String CLAVE = "AIzaSyC8y1Om893UONbsGJ1Z1cRY4QRHGyN3iFU", BASE = "https://nubalia-c47b4-default-rtdb.firebaseio.com", CANAL = "avisos";
    static final int TAREA = 7;
    volatile boolean parar;

    static SharedPreferences datos(Context c) { return c.getSharedPreferences("avisos", MODE_PRIVATE); }

    static boolean programa(Context c) {
        JobInfo.Builder b = new JobInfo.Builder(TAREA, new ComponentName(c, Vigia.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(15 * 60000L);
        return ((JobScheduler) c.getSystemService(JOB_SCHEDULER_SERVICE)).schedule(b.build()) == JobScheduler.RESULT_SUCCESS;
    }

    static void olvida(Context c) {
        datos(c).edit().clear().apply();
        ((JobScheduler) c.getSystemService(JOB_SCHEDULER_SERVICE)).cancel(TAREA);
    }

    static void avisa(Context c, String clave, String titulo, String texto) {
        NotificationManager m = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            m.createNotificationChannel(new NotificationChannel(CANAL, "Avisos del juego", NotificationManager.IMPORTANCE_DEFAULT));
            b = new Notification.Builder(c, CANAL);
        } else b = new Notification.Builder(c);
        Intent i = new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent p = PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        m.notify(clave, 1, b.setSmallIcon(R.drawable.aviso).setColor(Color.parseColor("#ff6b57")).setContentTitle(titulo).setContentText(texto).setContentIntent(p).setAutoCancel(true).build());
    }

    @Override public boolean onStartJob(JobParameters q) {
        SharedPreferences d = datos(this);
        String uid = d.getString("uid", null), ren = d.getString("ren", null);
        if (uid == null || ren == null || Principal.viva) return false;
        new Thread(() -> {
            try {
                JSONObject visto = new JSONObject(d.getString("visto", "{}")), am = new JSONObject(d.getString("amigos", "{}"));
                Consulta c = new Consulta("https://securetoken.googleapis.com/v1/token?key=" + CLAVE, BASE);
                List<String[]> l = c.novedades(uid, ren, am, visto, System.currentTimeMillis());
                if (c.sesionVencida) olvida(this);
                else if (!parar && uid.equals(d.getString("uid", null))) {
                    SharedPreferences.Editor e = d.edit().putString("visto", visto.toString());
                    if (c.testigo != null) e.putString("ren", c.testigo);
                    e.apply();
                    int n = 0;
                    if (!Principal.viva) for (String[] a : l) if (n++ < 5) avisa(this, a[0], a[1], a[2]);
                }
                Log.i("Nubalia", "revision lista: " + l.size());
            } catch (Exception e) { Log.w("Nubalia", "revision fallida: " + e.getClass().getSimpleName()); }
            jobFinished(q, false);
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters q) { parar = true; return false; }
}
