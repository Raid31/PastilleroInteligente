package com.example.pastillerointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.utils.SesionManager;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class RegistroActivity extends AppCompatActivity {

    private EditText etNombre, etCorreo, etPassword, etConfirmar;
    private Button btnRegistrar;
    private TextView tvIrLogin;

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_registro);

        dbHelper = new PastilleroDbHelper(this);
        sesion = new SesionManager(this);
        auth = FirebaseAuth.getInstance();

        etNombre = findViewById(R.id.etNombre);
        etCorreo = findViewById(R.id.etCorreo);
        etPassword = findViewById(R.id.etPassword);
        etConfirmar = findViewById(R.id.etConfirmar);
        btnRegistrar = findViewById(R.id.btnRegistrar);
        tvIrLogin = findViewById(R.id.tvIrLogin);

        btnRegistrar.setOnClickListener(v -> registrar());
        tvIrLogin.setOnClickListener(v -> finish()); // vuelve al Login
    }

    private void registrar() {
        String nombre = etNombre.getText().toString().trim();
        String correo = etCorreo.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString();
        String confirmar = etConfirmar.getText().toString();

        if (nombre.isEmpty() || correo.isEmpty() || password.isEmpty() || confirmar.isEmpty()) {
            mostrar("Completa todos los campos");
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            mostrar("Ingresa un correo válido");
            return;
        }
        if (password.length() < 6) {
            mostrar("La contraseña debe tener al menos 6 caracteres");
            return;
        }
        if (!password.equals(confirmar)) {
            mostrar("Las contraseñas no coinciden");
            return;
        }

        cargando(true);

        auth.createUserWithEmailAndPassword(correo, password)
                .addOnSuccessListener(resultado -> {
                    FirebaseUser usuario = resultado.getUser();
                    if (usuario != null) {
                        guardarPerfil(usuario, nombre, correo);
                    }
                })
                .addOnFailureListener(error -> {
                    cargando(false);
                    mostrar(mensajeError(error));
                });
    }

    // Guarda nombre y correo en Firebase: usuarios/{uid}
    private void guardarPerfil(FirebaseUser usuario, String nombre, String correo) {
        Map<String, Object> perfil = new HashMap<>();
        perfil.put("nombre", nombre);
        perfil.put("correo", correo);

        FirebaseDatabase.getInstance()
                .getReference("usuarios")
                .child(usuario.getUid())
                .updateChildren(perfil)
                .addOnCompleteListener(tarea -> {
                    // Aunque falle el perfil, la cuenta ya existe: se entra igual
                    long usuarioId = dbHelper.obtenerOCrearUsuarioLocal(nombre, correo);
                    sesion.iniciarSesion(usuarioId, usuario.getUid(), nombre);
                    mostrar("¡Cuenta creada!");

                    Intent intent = new Intent(this, HorariosActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                });
    }

    private String mensajeError(Exception error) {
        if (error instanceof FirebaseAuthUserCollisionException) {
            return "Ese correo ya está registrado";
        }
        if (error instanceof FirebaseAuthWeakPasswordException) {
            return "La contraseña es muy débil";
        }
        if (error instanceof FirebaseNetworkException) {
            return "Sin conexión a internet";
        }
        return "No se pudo crear la cuenta: " + error.getMessage();
    }

    private void cargando(boolean activo) {
        btnRegistrar.setEnabled(!activo);
        btnRegistrar.setText(activo ? "Creando cuenta..." : "Registrarme");
    }

    private void mostrar(String mensaje) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }
}