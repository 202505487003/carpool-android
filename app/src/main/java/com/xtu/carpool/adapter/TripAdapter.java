package com.xtu.carpool.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.xtu.carpool.R;
import com.xtu.carpool.model.Trip;

import java.util.ArrayList;
import java.util.List;

/**
 * 行程列表适配器。
 * isMine = false：首页列表，只展示信息，点击跳详情；
 * isMine = true：我的发布，额外显示「标记已满」「删除」两个按钮。
 * 顶部新增倒计时标签：1 小时内红色、1 天内橙色、更远灰色。
 */
public class TripAdapter extends RecyclerView.Adapter<TripAdapter.Holder> {

    public interface OnItemClickListener {
        void onItemClick(Trip trip);
    }

    public interface OnFullClickListener {
        void onFullClick(Trip trip);
    }

    /** 到达 / 提醒付款：由宿主页面按行程状态决定做哪件事 */
    public interface OnArriveClickListener {
        void onArriveClick(Trip trip);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(Trip trip);
    }

    private final Context context;
    private final List<Trip> data = new ArrayList<>();
    private boolean isMine = false;

    private OnItemClickListener onItemClickListener;
    private OnFullClickListener onFullClickListener;
    private OnDeleteClickListener onDeleteClickListener;
    private OnArriveClickListener onArriveClickListener;

    public TripAdapter(Context context) {
        this.context = context;
    }

    public void setData(List<Trip> list) {
        data.clear();
        if (list != null) {
            data.addAll(list);
        }
        notifyDataSetChanged();
    }

    public void setMine(boolean mine) {
        isMine = mine;
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.onItemClickListener = listener;
    }

    public void setOnFullClickListener(OnFullClickListener listener) {
        this.onFullClickListener = listener;
    }

    public void setOnArriveClickListener(OnArriveClickListener listener) {
        this.onArriveClickListener = listener;
    }

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.onDeleteClickListener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_trip, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Trip trip = data.get(position);

        holder.tvRoute.setText(trip.getStartPlace() + " → " + trip.getEndPlace());
        String timeText = "出发时间：" + trip.getDepartTime();
        if (!TextUtils.isEmpty(trip.getArrivedTime())) {
            timeText = timeText + " · 已到达 " + trip.getArrivedTime();
        }
        holder.tvTime.setText(timeText);
        String seatText = "仍需同行人数：" + trip.getSeatLeft();
        String priceText = trip.priceText();
        if (!TextUtils.isEmpty(priceText)) {
            seatText = seatText + " · " + priceText;
        }
        String settleText = trip.settleText();
        if (!TextUtils.isEmpty(settleText)) {
            seatText = seatText + " · " + settleText;
        }
        holder.tvSeat.setText(seatText);

        // 倒计时标签：离出发越近颜色越醒目
        String left = trip.getCountdownText();
        if (TextUtils.isEmpty(left)) {
            holder.tvLeft.setVisibility(View.GONE);
        } else {
            holder.tvLeft.setVisibility(View.VISIBLE);
            holder.tvLeft.setText(left);
            int color = ContextCompat.getColor(context, R.color.muted);
            if (left.contains("分钟") || left.contains("已出发")) {
                color = ContextCompat.getColor(context, R.color.urgency);
            } else if (left.contains("小时")) {
                color = ContextCompat.getColor(context, R.color.accent);
            }
            holder.tvLeft.setTextColor(color);
        }

        // 备注：有内容才显示
        String remark = trip.getRemark();
        if (TextUtils.isEmpty(remark)) {
            holder.tvRemark.setVisibility(View.GONE);
        } else {
            holder.tvRemark.setVisibility(View.VISIBLE);
            holder.tvRemark.setText("备注：" + remark);
        }

        boolean full = "full".equals(trip.getStatus());
        // 已满标签：首页和我的发布都显示，方便别人一眼看出这趟满了
        holder.tvStatus.setVisibility(full ? View.VISIBLE : View.GONE);
        holder.tvStatus.setText("（已满）");

        holder.btnFull.setVisibility(isMine ? View.VISIBLE : View.GONE);
        holder.btnDelete.setVisibility(isMine ? View.VISIBLE : View.GONE);
        // 已满时可一键取消，恢复为可拼车
        holder.btnFull.setText(full ? "取消已满" : "标记已满");

        holder.itemView.setOnClickListener(v -> {
            if (onItemClickListener != null) {
                onItemClickListener.onItemClick(trip);
            }
        });
        boolean arrived = trip.isArrived();
        holder.btnArrive.setVisibility(isMine ? View.VISIBLE : View.GONE);
        holder.btnArrive.setText(arrived ? "提醒付款" : "已到达");
        holder.btnArrive.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, arrived ? R.color.accent : R.color.primary)));
        holder.btnArrive.setOnClickListener(v -> {
            if (onArriveClickListener != null) {
                onArriveClickListener.onArriveClick(trip);
            }
        });

        holder.btnFull.setOnClickListener(v -> {
            if (onFullClickListener != null) {
                onFullClickListener.onFullClick(trip);
            }
        });
        holder.btnDelete.setOnClickListener(v -> {
            if (onDeleteClickListener != null) {
                onDeleteClickListener.onDeleteClick(trip);
            }
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class Holder extends RecyclerView.ViewHolder {

        TextView tvRoute;
        TextView tvTime;
        TextView tvSeat;
        TextView tvRemark;
        TextView tvStatus;
        TextView tvLeft;
        Button btnFull;
        Button btnDelete;
        Button btnArrive;

        Holder(@NonNull View itemView) {
            super(itemView);
            tvRoute = itemView.findViewById(R.id.tv_route);
            tvTime = itemView.findViewById(R.id.tv_time);
            tvSeat = itemView.findViewById(R.id.tv_seat);
            tvRemark = itemView.findViewById(R.id.tv_remark);
            tvStatus = itemView.findViewById(R.id.tv_status);
            tvLeft = itemView.findViewById(R.id.tv_left);
            btnFull = itemView.findViewById(R.id.btn_full);
            btnDelete = itemView.findViewById(R.id.btn_delete);
            btnArrive = itemView.findViewById(R.id.btn_arrive);
        }
    }
}
