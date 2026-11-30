package com.example.pastillerointeligente.activities;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.utils.SesionManager;
import com.example.pastillerointeligente.utils.AlarmaHelper;

import java.util.Calendar;
import java.util.Locale;

public class CrearHorarioActivity extends AppCompatActivity {

    private TextView tvTituloPantalla, tvHoraSeleccionada;
    private EditText etMedicamento;
    private Button btnElegirHora, btnGuardar;
    private CheckBox cbTodos;
    private CheckBox[] cbDias; // 0 = Lunes ... 6 = Domingo

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;

    private int horaElegida = 8;
    private int minutoElegido = 0;
    private long horarioId = -1;          // -1 = horario nuevo
    private boolean activoOriginal = true;
    private boolean actualizandoChecks = false; // evita que los CheckBox se activen en cadena

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crear_horario);

        dbHelper = new PastilleroDbHelper(this);
        sesion = new SesionManager(this);

        tvTituloPantalla = findViewById(R.id.tvTituloPantalla);
        tvHoraSeleccionada = findViewById(R.id.tvHoraSeleccionada);
        etMedicamento = findViewById(R.id.etMedicamento);
        btnElegirHora = findViewById(R.id.btnElegirHora);
        btnGuardar = findViewById(R.id.btnGuardar);
        cbTodos = findViewById(R.id.cbTodos);

        cbDias = new CheckBox[]{
                findViewById(R.id.cbLunes),
                findViewById(R.id.cbMartes),
                findViewById(R.id.cbMiercoles),
                findViewById(R.id.cbJueves),
                findViewById(R.id.cbViernes),
                findViewById(R.id.cbSabado),
                findViewById(R.id.cbDomingo)
        };

        configurarListeners();

        horarioId = getIntent().getLongExtra("HORARIO_ID", -1);

        if (horarioId == -1) {
            // Horario nuevo: propone la próxima hora en punto y todos los días
            Calendar ahora = Calendar.getInstance();
            setHora((ahora.get(Calendar.HOUR_OF_DAY) + 1) % 24, 0);
            cbTodos.setChecked(true);
        } else {
            cargarHorario();
        }
    }

    private void configurarListeners() {
        btnElegirHora.setOnClickListener(v ->
                new TimePickerDialog(
                        this,
                        (view, hora, minuto) -> setHora(hora, minuto),
                        horaElegida,
                        minutoElegido,
                        true // formato 24 horas
                ).show());

        // "Todos los días" marca o desmarca los 7
        cbTodos.setOnCheckedChangeListener((boton, marcado) -> {
            if (actualizandoChecks) return;
            actualizandoChecks = true;
            for (CheckBox cb : cbDias) {
                cb.setChecked(marcado);
            }
            actualizandoChecks = false;
        });

        // Si se marcan los 7 a mano, "Todos los días" se marca solo
        for (CheckBox cb : cbDias) {
            cb.setOnCheckedChangeListener((boton, marcado) -> {
                if (actualizandoChecks) return;
                actualizandoChecks = true;
                cbTodos.setChecked(todosLosDiasMarcados());
                actualizandoChecks = false;
            });
        }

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

        actualizandoChecks = true;
        for (int i = 0; i < cbDias.length; i++) {
            cbDias[i].setChecked(horario.tomaElDia(i));
        }
        cbTodos.setChecked(todosLosDiasMarcados());
        actualizandoChecks = false;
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

        Horario horario = new Horario(
                horarioId,
                sesion.getUsuarioId(),
                medicamento,
                horaElegida,
                minutoElegido,
                dias,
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

        finish(); // vuelve a la lista, que se recarga en onResume
    }

    // ===================== Auxiliares =====================

    private void setHora(int hora, int minuto) {
        horaElegida = hora;
        minutoElegido = minuto;
        tvHoraSeleccionada.setText(
                String.format(Locale.getDefault(), "%02d:%02d", hora, minuto));
    }

    // Devuelve algo como "1010100" (Lun, Mié, Vie)
    private String obtenerDias() {
        StringBuilder sb = new StringBuilder();
        for (CheckBox cb : cbDias) {
            sb.append(cb.isChecked() ? '1' : '0');
        }
        return sb.toString();
    }

    private boolean todosLosDiasMarcados() {
        for (CheckBox cb : cbDias) {
            if (!cb.isChecked()) return false;
        }
        return true;
    }
}