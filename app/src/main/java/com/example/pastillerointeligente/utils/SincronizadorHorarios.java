package com.example.pastillerointeligente.utils;

import android.content.Context;

import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.Map;

// Sube los horarios a pastilleros/{id}/horarios con el formato del README
public class SincronizadorHorarios {

    private static DatabaseReference refHorarios(String pastilleroId) {
        return FirebaseDatabase.getInstance()
                .getReference("pastilleros").child(pastilleroId).child("horarios");
    }

    // Sube (o actualiza) un horario. Sin pastillero vinculado, queda pendiente.
    public static void subir(Context context, long horarioId) {
        String pastilleroId = new SesionManager(context).getPastilleroId();
        if (pastilleroId == null) return;

        PastilleroDbHelper db = new PastilleroDbHelper(context);
        Horario horario = db.obtenerHorario(horarioId);
        if (horario == null) return;

        DatabaseReference ref = refHorarios(pastilleroId);

        String clave = horario.getFirebaseId();
        if (clave == null) {
            clave = ref.push().getKey();
            db.guardarFirebaseId(horarioId, clave);
        }

        Map<String, Object> datos = new HashMap<>();
        datos.put("medicamento", horario.getMedicamento());
        datos.put("hora", horario.getHora());
        datos.put("minuto", horario.getMinuto());
        datos.put("dias", horario.getDias());
        datos.put("toma", horario.getToma());
        datos.put("activo", horario.isActivo());
        datos.put("actualizado", ServerValue.TIMESTAMP); // lo pone el servidor

        ref.child(clave).setValue(datos)
                .addOnSuccessListener(v -> db.marcarSincronizado(horarioId, true));
    }

    // Borra el horario de Firebase (el ESP32 lo quita de su memoria)
    public static void eliminar(Context context, Horario horario) {
        String pastilleroId = new SesionManager(context).getPastilleroId();
        if (pastilleroId == null || horario.getFirebaseId() == null) return;

        refHorarios(pastilleroId).child(horario.getFirebaseId()).removeValue();
    }

    // Sube todos los horarios que aún no están en la nube
    public static void subirPendientes(Context context) {
        SesionManager sesion = new SesionManager(context);
        if (sesion.getPastilleroId() == null) return;

        PastilleroDbHelper db = new PastilleroDbHelper(context);
        for (long id : db.obtenerIdsPendientes(sesion.getUsuarioId())) {
            subir(context, id);
        }
    }

    // Se llama cada vez que cambia el pastillero de la cuenta (vincular / desvincular)
    public static void alCambiarPastillero(Context context, String nuevoId) {
        SesionManager sesion = new SesionManager(context);
        String anterior = sesion.getPastilleroId();

        boolean cambio = (nuevoId == null) ? anterior != null : !nuevoId.equals(anterior);
        if (cambio) {
            sesion.setPastilleroId(nuevoId);
            new PastilleroDbHelper(context).marcarTodosSinSincronizar(sesion.getUsuarioId());
        }

        if (nuevoId != null) {
            subirPendientes(context);
        }
    }
}