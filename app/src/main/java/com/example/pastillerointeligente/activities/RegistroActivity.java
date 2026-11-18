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

public class RegistroActivity extends AppCompatActivity {

    private EditText etNombre, etCorreo, etPassword, etConfirmar;
    private Button btnRegistrar;
    private TextView tvIrLogin;

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_registro);

        dbHelper = new PastilleroDbHelper(this);
        sesion = new SesionManager(this);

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
        if (password.length() < 4) {
            mostrar("La contraseña debe tener al menos 4 caracteres");
            return;
        }
        if (!password.equals(confirmar)) {
            mostrar("Las contraseñas no coinciden");
            return;
        }
        if (dbHelper.existeCorreo(correo)) {
            mostrar("Ese correo ya está registrado");
            return;
        }

        long usuarioId = dbHelper.registrarUsuario(nombre, correo, password);

        if (usuarioId == -1) {
            mostrar("Error al registrar, intenta de nuevo");
            return;
        }

        // Registro exitoso: deja la sesión iniciada y entra a la app
        sesion.iniciarSesion(usuarioId, nombre);
        mostrar("¡Cuenta creada!");

        Intent intent = new Intent(this, HorariosActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void mostrar(String mensaje) {
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }
}