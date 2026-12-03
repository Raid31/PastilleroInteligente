package com.example.pastillerointeligente.activities;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.utils.AlarmaHelper;
import com.example.pastillerointeligente.utils.SesionManager;
import com.google.android.material.button.MaterialButton;
import com.example.pastillerointeligente.utils.SincronizadorHorarios;

import java.util.Calendar;
import java.util.Locale;

public class CrearHorarioActivity extends AppCompatActivity {

    private static final String[] NOMBRES_DIAS =
            {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};

    private TextView tvTituloPantalla, tvHoraSeleccionada;
    private TextView tvToma1, tvToma1Sub, tvToma2, tvToma2Sub;
    private View btnToma1, btnToma2;
    private EditText etMedicamento;
    private MaterialButton btnGuardar;
    private TextView[] botonesDias = new TextView[7]; // 0 = Lunes ... 6 = Domingo

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;

    private int horaElegida = 8;
    private int minutoElegido = 0;
    private int tomaElegida = 1;
    private final boolean[] diasMarcados = new boolean[7];
    private long horarioId = -1;          // -1 = horario nuevo
    private boolean activoOriginal = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crear_horario);

        dbHelper = new PastilleroDbHelper(this);
        sesion = new SesionManager(this);

        tvTituloPantalla = findViewById(R.id.tvTituloPantalla);
        tvHoraSeleccionada = findViewById(R.id.tvHoraSeleccionada);
        etMedicamento = findViewById(R.id.etMedicamento);
        btnGuardar = findViewById(R.id.btnGuardar);
        btnToma1 = findViewById(R.id.btnToma1);
        btnToma2 = findViewById(R.id.btnToma2);
        tvToma1 = findViewById(R.id.tvToma1);
        tvToma1Sub = findViewById(R.id.tvToma1Sub);
        tvToma2 = findViewById(R.id.tvToma2);
        tvToma2Sub = findViewById(R.id.tvToma2Sub);

        int[] ids = {R.id.dia0, R.id.dia1, R.id.dia2, R.id.dia3, R.id.dia4, R.id.dia5, R.id.dia6};
        for (int i = 0; i < 7; i++) {
            botonesDias[i] = findViewById(ids[i]);
            final int indice = i;
            botonesDias[i].setOnClickListener(v -> {
                diasMarcados[indice] = !diasMarcados[indice];
                pintarDias();
            });
        }

        ajustarBordesPantalla();
        configurarListeners();

        horarioId = getIntent().getLongExtra("HORARIO_ID", -1);

        if (horarioId == -1) {
            // Horario nuevo: próxima hora en punto, todos los días
            // y la toma según la hora (antes de las 14:00 = Toma 1)
            Calendar ahora = Calendar.getInstance();
            int hora = (ahora.get(Calendar.HOUR_OF_DAY) + 1) % 24;
            setHora(hora, 0);
            elegirToma(hora < 14 ? 1 : 2);
            for (int i = 0; i < 7; i++) diasMarcados[i] = true;
            pintarDias();
        } else {
            cargarHorario();
        }
    }

    private void configurarListeners() {
        findViewById(R.id.btnVolver).setOnClickListener(v -> finish());

        findViewById(R.id.btnElegirHora).setOnClickListener(v ->
                new TimePickerDialog(
                        this,
                        (view, hora, minuto) -> setHora(hora, minuto),
                        horaElegida,
                        minutoElegido,
                        true // formato 24 horas
                ).show());

        btnToma1.setOnClickListener(v -> elegirToma(1));
        btnToma2.setOnClickListener(v -> elegirToma(2));

        // "Todos los días": si ya están todos, los quita; si no, los marca todos
        findViewById(R.id.btnTodos).setOnClickListener(v -> {
            boolean marcarTodos = !todosLosDiasMarcados();
            for (int i = 0; i < 7; i++) diasMarcados[i] = marcarTodos;
            pintarDias();
        });

        btnGuardar.setOnClickListener(v -> guardar());
    }

    private void cargarHorario() {
        Horario horario = dbHelper.obtenerHorario(horarioId);

        if (horario == null) {
            Toast.makeText(this, "No se encontró el horario", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvTituloPantalla.setText("Editar horario");
        btnGuardar.setText("Guardar cambios");

        etMedicamento.setText(horario.getMedicamento());
        activoOriginal = horario.isActivo();
        setHora(horario.getHora(), horario.getMinuto());
        elegirToma(horario.getToma());

        for (int i = 0; i < 7; i++) diasMarcados[i] = horario.tomaElDia(i);
        pintarDias();
    }

    private void guardar() {
        String medicamento = etMedicamento.getText().toString().trim();

        if (medicamento.isEmpty()) {
            etMedicamento.setError("Escribe el nombre del medicamento");
            return;
        }

        String dias = obtenerDias();
        if (dias.equals("0000000")) {
            Toast.makeText(this, "Selecciona al menos un día", Toast.LENGTH_SHORT).show();
            return;
        }

        // Cada día tiene un compartimiento por toma: no se puede repetir
        Horario choque = dbHelper.buscarChoqueDeToma(
                sesion.getUsuarioId(), tomaElegida, dias, horarioId);
        if (choque != null) {
            mostrarChoque(choque, dias);
            return;
        }

        Horario horario = new Horario(
                horarioId,
                sesion.getUsuarioId(),
                medicamento,
                horaElegida,
                minutoElegido,
                dias,
                tomaElegida,
                activoOriginal
        );

        if (horarioId == -1) {
            long nuevoId = dbHelper.insertarHorario(horario);
            if (nuevoId == -1) {
                Toast.makeText(this, "Error al guardar", Toast.LENGTH_SHORT).show();
                return;
            }
            horario.setId(nuevoId); // la alarma necesita el id real
            Toast.makeText(this, "Horario creado", Toast.LENGTH_SHORT).show();
        } else {
            dbHelper.actualizarHorario(horario);
            Toast.makeText(this, "Horario actualizado", Toast.LENGTH_SHORT).show();
        }

        // Programa (o reprograma) la alarma de este horario
        AlarmaHelper.programar(this, horario);
        // Sube el horario a Firebase para que lo reciba el pastillero
        SincronizadorHorarios.subir(this, horario.getId());

        finish(); // vuelve a la lista, que se recarga en onResume
    }

    private void mostrarChoque(Horario choque, String dias) {
        String dia = "";
        for (int i = 0; i < 7; i++) {
            if (dias.charAt(i) == '1' && choque.tomaElDia(i)) {
                dia = NOMBRES_DIAS[i];
                break;
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("La Toma " + tomaElegida + " ya está ocupada")
                .setMessage("El " + dia + " ya tienes " + choque.getMedicamento()
                        + " a las " + choque.getHoraTexto() + " en la Toma " + tomaElegida
                        + ".\n\nCada día tiene un compartimiento por toma. "
                        + "Elige la otra toma o cambia los días.")
                .setPositiveButton("Entendido", null)
                .show();
    }

    // ===================== Apariencia =====================

    private void elegirToma(int toma) {
        tomaElegida = toma;
        pintarToma(btnToma1, tvToma1, tvToma1Sub, toma == 1);
        pintarToma(btnToma2, tvToma2, tvToma2Sub, toma == 2);
    }

    private void pintarToma(View boton, TextView titulo, TextView subtitulo, boolean activa) {
        boton.setBackgroundResource(activa ? R.drawable.bg_opcion_activa : R.drawable.bg_opcion);
        int colorTitulo = ContextCompat.getColor(this,
                activa ? R.color.turquesa_oscuro : R.color.azul_marino);
        int colorSub = ContextCompat.getColor(this,
                activa ? R.color.turquesa_oscuro : R.color.gris_texto);
        titulo.setTextColor(colorTitulo);
        subtitulo.setTextColor(colorSub);
        boton.setSelected(activa);
    }

    private void pintarDias() {
        int blanco = ContextCompat.getColor(this, R.color.white);
        int gris = ContextCompat.getColor(this, R.color.gris_texto);

        for (int i = 0; i < 7; i++) {
            boolean marcado = diasMarcados[i];
            botonesDias[i].setBackgroundResource(
                    marcado ? R.drawable.bg_dia_activo : R.drawable.bg_dia_inactivo);
            botonesDias[i].setTextColor(marcado ? blanco : gris);
            botonesDias[i].setSelected(marcado);
        }
    }

    private void setHora(int hora, int minuto) {
        horaElegida = hora;
        minutoElegido = minuto;
        tvHoraSeleccionada.setText(
                String.format(Locale.getDefault(), "%02d:%02d", hora, minuto));
    }

    // Devuelve algo como "1010100" (Lun, Mié, Vie)
    private String obtenerDias() {
        StringBuilder sb = new StringBuilder();
        for (boolean marcado : diasMarcados) {
            sb.append(marcado ? '1' : '0');
        }
        return sb.toString();
    }

    private boolean todosLosDiasMarcados() {
        for (boolean marcado : diasMarcados) {
            if (!marcado) return false;
        }
        return true;
    }

    // Espacio para la barra de estado y la de navegación del teléfono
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