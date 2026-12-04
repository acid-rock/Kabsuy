package com.example.kabsuy.ui.flashcards;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.kabsuy.R;
import com.example.kabsuy.data.model.Flashcard;
import com.example.kabsuy.util.MathText;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pages for the ViewPager2. Tapping a card flips it between question and answer. */
public class FlashcardAdapter extends RecyclerView.Adapter<FlashcardAdapter.Holder> {

    private static final long HALF_FLIP_MS = 150;

    private final List<Flashcard> cards = new ArrayList<>();
    /** Positions currently showing their answer side. */
    private final Set<Integer> flipped = new HashSet<>();

    public void setCards(List<Flashcard> newCards) {
        int oldSize = cards.size();
        cards.clear();
        flipped.clear();
        notifyItemRangeRemoved(0, oldSize);
        cards.addAll(newCards);
        notifyItemRangeInserted(0, cards.size());
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_flashcard, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.card.setRotationY(0f);
        holder.card.setCameraDistance(8000 * holder.card.getResources().getDisplayMetrics().density);
        showSide(holder, position);
        holder.card.setOnClickListener(v -> flip(holder));
    }

    @Override
    public int getItemCount() {
        return cards.size();
    }

    private void flip(Holder holder) {
        int position = holder.getBindingAdapterPosition();
        if (position == RecyclerView.NO_POSITION) {
            return;
        }
        holder.card.setEnabled(false);
        holder.card.animate().rotationY(90f).setDuration(HALF_FLIP_MS).withEndAction(() -> {
            if (!flipped.remove(position)) {
                flipped.add(position);
            }
            showSide(holder, position);
            holder.card.setRotationY(-90f);
            holder.card.animate().rotationY(0f).setDuration(HALF_FLIP_MS)
                    .withEndAction(() -> holder.card.setEnabled(true)).start();
        }).start();
    }

    private void showSide(Holder holder, int position) {
        Flashcard card = cards.get(position);
        boolean answerSide = flipped.contains(position);
        holder.side.setText(answerSide ? R.string.flashcard_back : R.string.flashcard_front);
        holder.text.setText(MathText.plain(answerSide ? card.back : card.front));

        // Question: white card, gray label. Answer: light green card, green label.
        Context context = holder.card.getContext();
        holder.card.setCardBackgroundColor(ContextCompat.getColor(context,
                answerSide ? R.color.green_tint : R.color.surface));
        holder.card.setStrokeColor(ContextCompat.getColor(context,
                answerSide ? R.color.green_tint_border : R.color.card_border));
        holder.side.setBackgroundResource(answerSide ? R.drawable.bg_tag_solid_green : R.drawable.bg_tag);
        holder.side.setTextColor(ContextCompat.getColor(context,
                answerSide ? R.color.white : R.color.tag_text));
        holder.text.setTextSize(answerSide ? 18 : 22);
    }

    static class Holder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView side;
        final TextView text;

        Holder(View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card);
            side = itemView.findViewById(R.id.text_side);
            text = itemView.findViewById(R.id.text_card);
        }
    }
}
