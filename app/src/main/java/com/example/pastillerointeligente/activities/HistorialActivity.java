package com.example.pastillerointeligente.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.utils.SesionManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// Muestra las dosis que registró el pastillero (pastilleros/{id}/eventos)
public class HistorialActivity extends AppCompatActivity {

    private static final int TODO = 0, TOMADAS = 1, OMITIDAS = 2;

    // Un evento escrito por el ESP32
    private static class Evento {
        String tipo, medicamento;
        int toma;
        long fecha;

        boolean tomada() { return "desplegada".equals(tipo); }
    }

    private final List<Evento> eventos = new ArrayList<>();
    private int filtro = TODO;

    private LinearLayout contenedor;
    private TextView tvVacio, btnTodo, btnTomadas, btnOmitidas;
    private BottomNavigationView navInferior;

    private Query refEventos;
    private ValueEventListener escuchaEventos;

    private final Locale espanol = new Locale("es", "CL");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historial);

        contenedor = findViewById(R.id.contenedorEventos);
        tvVacio = findViewById(R.id.tvVacio);
        btnTodo = findViewById(R.id.btnTodo);
        btnTomadas = findViewById(R.id.btnTomadas);
        btnOmitidas = findViewById(R.id.btnOmitidas);
        navInferior = findViewById(R.id.navInferior);

        ajustarBordesPantalla();

        btnTodo.setOnClickListener(v -> cambiarFiltro(TODO));
        btnTomadas.setOnClickListener(v -> cambiarFiltro(TOMADAS));
        btnOmitidas.setOnClickListener(v -> cambiarFiltro(OMITIDAS));
        pintarFiltros();

        navInferior.setSelectedItemId(R.id.nav_historial);
        navInferior.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_inicio) {
                finish();              // vuelve a Inicio
                return false;
            }
            if (id == R.id.nav_pastillero) {
                startActivity(new Intent(this, PastilleroActivity.class));
                return false;
            }
            return true;
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        String pastilleroId = new SesionManager(this).getPastilleroId();

        if (pastilleroId == null) {
            eventos.clear();
            mostrarLista("Vincula tu pastillero para ver aquí cada dosis.");
            return;
        }

        // Escucha en vivo los últimos 200 eventos
        refEventos = FirebaseDatabase.getInstance()
                .getReference("pastilleros").child(pastilleroId).child("eventos")
                .orderByKey().limitToLast(200);

        escuchaEventos = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot datos) {
                eventos.clear();
                for (DataSnapshot e : datos.getChildren()) {
                    Evento ev = new Evento();
                    ev.tipo = e.child("tipo").getValue(String.class);
                    ev.medicamento = e.child("medicamento").getValue(String.class);
                    Long toma = e.child("toma").getValue(Long.class);
                    Long fecha = e.child("fecha").getValue(Long.class);
                    ev.toma = toma == null ? 1 : toma.intValue();
                    ev.fecha = fecha == null ? 0 : fecha;
                    if (ev.medicamento == null) ev.medicamento = "Medicamento";
                    eventos.add(ev);
                }
                // Más reciente primero
                eventos.sort((a, b) -> Long.compare(b.fecha, a.fecha));
                mostrarLista("Aún no hay dosis registradas.\nAparecerán aquí cuando el pastillero entregue una.");
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                mostrarLista("No se pudo cargar el historial.");
            }
        };
        refEventos.addValueEventListener(escuchaEventos);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (refEventos != null && escuchaEventos != null) {
            refEventos.removeEventListener(escuchaEventos);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        navInferior.setSelectedItemId(R.id.nav_historial);
    }

    // ============================ FILTROS ============================

    private void cambiarFiltro(int nuevo) {
        filtro = nuevo;
        pintarFiltros();
        mostrarLista(null);
    }

    private void pintarFiltros() {
        pintarFiltro(btnTodo, filtro == TODO);
        pintarFiltro(btnTomadas, filtro == TOMADAS);
        pintarFiltro(btnOmitidas, filtro == OMITIDAS);
    }

    private void pintarFiltro(TextView boton, boolean activo) {
        boton.setBackgroundResource(activo ? R.drawable.bg_filtro_activo : R.drawable.bg_filtro);
        boton.setTextColor(ContextCompat.getColor(this, activo ? R.color.white : R.color.azul_marino));
    }

    // ============================ LISTA ============================

    private String textoVacio = "";

    private void mostrarLista(String mensajeSinEventos) {
        if (mensajeSinEventos != null) textoVacio = mensajeSinEventos;
        contenedor.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(this);
        String diaAnterior = null;
        int mostrados = 0;

        for (Evento ev : eventos) {
            if (filtro == TOMADAS && !ev.tomada()) continue;
            if (filtro == OMITIDAS && ev.tomada()) continue;

            // Título del día (HOY, AYER, LUNES 30 DE NOVIEMBRE)
            String dia = nombreDia(ev.fecha);
            if (!dia.equals(diaAnterior)) {
                contenedor.addView(crearTituloDia(dia));
                diaAnterior = dia;
            }

            View item = inflater.inflate(R.layout.item_evento, contenedor, false);
            TextView tvMed = item.findViewById(R.id.tvMedicamento);
            TextView tvDetalle = item.findViewById(R.id.tvDetalle);
            TextView tvEstado = item.findViewById(R.id.tvEstado);
            View fondoIcono = item.findViewById(R.id.fondoIcono);
            ImageView ivIcono = item.findViewById(R.id.ivIcono);

            String hora = new SimpleDateFormat("HH:mm", espanol).format(new Date(ev.fecha));
            tvMed.setText(ev.medicamento);
            tvDetalle.setText(hora + " · Toma " + ev.toma);

            boolean ok = ev.tomada();
            tvEstado.setText(ok ? "Tomada" : "Omitida");
            tvEstado.setTextColor(ContextCompat.getColor(this, ok ? R.color.turquesa_oscuro : R.color.coral_oscuro));
            fondoIcono.setBackgroundResource(ok ? R.drawable.bg_circulo_turquesa : R.drawable.bg_circulo_coral);
            ivIcono.setImageResource(ok ? R.drawable.ic_check : R.drawable.ic_cerrar);

            contenedor.addView(item);
            mostrados++;
        }

        if (mostrados == 0) {
            if (!eventos.isEmpty() && filtro == TOMADAS) {
                tvVacio.setText("No hay dosis tomadas.");
            } else if (!eventos.isEmpty() && filtro == OMITIDAS) {
                tvVacio.setText("¡Muy bien! No hay dosis omitidas.");
            } else {
                tvVacio.setText(textoVacio);
            }
            tvVacio.setVisibility(View.VISIBLE);
        } else {
            tvVacio.setVisibility(View.GONE);
        }
    }

    private TextView crearTituloDia(String texto) {
        TextView tv = new TextView(this);
        tv.setText(texto);
        tv.setTextSize(14);
        tv.setLetterSpacing(0.04f);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setTextColor(ContextCompat.getColor(this, R.color.gris_texto));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(contenedor.getChildCount() == 0 ? 4 : 14);
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private String nombreDia(long fecha) {
        Calendar ev = Calendar.getInstance();
        ev.setTimeInMillis(fecha);
        Calendar hoy = Calendar.getInstance();

        if (mismoDia(ev, hoy)) return "HOY";
        hoy.add(Calendar.DAY_OF_YEAR, -1);
        if (mismoDia(ev, hoy)) return "AYER";

        return new SimpleDateFormat("EEEE d 'de' MMMM", espanol)
                .format(new Date(fecha)).toUpperCase(espanol);
    }

    private boolean mismoDia(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    private void ajustarBordesPantalla() {
        View raiz = findViewById(R.id.raiz);
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barras.left, barras.top, barras.right, 0);
            navInferior.setPadding(0, 0, 0, barras.bottom);
            return insets;
        });
    }
}