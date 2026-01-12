package com.example.gallery.fragment;

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.viewpager2.widget.ViewPager2;

import com.example.gallery.R;
import com.example.gallery.adapter.MediaViewPagerAdapter;
import com.example.gallery.databinding.FragmentMediaViewerBinding;
import com.example.gallery.model.MediaItem;
import com.example.gallery.repository.MediaLoader;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

public class MediaViewerFragment extends Fragment {

    private FragmentMediaViewerBinding binding;
    private Uri mediaUri;
    private int currentPosition;
    private List<MediaItem> allMediaItems = new ArrayList<>();
    private MediaViewPagerAdapter adapter;
    private VideoView currentVideoView;
    private boolean isVideoPlaying = false;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        if (getArguments() != null) {
            mediaUri = getArguments().getParcelable("mediaUri");
            currentPosition = getArguments().getInt("position", 0);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMediaViewerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupClickListeners();

        loadAllMediaItemsAndSetupViewPager();
    }

    private void loadAllMediaItemsAndSetupViewPager() {
        new Thread(() -> {
            allMediaItems = MediaLoader.loadMediaFiles(requireContext());

            if (mediaUri != null && currentPosition >= 0 && currentPosition < allMediaItems.size()) {
                if (!allMediaItems.get(currentPosition).getUri().equals(mediaUri)) {
                    for (int i = 0; i < allMediaItems.size(); i++) {
                        if (allMediaItems.get(i).getUri().equals(mediaUri)) {
                            currentPosition = i;
                            break;
                        }
                    }
                }
            } else {
                currentPosition = 0;
            }
            
            requireActivity().runOnUiThread(this::setupViewPager);
        }).start();
    }

    private void setupViewPager() {
        adapter = new MediaViewPagerAdapter(allMediaItems);
        adapter.setOnMediaItemInteractionListener(new MediaViewPagerAdapter.OnMediaItemInteractionListener() {
            @SuppressLint("ClickableViewAccessibility")
            @Override
            public void onVideoPlayClick(MediaItem item, VideoView videoView, ImageView preview, ImageView playButton) {
                currentVideoView = videoView;
                videoView.setVisibility(View.VISIBLE);
                preview.setVisibility(View.GONE);
                playButton.setVisibility(View.GONE);
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) videoView.getLayoutParams();
                params.gravity = android.view.Gravity.CENTER;
                videoView.setLayoutParams(params);

                ViewGroup parent = (ViewGroup) videoView.getParent();
                View overlay = null;
                if (parent != null) {
                    overlay = parent.findViewById(com.example.gallery.R.id.videoOverlay);
                    if (overlay != null) {
                        overlay.setVisibility(View.VISIBLE);
                        overlay.bringToFront();
                        overlay.setClickable(true);
                        overlay.setFocusable(true);
                        overlay.setOnTouchListener((v, event) -> {
                            if (event.getAction() == MotionEvent.ACTION_UP) {
                                toggleVideoPlayback(videoView);
                            }
                            return true;
                        });
                        overlay.setOnClickListener(v -> toggleVideoPlayback(videoView));
                    }
                }

                videoView.setClickable(true);
                videoView.setFocusable(true);
                videoView.setOnTouchListener((v, event) -> {
                    if (event.getAction() == MotionEvent.ACTION_UP) {
                        toggleVideoPlayback(videoView);
                    }
                    return true;
                });
                videoView.setOnClickListener(v -> toggleVideoPlayback(videoView));
                
                videoView.start();
                isVideoPlaying = true;
            }

            @Override
            public void onVideoPrepared() {}
            
            @Override
            public void onVideoViewClick(VideoView videoView) {
                if (videoView != null) {
                    toggleVideoPlayback(videoView);
                }
            }
        });
        
        binding.viewPager.setAdapter(adapter);
        binding.viewPager.setCurrentItem(currentPosition, false);

        binding.viewPager.setUserInputEnabled(true);
        
        binding.viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                currentPosition = position;
                if (currentVideoView != null && currentVideoView.isPlaying()) {
                    currentVideoView.stopPlayback();
                    isVideoPlaying = false;

                    currentVideoView.setOnClickListener(null);
                    ViewGroup parent = (ViewGroup) currentVideoView.getParent();
                    if (parent != null) {
                        View overlay = parent.findViewById(com.example.gallery.R.id.videoOverlay);
                        if (overlay != null) {
                            overlay.setOnClickListener(null);
                            overlay.setVisibility(View.GONE);
                        }
                    }
                }
                currentVideoView = null;
            }
        });
    }

    private void toggleVideoPlayback(@NonNull VideoView videoView) {
        if (videoView.isPlaying()) {
            videoView.pause();
            isVideoPlaying = false;
        } else {
            videoView.start();
            isVideoPlaying = true;
        }
    }

    private void setupClickListeners() {
        binding.btnBack.setOnClickListener(v -> {
            if (getActivity() != null) {
                Navigation.findNavController(binding.getRoot()).popBackStack();
            }
        });

        binding.btnDelete.setOnClickListener(v -> showDeleteDialog());
    }
    

    private void showDeleteDialog() {
        if (currentPosition >= 0 && currentPosition < allMediaItems.size()) {
            MediaItem currentItem = allMediaItems.get(currentPosition);
            androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext(), R.style.Theme_Gallery_Dialog)
                .setTitle(getString(R.string.delete_confirmation))
                .setMessage(currentItem.getDisplayName())
                .setPositiveButton(android.R.string.ok, (d, which) -> deleteCurrentMedia())
                .setNegativeButton(android.R.string.cancel, null)
                .create();
            
            dialog.show();
        }
    }

    private void deleteCurrentMedia() {
        if (currentPosition < 0 || currentPosition >= allMediaItems.size()) {
            return;
        }

        MediaItem itemToDelete = allMediaItems.get(currentPosition);
        Uri uriToDelete = itemToDelete.getUri();

        new Thread(() -> {
            try {
                ContentResolver resolver = requireContext().getContentResolver();
                int deleted = resolver.delete(uriToDelete, null, null);
                
                requireActivity().runOnUiThread(() -> {
                    if (deleted > 0) {
                        Toast.makeText(requireContext(), 
                            getString(R.string.file_deleted), 
                            Toast.LENGTH_SHORT).show();

                        allMediaItems.remove(currentPosition);
                        adapter.notifyItemRemoved(currentPosition);

                        if (allMediaItems.isEmpty()) {
                            Navigation.findNavController(binding.getRoot()).popBackStack();
                        } else {
                            if (currentPosition >= allMediaItems.size()) {
                                currentPosition = allMediaItems.size() - 1;
                            }
                            binding.viewPager.setCurrentItem(currentPosition, false);
                        }
                    } else {
                        Toast.makeText(requireContext(), 
                            getString(R.string.error_deleting_file), 
                            Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), 
                        getString(R.string.error_deleting_file), 
                        Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (currentVideoView != null && currentVideoView.isPlaying()) {
            currentVideoView.pause();
            isVideoPlaying = false;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (currentVideoView != null && currentVideoView.isPlaying()) {
            currentVideoView.stopPlayback();
        }
        currentVideoView = null;
        binding = null;
    }
}