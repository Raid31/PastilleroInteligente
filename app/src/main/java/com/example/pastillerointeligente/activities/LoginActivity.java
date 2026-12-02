package com.example.pastillerointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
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
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;

public class LoginActivity extends AppCompatActivity {

    private EditText etCorreo, etPassword;
    private Button btnEntrar;
    private TextView tvIrRegistro;

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sesion = new SesionManager(this);
        auth = FirebaseAuth.getInstance();

        // Si ya hay sesión abierta (local y en Firebase), entra directo
        if (sesion.haySesion() && auth.getCurrentUser() != null) {
            irAHorarios();
            return;
        }

        // Si quedó una sesión a medias (por ejemplo, de la versión anterior), se limpia
        sesion.cerrarSesion();
        auth.signOut();

        setContentView(R.layout.activity_login);

        dbHelper = new PastilleroDbHelper(this);

        etCorreo = findViewById(R.id.etCorreo);
        etPassword = findViewById(R.id.etPassword);
        btnEntrar = findViewById(R.id.btnEntrar);
        tvIrRegistro = findViewById(R.id.tvIrRegistro);

        btnEntrar.setOnClickListener(v -> iniciarSesion());

        tvIrRegistro.setOnClickListener(v ->
                startActivity(new Intent(this, RegistroActivity.class)));
    }

    private void iniciarSesion() {
        String correo = etCorreo.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString();

        if (correo.isEmpty() || password.isEmpty()) {
            mostrar("Completa todos los campos");
            return;
        }

        cargando(true);

        auth.signInWithEmailAndPassword(correo, password)
                .addOnSuccessListener(resultado -> {
                    FirebaseUser usuario = resultado.getUser();
                    if (usuario != null) {
                        cargarPerfil(usuario, correo);
                    }
                })
                .addOnFailureListener(error -> {
                    cargando(false);
                    mostrar(mensajeError(error));
                });
    }

    // Lee el nombre desde Firebase (puede haberse registrado desde la web)
    private void cargarPerfil(FirebaseUser usuario, String correo) {
        FirebaseDatabase.getInstance()
                .getReference("usuarios")
                .child(usuario.getUid())
                .get()
                .addOnCompleteListener(tarea -> {
                    String nombre = null;

                    if (tarea.isSuccessful()) {
                        DataSnapshot datos = tarea.getResult();
                        nombre = datos.child("nombre").getValue(String.class);
                    }
                    if (nombre == null || nombre.isEmpty()) {
                        nombre = correo.substring(0, correo.indexOf('@'));
                    }

                    long usuarioId = dbHelper.obtenerOCrearUsuarioLocal(nombre, correo);
                    sesion.iniciarSesion(usuarioId, usuario.getUid(), nombre);
                    irAHorarios();
                });
    }

    private String mensajeError(Exception error) {
        if (error instanceof FirebaseAuthInvalidUserException
                || error instanceof FirebaseAuthInvalidCredentialsException) {
            return "Correo o contraseña incorrectos";
        }
        if (error instanceof FirebaseNetworkException) {
            return "Sin conexión a internet";
        }
        return "No se pudo iniciar sesión: " + error.getMessage();
    }

    private void cargando(boolean activo) {
        btnEntrar.setEnabled(!activo);
        btnEntrar.setText(activo ? "Entrando..." : "Entrar");
    }

    private void irAHorarios() {
        Intent intent = new Intent(this, HorariosActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void mostrar(String mensaje) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }
}