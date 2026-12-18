package com.example.ui.item;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.example.data.remote.ImageLoader;
import com.example.databinding.ItemMyListingCardBinding;
import com.example.model.Item;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for user's personal item listings with Edit and Delete actions.
 */
public class MyListingsAdapter extends RecyclerView.Adapter<MyListingsAdapter.ViewHolder> {

    public interface Listener {
        void onEdit(Item item);
        void onDelete(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final Listener listener;

    public MyListingsAdapter(Listener listener) {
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
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMyListingCardBinding binding = ItemMyListingCardBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemMyListingCardBinding binding;

        ViewHolder(ItemMyListingCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Item item) {
            binding.tvMyItemTitle.setText(item.getTitle());
            String status = item.isAvailable()
                    ? binding.getRoot().getContext().getString(R.string.status_available)
                    : binding.getRoot().getContext().getString(R.string.status_unavailable);
            binding.tvMyItemMeta.setText(item.getCategory() + " • " + status);
            ImageLoader.getInstance(binding.getRoot().getContext()).load(
                    binding.ivMyItemThumb,
                    item.getImagePath(),
                    200,
                    R.drawable.ic_book,
                    com.google.android.material.R.attr.colorOnPrimaryContainer,
                    13
            );
            binding.btnEditListing.setOnClickListener(v -> listener.onEdit(item));
            binding.btnDeleteListing.setOnClickListener(v -> listener.onDelete(item));
        }
    }
}
