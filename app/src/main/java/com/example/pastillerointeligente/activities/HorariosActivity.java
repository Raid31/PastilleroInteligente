package com.example.pastillerointeligente.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.PopupMenu;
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
import com.google.firebase.auth.FirebaseAuth;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import com.example.pastillerointeligente.utils.DesarrolladorHelper;

import java.util.ArrayList;
import java.util.List;

public class HorariosActivity extends AppCompatActivity
        implements HorarioAdapter.OnHorarioListener {

    private TextView tvVacio;
    private RecyclerView rvHorarios;
    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;
    private HorarioAdapter adapter;

    private View puntoConexion;
    private TextView textoConexion;
    private boolean esDesarrollador = false;

    private enum EstadoPastillero {
        SIN_VINCULAR("Sin vincular", Color.rgb(117, 117, 117)),
        CONECTADO("Conectado", Color.rgb(46, 125, 50)),
        SIN_COMUNICACION("Sin comunicación", Color.rgb(198, 40, 40)),
        SIN_VERIFICAR("Sin verificar", Color.rgb(117, 117, 117));

        private final String etiqueta;
        private final int color;

        EstadoPastillero(String etiqueta, int color) {
            this.etiqueta = etiqueta;
            this.color = color;
        }
    }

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

        TextView tvSaludo = findViewById(R.id.tvSaludo);
        tvVacio = findViewById(R.id.tvVacio);
        rvHorarios = findViewById(R.id.rvHorarios);
        FloatingActionButton fabAgregar = findViewById(R.id.fabAgregar);

        tvSaludo.setText("Hola, " + sesion.getNombre());

        // Si la cuenta es de desarrollador, se activan las herramientas de prueba
        DesarrolladorHelper.verificar(esDev -> {
            esDesarrollador = esDev;
            if (esDev) {
                tvSaludo.setText("Hola, " + sesion.getNombre() + " · modo desarrollador");
            }
        });
        // Obtiene el botón desde el XML antes de usarlo.
        View botonSalir = findViewById(R.id.btnCerrarSesion);
        configurarCabeceraPastillero(botonSalir);
        mostrarEstadoPastillero(EstadoPastillero.SIN_VINCULAR);

        adapter = new HorarioAdapter(new ArrayList<>(), this);
        rvHorarios.setLayoutManager(new LinearLayoutManager(this));
        rvHorarios.setAdapter(adapter);

        fabAgregar.setOnClickListener(v ->
                startActivity(new Intent(this, CrearHorarioActivity.class)));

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

        String mensaje = activo ? "Horario activado" : "Horario pausado";
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }

    private void configurarCabeceraPastillero(View botonSalir) {
        ViewGroup contenedor = (ViewGroup) botonSalir.getParent();
        int posicion = contenedor.indexOfChild(botonSalir);
        ViewGroup.LayoutParams parametros = botonSalir.getLayoutParams();

        LinearLayout cabecera = new LinearLayout(this);
        cabecera.setId(botonSalir.getId());
        cabecera.setOrientation(LinearLayout.HORIZONTAL);
        cabecera.setGravity(Gravity.CENTER_VERTICAL);

        puntoConexion = new View(this);
        LinearLayout.LayoutParams parametrosPunto =
                new LinearLayout.LayoutParams(dp(9), dp(9));
        parametrosPunto.setMarginEnd(dp(6));
        cabecera.addView(puntoConexion, parametrosPunto);

        textoConexion = new TextView(this);
        textoConexion.setTextSize(12);
        cabecera.addView(textoConexion);

        AppCompatImageButton menu = new AppCompatImageButton(this);
        menu.setImageResource(android.R.drawable.ic_menu_more);
        menu.setColorFilter(textoConexion.getCurrentTextColor());
        menu.setContentDescription("Más opciones");
        cabecera.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(48)));

        menu.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(this, menu);

            // Solo las cuentas de desarrollador ven las herramientas de prueba
            if (esDesarrollador) {
                android.view.SubMenu herramientas =
                        popup.getMenu().addSubMenu("Herramientas de desarrollo");

                herramientas.add("Probar pastillero").setOnMenuItemClickListener(item -> {
                    startActivity(new Intent(this, PruebaEspActivity.class));
                    return true;
                });

                herramientas.add("Copiar mi UID").setOnMenuItemClickListener(item -> {
                    ClipboardManager portapapeles =
                            (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    portapapeles.setPrimaryClip(ClipData.newPlainText("uid", sesion.getUid()));
                    Toast.makeText(this, "UID copiado", Toast.LENGTH_SHORT).show();
                    return true;
                });
            }

            popup.getMenu().add("Cerrar sesión").setOnMenuItemClickListener(item -> {
                confirmarCerrarSesion();
                return true;
            });
            popup.show();
        });

        // Mantiene los márgenes y las restricciones de la vista original.
        parametros.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        parametros.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        contenedor.removeView(botonSalir);
        contenedor.addView(cabecera, posicion, parametros);
    }

    private void mostrarEstadoPastillero(EstadoPastillero estado) {
        GradientDrawable circulo = new GradientDrawable();
        circulo.setShape(GradientDrawable.OVAL);
        circulo.setColor(estado.color);

        puntoConexion.setBackground(circulo);
        textoConexion.setText(estado.etiqueta);
    }

    private void confirmarCerrarSesion() {
        new AlertDialog.Builder(this)
                .setTitle("Cerrar sesión")
                .setMessage("¿Quieres cerrar tu sesión? Dejarás de recibir los avisos.")
                .setPositiveButton("Salir", (dialog, which) -> {
                    AlarmaHelper.cancelarTodos(this, sesion.getUsuarioId());
                    sesion.cerrarSesion();
                    FirebaseAuth.getInstance().signOut();

                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }
}