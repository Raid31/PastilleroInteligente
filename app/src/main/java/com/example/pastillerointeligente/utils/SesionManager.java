package com.example.pastillerointeligente.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class SesionManager {

    private static final String PREFS = "sesion_pastillero";
    private static final String KEY_ID = "usuario_id";
    private static final String KEY_NOMBRE = "usuario_nombre";

    private final SharedPreferences prefs;

    public SesionManager(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void iniciarSesion(long usuarioId, String nombre) {
        prefs.edit()
                .putLong(KEY_ID, usuarioId)
                .putString(KEY_NOMBRE, nombre)
                .apply();
    }

    public boolean haySesion() {
        return prefs.getLong(KEY_ID, -1) != -1;
    }

    public long getUsuarioId() {
        return prefs.getLong(KEY_ID, -1);
    }

    public String getNombre() {
        return prefs.getString(KEY_NOMBRE, "");
    }

    public void cerrarSesion() {
        prefs.edit().clear().apply();
    }
}