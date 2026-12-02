package com.example.pastillerointeligente.utils;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

// Revisa en Firebase si la cuenta actual está en la lista "desarrolladores"
public class DesarrolladorHelper {

    public interface Resultado {
        void alTerminar(boolean esDesarrollador);
    }

    public static void verificar(Resultado resultado) {
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            resultado.alTerminar(false);
            return;
        }

        FirebaseDatabase.getInstance()
                .getReference("desarrolladores")
                .child(usuario.getUid())
                .get()
                .addOnCompleteListener(tarea -> {
                    boolean esDev = tarea.isSuccessful()
                            && Boolean.TRUE.equals(tarea.getResult().getValue(Boolean.class));
                    resultado.alTerminar(esDev);
                });
    }
}