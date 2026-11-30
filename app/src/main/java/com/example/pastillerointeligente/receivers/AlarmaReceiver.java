package com.example.pastillerointeligente.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.utils.AlarmaHelper;
import com.example.pastillerointeligente.utils.NotificacionHelper;

// Se ejecuta cuando suena la alarma de un horario
public class AlarmaReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        long horarioId = intent.getLongExtra(AlarmaHelper.EXTRA_HORARIO_ID, -1);
        if (horarioId == -1) return;

        PastilleroDbHelper dbHelper = new PastilleroDbHelper(context);
        Horario horario = dbHelper.obtenerHorario(horarioId);

        // Si lo borraron o lo pausaron, no se avisa
        if (horario == null || !horario.isActivo()) return;

        NotificacionHelper.mostrarRecordatorio(context, horario);

        // Deja programada la siguiente toma
        AlarmaHelper.programar(context, horario);
    }
}