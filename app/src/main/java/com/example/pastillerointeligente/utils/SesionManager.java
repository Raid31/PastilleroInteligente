package com.example.pastillerointeligente.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class SesionManager {

    private static final String PREFS = "sesion_pastillero";
    private static final String KEY_ID = "usuario_id";      // id local (SQLite)
    private static final String KEY_UID = "usuario_uid";    // id de Firebase
    private static final String KEY_NOMBRE = "usuario_nombre";
    private static final String KEY_PASTILLERO = "pastillero_id";

    private final SharedPreferences prefs;

    public SesionManager(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void iniciarSesion(long usuarioId, String uid, String nombre) {
        prefs.edit()
                .putLong(KEY_ID, usuarioId)
                .putString(KEY_UID, uid)
                .putString(KEY_NOMBRE, nombre)
                .apply();
    }

    public boolean haySesion() {
        return prefs.getLong(KEY_ID, -1) != -1 && !getUid().isEmpty();
    }

    public long getUsuarioId() {
        return prefs.getLong(KEY_ID, -1);
    }

    public String getUid() {
        return prefs.getString(KEY_UID, "");
    }

    public String getNombre() {
        return prefs.getString(KEY_NOMBRE, "");
    }

    public String getPastilleroId() {
        return prefs.getString(KEY_PASTILLERO, null);
    }

    public void setPastilleroId(String pastilleroId) {
        prefs.edit().putString(KEY_PASTILLERO, pastilleroId).apply();
    }

    public void cerrarSesion() {
        prefs.edit().clear().apply();
    }
}