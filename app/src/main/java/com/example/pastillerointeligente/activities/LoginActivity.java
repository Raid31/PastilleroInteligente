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

public class LoginActivity extends AppCompatActivity {

    private EditText etCorreo, etPassword;
    private Button btnEntrar;
    private TextView tvIrRegistro;

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sesion = new SesionManager(this);

        // Si ya hay sesión abierta, entra directo
        if (sesion.haySesion()) {
            irAHorarios();
            return;
        }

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
            Toast.makeText(this, "Completa todos los campos", Toast.LENGTH_SHORT).show();
            return;
        }

        long usuarioId = dbHelper.login(correo, password);

        if (usuarioId == -1) {
            Toast.makeText(this, "Correo o contraseña incorrectos", Toast.LENGTH_SHORT).show();
        } else {
            String nombre = dbHelper.obtenerNombreUsuario(usuarioId);
            sesion.iniciarSesion(usuarioId, nombre);
            irAHorarios();
        }
    }

    private void irAHorarios() {
        Intent intent = new Intent(this, HorariosActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}