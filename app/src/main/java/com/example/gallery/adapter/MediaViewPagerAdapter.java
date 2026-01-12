package com.example.gallery.adapter;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.VideoView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.gallery.databinding.ItemMediaViewerBinding;
import com.example.gallery.model.MediaItem;

import java.util.List;

public class MediaViewPagerAdapter extends RecyclerView.Adapter<MediaViewPagerAdapter.MediaViewHolder> {

    private List<MediaItem> mediaItems;
    OnMediaItemInteractionListener listener;

    public interface OnMediaItemInteractionListener {
        void onVideoPlayClick(MediaItem item, VideoView videoView, ImageView preview, ImageView playButton);
        void onVideoPrepared();
        void onVideoViewClick(VideoView videoView);
    }

    public MediaViewPagerAdapter(List<MediaItem> mediaItems) {
        this.mediaItems = mediaItems;
    }

    public void setOnMediaItemInteractionListener(OnMediaItemInteractionListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public MediaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMediaViewerBinding binding = ItemMediaViewerBinding.inflate(
            LayoutInflater.from(parent.getContext()),
            parent,
            false
        );
        return new MediaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MediaViewHolder holder, int position) {
        MediaItem item = mediaItems.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return mediaItems != null ? mediaItems.size() : 0;
    }

    class MediaViewHolder extends RecyclerView.ViewHolder {
        private final ItemMediaViewerBinding binding;

        MediaViewHolder(ItemMediaViewerBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(MediaItem item) {
            if (item.isPhoto()) {
                binding.imageView.setVisibility(View.VISIBLE);
                binding.videoView.setVisibility(View.GONE);
                binding.videoPreview.setVisibility(View.GONE);
                binding.playButton.setVisibility(View.GONE);

                Glide.with(binding.getRoot().getContext()).clear(binding.imageView);
                binding.imageView.setImageDrawable(null);

                Glide.with(binding.getRoot().getContext())
                    .load(item.getUri())
                    .fitCenter()
                    .error(android.R.drawable.ic_menu_report_image)
                    .into(binding.imageView);
            } else {
                binding.imageView.setVisibility(View.GONE);
                binding.videoView.setVisibility(View.GONE);
                binding.videoPreview.setVisibility(View.VISIBLE);
                binding.playButton.setVisibility(View.VISIBLE);
                if (binding.videoOverlay != null) {
                    binding.videoOverlay.setVisibility(View.GONE);
                }

                loadVideoPreview(item.getUri());

                binding.videoView.setVideoURI(item.getUri());

                FrameLayout.LayoutParams videoParams = (FrameLayout.LayoutParams) binding.videoView.getLayoutParams();
                if (videoParams != null) {
                    videoParams.gravity = android.view.Gravity.CENTER;
                    binding.videoView.setLayoutParams(videoParams);
                }
                
                binding.videoView.setOnPreparedListener(mp -> {
                    FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) binding.videoView.getLayoutParams();
                    if (params != null) {
                        params.gravity = android.view.Gravity.CENTER;
                        params.width = FrameLayout.LayoutParams.MATCH_PARENT;
                        params.height = FrameLayout.LayoutParams.MATCH_PARENT;
                        binding.videoView.setLayoutParams(params);
                    }
                    
                    if (listener != null) {
                        listener.onVideoPrepared();
                    }
                });
                binding.videoView.setOnCompletionListener(mp -> {
                    binding.videoView.setVisibility(View.GONE);
                    binding.videoPreview.setVisibility(View.VISIBLE);
                    binding.playButton.setVisibility(View.VISIBLE);
                    if (binding.videoOverlay != null) {
                        binding.videoOverlay.setVisibility(View.GONE);
                    }
                    binding.videoView.setOnClickListener(null);
                    if (binding.videoOverlay != null) {
                        binding.videoOverlay.setOnClickListener(null);
                    }
                });

                binding.videoView.setClickable(true);
                binding.videoView.setFocusable(true);

                binding.playButton.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onVideoPlayClick(item, binding.videoView, binding.videoPreview, binding.playButton);
                    }
                });

                binding.videoPreview.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onVideoPlayClick(item, binding.videoView, binding.videoPreview, binding.playButton);
                    }
                });
            }
        }

        private void loadVideoPreview(Uri videoUri) {
            Glide.with(binding.getRoot().getContext())
                .load(videoUri)
                .fitCenter()
                .into(binding.videoPreview);
        }
    }
}