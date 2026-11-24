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
import com.xtu.carpool.model.Trip;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 附近列表适配器：卡片上直接给「距你多远」和「还剩多久失效」，
 * 这两个值随时间变化，所以放在 bind 里现算，而不是建对象时算一次。
 */
public class NearbyAdapter extends RecyclerView.Adapter<NearbyAdapter.VH> {

    public interface OnItemClickListener {
        void onItemClick(Trip trip);
    }

    private final Context context;
    private final List<Trip> data = new ArrayList<>();
    private OnItemClickListener listener;
    private double myLat = 0;
    private double myLng = 0;

    public NearbyAdapter(Context context) {
        this.context = context;
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void setData(List<Trip> trips) {
        data.clear();
        data.addAll(trips);
        notifyDataSetChanged();
    }

    public List<Trip> getData() {
        return data;
    }

    /** 把已经过期的即刻拼从列表里摘掉，不重建整页 */
    public void dropExpired() {
        boolean changed = false;
        Iterator<Trip> it = data.iterator();
        while (it.hasNext()) {
            Trip t = it.next();
            if (t.isExpired() || (t.getSeatLeft() != null && t.getSeatLeft() <= 0)) {
                it.remove();
                changed = true;
            }
        }
        if (changed) {
            notifyDataSetChanged();
        } else {
            notifyItemRangeChanged(0, data.size());
        }
    }

    public void setMyLocation(double lat, double lng) {
        myLat = lat;
        myLng = lng;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_nearby, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Trip t = data.get(position);
        holder.route.setText((t.getStartPlace() == null ? "" : t.getStartPlace())
                + " → " + (t.getEndPlace() == null ? "" : t.getEndPlace()));

        String distance = t.getDistanceText(myLat, myLng);
        holder.distance.setText(distance);
        holder.distance.setVisibility(distance.isEmpty() ? View.GONE : View.VISIBLE);

        String countdown = t.getExpireCountdownText();
        holder.expire.setText(countdown);
        holder.expire.setVisibility(countdown.isEmpty() ? View.GONE : View.VISIBLE);

        holder.seat.setText("还剩 " + (t.getSeatLeft() == null ? 0 : t.getSeatLeft()) + " 位");
        holder.time.setText(t.getDepartTime() == null ? "" : t.getDepartTime() + " 出发");

        String remark = t.getRemark();
        if (remark == null || remark.trim().isEmpty()) {
            holder.remark.setVisibility(View.GONE);
        } else {
            holder.remark.setText(remark);
            holder.remark.setVisibility(View.VISIBLE);
        }

        holder.go.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(t);
            }
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView route;
        TextView distance;
        TextView expire;
        TextView seat;
        TextView time;
        TextView remark;
        Button go;

        VH(@NonNull View itemView) {
            super(itemView);
            route = itemView.findViewById(R.id.tv_route);
            distance = itemView.findViewById(R.id.tv_distance);
            expire = itemView.findViewById(R.id.tv_expire);
            seat = itemView.findViewById(R.id.tv_nearby_seat);
            time = itemView.findViewById(R.id.tv_time);
            remark = itemView.findViewById(R.id.tv_remark);
            go = itemView.findViewById(R.id.btn_go);
        }
    }
}
