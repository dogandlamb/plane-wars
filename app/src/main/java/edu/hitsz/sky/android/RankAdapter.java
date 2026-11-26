package edu.hitsz.sky.android;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;

import java.util.List;

import edu.hitsz.aircraftwar.R;

/** Custom BaseAdapter required by the leaderboard lab. */
final class RankAdapter extends BaseAdapter {
    interface OnDelete { void delete(int position); }

    private final LayoutInflater inflater;
    private final List<GamePreferences.Record> records;
    private final OnDelete onDelete;

    RankAdapter(Context context, List<GamePreferences.Record> records, OnDelete onDelete) {
        inflater = LayoutInflater.from(context);
        this.records = records;
        this.onDelete = onDelete;
    }

    @Override public int getCount() { return records.size(); }
    @Override public GamePreferences.Record getItem(int position) { return records.get(position); }
    @Override public long getItemId(int position) { return records.get(position).id; }

    @Override public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_rank, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }
        GamePreferences.Record record = records.get(position);
        boolean first = position == 0;
        convertView.setBackgroundColor(first ? 0xFFFFF8E1 : 0xFFFFFFFF);
        holder.rank.setText(String.valueOf(position + 1));
        holder.rank.setTextColor(first ? 0xFFEF5B4C : 0xFF26384A);
        holder.name.setText(record.name);
        holder.name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL),
                first ? Typeface.BOLD : Typeface.NORMAL);
        holder.score.setText(String.valueOf(record.score));
        holder.score.setTextColor(first ? 0xFFEF5B4C : 0xFF26384A);
        holder.detail.setText(place(record) + "  ·  " + MenuScreens.modeName(record.mode)
                + "  ·  " + record.date);
        holder.delete.setOnClickListener(view -> onDelete.delete(position));
        return convertView;
    }

    private static String place(GamePreferences.Record record) {
        return record.stage == 6 ? "机库夜班" : "第 " + record.stage + " 关";
    }

    private static final class ViewHolder {
        final TextView rank, name, score, detail;
        final Button delete;

        ViewHolder(View root) {
            rank = root.findViewById(R.id.tv_rank);
            name = root.findViewById(R.id.tv_name);
            score = root.findViewById(R.id.tv_score);
            detail = root.findViewById(R.id.tv_detail);
            delete = root.findViewById(R.id.btn_delete);
        }
    }
}
