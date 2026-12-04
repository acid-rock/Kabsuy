package com.example.kabsuy.ui.tutor;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.kabsuy.R;
import com.example.kabsuy.data.model.ChatMessage;
import com.example.kabsuy.util.RichText;

import java.util.ArrayList;
import java.util.List;

/** Chat bubbles: the student's on the right, the tutor's (with Markdown and math) on the left. */
public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.Holder> {

    private static final int TYPE_USER = 0;
    private static final int TYPE_MODEL = 1;

    private final List<ChatMessage> messages = new ArrayList<>();
    /** Draws the tutor's Markdown and formulas; made on first use, when the text size is known. */
    private RichText richText;

    public void setMessages(List<ChatMessage> newMessages) {
        int oldSize = messages.size();
        messages.clear();
        notifyItemRangeRemoved(0, oldSize);
        messages.addAll(newMessages);
        notifyItemRangeInserted(0, messages.size());
    }

    public void add(ChatMessage message) {
        messages.add(message);
        notifyItemInserted(messages.size() - 1);
    }

    public void removeLast() {
        if (!messages.isEmpty()) {
            int last = messages.size() - 1;
            messages.remove(last);
            notifyItemRemoved(last);
        }
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).isFromUser() ? TYPE_USER : TYPE_MODEL;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == TYPE_USER ? R.layout.item_chat_user : R.layout.item_chat_model;
        View view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ChatMessage message = messages.get(position);
        if (message.isFromUser()) {
            holder.text.setText(message.text);
            return;
        }
        if (richText == null) {
            richText = new RichText(holder.itemView.getContext(), holder.text.getTextSize());
        }
        richText.show(holder.text, message.text);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView text;

        Holder(View itemView) {
            super(itemView);
            text = itemView.findViewById(R.id.text_message);
        }
    }
}
