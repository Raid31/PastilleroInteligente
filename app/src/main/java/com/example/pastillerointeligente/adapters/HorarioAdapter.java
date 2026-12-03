package com.example.pastillerointeligente.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.models.Horario;

import java.util.List;

public class HorarioAdapter extends RecyclerView.Adapter<HorarioAdapter.HorarioViewHolder> {

    // Tocar = editar · Mantener presionado = opciones (pausar / eliminar)
    public interface OnHorarioListener {
        void onEditar(Horario horario);
        void onOpciones(Horario horario);
    }

    private List<Horario> listaHorarios;
    private final OnHorarioListener listener;

    public HorarioAdapter(List<Horario> listaHorarios, OnHorarioListener listener) {
        this.listaHorarios = listaHorarios;
        this.listener = listener;
    }

    @NonNull
    @Override
    public HorarioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vista = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_horario, parent, false);
        return new HorarioViewHolder(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull HorarioViewHolder holder, int position) {
        Horario horario = listaHorarios.get(position);

        holder.tvHora.setText(horario.getHoraTexto());
        holder.tvMedicamento.setText(horario.getMedicamento());
        holder.tvDias.setText(horario.getTomaTexto() + " · " + horario.getDiasTexto());

        // Los horarios pausados se ven más claros y con el chip "Pausado"
        boolean activo = horario.isActivo();
        holder.itemView.setAlpha(activo ? 1f : 0.55f);
        holder.tvEstado.setVisibility(activo ? View.GONE : View.VISIBLE);

        holder.itemView.setOnClickListener(v -> listener.onEditar(horario));
        holder.itemView.setOnLongClickListener(v -> {
            listener.onOpciones(horario);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return listaHorarios.size();
    }

    public void actualizarLista(List<Horario> nuevaLista) {
        this.listaHorarios = nuevaLista;
        notifyDataSetChanged();
    }

    static class HorarioViewHolder extends RecyclerView.ViewHolder {
        TextView tvHora, tvMedicamento, tvDias, tvEstado;

        HorarioViewHolder(@NonNull View itemView) {
            super(itemView);
            tvHora = itemView.findViewById(R.id.tvHora);
            tvMedicamento = itemView.findViewById(R.id.tvMedicamento);
            tvDias = itemView.findViewById(R.id.tvDias);
            tvEstado = itemView.findViewById(R.id.tvEstado);
        }
    }
}