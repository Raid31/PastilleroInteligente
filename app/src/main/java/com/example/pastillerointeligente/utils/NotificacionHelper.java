package com.example.pastillerointeligente.utils;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.pastillerointeligente.activities.LoginActivity;
import com.example.pastillerointeligente.models.Horario;

public class NotificacionHelper {

    public static final String CANAL_ID = "recordatorios_pastillas";

    // Desde Android 8 las notificaciones necesitan un canal
    public static void crearCanal(Context context) {
        NotificationChannel canal = new NotificationChannel(
                CANAL_ID,
                "Recordatorios de pastillas",
                NotificationManager.IMPORTANCE_HIGH);
        canal.setDescription("Avisos a la hora de cada dosis");
        canal.enableVibration(true);

        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(canal);
    }

    @SuppressLint("MissingPermission")
    public static void mostrarRecordatorio(Context context, Horario horario) {
        // En Android 13+ hay que tener el permiso concedido
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        crearCanal(context);

        // Al tocar la notificación se abre la app
        Intent abrirApp = new Intent(context, LoginActivity.class);
        abrirApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingAbrir = PendingIntent.getActivity(
                context,
                (int) horario.getId(),
                abrirApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String texto = horario.getMedicamento() + " · dosis de la "
                + horario.getMomento().toLowerCase() + " (" + horario.getHoraTexto() + ")";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CANAL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("💊 Hora de tu medicamento")
                .setContentText(texto)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(texto))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingAbrir);

        NotificationManagerCompat.from(context).notify((int) horario.getId(), builder.build());
    }
}