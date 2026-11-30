package com.example.pastillerointeligente.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.pastillerointeligente.utils.AlarmaHelper;

// Al reiniciar el teléfono se borran las alarmas, así que se vuelven a programar
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            AlarmaHelper.reprogramarTodos(context);
        }
    }
}