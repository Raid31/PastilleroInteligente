package com.example.pastillerointeligente.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.adapters.HorarioAdapter;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.utils.AlarmaHelper;
import com.example.pastillerointeligente.utils.NotificacionHelper;
import com.example.pastillerointeligente.utils.SesionManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

public class HorariosActivity extends AppCompatActivity implements HorarioAdapter.OnHorarioListener {

    private TextView tvSaludo, tvVacio;
    private Button btnCerrarSesion;
    private RecyclerView rvHorarios;
    private FloatingActionButton fabAgregar;

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;
    private HorarioAdapter adapter;

    // Pide el permiso de notificaciones (Android 13 o superior)
    private final ActivityResultLauncher<String> permisoNotificaciones =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedido -> {
                if (!concedido) {
                    Toast.makeText(this,
                            "Sin permiso de notificaciones no recibirás los avisos",
                            Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_horarios);

        dbHelper = new PastilleroDbHelper(this);
        sesion = new SesionManager(this);

        tvSaludo = findViewById(R.id.tvSaludo);
        tvVacio = findViewById(R.id.tvVacio);
        btnCerrarSesion = findViewById(R.id.btnCerrarSesion);
        rvHorarios = findViewById(R.id.rvHorarios);
        fabAgregar = findViewById(R.id.fabAgregar);

        tvSaludo.setText("Hola, " + sesion.getNombre());

        adapter = new HorarioAdapter(new ArrayList<>(), this);
        rvHorarios.setLayoutManager(new LinearLayoutManager(this));
        rvHorarios.setAdapter(adapter);

        fabAgregar.setOnClickListener(v ->
                startActivity(new Intent(this, CrearHorarioActivity.class)));

        btnCerrarSesion.setOnClickListener(v -> confirmarCerrarSesion());

        // Notificaciones y alarmas
        NotificacionHelper.crearCanal(this);
        pedirPermisoNotificaciones();
        AlarmaHelper.reprogramarTodos(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargarHorarios();
    }

    private void cargarHorarios() {
        List<Horario> lista = dbHelper.obtenerHorarios(sesion.getUsuarioId());
        adapter.actualizarLista(lista);
        tvVacio.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    // ===================== Acciones de cada tarjeta =====================

    @Override
    public void onEditar(Horario horario) {
        Intent intent = new Intent(this, CrearHorarioActivity.class);
        intent.putExtra("HORARIO_ID", horario.getId());
        startActivity(intent);
    }

    @Override
    public void onEliminar(Horario horario) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar horario")
                .setMessage("¿Seguro que quieres eliminar " + horario.getMedicamento()
                        + " de las " + horario.getHoraTexto() + "?")
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    AlarmaHelper.cancelar(this, horario.getId());
                    dbHelper.eliminarHorario(horario.getId());
                    cargarHorarios();
                    Toast.makeText(this, "Horario eliminado", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    @Override
    public void onCambiarActivo(Horario horario, boolean activo) {
        horario.setActivo(activo);
        dbHelper.actualizarHorario(horario);
        AlarmaHelper.programar(this, horario); // si está pausado, la cancela
        rvHorarios.post(this::cargarHorarios);
        Toast.makeText(this, activo ? "Horario activado" : "Horario pausado",
                Toast.LENGTH_SHORT).show();
    }

    // ===================== Sesión =====================

    private void confirmarCerrarSesion() {
        new AlertDialog.Builder(this)
                .setTitle("Cerrar sesión")
                .setMessage("¿Quieres cerrar tu sesión? Dejarás de recibir los avisos.")
                .setPositiveButton("Salir", (dialog, which) -> {
                    AlarmaHelper.cancelarTodos(this, sesion.getUsuarioId());
                    sesion.cerrarSesion();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }
}