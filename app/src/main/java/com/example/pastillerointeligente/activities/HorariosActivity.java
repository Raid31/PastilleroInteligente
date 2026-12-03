package com.example.pastillerointeligente.activities;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.SubMenu;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.adapters.HorarioAdapter;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.utils.AlarmaHelper;
import com.example.pastillerointeligente.utils.DesarrolladorHelper;
import com.example.pastillerointeligente.utils.NotificacionHelper;
import com.example.pastillerointeligente.utils.SesionManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;

import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.example.pastillerointeligente.utils.EstadoPastilleroHelper;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import com.example.pastillerointeligente.utils.SincronizadorHorarios;

import java.util.HashMap;
import java.util.Map;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HorariosActivity extends AppCompatActivity
        implements HorarioAdapter.OnHorarioListener {

    private static final Locale ES = Locale.forLanguageTag("es-CL");

    private TextView tvFecha, tvSaludo, tvModoDev, tvCantidad, tvVacio;
    private TextView tvProximaHora, tvProximaMedicamento, tvProximaFalta, tvProximaToma;
    private RecyclerView rvHorarios;
    private BottomNavigationView navInferior;

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;
    private HorarioAdapter adapter;
    private boolean esDesarrollador = false;
    private TextView tvPastilleroTitulo, tvPastilleroDetalle;
    private View vPuntoEstado;

    private DatabaseReference refPastilleroId, refEstado;
    private ValueEventListener escuchaPastilleroId, escuchaEstado;
    private String pastilleroId;
    private Long ultimaConexion;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable refrescar = new Runnable() {
        @Override
        public void run() {
            pintarTarjetaPastillero();
            cargarHorarios(); // también actualiza "En X min" de la próxima dosis
            reloj.postDelayed(this, 30_000);
        }
    };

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

        tvFecha = findViewById(R.id.tvFecha);
        tvSaludo = findViewById(R.id.tvSaludo);
        tvModoDev = findViewById(R.id.tvModoDev);
        tvCantidad = findViewById(R.id.tvCantidad);
        tvVacio = findViewById(R.id.tvVacio);
        tvProximaHora = findViewById(R.id.tvProximaHora);
        tvProximaMedicamento = findViewById(R.id.tvProximaMedicamento);
        tvProximaFalta = findViewById(R.id.tvProximaFalta);
        tvProximaToma = findViewById(R.id.tvProximaToma);
        rvHorarios = findViewById(R.id.rvHorarios);
        navInferior = findViewById(R.id.navInferior);
        ImageButton btnMenu = findViewById(R.id.btnMenu);
        ExtendedFloatingActionButton fabAgregar = findViewById(R.id.fabAgregar);
        View cardPastillero = findViewById(R.id.cardPastillero);

        ajustarBordesPantalla();

        tvFecha.setText(fechaDeHoy());
        tvSaludo.setText("Hola, " + sesion.getNombre());

        // Las cuentas de desarrollador ven la etiqueta y las herramientas de prueba
        DesarrolladorHelper.verificar(esDev -> {
            esDesarrollador = esDev;
            tvModoDev.setVisibility(esDev ? View.VISIBLE : View.GONE);
        });

        adapter = new HorarioAdapter(new ArrayList<>(), this);
        rvHorarios.setLayoutManager(new LinearLayoutManager(this));
        rvHorarios.setAdapter(adapter);

        fabAgregar.setOnClickListener(v ->
                startActivity(new Intent(this, CrearHorarioActivity.class)));

        btnMenu.setOnClickListener(this::mostrarMenu);

        tvPastilleroTitulo = findViewById(R.id.tvPastilleroTitulo);
        tvPastilleroDetalle = findViewById(R.id.tvPastilleroDetalle);
        vPuntoEstado = findViewById(R.id.vPuntoEstado);

        cardPastillero.setOnClickListener(v ->
                startActivity(new Intent(this, PastilleroActivity.class)));

        refPastilleroId = FirebaseDatabase.getInstance()
                .getReference("usuarios").child(sesion.getUid()).child("pastilleroId");
        navInferior.setSelectedItemId(R.id.nav_inicio);
        navInferior.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_historial) {
                startActivity(new Intent(this, HistorialActivity.class));
                return false;
            }
            if (id == R.id.nav_pastillero) {
                startActivity(new Intent(this, PastilleroActivity.class));
                return false;
            }
            return true;
        });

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

    @Override
    protected void onStart() {
        super.onStart();

        // Escucha en vivo si la cuenta tiene pastillero y su estado
        escuchaPastilleroId = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot datos) {
                String id = datos.getValue(String.class);

                // Guarda el pastillero y sube los horarios pendientes
                SincronizadorHorarios.alCambiarPastillero(HorariosActivity.this, id);

                if (id == null) {
                    dejarDeEscucharEstado();
                    pastilleroId = null;
                    ultimaConexion = null;
                    adapter.setRecibidos(null);
                    pintarTarjetaPastillero();
                } else if (!id.equals(pastilleroId) || escuchaEstado == null) {
                    escucharEstado(id);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) { }
        };
        refPastilleroId.addValueEventListener(escuchaPastilleroId);
        reloj.post(refrescar);
    }

    @Override
    protected void onStop() {
        super.onStop();
        refPastilleroId.removeEventListener(escuchaPastilleroId);
        dejarDeEscucharEstado();
        reloj.removeCallbacks(refrescar);
    }

    private void escucharEstado(String id) {
        dejarDeEscucharEstado();
        pastilleroId = id;
        ultimaConexion = null;
        pintarTarjetaPastillero();

        refEstado = FirebaseDatabase.getInstance().getReference("pastilleros").child(id);
        escuchaEstado = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot datos) {
                ultimaConexion = datos.child("estado").child("ultimaConexion").getValue(Long.class);

                // Recibido = el ESP32 copió el mismo "actualizado" en confirmaciones
                Map<String, Boolean> recibidos = new HashMap<>();
                for (DataSnapshot h : datos.child("horarios").getChildren()) {
                    Long actualizado = h.child("actualizado").getValue(Long.class);
                    Long confirmado = datos.child("confirmaciones").child(h.getKey()).getValue(Long.class);
                    recibidos.put(h.getKey(), actualizado != null && confirmado != null && confirmado >= actualizado);                }

                adapter.setRecibidos(recibidos);
                cargarHorarios();
                pintarTarjetaPastillero();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) { }
        };
        refEstado.addValueEventListener(escuchaEstado);
    }

    private void dejarDeEscucharEstado() {
        if (refEstado != null && escuchaEstado != null) {
            refEstado.removeEventListener(escuchaEstado);
        }
        refEstado = null;
        escuchaEstado = null;
    }

    // Gris = sin vincular · Verde = conectado · Coral = sin comunicación
    private void pintarTarjetaPastillero() {
        int color;

        if (pastilleroId == null) {
            tvPastilleroTitulo.setText("Sin pastillero vinculado");
            tvPastilleroDetalle.setText("Toca para vincular");
            color = R.color.gris_desconectado;
        } else if (EstadoPastilleroHelper.estaConectado(ultimaConexion)) {
            tvPastilleroTitulo.setText("Pastillero conectado");
            tvPastilleroDetalle.setText(pastilleroId);
            color = R.color.verde_conectado;
        } else {
            tvPastilleroTitulo.setText(ultimaConexion == null
                    ? "Esperando al pastillero" : "Pastillero sin comunicación");
            tvPastilleroDetalle.setText(pastilleroId + " · "
                    + EstadoPastilleroHelper.textoUltimaConexion(ultimaConexion));
            color = ultimaConexion == null ? R.color.gris_desconectado : R.color.coral;
        }

        vPuntoEstado.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(this, color)));
    }

    // ===================== Datos en pantalla =====================

    private void cargarHorarios() {
        List<Horario> lista = dbHelper.obtenerHorarios(sesion.getUsuarioId());
        adapter.actualizarLista(lista);

        int activos = 0;
        for (Horario h : lista) {
            if (h.isActivo()) activos++;
        }

        tvCantidad.setText(activos + (activos == 1 ? " activo" : " activos"));
        tvVacio.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
        mostrarProximaDosis(lista);
    }

    // Busca, entre los horarios activos, la toma que viene antes
    private void mostrarProximaDosis(List<Horario> lista) {
        Horario proximo = null;
        long proximaHora = Long.MAX_VALUE;

        for (Horario h : lista) {
            if (!h.isActivo()) continue;
            long momento = AlarmaHelper.calcularProximaAlarma(h);
            if (momento != -1 && momento < proximaHora) {
                proximaHora = momento;
                proximo = h;
            }
        }

        if (proximo == null) {
            tvProximaHora.setText("--:--");
            tvProximaMedicamento.setText("Sin dosis programadas");
            tvProximaFalta.setText("Crea tu primer horario");
            tvProximaToma.setVisibility(View.GONE);
            return;
        }

        tvProximaHora.setText(proximo.getHoraTexto());
        tvProximaMedicamento.setText(proximo.getMedicamento());
        tvProximaFalta.setText(textoCuantoFalta(proximaHora));
        tvProximaToma.setText(proximo.getTomaTexto());
        tvProximaToma.setVisibility(View.VISIBLE);
    }

    // "En 2 h y 15 min", "En 40 min", "Mañana", "El jueves"
    private String textoCuantoFalta(long momento) {
        long minutos = (momento - System.currentTimeMillis()) / 60000;

        if (minutos < 60) {
            return "En " + Math.max(minutos, 1) + " min";
        }
        if (minutos < 12 * 60) {
            long horas = minutos / 60;
            long resto = minutos % 60;
            return "En " + horas + " h" + (resto > 0 ? " y " + resto + " min" : "");
        }

        Calendar hoy = Calendar.getInstance();
        Calendar dia = Calendar.getInstance();
        dia.setTimeInMillis(momento);

        if (dia.get(Calendar.DAY_OF_YEAR) == hoy.get(Calendar.DAY_OF_YEAR)) {
            return "Hoy";
        }
        hoy.add(Calendar.DAY_OF_YEAR, 1);
        if (dia.get(Calendar.DAY_OF_YEAR) == hoy.get(Calendar.DAY_OF_YEAR)) {
            return "Mañana";
        }
        return "El " + new SimpleDateFormat("EEEE", ES).format(new Date(momento));
    }

    private String fechaDeHoy() {
        String texto = new SimpleDateFormat("EEEE d 'de' MMMM", ES).format(new Date());
        return texto.substring(0, 1).toUpperCase(ES) + texto.substring(1);
    }

    // ===================== Acciones de cada horario =====================

    @Override
    public void onEditar(Horario horario) {
        Intent intent = new Intent(this, CrearHorarioActivity.class);
        intent.putExtra("HORARIO_ID", horario.getId());
        startActivity(intent);
    }

    @Override
    public void onOpciones(Horario horario) {
        String pausar = horario.isActivo() ? "Pausar" : "Activar";
        String[] opciones = {"Editar", pausar, "Eliminar"};

        new AlertDialog.Builder(this)
                .setTitle(horario.getMedicamento() + " · " + horario.getHoraTexto())
                .setItems(opciones, (dialog, cual) -> {
                    if (cual == 0) {
                        onEditar(horario);
                    } else if (cual == 1) {
                        cambiarActivo(horario);
                    } else {
                        confirmarEliminar(horario);
                    }
                })
                .show();
    }

    private void cambiarActivo(Horario horario) {
        boolean activo = !horario.isActivo();
        horario.setActivo(activo);
        dbHelper.actualizarHorario(horario);
        AlarmaHelper.programar(this, horario); // si está pausado, la cancela
        SincronizadorHorarios.subir(this, horario.getId());
        cargarHorarios();
        Toast.makeText(this, activo ? "Horario activado" : "Horario pausado",
                Toast.LENGTH_SHORT).show();
    }

    private void confirmarEliminar(Horario horario) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar horario")
                .setMessage("¿Seguro que quieres eliminar " + horario.getMedicamento()
                        + " de las " + horario.getHoraTexto() + "?")
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    AlarmaHelper.cancelar(this, horario.getId());
                    SincronizadorHorarios.eliminar(this, horario); // antes de borrarlo local
                    dbHelper.eliminarHorario(horario.getId());
                    cargarHorarios();
                    Toast.makeText(this, "Horario eliminado", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ===================== Menú ⋮ =====================

    private void mostrarMenu(View ancla) {
        PopupMenu popup = new PopupMenu(this, ancla);

        // Solo las cuentas de desarrollador ven las herramientas de prueba
        if (esDesarrollador) {
            SubMenu herramientas = popup.getMenu().addSubMenu("Herramientas de desarrollo");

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
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ===================== Auxiliares =====================

    // Con Android 15+ la app ocupa toda la pantalla: se deja espacio para
    // la barra de estado (arriba) y la barra de navegación del teléfono (abajo)
    private void ajustarBordesPantalla() {
        View raiz = findViewById(R.id.raiz);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barras.left, barras.top, barras.right, 0);
            navInferior.setPadding(0, 0, 0, barras.bottom);
            return insets;
        });
    }

    private void pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void proximamente(String pantalla) {
        Toast.makeText(this, pantalla + ": próximamente", Toast.LENGTH_SHORT).show();
    }
}