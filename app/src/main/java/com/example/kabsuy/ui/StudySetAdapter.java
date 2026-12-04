package com.example.kabsuy.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.kabsuy.R;
import com.example.kabsuy.data.model.StudySet;

import java.text.DateFormat;
import java.util.Objects;

/** Cards on the home screen. Tap opens a set; long-press offers to delete it. */
public class StudySetAdapter extends ListAdapter<StudySet, StudySetAdapter.Holder> {

    public interface OnSetAction {
        void onAction(StudySet set);
    }

    private final OnSetAction onClick;
    private final OnSetAction onLongClick;

    public StudySetAdapter(OnSetAction onClick, OnSetAction onLongClick) {
        super(DIFF);
        this.onClick = onClick;
        this.onLongClick = onLongClick;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_study_set, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        StudySet set = getItem(position);
        Context context = holder.itemView.getContext();
        holder.title.setText(set.title);
        holder.icon.setImageResource(sourceIcon(set));
        holder.tag.setText(sourceLabel(context, set));
        holder.date.setText(dateLabel(set));
        // One flowing line of the notes; line breaks would leave a lonely "…" on its own line.
        holder.preview.setText(set.notes == null ? "" : set.notes.trim().replaceAll("\\s+", " "));
        holder.itemView.setOnClickListener(v -> onClick.onAction(set));
        holder.itemView.setOnLongClickListener(v -> {
            onLongClick.onAction(set);
            return true;
        });
    }

    /** "PDF", "Photos" or "Typed notes" */
    public static String sourceLabel(Context context, StudySet set) {
        if (StudySet.SOURCE_PDF.equals(set.sourceType)) {
            return context.getString(R.string.source_pdf);
        }
        if (StudySet.SOURCE_PHOTO.equals(set.sourceType)) {
            return context.getString(R.string.source_photos);
        }
        return context.getString(R.string.source_text);
    }

    @DrawableRes
    public static int sourceIcon(StudySet set) {
        if (StudySet.SOURCE_PDF.equals(set.sourceType)) {
            return R.drawable.ic_description;
        }
        if (StudySet.SOURCE_PHOTO.equals(set.sourceType)) {
            return R.drawable.ic_image;
        }
        return R.drawable.ic_article;
    }

    /** e.g. "Dec 4, 2026" */
    public static String dateLabel(StudySet set) {
        return set.createdAt == null ? "" : DateFormat.getDateInstance(DateFormat.MEDIUM).format(set.createdAt);
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView tag;
        final TextView date;
        final TextView preview;

        Holder(View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.icon_source);
            title = itemView.findViewById(R.id.text_title);
            tag = itemView.findViewById(R.id.text_tag);
            date = itemView.findViewById(R.id.text_date);
            preview = itemView.findViewById(R.id.text_preview);
        }
    }

    private static final DiffUtil.ItemCallback<StudySet> DIFF = new DiffUtil.ItemCallback<StudySet>() {
        @Override
        public boolean areItemsTheSame(@NonNull StudySet a, @NonNull StudySet b) {
            return Objects.equals(a.id, b.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull StudySet a, @NonNull StudySet b) {
            return Objects.equals(a.title, b.title)
                    && Objects.equals(a.sourceType, b.sourceType)
                    && Objects.equals(a.createdAt, b.createdAt)
                    && Objects.equals(a.notes, b.notes);
        }
    };
}
