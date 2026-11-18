package com.example.pastillerointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.adapters.HorarioAdapter;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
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
    }

    // Se recarga cada vez que se vuelve a esta pantalla (por ejemplo, después de crear o editar)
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
        rvHorarios.post(this::cargarHorarios);
        Toast.makeText(this, activo ? "Horario activado" : "Horario pausado",
                Toast.LENGTH_SHORT).show();
    }

    // ===================== Sesión =====================

    private void confirmarCerrarSesion() {
        new AlertDialog.Builder(this)
                .setTitle("Cerrar sesión")
                .setMessage("¿Quieres cerrar tu sesión?")
                .setPositiveButton("Salir", (dialog, which) -> {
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