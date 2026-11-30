package com.example.pastillerointeligente.utils;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.receivers.AlarmaReceiver;

import java.util.Calendar;

public class AlarmaHelper {

    public static final String EXTRA_HORARIO_ID = "HORARIO_ID";

    // Programa (o reprograma) la próxima alarma de un horario
    public static void programar(Context context, Horario horario) {
        if (!horario.isActivo()) {
            cancelar(context, horario.getId());
            return;
        }

        long proximaAlarma = calcularProximaAlarma(horario);
        if (proximaAlarma == -1) {
            cancelar(context, horario.getId());
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = crearPendingIntent(context, horario.getId());

        // Si el sistema no permite alarmas exactas, se usa una casi exacta
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, proximaAlarma, pendingIntent);
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, proximaAlarma, pendingIntent);
        }
    }

    public static void cancelar(Context context, long horarioId) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        alarmManager.cancel(crearPendingIntent(context, horarioId));
    }

    // Vuelve a programar todos los horarios del usuario con sesión abierta
    public static void reprogramarTodos(Context context) {
        SesionManager sesion = new SesionManager(context);
        if (!sesion.haySesion()) return;

        PastilleroDbHelper dbHelper = new PastilleroDbHelper(context);
        for (Horario horario : dbHelper.obtenerHorarios(sesion.getUsuarioId())) {
            programar(context, horario);
        }
    }

    public static void cancelarTodos(Context context, long usuarioId) {
        PastilleroDbHelper dbHelper = new PastilleroDbHelper(context);
        for (Horario horario : dbHelper.obtenerHorarios(usuarioId)) {
            cancelar(context, horario.getId());
        }
    }

    // Busca el próximo día marcado (desde hoy hasta 7 días adelante)
    public static long calcularProximaAlarma(Horario horario) {
        Calendar ahora = Calendar.getInstance();

        Calendar candidato = Calendar.getInstance();
        candidato.set(Calendar.HOUR_OF_DAY, horario.getHora());
        candidato.set(Calendar.MINUTE, horario.getMinuto());
        candidato.set(Calendar.SECOND, 0);
        candidato.set(Calendar.MILLISECOND, 0);

        for (int i = 0; i < 8; i++) {
            if (candidato.after(ahora)) {
                // Calendar usa Domingo = 1 ... Sábado = 7; lo pasamos a Lunes = 0 ... Domingo = 6
                int indiceDia = (candidato.get(Calendar.DAY_OF_WEEK) + 5) % 7;
                if (horario.tomaElDia(indiceDia)) {
                    return candidato.getTimeInMillis();
                }
            }
            candidato.add(Calendar.DAY_OF_MONTH, 1);
        }
        return -1;
    }

    private static PendingIntent crearPendingIntent(Context context, long horarioId) {
        Intent intent = new Intent(context, AlarmaReceiver.class);
        intent.putExtra(EXTRA_HORARIO_ID, horarioId);
        return PendingIntent.getBroadcast(
                context,
                (int) horarioId, // cada horario tiene su propia alarma
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}