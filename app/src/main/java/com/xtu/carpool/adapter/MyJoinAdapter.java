package com.xtu.carpool.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.xtu.carpool.R;
import com.xtu.carpool.model.Booking;

import java.util.ArrayList;
import java.util.List;

/** 我拼的车：乘客视角，看申请状态和付款提醒 */
public class MyJoinAdapter extends RecyclerView.Adapter<MyJoinAdapter.Holder> {

    public interface OnPayListener {
        void onPay(Booking booking);
    }

    private final Context context;
    private final List<Booking> data = new ArrayList<>();
    private OnPayListener listener;

    public MyJoinAdapter(Context context) {
        this.context = context;
    }

    public void setData(List<Booking> list) {
        data.clear();
        if (list != null) {
            data.addAll(list);
        }
        notifyDataSetChanged();
    }

    public void setOnPayListener(OnPayListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(context)
                .inflate(R.layout.item_myjoin, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Booking b = data.get(position);
        String info = b.getTripInfo();
        holder.tvTrip.setText(info == null || info.isEmpty()
                ? "行程 #" + b.getTripId() : info);
        holder.tvStatus.setText(b.statusText());

        boolean accepted = "accepted".equals(b.getStatus());
        String payText = accepted ? b.payText() : "发起人同意后才能安排付款";
        holder.tvPay.setVisibility(payText.isEmpty() ? View.GONE : View.VISIBLE);
        holder.tvPay.setText(payText);

        // 只有「被提醒付款」才能点已转账，避免乱点
        boolean canPay = accepted && "reminded".equals(b.getPayStatus());
        holder.btnPaid.setVisibility(canPay ? View.VISIBLE : View.GONE);
        holder.btnPaid.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPay(b);
            }
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        TextView tvTrip;
        TextView tvStatus;
        TextView tvPay;
        Button btnPaid;

        Holder(@NonNull View v) {
            super(v);
            tvTrip = v.findViewById(R.id.tv_mj_trip);
            tvStatus = v.findViewById(R.id.tv_mj_status);
            tvPay = v.findViewById(R.id.tv_mj_pay);
            btnPaid = v.findViewById(R.id.btn_mj_paid);
        }
    }
}
