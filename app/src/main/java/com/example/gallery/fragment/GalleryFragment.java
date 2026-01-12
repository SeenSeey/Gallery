package com.example.gallery.fragment;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.GridLayoutManager;

import com.example.gallery.R;
import com.example.gallery.adapter.MediaAdapter;
import com.example.gallery.databinding.FragmentGalleryBinding;
import com.example.gallery.model.MediaItem;
import com.example.gallery.model.RecyclerItem;
import com.example.gallery.repository.MediaLoader;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryFragment extends Fragment {
    private FragmentGalleryBinding binding;
    private MediaAdapter adapter;
    private List<RecyclerItem> recyclerItems = new ArrayList<>();
    private List<MediaItem> mediaItems = new ArrayList<>();
    private Map<Uri, Integer> mediaUriToIndexMap = new HashMap<>();
    private ExecutorService executorService = Executors.newSingleThreadExecutor();

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentGalleryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        setupRecyclerView();
        setupClickListeners();
        loadMediaFiles();
    }

    private void setupRecyclerView() {
        adapter = new MediaAdapter(recyclerItems);
        adapter.setOnMediaItemClickListener(new MediaAdapter.OnMediaItemClickListener() {
            @Override
            public void onItemClick(MediaItem item, int position) {
                int actualPosition = findActualMediaPosition(item);
                openMediaViewer(item, actualPosition);
            }

            @Override
            public void onItemLongClick(MediaItem item, int position) {
                showDeleteDialog(item, position);
            }
        });

        GridLayoutManager layoutManager = new GridLayoutManager(requireContext(), 3);
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                if (position >= 0 && position < recyclerItems.size()) {
                    RecyclerItem item = recyclerItems.get(position);
                    return item.isDateHeader() ? 3 : 1;
                }
                return 1;
            }
        });
        binding.recyclerView.setLayoutManager(layoutManager);
        binding.recyclerView.setAdapter(adapter);
    }

    private void setupClickListeners() {
        binding.btnBack.setOnClickListener(v -> {
            if (getActivity() != null) {
                Navigation.findNavController(binding.getRoot()).popBackStack();
            }
        });
        binding.btnCreatePhoto.setOnClickListener(v -> 
            Navigation.findNavController(v).navigate(R.id.action_galleryFragment_to_photoFragment));
    }

    private List<RecyclerItem> groupMediaByDate(List<MediaItem> items) {
        List<RecyclerItem> groupedItems = new ArrayList<>();
        
        if (items.isEmpty()) {
            return groupedItems;
        }

        SimpleDateFormat dateFormat = new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());

        Map<Long, List<MediaItem>> dateGroups = new HashMap<>();
        Map<Long, String> dateStrings = new HashMap<>();
        
        for (MediaItem item : items) {
            long timestampSeconds = item.getDateModified();
            long timestampMillis = timestampSeconds * 1000L;
            Date date = new Date(timestampMillis);

            Calendar cal = Calendar.getInstance();
            cal.setTime(date);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long dayStartMillis = cal.getTimeInMillis();
            long dayStartSeconds = dayStartMillis / 1000L;

            String dateKey = dateFormat.format(date);
            dateStrings.put(dayStartSeconds, dateKey);
            
            if (!dateGroups.containsKey(dayStartSeconds)) {
                dateGroups.put(dayStartSeconds, new ArrayList<>());
            }
            dateGroups.get(dayStartSeconds).add(item);
        }

        List<Long> sortedTimestamps = new ArrayList<>(dateGroups.keySet());
        sortedTimestamps.sort((a, b) -> Long.compare(b, a));

        for (Long timestamp : sortedTimestamps) {
            String dateString = dateStrings.get(timestamp);

            groupedItems.add(new RecyclerItem(dateString));

            List<MediaItem> itemsForDate = dateGroups.get(timestamp);

            itemsForDate.sort((a, b) -> Long.compare(b.getDateModified(), a.getDateModified()));
            
            for (MediaItem item : itemsForDate) {
                groupedItems.add(new RecyclerItem(item));
            }
        }

        return groupedItems;
    }

    private int findActualMediaPosition(MediaItem targetItem) {
        Integer position = mediaUriToIndexMap.get(targetItem.getUri());
        return position != null ? position : 0;
    }

    private void updateMediaUriMap() {
        mediaUriToIndexMap.clear();
        for (int i = 0; i < mediaItems.size(); i++) {
            mediaUriToIndexMap.put(mediaItems.get(i).getUri(), i);
        }
    }

    private void loadMediaFiles() {
        executorService.execute(() -> {
            List<MediaItem> loadedItems = MediaLoader.loadMediaFiles(requireContext());
            
            if (getActivity() != null && isAdded()) {
                getActivity().runOnUiThread(() -> {
                    if (!isAdded() || getView() == null) {
                        return;
                    }
                    
                    mediaItems.clear();
                    mediaItems.addAll(loadedItems);
                    updateMediaUriMap();

                    recyclerItems = groupMediaByDate(mediaItems);
                    adapter.updateItems(recyclerItems);
                    
                    updateEmptyState();
                });
            }
        });
    }

    private void updateEmptyState() {
        if (binding == null) {
            return;
        }
        
        if (mediaItems.isEmpty()) {
            binding.emptyState.setVisibility(View.VISIBLE);
            binding.recyclerView.setVisibility(View.GONE);
        } else {
            binding.emptyState.setVisibility(View.GONE);
            binding.recyclerView.setVisibility(View.VISIBLE);
        }
    }

    public void refreshMediaFiles() {
        if (isAdded() && getView() != null) {
            loadMediaFiles();
        }
    }

    private void openMediaViewer(MediaItem item, int position) {
        Bundle bundle = new Bundle();
        bundle.putParcelable("mediaUri", item.getUri());
        bundle.putInt("mediaType", item.getType());
        bundle.putInt("position", position);
        
        Navigation.findNavController(binding.getRoot())
            .navigate(R.id.action_galleryFragment_to_mediaViewerFragment, bundle);
    }

    private void showDeleteDialog(MediaItem item, int position) {
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext(), R.style.Theme_Gallery_Dialog)
            .setTitle(getString(R.string.delete_confirmation))
            .setMessage(item.getDisplayName())
            .setPositiveButton(android.R.string.ok, (d, which) -> deleteMediaItem(item, position))
            .setNegativeButton(android.R.string.cancel, null)
            .create();
        
        dialog.show();
    }

    private void deleteMediaItem(MediaItem item, int position) {
        executorService.execute(() -> {
            try {
                if (!isAdded() || getContext() == null) {
                    return;
                }
                
                ContentResolver resolver = requireContext().getContentResolver();
                int deleted = resolver.delete(item.getUri(), null, null);
                
                if (getActivity() != null && isAdded()) {
                    getActivity().runOnUiThread(() -> {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        
                        if (deleted > 0) {
                            mediaItems.removeIf(m -> m.getUri().equals(item.getUri()));
                            updateMediaUriMap();

                            recyclerItems = groupMediaByDate(mediaItems);
                            adapter.updateItems(recyclerItems);
                            
                            Toast.makeText(requireContext(), 
                                getString(R.string.file_deleted), 
                                Toast.LENGTH_SHORT).show();
                            
                            updateEmptyState();
                        } else {
                            Toast.makeText(requireContext(), 
                                getString(R.string.error_deleting_file), 
                                Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            } catch (Exception e) {
                if (getActivity() != null && isAdded()) {
                    getActivity().runOnUiThread(() -> {
                        if (isAdded() && getView() != null) {
                            Toast.makeText(requireContext(), 
                                getString(R.string.error_deleting_file), 
                                Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        loadMediaFiles();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
        }
    }
}
