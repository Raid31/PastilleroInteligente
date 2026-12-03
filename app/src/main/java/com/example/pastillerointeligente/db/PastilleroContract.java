package com.example.pastillerointeligente.db;

import android.provider.BaseColumns;

public final class PastilleroContract {

    private PastilleroContract() {}

    public static class UsuarioEntry implements BaseColumns {
        public static final String TABLE_NAME = "usuarios";
        public static final String COLUMN_NOMBRE = "nombre";
        public static final String COLUMN_CORREO = "correo";
        public static final String COLUMN_PASSWORD = "password";
    }

    public static class HorarioEntry implements BaseColumns {
        public static final String TABLE_NAME = "horarios";
        public static final String COLUMN_USUARIO_ID = "usuario_id";
        public static final String COLUMN_MEDICAMENTO = "medicamento";
        public static final String COLUMN_HORA = "hora";                // 0 - 23
        public static final String COLUMN_MINUTO = "minuto";            // 0 - 59
        public static final String COLUMN_DIAS = "dias";                // "1111111" = Lun a Dom
        public static final String COLUMN_TOMA = "toma";                // 1 o 2 (compuerta)
        public static final String COLUMN_ACTIVO = "activo";            // 1 = activo, 0 = pausado
        public static final String COLUMN_SINCRONIZADO = "sincronizado"; // 1 = enviado al pastillero
        public static final String COLUMN_FIREBASE_ID = "firebase_id";  // id del horario en Firebase
    }
}