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

/**
 * 拼车申请列表：
 * pending 显示「同意 / 拒绝」；accepted 显示「移除」；其余只显示状态。
 */
public class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.Holder> {

    public interface OnHandleListener {
        void onHandle(Booking booking, String action);
    }

    public interface OnConfirmPayListener {
        void onConfirmPay(Booking booking);
    }

    public interface OnRateListener {
        void onRate(Booking booking);
    }

    private final Context context;
    private final List<Booking> data = new ArrayList<>();
    private OnHandleListener listener;
    private OnRateListener rateListener;
    private OnConfirmPayListener confirmPayListener;

    public BookingAdapter(Context context) {
        this.context = context;
    }

    public void setData(List<Booking> list) {
        data.clear();
        if (list != null) {
            data.addAll(list);
        }
        notifyDataSetChanged();
    }

    public void setOnHandleListener(OnHandleListener listener) {
        this.listener = listener;
    }

    public void setOnConfirmPayListener(OnConfirmPayListener listener) {
        this.confirmPayListener = listener;
    }

    public void setOnRateListener(OnRateListener listener) {
        this.rateListener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(context).inflate(R.layout.item_booking, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Booking b = data.get(position);
        String info = b.getTripInfo();
        holder.tvTrip.setText(info == null || info.isEmpty() ? "行程 #" + b.getTripId() : info);
        holder.tvContact.setText("申请人联系方式：" + (b.getContact() == null || b.getContact().isEmpty()
                ? "未填写" : b.getContact()));
        boolean pending = "pending".equals(b.getStatus());
        boolean accepted = "accepted".equals(b.getStatus());
        holder.tvStatus.setText(accepted && !"unpaid".equals(b.getPayStatus())
                ? b.statusText() + " · " + b.payText()
                : b.statusText());

        holder.btnAccept.setVisibility(pending ? View.VISIBLE : View.GONE);
        holder.btnReject.setVisibility(pending ? View.VISIBLE : View.GONE);
        holder.btnRemove.setVisibility(accepted ? View.VISIBLE : View.GONE);
        holder.btnRate.setVisibility(accepted ? View.VISIBLE : View.GONE);
        // 乘客说已转账，发起人来点确认收款
        holder.btnConfirm.setVisibility(
                accepted && "declared".equals(b.getPayStatus()) ? View.VISIBLE : View.GONE);
        holder.btnConfirm.setOnClickListener(v -> {
            if (confirmPayListener != null) {
                confirmPayListener.onConfirmPay(b);
            }
        });

        holder.btnRate.setOnClickListener(v -> {
            if (rateListener != null) {
                rateListener.onRate(b);
            }
        });

        holder.btnAccept.setOnClickListener(v -> {
            if (listener != null) {
                listener.onHandle(b, "accept");
            }
        });
        holder.btnReject.setOnClickListener(v -> {
            if (listener != null) {
                listener.onHandle(b, "reject");
            }
        });
        holder.btnRemove.setOnClickListener(v -> {
            if (listener != null) {
                listener.onHandle(b, "remove");
            }
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        TextView tvTrip;
        TextView tvContact;
        TextView tvStatus;
        Button btnAccept;
        Button btnReject;
        Button btnRemove;
        Button btnRate;
        Button btnConfirm;

        Holder(@NonNull View v) {
            super(v);
            tvTrip = v.findViewById(R.id.tv_b_trip);
            tvContact = v.findViewById(R.id.tv_b_contact);
            tvStatus = v.findViewById(R.id.tv_b_status);
            btnAccept = v.findViewById(R.id.btn_b_accept);
            btnReject = v.findViewById(R.id.btn_b_reject);
            btnRemove = v.findViewById(R.id.btn_b_remove);
            btnRate = v.findViewById(R.id.btn_b_rate);
            btnConfirm = v.findViewById(R.id.btn_b_confirm);
        }
    }
}
