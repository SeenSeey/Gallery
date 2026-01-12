package com.example.gallery.fragment;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.camera.core.Preview;
import androidx.camera.view.PreviewView;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;
import androidx.navigation.Navigation;

import com.example.gallery.R;
import com.example.gallery.databinding.FragmentVideoBinding;
import com.example.gallery.repository.MediaLoader;
import com.example.gallery.repository.MediaRepository;
import com.example.gallery.util.AspectRatioManager;
import com.example.gallery.util.CameraUIHelper;
import com.example.gallery.util.PermissionHelper;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@OptIn(markerClass = UnstableApi.class)
public class VideoFragment extends BaseCameraFragment {
    private static final String TAG = "VideoFragment";

    private static class VideoSegment {
        File file;
        int cameraFacing;
        
        VideoSegment(File file, int cameraFacing) {
            this.file = file;
            this.cameraFacing = cameraFacing;
        }
    }
    
    private FragmentVideoBinding binding;
    private Recorder recorder;
    private Recording recording;
    private boolean isRecording = false;
    private boolean isSwitchingCamera = false;
    private long recordingStartTime = 0;
    private long totalRecordingTime = 0;
    private Handler recordingTimeHandler;
    private Runnable recordingTimeRunnable;
    private List<VideoSegment> videoSegments = new ArrayList<>();

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        recordingTimeHandler = new Handler(Looper.getMainLooper());
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentVideoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }
    
    @Override
    protected String getPreferencesName() {
        return "VideoFragmentPrefs";
    }
    
    @Override
    protected PreviewView getPreviewView() {
        return binding.previewView;
    }
    
    @Override
    protected View getControlsLayout() {
        return binding.controlsLayout.getRoot();
    }
    
    @Override
    protected boolean hasRequiredPermissions() {
        return PermissionHelper.hasVideoPermissions(requireActivity());
    }
    
    @Override
    protected void checkAndRequestPermissions() {
        PermissionHelper.checkAndRequestVideoPermissions(requireActivity());
    }
    
    @Override
    protected void addUseCasesToGroup(@NonNull androidx.camera.core.UseCaseGroup.Builder useCaseGroupBuilder,
                                     @NonNull Preview preview) {
        recorder = new Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
            .build();
        
        VideoCapture<Recorder> videoCapture = VideoCapture.withOutput(recorder);
        useCaseGroupBuilder.addUseCase(videoCapture);
    }

    @Override
    protected void setupSpecificClickListeners() {
        binding.controlsLayout.centerButton.setBackgroundResource(R.drawable.record_button_background);
        binding.controlsLayout.centerButton.setOnClickListener(v -> toggleRecording());

        binding.controlsLayout.btnSwitchCamera.setOnClickListener(v -> switchCamera());

        binding.controlsLayout.galleryThumbnail.setOnClickListener(v -> 
            Navigation.findNavController(v).navigate(R.id.action_videoFragment_to_galleryFragment));

        CameraUIHelper.updateModeButtons(
            binding.btnModePhoto,
            binding.btnModeVideo,
            false
        );

        binding.btnModePhoto.setOnClickListener(v -> {
            Navigation.findNavController(binding.getRoot())
                .navigate(R.id.action_videoFragment_to_photoFragment);
        });

        binding.btnModeVideo.setOnClickListener(v -> {});
    }

    @Override
    protected void setupAspectRatioButtons() {
        updateAspectRatioButtonStates(aspectRatioManager.getCurrentAspectRatio(), !isRecording);
        
        binding.btnAspectRatio43.setOnClickListener(v -> {
            if (!aspectRatioManager.getCurrentAspectRatio().equals(AspectRatioManager.getRatio4_3()) && !isRecording) {
                aspectRatioManager.setCurrentAspectRatio(AspectRatioManager.getRatio4_3());
                aspectRatioManager.saveToPreferences(getContext());
                updateAspectRatioButtonStates(AspectRatioManager.getRatio4_3(), !isRecording);
                bindCameraUseCases();
            }
        });
        
        binding.btnAspectRatio169.setOnClickListener(v -> {
            if (!aspectRatioManager.getCurrentAspectRatio().equals(AspectRatioManager.getRatio16_9()) && !isRecording) {
                aspectRatioManager.setCurrentAspectRatio(AspectRatioManager.getRatio16_9());
                aspectRatioManager.saveToPreferences(getContext());
                updateAspectRatioButtonStates(AspectRatioManager.getRatio16_9(), !isRecording);
                bindCameraUseCases();
            }
        });
    }

    @Override
    protected void updateAspectRatioButtonStates(android.util.Rational selectedRatio, boolean enabled) {
        CameraUIHelper.updateAspectRatioButtonStates(
            binding.btnAspectRatio43,
            binding.btnAspectRatio169,
            selectedRatio,
            enabled && !isRecording
        );
    }

    @Override
    protected void switchCamera() {
        if (isRecording) {
            isSwitchingCamera = true;
            stopRecording();
        } else {
            super.switchCamera();
            cleanupSegmentFiles();
        }
    }
    
    @Override
    protected void apply4_3Sizing(@NonNull androidx.constraintlayout.widget.ConstraintSet constraintSet, 
                                  int containerWidth, int availableHeight) {
        android.util.Rational currentAspectRatio = aspectRatioManager.getCurrentAspectRatio();
        float aspectRatioValue = (float) currentAspectRatio.getNumerator() / 
                                (float) currentAspectRatio.getDenominator();
        float targetRatio = 1.0f / aspectRatioValue;
        
        int targetWidth, targetHeight;
        float containerRatio = (float) containerWidth / availableHeight;
        
        if (containerRatio > targetRatio) {
            targetHeight = availableHeight;
            targetWidth = Math.round(availableHeight * targetRatio);
        } else {
            targetWidth = containerWidth;
            targetHeight = Math.round(containerWidth / targetRatio);
        }

        constraintSet.constrainWidth(getPreviewView().getId(), targetWidth);
        constraintSet.constrainHeight(getPreviewView().getId(), targetHeight);

        constraintSet.connect(getPreviewView().getId(), ConstraintSet.START,
            ConstraintSet.PARENT_ID, ConstraintSet.START);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.END, 
            ConstraintSet.PARENT_ID, ConstraintSet.END);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.TOP, 
            ConstraintSet.PARENT_ID, ConstraintSet.TOP);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.BOTTOM, 
            getControlsLayout().getId(), ConstraintSet.TOP);

        constraintSet.setHorizontalBias(getPreviewView().getId(), 0.5f);
        constraintSet.setVerticalBias(getPreviewView().getId(), 0.5f);

        getPreviewView().setScaleType(PreviewView.ScaleType.FILL_CENTER);
    }

    private void toggleRecording() {
        if (isRecording) {
            stopRecording();
        } else {
            totalRecordingTime = 0;
            startRecording();
        }
    }

    private void startRecording() {
        if (recorder == null) {
            return;
        }

        if (!PermissionHelper.hasVideoPermissions(requireActivity())) {
            Toast.makeText(requireContext(), 
                getString(R.string.camera_permission_required), 
                Toast.LENGTH_SHORT).show();
            PermissionHelper.checkAndRequestVideoPermissions(requireActivity());
            return;
        }

        File outputDir = requireContext().getCacheDir();
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        File videoFile = new File(outputDir, "VID_SEG_" + timeStamp + "_" + System.currentTimeMillis() + ".mp4");

        FileOutputOptions fileOutputOptions = new FileOutputOptions.Builder(videoFile).build();

        androidx.camera.video.PendingRecording pendingRecording = recorder
            .prepareRecording(requireContext(), fileOutputOptions);

        if (androidx.core.content.ContextCompat.checkSelfPermission(
                requireContext(), 
                android.Manifest.permission.RECORD_AUDIO) == 
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingRecording.withAudioEnabled();
        }

        recording = pendingRecording.start(
            cameraExecutor,
            videoRecordEvent -> {
                if (videoRecordEvent instanceof VideoRecordEvent.Start) {
                    requireActivity().runOnUiThread(() -> {
                        isRecording = true;

                        if (totalRecordingTime > 0) {
                            recordingStartTime = System.currentTimeMillis() - totalRecordingTime;
                        } else {
                            recordingStartTime = System.currentTimeMillis();
                        }
                        updateRecordButton();
                        startRecordingTimeUpdate();
                    });
                } else if (videoRecordEvent instanceof VideoRecordEvent.Finalize) {
                    VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) videoRecordEvent;
                    boolean wasSwitchingCamera = isSwitchingCamera;

                    final long currentElapsedTime;
                    if (recordingStartTime > 0) {
                        currentElapsedTime = System.currentTimeMillis() - recordingStartTime;
                    } else {
                        currentElapsedTime = 0;
                    }
                    
                    requireActivity().runOnUiThread(() -> {
                        if (wasSwitchingCamera) {
                            totalRecordingTime = currentElapsedTime;
                        } else {
                            isRecording = false;
                            stopRecordingTimeUpdate();
                            totalRecordingTime = 0;
                        }
                        updateRecordButton();
                    });

                    if (finalizeEvent.hasError()) {
                        Log.e(TAG, "Error recording video: " + finalizeEvent.getError());
                        requireActivity().runOnUiThread(() -> {
                            resetRecordingState();
                            if (!wasSwitchingCamera) {
                                Toast.makeText(requireContext(), 
                                    getString(R.string.error_saving_video), 
                                    Toast.LENGTH_SHORT).show();
                            }
                        });
                        return;
                    }

                    if (videoFile.exists()) {
                        videoSegments.add(new VideoSegment(videoFile, lensFacing));
                    }

                    if (wasSwitchingCamera) {
                        requireActivity().runOnUiThread(() -> {
                            isSwitchingCamera = false;
                            super.switchCamera();
                            new Handler(Looper.getMainLooper()).postDelayed(this::startRecording, 300);
                        });
                    } else {
                        requireActivity().runOnUiThread(this::mergeAndSaveVideo);
                    }
                }
            }
        );
    }

    private void stopRecording() {
        if (recording == null || !isRecording) {
            return;
        }

        recording.stop();
        recording = null;
    }
    
    private void mergeAndSaveVideo() {
        if (videoSegments.isEmpty()) {
            Log.e(TAG, "No video segments to merge");
            resetRecordingState();
            return;
        }

        cameraExecutor.execute(() -> {
            try {
                File mergedFile = mergeVideoSegments(videoSegments);
                
                if (mergedFile != null && mergedFile.exists()) {
                    Uri savedUri = MediaRepository.saveVideo(
                        requireContext(),
                        mergedFile
                    );
                    
                    requireActivity().runOnUiThread(() -> {
                        if (savedUri != null) {
                            Toast.makeText(requireContext(), 
                                getString(R.string.video_saved), 
                                Toast.LENGTH_SHORT).show();
                            refreshGalleryIfVisible();
                        } else {
                            Toast.makeText(requireContext(), 
                                getString(R.string.error_saving_video), 
                                Toast.LENGTH_SHORT).show();
                        }
                    });
                    
                    cleanupSegmentFiles();
                } else {
                    requireActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), 
                            getString(R.string.error_saving_video), 
                            Toast.LENGTH_SHORT).show();
                        resetRecordingState();
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Error merging video segments", e);
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), 
                        getString(R.string.error_saving_video), 
                        Toast.LENGTH_SHORT).show();
                    resetRecordingState();
                });
            }
        });
    }
    
    private File mergeVideoSegments(List<VideoSegment> segments) {
        if (segments.isEmpty()) {
            return null;
        }

        if (segments.size() == 1) {
            return segments.get(0).file;
        }
        
        File mergedFile = createMergedFile();

        try {
            CountDownLatch completionLatch = new CountDownLatch(1);
            AtomicReference<ExportException> errorRef = new AtomicReference<>();
            
            Transformer transformer = createTransformer(completionLatch, errorRef);
            List<EditedMediaItem> editedItems = createEditedMediaItems(segments);
            
            if (editedItems.isEmpty()) {
                return null;
            }
            
            Composition composition = createComposition(editedItems);
            
            if (!startTransformation(transformer, composition, mergedFile, completionLatch)) {
                cleanupFile(mergedFile);
                return null;
            }
            
            if (!awaitTransformation(completionLatch, transformer, mergedFile)) {
                return null;
            }
            
            ExportException error = errorRef.get();
            if (error != null) {
                cleanupFile(mergedFile);
                return null;
            }
            
            return validateMergedFile(mergedFile);
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cleanupFile(mergedFile);
            return null;
        } catch (Exception e) {
            Log.e(TAG, "Error merging video segments", e);
            cleanupFile(mergedFile);
            return null;
        }
    }
    
    private File createMergedFile() {
        File outputDir = requireContext().getCacheDir();
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        return new File(outputDir, "VID_MERGED_" + timeStamp + ".mp4");
    }
    
    private Transformer createTransformer(CountDownLatch completionLatch, AtomicReference<ExportException> errorRef) {
        return new Transformer.Builder(requireContext())
            .addListener(new Transformer.Listener() {
                @Override
                public void onCompleted(Composition composition, ExportResult exportResult) {
                    completionLatch.countDown();
                }
                
                @Override
                public void onError(Composition composition, ExportResult exportResult, ExportException exception) {
                    errorRef.set(exception);
                    completionLatch.countDown();
                }
            })
            .build();
    }
    
    private List<EditedMediaItem> createEditedMediaItems(List<VideoSegment> segments) {
        List<EditedMediaItem> editedItems = new ArrayList<>();
        
        for (VideoSegment segment : segments) {
            if (!segment.file.exists()) {
                continue;
            }
            
            Uri segmentUri = Uri.fromFile(segment.file);
            MediaItem mediaItem = MediaItem.fromUri(segmentUri);

            Effects effects = new Effects(java.util.Collections.emptyList(), new ArrayList<>());
            
            EditedMediaItem editedItem = new EditedMediaItem.Builder(mediaItem)
                .setEffects(effects)
                .setRemoveAudio(false)
                .setRemoveVideo(false)
                .build();
            
            editedItems.add(editedItem);
        }
        
        return editedItems;
    }
    
    private Composition createComposition(List<EditedMediaItem> editedItems) {
        EditedMediaItemSequence sequence = new EditedMediaItemSequence(editedItems);
        return new Composition.Builder(java.util.Collections.singletonList(sequence))
            .setTransmuxVideo(false)
            .setTransmuxAudio(true)
            .build();
    }
    
    private boolean startTransformation(Transformer transformer, Composition composition, 
                                       File outputFile, CountDownLatch completionLatch) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        mainHandler.post(() -> {
            try {
                transformer.start(composition, outputFile.getAbsolutePath());
            } catch (Exception e) {
                Log.e(TAG, "Error starting transformer", e);
                completionLatch.countDown();
            }
        });
        return true;
    }
    
    private boolean awaitTransformation(CountDownLatch completionLatch, Transformer transformer, File mergedFile) 
            throws InterruptedException {
        boolean completed = completionLatch.await(120, TimeUnit.SECONDS);
        
        if (!completed) {
            transformer.cancel();
            cleanupFile(mergedFile);
            return false;
        }
        
        return true;
    }
    
    private File validateMergedFile(File mergedFile) {
        if (mergedFile.exists() && mergedFile.length() > 0) {
            return mergedFile;
        } else {
            cleanupFile(mergedFile);
            return null;
        }
    }
    
    private void cleanupFile(File file) {
        if (file != null && file.exists()) {
            file.delete();
        }
    }
    
    private void cleanupSegmentFiles() {
        for (VideoSegment segment : videoSegments) {
            if (segment.file.exists()) {
                segment.file.delete();
            }
        }
        videoSegments.clear();
    }

    private void refreshGalleryIfVisible() {
        try {
            androidx.fragment.app.FragmentActivity activity = requireActivity();
            androidx.fragment.app.FragmentManager fragmentManager = activity.getSupportFragmentManager();
            androidx.fragment.app.Fragment navHostFragment = fragmentManager.findFragmentById(com.example.gallery.R.id.nav_host_fragment);
            
            if (navHostFragment != null) {
                androidx.fragment.app.Fragment currentFragment = navHostFragment.getChildFragmentManager().getPrimaryNavigationFragment();
                
                if (currentFragment instanceof com.example.gallery.fragment.GalleryFragment) {
                    com.example.gallery.fragment.GalleryFragment galleryFragment = 
                        (com.example.gallery.fragment.GalleryFragment) currentFragment;
                    if (galleryFragment.isAdded() && galleryFragment.isVisible()) {
                        galleryFragment.refreshMediaFiles();
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error refreshing gallery", e);
        }
    }

    private void resetRecordingState() {
        isRecording = false;
        isSwitchingCamera = false;
        totalRecordingTime = 0;
        recordingStartTime = 0;
        stopRecordingTimeUpdate();
        updateRecordButton();
    }

    private void updateRecordButton() {
        if (isRecording) {
            binding.controlsLayout.centerButton.setBackgroundResource(R.drawable.record_button_stop_background);
            binding.recordingIndicatorCard.setVisibility(View.VISIBLE);

            if (binding.aspectRatioContainer != null) {
                binding.aspectRatioContainer.setVisibility(View.INVISIBLE);
            }
        } else {
            binding.recordingIndicatorCard.setVisibility(View.INVISIBLE);
            if (binding.aspectRatioContainer != null) {
                binding.aspectRatioContainer.setVisibility(View.VISIBLE);
            }
            binding.controlsLayout.centerButton.setBackgroundResource(R.drawable.record_button_background);
        }
        updateAspectRatioButtonStates(aspectRatioManager.getCurrentAspectRatio(), !isRecording);
    }

    private void startRecordingTimeUpdate() {
        recordingTimeRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecording) {
                    long elapsed = System.currentTimeMillis() - recordingStartTime;
                    long seconds = TimeUnit.MILLISECONDS.toSeconds(elapsed) % 60;
                    long minutes = TimeUnit.MILLISECONDS.toMinutes(elapsed);
                    
                    String timeString = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
                    binding.tvRecordingTime.setText(timeString);
                    
                    recordingTimeHandler.postDelayed(this, 100);
                }
            }
        };
        recordingTimeHandler.post(recordingTimeRunnable);
    }

    private void stopRecordingTimeUpdate() {
        if (recordingTimeRunnable != null) {
            recordingTimeHandler.removeCallbacks(recordingTimeRunnable);
        }
        binding.tvRecordingTime.setText("00:00");
    }

    @Override
    protected void loadLatestMedia() {
        MediaLoader.loadLatestPhotoIntoView(this, binding.controlsLayout.galleryThumbnail);
    }
    
    @Override
    protected void showPermissionRequiredMessage() {
        String message;
        if (!PermissionHelper.hasCameraPermission(requireActivity())) {
            message = getString(R.string.camera_permission_required);
        } else if (!PermissionHelper.hasAudioPermission(requireActivity())) {
            message = getString(R.string.audio_permission_required);
        } else {
            message = getString(R.string.storage_permission_required);
        }
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        handlePermissionResult(requestCode, permissions, grantResults);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            updateAspectRatioButtonStates(aspectRatioManager.getCurrentAspectRatio(), !isRecording);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (isRecording) {
            stopRecording();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (isRecording) {
            stopRecording();
        }
        if (recordingTimeRunnable != null) {
            recordingTimeHandler.removeCallbacks(recordingTimeRunnable);
        }
        binding = null;
    }

}
