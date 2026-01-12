package com.example.gallery.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.gallery.databinding.ItemDateHeaderBinding;
import com.example.gallery.databinding.ItemMediaBinding;
import com.example.gallery.model.MediaItem;
import com.example.gallery.model.RecyclerItem;

import java.util.List;

public class MediaAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private List<RecyclerItem> recyclerItems;
    private OnMediaItemClickListener listener;

    public interface OnMediaItemClickListener {
        void onItemClick(MediaItem item, int position);
        void onItemLongClick(MediaItem item, int position);
    }

    public MediaAdapter(List<RecyclerItem> recyclerItems) {
        this.recyclerItems = recyclerItems;
    }

    public void setOnMediaItemClickListener(OnMediaItemClickListener listener) {
        this.listener = listener;
    }

    public void updateItems(List<RecyclerItem> newItems) {
        this.recyclerItems = newItems;
        notifyDataSetChanged();
    }


    @Override
    public int getItemViewType(int position) {
        RecyclerItem item = recyclerItems.get(position);
        return item.getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == RecyclerItem.TYPE_DATE_HEADER) {
            ItemDateHeaderBinding binding = ItemDateHeaderBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
            );
            return new DateHeaderViewHolder(binding);
        } else {
            ItemMediaBinding binding = ItemMediaBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
            );

            return new MediaViewHolder(binding);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        RecyclerItem item = recyclerItems.get(position);
        
        if (holder instanceof DateHeaderViewHolder) {
            ((DateHeaderViewHolder) holder).bind(item.getDateHeader());
        } else if (holder instanceof MediaViewHolder) {
            ((MediaViewHolder) holder).bind(item.getMediaItem(), position);
        }
    }

    @Override
    public int getItemCount() {
        return recyclerItems != null ? recyclerItems.size() : 0;
    }
    class DateHeaderViewHolder extends RecyclerView.ViewHolder {
        private final TextView dateHeader;

        DateHeaderViewHolder(ItemDateHeaderBinding binding) {
            super(binding.getRoot());
            this.dateHeader = binding.dateHeader;
        }

        void bind(String date) {
            dateHeader.setText(date);
        }
    }

    class MediaViewHolder extends RecyclerView.ViewHolder {
        private final ItemMediaBinding binding;

        MediaViewHolder(ItemMediaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;

            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (listener != null && position != RecyclerView.NO_POSITION) {
                    RecyclerItem item = recyclerItems.get(position);
                    if (item.isMediaItem()) {
                        listener.onItemClick(item.getMediaItem(), position);
                    }
                }
            });

            itemView.setOnLongClickListener(v -> {
                int position = getAdapterPosition();
                if (listener != null && position != RecyclerView.NO_POSITION) {
                    RecyclerItem item = recyclerItems.get(position);
                    if (item.isMediaItem()) {
                        listener.onItemLongClick(item.getMediaItem(), position);
                        return true;
                    }
                }
                return false;
            });
        }

        void bind(MediaItem item, int adapterPosition) {
            Glide.with(binding.getRoot().getContext())
                .load(item.getUri())
                .centerCrop()
                .placeholder(android.R.drawable.ic_menu_gallery)
                .into(binding.imageView);

            if (item.isVideo()) {
                binding.videoIndicator.setVisibility(View.VISIBLE);
                binding.playIcon.setVisibility(View.VISIBLE);
            } else {
                binding.videoIndicator.setVisibility(View.GONE);
                binding.playIcon.setVisibility(View.GONE);
            }
        }
    }
}
