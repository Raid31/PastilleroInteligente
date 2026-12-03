package com.example.pastillerointeligente.activities;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.utils.EstadoPastilleroHelper;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class PastilleroActivity extends AppCompatActivity {

    private View progreso, panelSinVincular, panelVinculado, vPunto;
    private EditText etCodigo;
    private MaterialButton btnVincular;
    private TextView tvNombrePastillero, tvConexion, tvPosicion, tvUltimaConexion;

    private FirebaseDatabase db;
    private String uid;
    private String pastilleroId;

    private DatabaseReference refPastilleroId;
    private DatabaseReference refEstado;
    private ValueEventListener escuchaPastilleroId;
    private ValueEventListener escuchaEstado;

    private Long ultimaConexion;
    private Long posicion;

    // Cada 30 s se vuelve a calcular si sigue "conectado"
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable refrescar = new Runnable() {
        @Override
        public void run() {
            pintarEstado();
            reloj.postDelayed(this, 30_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pastillero);

        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            finish();
            return;
        }
        uid = usuario.getUid();
        db = FirebaseDatabase.getInstance();

        progreso = findViewById(R.id.progreso);
        panelSinVincular = findViewById(R.id.panelSinVincular);
        panelVinculado = findViewById(R.id.panelVinculado);
        etCodigo = findViewById(R.id.etCodigo);
        btnVincular = findViewById(R.id.btnVincular);
        tvNombrePastillero = findViewById(R.id.tvNombrePastillero);
        tvConexion = findViewById(R.id.tvConexion);
        tvPosicion = findViewById(R.id.tvPosicion);
        tvUltimaConexion = findViewById(R.id.tvUltimaConexion);
        vPunto = findViewById(R.id.vPunto);

        ajustarBordesPantalla();

        findViewById(R.id.btnVolver).setOnClickListener(v -> finish());
        btnVincular.setOnClickListener(v -> vincular());
        findViewById(R.id.btnDesvincular).setOnClickListener(v -> confirmarDesvincular());

        refPastilleroId = db.getReference("usuarios").child(uid).child("pastilleroId");
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (refPastilleroId == null) return;

        // Escucha en vivo si la cuenta tiene (o deja de tener) pastillero
        escuchaPastilleroId = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot datos) {
                String id = datos.getValue(String.class);
                if (id == null) {
                    mostrarSinVincular();
                } else {
                    mostrarVinculado(id);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progreso.setVisibility(View.GONE);
                mostrar("No se pudo leer tu pastillero: " + error.getMessage());
            }
        };
        refPastilleroId.addValueEventListener(escuchaPastilleroId);
        reloj.post(refrescar);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (refPastilleroId != null && escuchaPastilleroId != null) {
            refPastilleroId.removeEventListener(escuchaPastilleroId);
        }
        dejarDeEscucharEstado();
        reloj.removeCallbacks(refrescar);
    }

    // ===================== Estados de la pantalla =====================

    private void mostrarSinVincular() {
        dejarDeEscucharEstado();
        pastilleroId = null;
        progreso.setVisibility(View.GONE);
        panelVinculado.setVisibility(View.GONE);
        panelSinVincular.setVisibility(View.VISIBLE);
    }

    private void mostrarVinculado(String id) {
        progreso.setVisibility(View.GONE);
        panelSinVincular.setVisibility(View.GONE);
        panelVinculado.setVisibility(View.VISIBLE);
        tvNombrePastillero.setText(id);

        if (id.equals(pastilleroId) && escuchaEstado != null) return;

        dejarDeEscucharEstado();
        pastilleroId = id;
        ultimaConexion = null;
        posicion = null;
        pintarEstado();

        // Lo que escribe el ESP32: pastilleros/{id}/estado
        refEstado = db.getReference("pastilleros").child(id).child("estado");
        escuchaEstado = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot datos) {
                ultimaConexion = datos.child("ultimaConexion").getValue(Long.class);
                posicion = datos.child("posicion").getValue(Long.class);
                pintarEstado();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Por ejemplo, si se desvinculó desde otro dispositivo
            }
        };
        refEstado.addValueEventListener(escuchaEstado);
    }

    private void pintarEstado() {
        if (pastilleroId == null) return;

        boolean conectado = EstadoPastilleroHelper.estaConectado(ultimaConexion);
        int color = ContextCompat.getColor(this,
                conectado ? R.color.verde_conectado
                        : (ultimaConexion == null ? R.color.gris_desconectado : R.color.coral));

        vPunto.setBackgroundTintList(ColorStateList.valueOf(color));
        tvConexion.setText(conectado ? "Conectado"
                : (ultimaConexion == null ? "Esperando al pastillero" : "Sin comunicación"));
        tvPosicion.setText(EstadoPastilleroHelper.textoPosicion(posicion));
        tvUltimaConexion.setText(EstadoPastilleroHelper.textoUltimaConexion(ultimaConexion));
    }

    private void dejarDeEscucharEstado() {
        if (refEstado != null && escuchaEstado != null) {
            refEstado.removeEventListener(escuchaEstado);
        }
        refEstado = null;
        escuchaEstado = null;
    }

    // ===================== Vincular =====================

    private void vincular() {
        String codigo = etCodigo.getText().toString().trim();

        if (!codigo.matches("\\d{6}")) {
            etCodigo.setError("El código tiene 6 números");
            return;
        }

        cargando(true);

        // 1) Busca a qué pastillero corresponde el código
        db.getReference("vinculacion").child(codigo).get()
                .addOnSuccessListener(datos -> {
                    String id = datos.getValue(String.class);
                    if (id == null) {
                        cargando(false);
                        mostrar("Código no válido o ya usado");
                        return;
                    }
                    reclamar(codigo, id);
                })
                .addOnFailureListener(e -> {
                    cargando(false);
                    mostrar("Sin conexión. Intenta de nuevo");
                });
    }

    // 2) Se pone como dueño, lo guarda en el perfil y borra el código, todo junto
    private void reclamar(String codigo, String id) {
        Map<String, Object> cambios = new HashMap<>();
        cambios.put("pastilleros/" + id + "/propietario", uid);
        cambios.put("usuarios/" + uid + "/pastilleroId", id);
        cambios.put("vinculacion/" + codigo, null);

        db.getReference().updateChildren(cambios)
                .addOnSuccessListener(v -> {
                    cargando(false);
                    etCodigo.setText("");
                    mostrar("¡Pastillero vinculado!");
                    // La pantalla cambia sola gracias al listener de pastilleroId
                })
                .addOnFailureListener(e -> {
                    cargando(false);
                    mostrar("Este pastillero ya está vinculado a otra cuenta");
                });
    }

    // ===================== Desvincular =====================

    private void confirmarDesvincular() {
        new AlertDialog.Builder(this)
                .setTitle("Desvincular pastillero")
                .setMessage("Tu cuenta dejará de enviar horarios a " + pastilleroId
                        + ". Podrás vincularlo de nuevo con un código nuevo.")
                .setPositiveButton("Desvincular", (d, w) -> desvincular())
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void desvincular() {
        if (pastilleroId == null) return;

        Map<String, Object> cambios = new HashMap<>();
        cambios.put("pastilleros/" + pastilleroId + "/propietario", null);
        cambios.put("usuarios/" + uid + "/pastilleroId", null);

        db.getReference().updateChildren(cambios)
                .addOnSuccessListener(v -> mostrar("Pastillero desvinculado"))
                .addOnFailureListener(e -> mostrar("No se pudo desvincular: " + e.getMessage()));
    }

    // ===================== Auxiliares =====================

    private void cargando(boolean activo) {
        btnVincular.setEnabled(!activo);
        btnVincular.setText(activo ? "Vinculando..." : "Vincular pastillero");
    }

    private void mostrar(String mensaje) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }

    private void ajustarBordesPantalla() {
        View raiz = findViewById(R.id.raiz);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom);
            return insets;
        });
    }
}