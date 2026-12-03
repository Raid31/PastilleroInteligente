package com.example.pastillerointeligente.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.pastillerointeligente.db.PastilleroContract.HorarioEntry;
import com.example.pastillerointeligente.db.PastilleroContract.UsuarioEntry;
import com.example.pastillerointeligente.models.Horario;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

public class PastilleroDbHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "pastillero.db";
    private static final int DATABASE_VERSION = 4;
    private static final String SQL_CREATE_USUARIOS =
            "CREATE TABLE " + UsuarioEntry.TABLE_NAME + " (" +
                    UsuarioEntry._ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    UsuarioEntry.COLUMN_NOMBRE + " TEXT NOT NULL, " +
                    UsuarioEntry.COLUMN_CORREO + " TEXT NOT NULL UNIQUE, " +
                    UsuarioEntry.COLUMN_PASSWORD + " TEXT NOT NULL)";

    private static final String SQL_CREATE_HORARIOS =
            "CREATE TABLE " + HorarioEntry.TABLE_NAME + " (" +
                    HorarioEntry._ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    HorarioEntry.COLUMN_USUARIO_ID + " INTEGER NOT NULL, " +
                    HorarioEntry.COLUMN_MEDICAMENTO + " TEXT NOT NULL, " +
                    HorarioEntry.COLUMN_HORA + " INTEGER NOT NULL, " +
                    HorarioEntry.COLUMN_MINUTO + " INTEGER NOT NULL, " +
                    HorarioEntry.COLUMN_DIAS + " TEXT NOT NULL, " +
                    HorarioEntry.COLUMN_TOMA + " INTEGER NOT NULL DEFAULT 1, " +
                    HorarioEntry.COLUMN_ACTIVO + " INTEGER NOT NULL DEFAULT 1, " +
                    HorarioEntry.COLUMN_SINCRONIZADO + " INTEGER NOT NULL DEFAULT 0, " +
                    HorarioEntry.COLUMN_FIREBASE_ID + " TEXT, " +
                    "FOREIGN KEY(" + HorarioEntry.COLUMN_USUARIO_ID + ") REFERENCES " +
                    UsuarioEntry.TABLE_NAME + "(" + UsuarioEntry._ID + ") ON DELETE CASCADE)";

    public PastilleroDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_USUARIOS);
        db.execSQL(SQL_CREATE_HORARIOS);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // Versión 2: se quitó "momento". Se recrea la tabla (ya con toma y firebase_id).
            db.execSQL("DROP TABLE IF EXISTS " + HorarioEntry.TABLE_NAME);
            db.execSQL(SQL_CREATE_HORARIOS);
            return;
        }
        if (oldVersion < 3) {
            // Versión 3: se agrega "toma". Los horarios existentes quedan en Toma 1.
            db.execSQL("ALTER TABLE " + HorarioEntry.TABLE_NAME + " ADD COLUMN "
                    + HorarioEntry.COLUMN_TOMA + " INTEGER NOT NULL DEFAULT 1");
        }
        if (oldVersion < 4) {
            // Versión 4: se guarda el id de Firebase de cada horario.
            db.execSQL("ALTER TABLE " + HorarioEntry.TABLE_NAME + " ADD COLUMN "
                    + HorarioEntry.COLUMN_FIREBASE_ID + " TEXT");
        }
    }
    // =========================== USUARIOS ===========================

    public long registrarUsuario(String nombre, String correo, String password) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(UsuarioEntry.COLUMN_NOMBRE, nombre);
        values.put(UsuarioEntry.COLUMN_CORREO, correo);
        values.put(UsuarioEntry.COLUMN_PASSWORD, hash(password));
        return db.insert(UsuarioEntry.TABLE_NAME, null, values); // -1 si falla
    }

    public boolean existeCorreo(String correo) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                UsuarioEntry.TABLE_NAME,
                new String[]{UsuarioEntry._ID},
                UsuarioEntry.COLUMN_CORREO + " = ?",
                new String[]{correo},
                null, null, null);
        boolean existe = cursor.moveToFirst();
        cursor.close();
        return existe;
    }

    // Devuelve el id del usuario o -1 si los datos no coinciden
    public long login(String correo, String password) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                UsuarioEntry.TABLE_NAME,
                new String[]{UsuarioEntry._ID},
                UsuarioEntry.COLUMN_CORREO + " = ? AND " + UsuarioEntry.COLUMN_PASSWORD + " = ?",
                new String[]{correo, hash(password)},
                null, null, null);

        long id = -1;
        if (cursor.moveToFirst()) {
            id = cursor.getLong(cursor.getColumnIndexOrThrow(UsuarioEntry._ID));
        }
        cursor.close();
        return id;
    }

    public String obtenerNombreUsuario(long usuarioId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                UsuarioEntry.TABLE_NAME,
                new String[]{UsuarioEntry.COLUMN_NOMBRE},
                UsuarioEntry._ID + " = ?",
                new String[]{String.valueOf(usuarioId)},
                null, null, null);

        String nombre = "";
        if (cursor.moveToFirst()) {
            nombre = cursor.getString(cursor.getColumnIndexOrThrow(UsuarioEntry.COLUMN_NOMBRE));
        }
        cursor.close();
        return nombre;
    }

    // Busca el usuario local por correo; si no existe, lo crea.
    // Se usa con Firebase: la contraseña la valida Firebase, no SQLite.
    public long obtenerOCrearUsuarioLocal(String nombre, String correo) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor cursor = db.query(
                UsuarioEntry.TABLE_NAME,
                new String[]{UsuarioEntry._ID},
                UsuarioEntry.COLUMN_CORREO + " = ?",
                new String[]{correo},
                null, null, null);

        long id = -1;
        if (cursor.moveToFirst()) {
            id = cursor.getLong(cursor.getColumnIndexOrThrow(UsuarioEntry._ID));
        }
        cursor.close();

        ContentValues values = new ContentValues();
        values.put(UsuarioEntry.COLUMN_NOMBRE, nombre);

        if (id != -1) {
            // Ya existía: solo actualiza el nombre
            db.update(UsuarioEntry.TABLE_NAME, values,
                    UsuarioEntry._ID + " = ?", new String[]{String.valueOf(id)});
            return id;
        }

        values.put(UsuarioEntry.COLUMN_CORREO, correo);
        values.put(UsuarioEntry.COLUMN_PASSWORD, ""); // la contraseña vive en Firebase
        return db.insert(UsuarioEntry.TABLE_NAME, null, values);
    }

    // =========================== HORARIOS ===========================

    public long insertarHorario(Horario horario) {
        SQLiteDatabase db = getWritableDatabase();
        return db.insert(HorarioEntry.TABLE_NAME, null, horarioAValues(horario));
    }

    public int actualizarHorario(Horario horario) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = horarioAValues(horario);
        values.put(HorarioEntry.COLUMN_SINCRONIZADO, 0); // cambió, hay que reenviarlo
        return db.update(
                HorarioEntry.TABLE_NAME,
                values,
                HorarioEntry._ID + " = ?",
                new String[]{String.valueOf(horario.getId())});
    }

    public int eliminarHorario(long horarioId) {
        SQLiteDatabase db = getWritableDatabase();
        return db.delete(
                HorarioEntry.TABLE_NAME,
                HorarioEntry._ID + " = ?",
                new String[]{String.valueOf(horarioId)});
    }

    public List<Horario> obtenerHorarios(long usuarioId) {
        List<Horario> lista = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                HorarioEntry.TABLE_NAME,
                null,
                HorarioEntry.COLUMN_USUARIO_ID + " = ?",
                new String[]{String.valueOf(usuarioId)},
                null, null,
                HorarioEntry.COLUMN_HORA + " ASC, " + HorarioEntry.COLUMN_MINUTO + " ASC");

        while (cursor.moveToNext()) {
            lista.add(cursorAHorario(cursor));
        }
        cursor.close();
        return lista;
    }

    public Horario obtenerHorario(long horarioId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                HorarioEntry.TABLE_NAME,
                null,
                HorarioEntry._ID + " = ?",
                new String[]{String.valueOf(horarioId)},
                null, null, null);

        Horario horario = null;
        if (cursor.moveToFirst()) {
            horario = cursorAHorario(cursor);
        }
        cursor.close();
        return horario;
    }

    // Devuelve un horario activo que ya use la misma toma en alguno de esos días,
    // o null si no hay choque. "excluirId" sirve al editar (no se compara consigo mismo).
    public Horario buscarChoqueDeToma(long usuarioId, int toma, String dias, long excluirId) {
        for (Horario h : obtenerHorarios(usuarioId)) {
            if (h.getId() == excluirId || !h.isActivo() || h.getToma() != toma) continue;

            for (int i = 0; i < 7 && i < dias.length(); i++) {
                if (dias.charAt(i) == '1' && h.tomaElDia(i)) {
                    return h;
                }
            }
        }
        return null;
    }

    // =========================== SINCRONIZACIÓN ===========================

    public void guardarFirebaseId(long horarioId, String firebaseId) {
        ContentValues values = new ContentValues();
        values.put(HorarioEntry.COLUMN_FIREBASE_ID, firebaseId);
        getWritableDatabase().update(HorarioEntry.TABLE_NAME, values,
                HorarioEntry._ID + " = ?", new String[]{String.valueOf(horarioId)});
    }

    public void marcarSincronizado(long horarioId, boolean sincronizado) {
        ContentValues values = new ContentValues();
        values.put(HorarioEntry.COLUMN_SINCRONIZADO, sincronizado ? 1 : 0);
        getWritableDatabase().update(HorarioEntry.TABLE_NAME, values,
                HorarioEntry._ID + " = ?", new String[]{String.valueOf(horarioId)});
    }

    // Al vincular o cambiar de pastillero, todos se deben subir de nuevo
    public void marcarTodosSinSincronizar(long usuarioId) {
        ContentValues values = new ContentValues();
        values.put(HorarioEntry.COLUMN_SINCRONIZADO, 0);
        getWritableDatabase().update(HorarioEntry.TABLE_NAME, values,
                HorarioEntry.COLUMN_USUARIO_ID + " = ?", new String[]{String.valueOf(usuarioId)});
    }

    public List<Long> obtenerIdsPendientes(long usuarioId) {
        List<Long> ids = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query(
                HorarioEntry.TABLE_NAME,
                new String[]{HorarioEntry._ID},
                HorarioEntry.COLUMN_USUARIO_ID + " = ? AND " + HorarioEntry.COLUMN_SINCRONIZADO + " = 0",
                new String[]{String.valueOf(usuarioId)},
                null, null, null);
        while (cursor.moveToNext()) {
            ids.add(cursor.getLong(0));
        }
        cursor.close();
        return ids;
    }

    // =========================== AUXILIARES ===========================

    private ContentValues horarioAValues(Horario h) {
        ContentValues values = new ContentValues();
        values.put(HorarioEntry.COLUMN_USUARIO_ID, h.getUsuarioId());
        values.put(HorarioEntry.COLUMN_MEDICAMENTO, h.getMedicamento());
        values.put(HorarioEntry.COLUMN_HORA, h.getHora());
        values.put(HorarioEntry.COLUMN_MINUTO, h.getMinuto());
        values.put(HorarioEntry.COLUMN_DIAS, h.getDias());
        values.put(HorarioEntry.COLUMN_TOMA, h.getToma());
        values.put(HorarioEntry.COLUMN_ACTIVO, h.isActivo() ? 1 : 0);
        return values;
    }

    private Horario cursorAHorario(Cursor c) {
        Horario horario = new Horario(
                c.getLong(c.getColumnIndexOrThrow(HorarioEntry._ID)),
                c.getLong(c.getColumnIndexOrThrow(HorarioEntry.COLUMN_USUARIO_ID)),
                c.getString(c.getColumnIndexOrThrow(HorarioEntry.COLUMN_MEDICAMENTO)),
                c.getInt(c.getColumnIndexOrThrow(HorarioEntry.COLUMN_HORA)),
                c.getInt(c.getColumnIndexOrThrow(HorarioEntry.COLUMN_MINUTO)),
                c.getString(c.getColumnIndexOrThrow(HorarioEntry.COLUMN_DIAS)),
                c.getInt(c.getColumnIndexOrThrow(HorarioEntry.COLUMN_TOMA)),
                c.getInt(c.getColumnIndexOrThrow(HorarioEntry.COLUMN_ACTIVO)) == 1);

        int columnaFirebase = c.getColumnIndexOrThrow(HorarioEntry.COLUMN_FIREBASE_ID);
        horario.setFirebaseId(c.isNull(columnaFirebase) ? null : c.getString(columnaFirebase));
        return horario;
    }

    // La contraseña se guarda cifrada con SHA-256, no en texto plano
    private static String hash(String texto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(texto.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return texto;
        }
    }
}