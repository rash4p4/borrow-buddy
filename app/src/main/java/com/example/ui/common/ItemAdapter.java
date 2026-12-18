package com.example.ui.common;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.example.data.remote.ImageLoader;
import com.example.databinding.ItemListingCardBinding;
import com.example.model.Item;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying shared Borrow Buddy items.
 */
public class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.ItemViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final OnItemClickListener listener;

    public ItemAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Item> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ItemViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemListingCardBinding binding = ItemListingCardBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ItemViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ItemViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ItemViewHolder extends RecyclerView.ViewHolder {
        private final ItemListingCardBinding binding;

        ItemViewHolder(ItemListingCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Item item) {
            binding.tvItemTitle.setText(item.getTitle());
            String meta = item.getCategory() + " • " + item.getOwnerName();
            binding.tvItemMeta.setText(meta);

            if (item.isAvailable()) {
                binding.tvItemStatus.setText(R.string.status_available);
                binding.tvItemStatus.setTextColor(
                        ContextCompat.getColor(binding.getRoot().getContext(), R.color.bb_success));
            } else {
                binding.tvItemStatus.setText(R.string.status_unavailable);
                binding.tvItemStatus.setTextColor(
                        ContextCompat.getColor(binding.getRoot().getContext(), R.color.bb_error));
            }

            ImageLoader.getInstance(binding.getRoot().getContext()).load(
                    binding.ivItemThumb,
                    item.getImagePath(),
                    200,
                    R.drawable.ic_book,
                    com.google.android.material.R.attr.colorOnPrimaryContainer,
                    14
            );

            binding.cardItemRoot.setOnClickListener(v -> listener.onItemClick(item));
        }
    }
}
